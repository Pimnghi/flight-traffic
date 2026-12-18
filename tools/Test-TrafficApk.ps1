#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Apk,
    [Parameter(Mandatory)][ValidateSet('Acceptance','Unsigned','Distribution')][string]$Mode,
    [Parameter(Mandatory)][ValidateSet('Amap','Offline')][string]$Service,
    [string]$BuildTools,
    [ValidateRange(1,9999)][int]$Candidate,
    [string]$ExpectedSha1
)

$ErrorActionPreference = 'Stop'
if (!$BuildTools) {
    $sdk = $env:ANDROID_HOME
    if (!$sdk) {
        $line = Get-Content "$PSScriptRoot/../local.properties" | Where-Object { $_ -match '^sdk.dir=' }
        $sdk = ($line -replace '^sdk.dir=', '').Replace('\:', ':').Replace('\\', '\')
    }
    $BuildTools = (Get-ChildItem "$sdk/build-tools" -Directory |
        Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' } |
        Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1).FullName
}
$Apk = (Resolve-Path -LiteralPath $Apk).Path
$qa = $Mode -eq 'Acceptance'
$online = $Service -eq 'Amap'
$id = if ($qa) { 'com.flight.traffic.qa' } else { 'com.flight.traffic' }

function Assert-ApkRule([bool]$Condition, [string]$Message) {
    if (!$Condition) { throw $Message }
}

$info = & "$BuildTools/aapt.exe" dump badging $Apk
Assert-ApkRule ($LASTEXITCODE -eq 0) '无法读取 APK 信息'
$tree = & "$BuildTools/aapt.exe" dump xmltree $Apk AndroidManifest.xml
Assert-ApkRule ($LASTEXITCODE -eq 0) '无法读取清单'
$packageLine = $info | Where-Object { $_ -like 'package: *' } | Select-Object -First 1
Assert-ApkRule ($packageLine -match "versionCode='(\d+)' versionName='([^']+)'") '无法读取版本'
$code = [int]$Matches[1]
$version = $Matches[2]
$release = Get-Content -Raw -LiteralPath "$PSScriptRoot/../version.properties" | ConvertFrom-StringData
$releaseName = $release.versionName
$releaseCode = [int]$release.versionCode
Assert-ApkRule ($releaseName -and $releaseCode -gt 0) '版本配置无效'
if ($Candidate) {
    $suffix = if ($qa) { '-qa' } else { '' }
    Assert-ApkRule ($Mode -ne 'Distribution' -and $version -ceq "$releaseName-rc.$Candidate$suffix" -and $code -eq $releaseCode) '候选版本名、版本码或模式不符'
}
if ($Mode -eq 'Distribution') {
    Assert-ApkRule ($version -ceq $releaseName -and $code -eq $releaseCode) "正式包版本与 $releaseName 发布计划不符"
}
Assert-ApkRule (!($tree -match 'E: instrumentation\s')) '应用清单包含测试入口'
$zip = [IO.Compression.ZipFile]::OpenRead($Apk)
try {
    $privateFiles = $zip.Entries.FullName -match '(^|/)((local|secrets|keystore)\.properties|[^/]+\.(jks|keystore|p12|pem))$'
    Assert-ApkRule (!$privateFiles) 'APK 包含本地配置或签名材料'
    $mapLibraries = @($zip.Entries.FullName -match '^lib/[^/]+/libAMapSDK_MAP[^/]*\.so$')
    Assert-ApkRule (($mapLibraries.Count -gt 0) -eq $online) '地图原生库与所选服务不符'
    if (!$online) {
        Assert-ApkRule (!($zip.Entries.FullName -match '^lib/[^/]+/libapssdk\.so$')) '离线包包含高德定位库'
    }
} finally {
    $zip.Dispose()
}
Assert-ApkRule ($info -match "^package: name='$([regex]::Escape($id))'").Count '包名与验收模式不符'
Assert-ApkRule ($info -match "^launchable-activity: name='com\.flight\.traffic\.MainActivity'").Count '启动入口不符'
Assert-ApkRule (($info -contains "sdkVersion:'26'") -and ($info -contains "targetSdkVersion:'37'")) 'SDK 范围变更，需复核兼容性矩阵'
Assert-ApkRule (!($tree -match 'android:(debuggable|testOnly|usesCleartextTraffic)\(.*\)=\(type 0x12\)0xffffffff')) '存在调试、仅测试或明文流量标志'
$expected = @("$id.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
if ($online) {
    $expected += 'INTERNET','ACCESS_NETWORK_STATE','ACCESS_COARSE_LOCATION','ACCESS_FINE_LOCATION' |
        ForEach-Object { "android.permission.$_" }
    Assert-ApkRule (!($info -match "^\s*uses-feature: name='android.hardware.location")) '定位硬件不能是必需条件'
    Assert-ApkRule ($info -contains "native-code: 'arm64-v8a' 'armeabi-v7a'") '高德 ABI 清单发生变化'
}
$actual = foreach ($line in $info) {
    if ($line -match "^uses-permission[^:]*: name='([^']+)'") { $Matches[1] }
}
Assert-ApkRule (!(Compare-Object $expected @($actual))) '权限清单与预期不符，请复核合并清单'
# Never send the manifest or the API key to the console.
$meta = @($tree | Select-String '="com\.amap\.api\.v2\.apikey"' -Context 0,1)
Assert-ApkRule ($meta.Count -eq [int]$online) '高德元数据与构建配置不符'
if ($online) {
    $value = $meta[0].Context.PostContext[0]
    Assert-ApkRule ($value -match 'android:value\([^)]+\)="([^"]*)"') '无法识别高德配置'
    $hasKey = ![string]::IsNullOrWhiteSpace($Matches[1])
    if ($qa -or $Candidate) { Assert-ApkRule (!$hasKey) '验收包和无凭据候选包不得携带高德 Key' }
    if ($Mode -eq 'Distribution') { Assert-ApkRule $hasKey '正式高德包缺少 Key' }
}
& "$BuildTools/zipalign.exe" -c -P 16 4 $Apk
Assert-ApkRule ($LASTEXITCODE -eq 0) 'APK 对齐检查失败'
if ($Mode -ne 'Unsigned') {
    $cert = & "$BuildTools/apksigner.bat" verify --print-certs $Apk 2>&1
    Assert-ApkRule ($LASTEXITCODE -eq 0) 'APK 签名验证失败'
    if ($Mode -eq 'Distribution') {
        $expectedHash = $ExpectedSha1 -replace '[:\s]', ''
        Assert-ApkRule ($expectedHash -match '^[a-fA-F0-9]{40}$') '请提供登记的发布签名 SHA-1'
        $signers = @($cert -match '^Signer #\d+ certificate SHA-1 digest:')
        Assert-ApkRule ($signers.Count -eq 1 -and $signers[0] -match ": $expectedHash$") '证书与登记的 SHA-1 不一致'
        Assert-ApkRule (!($cert -match 'CN=Android Debug')) '不得使用调试证书发布'
    }
}
[pscustomobject]@{
    Package = $id
    VersionName = $version
    VersionCode = $code
    Service = $Service
    Mode = $Mode
    SignatureVerified = $Mode -ne 'Unsigned'
    Sha256 = (Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash
}
