#requires -Version 5.1
[CmdletBinding()]
param(
    [uri]$FrontendUrl = 'http://localhost:3000',
    [uri]$BackendUrl = 'http://localhost:9090',
    [string]$BackendEnvFile,
    [PSCredential]$AdminCredential,
    [ValidateRange(1, 90)]
    [int]$TimeoutSeconds = 15
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
if (-not $BackendEnvFile) { $BackendEnvFile = Join-Path $PSScriptRoot '../Backend/.env.local' }
$results = [System.Collections.Generic.List[object]]::new()

function Add-Result($Id, $Status, $Evidence) {
    $results.Add([pscustomobject]@{ ID = $Id; Status = $Status; Evidence = $Evidence })
    Write-Output "[$Status] $Id - $Evidence"
}

function Invoke-SmokeRequest($Method, [uri]$Url, $Headers = @{}, $Body = $null) {
    $request = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::new($Method), $Url)
    try {
        foreach ($name in $Headers.Keys) {
            [void]$request.Headers.TryAddWithoutValidation($name, $Headers[$name])
        }
        if ($null -ne $Body) {
            $json = ConvertTo-Json -InputObject $Body -Compress
            $request.Content = [Net.Http.StringContent]::new($json, [Text.Encoding]::UTF8, 'application/json')
        }
        $response = $client.SendAsync($request).GetAwaiter().GetResult()
        try {
            $allowedOrigin = ''
            if ($response.Headers.Contains('Access-Control-Allow-Origin')) {
                $allowedOrigin = @($response.Headers.GetValues('Access-Control-Allow-Origin')) -join ','
            }
            [pscustomobject]@{
                Code = [int]$response.StatusCode
                Body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
                MediaType = $response.Content.Headers.ContentType.MediaType
                AllowedOrigin = $allowedOrigin
            }
        } finally {
            $response.Dispose()
        }
    } catch {
        # Exception details can contain request or response data.
        $null
    } finally {
        $request.Dispose()
    }
}

function Test-JsonList($Id, $Path, [string[]]$Fields, [switch]$Paged) {
    if (-not $token) {
        Add-Result $Id BLOCKED 'ST-003 did not establish admin authentication.'
        return
    }
    $response = Invoke-SmokeRequest GET ([uri]::new($BackendUrl, $Path)) @{ Authorization = "Bearer $token" }
    if ($null -eq $response) {
        Add-Result $Id BLOCKED 'No HTTP response from backend.'
        return
    }
    if ($response.Code -ne 200 -or $response.MediaType -ne 'application/json' -or
        (!$Paged -and $response.Body -notmatch '^\s*\[')) {
        Add-Result $Id FAIL "HTTP $($response.Code); expected a JSON list response."
        return
    }
    try {
        $result = if ($Paged) { ConvertFrom-Json -InputObject $response.Body }
                  else { ConvertFrom-Json -InputObject ('{"items":' + $response.Body + '}') }
        if ($null -eq $result.PSObject.Properties['items'] -or $result.items -isnot [array]) {
            Add-Result $Id FAIL 'HTTP 200; missing items array.'
            return
        }
        $items = $result.items
        $missingField = $false
        foreach ($item in $items) {
            foreach ($field in $Fields) {
                if ($null -eq $item -or $null -eq $item.PSObject.Properties[$field]) { $missingField = $true }
            }
        }
        if ($missingField) {
            Add-Result $Id FAIL 'HTTP 200; unexpected list item shape.'
        } else {
            Add-Result $Id PASS "HTTP 200; JSON array; $($items.Count) item(s)."
        }
    } catch {
        Add-Result $Id FAIL 'HTTP 200; invalid JSON.'
    }
}

function Get-AdminLogin {
    $config = @{}
    if (Test-Path -LiteralPath $BackendEnvFile -PathType Leaf) {
        foreach ($line in Get-Content -LiteralPath $BackendEnvFile -Encoding UTF8) {
            if ($line.Trim() -match '^(ADMIN_USERNAME|ADMIN_PASSWORD)\s*=(.*)$') {
                $config[$Matches[1]] = $Matches[2]
            }
        }
    }
    $name = $config.ADMIN_USERNAME
    $password = $config.ADMIN_PASSWORD
    if ($env:ADMIN_USERNAME) { $name = $env:ADMIN_USERNAME }
    if ($env:ADMIN_PASSWORD) { $password = $env:ADMIN_PASSWORD }
    if ($AdminCredential) {
        $name = $AdminCredential.UserName
        $password = $AdminCredential.GetNetworkCredential().Password
    }
    if (-not $name) { $name = 'admin' }
    if (-not [string]::IsNullOrWhiteSpace($password) -and $password -notmatch '^REPLACE_') {
        @{ name = $name; password = $password }
    }
}

foreach ($url in @($FrontendUrl, $BackendUrl)) {
    if (-not $url.IsAbsoluteUri -or -not $url.IsLoopback -or $url.Scheme -notin @('http', 'https') -or
        $url.UserInfo -or $url.Query -or $url.Fragment -or $url.AbsolutePath -ne '/') {
        Write-Output '[BLOCKED] Use a loopback HTTP(S) origin with no credentials, path, query or fragment.'
        exit 2
    }
}

Add-Type -AssemblyName System.Net.Http
$handler = [Net.Http.HttpClientHandler]::new()
$handler.AllowAutoRedirect = $false
$handler.UseCookies = $false
$handler.UseProxy = $false
$client = [Net.Http.HttpClient]::new($handler)
$client.Timeout = [TimeSpan]::FromSeconds($TimeoutSeconds)
$origin = $FrontendUrl.GetLeftPart([UriPartial]::Authority)
$loginUrl = [uri]::new($BackendUrl, '/api/auth/login')
$adminUsersUrl = [uri]::new($BackendUrl, '/api/admin/users')
$token = $null

try {
    $front = Invoke-SmokeRequest GET $FrontendUrl
    if ($null -eq $front) {
        Add-Result ST-001 BLOCKED 'No HTTP response from frontend.'
    } elseif ($front.Code -eq 200 -and $front.MediaType -eq 'text/html' -and
        $front.Body -match 'id=["'']root["'']' -and $front.Body -match '<script\b[^>]*\bsrc=') {
        Add-Result ST-001 PASS 'HTTP 200; React mount point and script reference present.'
    } else {
        Add-Result ST-001 FAIL "HTTP $($front.Code); expected the React HTML shell."
    }

    $cors = Invoke-SmokeRequest OPTIONS $loginUrl @{
        Origin = $origin
        'Access-Control-Request-Method' = 'POST'
        'Access-Control-Request-Headers' = 'content-type'
    }
    if ($null -eq $cors) {
        Add-Result ENV-CORS BLOCKED 'No HTTP response from backend.'
    } elseif ($cors.Code -in 200, 204 -and $cors.AllowedOrigin -ceq $origin) {
        Add-Result ENV-CORS PASS "HTTP $($cors.Code); login preflight allows the frontend origin."
    } else {
        Add-Result ENV-CORS FAIL "HTTP $($cors.Code); unexpected login preflight response."
    }

    $invalid = Invoke-SmokeRequest POST $loginUrl @{ Origin = $origin } @{
        name = "smoke-invalid-$([guid]::NewGuid().ToString('N'))"
        password = [guid]::NewGuid().ToString('N')
    }
    if ($null -eq $invalid) {
        Add-Result ST-002 BLOCKED 'No HTTP response from backend.'
    } elseif ($invalid.Code -in 400, 401, 403) {
        Add-Result ST-002 PASS "HTTP $($invalid.Code); invalid login rejected."
    } else {
        Add-Result ST-002 FAIL "HTTP $($invalid.Code); expected a client authentication error."
    }

    $anonymous = Invoke-SmokeRequest GET $adminUsersUrl
    if ($null -eq $anonymous) {
        Add-Result ST-004 BLOCKED 'No HTTP response from backend.'
    } elseif ($anonymous.Code -in 401, 403) {
        Add-Result ST-004 PASS "HTTP $($anonymous.Code); anonymous access denied."
    } else {
        Add-Result ST-004 FAIL "HTTP $($anonymous.Code); expected 401 or 403."
    }

    $login = $null
    try {
        $login = Get-AdminLogin
    } catch {
        # A malformed or unreadable local file must not expose its contents.
    }
    if ($null -eq $login) {
        Add-Result ST-003 BLOCKED 'No usable local admin credentials.'
    } elseif ($null -eq $invalid -and $null -eq $anonymous -and $null -eq $cors) {
        Add-Result ST-003 BLOCKED 'Backend did not respond to any probe.'
    } else {
        $valid = Invoke-SmokeRequest POST $loginUrl @{ Origin = $origin } $login
        if ($null -eq $valid) {
            Add-Result ST-003 BLOCKED 'No HTTP response from backend.'
        } elseif ($valid.Code -eq 200 -and $valid.Body.Trim() -cmatch '^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$') {
            $token = $valid.Body.Trim()
            Add-Result ST-003 PASS 'HTTP 200; compact JWT returned. Authorization is verified by ST-005.'
        } else {
            Add-Result ST-003 FAIL "HTTP $($valid.Code); configured credentials did not yield the expected JWT."
        }
    }

    Test-JsonList ST-005 '/api/admin/users' @('id', 'name', 'role', 'activation')
    Test-JsonList ST-006 '/api/admin/apartments' @('id', 'apartmentNumber', 'floor', 'status') -Paged
    Test-JsonList ST-007 '/api/residents/admin/filter' @('id', 'fullName')
    Test-JsonList ST-008 '/api/admin/bills' @('id', 'billType', 'amount', 'status')

    Add-Result ST-008-FEES 'NOT APPLICABLE' 'No standalone fee list controller. Billing is covered by ST-008.'
    Add-Result ST-009 'NOT RUN' 'Requires a browser for the dashboard route; see the test plan.'
    Add-Result ST-010 'NOT RUN' 'Requires a browser to verify localStorage and route changes.'
    Add-Result ST-011 'NOT RUN' 'Run the frontend build separately; see the test plan.'
    Add-Result ST-012 'NOT RUN' 'Run Maven Wrapper compilation separately; see the test plan.'
    Add-Result ST-013 'NOT RUN' 'Review application startup side effects before running existing tests.'
} catch {
    Add-Result SCRIPT FAIL 'Unexpected runner error. Request and exception details are suppressed.'
} finally {
    $client.Dispose()
}

if ($results.Status -contains 'FAIL') { exit 1 }
if ($results.Status -contains 'BLOCKED') { exit 2 }
exit 0
