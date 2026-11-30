# Stop local PostgreSQL and Mailpit.
$ToolsDir = if ($env:AACHIS_TOOLS) { $env:AACHIS_TOOLS } else { 'C:\dev\tools' }
$Data = Join-Path $PSScriptRoot 'data\pg16'

& (Join-Path $ToolsDir 'pgsql-16\bin\pg_ctl.exe') -D $Data -m fast stop
Get-Process mailpit -ErrorAction SilentlyContinue | Stop-Process
Write-Host 'Stopped PostgreSQL and Mailpit'
