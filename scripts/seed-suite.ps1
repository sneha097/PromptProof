<#
.SYNOPSIS
  Creates the HR Policy Regression suite and its cases from test-data. Safe to re-run.
#>
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$File = (Join-Path $PSScriptRoot "..\test-data\test-cases\hr-policy-regression.json")
)

$ErrorActionPreference = "Stop"
$data = Get-Content $File -Raw -Encoding UTF8 | ConvertFrom-Json

try {
    Invoke-RestMethod "$BaseUrl/actuator/health" | Out-Null
} catch {
    Write-Host "PromptProof backend is not reachable at $BaseUrl. Start it first." -ForegroundColor Red
    exit 1
}

$suite = @(Invoke-RestMethod "$BaseUrl/api/v1/suites") | Where-Object { $_.name -eq $data.suite.name } | Select-Object -First 1
if (-not $suite) {
    $suite = Invoke-RestMethod -Method Post "$BaseUrl/api/v1/suites" -ContentType "application/json" `
                               -Body ($data.suite | ConvertTo-Json)
    Write-Host "Created suite '$($suite.name)'" -ForegroundColor Green
} else {
    Write-Host "Suite '$($suite.name)' already exists" -ForegroundColor DarkGray
}

$existing = @(Invoke-RestMethod "$BaseUrl/api/v1/suites/$($suite.id)/cases" | ForEach-Object { $_.caseKey })
foreach ($case in $data.cases) {
    if ($existing -contains $case.caseKey) {
        Write-Host "Unchanged  $($case.caseKey)" -ForegroundColor DarkGray
        continue
    }
    $body = [System.Text.Encoding]::UTF8.GetBytes(($case | ConvertTo-Json -Depth 5))
    Invoke-RestMethod -Method Post "$BaseUrl/api/v1/suites/$($suite.id)/cases" `
                      -ContentType "application/json; charset=utf-8" -Body $body | Out-Null
    Write-Host "Added      $($case.caseKey)" -ForegroundColor Green
}

$final = Invoke-RestMethod "$BaseUrl/api/v1/suites/$($suite.id)"
Write-Host "Suite '$($final.name)': $($final.caseCount) cases, dataset version $($final.datasetVersion)"