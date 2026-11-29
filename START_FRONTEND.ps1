$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "Frontend")
Write-Host "Starting Nexora JavaFX. Start the backend first. Press Ctrl+C to stop."
& .\mvnw.cmd javafx:run
