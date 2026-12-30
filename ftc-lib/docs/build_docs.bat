@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build_docs.ps1"
set "result=%errorlevel%"
pause
exit /b %result%
