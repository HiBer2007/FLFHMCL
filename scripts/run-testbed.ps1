<#
.SYNOPSIS
    启动 FLFHMCL 测试环境（HMCL + 最新 FLFHMCL agent + mclhr）。

.DESCRIPTION
    - 自动选择最新稳定版 / 开发版 HMCL；
    - 自动从 metadata 获取最新 FLFHMCL agent；
    - 首次运行自动构建并安装 mclhr；
    - FLFHMCL >= 2.1.6 使用 KnotClient 直启，旧版回退 -jar。

.PARAMETER Channel
    stable = 最新稳定版 HMCL；dev = 最新 3.17 开发版。

.PARAMETER HmclJar
    指定 HMCL jar 文件名，覆盖 Channel。

.PARAMETER AgentJar
    指定 FLFHMCL agent 文件名，覆盖自动选择。

.PARAMETER DebugMode
    打开 FLFHMCL DEBUG 日志。

.PARAMETER DryRun
    只打印命令，不启动。
#>
[CmdletBinding()]
param(
    [ValidateSet('stable', 'dev')]
    [string]$Channel = 'stable',
    [string]$HmclJar = '',
    [string]$AgentJar = '',
    [switch]$DebugMode,
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$testbed = Join-Path $workspace 'testbed'
if (-not (Test-Path $testbed)) {
    throw "找不到测试环境目录：$testbed"
}
$hmclDir = Join-Path $testbed 'runtime\hmcl'
$agentDir = Join-Path $testbed 'runtime\agents'
$mclhrDir = Join-Path $testbed 'runtime\tools'
New-Item -ItemType Directory -Force $hmclDir, $agentDir, $mclhrDir | Out-Null

function Resolve-HmclJar([string]$channel) {
    if ($channel -eq 'stable') {
        return 'HMCL-3.17.3.jar'
    }
    $tag = gh release list --repo HMCL-dev/HMCL --limit 20 |
        ForEach-Object { ($_ -split "`t")[0] } |
        Where-Object { $_ -match '^v3\.17\.' } |
        Select-Object -First 1
    if (-not $tag) {
        throw '无法获取 HMCL 3.17 开发版标签'
    }
    return "HMCL-$($tag.TrimStart('v')).jar"
}

function Ensure-Hmcl([string]$jarName) {
    $path = Join-Path $hmclDir $jarName
    if (Test-Path $path) { return }
    $version = $jarName -replace '^HMCL-', '' -replace '\.jar$', ''
    $tag = "v$version"
    Write-Host "下载 HMCL $version ..."
    gh release download $tag --repo HMCL-dev/HMCL --pattern $jarName --dir $hmclDir --clobber
}

function Resolve-AgentJar {
    if ($AgentJar) {
        if (-not (Test-Path (Join-Path $agentDir $AgentJar))) {
            throw "找不到 agent jar：$AgentJar"
        }
        return $AgentJar
    }
    try {
        $meta = Invoke-RestMethod -Uri 'https://metadata.hibernet.top/api/metadata?type=flfhmcl' -TimeoutSec 15
        $latest = $meta.Latest
        $entry = $meta.List | Where-Object { $_.version -eq $latest } | Select-Object -First 1
        $name = "FLFHMCL-$latest.jar"
        $path = Join-Path $agentDir $name
        if (-not (Test-Path $path) -and $entry.download_link) {
            Write-Host "下载 FLFHMCL $latest ..."
            Invoke-WebRequest -Uri $entry.download_link -OutFile $path -UseBasicParsing
        }
        if (Test-Path $path) { return $name }
    } catch {
        Write-Warning "metadata 获取 FLFHMCL 失败：$($_.Exception.Message)"
    }
    $agent = Get-ChildItem $agentDir -Filter 'FLFHMCL-*.jar' |
        Sort-Object {
            $v = $_.BaseName -replace '^FLFHMCL-', ''
            [version]($v -replace '[^0-9.]', '')
        } -Descending |
        Select-Object -First 1
    if (-not $agent) {
        throw "testbed 中找不到 FLFHMCL-*.jar，请先执行 .\gradlew.bat installAll"
    }
    return $agent.Name
}

function Ensure-Mclhr {
    $mclhrJar = Join-Path $mclhrDir 'mclhr.jar'
    $versionFile = Join-Path $mclhrDir 'mclhr.version'
    $repo = Join-Path $workspace 'third_party\mclhr'
    $expected = $null
    $gradle = Join-Path $repo 'build.gradle.kts'
    if (Test-Path $gradle) {
        $expected = (Select-String -Path $gradle -Pattern '^version\s*=\s*"([^"]+)"' |
                Select-Object -First 1).Matches.Groups[1].Value
    }
    $installed = if (Test-Path $versionFile) { (Get-Content $versionFile -Raw).Trim() } else { '' }
    $drivers = Join-Path $mclhrDir 'drivers'
    if ((Test-Path $mclhrJar) -and $expected -and $installed -eq $expected -and (Test-Path $drivers)) {
        return $mclhrJar
    }
    $installer = Join-Path $workspace 'scripts\install-mclhr.ps1'
    if (Test-Path $installer) {
        Write-Host "安装/更新 mclhr ${expected} ..."
        & $installer
    }
    if (-not (Test-Path $mclhrJar)) {
        Write-Warning '未找到 mclhr.jar，跳过 mclhr 集成'
        return $null
    }
    return $mclhrJar
}

if (-not $HmclJar) { $HmclJar = Resolve-HmclJar $Channel }
Ensure-Hmcl $HmclJar
$AgentJar = Resolve-AgentJar
$agentPath = Join-Path $agentDir $AgentJar
$hmclPath = Join-Path $hmclDir $HmclJar
$agentVersion = $AgentJar -replace '^FLFHMCL-', '' -replace '\.jar$', ''
$mclhrJar = Ensure-Mclhr

$jvmArgs = @()
if ($DebugMode) { $jvmArgs += '-Dflfhmcl.debug=true' }
if ($Channel -eq 'dev') {
    # 3.17 开发版暂不兼容按 3.16 编译的 API/扩展模组，先禁用，保留 FLFHMCL 与 flf-title。
    $disabled = 'flf-api,flf-api-account,flf-api-download,flf-api-launch,flf-api-modpack,' +
        'flf-ui-api,flf-test,flf-test-two,hibernet-sso,hibernet-sso-bridge,modern-syn'
    $jvmArgs += "-Dfabric.debug.disableModIds=$disabled"
}
$jvmArgs += "-javaagent:$agentPath"
$jvmArgs += "-Dflf.version=$agentVersion"
$jvmArgs += '-Dflfhmcl.update.managed=true'
$jvmArgs += '-Dflf.libraries.dir=' + (Join-Path $testbed 'libraries')
$jvmArgs += "-Dflf.instance=testbed-$Channel"

$useKnot = $false
try {
    $useKnot = [version]($agentVersion -replace '[^0-9.]', '') -ge [version]'2.1.6'
} catch {
    $useKnot = $false
}

if ($useKnot) {
    $jvmArgs += '-Dflf.knot.direct=true'
    $jvmArgs += "-Dflf.hmcl.jar=$hmclPath"
    $jvmArgs += "-Dfabric.addMods=$agentPath"
    $jvmArgs += '-cp'
    $jvmArgs += $agentPath
    $jvmArgs += 'net.fabricmc.loader.impl.launch.knot.KnotClient'
    $jvmArgs += '--gameDir'
    $jvmArgs += '.'
    $jvmArgs += '--hmclMainClass'
    $jvmArgs += 'org.jackhuang.hmcl.Launcher'
} else {
    $jvmArgs += '-jar'
    $jvmArgs += $hmclPath
}

Write-Host "工作目录 : $testbed"
Write-Host "HMCL     : runtime/hmcl/$HmclJar ($Channel)"
Write-Host "Agent    : runtime/agents/$AgentJar"
Write-Host "mclhr    : $(if ($mclhrJar) { 'runtime/tools/mclhr.jar' } else { '未安装' })"
Write-Host "启动方式 : $(if ($useKnot) { 'KnotClient' } else { 'legacy -jar' })"
Write-Host "命令     : java $($jvmArgs -join ' ')"
Write-Host ''

if ($DryRun) { return }

Push-Location $testbed
try {
    & java @jvmArgs
} finally {
    Pop-Location
}

