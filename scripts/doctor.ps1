# 开发环境自检：JDK、Gradle wrapper、testbed、HMCL、mclhr、独立仓忽略状态。
$ErrorActionPreference = "Continue"
Set-Location (Split-Path -Parent $PSScriptRoot)

function Check($name, $ok, $detail = "") {
    if ($ok) { Write-Host ("[OK]   {0} {1}" -f $name, $detail) -ForegroundColor Green }
    else     { Write-Host ("[FAIL] {0} {1}" -f $name, $detail) -ForegroundColor Red }
}

$java = Get-Command java -ErrorAction SilentlyContinue
Check "java" ($null -ne $java) $(if ($java) { (& java -version 2>&1 | Select-Object -First 1) } else { "" })
Check "gradlew.bat" (Test-Path "gradlew.bat")
Check "testbed" (Test-Path "testbed")
Check "testbed/libraries" (Test-Path "testbed/libraries")
Check "testbed/runtime/hmcl" (Test-Path "testbed/runtime/hmcl")
Check "testbed/runtime/agents" (Test-Path "testbed/runtime/agents")
Check "mclhr submodule" (Test-Path "third_party/mclhr")
$mclhrGradle = "third_party/mclhr/build.gradle.kts"
$mclhrVersion = if (Test-Path $mclhrGradle) {
    (Select-String -Path $mclhrGradle -Pattern '^version\s*=\s*"([^"]+)"' |
            Select-Object -First 1).Matches.Groups[1].Value
} else { "" }
Check "mclhr source" (-not [string]::IsNullOrWhiteSpace($mclhrVersion)) "($mclhrVersion)"
$mclhrInstalled = "testbed/runtime/tools/mclhr.version"
$installedVersion = if (Test-Path $mclhrInstalled) { (Get-Content $mclhrInstalled -Raw).Trim() } else { "" }
Check "mclhr installed" ($installedVersion -eq $mclhrVersion) "($installedVersion)"
$driverCount = @(Get-ChildItem "testbed/runtime/tools/drivers" -Filter "mclhr-driver-*.jar" -ErrorAction SilentlyContinue).Count
Check "mclhr drivers" ($driverCount -ge 3) "($driverCount)"

$hmclCount = @(Get-ChildItem "testbed/runtime/hmcl" -Filter "HMCL-*.jar" -ErrorAction SilentlyContinue).Count
Check "HMCL jars" ($hmclCount -gt 0) "($hmclCount)"
$agentCount = @(Get-ChildItem "testbed/runtime/agents" -Filter "FLFHMCL-*.jar" -ErrorAction SilentlyContinue).Count
Check "FLFHMCL agents" ($agentCount -gt 0) "($agentCount)"

$ignored = git check-ignore extensions 2>$null
Check "extensions/ ignored" ($LASTEXITCODE -eq 0 -and $ignored) $(if ($ignored) { "(ignored)" } else { "" })

Write-Host ""
Write-Host "提示：extensions/ 下模组不属于本仓库；不要加入 settings/build，也不要把 jar 提交到 testbed/mods。"
& (Join-Path $PSScriptRoot "verify-repo.ps1")
exit $LASTEXITCODE
