@echo off
chcp 65001 >nul
REM Latest stable: HMCL stable + latest FLFHMCL (existing testbed mods + mclhr)
pwsh -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" -Channel stable %*
