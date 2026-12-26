@echo off
rem Starts the frontend (3000) in this window. The backend is started by backend\run-oracle.cmd.
setlocal
title next
cd /d "%~dp0"
set "PATH=%ProgramFiles%\nodejs;%PATH%"
netstat -ano | findstr /r /c:":3000 .*LISTENING" >nul
if not errorlevel 1 (
  echo [frontend] already running on port 3000
  exit /b 0
)
if not exist node_modules (
  echo [frontend] first run: installing packages...
  call npm.cmd install
  if errorlevel 1 exit /b 1
)
rem Pages need the backend, so wait for it (up to 60 seconds), then start either way.
echo [frontend] waiting for the backend on port 8080...
powershell -NoProfile -Command "$ProgressPreference = 'SilentlyContinue'; $end = (Get-Date).AddSeconds(60); while ((Get-Date) -lt $end) { try { $null = Invoke-WebRequest 'http://localhost:8080/api/channel' -UseBasicParsing -TimeoutSec 5; exit 0 } catch { Start-Sleep 1 } }; exit 1"
if errorlevel 1 echo [frontend] the backend is not up yet. Starting anyway; pages may show an error until it is.
rem Same as "npm run dev", but keeps the window title "next".
set "NODE_OPTIONS=--require ./keep-title.cjs"
node node_modules\next\dist\bin\next dev
