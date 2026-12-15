#requires -Version 7.0
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateRange(1,9999)][int]$Candidate,
    [Parameter(Mandatory)][ValidateSet('Amap','Offline')][string]$Service
)

$ErrorActionPreference = 'Stop'
$build = "$PSScriptRoot/../app/build"
$checks = foreach ($variant in 'release','acceptance') {
    $qa = $variant -eq 'acceptance'
    $mode = if ($qa) { 'Acceptance' } else { 'Unsigned' }
    $name = if ($qa) { 'app-acceptance.apk' } else { 'app-release-unsigned.apk' }
    $apk = "$build/outputs/apk/$variant/$name"
    $report = & "$PSScriptRoot/Test-TrafficApk.ps1" -Apk $apk -Service $Service -Mode $mode -Candidate $Candidate
    $mapping = "$build/outputs/mapping/$variant/mapping.txt"
    if (!(Test-Path -LiteralPath $mapping -PathType Leaf)) { throw "缺少 $variant 映射文件" }
    [pscustomobject]@{ Variant = $variant; Apk = $apk; Name = $name; Mapping = $mapping; Report = $report }
}
$out = "$build/candidates/rc.$Candidate/$Service"
New-Item -ItemType Directory -Force -Path $out | Out-Null
foreach ($entry in $checks) {
    $dest = "$out/$($entry.Name)"
    Copy-Item -LiteralPath $entry.Apk -Destination $dest
    if ((Get-FileHash -LiteralPath $dest).Hash -ne $entry.Report.Sha256) { throw '复制后 APK 校验失败' }
    Copy-Item -LiteralPath $entry.Mapping -Destination "$out/$($entry.Variant)-mapping.txt"
}
$checks.Report | ConvertTo-Json | Set-Content -Encoding utf8 "$out/checks.json"
$checks.Report
