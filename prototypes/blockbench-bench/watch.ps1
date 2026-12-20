# Follows one benchmark run's tool calls live (B-054): one line per call, from the
# guard's log (<run>\tools.log). Ctrl+C stops watching; the run carries on.
#   watch.ps1 -Id neon-high-1
param(
  [Parameter(Mandatory = $true)][string]$Id,
  [string]$Root = "$env:USERPROFILE\blockbench-bench"
)
$log = Join-Path $Root "runs\$Id\tools.log"
$Host.UI.RawUI.WindowTitle = "watch $Id"
Write-Host "Watching $Id ($log). Ctrl+C stops watching; the run carries on." -ForegroundColor Cyan
while (-not (Test-Path $log)) { Start-Sleep 2 }
Get-Content -Path $log -Tail 20 -Wait | ForEach-Object {
  $c = $_ -split "`t"
  if ($c.Count -lt 4) { return }
  $time = '        '
  try { $time = ([datetime]$c[0]).ToLocalTime().ToString('HH:mm:ss') } catch { }
  $what = $c[3] -replace '^bench guard: ', ''
  # For MCP calls the reason already reads "<server> <tool>": show just the tool.
  if ($c[2] -eq 'call_mcp_tool' -and $c[1] -ne 'deny') { $what = ($what -split ' ', 2)[-1] }
  $line = '{0}  {1,-14} {2}' -f $time, $c[2], $what
  if ($c[1] -eq 'deny') { Write-Host "$line  [refused]" -ForegroundColor Red }
  elseif ($c[2] -eq 'call_mcp_tool') { Write-Host $line -ForegroundColor Green }
  else { Write-Host $line -ForegroundColor Gray }
}
