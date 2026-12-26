@echo off
rem Starts the backend against Oracle. Secrets are asked for (hidden) and are not saved.
rem   run-oracle.cmd        start the server
rem   run-oracle.cmd test   run all tests (including Oracle) first, start only if they pass
setlocal
cd /d "%~dp0"
set "RUN_TESTS=%~1"
powershell -NoProfile -Command "function Ask($p) { $s = Read-Host $p -AsSecureString; (New-Object System.Net.NetworkCredential('', $s)).Password }; $env:JAVA_HOME = (Get-Item 'C:\Program Files\Eclipse Adoptium\jdk-21*')[0].FullName; $env:MONEYCOMICS_DB_PASSWORD = Ask 'MONEYCOMICS DB password'; $key = Ask 'YouTube API key (press Enter to use RSS)'; if ($env:RUN_TESTS -eq 'test') { .\mvnw.cmd test; if ($LASTEXITCODE -ne 0) { exit 1 } }; $env:YOUTUBE_API_KEY = $key; $env:SPRING_PROFILES_ACTIVE = 'oracle'; .\mvnw.cmd spring-boot:run"
