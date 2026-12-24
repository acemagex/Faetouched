---
title: "Lessons: Shells, Jars & Git"
summary: "Always-loaded PowerShell 5.1, Git Bash/MSYS, mod-jar reading, and shared-worktree git traps."
kind: reference
status: active
load: always
updated: 2026-12-20
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/git-and-prs.md
---

# Lessons: Shells, Jars & Git

Always loaded into every agent session. One line per lesson: rule, why, and date learned. Remove only with the author's approval; retire to [archive/retired-2026.md](archive/retired-2026.md) when enforced by a tool or command check.

## Shells

- PowerShell: in double quotes write `$($nl)` before a letter, never `$nlThe` (read as one undefined variable, so the text is dropped). Names are case-insensitive (`$r` overwrites `$R`). In an array literal the comma binds tighter than `+`: `@(("a" + $x), ("b" + $y))`. (2026-10-20, 2026-11-18)
- Windows PowerShell 5.1 mangles escaped double quotes passed to a native program: a B-099 reviewer's `git grep -E "\"(factors|terms)\""` ran `factors` as a command and git exited 128. Run such searches in Bash, or quote with single quotes and no inner double quotes. (2026-12-02)
- Do multi-line edits with the Edit tool; in scripts keep replacements to one line or build newlines with `[char]10`. A backtick-n escape got lost through the tools twice, and the scripts still reported success; on 2026-11-20 the Edit tool itself turned a backslash-u0041 into "A", and on 2026-11-25 (and the Write tool on 2026-12-09 and 2026-12-13) a backslash-uFEFF in a JS regex into a raw byte-order mark (build it with `String.fromCharCode(0xFEFF)`). After a scripted bulk edit, sweep for undefined footnotes and missing headings. (2026-10-10, 2026-11-20, 2026-11-25, 2026-12-02)
- An Edit whose new text ended in a space lost that space (B-158: `TEST_WORLD_MODULES['S'] = {` came out `={`; cause unknown, probably the tool trimming its argument): end both texts on a non-space character, and read the diff after the edit. Again in B-183: two `" to carve at " +` lost their space, and only a reviewer saw it. (2026-12-12, 2026-12-14)
- Scripted edits must fail unless the target occurs exactly once: `sed` on `  biome: z.string().optional(),` also changed the biomes route's schema in `router.tsx`, silently, and it sat there for days. (2026-11-04)
- Bash tool: a 138-line command with a long heredoc of JS failed ("unexpected EOF while looking for matching `'`"); small repros pass; others failed at about 130, 74 and 60 lines (the last 2026-11-19), cause unknown. Write long scripts, and any holding backslashes (a quoted heredoc lost one, 2026-11-05), with the Write tool and run the file, never inline. (2026-11-04)
- Bash: in `${var/pattern/new}` a `[ ]` is a glob, so a `- [ ] B-032` claim was committed unedited: edit with the Edit tool or Node. Single-quote regexes holding `$` (double quotes made `\$` a trailing backslash and dropped `$name`: false empty greps). A JS `replace()` replacement with `` $` `` or `$'` splices in text (lessons.md grew 60 lines): use `split().join()`. (2026-11-06, 2026-11-18)
- A pipe hides the exit code of what it reads: `git` or `node tools/jar.js` piped into `Select-Object -First N` can end with exit 255. Capture a command's output in a variable, check its exit code, then filter (the `checker-pipe` check blocks piping `check-knowledge.ps1`). (2026-11-13, 2026-11-18, 2026-11-19)
- Some pack JSON holds `//` comments (RU's `common.json`, some biome files in jars), so plain `JSON.parse` fails: drop comment lines first, in a script file (a regex through `sed` in double quotes lost its backslashes). BetterEnd's worldgen JSON, and text PowerShell pipes into Node, start with a byte-order mark (U+FEFF): strip it first. (2026-11-05, -22, -25)
- `unzip -l <jar> '<dir>/*'` and `unzip -Z1` with a pattern listed 30 entries where the jar held 524 (B-102, twice; `*` does not cross `/`, confirmed 2026-12-23: unpacking `net/minecraft/client/*` left out every subfolder): count a jar's entries with `node tools/jar.js list`. A `grep -r` over all of `reference/source/` ran past the 2-minute limit (cause unknown, probably its size): search a named subfolder, in the background. (2026-12-03)
- Read mod jars with `node tools/jar.js` (list, read, class, grep): it reads every entry, `grep` also opens nested archives and gzipped `.nbt` files, it finds the JDK itself, and a search always says how much it covered. Filter its hits before any `head`: lang files filled the first 30 and hid six structure tags, so B-035 nearly let Twilight landmarks into the overworld. (2026-11-06, 2026-11-18)
- `node tools/jar.js` patterns are JavaScript regexes, so `(?i)` fails ("Invalid group"): use `[Gg]oal`. `grep` prints only the first match in each entry: read the entry for the rest. Unpatched Minecraft classes are in `libraries/net/minecraft/client/1.21.1-*/client-*-srg.jar` (Mojang names despite the name); NeoForge's client jar holds only the patched ones (an analyst, B-046). (2026-11-23, -24)
- `node tools/jar.js read` of the LDLib2 jar's manifest ran past the 2-minute tool limit (a researcher, 2026-11-21; cause unknown, other reads of the same jar were quick): run a jar read that may be slow in the background, and read the source clone in `reference/source/` where there is one. (2026-11-21)
- `tools/jar.js` reads only the mods folder. For NeoForge and vanilla classes run `javap` from Prism's bundled JDK on the jars under Prism's `libraries`, with each classpath entry converted by `cygpath -w`: Git Bash passed POSIX paths joined with `;`, and Windows `javap.exe` answered "class not found" and empty results that looked like missing methods (a Fable researcher, 2026-11-30). (2026-11-30)
- `node tools/jar.js list` doesn't open nested jars: Sodium's showed only its 114-entry outer jar, the real mod sitting in `META-INF/jarjar/` (an analyst, B-042). For a jar-in-jar mod use `grep`, which opens them, or extract the inner jar. (2026-11-22)
- Subagents share the parent's scratchpad: a reviewer ran `rm -rf` on folders there, assuming it was alone. Give each its own subfolder. Analysts, reviewers and researchers have no Write or Edit tool, so say how to write files (a Node script, or PowerShell `[IO.File]::WriteAllText`), long files in parts (47 KB inline: ENAMETOOLONG). Sum shares from unrounded values. (2026-11-04, -19, -20)
- Check a scratch copy of a jar against the jar before correcting a claim from it: an extract in the scratchpad had 633 of 2,075 files by 2026-11-05 (cause unknown; subagents share that folder) and looked like proof that a true claim was wrong. (2026-11-05)
- A guard in an inline Node edit script must print why before `process.exit(n)`, and the command must stop on it: chained with `;`, a silent exit 1 read as success, and only a grep showed two gases.md source-title edits hadn't applied (bleach spec, 2026-11-20). (2026-11-20)
- Never edit a shell script while it runs: `sh` reads it as it goes, so a mid-run edit to `prototypes/caves/sweep.sh` ended it with "unexpected EOF". Copy it first, or wait. (2026-11-21)
- Git Bash has no `bc`, `rev` or `strings`: a reviewer's counting loop printed "bc: command not found" 31 times. Do arithmetic in `$(( ))` or Node, reverse text with `awk` or Node, and read a class's strings with `node tools/jar.js class` (its `// String` lines). (2026-11-20, 2026-11-21, 2026-11-23)
- GNU `tar` in Git Bash reads the `C:` of an absolute archive path as a remote host ("Cannot connect to C: resolve failed", a B-118 reviewer): pass `--force-local`, or use a relative path. (2026-12-05)
- Git Bash (MSYS) rewrites path-like args: `//` reached Node as `/`, `/histogram` became a Windows path, `ref:.agents/x` broke `git show` (a false mismatch). Prefix `MSYS_NO_PATHCONV=1` (it stops `/c/...` converting too: `git -C /c/...` failed; write `C:/...`) or pass the text in a file; `/c/...` in a `node -e` string is never converted: use `cygpath -m`. (2026-11-21, -22, 2026-12-01)

- Robocopy exits 1 (files copied) or 3 (copied, extra files already there) on success, and only 8 or more is a failure: the tools reported two good copies as "failed" (B-046). Read its summary table, or treat `$LASTEXITCODE -lt 8` as success. (2026-11-23)
- Git Bash `tail` (GNU coreutils 8.32) rejects the legacy `-4` count flag with more than one file (`option used in invalid context -- 4`, exit 1): always write `tail -n 4 a.log b.log` and check each command's own exit line. (2026-12-03)
- PowerShell's default output encoding turns arrows, curly quotes and section signs into control characters or bare quotes, so `ConvertTo-Json` read by Node throws: set `[Console]::OutputEncoding` to UTF-8 in the same command (it stays set for that console, so a test must set the old one first). Never try such a fault with a real process while other sessions wait: every older `headless-test.js` reads its command line, and one test ended about 20 waits. (2026-12-23)
- `gh api .../jobs/<id>/logs` refuses a log with colour codes ("the response contains terminal escape sequences"): add `--allow-escape-sequences`. In such a log a download that took 0.07 s does not prove a cache was used: a run with no cache shows the same. Compare with a run that had none. (2026-12-23)
- `powershell.exe -File tools/recycle.ps1` from Git Bash is refused by the execution policy (`suite/heddle/logs/`): run the script from the PowerShell tool, where it works. (2026-12-24)

## Git

- `git add` on a file another session may edit (`log.md`, `now.md`, an index, a guide) also stages its uncommitted lines: prefer isolated task worktrees (`git-and-prs.md`), stage explicit paths, and inspect `git diff --cached` before committing ([Git, Branches & PRs](../guides/git-and-prs.md)). (2026-11-04, -20, -21, -28, 2026-12-12)
- `git worktree add -b <branch> <folder>` that fails on the folder ("already exists") has already made the branch, so the same command then fails on the branch: check the folder first, and take the exit code from git itself, not from a pipe's `tail`. (2026-12-23)
- `git status` once listed a tracked file as deleted (`minecraft/config/jei/server/world/default/jei-server.ini`) with the warning "could not open directory", while the file was there and untouched; the next `git status` was clean. Cause unknown, probably another program holding the folder for a moment. Look at the file and ask again before restoring or committing anything. (2026-12-23)
