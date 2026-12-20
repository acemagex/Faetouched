# Runs the benchmark two runs at a time, one per model of a pair, side by side (B-054).
#   rounds.ps1 -Pair gemini -Rounds 1        Neon and Carbon, round 1 only
#   rounds.ps1 -Pair claude -Rounds 2,3,4    Opus and Fable
#   rounds.ps1 -Pair gemini -Ids carbon-high-2r   one or two named runs as a single round (reruns)
# Before each round: checks every run is ready (nothing is restarted or written for a run
# that has started), restarts the pair's two Blockbench copies (killed, since the last run
# leaves its project open and a normal close would stop at the save prompt), waits for their
# ports. Gemini: reads agy's meter before and after, and stops if the five-hour window has
# under -MinFiveHour percent left (default 45). Claude: no gate here (headless runs report to
# no meter this script can read); the calling session checks the app's usage between rounds.
# Log: C:\Users\Ace\blockbench-bench\<pair>-rounds.log
param(
  [Parameter(Mandatory = $true)][ValidateSet('gemini', 'claude')][string]$Pair,
  [int[]]$Rounds = @(1, 2, 3, 4),
  [string[]]$Ids = @(),
  [int]$MinFiveHour = 45
)
$ErrorActionPreference = 'Stop'
# The Claude pair has no meter gate here, so it never runs every round by default: the
# calling session reads the app's usage (Fable's own allowance included) between rounds.
if ($Pair -eq 'claude' -and -not $PSBoundParameters.ContainsKey('Rounds') -and -not $Ids.Count) { throw 'With -Pair claude, name the rounds (-Rounds 1) or runs (-Ids): there is no meter gate for it here' }
$bench = Split-Path -Parent $MyInvocation.MyCommand.Path
$log = "C:\Users\Ace\blockbench-bench\$Pair-rounds.log"
# The README's batches, split by pair (ABBA order, so drift over time falls on both efforts).
$pairs = @{
  gemini = @{ slots = @('neon', 'carbon'); ports = @(3103, 3104)
    plan = @{ 1 = @('neon-high-1', 'carbon-high-1'); 2 = @('neon-xhigh-1', 'carbon-medium-1'); 3 = @('neon-xhigh-2', 'carbon-medium-2'); 4 = @('neon-high-2', 'carbon-high-2') } }
  claude = @{ slots = @('opus', 'fable'); ports = @(3101, 3102)
    plan = @{ 1 = @('opus-high-1', 'fable-high-1'); 2 = @('opus-xhigh-1', 'fable-xhigh-1'); 3 = @('opus-xhigh-2', 'fable-xhigh-2'); 4 = @('opus-high-2', 'fable-high-2') } }
}
$cfg = $pairs[$Pair]
$plan = $cfg.plan

function Write-Log([string]$m) { $line = "$((Get-Date).ToUniversalTime().ToString('o')) $m"; Add-Content -Path $log -Value $line; Write-Output $line }
function Test-Port([int]$port) { $c = New-Object Net.Sockets.TcpClient; try { $c.Connect('127.0.0.1', $port); $true } catch { $false } finally { $c.Close() } }
function Get-Usage {
  if ($Pair -ne 'gemini') { return 'not read here (check the app usage card)' }
  $env:MSYS_NO_PATHCONV = '1'
  # A stderr line from agy must not stop the driver (5.1 with Stop): read it as text.
  $u = ''
  try { $ErrorActionPreference = 'Continue'; $u = agy -p "/usage" 2>&1 | Out-String } catch { $u = '' }
  return ($u -split "`n" | Where-Object { $_ -match '^Gemini' } | ForEach-Object { $_.Trim() }) -join ' ; '
}
# The same readiness rule as run.ps1's Test-RunReady, checked before anything restarts:
# a run that has started is never touched again (its runner logs included).
function Test-Ready([string]$id) {
  $d = "C:\Users\Ace\blockbench-bench\runs\$id"
  if (-not (Test-Path "$d\run.json")) { return "$id has no run folder" }
  if ((Test-Path "$d\stderr.log") -or (Test-Path "$d\result.json") -or (Test-Path "$d\runner.log")) { return "$id has already run" }
  if (-not (Test-Path "$d\out\tailor.png")) { return "$id has no blank out\tailor.png" }
  return $null
}
function Restart-Slots {
  foreach ($slot in $cfg.slots) {
    Get-CimInstance Win32_Process -Filter "Name='Blockbench.exe'" | Where-Object { $_.CommandLine -match "profiles\\$slot" -and $_.CommandLine -notmatch '--type=' } |
      ForEach-Object { & taskkill /PID $_.ProcessId /T /F | Out-Null }
  }
  Start-Sleep 4
  foreach ($slot in $cfg.slots) { & "$bench\setup.ps1" -Launch $slot | Out-Null }
  $deadline = (Get-Date).AddSeconds(90)
  $up = { ($cfg.ports | Where-Object { -not (Test-Port $_) }).Count -eq 0 }
  while ((Get-Date) -lt $deadline -and -not (& $up)) { Start-Sleep 3 }
  if (-not (& $up)) { throw "A $Pair Blockbench copy did not come up on its port ($($cfg.ports -join ', '))" }
}

if ($Ids.Count) {
  # One run per slot at a time: two runs of one slot would share its port.
  $slotsOf = $Ids | ForEach-Object { ($_ -split '-')[0] }
  if (@($slotsOf | Sort-Object -Unique).Count -ne $slotsOf.Count -or ($slotsOf | Where-Object { $_ -notin $cfg.slots })) { throw "-Ids takes at most one run per $Pair slot ($($cfg.slots -join ', ')): $($Ids -join ', ')" }
  $plan[0] = $Ids; $Rounds = @(0)
}
$ran = @()
foreach ($r in $Rounds) {
  $roundIds = $plan[$r]  # not $ids: PowerShell names ignore case, so it would overwrite -Ids
  if (-not $roundIds) { Write-Log "round $r skipped: not in the $Pair plan"; continue }
  $problems = @($roundIds | ForEach-Object { Test-Ready $_ } | Where-Object { $_ })
  if ($problems.Count) { Write-Log "round $r skipped, nothing restarted: $($problems -join '; ')"; continue }
  Write-Log "round $r ($($roundIds -join ', ')): restarting Blockbench copies"
  Restart-Slots
  $before = Get-Usage
  Write-Log "round $r usage before: $before"
  if ($Pair -eq 'gemini') {
    # The two pairs measured cleanly on 2026-11-24 cost 30 and 40-41% of the five-hour window; at 32% left, round 4
    # started under the old 20% cutoff and carbon-high-2 hit RESOURCE_EXHAUSTED before saving.
    if ($before -notmatch 'Five Hour Limit Remaining\s+(\d+)%') { Write-Log "round $r skipped: the Gemini meter couldn't be read"; break }
    if ([int]$Matches[1] -lt $MinFiveHour) { Write-Log "round $r skipped: Gemini five-hour window under $MinFiveHour%"; break }
  }
  $ran += $r
  $procs = foreach ($id in $roundIds) {
    Start-Process powershell.exe -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$bench\run.ps1`" -Id $id" -PassThru -WindowStyle Hidden `
      -RedirectStandardOutput "C:\Users\Ace\blockbench-bench\runs\$id\runner.log" -RedirectStandardError "C:\Users\Ace\blockbench-bench\runs\$id\runner.err"
  }
  foreach ($p in $procs) { $null = $p.Handle }
  Write-Log "round $r started: $($roundIds -join ', ')"
  foreach ($p in $procs) { $p.WaitForExit() }
  foreach ($id in $roundIds) {
    $res = Get-Content "C:\Users\Ace\blockbench-bench\runs\$id\result.json" -Raw -ErrorAction SilentlyContinue
    Write-Log "round $r $id result: $(if ($res) { ($res -replace '\s+', ' ') } else { 'no result.json: ' + (Get-Content "C:\Users\Ace\blockbench-bench\runs\$id\runner.log" -Raw -ErrorAction SilentlyContinue) })"
  }
  Write-Log "round $r usage after: $(Get-Usage)"
}
Write-Log "done: rounds run: $(if ($ran.Count) { $ran -join ', ' } else { 'none' })"
