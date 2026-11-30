# Dot-source in a terminal to use this project's tool versions in that session only:
#   . .\infrastructure\local\dev-env.ps1
# Nothing global is changed (office JAVA_HOME / Node default stay as they are).

$ToolsDir = if ($env:AACHIS_TOOLS) { $env:AACHIS_TOOLS } else { 'C:\dev\tools' }
$NodeDir  = Join-Path $env:APPDATA 'fnm\node-versions\v24.22.3\installation'

$env:JAVA_HOME = Join-Path $ToolsDir 'jdk-25'
$ProjectPaths = @(
    (Join-Path $env:JAVA_HOME 'bin'),
    $NodeDir,
    (Join-Path $ToolsDir 'pgsql-16\bin'),
    (Join-Path $ToolsDir 'mailpit')
)
$env:PATH = ($ProjectPaths -join ';') + ';' + $env:PATH

# Maven: wrapper downloads + local artifact cache kept apart from the office ~/.m2
$env:MAVEN_USER_HOME = Join-Path $ToolsDir 'm2'
$env:MAVEN_ARGS = "-Dmaven.repo.local=$(Join-Path $ToolsDir 'm2\repository')"

# Public registries only for this project
$env:COREPACK_NPM_REGISTRY = 'https://registry.npmjs.org'
$env:npm_config_registry   = 'https://registry.npmjs.org/'
# Use a separate user config so the office ~/.npmrc (company registry + token) is never read here
$env:NPM_CONFIG_USERCONFIG = Join-Path $ToolsDir 'npmrc-public'
if (-not (Test-Path $env:NPM_CONFIG_USERCONFIG)) {
    Set-Content -Path $env:NPM_CONFIG_USERCONFIG -Value 'registry=https://registry.npmjs.org/' -Encoding ascii
}
$env:COREPACK_ENABLE_DOWNLOAD_PROMPT = '0'

Write-Host "Aachi's dev env: Java $((& java -version 2>&1)[0]) | Node $(node -v) | pnpm $(pnpm -v)"
