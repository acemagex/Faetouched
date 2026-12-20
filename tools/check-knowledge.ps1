<#
.SYNOPSIS
  Checks an OKF bundle for problems.

.DESCRIPTION
  - Every concept (.md other than index.md and log.md) has frontmatter with a
    non-empty `type` (OKF 0.2 conformance), written in the supported YAML
    profile (see PROFILE.md in the okf-knowledge plugin).
  - Every concept is listed in its folder's index.md, every folder in its
    parent's index.md.
  - Markdown links and `files` entries point at things that exist.
  - An index line that gives a description repeats the concept's. Where an
    index has a "# Disabled" heading, deprecated concepts sit under it and
    nothing else does.
  - Every footnote has a `sources` entry or a definition in the body.
  - A `sources` path that's gone is a warning: the claim was read from a file
    no longer there. Skipped in CI, where git-ignored files such as jars never
    exist, and on deprecated concepts.
  - Pinned versions (the -PinsKey mapping) match the manifest (-Manifest).
    Without -Bundle, -Manifest or -PinsKey, each comes from
    .claude/knowledge.json (`bundle`, `manifest` or its older name `modlist`,
    `pinsKey`) by okf-knowledge's rules, else knowledge, reference\modlist.csv
    and `mods`. A knowledge.json that holds no JSON object stops the checker.
  - A Backlog concept's item lines are ASCII, well formed (open, claimed with
    owner and time, or done with a date) and have unique IDs.
  - Reserve and ReserveArchive concepts' item lines likewise: a size tag and
    an added date, open or claimed in the reserve, done or archived (with a
    reason) in the archive.
  - Antigravity's rule twins in .agents/rules/ match their sources: the
    includes of .claude/rules/ and knowledge/lessons.md, and command-checks.md
    written from .claude/knowledge.json (`node tools/agents-rules.js --check`;
    own bundle only, a warning if node is missing; a crash of the tool fails). An always-on
    rule source near Antigravity's 24,000-byte cap is a warning.
  Exits with code 1 if anything is wrong.

  Size limits by concept type are warnings, printed as "warning:" lines; with
  warnings only, it exits 0. Status: at most 8 "In progress" items and 60
  lines. Lessons: at most 60, of 400 characters each, with a softer warning
  past 45; each `.claude/rules/` file past 30 (own bundle only). Reserve: at
  most 20 items.

  The same lint rules live in okf-knowledge/hooks/okf.ts; both are tested
  against okf-knowledge/fixtures.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\check-knowledge.ps1
.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\check-knowledge.ps1 -Bundle fixtures\bundle -Manifest fixtures\manifest.csv
#>
param(
    [string]$Bundle,
    [string]$Manifest,
    [string]$PinsKey
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
# The defaults come from .claude/knowledge.json, read by okf-knowledge's rules
# (okf.ts mergeKnowledgeConfig; from project-kit 0.6.10's checker): `bundle`,
# `manifest` (or its older name `modlist`) and `pinsKey` (a plain identifier);
# an empty value is unset, a relative path is from the project, an absolute one
# stays. Then the old fixed defaults. A knowledge.json that exists but holds no
# JSON object stops the checker rather than passing silently.
$knowledgeCfg = $null
$knowledgeCfgPath = Join-Path $root '.claude\knowledge.json'
if (Test-Path -LiteralPath $knowledgeCfgPath) {
    try { $knowledgeCfg = [IO.File]::ReadAllText($knowledgeCfgPath) | ConvertFrom-Json }
    catch { throw ".claude/knowledge.json can't be read as JSON: $($_.Exception.Message)" }
    if ($knowledgeCfg -isnot [System.Management.Automation.PSCustomObject]) { throw ".claude/knowledge.json can't be read as JSON: it holds no object" }
}
# Names match case-sensitively, as in JavaScript: okf ignores a `Manifest` key.
function Get-CfgText([string]$name) {
    if (-not $knowledgeCfg) { return $null }
    $prop = @($knowledgeCfg.PSObject.Properties | Where-Object { $_.Name -ceq $name }) | Select-Object -First 1
    if ($prop -and $prop.Value -is [string] -and $prop.Value.Trim()) { return $prop.Value }
    return $null
}
function Resolve-FromRoot([string]$p) {
    if ([IO.Path]::IsPathRooted($p)) { return $p }
    return Join-Path $root $p
}
if (-not $Bundle) {
    $b = Get-CfgText 'bundle'
    $Bundle = Resolve-FromRoot $(if ($b) { $b.TrimEnd('\', '/') } else { 'knowledge' })
}
if (-not $Manifest) {
    $m = Get-CfgText 'manifest'
    if (-not $m) { $m = Get-CfgText 'modlist' }
    $Manifest = Resolve-FromRoot $(if ($m) { $m } else { 'reference\modlist.csv' })
}
if (-not $PinsKey) {
    $k = Get-CfgText 'pinsKey'
    # ASCII and \z: .NET's \w takes any letter and its $ allows a final newline.
    $PinsKey = if ($k -and $k -cmatch '^[A-Za-z_][A-Za-z0-9_]*\z') { $k } else { 'mods' }
}
$bundle = (Resolve-Path $Bundle).Path
$problems = New-Object System.Collections.Generic.List[string]
$warnings = New-Object System.Collections.Generic.List[string]

# id -> pinned version. Disabled rows first, so enabled ones win when two share an ID.
$versions = @{}
if (Test-Path -LiteralPath $Manifest -PathType Leaf) {
    foreach ($row in Import-Csv -LiteralPath $Manifest | Sort-Object { $_.enabled -eq 'True' }) {
        foreach ($id in ($row.mod_ids -split ' ' | Where-Object { $_ })) { $versions[$id] = $row.version }
    }
}

# The supported YAML profile: top-level `key: value` lines; indented lines only
# under a key with an empty value (block lists/maps such as sources, verified);
# no block scalars, no tabs.
function Get-LintProblems([string]$front) {
    $out = @()
    $lines = $front -split '\r?\n'
    $openBlock = $false
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        $n = $i + 2  # line 1 is the opening ---
        if ($line -match '^\s*$' -or $line -match '^\s*#') { continue }
        if ($line -match '\t') { $out += "unsupported YAML on line ${n}: tab"; continue }
        if ($line -match '^[A-Za-z_][A-Za-z0-9_]*:(.*)$') {
            $value = $Matches[1].Trim()
            # Report a block scalar once and skip its indented content.
            if ($value -match '^[|>][+-]?\d*$') { $out += "unsupported YAML on line ${n}: block scalar"; $openBlock = $true; continue }
            $openBlock = ($value -eq '')
            continue
        }
        if ($line -match '^\s+' -and $openBlock) { continue }
        $out += "unsupported YAML on line ${n}"
    }
    return $out
}

# Size limits by type (okf.ts conceptWarnings counts the same way): lines
# exclude one trailing empty line; the "In progress" section runs from a
# heading of that name (any level, any case) to the next heading of the same
# or a higher level; an item is a non-indented -, *, + or 1. line. A lesson is
# such a line in the body: counting lines instead rewarded folding new lessons
# into old ones.
function Get-SizeWarnings([string]$text, [string]$front, [string]$body) {
    $out = @()
    $type = ''
    $t = [regex]::Match($front, '(?m)^type:[ \t]*(.+?)[ \t]*\r?$')
    if ($t.Success) { $type = $t.Groups[1].Value.Trim('"', "'") }
    $lines = [System.Collections.Generic.List[string]]::new()
    $lines.AddRange([string[]]($text -split '\r?\n'))
    if ($lines.Count -gt 0 -and $lines[$lines.Count - 1] -eq '') { $lines.RemoveAt($lines.Count - 1) }
    if ($type -ceq 'Status') {
        $level = 0
        $items = 0
        foreach ($line in $lines) {
            $h = [regex]::Match($line, '^(#{1,6})\s+(.*?)\s*$')
            if ($h.Success) {
                if ($level -and $h.Groups[1].Value.Length -le $level) { $level = 0 }
                if (-not $level -and $h.Groups[2].Value -match '^(?i)in progress$') { $level = $h.Groups[1].Value.Length }
                continue
            }
            if ($level -and $line -match '^([-*+]|\d+\.)\s') { $items++ }
        }
        if ($items -gt 8) { $out += "In progress has $items items (at most 8)" }
        if ($lines.Count -gt 60) { $out += "$($lines.Count) lines (at most 60)" }
    } elseif ($type -ceq 'Lessons') {
        $lessons = @($body -split '\r?\n' | Where-Object { $_ -match '^([-*+]|\d+\.)\s' })
        if ($lessons.Count -gt 60) { $out += "$($lessons.Count) lessons (at most 60)" }
        elseif ($lessons.Count -gt 45) { $out += "$($lessons.Count) lessons (convert some before adding more, past 45: checks, rules, playbooks; queue an R- item if none is open)" }
        $long = @($lessons | Where-Object { $_.Length -gt 400 }).Count
        if ($long) { $out += "lessons over 400 characters: $long" }
    } elseif ($type -ceq 'Reserve') {
        $items = (Get-ReserveItems $text $false).Items
        if ($items -gt 20) { $out += "$items items (at most 20; move the least useful to the archive)" }
    }
    return $out
}

# Reserve and ReserveArchive concepts (okf.ts parseReserve reads them the same
# way): item lines are found as in the backlog, ASCII, and one of
#   - [ ] R-004 [M] title - added 2026-10-18
#   - [~] R-004 [M] title - added 2026-10-18 - owner: <8 hex chars> since 2026-10-20T19:00Z
# in the reserve, or in the archive
#   - [x] R-004 [M] title - added 2026-10-18 - done 2026-10-21
#   - [-] R-009 [L] title - added 2026-10-18 - archived 2026-10-19: <reason>
# Returns the problems and the number of well-formed items. Case-sensitive
# throughout: [regex]::IsMatch, never -match (which ignores case). A .NET `.`
# refuses only `\n`; okf.ts writes it `[^\n]` to match.
function Get-ReserveItems([string]$text, [bool]$archive) {
    $out = @()
    $count = 0
    $first = @{}
    $where = if ($archive) { 'archive' } else { 'reserve' }
    $date = '\d{4}-\d{2}-\d{2}'
    $lines = $text -split '\r?\n'
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        $n = $i + 1
        if (-not [regex]::IsMatch($line, '^[-*+][ \t]+\[.\](?!\()')) { continue }
        if ([regex]::IsMatch($line, '[^\x00-\x7f]')) { $out += "$where line ${n}: not ASCII"; continue }
        $m = [regex]::Match($line, '^[-*+] \[([ ~x-])\] (R-\d{3,}) \[([SML])\] (.+)$')
        if (-not $m.Success) { $out += "$where line ${n}: malformed item"; continue }
        $box = $m.Groups[1].Value
        $id = $m.Groups[2].Value
        $rest = $m.Groups[4].Value
        $finished = ($box -ceq 'x' -or $box -ceq '-')
        if ($finished -ne $archive) {
            if ($archive) { $out += "$where line ${n}: open and claimed items belong in the reserve" }
            else { $out += "$where line ${n}: done and archived items belong in the archive" }
            continue
        }
        if ($box -ceq ' ' -and -not [regex]::IsMatch($rest, "^(.+?) - added ($date)$")) {
            $out += "$where line ${n}: open item needs a title and `"added <YYYY-MM-DD>`""; continue
        }
        if ($box -ceq '~' -and -not [regex]::IsMatch($rest, "^(.+?) - added ($date) - owner: ([0-9a-f]{8}) since (${date}T\d{2}:\d{2}(?::\d{2})?Z)$")) {
            $out += "$where line ${n}: claim needs `"added <YYYY-MM-DD> - owner: <8-char session id> since <ISO time>`""; continue
        }
        if ($box -ceq 'x' -and -not [regex]::IsMatch($rest, "^(.+?) - added ($date) - done ($date)$")) {
            $out += "$where line ${n}: done needs `"added <YYYY-MM-DD> - done <YYYY-MM-DD>`""; continue
        }
        if ($box -ceq '-' -and -not [regex]::IsMatch($rest, "^(.+?) - added ($date) - archived (${date}): (\S.*)$")) {
            $out += "$where line ${n}: archived needs `"added <YYYY-MM-DD> - archived <YYYY-MM-DD>: <reason>`""; continue
        }
        if ($first.ContainsKey($id)) { $out += "$where line ${n}: duplicate $id (first on line $($first[$id]))"; continue }
        $first[$id] = $n
        $count++
    }
    return @{ Problems = $out; Items = $count }
}

# Backlog concepts (okf.ts parseBacklog reads them the same way): an item line
# is a non-indented -, * or + bullet starting with a one-character box (not a
# link). It must be ASCII and one of:
#   - [ ] B-007 title
#   - [~] B-007 title - owner: <8 hex chars> since 2026-10-14T23:00Z
#   - [x] B-007 title - done 2026-10-15
# Line numbers count from the file's first line. Case-sensitive throughout:
# [regex]::IsMatch, never -match (which ignores case).
function Get-BacklogProblems([string]$text) {
    $out = @()
    $first = @{}
    $lines = $text -split '\r?\n'
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        $n = $i + 1
        if (-not [regex]::IsMatch($line, '^[-*+][ \t]+\[.\](?!\()')) { continue }
        if ([regex]::IsMatch($line, '[^\x00-\x7f]')) { $out += "backlog line ${n}: not ASCII"; continue }
        $m = [regex]::Match($line, '^[-*+] \[([ ~x])\] (B-\d{3,}) (.+)$')
        if (-not $m.Success) { $out += "backlog line ${n}: malformed item"; continue }
        $box = $m.Groups[1].Value
        $id = $m.Groups[2].Value
        $rest = $m.Groups[3].Value
        if ($box -ceq '~' -and -not [regex]::IsMatch($rest, '^(.+?) - owner: ([0-9a-f]{8}) since (\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(?::\d{2})?Z)$')) {
            $out += "backlog line ${n}: claim needs `"owner: <8-char session id> since <ISO time>`""; continue
        }
        if ($box -ceq 'x' -and -not [regex]::IsMatch($rest, '^(.+?) - done (\d{4}-\d{2}-\d{2})$')) {
            $out += "backlog line ${n}: done needs `"done <YYYY-MM-DD>`""; continue
        }
        if ($first.ContainsKey($id)) { $out += "backlog line ${n}: duplicate $id (first on line $($first[$id]))"; continue }
        $first[$id] = $n
    }
    return $out
}

function Test-Target([string]$fromDir, [string]$target) {
    $path = ($target -split '#')[0]
    if (-not $path) { return $true }
    if ($path.StartsWith('/')) { $full = Join-Path $bundle $path.TrimStart('/') }
    else { $full = Join-Path $fromDir $path }
    Test-Path -LiteralPath $full
}

function Test-Listed([string]$indexPath, [string]$entry) {
    (Test-Path $indexPath) -and ((Get-Content $indexPath -Raw -Encoding UTF8).Contains("]($entry)"))
}

# A folder's index.md as data, read once: each entry's description and the
# top-level heading it sits under, and whether there's a "# Disabled" heading.
$indexCache = @{}
function Get-Index([string]$indexPath) {
    if ($indexCache.ContainsKey($indexPath)) { return $indexCache[$indexPath] }
    $entries = @{}
    $heading = ''
    $hasDisabled = $false
    if (Test-Path -LiteralPath $indexPath) {
        foreach ($line in [IO.File]::ReadAllLines($indexPath)) {
            $h = [regex]::Match($line, '^#\s+(.*?)\s*$')
            if ($h.Success) {
                $heading = $h.Groups[1].Value
                if ($heading -ceq 'Disabled') { $hasDisabled = $true }
                continue
            }
            $m = [regex]::Match($line, '^\* \[[^\]]*\]\(([^)#]+)\)(?: - (.*?))?\s*$')
            if ($m.Success) { $entries[$m.Groups[1].Value] = @{ Description = $m.Groups[2].Value; Heading = $heading } }
        }
    }
    $indexCache[$indexPath] = @{ Entries = $entries; HasDisabled = $hasDisabled }
    return $indexCache[$indexPath]
}

function Get-FrontValue([string]$front, [string]$key) {
    $value = [regex]::Match($front, "(?m)^${key}:[ \t]*(.*?)[ \t]*\r?$").Groups[1].Value
    # Only a matching outer pair is quoting: `Adds the "stock"` keeps its quote.
    $quoted = [regex]::Match($value, '^(["''])(.*)\1$')
    if ($quoted.Success) { $quoted.Groups[2].Value } else { $value }
}

# Footnotes used in the body that neither `sources` nor the body defines. Code
# is left out: `[^id]` in a code span is an example, not a footnote.
function Get-FootnoteProblems([string]$front, [string]$body) {
    $ids = @{}
    foreach ($m in [regex]::Matches($front, '(?m)^\s*-\s*id:[ \t]*(\S+)')) { $ids[$m.Groups[1].Value.Trim('"', "'")] = $true }
    $prose = [regex]::Replace($body, '(?s)```.*?```|`[^`\n]*`', '')
    foreach ($m in [regex]::Matches($prose, '(?m)^\[\^([^\]\s]+)\]:')) { $ids[$m.Groups[1].Value] = $true }
    $seen = @{}
    # Word-like ids only: `[^\n]` in prose is a regex, not a footnote.
    foreach ($m in [regex]::Matches($prose, '\[\^([\w.-]+)\]')) {
        $id = $m.Groups[1].Value
        if ($ids.ContainsKey($id) -or $seen.ContainsKey($id)) { continue }
        $seen[$id] = $true
        "footnote [^$id] has no sources entry or definition"
    }
}

# Local `sources` paths that are gone. A URL, or prose such as a note about a
# transcript, isn't a path. `jar!/entry` and `file#part` name the file first.
function Get-SourceWarnings([string]$front, [string]$dir) {
    foreach ($m in [regex]::Matches($front, '(?m)^\s*resource:[ \t]*(.+?)[ \t]*\r?$')) {
        $value = $m.Groups[1].Value.Trim('"', "'")
        if ($value -match '^[a-zA-Z][a-zA-Z0-9+.-]*:') { continue }
        if ($value -match '\s' -and $value -notmatch '^[./]') { continue }
        $path = ($value -split '[#!]')[0].Trim()
        if ($path -and -not (Test-Target $dir $path)) { "sources path not found: $value" }
    }
}

foreach ($file in Get-ChildItem $bundle -Recurse -Filter *.md) {
    $rel  = $file.FullName.Substring($bundle.Length + 1).Replace('\', '/')
    # Read raw and drop a BOM explicitly; empty frontmatter (---, then ---) is still frontmatter.
    $text = [IO.File]::ReadAllText($file.FullName).TrimStart([char]0xFEFF)
    $dir  = $file.DirectoryName
    $fm   = [regex]::Match($text, '\A---\r?\n(?:(.*?)\r?\n)?---(?:\r?\n|\z)', 'Singleline')

    if ($file.Name -notin 'index.md', 'log.md') {
        if (-not $fm.Success) { $problems.Add("${rel}: no frontmatter"); continue }
        $front = $fm.Groups[1].Value
        if ($front -notmatch '(?m)^type:[ \t]*\S') { $problems.Add("${rel}: missing type") }
        foreach ($p in Get-LintProblems $front) { $problems.Add("${rel}: $p") }
        $t = [regex]::Match($front, '(?m)^type:[ \t]*(.+?)[ \t]*\r?$')
        $ctype = if ($t.Success) { $t.Groups[1].Value.Trim('"', "'") } else { '' }
        if ($ctype -ceq 'Backlog') {
            foreach ($p in Get-BacklogProblems $text) { $problems.Add("${rel}: $p") }
        } elseif ($ctype -ceq 'Reserve' -or $ctype -ceq 'ReserveArchive') {
            foreach ($p in (Get-ReserveItems $text ($ctype -ceq 'ReserveArchive')).Problems) { $problems.Add("${rel}: $p") }
        }
        foreach ($w in Get-SizeWarnings $text $front ($text.Substring($fm.Length))) { $warnings.Add("${rel}: $w") }

        $pins = [regex]::Match($front, "(?m)^${PinsKey}:\s*\{(.*)\}")
        foreach ($pair in [regex]::Matches($pins.Groups[1].Value, '(\w+):\s*"([^"]*)"')) {
            $id = $pair.Groups[1].Value
            $want = $pair.Groups[2].Value
            if (-not $versions.ContainsKey($id)) { $problems.Add("${rel}: '$id' is not in the manifest") }
            elseif ($versions[$id] -ne $want) { $problems.Add("${rel}: '$id' is $($versions[$id]) but the concept says $want") }
        }

        $files = [regex]::Match($front, '(?m)^files:\s*\[(.*)\]')
        foreach ($f in ($files.Groups[1].Value -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })) {
            if (-not (Test-Target $dir $f)) { $problems.Add("${rel}: files entry not found: $f") }
        }

        if (-not (Test-Listed (Join-Path $dir 'index.md') $file.Name)) {
            $problems.Add("${rel}: not listed in its folder's index.md")
        }

        $status = Get-FrontValue $front 'status'
        $index = Get-Index (Join-Path $dir 'index.md')
        $entry = $index.Entries[$file.Name]
        # Listed, but in a form these checks can't read: they'd silently be off.
        if (-not $entry -and (Test-Listed (Join-Path $dir 'index.md') $file.Name)) {
            $problems.Add("${rel}: index line isn't in the form * [Title]($($file.Name)) - description")
        }
        if ($entry) {
            $description = Get-FrontValue $front 'description'
            if ($entry.Description -and $description -and $entry.Description -cne $description) {
                $problems.Add("${rel}: index line differs from its description")
            }
            if ($index.HasDisabled -and $status -ceq 'deprecated' -and $entry.Heading -cne 'Disabled') {
                $problems.Add("${rel}: deprecated, so it belongs under # Disabled in index.md")
            }
            if ($index.HasDisabled -and $status -cne 'deprecated' -and $entry.Heading -ceq 'Disabled') {
                $problems.Add("${rel}: under # Disabled in index.md, but not deprecated")
            }
        }

        foreach ($p in Get-FootnoteProblems $front ($text.Substring($fm.Length))) { $problems.Add("${rel}: $p") }
        if (-not $env:CI -and $status -cne 'deprecated') {
            foreach ($w in Get-SourceWarnings $front $dir) { $warnings.Add("${rel}: $w") }
        }
    }

    $body = if ($fm.Success) { $text.Substring($fm.Length) } else { $text }
    foreach ($link in [regex]::Matches($body, '\]\(([^)\s]+)\)')) {
        $target = $link.Groups[1].Value
        if ($target -match '^[a-z]+:') { continue }
        if (-not (Test-Target $dir $target)) { $problems.Add("${rel}: broken link $target") }
    }
}

foreach ($sub in Get-ChildItem $bundle -Recurse -Directory) {
    if (-not (Test-Listed (Join-Path $sub.Parent.FullName 'index.md') "$($sub.Name)/")) {
        $problems.Add("$($sub.FullName.Substring($bundle.Length + 1).Replace('\', '/')): folder not listed in its parent's index.md")
    }
}

# Topic lesson files outside the bundle (B-038): past 30 lessons one is
# turning into a second lessons.md. Only for this project's own bundle, so a
# fixture run doesn't report the real files.
$rules = Join-Path $root '.claude\rules'
if (-not $PSBoundParameters.ContainsKey('Bundle') -and (Test-Path $rules)) {
    foreach ($f in Get-ChildItem $rules -Filter '*.md') {
        $n = @((Get-Content -LiteralPath $f.FullName -Encoding UTF8) | Where-Object { $_ -match '^([-*+]|\d+\.)\s' }).Count
        if ($n -gt 30) { $warnings.Add(".claude/rules/$($f.Name): $n lessons (convert some before adding more, past 30: checks, playbooks, concepts)") }
    }
}

# Antigravity's rule twins (B-049): each .claude/rules file and lessons.md has
# a twin in .agents/rules that includes it, and command-checks.md is written
# from .claude/knowledge.json; a missing, stale or orphaned twin means
# Antigravity loads different rules from Claude.
$twinTool = Join-Path $root 'tools\agents-rules.js'
if (-not $PSBoundParameters.ContainsKey('Bundle') -and (Test-Path $twinTool)) {
    if (Get-Command node -ErrorAction SilentlyContinue) {
        $twinOut = @(& node $twinTool --check)
        $twinCode = $LASTEXITCODE
        foreach ($line in $twinOut) {
            $line = "$line"
            if ($line -match '^warning: (.*)') { $warnings.Add($Matches[1]) }
            elseif ($twinCode -ne 0 -and $line -notmatch '^(run: |agents rules OK)') { $problems.Add($line) }
        }
        if ($twinCode -ne 0) {
            if (@($twinOut | Where-Object { "$_" -match '^\.agents/' }).Count) {
                $problems.Add('.agents/rules: twins differ from their sources (run: node tools/agents-rules.js)')
            } elseif (-not @($twinOut | Where-Object { "$_" -notmatch '^(warning: |run: |agents rules OK)' }).Count) {
                # A crash (syntax error, failed require) prints only to stderr.
                $problems.Add(".agents/rules: tools/agents-rules.js --check failed (exit $twinCode) without saying why; run it to see the error")
            }
        }
    } else {
        $warnings.Add('.agents/rules: node not found, so the Antigravity rule twins were not checked')
    }
}

# The command reference (B-201): visualizer/commands.json against the code that registers commands, and
# COMMANDS.md against the JSON (`node tools/commands.js --check`; it prints one line per problem).
$cmdTool = Join-Path $root 'tools\commands.js'
if (-not $PSBoundParameters.ContainsKey('Bundle') -and (Test-Path $cmdTool)) {
    if (Get-Command node -ErrorAction SilentlyContinue) {
        $cmdOut = @(& node $cmdTool --check)
        $cmdCode = $LASTEXITCODE
        if ($cmdCode -ne 0) {
            foreach ($line in $cmdOut) { $problems.Add("commands: $line") }
            if (-not $cmdOut.Count) { $problems.Add('commands: tools/commands.js --check failed without saying why; run it to see the error') }
        }
    } else {
        $warnings.Add('commands: node not found, so the command reference was not checked')
    }
}

# Mod index files a mod change left uncommitted (B-068: three from B-055 were never committed, so the
# tester pack and modlist.ps1 saw a different mod set from a clone). A warning, not a problem: a mod being
# tried out may stay uncommitted on purpose until the author keeps it.
if (-not $PSBoundParameters.ContainsKey('Bundle') -and (Get-Command git -ErrorAction SilentlyContinue)) {
    $untracked = @(& git -C $root ls-files --others --exclude-standard -- 'minecraft/mods/.index/*.pw.toml')
    if ($LASTEXITCODE -eq 0 -and $untracked.Count) {
        $names = ($untracked | Select-Object -First 5 | ForEach-Object { Split-Path "$_" -Leaf }) -join ', '
        $more = if ($untracked.Count -gt 5) { " and $($untracked.Count - 5) more" } else { '' }
        $warnings.Add("minecraft/mods/.index: $($untracked.Count) mod index file(s) not in git ($names$more): commit them with the mod change (refresh-reference playbook, 'Mod list')")
    }
}

# The source manifest (B-091) behind the mod list: a mod added or updated without
# `node tools/sources.js update`, so its source clone is missing or at the old version.
# Compares two committed files only (the clones themselves are checked by `sources.js check`).
$sourcesFile = Join-Path $root 'reference/sources.json'
$modlistFile = Join-Path $root 'reference/modlist.csv'
if (-not $PSBoundParameters.ContainsKey('Bundle') -and (Test-Path $sourcesFile) -and (Test-Path $modlistFile)) {
    try {
        $srcVersions = @{}
        foreach ($e in (Get-Content -Raw -Encoding UTF8 $sourcesFile | ConvertFrom-Json).entries) { $srcVersions[[string]$e.id] = [string]$e.version }
        $behind = New-Object System.Collections.Generic.List[string]
        foreach ($row in (Import-Csv -Encoding UTF8 $modlistFile)) {
            if ($row.enabled -ne 'True') { continue }
            $id = @($row.mod_ids -split '[ ;,]+' | Where-Object { $_ })[0]
            if (-not $id) { continue }
            if (-not $srcVersions.ContainsKey($id) -or $srcVersions[$id] -ne $row.version) { $behind.Add($id) }
        }
        if ($behind.Count) {
            $names = ($behind | Select-Object -First 5) -join ', '
            $more = if ($behind.Count -gt 5) { " and $($behind.Count - 5) more" } else { '' }
            $warnings.Add("reference/sources.json: $($behind.Count) enabled mod(s) new or at another version than modlist.csv ($names$more): run node tools/sources.js update (refresh-reference playbook, 'Source clones')")
        }
    } catch {
        $warnings.Add("reference/sources.json: could not compare with modlist.csv: $($_.Exception.Message)")
    }
}

$warnings | ForEach-Object { "  warning: $_" }
if ($problems.Count) {
    $problems | ForEach-Object { "  $_" }
    "{0} problem(s) found." -f $problems.Count
    exit 1
}
if ($warnings.Count) { "knowledge OK, with {0} warning(s)" -f $warnings.Count } else { "knowledge OK" }
