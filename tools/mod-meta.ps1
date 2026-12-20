<#
.SYNOPSIS
  Regenerates reference/mod-meta.json: per-mod facts for writing Mod concepts.

.DESCRIPTION
  One entry per row of reference/modlist.csv (run tools/modlist.ps1 first), joining:
    - the jar: description, authors, license, URLs, dependencies (neoforge.mods.toml,
      or fabric.mod.json for Connector mods), compat folders, data namespaces
    - Modrinth's API (one bulk request): summary, categories, client/server side, links
    - this instance: config files named after the mod, registry counts from reference/dumps
  Also scans data JSON for mod_loaded load conditions (condition_mods), counts recipe
  types in data/*/recipe/ (recipe_types_used) and lists mixin configs (mixins).
  Also computes required_by (which pack mods hard-depend on each mod).
  Output is sorted and stable, so git diffs show exactly what changed.
  Use -Offline to skip the Modrinth request.
  If Modrinth leaves out some projects, those mods keep the Modrinth data of the
  last run, and a warning names them (exit code 0: the rest of the file is current).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\mod-meta.ps1
#>
param([switch]$Offline)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
Add-Type -AssemblyName System.Web.Extensions
# Parses recipe JSON far faster than ConvertFrom-Json, which matters for jars with thousands of recipes.
$jsonParser = New-Object System.Web.Script.Serialization.JavaScriptSerializer
$jsonParser.MaxJsonLength = [int]::MaxValue

$root     = Split-Path -Parent $PSScriptRoot
$modsDir  = Join-Path $root 'minecraft\mods'
$dumpsDir = Join-Path $root 'reference\dumps'
$outFile  = Join-Path $root 'reference\mod-meta.json'
$modlist  = @(Import-Csv -Encoding UTF8 (Join-Path $root 'reference\modlist.csv'))

# Platform IDs that every mod depends on; not worth listing.
$platform = @('minecraft', 'neoforge', 'forge', 'java', 'fabricloader', 'fabric-loader')

function Read-ZipEntry($zip, [string]$name) {
    $entry = $zip.GetEntry($name)
    if (-not $entry) { return $null }
    $reader = New-Object System.IO.StreamReader($entry.Open())
    try { $reader.ReadToEnd() } finally { $reader.Dispose() }
}

# Handles "x", 'x', """x""" and '''x''' (multi-line) TOML strings.
function Get-TomlValue([string]$text, [string]$key) {
    foreach ($q in @("'''", '"""', '"', "'")) {
        $e = [regex]::Escape($q)
        $m = [regex]::Match($text, "(?ms)^\s*$key\s*=\s*$e(.*?)$e")
        if ($m.Success) { return ($m.Groups[1].Value.Trim() -replace '\s*\r?\n\s*', ' ') }
    }
    ''
}

function Get-JsonString([string]$text, [string]$key) {
    $m = [regex]::Match($text, """$key""\s*:\s*""((?:[^""\\]|\\.)*)""")
    if ($m.Success) { $m.Groups[1].Value -replace '\\n', ' ' -replace '\\"', '"' } else { '' }
}

# Mod IDs declared by a jar nested inside $zip at $path.
function Get-NestedIds($zip, [string]$path) {
    $entry = $zip.GetEntry($path)
    if (-not $entry) { return @() }
    $mem = New-Object IO.MemoryStream
    $s = $entry.Open(); try { $s.CopyTo($mem) } finally { $s.Dispose() }
    $inner = New-Object IO.Compression.ZipArchive($mem)
    try {
        $ids = @()
        $toml = Read-ZipEntry $inner 'META-INF/neoforge.mods.toml'
        if ($toml) {
            # Only the [[mods]] part; dependency tables also contain modId lines.
            $head = ($toml -split '\[\[dependencies')[0]
            $ids += [regex]::Matches($head, '(?m)^\s*modId\s*=\s*["'']([^"'']+)') | ForEach-Object { $_.Groups[1].Value }
        }
        $json = Read-ZipEntry $inner 'fabric.mod.json'
        if ($json) { $ids += Get-JsonString $json 'id' }
        $ids
    } finally { $inner.Dispose(); $mem.Dispose() }
}

function Read-Jar([string]$path) {
    $info = [ordered]@{
        description = ''; authors = ''; license = ''; display_url = ''; issues_url = ''
        requires = @(); optional = @(); compat = @(); data_namespaces = @(); nested_jars = @(); bundled_ids = @()
        condition_mods = @(); recipe_types_used = [ordered]@{}; mixins = @()
    }
    $condMods = @{}; $recipeTypes = @{}; $mixins = @{}
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    try {
        $toml = Read-ZipEntry $zip 'META-INF/neoforge.mods.toml'
        if ($toml) {
            $info.license = Get-TomlValue $toml 'license'
            $info.issues_url = Get-TomlValue $toml 'issueTrackerURL'
            $first = (($toml -split '\[\[mods\]\]')[1] -split '(?m)^\s*\[')[0]
            if ($first) {
                $info.description = Get-TomlValue $first 'description'
                $info.authors = Get-TomlValue $first 'authors'
                $info.display_url = Get-TomlValue $first 'displayURL'
            } else {
                # Inline form, used by Modrinth's datapack wrappers: mods = [ { modId = '...', description = '...' } ]
                $table = [regex]::Match($toml, '\{[^{}]*\bmodId\s*=[^{}]*\}')
                if ($table.Success) {
                    foreach ($k in @(@('description', 'description'), @('authors', 'authors'), @('display_url', 'displayURL'))) {
                        $m = [regex]::Match($table.Value, "\b$($k[1])\s*=\s*([""'])(.*?)\1")
                        if ($m.Success) { $info[$k[0]] = $m.Groups[2].Value }
                    }
                }
            }
            foreach ($dep in [regex]::Matches($toml, '(?s)\[\[dependencies\.[^\]]+\]\](.*?)(?=\[\[|\z)')) {
                $body = $dep.Groups[1].Value
                $id = Get-TomlValue $body 'modId'
                if (-not $id -or $platform -contains $id) { continue }
                $type = (Get-TomlValue $body 'type').ToLower()
                # FancyModLoader reads only `type` and defaults to REQUIRED; old `mandatory`/`required` keys are ignored.
                if (-not $type) { $type = 'required' }
                if ($type -eq 'required') { $info.requires += $id }
                elseif ($type -eq 'optional') { $info.optional += $id }
            }
            # Inline form: [dependencies] then "<id>" = [ { modId = "...", type = "...", ... }, ... ],
            # or dependencies.<id> = [ ... ]. Tables may nest one level (e.g. mc-publish = { ... }).
            $regions = @()
            $sec = [regex]::Match($toml, '(?ms)^\s*\[dependencies\]\s*$(.*?)(?=^\s*\[|\z)')
            if ($sec.Success) { $regions += $sec.Groups[1].Value }
            foreach ($m in [regex]::Matches($toml, '(?ms)^\s*dependencies\.[^=\s]+\s*=\s*\[(.*?)^\s*\]')) { $regions += $m.Groups[1].Value }
            foreach ($region in $regions) {
                # Commented-out entries ("#  { modId = ... }") are not dependencies.
                $region = [regex]::Replace($region, '(?m)^\s*#.*$', '')
                foreach ($table in [regex]::Matches($region, '\{(?:[^{}]|\{[^{}]*\})*\}')) {
                    $flat = [regex]::Replace($table.Value.Substring(1), '\{[^{}]*\}', '')
                    $m = [regex]::Match($flat, "\bmodId\s*=\s*([""'])(.*?)\1")
                    if (-not $m.Success) { continue }
                    $id = $m.Groups[2].Value
                    if ($platform -contains $id) { continue }
                    $m = [regex]::Match($flat, "\btype\s*=\s*([""'])(.*?)\1")
                    $type = if ($m.Success) { $m.Groups[2].Value.ToLower() } else { 'required' }
                    if ($type -eq 'required') { $info.requires += $id }
                    elseif ($type -eq 'optional') { $info.optional += $id }
                }
            }
        } else {
            $json = Read-ZipEntry $zip 'fabric.mod.json'
            if ($json) {
                $info.description = Get-JsonString $json 'description'
                $info.license = Get-JsonString $json 'license'
                $m = [regex]::Match($json, '"authors"\s*:\s*\[(.*?)\]', 'Singleline')
                if ($m.Success) { $info.authors = (([regex]::Matches($m.Groups[1].Value, '"([^"]+)"') | ForEach-Object { $_.Groups[1].Value }) -join ', ') }
                foreach ($section in @('depends', 'recommends', 'suggests')) {
                    $m = [regex]::Match($json, """$section""\s*:\s*\{(.*?)\}", 'Singleline')
                    if (-not $m.Success) { continue }
                    foreach ($k in [regex]::Matches($m.Groups[1].Value, '"([^"]+)"\s*:')) {
                        $id = $k.Groups[1].Value
                        if ($platform -contains $id) { continue }
                        # fabric-api and its fabric-* modules are provided by Forgified Fabric API.
                        if ($id -like 'fabric-*') { $id = 'fabric_api' }
                        if ($section -eq 'depends') { $info.requires += $id } else { $info.optional += $id }
                    }
                }
                # On NeoForge, a Fabric jar only loads through Sinytra Connector.
                $info.requires += 'connector'
            }
        }
        $compat = @{}; $ns = @{}
        foreach ($e in $zip.Entries) {
            $n = $e.FullName
            $m = [regex]::Match($n, '/(?:compat|integration|integrations)/([A-Za-z0-9_]+)/')
            # integration/platform/ is a common code package name, not the Platform mod.
            if ($m.Success -and $m.Groups[1].Value -ne 'platform') { $compat[$m.Groups[1].Value.ToLower()] = 1 }
            $m = [regex]::Match($n, '^data/([a-z0-9_.-]+)/')
            if ($m.Success) { $ns[$m.Groups[1].Value] = 1 }
            if ($n -notmatch '^data/.*\.json$') { continue }
            $text = Read-ZipEntry $zip $n
            # Load conditions naming other mods: neoforge:/forge: mod_loaded (also inside not/and/or),
            # and Fabric's fabric:all_mods_loaded / any_mods_loaded with a "values" list.
            if ($text -match 'mods?_loaded') {
                foreach ($c in [regex]::Matches($text, '\{[^{}]*mod_loaded[^{}]*\}')) {
                    $mm = [regex]::Match($c.Value, '"modid"\s*:\s*"([^"]+)"')
                    if ($mm.Success) { $condMods[$mm.Groups[1].Value] = 1 }
                }
                foreach ($c in [regex]::Matches($text, '\{[^{}]*mods_loaded[^{}]*\}')) {
                    $vm = [regex]::Match($c.Value, '"values"\s*:\s*\[([^\]]*)\]')
                    if ($vm.Success) { foreach ($v in [regex]::Matches($vm.Groups[1].Value, '"([^"]+)"')) { $condMods[$v.Groups[1].Value] = 1 } }
                }
            }
            # The top-level "type" of every recipe file: which machines this mod adds recipes to.
            if ($n -match '^data/[^/]+/recipes?/') {
                try { $obj = $script:jsonParser.DeserializeObject($text) } catch { $obj = $null }
                if ($obj -is [Collections.IDictionary] -and $obj.ContainsKey('type')) {
                    $t = [string]$obj['type']
                    if ($t -notmatch ':') { $t = "minecraft:$t" }
                    $recipeTypes[$t] = 1 + [int]$recipeTypes[$t]
                }
            }
        }
        $info.condition_mods = @($condMods.Keys | Where-Object { $platform -notcontains $_ } | Sort-Object)
        foreach ($k in ($recipeTypes.Keys | Sort-Object)) { $info.recipe_types_used[$k] = $recipeTypes[$k] }
        # Mixin configs: [[mixins]] in neoforge.mods.toml, "mixins" in fabric.mod.json, MixinConfigs in the manifest.
        if ($toml) { foreach ($mm in [regex]::Matches($toml, '(?ms)^\s*\[\[mixins\]\]\s*config\s*=\s*["'']([^"'']+)')) { $mixins[$mm.Groups[1].Value] = 1 } }
        $fjson = Read-ZipEntry $zip 'fabric.mod.json'
        if ($fjson) {
            $fm = [regex]::Match($fjson, '"mixins"\s*:\s*\[(.*?)\]', 'Singleline')
            if ($fm.Success) {
                foreach ($mm in [regex]::Matches($fm.Groups[1].Value, '"config"\s*:\s*"([^"]+)"|"([^"]+\.json)"')) {
                    $v = if ($mm.Groups[1].Success) { $mm.Groups[1].Value } else { $mm.Groups[2].Value }
                    $mixins[$v] = 1
                }
            }
        }
        $mf = Read-ZipEntry $zip 'META-INF/MANIFEST.MF'
        if ($mf) {
            $mm = [regex]::Match(($mf -replace '\r?\n ', ''), '(?m)^MixinConfigs:\s*(.+)$')
            if ($mm.Success) { foreach ($v in ($mm.Groups[1].Value -split ',')) { if ($v.Trim()) { $mixins[$v.Trim()] = 1 } } }
        }
        $info.mixins = @($mixins.Keys | Sort-Object)
        $info.compat = @($compat.Keys | Sort-Object)
        $info.data_namespaces = @($ns.Keys | Sort-Object)
        # Nested jars: metadata.json lists their paths (META-INF/jarjar/ or META-INF/jars/).
        $nested = @(); $bundled = @()
        $jj = Read-ZipEntry $zip 'META-INF/jarjar/metadata.json'
        if ($jj) {
            foreach ($p in [regex]::Matches($jj, '"path"\s*:\s*"([^"]+)"')) {
                $path = $p.Groups[1].Value
                $nested += ($path -replace '^.*/', '')
                $bundled += Get-NestedIds $zip $path
            }
        }
        $info.nested_jars = @($nested | Sort-Object)
        $info.bundled_ids = @($bundled | Where-Object { $_ } | Select-Object -Unique | Sort-Object)
    } finally {
        $zip.Dispose()
    }
    # A dependency on a mod bundled inside this jar isn't an outside requirement.
    $info.requires = @($info.requires | Where-Object { $info.bundled_ids -notcontains $_ } | Select-Object -Unique | Sort-Object)
    $info.optional = @($info.optional | Select-Object -Unique | Sort-Object)
    $info
}

# Registry entry counts per namespace, from the dumps.
$counts = @{}
foreach ($reg in @('item', 'block', 'fluid', 'entity_type', 'recipe_type')) {
    $f = Join-Path $dumpsDir "$reg.txt"
    if (-not (Test-Path $f)) { continue }
    foreach ($line in [IO.File]::ReadLines($f)) {
        $m = [regex]::Match($line, '^([a-z0-9_.-]+):')
        if (-not $m.Success) { continue }
        $key = "$($m.Groups[1].Value)|$reg"
        $counts[$key] = 1 + [int]$counts[$key]
    }
}

# Modrinth: one bulk request for every project ID.
$modrinth = @{}
$ids = @($modlist | Where-Object { $_.source -eq 'modrinth' -and $_.project_id } | ForEach-Object { $_.project_id } | Select-Object -Unique)
if (-not $Offline -and $ids) {
    $q = [uri]::EscapeDataString('[' + (($ids | ForEach-Object { '"' + $_ + '"' }) -join ',') + ']')
    # Invoke-RestMethod in PowerShell 5.1 decodes UTF-8 as the ANSI code page; decode the bytes ourselves.
    $web = Invoke-WebRequest -UseBasicParsing -Uri "https://api.modrinth.com/v2/projects?ids=$q" -Headers @{ 'User-Agent' = 'acemagex/Faetouched mod-meta' }
    $text = [Text.Encoding]::UTF8.GetString($web.RawContentStream.ToArray())
    $projects = ConvertFrom-Json $text   # assign first: piping emits the whole array as one object
    foreach ($p in $projects) { $modrinth[$p.id] = $p }
}

# Modrinth leaves out projects it can't return (removed, hidden, or a wrong ID). Their
# Modrinth data isn't updated: each keeps what the last run recorded, and the run says so.
$missing = @()
if (-not $Offline -and $ids) { $missing = @($ids | Where-Object { -not $modrinth.ContainsKey($_) }) }
$previous = @{}
if ($missing.Count -and (Test-Path $outFile)) {
    $old = ConvertFrom-Json ([IO.File]::ReadAllText($outFile, [Text.Encoding]::UTF8))
    foreach ($e in $old) { if ($e.modrinth -and $e.project_id -and $missing -contains $e.project_id) { $previous[$e.project_id] = $e.modrinth } }
}

$configFiles = @()
foreach ($dir in @('minecraft\config', 'minecraft\defaultconfigs')) {
    $full = Join-Path $root $dir
    if (Test-Path $full) {
        $configFiles += Get-ChildItem $full -Recurse -File -Force | ForEach-Object {
            ($_.FullName.Substring($root.Length + 1)) -replace '\\', '/'
        }
    }
}

# Generated or backup files in the config folder that say nothing about the mod.
$configFiles = @($configFiles | Where-Object { $_ -notmatch '(\.bak(\.\d+)?|\.old)$|/jei/world/|/wover/cached\.json$|/structurify/.*backup' })

$enabledIds = @{}
foreach ($row in $modlist) { if ($row.enabled -eq 'True') { foreach ($id in ($row.mod_ids -split ' ')) { if ($id) { $enabledIds[$id] = 1 } } } }

$entries = foreach ($row in $modlist) {
    $jar = Join-Path $modsDir $row.file
    $info = Read-Jar $jar
    $modIds = @($row.mod_ids -split ' ' | Where-Object { $_ })
    # A disabled jar sharing an ID with an enabled one (TooManyRecipeViewers/jei, the two
    # Explorer's Compasses) must not inherit the enabled mod's configs and registry entries.
    $ownIds = if ($row.enabled -eq 'True') { $modIds } else { @($modIds | Where-Object { -not $enabledIds[$_] }) }

    $configs = @()
    foreach ($id in $ownIds) {
        # "create-common.toml" or "create/..." but not "create_jetpack-common.toml" (another mod's).
        $e = [regex]::Escape($id)
        $pattern = "^minecraft/(default)?configs?/($e([-.][^/]*|_(client|common|server)[^/]*)?$|$e/)"
        $configs += $configFiles | Where-Object { $_ -match $pattern }
    }
    # More than 10 files in one folder: list the folder instead.
    $configs = @($configs | Select-Object -Unique)
    $configs = @($configs | Group-Object { if ($_ -match '^(minecraft/(?:default)?configs?/[^/]+)/') { $Matches[1] + '/' } else { $_ } } | ForEach-Object {
        if ($_.Count -gt 10) { $_.Name } else { $_.Group }
    })

    $registry = [ordered]@{}
    foreach ($reg in @('item', 'block', 'fluid', 'entity_type', 'recipe_type')) {
        $n = 0
        foreach ($id in $ownIds) { $n += [int]$counts["$id|$reg"] }
        if ($n) { $registry[$reg] = $n }
    }

    $mr = $null
    if ($row.source -eq 'modrinth' -and $modrinth.ContainsKey($row.project_id)) {
        $p = $modrinth[$row.project_id]
        $mr = [ordered]@{
            slug = $p.slug; title = $p.title; summary = $p.description
            categories = @($p.categories); client_side = $p.client_side; server_side = $p.server_side
            source_url = $p.source_url; wiki_url = $p.wiki_url
        }
    } elseif ($row.source -eq 'modrinth' -and $previous.ContainsKey($row.project_id)) {
        $p = $previous[$row.project_id]
        $mr = [ordered]@{
            slug = $p.slug; title = $p.title; summary = $p.summary
            categories = @($p.categories); client_side = $p.client_side; server_side = $p.server_side
            source_url = $p.source_url; wiki_url = $p.wiki_url
        }
    }

    [ordered]@{
        name            = $row.name
        mod_ids         = $modIds
        version         = $row.version
        enabled         = $row.enabled -eq 'True'
        loader          = $row.loader
        side            = $row.side
        source          = $row.source
        project_id      = $row.project_id
        file            = $row.file
        description     = $info.description
        authors         = $info.authors
        license         = $info.license
        display_url     = $info.display_url
        issues_url      = $info.issues_url
        requires        = $info.requires
        optional        = $info.optional
        required_by     = @()
        compat          = $info.compat
        data_namespaces = $info.data_namespaces
        nested_jars     = $info.nested_jars
        bundled_ids     = $info.bundled_ids
        condition_mods  = $info.condition_mods
        recipe_types_used = $info.recipe_types_used
        mixins          = $info.mixins
        registry        = $registry
        configs         = @($configs | Select-Object -Unique | Sort-Object)
        modrinth        = $mr
    }
}
$entries = @($entries)

# Reverse dependencies, enabled mods only.
foreach ($e in $entries) {
    if (-not $e.enabled) { continue }
    foreach ($dep in $e.requires) {
        foreach ($t in $entries) {
            # A container jar (Kotlin for Forge, Connector, MezzConfig) provides the IDs it bundles.
            if ($t.mod_ids -contains $dep -or ($t.mod_ids.Count -eq 0 -and $t.bundled_ids -contains $dep)) {
                $t.required_by += $(if ($e.mod_ids.Count) { $e.mod_ids[0] } else { $e.name })
            }
        }
    }
}
foreach ($e in $entries) { $e.required_by = @($e.required_by | Where-Object { $_ } | Select-Object -Unique | Sort-Object) }

# Optional dependencies and compat folders only matter for mods that are in the pack.
$packIds = @{}
foreach ($e in $entries) { foreach ($id in @($e.mod_ids) + @($e.bundled_ids)) { if ($id) { $packIds[$id] = 1 } } }
foreach ($e in $entries) {
    $e.optional = @($e.optional | Where-Object { $packIds.ContainsKey($_) })
    $e.compat = @($e.compat | Where-Object { $packIds.ContainsKey($_) })
}

$json = ConvertTo-Json -InputObject $entries -Depth 6
# PowerShell 5.1 escapes these for HTML safety; unescape for readable diffs.
$json = $json -replace '\\u0027', "'" -replace '\\u003c', '<' -replace '\\u003e', '>' -replace '\\u0026', '&'
[IO.File]::WriteAllText($outFile, $json, (New-Object Text.UTF8Encoding($false)))
"Wrote {0} mods ({1} with Modrinth data) to {2}" -f $entries.Count, @($entries | Where-Object { $_.modrinth }).Count, $outFile
if ($missing.Count) {
    "warning: Modrinth returned {0} of the {1} projects requested. Their Modrinth data was not updated:" -f ($ids.Count - $missing.Count), $ids.Count
    foreach ($id in $missing) {
        $names = @($modlist | Where-Object { $_.source -eq 'modrinth' -and $_.project_id -eq $id } | ForEach-Object { $_.name }) -join ', '
        $kept = if ($previous.ContainsKey($id)) { 'kept from the last run' } else { 'none on record' }
        "  {0} ({1}): {2}" -f $id, $names, $kept
    }
}
