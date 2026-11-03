@echo off
chcp 65001 >nul
REM 启动 FLFHMCL 测试环境（默认 HMCL-3.16.SNAPSHOT）
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" %*
