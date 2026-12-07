<#
.SYNOPSIS
  Starts HR Assist (8081), the PromptProof backend (8080) and the dashboard (5173), each in its own window,
  then opens the dashboard once the backend answers.
#>
$root = Resolve-Path (Join-Path $PSScriptRoot "..")

$apps = @(
    @{ Name = "HR Assist :8081";           Dir = "hr-assist";           Cmd = ".\mvnw.cmd spring-boot:run" },
    @{ Name = "PromptProof backend :8080"; Dir = "promptproof-backend"; Cmd = ".\mvnw.cmd spring-boot:run" },
    @{ Name = "Dashboard :5173";           Dir = "promptproof-ui";      Cmd = "npm run dev" }
)

foreach ($app in $apps) {
    $dir = Join-Path $root $app.Dir
    $command = "`$Host.UI.RawUI.WindowTitle = '$($app.Name)'; Set-Location '$dir'; $($app.Cmd)"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", $command
    Write-Host "Started $($app.Name)" -ForegroundColor Green
}

Write-Host "Waiting for the backend to come up..." -ForegroundColor Cyan
$deadline = (Get-Date).AddMinutes(3)
while ((Get-Date) -lt $deadline) {
    try {
        Invoke-RestMethod "http://localhost:8080/actuator/health" -TimeoutSec 2 | Out-Null
        Write-Host "Backend is up. Opening the dashboard." -ForegroundColor Green
        Start-Process "http://localhost:5173"
        exit 0
    } catch {
        Start-Sleep -Seconds 3
    }
}
Write-Host "Backend did not answer within 3 minutes. Check the 'PromptProof backend' window for errors." -ForegroundColor Yellow