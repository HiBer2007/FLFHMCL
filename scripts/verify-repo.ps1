# 仓库卫生检查：禁止 extensions、测试二进制、根目录 dist jar 被跟踪。
$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

$fail = @()
$tracked = git ls-files
if ($LASTEXITCODE -ne 0) { throw "git ls-files failed" }

$forbidden = $tracked | Where-Object {
    $_ -match '^extensions/' -or
    $_ -match '^dist-.*\.jar$' -or
    $_ -match '^testbed/mods/.+\.jar$' -or
    $_ -match '^testbed/runtime/' -or
    $_ -match '^testbed/test_oidc_refresh.*\.py$'
}
if ($forbidden) {
    $fail += "以下文件不应被跟踪：`n  " + ($forbidden -join "`n  ")
}

if (-not (Select-String -Path .gitignore -Pattern '^/extensions/' -Quiet)) {
    $fail += ".gitignore 缺少 /extensions/"
}

foreach ($f in "settings.gradle.kts", "build.gradle.kts") {
    if (Select-String -Path $f -Pattern 'includeBuild\s*\(.*extensions|modBuilds.*extensions' -Quiet) {
        $fail += "$f 把 extensions/ 接入了构建"
    }
}

if ($fail.Count -gt 0) {
    Write-Host "FAIL: 仓库卫生检查未通过" -ForegroundColor Red
    $fail | ForEach-Object { Write-Host $_ }
    exit 1
}

Write-Host "PASS: 仓库卫生检查通过（无 extensions / 测试 jar / dist jar 被跟踪）" -ForegroundColor Green
