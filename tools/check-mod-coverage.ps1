<#
.SYNOPSIS
  Checks that every mod in reference/modlist.csv has its own Mod concept in knowledge/mods/.

.DESCRIPTION
  A mod row counts as covered by a concept (type: Mod) when either
    - the concept's `resource` names the row's project (Modrinth project ID or slug,
      or CurseForge project ID), or
    - the first key of the concept's `mods` mapping is one of the row's mod IDs.
  Also reports disabled mods whose concept isn't `deprecated`, and enabled mods
  whose concept is. Exits with code 1 if anything is wrong, or if the mod list
  has no mods (nothing checked is not a pass).
  Also warns (without failing) about each enabled mod whose required dependency,
  as read from its jar by tools/mod-meta.ps1 (`requires` in reference/mod-meta.json,
  already minus the IDs it bundles), is not provided by an enabled row of the mod
  list: one of its mod IDs, or an ID bundled inside its jar. Modrinth's dependency
  list can leave one out (Multiblocked2 without LDLib2, 2026-11-20). Enabled mods
  that mod-meta.json doesn't list yet (new or updated jars) are named as unchecked.
  Kept separate from check-knowledge.ps1, which mirrors the okf-knowledge plugin's lint.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\check-mod-coverage.ps1
#>
$ErrorActionPreference = 'Stop'
$root    = Split-Path -Parent $PSScriptRoot
$modsDir = Join-Path $root 'knowledge\mods'
$rows    = @(Import-Csv -Encoding UTF8 (Join-Path $root 'reference\modlist.csv'))
# Nothing to check is not a pass.
if ($rows.Count -eq 0) {
    'No mods found in reference\modlist.csv, so nothing was checked. Run tools\modlist.ps1 first.'
    exit 1
}
$metaFile = Join-Path $root 'reference\mod-meta.json'
$slugs = @{}
$metaByFile = @{}
if (Test-Path $metaFile) {
    $meta = ConvertFrom-Json ([IO.File]::ReadAllText($metaFile, [Text.Encoding]::UTF8))
    foreach ($m in $meta) {
        if ($m.modrinth) { $slugs[$m.file] = $m.modrinth.slug }
        $metaByFile[$m.file] = $m
    }
}

# Required dependencies of enabled mods that no enabled mod provides (warnings only).
# Platform IDs aren't jars in the mods folder; mod-meta.ps1 already drops most of them.
$platform = @('minecraft', 'neoforge', 'forge', 'fml', 'javafml', 'lowcodefml', 'java', 'fabricloader', 'fabric-loader')
$depWarnings = New-Object System.Collections.Generic.List[string]
if (-not (Test-Path $metaFile)) {
    $depWarnings.Add('reference\mod-meta.json not found, so required dependencies were not checked. Run tools\mod-meta.ps1.')
} else {
    $provided = @{}   # mod ID -> 1, from enabled rows (their IDs and the IDs bundled in their jars)
    $disabledBy = @{} # mod ID -> file of a disabled row that would provide it
    foreach ($row in $rows) {
        $ids = @($row.mod_ids -split ' ' | Where-Object { $_ })
        $m = $metaByFile[$row.file]
        if ($m) { $ids += @($m.bundled_ids | Where-Object { $_ }) }
        foreach ($id in $ids) {
            if ($row.enabled -eq 'True') { $provided[$id] = 1 } elseif (-not $disabledBy[$id]) { $disabledBy[$id] = $row.file }
        }
    }
    foreach ($row in $rows) {
        if ($row.enabled -ne 'True') { continue }
        $m = $metaByFile[$row.file]
        if (-not $m) { $depWarnings.Add("$($row.name) ($($row.file)): not in reference\mod-meta.json, so its dependencies were not checked; run tools\mod-meta.ps1"); continue }
        foreach ($dep in @($m.requires | Where-Object { $_ })) {
            if ($platform -contains $dep -or $provided[$dep]) { continue }
            $why = if ($disabledBy[$dep]) { "disabled ($($disabledBy[$dep]))" } else { 'missing' }
            $depWarnings.Add("$($row.name) ($($row.file)) requires $dep, which is $why")
        }
    }
}
foreach ($w in $depWarnings) { "  warning: $w" }

$concepts = foreach ($file in Get-ChildItem $modsDir -Filter *.md | Where-Object { $_.Name -ne 'index.md' }) {
    $text = [IO.File]::ReadAllText($file.FullName, [Text.Encoding]::UTF8)
    $fm = [regex]::Match($text, '\A---\r?\n(.*?)\r?\n---', 'Singleline').Groups[1].Value
    if ($fm -notmatch '(?m)^type:\s*Mod\s*$') { continue }
    $first = [regex]::Match($fm, '(?m)^mods:\s*\{\s*([A-Za-z0-9_.-]+)\s*:')
    [pscustomobject]@{
        Name     = $file.Name
        Resource = [regex]::Match($fm, '(?m)^resource:\s*(\S+)').Groups[1].Value
        FirstId  = $first.Groups[1].Value
        Status   = [regex]::Match($fm, '(?m)^status:\s*(\S+)').Groups[1].Value
    }
}

$problems = New-Object System.Collections.Generic.List[string]
foreach ($row in $rows) {
    $ids = @($row.mod_ids -split ' ' | Where-Object { $_ })
    $keys = @($row.project_id, $slugs[$row.file]) | Where-Object { $_ }
    $match = @($concepts | Where-Object {
        $c = $_
        ($c.FirstId -and $ids -contains $c.FirstId -and -not ($row.enabled -ne 'True' -and @($rows | Where-Object { $_.enabled -eq 'True' -and ($_.mod_ids -split ' ') -contains $c.FirstId }).Count)) -or
        @($keys | Where-Object { $c.Resource -match "/$([regex]::Escape($_))/?$" }).Count
    })
    if (-not $match) { $problems.Add("no concept for $($row.name) ($($row.file))"); continue }
    $enabled = $row.enabled -eq 'True'
    foreach ($c in $match) {
        if (-not $enabled -and $c.Status -ne 'deprecated') { $problems.Add("$($c.Name): $($row.name) is disabled but the concept is $($c.Status)") }
        if ($enabled -and $c.Status -eq 'deprecated') { $problems.Add("$($c.Name): $($row.name) is enabled but the concept is deprecated") }
    }
}

if ($problems.Count) {
    $problems | ForEach-Object { "  $_" }
    "{0} problem(s) found." -f $problems.Count
    exit 1
}
$note = if ($depWarnings.Count) { ", {0} dependency warning(s)" -f $depWarnings.Count } else { '' }
"mod coverage OK ({0} mods){1}" -f $rows.Count, $note
