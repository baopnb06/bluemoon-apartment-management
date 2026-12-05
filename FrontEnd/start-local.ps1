$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'node_modules'))) {
    throw 'Chưa cài Frontend dependencies. Chạy npm.cmd ci trước.'
}

$env:HOST = 'localhost'
$env:PORT = '3000'
Write-Host '[BlueMoon] Starting React at http://localhost:3000...'
& npm.cmd start
exit $LASTEXITCODE
