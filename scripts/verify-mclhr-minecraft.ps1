# 工作区便捷入口：委托给 mclhr 仓库自己的 Minecraft 验证脚本。
#
# mclhr 是独立项目，验证脚本、测试模组与文档都在它自己的仓库里：
#   third_party/mclhr/scripts/verify-minecraft.ps1
#   third_party/mclhr/testmods/
# 本脚本只负责传入工作区的默认路径（jar / 测试根目录）。
param(
    [string]$Root = "K:\MCLHR-MC-TEST",
    [string]$MclhrJar = "",
    [string]$Java17 = "C:\Program Files\Microsoft\jdk-17.0.4.101-hotspot\bin\java.exe",
    [string]$Java21 = "C:\Program Files\Microsoft\jdk-21.0.5.11-hotspot\bin\java.exe",
    [string]$Java25 = "C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot\bin\java.exe",
    [string]$DriversDir = "",
    [switch]$SkipNeoForge,
    [switch]$SkipForge26
)

$ErrorActionPreference = "Stop"
$delegate = Join-Path $PSScriptRoot "..\third_party\mclhr\scripts\verify-minecraft.ps1"
if (-not (Test-Path $delegate)) {
    throw "找不到 mclhr 验证脚本：$delegate（子模块是否已初始化？）"
}
if (-not $MclhrJar) {
    $MclhrJar = Join-Path $PSScriptRoot "..\third_party\mclhr\build\mclhr.jar"
}
if (-not (Test-Path $MclhrJar)) {
    throw "找不到 mclhr.jar：$MclhrJar（先运行 third_party\mclhr\build.ps1）"
}

$arguments = @{
    Root      = $Root
    MclhrJar  = $MclhrJar
    Java17    = $Java17
    Java21    = $Java21
    Java25    = $Java25
    SkipNeoForge = $SkipNeoForge
    SkipForge26  = $SkipForge26
}
if ($DriversDir) { $arguments.DriversDir = $DriversDir }

& $delegate @arguments
exit $LASTEXITCODE
