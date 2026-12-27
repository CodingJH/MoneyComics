@echo off
rem Starts the mail frontend (3001, this PC only) in this window. The backend is started by backend\run-mail.cmd.
setlocal
title mail-next
cd /d "%~dp0"
set "PATH=%ProgramFiles%\nodejs;%PATH%"
netstat -ano | findstr /r /c:":3001 .*LISTENING" >nul
if not errorlevel 1 (
  echo [mail-frontend] already running on port 3001
  exit /b 0
)
if not exist node_modules (
  echo [mail-frontend] first run: installing packages...
  call npm.cmd ci
  if errorlevel 1 exit /b 1
)
rem Same as "npm run dev", but keeps the window title "mail-next".
set "NODE_OPTIONS=--require ./keep-title.cjs"
node node_modules\next\dist\bin\next dev -H 127.0.0.1 -p 3001
