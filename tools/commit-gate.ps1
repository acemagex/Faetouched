<#
.SYNOPSIS
  Blocks big commits made by Claude Code until a review is on record.

.DESCRIPTION
  Runs from the pre-commit hook, after the secret scan, so git has already
  decided what is being committed: the staged files are exact whatever the
  command looked like (cd, -C, -a, pathspecs, two repositories in one command).

  Applies only when Claude Code made the commit (it sets CLAUDECODE=1 in every
  shell). The model-router mod hands the gate its state in CLAUDE_COMMIT_GATE:
    JSON { "files": <limit>, "waiver": <bool>, "reviews": { "<repo>": <ms> } },
    where <repo> is the lower-case `git rev-parse --show-toplevel` and <ms> the
    time a reviewer passed the change.
  If CLAUDE_COMMIT_GATE is missing in a repository that has .claude/routing.json,
  the mods did not load in this session (a session started from the desktop
  app's spare process, B-061): no review can be on record, so a big commit is
  blocked with that reason. Without .claude/routing.json the router runs
  meter-only and sets nothing, so nothing is gated.
  The author's own commits (GitHub Desktop, a terminal) are never gated.

  Blocks when the staged files, minus the ignore globs in the repository's
  .claude/commit-gate.json ({ "files": n, "ignore": ["reference/dumps/**"] }),
  reach the limit and neither the author's waiver nor a review newer than the
  last commit is on record. A repository with no commits yet has no last commit,
  so any review counts; if the last commit's time can't be read, it is unknown,
  not zero, and no review counts. Any error in the gate itself lets the commit
  through with a warning: it must never lock anyone out.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\commit-gate.ps1
#>
param()

function ConvertTo-GlobRegex([string]$glob) {
    $g = $glob.Trim().Replace('\', '/').TrimStart('/')
    if ($g.EndsWith('/')) { $g += '**' }
    $rx = [regex]::Escape($g) -replace '\\\*\\\*/', '(?:.*/)?' -replace '\\\*\\\*', '.*' -replace '\\\*', '[^/]*' -replace '\\\?', '[^/]'
    "^$rx$"
}

try {
    if ($env:CLAUDECODE -ne '1') { exit 0 }
    # git writes UTF-8 (paths too, with core.quotePath=false); PowerShell 5.1
    # would decode it with the console code page and mangle non-ASCII paths.
    [Console]::OutputEncoding = New-Object Text.UTF8Encoding($false)
    $git = (Get-Command git -ErrorAction SilentlyContinue).Source
    if (-not $git) { $git = 'C:\Program Files\Git\cmd\git.exe' }

    $top = (& $git rev-parse --show-toplevel 2>$null | Select-Object -First 1)
    if (-not $top) { throw 'not inside a git repository' }
    $top = $top.Trim()
    $key = $top.Replace('\', '/').TrimEnd('/').ToLowerInvariant()

    # No gate state: either the router runs meter-only (no routing config, nothing
    # gated) or the mods did not load in this session (B-061).
    $noMods = -not $env:CLAUDE_COMMIT_GATE
    $state = $null
    if ($noMods) {
        if (-not (Test-Path -LiteralPath (Join-Path $top '.claude/routing.json'))) { exit 0 }
    } else {
        $state = $env:CLAUDE_COMMIT_GATE | ConvertFrom-Json
    }

    $limit = 8
    if ($state -and $state.files -is [int] -and $state.files -gt 0) { $limit = $state.files }
    # model-router's own files never count (the router's change count skips them
    # too); the meter page is git-ignored only in newer projects.
    $ignore = @((ConvertTo-GlobRegex '.claude/routing-log.md'), (ConvertTo-GlobRegex '.claude/session-meter.html'))
    $cfgPath = Join-Path $top '.claude/commit-gate.json'
    if (Test-Path -LiteralPath $cfgPath) {
        $cfg = Get-Content -Raw -LiteralPath $cfgPath | ConvertFrom-Json
        if ($cfg.files -is [int] -and $cfg.files -gt 0) { $limit = $cfg.files }
        $ignore += @($cfg.ignore | Where-Object { $_ -is [string] -and $_.Trim() } | ForEach-Object { ConvertTo-GlobRegex $_ })
    }

    # During `commit -a` or `commit <paths>` git points GIT_INDEX_FILE at the
    # index being committed, and diff --cached reads it.
    $staged = @(& $git -c core.quotePath=false diff --cached --name-only --no-renames | Where-Object { $_ })
    $counted = @($staged | Where-Object { $f = $_; -not ($ignore | Where-Object { $f -match $_ }) })
    if ($counted.Count -lt $limit) { exit 0 }

    if ($noMods) {
        "commit-gate: blocked. This commit has $($counted.Count) files (limit $limit) in $top, and the Claude Code mods did not load in this session (CLAUDE_COMMIT_GATE is not set: most likely a session started from the desktop app's spare process, B-061), so no review can be on record."
        $counted | Select-Object -First 10 | ForEach-Object { "  $_" }
        if ($counted.Count -gt 10) { "  ... and $($counted.Count - 10) more" }
        'Do one of:'
        '  1. Hand the work to a session started with start_session (it loads the mods), and commit there after its reviewer passes.'
        '  2. Split the change into smaller commits.'
        '  3. The author commits it themselves (GitHub Desktop or a terminal, where the gate does not apply).'
        'Details: knowledge/maintainer/knowledge-tools.md, "The Claude Code mods".'
        exit 1
    }

    if ($state.waiver -eq $true) {
        "commit-gate: $($counted.Count) files; review skipped at the author's request."
        exit 0
    }
    $reviewed = 0
    if ($state.reviews) {
        $p = $state.reviews.PSObject.Properties | Where-Object { $_.Name -eq $key } | Select-Object -First 1
        if ($p) { $reviewed = [double]$p.Value }
    }
    # The last commit's time. rev-parse exits 0 when there is a last commit and 1
    # when there are no commits yet (time 0); anything else, or a failed or
    # unreadable `git log`, leaves the time unknown ($null).
    $headMs = 0
    $null = & $git rev-parse --verify -q HEAD 2>$null
    if ($LASTEXITCODE -ne 1) {
        $headMs = $null
        if ($LASTEXITCODE -eq 0) {
            $head = @(& $git log -1 --format=%ct 2>$null)
            if ($LASTEXITCODE -eq 0 -and $head.Count -and "$($head[0])".Trim() -match '^\d+$') { $headMs = [double]"$($head[0])".Trim() * 1000 }
        }
    }
    if ($null -eq $headMs) {
        "commit-gate: couldn't read the last commit's time in $top, so no review on record counts."
    } elseif ($reviewed -gt $headMs + 999) {
        # Commit times are whole seconds: a review must be clearly after the last commit.
        "commit-gate: $($counted.Count) files; reviewed."
        exit 0
    }

    "commit-gate: blocked. This commit has $($counted.Count) files (limit $limit) in $top, and no review is on record since the last commit."
    $counted | Select-Object -First 10 | ForEach-Object { "  $_" }
    if ($counted.Count -gt 10) { "  ... and $($counted.Count - 10) more" }
    'Do one of:'
    "  1. Run the model-router:reviewer on the staged changes (it applies $top/CLAUDE.md), then commit again."
    '  2. Split the change into smaller commits.'
    '  3. The author can say "skip the review" for this commit, in a new message (one that pastes this text doesn''t count).'
    exit 1
} catch {
    "commit-gate: skipped after an error ($($_.Exception.Message)); the commit continues."
    exit 0
}
