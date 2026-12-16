$ErrorActionPreference = "Stop"

$libsDir = Join-Path $PSScriptRoot "..\app\libs"
New-Item -ItemType Directory -Force -Path $libsDir | Out-Null

$rel = Invoke-RestMethod -Uri "https://api.github.com/repos/2dust/AndroidLibXrayLite/releases/latest" -Headers @{"User-Agent"="EvilCore"}
$asset = $rel.assets | Where-Object { $_.name -eq "libv2ray.aar" } | Select-Object -First 1
if (-not $asset) {
    throw "libv2ray.aar not found in 2dust/AndroidLibXrayLite latest release"
}

$outAar = Join-Path $libsDir "libv2ray.aar"
Write-Host "Downloading $($asset.name) ($($rel.tag_name)) -> $outAar ..."
curl.exe -L --retry 3 -o $outAar $asset.browser_download_url
Get-Item $outAar | Select-Object Name, Length
