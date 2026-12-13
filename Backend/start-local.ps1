
$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

$envFile = Join-Path $PSScriptRoot ".env.local"

if (-not (Test-Path $envFile)) {
    throw "Missing .env.local. Copy .env.example first."
}

Write-Host "[BlueMoon] Loading environment configuration..."

Get-Content -LiteralPath $envFile -Encoding UTF8 | ForEach-Object {
    $line = $_.Trim()

    if ($line -and -not $line.StartsWith("#")) {
        $parts = $line -split "=", 2

        if ($parts.Count -ne 2) {
            throw "Invalid environment configuration line."
        }

        $name = $parts[0].Trim()
        $value = $parts[1]

        [Environment]::SetEnvironmentVariable(
            $name,
            $value,
            "Process"
        )
    }
}

$requiredVariables = @(
    "DB_URL",
    "DB_USERNAME",
    "DB_PASSWORD",
    "JWT_SECRET"
)

if ($env:ADMIN_BOOTSTRAP_ENABLED -eq "true") {
    $requiredVariables += @(
        "ADMIN_USERNAME",
        "ADMIN_PASSWORD",
        "ADMIN_FULL_NAME",
        "ADMIN_PHONE",
        "ADMIN_EMAIL"
    )
}

foreach ($name in $requiredVariables) {
    $value = [Environment]::GetEnvironmentVariable($name)

    if ([string]::IsNullOrWhiteSpace($value) -or
        $value.StartsWith("REPLACE_")) {
        throw "Missing or invalid environment variable: $name"
    }
}

if ($env:PAYMENT_DEMO_ENABLED -eq "true" -and [string]::IsNullOrWhiteSpace($env:SERVER_ADDRESS)) {
    $env:SERVER_ADDRESS = "0.0.0.0"
}

Write-Host "[BlueMoon] Starting Spring Boot..."

& .\mvnw.cmd spring-boot:run

exit $LASTEXITCODE
