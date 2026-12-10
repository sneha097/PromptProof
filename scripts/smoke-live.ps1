<#
.SYNOPSIS
  Smoke test for the deployed PromptProof demo (Render backends + Vercel dashboard).
.DESCRIPTION
  Wakes the free-tier services, then checks: health of both APIs, demo data present,
  read-only mode (403 on writes) and CORS for the dashboard's origin.
  Exit code 0 = all checks passed, 1 = at least one failed.
.EXAMPLE
  .\scripts\smoke-live.ps1
#>
param(
    [string]$ApiUrl       = "https://promptproof-api.onrender.com",
    [string]$HrAssistUrl  = "https://promptproof-hr-assist.onrender.com",
    [string]$DashboardUrl = "https://promptproof.vercel.app",
    [int]$WakeTimeoutSec  = 180
)

$ErrorActionPreference = "Stop"
$results = @()

function Add-Result([string]$name, [bool]$passed, [string]$detail) {
    $script:results += [pscustomobject]@{ Check = $name; Result = $(if ($passed) { "PASS" } else { "FAIL" }); Detail = $detail }
}

function Get-StatusCode([scriptblock]$request) {
    try { & $request | Out-Null; return 200 }
    catch {
        if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode }
        return -1
    }
}

Write-Host "Waking the services (free tier can take 1-2 minutes)..." -ForegroundColor Cyan

# 1-2. Health of both backends (the first call wakes a sleeping service)
foreach ($svc in @(@{ Name = "PromptProof API"; Url = $ApiUrl }, @{ Name = "HR Assist"; Url = $HrAssistUrl })) {
    try {
        $health = Invoke-RestMethod "$($svc.Url)/actuator/health" -TimeoutSec $WakeTimeoutSec
        Add-Result "$($svc.Name) health" ($health.status -eq "UP") "status=$($health.status)"
    } catch {
        Add-Result "$($svc.Name) health" $false $_.Exception.Message
    }
}

# 3. The demo branch has runs to show
try {
    $runs = @(Invoke-RestMethod "$ApiUrl/api/v1/runs" -TimeoutSec 60)
    Add-Result "Demo data present" ($runs.Count -gt 0) "runs=$($runs.Count)"
} catch {
    Add-Result "Demo data present" $false $_.Exception.Message
}

# 4. Read-only mode: a write without the admin token must be refused
$code = Get-StatusCode { Invoke-WebRequest -Method Post "$ApiUrl/api/v1/runs" -ContentType "application/json" -Body "{}" -UseBasicParsing -TimeoutSec 60 }
Add-Result "Read-only mode (expect 403)" ($code -eq 403) "status=$code"

# 5. CORS: the dashboard's origin is allowed by both APIs
foreach ($svc in @(@{ Name = "PromptProof API"; Url = "$ApiUrl/api/v1/runs" }, @{ Name = "HR Assist"; Url = "$HrAssistUrl/actuator/health" })) {
    try {
        $resp = Invoke-WebRequest -Method Options $svc.Url -UseBasicParsing -TimeoutSec 60 `
            -Headers @{ "Origin" = $DashboardUrl; "Access-Control-Request-Method" = "GET" }
        $allowed = $resp.Headers["Access-Control-Allow-Origin"]
        Add-Result "CORS on $($svc.Name)" ($allowed -eq $DashboardUrl) "allow-origin=$allowed"
    } catch {
        Add-Result "CORS on $($svc.Name)" $false $_.Exception.Message
    }
}

# 6. The dashboard itself loads, including a deep link (SPA rewrite)
$code = Get-StatusCode { Invoke-WebRequest "$DashboardUrl/judge" -UseBasicParsing -TimeoutSec 60 }
Add-Result "Dashboard deep link /judge" ($code -eq 200) "status=$code"

$results | Format-Table -AutoSize
$failed = @($results | Where-Object Result -eq "FAIL").Count
if ($failed -gt 0) {
    Write-Host "$failed check(s) failed." -ForegroundColor Red
    exit 1
}
Write-Host "All $($results.Count) checks passed." -ForegroundColor Green
exit 0