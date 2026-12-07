<#
.SYNOPSIS
  Stops whatever is listening on the PromptProof ports: HR Assist (8081), the backend (8080), the dashboard (5173).
#>
$ports = @{ 8081 = "HR Assist"; 8080 = "PromptProof backend"; 5173 = "Dashboard" }

foreach ($port in $ports.Keys) {
    $owners = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique
    if (-not $owners) {
        Write-Host ("{0,-20} :{1}  not running" -f $ports[$port], $port) -ForegroundColor DarkGray
        continue
    }
    foreach ($processId in $owners) {
        $name = (Get-Process -Id $processId -ErrorAction SilentlyContinue).ProcessName
        Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
        Write-Host ("{0,-20} :{1}  stopped ({2}, PID {3})" -f $ports[$port], $port, $name, $processId) -ForegroundColor Yellow
    }
}