@echo off
chcp 65001 >nul
REM Launch FLFHMCL testbed with the legacy 3.16.SNAPSHOT jar (June 2026 snapshot, for comparison only)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0..\scripts\run-testbed.ps1" -HmclJar HMCL-3.16.SNAPSHOT.jar %*
