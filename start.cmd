@echo off
rem Starts the whole site: frontend (3000) in its own window, backend (8080) in this window.
rem Anything that is already running is left alone. "start.cmd test" runs the backend tests first.
setlocal
cd /d "%~dp0"
set "PATH=%ProgramFiles%\nodejs;%PATH%"

netstat -ano | findstr /r /c:":3000 .*LISTENING" >nul
if not errorlevel 1 (
  echo [frontend] already running on port 3000
  goto browser
)
where npm.cmd >nul 2>nul
if errorlevel 1 (
  echo [frontend] Node.js was not found. Install it first: https://nodejs.org
  exit /b 1
)
if not exist "frontend\node_modules" (
  echo [frontend] first run: installing packages...
  pushd frontend
  call npm.cmd install
  if errorlevel 1 exit /b 1
  popd
)
echo [frontend] starting in a separate window
start "MoneyComics frontend" /min /d "%~dp0frontend" cmd /c "npm.cmd run dev"

:browser
rem Opens the site once both servers answer (waits up to 10 minutes).
start "MoneyComics browser opener" /min powershell -NoProfile -Command "$end = (Get-Date).AddMinutes(10); while ((Get-Date) -lt $end) { try { foreach ($u in 'http://localhost:8080/api/channel', 'http://localhost:3000/') { $null = Invoke-WebRequest $u -UseBasicParsing -TimeoutSec 30 }; Start-Process 'http://localhost:3000'; break } catch { Start-Sleep 2 } }"

netstat -ano | findstr /r /c:":8080 .*LISTENING" >nul
if not errorlevel 1 (
  echo [backend] already running on port 8080
  exit /b 0
)
echo [backend] starting here. Keep this window open while you use the site.
call backend\run-oracle.cmd %*
