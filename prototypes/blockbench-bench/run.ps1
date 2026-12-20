# Blockbench benchmark runner (B-054). See README.md in this folder.
#
#   run.ps1 -Id opus-high-1     one run, in the foreground
#   run.ps1 -Batch 1            the batch's four runs side by side (README "Batches")
#   run.ps1 -Batch 1 -DryRun    print the commands without starting anything
#
# Each run's Blockbench must be up on its port first (setup.ps1 -Launch <slot>, setup.ps1 -Check).
# A run with anything in out/ is refused: rerun under a new ID (suffix r) instead.
param(
  [string]$Id = '',
  # Several runs side by side, e.g. an NPC's two candidates (B-072). With -File, "a,b" arrives as
  # one string, so the list is split on commas below.
  [string[]]$Ids = @(),
  [int]$Batch = 0,
  [string]$Root = "$env:USERPROFILE\blockbench-bench",
  [int]$Minutes = 90,
  [switch]$DryRun,
  [string]$Prompt = 'Read brief.md and do what it says.'  # override only for smoke tests
)
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = (Resolve-Path (Join-Path $here '..\..')).Path
$claude = Join-Path $repo 'tools\claude.ps1'

$batches = @{
  1 = @('opus-high-1', 'fable-high-1', 'neon-high-1', 'carbon-high-1')
  2 = @('opus-xhigh-1', 'fable-xhigh-1', 'neon-xhigh-1', 'carbon-medium-1')
  3 = @('opus-xhigh-2', 'fable-xhigh-2', 'neon-xhigh-2', 'carbon-medium-2')
  4 = @('opus-high-2', 'fable-high-2', 'neon-high-2', 'carbon-high-2')
}

function Test-Port([int]$port) {
  $c = New-Object Net.Sockets.TcpClient
  try { $c.Connect('127.0.0.1', $port); return $true } catch { return $false } finally { $c.Close() }
}

# Returns the file and argument list that start one run.
function Get-RunCommand($meta, [string]$dir) {
  if ($meta.tool -eq 'claude') {
    # Grep too: agy runs have grep_search (parity check, 2026-11-24). The hook confines all of them.
    $allowed = 'mcp__blockbench,Read,Glob,Grep,Write(out/**),Edit(out/**),ListMcpResourcesTool,ReadMcpResourceTool'
    $a = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $claude,
      '-p', $Prompt, '--model', $meta.model, '--effort', $meta.effort,
      '--mcp-config', 'mcp.json', '--strict-mcp-config', '--setting-sources', 'local', '--settings', 'settings.json',
      '--allowedTools', $allowed, '--disallowedTools', 'mcp__blockbench__risky_eval,mcp__blockbench__emulate_clicks',
      '--output-format', 'stream-json', '--verbose')
    return @{ file = 'powershell.exe'; args = $a; log = 'transcript.jsonl' }
  }
  # agy: the effort is part of the model ID; the run's .agents/ holds its MCP server and the guard.
  $a = @('-p', $Prompt, '--model', $meta.model, '--output-format', 'json', '--print-timeout', "$($Minutes)m")
  return @{ file = 'agy'; args = $a; log = 'transcript.json' }
}

# Start-Process joins ArgumentList with spaces and quotes nothing, so quote here.
function Join-Args([string[]]$list) {
  ($list | ForEach-Object { if ($_ -match '[\s"]') { '"' + ($_ -replace '"', '\"') + '"' } else { $_ } }) -join ' '
}

# Every check before anything starts, so a batch never starts half its runs and orphans them.
function Test-RunReady([string]$runId) {
  $dir = Join-Path $Root "runs\$runId"
  $metaPath = Join-Path $dir 'run.json'
  if (-not (Test-Path $metaPath)) { return "No run folder for $runId (run setup.ps1)" }
  $meta = Get-Content $metaPath -Raw | ConvertFrom-Json
  if ((Test-Path (Join-Path $dir 'stderr.log')) -or (Test-Path (Join-Path $dir 'result.json'))) { return "$runId has already run: use a new ID" }
  $subject = if ($meta.subject) { $meta.subject } else { 'tailor' }  # NPC candidates name theirs (B-072)
  if (-not (Test-Path (Join-Path $dir "out\$subject.png"))) { return "$runId has no blank out\$subject.png (run setup.ps1 or npc-setup.ps1)" }
  $need = if ($meta.tool -eq 'claude') { @('mcp.json', 'settings.json') } else { @('.agents\hooks.json', '.agents\bench.json', '.agents\mcp_config.json') }
  foreach ($f in $need) { if (-not (Test-Path (Join-Path $dir $f))) { return "$runId is missing $f (run setup.ps1)" } }
  if (-not $DryRun -and -not (Test-Port $meta.port)) { return "$runId : nothing answers on port $($meta.port) (setup.ps1 -Launch $($meta.slot))" }
  return $null
}

function Start-Run([string]$runId) {
  $dir = Join-Path $Root "runs\$runId"
  $meta = Get-Content (Join-Path $dir 'run.json') -Raw | ConvertFrom-Json
  $cmd = Get-RunCommand $meta $dir
  $argLine = Join-Args $cmd.args
  # Write-Host, not Write-Output: anything output here would become part of the return value.
  if ($DryRun) { Write-Host "$runId (in $dir): $($cmd.file) $argLine"; return $null }
  $started = (Get-Date).ToUniversalTime()
  $p = Start-Process -FilePath $cmd.file -ArgumentList $argLine -WorkingDirectory $dir -NoNewWindow -PassThru `
    -RedirectStandardOutput (Join-Path $dir $cmd.log) -RedirectStandardError (Join-Path $dir 'stderr.log')
  $null = $p.Handle  # without reading the handle now, ExitCode comes back empty later
  Write-Host "$runId started (pid $($p.Id)) at $($started.ToString('o'))"
  return @{ id = $runId; dir = $dir; proc = $p; started = $started }
}

function Wait-Runs($runs) {
  $deadline = (Get-Date).AddMinutes($Minutes + 5)
  foreach ($r in $runs) {
    $left = [Math]::Max(1, [int]($deadline - (Get-Date)).TotalMilliseconds)
    $timedOut = -not $r.proc.WaitForExit($left)
    if ($timedOut) { & taskkill /PID $r.proc.Id /T /F | Out-Null }
    $ended = (Get-Date).ToUniversalTime()
    $result = [ordered]@{
      id = $r.id
      started = $r.started.ToString('o')
      ended = $ended.ToString('o')
      minutes = [Math]::Round(($ended - $r.started).TotalMinutes, 1)
      exitCode = $(if ($timedOut) { $null } else { $r.proc.ExitCode })
      timedOut = $timedOut
      outputs = @(Get-ChildItem (Join-Path $r.dir 'out') | ForEach-Object { $_.Name })
    }
    [IO.File]::WriteAllText((Join-Path $r.dir 'result.json'), ($result | ConvertTo-Json), (New-Object Text.UTF8Encoding($false)))
    Write-Output ("{0}: {1} min, exit {2}{3}, out: {4}" -f $r.id, $result.minutes, $result.exitCode, $(if ($timedOut) { ' (timed out)' } else { '' }), ($result.outputs -join ', '))
  }
}

$ids = if ($Batch) { if (-not $batches.ContainsKey($Batch)) { throw "Batch $Batch doesn't exist (1-4)" }; $batches[$Batch] } elseif ($Ids.Count) { @($Ids | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ }) } elseif ($Id) { @($Id) } else { throw 'Give -Id <run>, -Ids <run,run> or -Batch <1-4>' }
$problems = @($ids | ForEach-Object { Test-RunReady $_ } | Where-Object { $_ })
if ($problems.Count) { $problems | ForEach-Object { Write-Output "not ready: $_" }; Write-Output 'Nothing started.'; exit 1 }
$runs = @()
foreach ($i in $ids) { $r = Start-Run $i; if ($r) { $runs += $r } }
if ($runs.Count) { Wait-Runs $runs }
exit 0
