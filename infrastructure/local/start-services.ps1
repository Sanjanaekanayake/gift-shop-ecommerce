# Start local PostgreSQL (5432) and Mailpit (web 8025, SMTP 1025).
$ToolsDir = if ($env:AACHIS_TOOLS) { $env:AACHIS_TOOLS } else { 'C:\dev\tools' }
$Here = $PSScriptRoot
$Data = Join-Path $Here 'data\pg16'
$Logs = Join-Path $Here 'logs'
New-Item -ItemType Directory -Force $Logs | Out-Null

if (-not (Test-Path (Join-Path $Data 'PG_VERSION'))) { Write-Error 'No database yet. Run init-db.ps1 first.'; exit 1 }

& (Join-Path $ToolsDir 'pgsql-16\bin\pg_ctl.exe') -D $Data status *> $null
if ($LASTEXITCODE -eq 0) { Write-Host 'PostgreSQL already running' }
else {
    # Start detached so postgres doesn't inherit (and hold open) this console's pipes
    $p = Start-Process -FilePath (Join-Path $ToolsDir 'pgsql-16\bin\pg_ctl.exe') -PassThru -WindowStyle Hidden `
        -ArgumentList '-D', "`"$Data`"", '-l', "`"$(Join-Path $Logs 'postgres.log')`"", '-w', 'start'
    $p.WaitForExit()
    Write-Host 'PostgreSQL started on localhost:5432'
}

if (Get-Process mailpit -ErrorAction SilentlyContinue) { Write-Host 'Mailpit already running' }
else {
    Start-Process -FilePath (Join-Path $ToolsDir 'mailpit\mailpit.exe') `
        -ArgumentList '--listen', '127.0.0.1:8025', '--smtp', '127.0.0.1:1025' `
        -WindowStyle Hidden -RedirectStandardOutput (Join-Path $Logs 'mailpit.log') -RedirectStandardError (Join-Path $Logs 'mailpit.err.log')
    Write-Host 'Mailpit started: http://localhost:8025'
}
