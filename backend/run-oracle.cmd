@echo off
rem Starts the backend against Oracle. The DB password and YouTube API key are asked for once, then kept in
rem secrets.xml in the project folder (ignored by git), encrypted by Windows for this user on this PC only.                                                        
rem   run-oracle.cmd         start the server
rem   run-oracle.cmd test    run all tests (including Oracle) first, start only if they pass
rem   run-oracle.cmd reset   forget the saved values and ask again
setlocal
cd /d "%~dp0"
set "RUN_MODE=%~1"
powershell -NoProfile -Command "$ErrorActionPreference = 'Stop'; function Plain($s) { (New-Object System.Net.NetworkCredential('', $s)).Password }; $f = Join-Path (Split-Path $PWD.Path) 'secrets.xml'; if ($env:RUN_MODE -eq 'reset' -and (Test-Path $f)) { Remove-Item $f }; if (Test-Path $f) { $v = Import-Clixml $f; Write-Host '[backend] using the saved password' } else { $v = @{ db = (Read-Host 'MONEYCOMICS DB password' -AsSecureString); key = (Read-Host 'YouTube API key (press Enter to use RSS)' -AsSecureString) }; if ($v.db.Length -eq 0) { Write-Host 'No password entered.'; exit 1 }; $v | Export-Clixml $f }; $env:JAVA_HOME = (Get-Item 'C:\Program Files\Eclipse Adoptium\jdk-21*')[0].FullName; $env:MONEYCOMICS_DB_PASSWORD = Plain $v.db; $ErrorActionPreference = 'Continue'; if ($env:RUN_MODE -eq 'test') { .\mvnw.cmd test; if ($LASTEXITCODE -ne 0) { exit 1 } }; $env:YOUTUBE_API_KEY = Plain $v.key; $env:SPRING_PROFILES_ACTIVE = 'oracle'; .\mvnw.cmd spring-boot:run; exit $LASTEXITCODE"
if errorlevel 1 (
  echo.
  echo [backend] stopped with an error. If the DB password is wrong or has changed, run: start.cmd reset
  pause
)
