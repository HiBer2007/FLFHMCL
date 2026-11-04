param(
    [string]$MclhrRepo = "K:\mclhr",
    [string]$Testbed = "K:\FLFHMCL\testbed"
)

$ErrorActionPreference = "Stop"
Push-Location $MclhrRepo
try {
    .\build.ps1
    New-Item -ItemType Directory -Force (Join-Path $Testbed "mclhr") | Out-Null
    Copy-Item (Join-Path $MclhrRepo "build\mclhr.jar") (Join-Path $Testbed "mclhr\mclhr.jar") -Force
    Write-Host "installed mclhr.jar -> $Testbed\mclhr"
} finally {
    Pop-Location
}
