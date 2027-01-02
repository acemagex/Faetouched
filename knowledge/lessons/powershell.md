---
title: "Lessons: PowerShell 5.1 & Git Hooks"
summary: "Path-scoped PowerShell 5.1 BOM, variable-colon, here-string newline, Start-Process, and Write-Output traps."
kind: reference
status: active
updated: 2026-12-20
covers:
  - "**/*.ps1"
  - ".githooks/**"
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: PowerShell 5.1 & Git Hooks

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Remove a lesson only with the author's approval.

- In scripts, write a BOM as `[char]0xFEFF`, never a backslash-u-FEFF escape in a string: the Write tool turned the escape into the raw character, which PowerShell 5.1 reads as three ANSI characters, and the regex silently matched nothing. (2026-10-20)
- In a double-quoted string write `${c2}:` or `$($c2):`, never `$c2:`: PowerShell reads `$c2:` as a drive-qualified variable, a parse error ("Variable reference is not valid"). The `ps-var-colon` command check catches it only in commands, not in script files (R-035). (2026-11-19, 2026-11-23)
- A PowerShell here-string drops the final newline, so a shell script (a git hook) written from one ends without it, and `sh` failed with a syntax error on a patched pre-commit (an analyst, B-048). Append `[char]10` when writing such a file, or write it with the Write tool. (2026-11-23)
- `Start-Process -ArgumentList` joins its items with spaces and quotes nothing, so a prompt with spaces arrives as many arguments: quote items yourself (B-054's `run.ps1`, `Join-Args`). Read `$p.Handle` right after `-PassThru`, or `$p.ExitCode` comes back empty. And `$args` is automatic: never assign it. (2026-11-24)
- Everything a function writes with `Write-Output` (or leaves unassigned) joins its return value: a status line returned beside `$null` made a dry run look like a started run, and the caller failed calling a method on the string. Print status with `Write-Host` inside functions that return a value. (2026-11-24)
- Windows PowerShell 5.1 mangles a native argument holding `"` (a regex passed to `node`): the search silently matched nothing (an analyst, B-054). Put such patterns in a script file, or avoid `"` in them. And a JS `${x}` inside a PowerShell double-quoted string is expanded by PowerShell and dropped: single-quote it. (2026-11-24)
- `powershell -File script.ps1 -Ids a,b` hands a `[string[]]` parameter one string, "a,b" (only `-Command` parses the comma as an array): B-072's `run.ps1 -Ids` looked for a run folder named `npc-smith-a,npc-smith-b`. Split such a parameter on commas inside the script. (2026-11-25)
- **PowerShell 5.1 writes some characters to Node as raw control characters:** an arrow (U+2192) or a bullet in a string leaves `ConvertTo-Json` as a control byte, and `JSON.parse` throws "Bad control character". The list of Java programs in `tools/headless-test.js` broke this way once. Start the command with `[Console]::OutputEncoding = [Text.Encoding]::UTF8;`. (2026-12-23)
- **Never name a file `nul`, `con`, `aux` or `prn`, with any ending:** Windows takes the name for a device. Git Bash and Node wrote a `nul.js` without a word, and `tools/recycle.ps1` then said that it doesn't exist. Give it another name with `mv` in Git Bash first. (2027-01-02)
