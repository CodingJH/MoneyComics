@echo off
rem Starts the mail backend. The mail accounts are asked for once, then kept in mail\account\secrets.xml (ignored by git),
rem with the passwords encrypted by Windows for this user on this PC only.
rem   run-mail.cmd         start the server
rem   run-mail.cmd test    run all tests first, start only if they pass
rem   run-mail.cmd reset   forget the saved accounts and ask again
setlocal
cd /d "%~dp0"
set "RUN_MODE=%~1"
powershell -NoProfile -Command "$ErrorActionPreference = 'Stop'; function Plain($s) { (New-Object System.Net.NetworkCredential('', $s)).Password }; function Put($k, $v) { if ($v) { Set-Item ('env:' + $k) $v } }; $f = Join-Path (Split-Path $PWD.Path) 'account\secrets.xml'; if ($env:RUN_MODE -eq 'reset' -and (Test-Path $f)) { Remove-Item $f }; if (Test-Path $f) { $list = @(Import-Clixml $f); Write-Host '[mail] using the saved accounts' } else { $list = @(); while ($true) { $a = (Read-Host ('Mail address ' + ($list.Count + 1) + ' (press Enter to finish)')).Trim(); if (-not $a) { break }; if ($a -notmatch '^[^@\s]+@[^@\s]+\.[^@\s]+$') { Write-Host 'Not a mail address. Type it again.'; continue }; $v = @{ address = $a; password = (Read-Host 'Password (app password if you use two-step login)' -AsSecureString); name = (Read-Host 'Sender name (press Enter for none)'); host = (Read-Host 'SMTP relay server (press Enter to send through the mail provider)').Trim() }; if ($v.host) { $v.port = (Read-Host 'Relay port (press Enter for 465)').Trim(); $v.user = (Read-Host 'Relay user name').Trim(); $v.relayPassword = (Read-Host 'Relay password' -AsSecureString); $v.spf = (Read-Host 'Relay SPF include, for example spf.example.com (press Enter to skip)').Trim() }; $list += $v }; if ($list.Count -eq 0) { Write-Host 'No account entered.'; exit 1 }; $null = New-Item -ItemType Directory -Force (Split-Path $f); $list | Export-Clixml $f }; $env:JAVA_HOME = (Get-Item 'C:\Program Files\Eclipse Adoptium\jdk-21*')[0].FullName; $ErrorActionPreference = 'Continue'; if ($env:RUN_MODE -eq 'test') { .\mvnw.cmd test; if ($LASTEXITCODE -ne 0) { exit 1 } }; for ($i = 0; $i -lt $list.Count; $i++) { $v = $list[$i]; $p = 'MAIL_ACCOUNTS_' + $i + '_'; Put ($p + 'ADDRESS') $v.address; Put ($p + 'NAME') $v.name; Put ($p + 'PASSWORD') (Plain $v.password); if ($v.host) { Put ($p + 'SMTP_HOST') $v.host; Put ($p + 'SMTP_PORT') $v.port; Put ($p + 'SMTP_USERNAME') $v.user; Put ($p + 'SMTP_PASSWORD') (Plain $v.relayPassword); Put ($p + 'SPFINCLUDE') $v.spf } }; .\mvnw.cmd spring-boot:run; exit $LASTEXITCODE"
if errorlevel 1 (
  echo.
  echo [mail] stopped with an error. To type the accounts again, run: start.cmd reset
  pause
)
