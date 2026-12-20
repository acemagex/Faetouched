<#
.SYNOPSIS
  Builds the test-pack drop lists from reference/testpack-tiers.json (or legacy knowledge/mods/).

.DESCRIPTION
  Reads `tier` (`light | test | full`) and `integrates` for every enabled mod from
  `reference/testpack-tiers.json` (preferred, Knowledge v2) and resolves hard dependencies
  from `reference/mod-meta.json`. Falls back to scanning `knowledge/mods/*.md` when
  `reference/testpack-tiers.json` is absent (legacy test fixtures).

  A mod must load in every pack that holds a mod requiring it, so its effective tier is
  the smallest of its own tier and the tiers of enabled mods that hard-depend on it
  (`required_by`), repeated until fixed. A mod whose tier is larger than that is reported
  (exit 1); `-Fix` updates its tier in `reference/testpack-tiers.json` (or legacy concept).

  Without `-Fix`, the drop lists are printed as Markdown, or with `-Write` they replace
  the section of `knowledge/generated/testpack-drop-lists.md` (falling back to legacy
  `knowledge/playbooks/test-pack.md` if absent) between `<!-- drop-lists:start -->`
  and `<!-- drop-lists:end -->`.

  Warnings (missing `# Test pack` section in legacy mode, or an enabled jar missing a
  tier entry) still write lists and exit 0 unless `-Strict` is passed.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write
#>
param([switch]$Write, [switch]$Fix, [switch]$Strict)
$ErrorActionPreference = 'Stop'
$root      = Split-Path -Parent $PSScriptRoot
$tiersFile = Join-Path $root 'reference\testpack-tiers.json'
$modsV2Dir = Join-Path $root 'knowledge\technical\mods'
$modsDir   = Join-Path $root 'knowledge\mods'
$genDrop   = Join-Path $root 'knowledge\generated\testpack-drop-lists.md'
$legacyDrop = Join-Path $root 'knowledge\playbooks\test-pack.md'
$playbook  = if (Test-Path $genDrop) { $genDrop } elseif (Test-Path $legacyDrop) { $legacyDrop } else { $genDrop }
$rank      = @{ light = 0; test = 1; full = 2 }
$names     = @('light', 'test', 'full')

$meta = ConvertFrom-Json ([IO.File]::ReadAllText((Join-Path $root 'reference\mod-meta.json'), [Text.Encoding]::UTF8))
$enabled = @($meta | Where-Object { $_.enabled })

# Discover canonical doc link for any mod key
$docLinkOf = @{}
if (Test-Path $modsV2Dir) {
    foreach ($f in Get-ChildItem $modsV2Dir -Recurse -Filter *.md | Where-Object { $_.Name -ne 'index.md' }) {
        $rel = $f.FullName.Substring((Join-Path $root 'knowledge').Length).Replace('\', '/')
        $docLinkOf[$f.BaseName] = $rel
    }
}
$archiveModsDir = Join-Path $root 'knowledge\archive\mods-legacy'
if (Test-Path $archiveModsDir) {
    foreach ($f in Get-ChildItem $archiveModsDir -Filter *.md) {
        if (-not $docLinkOf[$f.BaseName]) { $docLinkOf[$f.BaseName] = "/archive/mods-legacy/$($f.Name)" }
    }
}
$suiteRoot = Join-Path $root 'suite'
if (Test-Path $suiteRoot) {
    foreach ($d in Get-ChildItem $suiteRoot -Directory) {
        if (Test-Path (Join-Path $d.FullName 'docs\index.md')) {
            $docLinkOf[$d.Name] = "../../suite/$($d.Name)/docs/index.md"
        }
    }
}
if (Test-Path (Join-Path $root 'fixes\docs\index.md')) {
    $docLinkOf['faetouched_fixes'] = '../../fixes/docs/index.md'
}

$concepts = @{}; $problems = @(); $warnings = @()
$useJson = Test-Path $tiersFile
$tiersData = $null

if ($useJson) {
    $tiersData = ConvertFrom-Json ([IO.File]::ReadAllText($tiersFile, [Text.Encoding]::UTF8).TrimStart([char]0xFEFF))
    foreach ($prop in $tiersData.mods.PSObject.Properties) {
        $key = $prop.Name
        $m = $prop.Value
        $tier = $m.tier
        if (-not $tier) { $problems += "${key}: no tier in testpack-tiers.json" }
        elseif (-not $rank.ContainsKey($tier)) { $problems += "${key}: tier '$tier' is not light, test or full"; $tier = $null }
        $integ = New-Object System.Collections.Generic.List[string]
        if ($m.integrates) { foreach ($x in @($m.integrates)) { if ($x) { $integ.Add([string]$x) } } }
        $title = if ($m.title) { $m.title } else { $key }
        $link = if ($docLinkOf[$key]) { $docLinkOf[$key] } else { '/generated/mod-catalog.md' }
        $concepts[$key] = [pscustomobject]@{ key = $key; file = $tiersFile; link = $link; title = $title; own = $tier; tier = $tier; integrates = $integ; jar = ''; name = '' }
    }
} elseif (Test-Path $modsDir) {
    foreach ($file in Get-ChildItem $modsDir -Filter *.md | Where-Object { $_.Name -ne 'index.md' }) {
        $text = [IO.File]::ReadAllText($file.FullName, [Text.Encoding]::UTF8).TrimStart([char]0xFEFF)
        $fm = [regex]::Match($text, '(?s)^---\r?\n(.*?)\r?\n---')
        if (-not $fm.Success) { continue }
        $head = $fm.Groups[1].Value
        if ($head -match '(?m)^status:\s*deprecated') { continue }
        $tiers = @([regex]::Matches($head, '(?m)^testpack:\s*(\S+)\s*$') | ForEach-Object { $_.Groups[1].Value })
        $tier = if ($tiers.Count -eq 1) { $tiers[0] } else { $null }
        if ($tiers.Count -gt 1) { $problems += "$($file.Name): more than one testpack line" }
        elseif ($tier -and -not $rank.ContainsKey($tier)) { $problems += "$($file.Name): testpack '$tier' is not light, test or full"; $tier = $null }
        elseif (-not $tier) { $problems += "$($file.Name): no testpack" }
        if (@([regex]::Matches($text, '(?m)^#{1,2} Test pack\s*$')).Count -ne 1) { $warnings += "$($file.Name): needs exactly one '# Test pack' section" }
        $integ = $null
        $im = [regex]::Match($head, '(?m)^integrates:\s*\[(.*)\]\s*$')
        if ($im.Success) { $integ = @($im.Groups[1].Value -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ }) }
        $title = [regex]::Match($head, '(?m)^title:\s*"?(.*?)"?\s*$').Groups[1].Value
        $concepts[$file.BaseName] = [pscustomobject]@{ key = $file.BaseName; file = $file.FullName; link = "/mods/$($file.BaseName).md"; title = $title; own = $tier; tier = $tier; integrates = $integ; jar = ''; name = '' }
    }
}

# Jar -> entry matching
$keyOfId = @{}; $jarKeys = @{}; $enabledIds = @{}
foreach ($e in $enabled) {
    $key = $null
    foreach ($id in $e.mod_ids) { if ($concepts[$id]) { $key = $id; break } }
    if (-not $key -and $e.modrinth -and $concepts[$e.modrinth.slug]) { $key = $e.modrinth.slug }
    if (-not $key) { $warnings += "no tier entry for enabled jar $($e.file) (not listed: every tier keeps it)"; continue }
    if ($jarKeys[$key]) { $problems += "two jars on key ${key}: $($jarKeys[$key]), $($e.file)"; continue }
    $jarKeys[$key] = $e.file
    $concepts[$key].jar = $e.file; $concepts[$key].name = $e.name
    foreach ($id in $e.mod_ids) { $keyOfId[$id] = $key; $enabledIds[$id] = 1 }
    if (@($e.mod_ids).Count -eq 0) { foreach ($id in $e.bundled_ids) { if ($id) { $keyOfId[$id] = $key; $enabledIds[$id] = 1 } } }
    $keyOfId[$e.name] = $key
}
foreach ($c in $concepts.Values) { if (-not $c.jar) { $problems += "$($c.key): listed in tiers, but no enabled jar" } }

$dependants = @{}
foreach ($e in $enabled) {
    $key = $null
    foreach ($id in $e.mod_ids) { if ($keyOfId[$id]) { $key = $keyOfId[$id]; break } }
    if (-not $key) { $key = $keyOfId[$e.name] }
    if (-not $key) { continue }
    $dependants[$key] = @($e.required_by | ForEach-Object { $keyOfId[$_] } | Where-Object { $_ -and $_ -ne $key } | Select-Object -Unique)
}

# Validate integrates (enabled mod IDs only, never own ID)
foreach ($c in $concepts.Values) {
    if ($null -eq $c.integrates) { $problems += "$($c.key): no integrates list"; continue }
    foreach ($id in $c.integrates) {
        if (-not $enabledIds[$id]) { $problems += "$($c.key): integrates '$id', which is not an enabled mod ID" }
        elseif ($keyOfId[$id] -eq $c.key) { $problems += "$($c.key): integrates its own ID '$id'" }
    }
}

# Propagate required_by tiers downward
do {
    $changed = $false
    foreach ($c in $concepts.Values) {
        if (-not $c.tier -or -not $c.jar) { continue }
        foreach ($d in @($dependants[$c.key] | Where-Object { $_ -and $concepts[$_] })) {
            $dt = $concepts[$d].tier
            if ($dt -and $rank[$dt] -lt $rank[$c.tier]) { $c.tier = $dt; $c | Add-Member -Force NoteProperty pulledBy $d; $changed = $true }
        }
    }
} while ($changed)

$pulled = @($concepts.Values | Where-Object { $_.own -and $_.tier -ne $_.own } | Sort-Object key)
foreach ($c in $pulled) {
    if ($Fix) {
        $dep = $concepts[$c.pulledBy]
        if ($useJson) {
            $tiersData.mods.($c.key).tier = $c.tier
            $tiersData.mods.($c.key).reason = "``$($c.tier)``: required by $($dep.title), which is in the $($c.tier) pack."
        } else {
            $text = [IO.File]::ReadAllText($c.file, [Text.Encoding]::UTF8)
            $text = ([regex]'(?m)^testpack:\s*\S+').Replace($text, "testpack: $($c.tier)", 1)
            $line = "``$($c.tier)``: required by [$($dep.title)]($($dep.link)), which is in the $($c.tier) pack."
            $text = ([regex]'(?m)(^#{1,2} Test pack\r?\n\r?\n)[^\r\n]*').Replace($text, [Text.RegularExpressions.MatchEvaluator]{ param($m) $m.Groups[1].Value + $line }, 1)
            [IO.File]::WriteAllText($c.file, $text, (New-Object Text.UTF8Encoding($false)))
        }
        "fixed: $($c.key) $($c.own) -> $($c.tier) (required by $($c.pulledBy))"
    } else {
        $problems += "$($c.key): tier $($c.own), but $($c.pulledBy) requires it and is $($c.tier) (run with -Fix)"
    }
}
if ($Fix -and $useJson -and $pulled.Count -gt 0) {
    $tiersData.counts.light = @($concepts.Values | Where-Object { $_.jar -and $_.tier -eq 'light' }).Count
    $tiersData.counts.test  = @($concepts.Values | Where-Object { $_.jar -and $_.tier -eq 'test' }).Count
    $tiersData.counts.full  = @($concepts.Values | Where-Object { $_.jar -and $_.tier -eq 'full' }).Count
    [IO.File]::WriteAllText($tiersFile, (($tiersData | ConvertTo-Json -Depth 6) + "`n"), (New-Object Text.UTF8Encoding($false)))
}

if ($Strict) { $problems += $warnings; $warnings = @() }
if ($problems) { $problems | ForEach-Object { "error: $_" }; $warnings | ForEach-Object { "warning: $_" }; "testpack-list: $(@($problems).Count) error(s), $(@($warnings).Count) warning(s), nothing written"; exit 1 }
$summary = "testpack-list: $(@($warnings).Count) warning(s)"
if ($Fix) { $warnings | ForEach-Object { "warning: $_" }; $summary; exit 0 }

function List($tiers) {
    $rows = @($concepts.Values | Where-Object { $_.jar -and $tiers -contains $_.tier } | Sort-Object { $_.title })
    $out = @("$($rows.Count) mods:", '')
    foreach ($r in $rows) { $out += "- [$($r.title)]($($r.link)) ($($r.tier)): ``$($r.jar)``" }
    $out
}
$counts = ($names | ForEach-Object { $t = $_; "$t $(@($concepts.Values | Where-Object { $_.jar -and $_.tier -eq $t }).Count)" }) -join ', '
$md = @(
    "Generated by ``tools/testpack-list.ps1`` from ``reference/testpack-tiers.json``; don't edit by hand. Tiers of the $(@($concepts.Values | Where-Object { $_.jar }).Count) enabled mods: $counts."
    ''
    '## Disable for the test pack (tier full)'
    ''
) + (List @('full')) + @(
    ''
    '## Disable for the light pack (tiers test and full)'
    ''
) + (List @('test', 'full'))

if ($Write) {
    $text = [IO.File]::ReadAllText($playbook, [Text.Encoding]::UTF8)
    $start = '<!-- drop-lists:start -->'; $end = '<!-- drop-lists:end -->'
    $i = $text.IndexOf($start, [StringComparison]::Ordinal); $j = $text.IndexOf($end, [StringComparison]::Ordinal)
    if ($i -lt 0 -or $j -lt $i) { throw "markers not found in $playbook" }
    $nl = [string][char]10
    $text = $text.Substring(0, $i + $start.Length) + $nl + ($md -join $nl) + $nl + $text.Substring($j)
    [IO.File]::WriteAllText($playbook, $text, (New-Object Text.UTF8Encoding($false)))
    "Wrote drop lists to $playbook ($counts)"
} else {
    $md
}
$warnings | ForEach-Object { "warning: $_" }
$summary
