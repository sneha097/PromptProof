<#
.SYNOPSIS
  Starts a run of a suite against HR Assist, shows live progress, then prints every verdict with its reason.
#>
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$Suite = "HR Policy Regression",
    [string]$Label = ""
)

$ErrorActionPreference = "Stop"
foreach ($check in @(@{ Name = "PromptProof"; Url = "$BaseUrl/actuator/health" })) {
    try { Invoke-RestMethod $check.Url -TimeoutSec 5 | Out-Null }
    catch {
        Write-Host "$($check.Name) is not reachable at $($check.Url). Start it first (promptproof-backend: .\mvnw.cmd spring-boot:run)." -ForegroundColor Red
        exit 1
    }
}

$suiteObj = @(Invoke-RestMethod "$BaseUrl/api/v1/suites") | Where-Object { $_.name -eq $Suite } | Select-Object -First 1
if (-not $suiteObj) {
    Write-Host "Suite '$Suite' not found. Run scripts\seed-suite.ps1 first." -ForegroundColor Red
    exit 1
}

$body = @{ suiteId = $suiteObj.id; label = $Label } | ConvertTo-Json
$run = Invoke-RestMethod -Method Post "$BaseUrl/api/v1/runs" -ContentType "application/json" -Body $body
Write-Host "Started run $($run.id): '$($run.suiteName)', dataset version $($run.datasetVersion), $($run.totalCases) cases" -ForegroundColor Cyan

do {
    Start-Sleep -Seconds 3
    $run = Invoke-RestMethod "$BaseUrl/api/v1/runs/$($run.id)"
    Write-Host ("  {0,-9} {1,2}/{2} done   passed {3}   failed {4}   errors {5}" -f `
        $run.status, $run.completedCases, $run.totalCases, $run.passedCases, $run.failedCases, $run.errorCases)
} while ($run.status -in @("QUEUED", "RUNNING"))

if ($run.status -eq "FAILED") {
    Write-Host "Run failed: $($run.errorMessage)" -ForegroundColor Red
    exit 1
}

Invoke-RestMethod "$BaseUrl/api/v1/runs/$($run.id)/results" | ForEach-Object {
    $reason = ($_.checks | Where-Object { -not $_.passed } | ForEach-Object { $_.reason }) -join "; "
    if (-not $reason -and $_.errorMessage) { $reason = $_.errorMessage }
    [pscustomobject]@{
        Case      = $_.caseKey
        Status    = $_.status
        Score     = $_.score
        Outcome   = $_.actualOutcome
        LatencyMs = $_.latencyMs
        Reason    = $reason
    }
} | Format-Table -AutoSize -Wrap

$seconds = if ($run.durationMs) { [math]::Round($run.durationMs / 1000) } else { 0 }
Write-Host "Pass rate: $($run.passRate)%   ($($run.passedCases) passed, $($run.failedCases) failed, $($run.errorCases) errors, ${seconds}s)" -ForegroundColor Cyan