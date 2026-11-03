@echo off
chcp 65001 >nul
REM Launch FLFHMCL testbed with HMCL 3.15.3 (V15 compatibility check)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" -HmclJar HMCL-3.15.3.jar %*
