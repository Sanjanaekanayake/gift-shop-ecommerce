# One-time: create the local PostgreSQL 16 cluster and the 'aachis' database.
# Data lives in infrastructure\local\data (git-ignored).
$ErrorActionPreference = 'Stop'
$ToolsDir = if ($env:AACHIS_TOOLS) { $env:AACHIS_TOOLS } else { 'C:\dev\tools' }
$Bin  = Join-Path $ToolsDir 'pgsql-16\bin'
$Here = $PSScriptRoot
$Data = Join-Path $Here 'data\pg16'
$Logs = Join-Path $Here 'logs'

$DbName = 'aachis'; $DbUser = 'aachis'; $DbPassword = 'aachis_dev_pw'   # local dev only

if (Test-Path (Join-Path $Data 'PG_VERSION')) { Write-Host "Cluster already exists at $Data"; exit 0 }
New-Item -ItemType Directory -Force $Data, $Logs | Out-Null

$pwFile = New-TemporaryFile
try {
    Set-Content -Path $pwFile -Value $DbPassword -NoNewline -Encoding ascii
    & "$Bin\initdb.exe" -D $Data -U $DbUser --pwfile=$pwFile --auth=scram-sha-256 -E UTF8 --locale=C
    if ($LASTEXITCODE -ne 0) { throw 'initdb failed' }
} finally { Remove-Item $pwFile -Force }

# Only listen on this machine
Add-Content (Join-Path $Data 'postgresql.conf') "`nlisten_addresses = 'localhost'`nport = 5432`ntimezone = 'UTC'"

# Start detached so postgres doesn't inherit (and hold open) this console's pipes
$p = Start-Process -FilePath "$Bin\pg_ctl.exe" -PassThru -WindowStyle Hidden `
    -ArgumentList '-D', "`"$Data`"", '-l', "`"$(Join-Path $Logs 'postgres.log')`"", '-w', 'start'
$p.WaitForExit()
$env:PGPASSWORD = $DbPassword
& "$Bin\createdb.exe" -h localhost -U $DbUser $DbName
& "$Bin\psql.exe" -h localhost -U $DbUser -d $DbName -c 'select version();'
Write-Host "Database '$DbName' ready (user $DbUser). PostgreSQL is running; stop with stop-services.ps1"
