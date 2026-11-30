<#
.SYNOPSIS
  Uploads every policy in test-data/policies and creates embeddings. Safe to re-run.
.EXAMPLE
  .\scripts\seed.ps1
#>
param([string]$BaseUrl = "http://localhost:8081")

$ErrorActionPreference = "Stop"
$policies = Join-Path $PSScriptRoot "..\test-data\policies"

try {
    Invoke-RestMethod "$BaseUrl/actuator/health" | Out-Null
} catch {
    Write-Host "HR Assist is not reachable at $BaseUrl. Start it first." -ForegroundColor Red
    exit 1
}

Get-ChildItem $policies -Filter *.md | ForEach-Object {
    $name = $_.Name
    $code = curl.exe -s -o NUL -w "%{http_code}" -X POST "$BaseUrl/api/v1/documents" -F "file=@$($_.FullName)"
    switch ($code) {
        "201"   { Write-Host "Uploaded   $name" -ForegroundColor Green }
        "409"   { Write-Host "Unchanged  $name (already stored)" -ForegroundColor DarkGray }
        default { Write-Host "FAILED     $name (HTTP $code)" -ForegroundColor Red }
    }
}

$result = Invoke-RestMethod -Method Post "$BaseUrl/api/v1/embeddings/refresh"
Write-Host "Embedded $($result.chunksEmbedded) chunk(s) with $($result.model); $($result.documentsMarkedEmbedded) document(s) newly ready."