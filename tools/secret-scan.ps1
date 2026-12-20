<#
.SYNOPSIS
  Blocks commits that contain likely secrets.

.DESCRIPTION
  Scans what a commit would contain (with -Staged, the staged version of each
  added or changed file) or every tracked file (default). Three kinds of hit:
  - labelled values: auth/token/secret/password/api key/webhook ... = value
  - known credential formats: GitHub, Anthropic, AWS, Slack tokens, private keys
  - unlabelled random-looking strings (24+ chars, mixed case and digits,
    Shannon entropy above 4.5 bits per character)
  Values are never printed in full. Exit code 1 when anything is found.

  Fails closed: if git can't list the files (outside a repository, git
  missing or broken), or a staged file's content can't be read, the scan
  reports it and exits 1. A file that isn't there to commit (deleted) is skipped.

  False positives: add a line to .secret-scan-ignore, either a path glob
  (`path:minecraft/config/foo.toml`) or a regex the matched text must match
  (`match:^example_`).

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\secret-scan.ps1 -Staged
#>
param([switch]$Staged)
$ErrorActionPreference = 'Stop'

$git = (Get-Command git -ErrorAction SilentlyContinue).Source
if (-not $git) { $git = 'C:\Program Files\Git\cmd\git.exe' }
# git writes UTF-8 (paths too, with core.quotePath=false); PowerShell 5.1 would
# decode it with the console code page, and a mangled path can't be read back.
try { [Console]::OutputEncoding = New-Object Text.UTF8Encoding($false) } catch { }

# Runs git; returns its exit code, its output lines and its first error line.
# Under 'Stop', PowerShell 5.1 turns a redirected stderr line into an exception,
# so git runs under 'Continue' and the exit code decides. -1: git didn't run.
function Invoke-Git([string[]]$GitArgs) {
    $ErrorActionPreference = 'Continue'
    $global:LASTEXITCODE = -1
    try { $all = @(& $git @GitArgs 2>&1) } catch { return [pscustomobject]@{ Code = -1; Out = @(); Err = $_.Exception.Message } }
    $code = $LASTEXITCODE
    [pscustomobject]@{
        Code = $code
        Out  = @($all | Where-Object { $_ -isnot [Management.Automation.ErrorRecord] } | ForEach-Object { [string]$_ })
        Err  = @($all | Where-Object { $_ -is [Management.Automation.ErrorRecord] } | ForEach-Object { $_.Exception.Message.Trim() } | Where-Object { $_ }) | Select-Object -First 1
    }
}

# The staged version of a file, or $null when git can't read it.
function Get-StagedText([string]$path) {
    $ErrorActionPreference = 'Continue'
    $global:LASTEXITCODE = -1
    try { $out = & $git show ":$path" 2>$null } catch { return $null }
    if ($LASTEXITCODE -ne 0) { return $null }
    @($out) -join "`n"
}

$ignorePaths = @()
$ignoreMatches = @()
if (Test-Path .secret-scan-ignore) {
    foreach ($line in Get-Content .secret-scan-ignore) {
        if ($line -match '^path:(.+)$') { $ignorePaths += $Matches[1].Trim() }
        elseif ($line -match '^match:(.+)$') { $ignoreMatches += $Matches[1].Trim() }
    }
}

# Outside a repository `git diff` falls back to comparing two paths and
# complains about its options; ask about the repository first for a clear reason.
$list = Invoke-Git @('rev-parse', '--git-dir')
if ($list.Code -eq 0) {
    $list = if ($Staged) { Invoke-Git @('-c', 'core.quotePath=false', 'diff', '--cached', '--name-only', '--diff-filter=ACMR') } else { Invoke-Git @('-c', 'core.quotePath=false', 'ls-files') }
}
if ($list.Code -ne 0) {
    $reason = if ($list.Err) { $list.Err } else { "git exit code $($list.Code)" }
    "secret scan: could not list files ($reason); blocked."
    exit 1
}
$files = $list.Out
$labelled = '(?i)["'']?\b(auth|token|secret|passw(or)?d|api[_-]?key|webhook|client[_-]?secret|private[_-]?key)\b["'']?\s*[:=]\s*["'']?([^\s"'',;]{6,})'
$formats = @(
    'gh[pousr]_[A-Za-z0-9]{36,}', 'github_pat_[A-Za-z0-9_]{40,}', 'sk-ant-[A-Za-z0-9_-]{20,}',
    'AKIA[0-9A-Z]{16}', 'xox[abprs]-[A-Za-z0-9-]{10,}', '-----BEGIN [A-Z ]*PRIVATE KEY-----'
)

function Get-Entropy([string]$s) {
    $n = $s.Length
    $h = 0.0
    foreach ($g in ($s.ToCharArray() | Group-Object -CaseSensitive)) { $p = $g.Count / $n; $h -= $p * [Math]::Log($p, 2) }
    $h
}

function Get-Masked([string]$s) { if ($s.Length -le 8) { '****' } else { $s.Substring(0, 4) + '...' + "($($s.Length) chars)" } }

$hits = New-Object System.Collections.Generic.List[string]
foreach ($f in $files) {
    if (-not $f) { continue }
    if ($ignorePaths | Where-Object { $f -like $_ }) { continue }
    if ($Staged) {
        $text = Get-StagedText $f
        if ($null -eq $text) {
            # No longer in the index (deleted): nothing of it will be committed.
            $inIndex = Invoke-Git @('--literal-pathspecs', 'ls-files', '--cached', '--', $f)
            if ($inIndex.Code -eq 0 -and -not ($inIndex.Out | Where-Object { $_ })) { continue }
            # Fail closed: content that can't be read is a hit, not a silent skip.
            $hits.Add("${f}: could not read staged content")
            continue
        }
    } else {
        # Tracked but deleted from the working tree: nothing to scan.
        if (-not (Test-Path -LiteralPath $f)) { continue }
        try { $text = [IO.File]::ReadAllText((Resolve-Path -LiteralPath $f)) } catch { $hits.Add("${f}: could not read the file"); continue }
    }
    if (-not $text -or $text.Contains([char]0)) { continue }
    # Fail closed: a file too large to scan is a hit, not a silent skip.
    if ($text.Length -gt 10MB) { $hits.Add("${f}: too large to scan (over 10 MB); add path:$f to .secret-scan-ignore if it is intended"); continue }
    $lines = $text -split '\r?\n'
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        $found = @()
        $m = [regex]::Match($line, $labelled)
        if ($m.Success -and $m.Groups[3].Value -notmatch '^(true|false|null|none|\$\{|<|\*+$)') { $found += @{ kind = "labelled '$($m.Groups[1].Value)'"; value = $m.Groups[3].Value } }
        foreach ($p in $formats) { foreach ($x in [regex]::Matches($line, $p)) { $found += @{ kind = 'credential format'; value = $x.Value } } }
        foreach ($x in [regex]::Matches($line, '[A-Za-z0-9_+/=-]{24,}')) {
            $s = $x.Value
            if ($s -cmatch '[A-Z]' -and $s -cmatch '[a-z]' -and $s -match '\d' -and $s -notmatch '/' -and (Get-Entropy $s) -gt 4.5) { $found += @{ kind = 'random-looking string'; value = $s } }
        }
        foreach ($h in $found) {
            if ($ignoreMatches | Where-Object { $h.value -match $_ }) { continue }
            $hits.Add(("{0}:{1}: {2} {3}" -f $f, ($i + 1), $h.kind, (Get-Masked $h.value)))
        }
    }
}

if ($hits.Count) {
    'Possible secrets found, or files that could not be scanned; the commit is blocked:'
    $hits | Select-Object -Unique | ForEach-Object { "  $_" }
    'Remove them (and git-ignore the file), or add a false positive to .secret-scan-ignore.'
    exit 1
}
'secret scan OK'
