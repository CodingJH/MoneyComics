@echo off
rem For double-clicking in Explorer. Opens the mail backend ("mail-spring", 8090) and then the mail
rem frontend ("mail-next", 3001). Both answer on this PC only. Close both windows to stop.
rem   start.cmd test    run the backend tests first
rem   start.cmd reset   type the mail accounts again
setlocal
title MoneyComics Mail
cd /d "%~dp0"

netstat -ano | findstr /r /c:":8090 .*LISTENING" >nul
if not errorlevel 1 (
  echo [mail-spring] already running on port 8090
  if not "%~1"=="" echo [mail-spring] "%~1" was ignored. Close the mail-spring window first, then run this again.
) else (
  echo [mail-spring] starting in its own window. If it asks for a mail account, type it there.
  start "mail-spring" /d "%~dp0backend" cmd /c .\run-mail.cmd %*
)

echo [mail-spring] waiting until it is ready...
powershell -NoProfile -Command "$ProgressPreference = 'SilentlyContinue'; $end = (Get-Date).AddMinutes(10); while ((Get-Date) -lt $end) { try { $null = Invoke-WebRequest 'http://127.0.0.1:8090/api/accounts' -UseBasicParsing -TimeoutSec 5; exit 0 } catch { Start-Sleep 1 } }; exit 1"
if errorlevel 1 (
  echo [mail-spring] did not start within 10 minutes. Check the mail-spring window for the error.
  pause
  exit /b 1
)
echo [mail-spring] ready

netstat -ano | findstr /r /c:":3001 .*LISTENING" >nul
if not errorlevel 1 (
  echo [mail-next] already running on port 3001
) else (
  echo [mail-next] starting in its own window
  start "mail-next" /d "%~dp0frontend" cmd /c ".\run-next.cmd || pause"
)
powershell -NoProfile -Command "$ProgressPreference = 'SilentlyContinue'; $end = (Get-Date).AddMinutes(3); while ((Get-Date) -lt $end) { try { $null = Invoke-WebRequest 'http://127.0.0.1:3001/' -UseBasicParsing -TimeoutSec 30; Start-Process 'http://127.0.0.1:3001'; exit 0 } catch { Start-Sleep 1 } }; exit 1"
if errorlevel 1 (
  echo [mail-next] did not start. Check the mail-next window for the error.
  pause
  exit /b 1
)
