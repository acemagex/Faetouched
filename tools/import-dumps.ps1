<#
.SYNOPSIS
  Imports registry dumps written by kubejs/server_scripts/zz_dump_registries.js
  into reference/dumps/ as sorted plain text.

.DESCRIPTION
  Reads minecraft/local/dumps/*.json, or, if the script had to fall back,
  the [DUMP] lines in minecraft/logs/kubejs/server.log. Writes:
    - reference/dumps/<registry>.txt: one ID per line;
    - reference/dumps/tag-names.txt: one tag name per line (#namespace:path);
    - reference/dumps/full/tags.txt: every tag with its members, as
      "#namespace:tag [registry] -> member, member". It is about 16 MB, so it
      stays out of the top level: the ID guard reads only top-level files, and
      skips any over 4 MB. tag-names.txt is what the guard reads for tags.
  Keeps reference/dumps/extra-ids.txt, extra-ids-<mod>.txt (hand-confirmed IDs) and extra-assets.txt untouched.

  Reports when each dump was written, and warns (exit code 0) when:
    - the dumps are older than the last change in minecraft/mods: the mod set
      changed after the game wrote them;
    - a dump file in reference/dumps wasn't written by this import;
    - a top-level file in reference/dumps is over 4 MB.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\import-dumps.ps1
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root 'minecraft\local\dumps'
$log = Join-Path $root 'minecraft\logs\kubejs\server.log'
$mods = Join-Path $root 'minecraft\mods'
$out = Join-Path $root 'reference\dumps'
$full = Join-Path $out 'full'
New-Item -ItemType Directory -Force $out, $full | Out-Null
$utf8 = New-Object Text.UTF8Encoding($false)
$data = @{}
$dumpedAt = @{}   # dump name -> when the game wrote it

if (Test-Path $src) {
    foreach ($f in Get-ChildItem $src -Filter *.json) {
        $json = Get-Content $f.FullName -Raw | ConvertFrom-Json
        $name = $f.BaseName
        if ($json -is [array]) { $data[$name] = @($json | ForEach-Object { [string]$_ }) }
        else { $data[$name] = @($json.PSObject.Properties | ForEach-Object { "$($_.Name) -> $($_.Value)" }) }
        $dumpedAt[$name] = $f.LastWriteTime
    }
}
if ($data.Count -eq 0 -and (Test-Path $log)) {
    foreach ($m in Select-String -Path $log -Pattern '\[DUMP\] (\S+) (.+)$') {
        $name = $m.Matches[0].Groups[1].Value
        if (-not $data.ContainsKey($name)) { $data[$name] = New-Object System.Collections.Generic.List[string] }
        $data[$name].Add($m.Matches[0].Groups[2].Value.Trim())
    }
    # The log's last write is the latest any of its [DUMP] lines can be.
    $logTime = (Get-Item $log).LastWriteTime
    foreach ($name in @($data.Keys)) { $dumpedAt[$name] = $logTime }
}
if ($data.Count -eq 0) {
    'No dumps found. Launch the game, load a world (or run /reload), then run this again.'
    exit 1
}

function Format-Age([datetime]$t) {
    $s = (Get-Date) - $t
    if ($s.TotalMinutes -lt 0) { return 'in the future (check the clock)' }
    if ($s.TotalDays -ge 1) { return '{0}d {1}h ago' -f [int][math]::Floor($s.TotalDays), $s.Hours }
    if ($s.TotalHours -ge 1) { return '{0}h {1}m ago' -f [int][math]::Floor($s.TotalHours), $s.Minutes }
    '{0}m ago' -f [int][math]::Floor($s.TotalMinutes)
}

$warnings = New-Object System.Collections.Generic.List[string]
$writtenFiles = New-Object 'System.Collections.Generic.HashSet[string]' ([StringComparer]::OrdinalIgnoreCase)
foreach ($name in @($data.Keys | Sort-Object)) {
    $lines = @($data[$name] | Sort-Object -Unique)
    $target = if ($name -eq 'tags') { Join-Path $full 'tags.txt' } else { Join-Path $out "$name.txt" }
    [IO.File]::WriteAllLines($target, [string[]]$lines, $utf8)
    [void]$writtenFiles.Add($target)
    "{0,-18} {1,6} entries, dumped {2:yyyy-MM-dd HH:mm} ({3})" -f $name, $lines.Count, $dumpedAt[$name], (Format-Age $dumpedAt[$name])
}

# Tag names alone, small enough for the ID guard (a quoted '#c:ingots' is a tag ID).
if ($data.ContainsKey('tags')) {
    $unparsed = @($data['tags'] | Where-Object { $_ -notmatch '^#\S+' })
    if ($unparsed.Count) { $warnings.Add("$($unparsed.Count) tag line(s) don't start with a tag name and were left out of tag-names.txt; first: $($unparsed[0])") }
    $names = @($data['tags'] | ForEach-Object { if ($_ -match '^(#\S+)') { $Matches[1] } } | Sort-Object -Unique)
    if ($names.Count) {
        $target = Join-Path $out 'tag-names.txt'
        [IO.File]::WriteAllLines($target, [string[]]$names, $utf8)
        [void]$writtenFiles.Add($target)
        "{0,-18} {1,6} entries, from tags" -f 'tag-names', $names.Count
    } else {
        $warnings.Add('the tags dump has no tag names; reference/dumps/tag-names.txt was not updated.')
    }
} else {
    $warnings.Add('no tags dump in this import; reference/dumps/tag-names.txt and full/tags.txt were not updated.')
}

# The mod set's last change: a jar written or created (a copied jar keeps its old
# write time), or a jar added, removed or renamed (disabling a mod renames it),
# which changes the folder's own write time.
if (Test-Path -LiteralPath $mods) {
    $times = @((Get-Item -LiteralPath $mods).LastWriteTime)
    foreach ($j in Get-ChildItem -LiteralPath $mods -File -Force | Where-Object { $_.Name -match '\.jar(\.disabled)?$' }) { $times += $j.LastWriteTime, $j.CreationTime }
    $modsChanged = $times | Sort-Object -Descending | Select-Object -First 1
    $oldest = $dumpedAt.Values | Sort-Object | Select-Object -First 1
    if ($oldest -lt $modsChanged) {
        $warnings.Add(("the dumps are older than the mod set: the oldest was written {0:yyyy-MM-dd HH:mm}, and minecraft/mods last changed {1:yyyy-MM-dd HH:mm}. Launch the game, load a world (or run /reload), then run this again." -f $oldest, $modsChanged))
    } else {
        "minecraft/mods last changed {0:yyyy-MM-dd HH:mm}, before the dumps were written." -f $modsChanged
    }
} else {
    $warnings.Add("minecraft/mods not found, so it is unknown whether the dumps match the mod set.")
}

# Dump files this import didn't write are left as they were: their age is unknown.
[void]$writtenFiles.Add((Join-Path $out 'extra-ids.txt'))   # hand-kept, never written here
foreach ($f in @(Get-ChildItem -LiteralPath $out -File -Filter *.txt) + @(Get-ChildItem -LiteralPath $full -File -Filter *.txt)) {
    if ($f.Name -notlike 'extra-*.txt' -and -not $writtenFiles.Contains($f.FullName)) { $warnings.Add(("{0} wasn't written by this import and was left as it was." -f $f.FullName.Substring($root.Length + 1).Replace('\', '/'))) }
}
# The ID guard skips top-level files over 4 MB without saying so.
foreach ($f in Get-ChildItem -LiteralPath $out -File) {
    if ($f.Length -gt 4MB) { $warnings.Add("reference/dumps/$($f.Name) is over 4 MB, so the ID guard skips it. Large dumps belong in reference/dumps/full/.") }
}

$extra = Join-Path $out 'extra-ids.txt'
if (-not (Test-Path $extra)) {
    [IO.File]::WriteAllText($extra, "# IDs confirmed by hand that the dumps don't contain (e.g. recipe types registered late).`n# One per line, with a comment naming where it was confirmed:`n# examplemod:widget  # from examplemod jar, data/examplemod/recipe/widget.json`n", $utf8)
}
foreach ($w in $warnings) { "warning: $w" }
if ($warnings.Count) { "Imported into reference/dumps, with $($warnings.Count) warning(s) above. Commit the result; the diff shows what changed." }
else { "Imported into reference/dumps. Commit the result; the diff shows what changed." }
