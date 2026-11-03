<#
.SYNOPSIS
    一键准备工作区：检查 testbed、克隆上游 HMCL、构建全部模块。

.DESCRIPTION
    - 检查 testbed/libraries 是否完整（编译依赖来源）；
    - 若 HMCL/ 不存在则克隆上游仓库（优先 Gitee 镜像，快；再补 GitHub 远端）；
    - 执行 ./gradlew buildAll 验证构建。

.PARAMETER SkipClone
    已克隆过 HMCL 时跳过克隆步骤。

.PARAMETER SkipBuild
    只准备环境，不执行构建。

.EXAMPLE
    .\scripts\bootstrap.ps1
    .\scripts\bootstrap.ps1 -SkipClone
#>
[CmdletBinding()]
param(
    [switch]$SkipClone,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$testbed = Join-Path $workspace 'testbed'
$hmclDir = Join-Path $workspace 'HMCL'

# ---------- 1. 测试环境 ----------
if (-not (Test-Path $testbed)) {
    throw "缺少 testbed/ 测试运行环境。请从备份复制整个目录到 $testbed"
}

$requiredLibs = @(
    'fabric-loader-0.19.3.jar',
    'sponge-mixin-0.17.3+mixin.0.8.7.jar',
    'javafx-base-17.0.13-win.jar',
    'javafx-graphics-17.0.13-win.jar',
    'javafx-controls-17.0.13-win.jar'
)
$missing = $requiredLibs | Where-Object { -not (Test-Path (Join-Path $testbed "libraries\$_")) }
if ($missing) {
    Write-Warning "testbed/libraries 缺少以下编译依赖：`n  $($missing -join "`n  ")"
} else {
    Write-Host '[1/3] testbed 编译依赖检查通过'
}

# ---------- 2. 上游 HMCL ----------
if (-not $SkipClone) {
    if (Test-Path $hmclDir) {
        Write-Host '[2/3] HMCL/ 已存在，跳过克隆'
    } else {
        Write-Host '[2/3] 克隆上游 HMCL（Gitee 镜像，年代久可切 GitHub）...'
        git clone https://gitee.com/huanghongxun/HMCL.git $hmclDir
        if ($LASTEXITCODE -ne 0) { throw 'HMCL 克隆失败' }
        git -C $hmclDir remote set-url origin git@github.com:HMCL-dev/HMCL.git
        git -C $hmclDir remote add gitee https://gitee.com/huanghongxun/HMCL.git
        # 固定到 3.16 发布分支（main 已进入 3.17 开发线）
        git -C $hmclDir fetch origin release/3.16
        git -C $hmclDir checkout -B release/3.16 origin/release/3.16
        Write-Host "      HMCL @ $(git -C $hmclDir rev-parse --short HEAD)"
    }
} else {
    Write-Host '[2/3] 跳过 HMCL 克隆'
}

# ---------- 3. 构建 ----------
if (-not $SkipBuild) {
    Write-Host '[3/3] 构建全部模块...'
    Push-Location $workspace
    try {
        & .\gradlew.bat buildAll
        if ($LASTEXITCODE -ne 0) { throw '构建失败' }
    } finally {
        Pop-Location
    }
} else {
    Write-Host '[3/3] 跳过构建'
}

Write-Host '完成。下一步：.\gradlew.bat installAll 后运行 .\scripts\run-testbed.ps1'
