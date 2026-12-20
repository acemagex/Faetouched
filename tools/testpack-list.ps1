<#
.SYNOPSIS
  Builds the test-pack drop lists from the Mod concepts' `testpack` keys.

.DESCRIPTION
  Reads `testpack: light | test | full` from every enabled Mod concept in
  knowledge/mods/ and the dependencies in reference/mod-meta.json.

  A mod must be in every pack that holds a mod requiring it, so its effective
  tier is the smallest of its own tier and the tiers of the enabled mods that
  hard-depend on it (required_by), repeated until nothing changes. A concept
  whose `testpack` is larger than that is reported, and the run exits 1:
  fix the concept (or run with -Fix, which rewrites the `testpack:` line and
  the "# Test pack" line of each such concept).

  Without -Fix, the drop lists are printed as Markdown, or with -Write they
  replace the part of knowledge/playbooks/test-pack.md between
  "<!-- drop-lists:start -->" and "<!-- drop-lists:end -->".
  Concepts missing `testpack` are reported too (exit 1), and so is a concept
  that isn't `deprecated` but has no enabled jar (its mod disabled or removed);
  such a concept is left out of the tier propagation. An error writes nothing.

  Two kinds of problem are warnings, since the lists don't depend on them
  (B-164): a concept without exactly one "# Test pack" section (none, or more
  than one; its tier is read from the frontmatter), and an enabled jar with no concept (it is not listed, so
  every tier keeps it). They are printed, the lists are still written, and
  the run exits 0; its last line counts the warnings. With -Strict a warning
  counts as an error: nothing is written and the run exits 1.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write
#>
param([switch]$Write, [switch]$Fix, [switch]$Strict)
$ErrorActionPreference = 'Stop'
$root     = Split-Path -Parent $PSScriptRoot
$modsDir  = Join-Path $root 'knowledge\mods'
$playbook = Join-Path $root 'knowledge\playbooks\test-pack.md'
$rank     = @{ light = 0; test = 1; full = 2 }
$names    = @('light', 'test', 'full')

$meta = ConvertFrom-Json ([IO.File]::ReadAllText((Join-Path $root 'reference\mod-meta.json'), [Text.Encoding]::UTF8))
$enabled = @($meta | Where-Object { $_.enabled })

# Concepts: key -> tier, title, integrates.
$concepts = @{}; $problems = @(); $warnings = @()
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
    if (@([regex]::Matches($text, '(?m)^# Test pack\s*$')).Count -ne 1) { $warnings += "$($file.Name): needs exactly one '# Test pack' section" }
    $integ = $null
    $im = [regex]::Match($head, '(?m)^integrates:\s*\[(.*)\]\s*$')
    if ($im.Success) { $integ = @($im.Groups[1].Value -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ }) }
    $title = [regex]::Match($head, '(?m)^title:\s*"?(.*?)"?\s*$').Groups[1].Value
    $concepts[$file.BaseName] = [pscustomobject]@{ key = $file.BaseName; file = $file.FullName; title = $title; own = $tier; tier = $tier; integrates = $integ; jar = ''; name = '' }
}

# Jar -> concept: the concept named after one of the jar's mod IDs, else its Modrinth slug.
# (A group concept such as emi.md lists other mods' IDs too; those mods have their own concepts.)
$keyOfId = @{}; $jarKeys = @{}; $enabledIds = @{}
foreach ($e in $enabled) {
    $key = $null
    foreach ($id in $e.mod_ids) { if ($concepts[$id]) { $key = $id; break } }
    if (-not $key -and $e.modrinth -and $concepts[$e.modrinth.slug]) { $key = $e.modrinth.slug }
    if (-not $key) { $warnings += "no concept for enabled jar $($e.file) (not listed: every tier keeps it)"; continue }
    if ($jarKeys[$key]) { $problems += "two jars on concept ${key}: $($jarKeys[$key]), $($e.file)"; continue }
    $jarKeys[$key] = $e.file
    $concepts[$key].jar = $e.file; $concepts[$key].name = $e.name
    foreach ($id in $e.mod_ids) { $keyOfId[$id] = $key; $enabledIds[$id] = 1 }
    # A container jar (Kotlin for Forge, Connector, MezzConfig) has no mod IDs of its own; it provides what it bundles.
    if (@($e.mod_ids).Count -eq 0) { foreach ($id in $e.bundled_ids) { if ($id) { $keyOfId[$id] = $key; $enabledIds[$id] = 1 } } }
    $keyOfId[$e.name] = $key
}
foreach ($c in $concepts.Values) { if (-not $c.jar) { $problems += "$($c.key).md: not deprecated, but no enabled jar" } }
$dependants = @{}
foreach ($e in $enabled) {
    $key = $null
    foreach ($id in $e.mod_ids) { if ($keyOfId[$id]) { $key = $keyOfId[$id]; break } }
    if (-not $key) { $key = $keyOfId[$e.name] }
    if (-not $key) { continue }
    $dependants[$key] = @($e.required_by | ForEach-Object { $keyOfId[$_] } | Where-Object { $_ -and $_ -ne $key } | Select-Object -Unique)
}

# integrates: enabled pack mod IDs only, never the mod's own.
foreach ($c in $concepts.Values) {
    if ($null -eq $c.integrates) { $problems += "$($c.key).md: no integrates line"; continue }
    foreach ($id in $c.integrates) {
        if (-not $enabledIds[$id]) { $problems += "$($c.key).md: integrates '$id', which is not an enabled mod ID" }
        elseif ($keyOfId[$id] -eq $c.key) { $problems += "$($c.key).md: integrates its own ID '$id'" }
    }
}

# Propagate: a mod is in every pack its dependants are in.
# A concept with no enabled jar (reported above) has no dependants entry, and @($null)
# is a one-item array, so it is skipped here rather than indexing $concepts with $null
# (the crash of 2026-11-20, while ExperienceLib was disabled but its concept stable).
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
        $text = [IO.File]::ReadAllText($c.file, [Text.Encoding]::UTF8)
        # Instance Replace: the static overloads take RegexOptions, not a count.
        $text = ([regex]'(?m)^testpack:\s*\S+').Replace($text, "testpack: $($c.tier)", 1)
        $dep = $concepts[$c.pulledBy]
        $line = "``$($c.tier)``: required by [$($dep.title)](/mods/$($dep.key).md), which is in the $($c.tier) pack."
        $text = ([regex]'(?m)(^# Test pack\r?\n\r?\n)[^\r\n]*').Replace($text, [Text.RegularExpressions.MatchEvaluator]{ param($m) $m.Groups[1].Value + $line }, 1)
        [IO.File]::WriteAllText($c.file, $text, (New-Object Text.UTF8Encoding($false)))
        "fixed: $($c.key) $($c.own) -> $($c.tier) (required by $($c.pulledBy))"
    } else {
        $problems += "$($c.key): testpack $($c.own), but $($c.pulledBy) requires it and is $($c.tier) (run with -Fix)"
    }
}
if ($Strict) { $problems += $warnings; $warnings = @() }
if ($problems) { $problems | ForEach-Object { "error: $_" }; $warnings | ForEach-Object { "warning: $_" }; "testpack-list: $(@($problems).Count) error(s), $(@($warnings).Count) warning(s), nothing written"; exit 1 }
$summary = "testpack-list: $(@($warnings).Count) warning(s)"
if ($Fix) { $warnings | ForEach-Object { "warning: $_" }; $summary; exit 0 }

function List($tiers) {
    $rows = @($concepts.Values | Where-Object { $_.jar -and $tiers -contains $_.tier } | Sort-Object { $_.title })
    $out = @("$($rows.Count) mods:", '')
    foreach ($r in $rows) { $out += "- [$($r.title)](/mods/$($r.key).md) ($($r.tier)): ``$($r.jar)``" }
    $out
}
$counts = ($names | ForEach-Object { $t = $_; "$t $(@($concepts.Values | Where-Object { $_.jar -and $_.tier -eq $t }).Count)" }) -join ', '
$md = @(
    "Generated by ``tools/testpack-list.ps1``; don't edit by hand. Tiers of the $(@($concepts.Values | Where-Object { $_.jar }).Count) enabled mods: $counts."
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
