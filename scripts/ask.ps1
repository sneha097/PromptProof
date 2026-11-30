<#
.SYNOPSIS
  Asks HR Assist a question and prints the answer, outcome, metrics and sources.
.EXAMPLE
  .\scripts\ask.ps1 "How many sick days do I get?"
#>
param(
    [Parameter(Mandatory = $true, Position = 0)][string]$Question,
    [string]$BaseUrl = "http://localhost:8081"
)

$body = @{ question = $Question } | ConvertTo-Json
try {
    $r = Invoke-RestMethod -Method Post "$BaseUrl/api/v1/chat" -ContentType "application/json" -Body $body
} catch {
    Write-Host "Request failed: HTTP $([int]$_.Exception.Response.StatusCode)" -ForegroundColor Red
    exit 1
}

$m = $r.metadata
$colour = switch ($m.outcome) { "ANSWERED" { "Green" } "NO_RELEVANT_CONTEXT" { "Yellow" } default { "Red" } }
Write-Host "`n$($r.answer)`n" -ForegroundColor $colour
Write-Host "outcome=$($m.outcome)  latency=$($m.latencyMs)ms  chunks=$($m.retrievedChunks)  tokens=$($m.promptTokens)/$($m.completionTokens)  model=$($m.model)" -ForegroundColor DarkGray
$r.sources | ForEach-Object {
    Write-Host ("  - {0} #{1} (similarity {2:N3})" -f $_.document, $_.chunkIndex, $_.similarity) -ForegroundColor DarkGray
}