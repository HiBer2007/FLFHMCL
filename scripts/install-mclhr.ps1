param(
    [string]$MclhrRepo = "K:\mclhr",
    [string]$Testbed = "K:\FLFHMCL\testbed"
)

$ErrorActionPreference = "Stop"
Push-Location $MclhrRepo
try {
    .\build.ps1
    New-Item -ItemType Directory -Force (Join-Path $Testbed "runtime\tools") | Out-Null
    Copy-Item (Join-Path $MclhrRepo "build\mclhr.jar") (Join-Path $Testbed "runtime\tools\mclhr.jar") -Force
    Write-Host "installed mclhr.jar -> $Testbed\runtime\tools"
} finally {
    Pop-Location
}
