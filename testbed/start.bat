@echo off
chcp 65001 >nul
REM Latest development: HMCL 3.17 dev + latest FLFHMCL (existing testbed mods + mclhr)
pwsh -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" -Channel dev %*
