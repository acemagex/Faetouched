<#
.SYNOPSIS
  Regenerates reference/modlist.csv: one row per mod jar in minecraft/mods.

.DESCRIPTION
  Joins two sources:
    - the jar itself (META-INF/neoforge.mods.toml, or fabric.mod.json for Connector mods)
      for mod IDs (= registry namespaces) and versions
    - Prism's metadata in minecraft/mods/.index/*.pw.toml for name, side and download source
  Output is sorted and stable, so git diffs show exactly which mods changed.
  Finding no jars is an error (exit 1): the existing list is left as it was.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\modlist.ps1
#>
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

$root     = Split-Path -Parent $PSScriptRoot
$modsDir  = Join-Path $root 'minecraft\mods'
$indexDir = Join-Path $modsDir '.index'
$outFile  = Join-Path $root 'reference\modlist.csv'

# Closing quote must match the opening one, so "Farmer's Cutting" survives.
function Get-TomlString([string]$text, [string]$key) {
    $m = [regex]::Match($text, "(?m)^\s*$key\s*=\s*([""'])(.*?)\1")
    if ($m.Success) { $m.Groups[2].Value } else { '' }
}

function Get-InlineString([string]$text, [string]$key) {
    $m = [regex]::Match($text, "\b$key\s*=\s*([""'])(.*?)\1")
    if ($m.Success) { $m.Groups[2].Value } else { '' }
}

function Get-JsonString([string]$text, [string]$key) {
    $m = [regex]::Match($text, """$key""\s*:\s*""([^""]*)""")
    if ($m.Success) { $m.Groups[1].Value } else { '' }
}

function Read-ZipEntry($zip, [string]$name) {
    $entry = $zip.GetEntry($name)
    if (-not $entry) { return $null }
    $reader = New-Object System.IO.StreamReader($entry.Open())
    try { $reader.ReadToEnd() } finally { $reader.Dispose() }
}

# Prism index: jar filename -> metadata
$index = @{}
if (Test-Path $indexDir) {
    foreach ($f in Get-ChildItem $indexDir -Filter *.pw.toml -Force) {
        $t = Get-Content $f.FullName -Raw -Encoding UTF8
        $source = 'manual'
        $project = ''
        if ($t -match '\[update\.modrinth\]') {
            $source = 'modrinth'
            $project = Get-TomlString $t 'mod-id'
        } elseif ($t -match '\[update\.curseforge\]') {
            $source = 'curseforge'
            $m = [regex]::Match($t, '(?m)^\s*project-id\s*=\s*(\d+)')
            if ($m.Success) { $project = $m.Groups[1].Value }
        }
        $index[(Get-TomlString $t 'filename')] = [pscustomobject]@{
            Name    = Get-TomlString $t 'name'
            Side    = Get-TomlString $t 'side'
            Source  = $source
            Project = $project
        }
    }
}

$jars = Get-ChildItem $modsDir -File -Force | Where-Object { $_.Name -match '\.jar(\.disabled)?$' }
$rows = foreach ($jar in $jars) {
    $baseName = $jar.Name -replace '\.disabled$', ''
    $loader = ''
    $ids = @()
    $version = ''
    $display = ''

    $zip = [IO.Compression.ZipFile]::OpenRead($jar.FullName)
    try {
        $toml = Read-ZipEntry $zip 'META-INF/neoforge.mods.toml'
        if ($toml) {
            $loader = 'neoforge'
            # Each [[mods]] block ends at the next table header ([[dependencies.x]] etc.)
            $blocks = @($toml -split '\[\[mods\]\]' | Select-Object -Skip 1)
            foreach ($block in $blocks) {
                $block = ($block -split '(?m)^\s*\[')[0]
                $ids += Get-TomlString $block 'modId'
                if (-not $version) { $version = Get-TomlString $block 'version' }
                if (-not $display) { $display = Get-TomlString $block 'displayName' }
            }
            # Inline form, used by Modrinth's datapack wrappers: mods = [ { modId = '...', ... } ]
            if (-not $blocks) {
                foreach ($table in [regex]::Matches($toml, '\{[^{}]*\bmodId\s*=[^{}]*\}')) {
                    $ids += Get-InlineString $table.Value 'modId'
                    if (-not $version) { $version = Get-InlineString $table.Value 'version' }
                    if (-not $display) { $display = Get-InlineString $table.Value 'displayName' }
                }
            }
            if ($version -match '\$\{') {
                $manifest = [string](Read-ZipEntry $zip 'META-INF/MANIFEST.MF')
                $m = [regex]::Match($manifest, '(?m)^Implementation-Version:\s*(\S+)')
                $version = if ($m.Success) { $m.Groups[1].Value } else { '' }
            }
        } else {
            $json = Read-ZipEntry $zip 'fabric.mod.json'
            if ($json) {
                $loader = 'fabric'
                $ids = @(Get-JsonString $json 'id')
                $version = Get-JsonString $json 'version'
                $display = Get-JsonString $json 'name'
            } elseif ($zip.GetEntry('META-INF/jarjar/metadata.json')) {
                $loader = 'jarjar'      # container/library jar; its mods are nested inside
            } elseif ($zip.GetEntry('pack.mcmeta')) {
                $loader = 'datapack'    # datapack packaged as a jar
            }
        }
    } finally {
        $zip.Dispose()
    }

    $meta = $index[$baseName]
    $name = $display
    $side = ''
    $source = 'manual'
    $project = ''
    if ($meta) {
        if ($meta.Name) { $name = $meta.Name }
        $side = $meta.Side
        $source = $meta.Source
        $project = $meta.Project
    }

    [pscustomobject]@{
        name       = $name
        mod_ids    = ($ids | Where-Object { $_ }) -join ' '
        version    = $version
        enabled    = $jar.Name -notmatch '\.disabled$'
        loader     = $loader
        side       = $side
        source     = $source
        project_id = $project
        file       = $jar.Name
    }
}

$rows = @($rows)
# No jars means the mods folder wasn't read right, not that the pack has no mods:
# never overwrite the mod list with an empty one.
if ($rows.Count -eq 0) {
    "modlist: no mod jars found in $modsDir; $outFile was not changed."
    exit 1
}

$csv = $rows | Sort-Object name, file | ConvertTo-Csv -NoTypeInformation
New-Item -ItemType Directory -Force (Split-Path $outFile) | Out-Null
[IO.File]::WriteAllLines($outFile, [string[]]$csv, (New-Object Text.UTF8Encoding($false)))
"Wrote {0} mods ({1} enabled) to {2}" -f @($rows).Count, @($rows | Where-Object { $_.enabled }).Count, $outFile
