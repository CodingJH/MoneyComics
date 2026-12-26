@echo off
rem For double-clicking in Explorer. Opens the backend in a window titled "spring", waits until it answers,
rem then opens the frontend in a window titled "next" and shows the site. Close both windows to stop.
rem   start.cmd test    run the backend tests first
rem   start.cmd reset   type the DB password and API key again
setlocal
title MoneyComics
cd /d "%~dp0"

netstat -ano | findstr /r /c:":8080 .*LISTENING" >nul
if not errorlevel 1 (
  echo [spring] already running on port 8080
  if not "%~1"=="" echo [spring] "%~1" was ignored. Close the spring window first, then run this again.
) else (
  echo [spring] starting in its own window. If it asks for the DB password, type it there.
  start "spring" /d "%~dp0backend" cmd /c run-spring.cmd %*
)

echo [spring] waiting until it is ready...
powershell -NoProfile -Command "$ProgressPreference = 'SilentlyContinue'; $end = (Get-Date).AddMinutes(10); while ((Get-Date) -lt $end) { try { $null = Invoke-WebRequest 'http://localhost:8080/api/channel' -UseBasicParsing -TimeoutSec 5; exit 0 } catch { Start-Sleep 1 } }; exit 1"
if errorlevel 1 (
  echo [spring] did not start within 10 minutes. Check the spring window for the error.
  pause
  exit /b 1
)
echo [spring] ready

netstat -ano | findstr /r /c:":3000 .*LISTENING" >nul
if not errorlevel 1 (
  echo [next] already running on port 3000
) else (
  echo [next] starting in its own window
  start "next" /d "%~dp0frontend" cmd /c "run-next.cmd || pause"
)
powershell -NoProfile -Command "$ProgressPreference = 'SilentlyContinue'; $end = (Get-Date).AddMinutes(3); while ((Get-Date) -lt $end) { try { $null = Invoke-WebRequest 'http://localhost:3000/' -UseBasicParsing -TimeoutSec 30; Start-Process 'http://localhost:3000'; exit 0 } catch { Start-Sleep 1 } }; exit 1"
if errorlevel 1 (
  echo [next] did not start. Check the next window for the error.
  pause
  exit /b 1
)
