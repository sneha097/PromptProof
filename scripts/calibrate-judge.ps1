<#
.SYNOPSIS
  Calibrates the LLM judge against the human-labelled set and prints agreement. Takes about 2 minutes.
#>
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$File = (Join-Path $PSScriptRoot "..\test-data\calibration\judge-calibration.json")
)

$ErrorActionPreference = "Stop"
$data = Get-Content $File -Raw -Encoding UTF8 | ConvertFrom-Json

try {
    $status = Invoke-RestMethod "$BaseUrl/api/v1/judge/status" -TimeoutSec 10
} catch {
    Write-Host "PromptProof backend is not reachable at $BaseUrl. Start it first." -ForegroundColor Red
    exit 1
}
if (-not $status.configured) {
    Write-Host "The judge is not configured: GEMINI_API_KEY must be in .env and promptproof.judge.enabled=true." -ForegroundColor Red
    exit 1
}

$count = @($data.items).Count
Write-Host "Calibrating $($status.model) / $($status.promptVersion) on $count items (about $([math]::Ceiling($count * 5 / 60)) min)..." -ForegroundColor Cyan

$body = [System.Text.Encoding]::UTF8.GetBytes((@{ items = $data.items } | ConvertTo-Json -Depth 6))
try {
    $result = Invoke-RestMethod -Method Post "$BaseUrl/api/v1/judge/calibrations" `
        -ContentType "application/json; charset=utf-8" -Body $body -TimeoutSec 900
} catch {
    Write-Host "Calibration failed: $($_.ErrorDetails.Message)" -ForegroundColor Red
    exit 1
}

$result.items | ForEach-Object {
    [pscustomobject]@{
        Item  = $_.key
        Human = $_.humanLabel
        Judge = $(if ($_.judgeLabel) { $_.judgeLabel } else { "ERROR" })
        Match = $(if (-not $_.judgeLabel) { "-" } elseif ($_.passFailMatch) { "yes" } else { "NO" })
        Score = $_.judgeScore
    }
} | Format-Table -AutoSize

Write-Host ("Pass/fail agreement: {0:P1}   exact label agreement: {1:P1}   graded {2}/{3}" -f `
    $result.passFailAgreement, $result.exactAgreement, $result.gradedItems, $result.totalItems)
Write-Host ("False passes (judge too lenient): {0}   false fails (judge too strict): {1}" -f `
    $result.falsePasses, $result.falseFails)
if ($result.trusted) {
    Write-Host "TRUSTED: the judge is now decisive for $($result.judgeModel) / $($result.promptVersion)." -ForegroundColor Green
} else {
    Write-Host ("NOT TRUSTED: below {0:P0} or too few items graded. The judge stays advisory." -f $result.minAgreement) -ForegroundColor Yellow
}