<#
.SYNOPSIS
    构建 FLFHMCL 工作区全部模块。

.DESCRIPTION
    默认执行 buildAll；加 -Install 时执行 installAll（构建并同步到 testbed/）。

.EXAMPLE
    .\scripts\build-all.ps1
    .\scripts\build-all.ps1 -Install
#>
[CmdletBinding()]
param(
    [switch]$Install
)

$workspace = Split-Path -Parent $PSScriptRoot
Push-Location $workspace
try {
    if ($Install) {
        & .\gradlew.bat installAll
    } else {
        & .\gradlew.bat buildAll
    }
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
