@echo off
rem Starts the backend against Oracle. The DB password is asked for (hidden) and is not saved.
setlocal
cd /d "%~dp0"
powershell -NoProfile -Command "$env:JAVA_HOME = (Get-Item 'C:\Program Files\Eclipse Adoptium\jdk-21*')[0].FullName; $s = Read-Host 'MONEYCOMICS DB password' -AsSecureString; $env:MONEYCOMICS_DB_PASSWORD = (New-Object System.Net.NetworkCredential('', $s)).Password; $env:SPRING_PROFILES_ACTIVE = 'oracle'; .\mvnw.cmd spring-boot:run"
