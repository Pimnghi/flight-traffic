#requires -Version 7.0
[CmdletBinding()]
param([Parameter(Mandatory)][string]$ExpectedSha1)

$ErrorActionPreference = 'Stop'
$build = "$PSScriptRoot/../app/build"
$apk = "$build/outputs/apk/release/app-release.apk"
$mapping = "$build/outputs/mapping/release/mapping.txt"
$report = & "$PSScriptRoot/Test-TrafficApk.ps1" -Apk $apk -Mode Distribution -Service Amap -ExpectedSha1 $ExpectedSha1
$mappingHash = (Get-FileHash -LiteralPath $mapping -Algorithm SHA256).Hash
$out = "$build/distribution/$($report.VersionName)/$($report.Sha256)"
New-Item -ItemType Directory -Path $out -Force | Out-Null
Copy-Item -LiteralPath $apk,$mapping -Destination $out
if ((Get-FileHash "$out/app-release.apk").Hash -ne $report.Sha256 -or
    (Get-FileHash "$out/mapping.txt").Hash -ne $mappingHash) {
    throw '归档副本与构建产物不一致'
}
$report | Add-Member -NotePropertyName MappingSha256 -NotePropertyValue $mappingHash
$report | ConvertTo-Json | Set-Content "$out/checks.json" -Encoding utf8
$report
