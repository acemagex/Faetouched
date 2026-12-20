# Blockbench benchmark setup (B-054). See README.md in this folder.
#
#   setup.ps1                  make the bench root: profiles (copied from the author's
#                              Blockbench profile), the guard and all 16 run folders
#   setup.ps1 -Launch opus     start that slot's Blockbench on its own profile
#   setup.ps1 -Check           report each slot's profile and whether its port answers
#
# Never deletes anything: a profile or run folder that already exists is left as it is.
param(
  [string]$Root = "$env:USERPROFILE\blockbench-bench",
  [string]$Launch = '',
  [switch]$Check
)
$ErrorActionPreference = 'Stop'

$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = (Resolve-Path (Join-Path $here '..\..')).Path
$exe = 'C:\Program Files\Blockbench\Blockbench.exe'
$sourceProfile = Join-Path $env:APPDATA 'Blockbench'

$slots = [ordered]@{
  opus   = @{ port = 3101; tool = 'claude'; models = @{ high = 'claude-opus-5-5';  xhigh = 'claude-opus-5-5' } }
  fable  = @{ port = 3102; tool = 'claude'; models = @{ high = 'claude-fable-5-2'; xhigh = 'claude-fable-5-2' } }
  neon   = @{ port = 3103; tool = 'agy';    models = @{ high = 'gemini-4-neon-high'; xhigh = 'gemini-4-neon-xhigh' } }
  carbon = @{ port = 3104; tool = 'agy';    models = @{ medium = 'gemini-4-carbon-medium'; high = 'gemini-4-carbon-high' } }
}

function Get-ProfilePath([string]$slot) { Join-Path $Root "profiles\$slot" }

function Test-Port([int]$port) {
  $c = New-Object Net.Sockets.TcpClient
  try { $c.Connect('127.0.0.1', $port); return $true } catch { return $false } finally { $c.Close() }
}

if ($Check) {
  foreach ($s in $slots.Keys) {
    $p = Get-ProfilePath $s
    $port = $slots[$s].port
    $state = if (Test-Path $p) { 'profile ok' } else { 'no profile' }
    $listen = if (Test-Port $port) { 'answering' } else { 'closed' }
    Write-Output ("{0,-7} port {1}: {2}, {3}" -f $s, $port, $state, $listen)
  }
  exit 0
}

if ($Launch) {
  if (-not $slots.Contains($Launch)) { throw "Unknown slot '$Launch' (opus, fable, neon, carbon)" }
  $p = Get-ProfilePath $Launch
  if (-not (Test-Path $p)) { throw "No profile for $Launch at $p : run setup.ps1 first" }
  # Started in its profile folder, so a relative path Blockbench resolves never lands in the repo.
  Start-Process -FilePath $exe -ArgumentList @('--userData', "`"$p`"") -WorkingDirectory $p
  Write-Output "Started Blockbench for $Launch (profile $p). Its MCP port should be $($slots[$Launch].port)."
  exit 0
}

# --- Make the bench root ---
New-Item -ItemType Directory -Force (Join-Path $Root 'profiles') | Out-Null
New-Item -ItemType Directory -Force (Join-Path $Root 'runs') | Out-Null

# Profiles: the author's profile without its caches and backups.
$skip = @('Cache', 'Code Cache', 'GPUCache', 'DawnGraphiteCache', 'DawnWebGPUCache', 'backups', 'thumbnails', 'blob_storage', 'Session Storage')
foreach ($s in $slots.Keys) {
  $p = Get-ProfilePath $s
  if (Test-Path $p) { Write-Output "profile $s exists, left as it is"; continue }
  if (Get-Process -Name Blockbench -ErrorAction SilentlyContinue) {
    throw 'Blockbench is running: close it first, so the profile is copied in a settled state.'
  }
  $out = robocopy $sourceProfile $p /E /XD @skip /NFL /NDL /NJH /NJS /NP
  if ($LASTEXITCODE -ge 8) { throw "robocopy failed for $s (exit $LASTEXITCODE): $out" }
  Write-Output "profile $s copied"
}

Copy-Item (Join-Path $here 'bench-guard.js') (Join-Path $Root 'bench-guard.js') -Force
$guard = (Join-Path $Root 'bench-guard.js') -replace '\\', '/'

$refDir = Join-Path $repo 'art\blockbench\npcs'
$utf8 = New-Object Text.UTF8Encoding($false)

foreach ($s in $slots.Keys) {
  $slot = $slots[$s]
  foreach ($effort in $slot.models.Keys) {
    foreach ($n in 1, 2) {
      $id = "$s-$effort-$n"
      $dir = Join-Path $Root "runs\$id"
      # A run that has started (run.ps1 wrote its stderr.log or result.json) is never touched again.
      # out/ is no sign: it starts with the blank tailor.png.
      $begun = (Test-Path (Join-Path $dir 'stderr.log')) -or (Test-Path (Join-Path $dir 'result.json'))
      if ($begun) { Write-Output "run $id has started, left as it is"; continue }
      $fresh = -not (Test-Path $dir)
      New-Item -ItemType Directory -Force (Join-Path $dir 'reference') | Out-Null
      New-Item -ItemType Directory -Force (Join-Path $dir 'out') | Out-Null
      # Inputs and configs are rewritten, so a fix to the brief or the wiring reaches runs not yet started.
      Copy-Item (Join-Path $here 'brief.md') (Join-Path $dir 'brief.md') -Force
      Copy-Item (Join-Path $refDir 'reference\tailor.png') (Join-Path $dir 'reference\tailor.png') -Force
      Copy-Item (Join-Path $refDir 'reference\smith.png') (Join-Path $dir 'reference\smith.png') -Force
      # The Smith with its texture link repointed into reference/, and a blank out/tailor.png.
      $prep = node (Join-Path $here 'prep-run.js') $dir $repo 2>&1
      if ($LASTEXITCODE -ne 0) { throw "prep-run.js failed for $id : $prep" }
      $meta = [ordered]@{ id = $id; slot = $s; tool = $slot.tool; model = $slot.models[$effort]; effort = $effort; port = $slot.port }
      [IO.File]::WriteAllText((Join-Path $dir 'run.json'), ($meta | ConvertTo-Json), $utf8)
      if ($slot.tool -eq 'claude') {
        $mcp = '{ "mcpServers": { "blockbench": { "type": "http", "url": "http://localhost:' + $slot.port + '/bb-mcp" } } }'
        [IO.File]::WriteAllText((Join-Path $dir 'mcp.json'), $mcp, $utf8)
        # The same guard as the Gemini runs, as a Claude Code PreToolUse hook (loaded with --settings).
        $settings = '{ "hooks": { "PreToolUse": [ { "matcher": "*", "hooks": [ { "type": "command", "command": "node ' + $guard + '", "timeout": 15 } ] } ] } }'
        [IO.File]::WriteAllText((Join-Path $dir 'settings.json'), $settings, $utf8)
      } else {
        New-Item -ItemType Directory -Force (Join-Path $dir '.agents') | Out-Null
        $hooks = '{ "bench-guard": { "PreToolUse": [ { "matcher": "*", "hooks": [ { "type": "command", "command": "node ' + $guard + '", "timeout": 15 } ] } ] } }'
        [IO.File]::WriteAllText((Join-Path $dir '.agents\hooks.json'), $hooks, $utf8)
        [IO.File]::WriteAllText((Join-Path $dir '.agents\bench.json'), ('{ "server": "blockbench_' + $s + '" }'), $utf8)
        # agy reads a workspace's .agents/mcp_config.json, so the run sees only its own server
        # (agy --settings refuses "mcpServers"; checked 2026-11-24).
        $agyMcp = '{ "mcpServers": { "blockbench_' + $s + '": { "serverUrl": "http://localhost:' + $slot.port + '/bb-mcp" } } }'
        [IO.File]::WriteAllText((Join-Path $dir '.agents\mcp_config.json'), $agyMcp, $utf8)
      }
      Write-Output ("run $id " + $(if ($fresh) { 'made' } else { 'updated' }))
    }
  }
}
Write-Output "Bench root ready: $Root"
Write-Output 'Next, for a newly copied profile, one slot at a time with only it running: setup.ps1 -Launch <slot>; set Settings > General > MCP Server Port to its port (type it, press Enter); File > Recent > Clear Recent Files (the copy lists the repo models opened last); close it normally; start it again; setup.ps1 -Check.'
exit 0  # robocopy leaves $LASTEXITCODE at 1 (files copied) on success
