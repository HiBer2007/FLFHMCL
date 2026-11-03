@echo off
chcp 65001 >nul
REM 启动 FLFHMCL 测试环境（HMCL 3.15.3，用于验证 V15 兼容性）
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" -HmclJar HMCL-3.15.3.jar %*
