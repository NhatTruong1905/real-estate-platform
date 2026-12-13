$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../../..')).Path
$runtimeRoot = Join-Path $repoRoot '.agents/private/web-ui-test/runtime'
New-Item -ItemType Directory -Force -Path $runtimeRoot | Out-Null
& npm install --prefix $runtimeRoot --no-audit --no-fund '@playwright/mcp@0.0.87' '@modelcontextprotocol/sdk@1.32.2'
if ($LASTEXITCODE -ne 0) { throw 'Unable to prepare the isolated MCP runtime.' }
Write-Output 'MCP runtime ready. This did not start the app or run application tests.'
