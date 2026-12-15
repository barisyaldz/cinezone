@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\durdur.ps1"
timeout /t 8
