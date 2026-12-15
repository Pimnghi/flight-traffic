#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Serial,
    [Parameter(Mandatory)][ValidateSet('Amap', 'Offline')][string]$Service,
    [string]$Adb = 'adb',
    [string]$Apk = "$PSScriptRoot/../app/build/outputs/apk/acceptance/app-acceptance.apk"
)

$ErrorActionPreference = 'Stop'
$package = 'com.flight.traffic.qa'
$report = & "$PSScriptRoot/Test-TrafficApk.ps1" -Apk $Apk -Mode Acceptance -Service $Service
if ($report.Package -ne $package -or !$report.SignatureVerified) { throw '只能安装独立签名验收包' }
function Invoke-TestDevice {
    $result = & $Adb -s $Serial @args
    if ($LASTEXITCODE -ne 0) { throw "设备命令失败 $($args[0])" }
    return $result
}

$api = Invoke-TestDevice shell getprop ro.build.version.sdk
$install = Invoke-TestDevice install -r $Apk
if ($install -notcontains 'Success') { throw '验收包安装失败' }
# am start can return ok before the first Compose frame crashes.
foreach ($attempt in 1..2) {
    Invoke-TestDevice shell am force-stop $package | Out-Null
    $start = Invoke-TestDevice shell am start -W -n "$package/com.flight.traffic.MainActivity"
    if ($start -notcontains 'Status: ok') { throw '无法启动验收包' }
    $ready = $false
    foreach ($poll in 1..5) {
        Start-Sleep -Seconds 1
        $screen = (Invoke-TestDevice exec-out uiautomator dump /dev/tty) -join ''
        if ($screen -notmatch '<hierarchy') { continue }
        $xml = [xml]($screen -replace '</hierarchy>.*', '</hierarchy>')
        $nodes = $xml.SelectNodes("//node[@package='$package']")
        if ($nodes.text -contains '查线路' -and $nodes.text -contains '查站点') {
            $ready = $true
            break
        }
    }
    if (!$ready) { throw "第 $attempt 次冷启动未显示首页，请检查应用进程及崩溃日志" }
    Write-Output "API $api 第 $attempt 次冷启动通过"
}
$report
