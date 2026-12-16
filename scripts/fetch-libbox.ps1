$ErrorActionPreference = "Stop"

$libsDir = Join-Path $PSScriptRoot "..\app\libs"
New-Item -ItemType Directory -Force -Path $libsDir | Out-Null

$rel = Invoke-RestMethod -Uri "https://api.github.com/repos/SagerNet/sing-box/releases/latest" -Headers @{"User-Agent"="EvilCore"}
$asset = $rel.assets | Where-Object { $_.name -match "\.aar$" } | Select-Object -First 1
if (-not $asset) {
    throw "No .aar asset found in SagerNet/sing-box latest release"
}

$outAar = Join-Path $libsDir "libbox.aar"
Write-Host "Downloading $($asset.name) -> $outAar ..."
curl.exe -L --retry 3 -o $outAar $asset.browser_download_url
Get-Item $outAar | Select-Object Name, Length
