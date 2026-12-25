---
title: "Lessons: Agent Tools & Workflows"
summary: "Always-loaded web, Grep/Glob, browser preview, subagent forecasting, approval etiquette, and Claude/Antigravity harness traps."
kind: reference
status: active
load: always
updated: 2026-12-24
relates_to:
  - knowledge/lessons/index.md
  - knowledge/maintainer/model-routing.md
  - knowledge/maintainer/knowledge-tools.md
---

# Lessons: Agent Tools & Workflows

Always loaded into every agent session. One line per lesson: rule, why, and date learned.

## Tools

- Web sources, causes unknown: `nexusmods.com` 403, `vorpx.com` 429 (don't retry or route around: use `gh` or a search, or say it's unread). For Reddit ask Gemini: `node tools/agy.js reddit <question>` ([model routing](../maintainer/model-routing.md)). Modrinth's `/v2/search` gave 0 hits on real projects, so empty proves nothing: query `/v2/project/<slug>` and CurseForge. (2026-11-07, -18, -24)
- WebFetch hands back a small model's summary, and that can be wrong or empty: two wiki pages came back as the question's own topics with no detail, and a GitHub issue was cited for something it doesn't say. A summary that only repeats what was asked is no evidence; read GitHub issues and code with `gh api`. (2026-12-24)
- Check a fetched source file is the file, not an error page, before citing it: a researcher saved Prism's `PreLaunchCommand.cpp` from the develop branch as a "404: Not Found" body (the file had moved), and a reviewer found it (B-050). Look at its first lines or size. (2026-11-23)
- A shallow sparse clone of a big GitHub repo (`git clone --depth 1 --filter=blob:none --sparse`, GTNH's modpack repo) hung after about 2 MB, cause unknown (a researcher, 2026-11-23): run a clone in the background, and fetch only the files needed with `gh api repos/<owner>/<repo>/contents/<path>` or `git/blobs` instead. (2026-11-23)
- Grep and Glob false empties: a folder-prefixed `glob` under a folder `path` found nothing, twice; Grep skips git-ignored folders (`minecraft/logs`), `path` at `minecraft` missed 27 injectors, and Glob missed 9 tracked PNGs in a worktree. A false empty passes as a clean scan: keep globs to file names, confirm with `grep -r` or `git ls-files`. (2026-11-05, -18, -25, 2026-12-01)
- Grep tool: a very long matching line comes back as `[Omitted long matching line]` (seen in `log.md` and a playbook, 2026-11-06; probably a length limit), so the text isn't shown: read that line with Read. (2026-11-07)
- When auto mode gives "no verdict", Bash and Agent stop but `Read` and `Grep` still work: use them, come back later, and don't switch shells to get past it. It cleared in under an hour. A mod hook that adds a label to a call after auto mode reviewed it gave the same (`unarchive_session`): resend the call with the label already in place. (2026-11-05, 2026-11-25)
- Before a Fable run, a usage reset, a scheduled task or run, starting a session on a higher model, or briefing a session that runs a server or a tool with terms, read [delegation and briefs](../maintainer/delegation-and-briefs.md): the meters, reset timing, model switching and brief wording are there. (2026-11-19)
- A session the desktop app starts from its spare process loads no mods. A file in place of the spare folder stops spares (`spare-watch.js --block`, B-077), mods-guard restarts one that slips through (B-074), else warns: say so in the first reply, get reviews from a `general-purpose` subagent, keep the checks by hand ([knowledge tools](../maintainer/knowledge-tools.md), B-061). Again in nested sessions with no record of a restart, cause unknown (2026-12-22, -23; in the second the command checks did answer, though the notice said they were off). (2026-11-06, -24, -27)
- Before updating, testing or debugging the Claude Code mods, read [knowledge tools](../maintainer/knowledge-tools.md) "Claude Code Plugins & Spare-Process Mitigations": `update-mods.ps1`, version bumps, the fake engine, and headless tests (`tools/claude.ps1 -p` works since the CLI was signed in, 2026-11-23). (2026-11-19, 2026-11-25)
- Auto mode refused `request_directory` (for `D:\Modding`, 2026-11-10) and `run_scheduled_task` (2026-11-11) with no reason given, cause unknown: don't retry or try other paths. Keep the work inside the project (commit files there, use a worktree), or ask the author to grant the folder or to click Run now in the app. (2026-11-10, 2026-11-11, 2026-11-22: `request_directory` for `D:\Modding\claude-mods` again)
- A "no differences" result needs a control: two Edits to an unread file failed, the comparison sent in the same message ran anyway, compared the export with itself and reported a match. Don't send a check in the same message as the edit it depends on, and give a comparison a step that must differ (`pack-data.js compare` takes the recipes out and counts what changes). (2026-11-13)
- When AskUserQuestion comes back "they sent a message instead", the message's text isn't in that result: it arrives with the next tool result. Don't call `wrap_up` to say it's missing: it allows one call a turn, so the next-step box kept a stale "nothing built" recap while work went on. Make the next useful tool call and read the message there. (2026-11-18)
- Session messages: `SendMessage` to a session's short name failed ("No agent named ... reachable", cause unknown); its full title from `ListAgents`, or its `local_` id, worked. A `notify_when_idle` sent to a session already idle fired at once for the turn it had finished, twice, so re-subscribing loops: check `git log` and ask the parent to say when the work lands. (2026-11-21)
- The browser pane shows a `file://` page as a static snapshot: no scripts, and page tools refuse it. To test a page's script (the session meter window), serve a copy from a scratchpad `node` server through a temporary `.claude/launch.json` entry, and remove the entry afterwards. (2026-11-21)
- When a fix moves numbers between buckets (attribution, shares, totals), compare every bucket and the total against the committed code on real data, not just the one that was wrong: the meter's "elsewhere" fell 113% -> 1% and looked fixed, while early resets had silently lost credit (a reviewer caught it). (2026-11-21)
- When relaying a subagent's simulated forecast to the author, quote the case with every known limit modelled, not the best case: PB was promised at about 3x from the analyst's run without region borders, while its own realistic case (+16-32%) is what the game measured (2026-11-20). (2026-11-20)
- An approval question the author skips or answers "[No preference]" is not approval, and a question they answer with a question gets an answer and the choice back, not a choice made for them: B-072 answered "will Gemini keep the conventions?", picked "nothing from the cast" itself and started paid Gemini runs on a skipped go-ahead; the author stopped them. Ask again and wait. (2026-11-25)
- A patch to send a mod developer should match their code style (explicit types, final locals, braced loops, `@SuppressWarnings` casts), not be written short: the Azimuth patch is the example ([Azimuth](../technical/mods/performance/azimuth.md)). (2026-11-25, B-063 audit)
- The browser pane isn't signed in to claude.ai, so a published artifact shows a sign-in page there. To check a page that a script fills, serve its folder from a scratchpad `node` server through a temporary `.claude/launch.json` entry, check that copy (console errors, sideways scroll at narrow width), then remove the entry. (2026-11-27)
- In a session that runs in its own `.claude/worktrees/` checkout, the Write tool refuses paths under the main checkout, `.tasks/` worktrees included (five files refused at once, 2026-12-22): switch the session's own worktree to the new branch and write there. (2026-12-22)
- Messages from other sessions can wait until a turn's tool calls pause: a "start no clients or builds" sent from 23:14 on was read only at 00:26, and in between a session made six client starts and about eight Gradle builds in one turn. End the turn between long runs, and run them in the background. (2026-12-23)
- `TaskStop` on a background shell once left the script that the shell had started alive, and it went on to take its turn in the queue (2026-12-23, cause unknown): give a long chain a stop file that it checks before each step, and look for its process after stopping it. (2026-12-24)
- The PDF reader fails on this computer because `pdftoppm` is missing (a researcher, 2026-12-23): look for the same text as a web page, or say that the source is unread. (2026-12-24)
