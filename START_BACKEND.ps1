$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "Backened")
$env:NEXORA_DB_USER = if ($env:NEXORA_DB_USER) { $env:NEXORA_DB_USER } else { "root" }
if (-not $env:NEXORA_DB_PASSWORD) {
    $secure = Read-Host "MySQL password (not displayed)" -AsSecureString
    $env:NEXORA_DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secure).Password
    Remove-Variable secure
}
if (-not $env:NEXORA_JWT_SECRET) {
    $random = New-Object byte[] 48
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($random) } finally { $generator.Dispose() }
    $env:NEXORA_JWT_SECRET = [Convert]::ToBase64String($random)
    Remove-Variable random
}
$env:NEXORA_DEV_LOG_TOKENS = "true"  # For local testing only. Do NOT use in production.
Write-Host "Starting Nexora Spring Boot on port 8080. Keep this terminal open. Press Ctrl+C to stop."
& .\mvnw.cmd spring-boot:run
