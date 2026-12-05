$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$backendEnv = Join-Path $root 'Backend\.env.local'
$frontendEnv = Join-Path $root 'FrontEnd\.env'
$backendScript = Join-Path $root 'Backend\start-local.ps1'
$frontendScript = Join-Path $root 'FrontEnd\start-local.ps1'

function Get-Setting($file, $key) {
    if (-not (Test-Path -LiteralPath $file)) { return $null }
    foreach ($line in Get-Content -LiteralPath $file) {
        if ($line -match ('^\s*' + [regex]::Escape($key) + '\s*=\s*(.*)$')) { return $Matches[1].Trim() }
    }
    return $null
}

function Test-Port($port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $result = $client.BeginConnect('127.0.0.1', [int]$port, $null, $null)
        if (-not $result.AsyncWaitHandle.WaitOne(300)) { return $false }
        $client.EndConnect($result)
        return $true
    } catch { return $false } finally { $client.Close() }
}

function Start-ServiceWindow($script, $directory) {
    Start-Process -FilePath 'powershell.exe' -WorkingDirectory $directory -ArgumentList @('-NoExit', '-ExecutionPolicy', 'Bypass', '-File', $script) -WindowStyle Normal | Out-Null
}

if (-not (Test-Path -LiteralPath $backendEnv)) { throw 'Missing Backend/.env.local. Create it from Backend/.env.example.' }
if (-not (Test-Path -LiteralPath $frontendEnv)) { throw 'Missing FrontEnd/.env. Create it from FrontEnd/.env.example.' }
if (-not (Test-Path -LiteralPath (Join-Path $root 'FrontEnd\node_modules'))) { throw 'Frontend dependencies are missing. Run npm.cmd ci in FrontEnd.' }

$backendPort = Get-Setting $backendEnv 'SERVER_PORT'
if (-not $backendPort) { $backendPort = '9090' }
$apiUrl = Get-Setting $frontendEnv 'REACT_APP_API_BASE_URL'
if (-not $apiUrl) { $apiUrl = 'http://localhost:9090' }
$apiUri = [Uri]$apiUrl
if ($apiUri.Port -ne [int]$backendPort) { throw "Port mismatch: backend=$backendPort, frontend API=$($apiUri.Port). Align local env files and restart." }

if (Test-Port $backendPort) {
    Write-Host "Backend already running at http://localhost:$backendPort"
} else {
    Write-Host 'Starting backend in a new PowerShell window...'
    Start-ServiceWindow $backendScript (Join-Path $root 'Backend')
}

if (Test-Port 3000) {
    Write-Host 'Frontend already running at http://localhost:3000'
} else {
    Write-Host 'Starting frontend in a new PowerShell window...'
    Start-ServiceWindow $frontendScript (Join-Path $root 'FrontEnd')
}

Write-Host 'Open http://localhost:3000, then Bill Management > Invoice.'
