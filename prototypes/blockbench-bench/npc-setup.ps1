# Two candidate runs for one Profession NPC (B-072). See README.md in this folder, "NPC candidates".
#
#   npc-setup.ps1 -Subject smith     make runs\npc-smith-a (neon slot, port 3103) and
#                                    runs\npc-smith-b (carbon slot, port 3104), both Gemini Neon xhigh
#
# Each run gets npc-brief.md filled in for its subject, the subject's Midjourney reference and a
# blank out/<subject>.png; no cast model (the author's call, 2026-11-25). The guard and the
# Blockbench profiles are the benchmark's (setup.ps1 made them). Never deletes anything, and a
# run that has started is never touched again.
#
# Then: setup.ps1 -Launch neon; setup.ps1 -Launch carbon; setup.ps1 -Check;
#       run.ps1 -Ids npc-smith-a,npc-smith-b
param(
  [Parameter(Mandatory = $true)][string]$Subject,
  [string]$Root = "$env:USERPROFILE\blockbench-bench"
)
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = (Resolve-Path (Join-Path $here '..\..')).Path
# The references live in the main folder too, but a worktree has them in git: read the repo's own.
$refDir = Join-Path $repo 'art\blockbench\npcs\reference'

$names = @{
  alchemist = 'Alchemist'; artificer = 'Artificer'; cultivator = 'Cultivator'; enchanter = 'Enchanter'
  mason = 'Mason'; metallurgist = 'Metallurgist'; prospector = 'Prospector'; smith = 'Smith'
}
if (-not $names.ContainsKey($Subject)) { throw "Unknown subject '$Subject' ($(($names.Keys | Sort-Object) -join ', '))" }

$ref = Get-ChildItem $refDir -File | Where-Object { $_.BaseName -eq $Subject } | Select-Object -First 1
if (-not $ref) { throw "No reference picture for $Subject in $refDir" }
# The runs get a PNG: Gemini read PNG and JPEG images in the benchmark, and webp (the Mason's and
# the Prospector's references) is untested there. Windows' own WIC decoder converts it.
$refName = $Subject + '.png'
function Copy-Reference([string]$dest) {
  if ($ref.Extension -eq '.png') { Copy-Item $ref.FullName $dest -Force; return }
  Add-Type -AssemblyName PresentationCore
  $in = [IO.File]::OpenRead($ref.FullName)
  try {
    $dec = [Windows.Media.Imaging.BitmapDecoder]::Create($in, [Windows.Media.Imaging.BitmapCreateOptions]::PreservePixelFormat, [Windows.Media.Imaging.BitmapCacheOption]::OnLoad)
    $enc = New-Object Windows.Media.Imaging.PngBitmapEncoder
    $enc.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($dec.Frames[0]))
    $o = [IO.File]::Create($dest)
    try { $enc.Save($o) } finally { $o.Close() }
  } finally { $in.Close() }
}

$bones = '`head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg`'
$wingPivots = ''
if ($Subject -eq 'artificer') {
  # Easy NPC's winged_humanoid_still requires the two wing bones (custom-npcs playbook, "Bones");
  # the legs stay as extra bones, which EME allows, as the first round's Artificer kept them.
  $bones = $bones + ', `left_wing`, `right_wing`'
  $wingPivots = ', the wing roots for the wings'
}
$brief = (Get-Content (Join-Path $here 'npc-brief.md') -Raw -Encoding utf8)
$brief = $brief.Replace('{{NAME}}', $names[$Subject]).Replace('{{ID}}', $Subject).Replace('{{EXT}}', 'png')
$brief = $brief.Replace('{{BONES}}', $bones).Replace('{{WING_PIVOTS}}', $wingPivots)
if ($brief -match '\{\{') { throw 'npc-brief.md has a placeholder this script does not fill' }

$guard = (Join-Path $Root 'bench-guard.js') -replace '\\', '/'
if (-not (Test-Path (Join-Path $Root 'bench-guard.js'))) { throw "No guard at $Root (run setup.ps1 first)" }
Copy-Item (Join-Path $here 'bench-guard.js') (Join-Path $Root 'bench-guard.js') -Force
$utf8 = New-Object Text.UTF8Encoding($false)

$runs = [ordered]@{ a = @{ slot = 'neon'; port = 3103 }; b = @{ slot = 'carbon'; port = 3104 } }
foreach ($k in $runs.Keys) {
  $slot = $runs[$k].slot; $port = $runs[$k].port
  $id = "npc-$Subject-$k"
  $dir = Join-Path $Root "runs\$id"
  if ((Test-Path (Join-Path $dir 'stderr.log')) -or (Test-Path (Join-Path $dir 'result.json'))) { Write-Output "run $id has started, left as it is"; continue }
  New-Item -ItemType Directory -Force (Join-Path $dir 'reference') | Out-Null
  New-Item -ItemType Directory -Force (Join-Path $dir 'out') | Out-Null
  [IO.File]::WriteAllText((Join-Path $dir 'brief.md'), $brief, $utf8)
  Copy-Reference (Join-Path $dir "reference\$refName")
  $prep = node (Join-Path $here 'prep-run.js') $dir $repo $Subject --no-cast 2>&1
  if ($LASTEXITCODE -ne 0) { throw "prep-run.js failed for $id : $prep" }
  $meta = [ordered]@{ id = $id; subject = $Subject; slot = $slot; tool = 'agy'; model = 'gemini-4-neon-xhigh'; effort = 'xhigh'; port = $port }
  [IO.File]::WriteAllText((Join-Path $dir 'run.json'), ($meta | ConvertTo-Json), $utf8)
  New-Item -ItemType Directory -Force (Join-Path $dir '.agents') | Out-Null
  $hooks = '{ "bench-guard": { "PreToolUse": [ { "matcher": "*", "hooks": [ { "type": "command", "command": "node ' + $guard + '", "timeout": 15 } ] } ] } }'
  [IO.File]::WriteAllText((Join-Path $dir '.agents\hooks.json'), $hooks, $utf8)
  [IO.File]::WriteAllText((Join-Path $dir '.agents\bench.json'), ('{ "server": "blockbench_' + $slot + '" }'), $utf8)
  $agyMcp = '{ "mcpServers": { "blockbench_' + $slot + '": { "serverUrl": "http://localhost:' + $port + '/bb-mcp" } } }'
  [IO.File]::WriteAllText((Join-Path $dir '.agents\mcp_config.json'), $agyMcp, $utf8)
  Write-Output "run $id ready ($slot, port $port)"
}
exit 0
