<#
.SYNOPSIS
    启动 FLFHMCL 测试环境（HMCL + FLFHMCL agent + testbed/mods）。

.DESCRIPTION
    在 testbed/ 目录下以 -javaagent 方式启动 HMCL。
    agent jar 默认取 testbed/ 下最新的 FLFHMCL-*.jar。

.PARAMETER HmclJar
    指定 HMCL jar 文件名，默认 HMCL-3.16.SNAPSHOT.jar。
    例如：-HmclJar HMCL-3.15.3.jar

.PARAMETER AgentJar
    指定 agent jar 文件名，默认取最新的 FLFHMCL-*.jar。

.PARAMETER DebugMode
    打开 FLFHMCL DEBUG 日志（-Dflfhmcl.debug=true）。

.PARAMETER DryRun
    只打印将要执行的命令，不启动。

.EXAMPLE
    .\scripts\run-testbed.ps1
    .\scripts\run-testbed.ps1 -HmclJar HMCL-3.15.3.jar -DebugMode
#>
[CmdletBinding()]
param(
    [string]$HmclJar = 'HMCL-3.16.SNAPSHOT.jar',
    [string]$AgentJar = '',
    [switch]$DebugMode,
    [switch]$DryRun
)

$workspace = Split-Path -Parent $PSScriptRoot
$testbed = Join-Path $workspace 'testbed'

if (-not (Test-Path $testbed)) {
    throw "找不到测试环境目录：$testbed"
}

if (-not $AgentJar) {
    $agent = Get-ChildItem $testbed -Filter 'FLFHMCL-*.jar' |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if (-not $agent) {
        throw "testbed 中找不到 FLFHMCL-*.jar，请先运行：.\gradlew.bat installAgent"
    }
    $AgentJar = $agent.Name
}

if (-not (Test-Path (Join-Path $testbed $AgentJar))) {
    throw "找不到 agent jar：$(Join-Path $testbed $AgentJar)"
}
if (-not (Test-Path (Join-Path $testbed $HmclJar))) {
    throw "找不到 HMCL jar：$(Join-Path $testbed $HmclJar)（可用 -HmclJar 指定）"
}

$jvmArgs = @()
if ($DebugMode) { $jvmArgs += '-Dflfhmcl.debug=true' }
$jvmArgs += "-javaagent:$AgentJar"

Write-Host "工作目录 : $testbed"
Write-Host "Agent    : $AgentJar"
Write-Host "HMCL     : $HmclJar"
Write-Host "命令     : java $($jvmArgs -join ' ') -jar $HmclJar"
Write-Host ''

if ($DryRun) { return }

Push-Location $testbed
try {
    & java @jvmArgs -jar $HmclJar
} finally {
    Pop-Location
}
