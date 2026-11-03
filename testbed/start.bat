@echo off
chcp 65001 >nul
REM Launch FLFHMCL testbed (default: HMCL-3.16.SNAPSHOT)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" %*
