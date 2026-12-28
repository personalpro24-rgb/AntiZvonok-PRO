@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Gradle-Local.ps1" %*
exit /b %ERRORLEVEL%
