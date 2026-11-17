param(
    [string]$MclhrRepo = "",
    [string]$Testbed = ""
)

$ErrorActionPreference = "Stop"
$workspace = Split-Path $PSScriptRoot -Parent
if (-not $MclhrRepo) { $MclhrRepo = Join-Path $workspace "third_party\mclhr" }
if (-not $Testbed) { $Testbed = Join-Path $workspace "testbed" }

if (-not (Test-Path (Join-Path $MclhrRepo "build.gradle.kts"))) {
    throw "不是 mclhr 仓库: $MclhrRepo"
}

$tools = Join-Path $Testbed "runtime\tools"
$drivers = Join-Path $tools "drivers"
New-Item -ItemType Directory -Force $tools, $drivers | Out-Null

Push-Location $MclhrRepo
try {
    # 2.x：构建 core + drivers；不要构建旧 K:\mclhr
    .\build.ps1
    $jar = Join-Path $MclhrRepo "build\mclhr.jar"
    if (-not (Test-Path $jar)) {
        throw "mclhr 构建没有生成 build\mclhr.jar"
    }
    Copy-Item $jar (Join-Path $tools "mclhr.jar") -Force

    $builtDrivers = Join-Path $MclhrRepo "build\drivers"
    if (Test-Path $builtDrivers) {
        Get-ChildItem $builtDrivers -Filter "*.jar" | Copy-Item -Destination $drivers -Force
    }

    $version = (Select-String -Path (Join-Path $MclhrRepo "build.gradle.kts") `
            -Pattern '^version\s*=\s*"([^"]+)"' | Select-Object -First 1).Matches.Groups[1].Value
    if ($version) {
        Set-Content -Path (Join-Path $tools "mclhr.version") -Value $version -Encoding ASCII
    }

    Write-Host "installed mclhr $version -> $tools"
    Write-Host "drivers -> $drivers"
} finally {
    Pop-Location
}
