---
title: Knowledge & Session Tools
summary: Canonical doc/repo verification (verify.js, check-knowledge-v2.js), where-said and open-items drift tools, ID guard, command checks, and Claude Code plugins.
kind: guide
status: active
updated: 2026-12-30
covers:
  - .claude/knowledge.json
  - tools/stale-pages*
  - tools/check-mods.js
  - tools/id-check.js
  - tools/server-names.js
  - tools/where-said.js
  - tools/open-items.js
  - tools/mods-guard.js
  - tools/mods-restart.js
  - tools/spare-watch.js
relates_to:
  - knowledge/maintainer/session-analytics.md
  - knowledge/maintainer/antigravity-delegation.md
  - knowledge/decisions/0009-session-integrity.md
---

# Knowledge & Session Tools

## Canonical Verification & Drift Tools

Every contributor and CI check relies on cross-platform Node verifiers ([ADR 0018](../decisions/0018-knowledge-v2-fractal-architecture.md)):

- **`node tools/verify.js [--changed] [--ci --public]`:** Full verification suite covering strict docs (`check-docs.js --strict`), Knowledge v2 invariants (`check-knowledge-v2.js`), generated indexes, mod dependencies/tiers/`.pw.toml`, why a mod is off (`reference/mods-off.json`) and the versions our own mods are built against (`check-mods.js`), repo hygiene, secrets, registry IDs, KubeJS lint, commands sync, suite schemas/typings, and Antigravity rule twins.
- **`node tools/check-knowledge-v2.js`:** Strict validator (also run inside `verify.js`) enforcing bounded-fractal v2 frontmatter, byte budgets, max directory depth `<= 3`, folder `index.md` coverage, live `covers:` globs, zero deprecated live docs, and standalone `suite/` purity.
- **`node tools/where-said.js <term>... [--all] [--expect-none]`:** Searches `knowledge/` (excluding `archive/` and `lessons/archive/` unless `--history`), `.claude/rules/`, `AGENTS.md`, `CLAUDE.md`, and companion plugin docs when a decision changes wording. Run it on the old wording and mend every hit in the same change. It never reads the docs of our own mods or the scripts, so for any changed wording also `git grep -n '<old wording>' -- suite fixes minecraft/kubejs`.
- **`node tools/open-items.js list|match|mark`:** Tracks open GitHub Issues (`--kind issue`), `now.md` items, `Open questions` bullets, and pending markers (`untested`, `unconfirmed`) with `git blame` dates, matching them against post-dated session digests.
- **`node tools/check-issues.js`:** Checks that every link in an open issue reaches a live file (issues need full `https://github.com/...` links) and that triaged issues carry one `type:`, `status:` and `area:` label. Runs weekly and after doc changes on `main` (`.github/workflows/issues.yml`), never as a pull request gate.
- **`node tools/stale-pages.js`:** Finds live pages and open issues that name what is gone, call open what is done, or disagree with the code (rules at the top of the tool; options in [COMMANDS.md](../../COMMANDS.md)). `SURE` is proved by the machine; `look` needs a reader (3 of 48 were right as they stood in the first report).
  - Mend the page. A finding that is right as it stands goes in `tools/stale-pages-accepted.json` with the reason; an entry that meets nothing any more is reported.
  - To watch another number, add it to `tools/stale-pages-facts.js` with the file that owns it. `node tools/test-stale-pages.js` holds a planted fault and look-alikes for every rule.
  - **Reading pass**, for what no rule can prove: `pairs` lists pages that share a subject, readers (at most four at once) write one finding a line with both quotes, and `quotes` strikes out any that isn't in its file. Judge a sample before mending. The first report, with the brief: [2026-12-24](../../reference/research/2026-12-24-knowledge-findings.md).
- **Local legacy `tools/check-knowledge.ps1`:** Kept only for backwards compatibility with older local Claude Code plugin hooks; all repository verification checks (including missing required dependencies, `testpack-tiers.json` parity, `sources.json` lag, and untracked `.pw.toml` files) now run cross-platform inside `node tools/verify.js`.

## ID Guard & Command Checks (`.claude/knowledge.json`)

- **ID guard (`okf-knowledge`):** Validates quoted `namespace:path` strings when Claude writes under `minecraft/kubejs/`, `datapacks/`, `config/`, or `defaultconfigs/` against enabled namespaces in `reference/modlist.csv` (plus `minecraft`, `c`, `neoforge`, `kubejs`, `faetouched`) and `reference/dumps/` + `reference/dumps/extra-ids.txt`.
  - Reloads dumps only after a PowerShell command naming `dumps` or `modlist.ps1`, and reads `.claude/knowledge.json` from the active worktree (so merging `main` updates `guard.namespaces` immediately).
  - Node/PowerShell generator scripts bypass Write/Edit hooks, so look up the IDs they will write in the dumps first; `tools/id-check.js` finds the rest afterwards.
- **`tools/id-check.js`** (in `verify.js`, here and on GitHub) fails on every name in the strings of `minecraft/kubejs/`'s scripts and data, commands in them included, that is unknown: not in `reference/dumps/`, and defined by no file of the pack or the suite.
  - **A right name it doesn't know** goes into an `extra-ids-<mod or system>.txt`, once seen in the jar or the source, under a line that says where.
  - **A name of ours that no registry holds** (a Stint file, a client model, a sound of `sounds.json`, a step type) needs a word on that line: `faetouched:armour.ring_link  # held by nothing: a sound of sounds.json`. The [pack server's ID check](../guides/testing/headless-server.md) reads the same line, so it is written once. Without it `id-check` fails and names the file.
  - **It goes by what the repository shows** (`tools/server-names.js`): dumps, data files, `create(...)` and `.id(...)` in scripts, a suite mod's registers. If a registry does hold a name it asks about, write which: `# held by minecraft:sound_event`. It doesn't ask about other mods' names, nor about a thing behind a gate that has a name in the language file.
  - **What is no name of a thing** (a tag that KubeJS wants without its `#`, a name a test makes up) goes into `harmless` in `tools/id-check.json`, with its files and the reason. An entry that nothing needs any more fails.
  - **What it can't see:** that a name is of the wrong kind (a sound where an item belongs), a name put together while the script runs, and whatever stands in `config/`, `trees/` or `ldlib2/`.
- **Command checks (`commandChecks`):** Regex guards (`block` or `warn`, optionally scoped to `Bash` or `PowerShell` with `ignoreCase`) enforcing shell/git traps mechanically.
  - **A blocked command means: do it another way,** never rephrase it until the check lets it pass. If a check blocks what it shouldn't, mend its pattern.
  - Use `[ \t]+` instead of `\s+` so patterns do not match across newlines; edit `.claude/knowledge.json` surgically instead of re-serializing.
  - Workflow for adding/changing a check: add positive + look-alike cases to `tools/test-command-checks.js`, run it, run `node tools/agents-rules.js` to sync `.agents/rules/command-checks.md`, and commit both.

## Session Lifecycle, Game Watch & Lessons Routing

- **Session integrity ([ADR 0009](../decisions/0009-session-integrity.md)):** The `[session]` note runs at session start, after `/clear`, and after 6 idle hours, reporting git state, hook status, plugin health, and `now.md` age across this repo and `<claude-mods>`. Keep `knowledge/now.md` concise (`<= 60` lines, `<= 8` active items).
- **Lessons routing:** Put new lessons in the narrowest home first ([Lessons](../lessons/index.md)): command check → path-scoped lesson under `knowledge/lessons/` → owning doc's Invariants → always-loaded core lesson (`shells-and-git.md`, `agent-tools.md`, `pack.md`). Run `node tools/agents-rules.js` after editing `knowledge/lessons/` or command checks (it writes `.claude/rules/`).
- **Game watch (`.claude/game-watch.json`):** Watches KubeJS logs, script lines in `latest.log`, and crash reports during playtests (`/game`, `/game clear`); reports unreadable or `> 4 MB` logs once in a `[game]` note.
- **Author-only slash commands:** `/knowledge`, `/handoff`, `/route chart`, `/game`, and `/companion` are invoked directly by the user in Claude Code (not callable by models).
- **Desktop session RAM:** Each open unarchived desktop session holds ~200–400 MB; archiving a parent session also archives its nested child sessions.

## Claude Code Plugins & Spare-Process Mitigations

- **Opt-in per clone ([ADR 0020](../decisions/0020-public-project-for-contributors.md)):** `git config faetouched.maintainer true` turns on the maintainer-only hooks (`mods-guard.js`, `histogram.js auto --background`); without it they do nothing. `node tools/maintainer.js` shows the state. All plugins, `game-watch` included, are enabled in the maintainer's user settings, never in the shared `.claude/settings.json`.
- **This machine's folders:** `.claude/knowledge.local.json` (`session`, such as `{ "session": { "repos": [".", "<claude-mods>"] } }`) is git-ignored and overrides the shared file for those keys only. A session started in a worktree doesn't see them.
- **Updating plugins:** Always run `tools\update-mods.ps1` and start a new session — keep marketplace auto-update off so plugins never swap mid-session. Make plugin code changes in `<claude-mods>` with version bumps and fake-engine tests.
- **Headless CLI (`tools\claude.ps1 -p`):** Signed in separately via `tools\claude.ps1 auth login`; that login expires ("this login reached its time limit", exit 1), and only the author can renew it. Use `--no-session-persistence --strict-mcp-config --tools ""` from a clean environment (dropping `CLAUDECODE` / `CLAUDE_CODE_*`) for background summaries that leave no transcript.
- **Spare-process bug & three-layer mitigation:** Claude Desktop's `--await-claim` spare processes fail to register plugin hooks (`okf-knowledge`, `model-router`, `game-watch`) upon claim (`/reload-plugins` does not restore them). Three defense layers cover it (`node tools/test-mods-guard.js`, `test-mods-restart.js`, `test-spare-watch.js`):
  1. **Primary — Spare block (`node tools/spare-watch.js --block`):** Places an empty read-only file at `<profile>\claude-code-spare` under `%LOCALAPPDATA%\Claude-Data` so `prewarmSpare()` cleanly falls back to cold starts with full hooks (`--status`, `--unblock`).
  2. **Fallback — Spare watcher (`tools/spare-watch.js`):** If an app update clears the file block, a WMI listener terminates unclaimed `--await-claim` processes `< 15 s` old (`--stop`, `--install-task`, `--remove-task`).
  3. **Last resort — Cold restart (`tools/mods-guard.js` + `tools/mods-restart.js`):** `UserPromptSubmit` hook detects missing plugins (no `.claude/<mod>.status.json` names the session, and its process is spare-born or no file is newer than it), holds the first prompt, terminates only that spare-born PID once idle so the app resumes cleanly with `--resume`, or warns the session if restart fails.

## Sources

- Archived v1 snapshot: [knowledge-tools-v1.md](../archive/maintainer/knowledge-tools-v1.md).
- Mod-jar inspection promoted to: [Reading Mod Jars & Sources](../guides/reading-mod-jars.md).
