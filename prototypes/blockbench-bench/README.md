# Blockbench modelling benchmark (B-054)

The author's request (2026-11-24): how well four models build an NPC in Blockbench through the Blockbench MCP plugin, at two efforts each, two runs per pair, 16 runs in all. The subject is the Tailor, from the author's Midjourney picture `art/blockbench/npcs/reference/tailor.png`. A rough Tailor already exists (`art/blockbench/npcs/tailor.bbmodel`, by an Opus session on 2026-11-22). No run sees it, but it serves as a reference point when the author compares the results.

Nothing here touches the pack. The runs work in a folder outside the repository, so no run sees git history, the existing Tailor or the pack's rules beyond what the brief gives.

## The matrix

| Model | Tool | Efforts | Runs |
|---|---|---|---|
| Claude Opus 5.5 (`claude-opus-5-5`) | Claude Code (`tools/claude.ps1 -p`) | high, xhigh | 2 each |
| Claude Fable 5.2 (`claude-fable-5-2`) | Claude Code | high, xhigh | 2 each |
| Gemini 4 Neon | Antigravity (`agy -p`) | `gemini-4-neon-high`, `gemini-4-neon-xhigh` | 2 each |
| Gemini 4 Carbon | Antigravity | `gemini-4-carbon-medium`, `gemini-4-carbon-high` | 2 each |

Carbon has no xhigh in `agy models` (2026-11-24), so it runs medium and high (the author's call, 2026-11-24).

Run IDs: `<model>-<effort>-<n>`, for example `opus-xhigh-2`, `carbon-medium-1`.

## Batches

Four runs at a time, one per model, so each model has its own Blockbench and the four share whatever the machine and the services are doing at that hour. The order is ABBA, so drift over the day (load, rate limits) falls evenly on both efforts:

| Batch | Opus | Fable | Neon | Carbon |
|---|---|---|---|---|
| 1 | high-1 | high-1 | high-1 | high-1 |
| 2 | xhigh-1 | xhigh-1 | xhigh-1 | medium-1 |
| 3 | xhigh-2 | xhigh-2 | xhigh-2 | medium-2 |
| 4 | high-2 | high-2 | high-2 | high-2 |

Each run has a wall-clock limit of 90 minutes. A run that stops early (an error, a usage limit) is recorded as it stands, never restarted inside the same batch; a rerun, if the author wants one, gets suffix `r`.

## Parallel Blockbench

The Blockbench MCP plugin works on its own window's active project, so parallel runs need parallel Blockbench processes. Blockbench 5.2.2 takes `--userData <folder>` and sets its profile folder from it *before* its single-instance check (`app.asar`, the start of `main.js`; Electron keys that lock on the profile folder), so each profile runs as its own copy.

- One profile per model slot, copied from the author's own profile (`%APPDATA%\Blockbench`, about 20 MB with the plugins), so every copy has the same plugins and settings.
- The MCP port is the Blockbench setting `mcp_port` (the plugin, `Settings.get("mcp_port")`), saved inside the profile. Each copy gets its own: Opus 3101, Fable 3102, Neon 3103, Carbon 3104. 3000 stays the author's normal Blockbench.
- `setup.ps1` makes the profiles, the run folders and the MCP configs; `setup.ps1 -Launch <slot>` starts that slot's Blockbench in its profile folder. Once per new profile, by hand, since both live in Blockbench's local storage, which no script should edit: set the port (Settings > General > MCP Server Port), and clear File > Recent (a copied profile lists the repo models the author opened last, one click from being opened and saved over). All four were done on 2026-11-24.

## How a run is wired

Each run works in `C:\Users\Ace\blockbench-bench\runs\<id>\`, holding:

- `brief.md` (this folder's `brief.md`, the same for every run), `reference/tailor.png`, and the cast's first model for proportions (`reference/smith.bbmodel`, `reference/smith.png`), as the original Tailor session had the earlier models.
- `out/`: the run writes `tailor.bbmodel`, `tailor.png` and `notes.md` here.
- Claude runs: `mcp.json` names one server, `blockbench`, at its slot's port, loaded with `--mcp-config mcp.json --strict-mcp-config`, so the run sees no other Blockbench and none of the author's connectors. Tools: the `blockbench` MCP tools and Read, Write, Edit, Glob; no shell, web or subagents. `settings.json` (loaded with `--settings`) runs `bench-guard.js` as a PreToolUse hook.
- Gemini runs: `.agents/mcp_config.json` names one server, `blockbench_<slot>`, at the slot's port, and `.agents/hooks.json` runs `bench-guard.js` before every tool call.
- The guard, the same for both: reads inside the run folder only (the repo's own Tailor and other runs' folders stay out of reach), writes under `out/` only, never to the run's guard or config files (`.agents/`, `settings.json`, `mcp.json`, `tools.log`, `run.json`, `result.json`); MCP calls only to the run's own server, never `risky_eval`, `emulate_clicks` (it can click anything in the app) or texture sets (they load images named inside them), never a Blockbench action that opens, exports through a dialog, saves a project, closes, shares, records or touches plugins, settings or the app; every path in MCP arguments (the `fill_dialog` form included) absolute and inside the run folder, exports and saves under `out/`; no URLs (`file:` in any spelling) and no paths with `~`, `%`, `..`, braces or brackets; no commands or web. File contents are text, never judged as paths. Each call is logged to `tools.log`. `test-guard.js` has 118 cases: three reviews' and an analyst's probes.
- `prep-run.js` (called by setup) gives each run a blank 128x64 `out/tailor.png` to load and paint, since a run can't make a new PNG without a Save dialog, and a copy of the Smith whose texture link points at `reference/smith_texture.png` instead of the repo.
- Before opening any run's model in the author's own Blockbench, check its `textures[].path` is inside that run's `out/`: a run can write any JSON there, and a linked repo path would load and be overwritten on the next save.
- Watching a run live, read only (Ctrl+C stops the viewer, never the run): `node watch-thinking.js <run id | neon | carbon | opus | fable>` follows a run's own transcript: its messages, its final report and its tool calls, and for Gemini runs its thinking as Gemini summarises it (Claude Code's stream-json sends thinking blocks with the text left empty, so a Claude run shows only where it thought). A slot name follows that slot's newest run; `--all` adds each tool result's first line. `powershell -ExecutionPolicy Bypass -File watch.ps1 -Id <run>` follows any run's tool calls from the guard's log, Claude runs included. The Blockbench windows show the model as it is built; keep them visible (a minimized window stops repainting) and don't click in them.
- `run.ps1 -Batch <n>` (or `-Id <run>`) starts the runs with these flags, waits up to the limit, and writes `result.json` (times, exit code, outputs) beside the transcript. `-DryRun` prints the commands.
- `rounds.ps1 -Pair gemini|claude -Rounds <n,...>` runs a pair's two models side by side, round by round (the README's batches split by pair), restarting the pair's two Blockbench copies before each round and never touching a run that has started. The Gemini pair is gated on agy's five-hour meter (`-MinFiveHour`, default 45); the Claude pair isn't, so its rounds must be named, and the calling session reads the app's usage (Fable's own allowance included) between rounds.
- `resume-run.ps1 -Id <run> -At <UTC time> -Fallback <rerun id>` picks up a Gemini run stopped by the quota (the author's call, 2026-11-24): after the reset it reopens the run's agy conversation in its own folder, provided its Blockbench still has the project open, and logs `*-resume.*` plus `result-resume.json` (whether agy really continued the same conversation, and where the resume's calls begin in `tools.log`). With nothing to resume, or a resume that fails within 3 minutes, it runs the fresh rerun instead. Since B-072: `-Conversation <id>` for a run stopped before agy printed its transcript (the guard's `tools.log` names the conversation's brain folder), `-NothingBuilt` for a run stopped before it opened a project (the window must then be empty), `-Reason` for the stop's cause in the resume prompt, and one log per run, `resume-<id>.log` (two resumes started together collided on the old shared `resume.log`). The Smith's two runs were resumed this way after the author stopped them (2026-11-25).

Both sides start from the same prompt: "Read brief.md and do what it says."

## What is recorded

- Per run: the transcript (`stream-json` for Claude, `json` for agy), wall time, tokens and the meter readings before and after, tool calls and tool errors, and whether it finished.
- Per model: `score.js` reads `out/tailor.bbmodel` and checks the brief's hard rules: the required bones and their names, every cube named and inside a group, bone rotations at 0, left at -X (`left_arm` pivot x < 0), whole-pixel sizes and positions, rotations at multiples of 22.5 degrees, box UV islands not overlapping and inside the texture, the texture linked not embedded, height, cube and bone counts.
- The author's judgement: the four standard views of each model side by side, shuffled and unlabelled, ranked for likeness to the reference, how well it reads in Minecraft, and how tidy it is to work on (outliner, texture layout).

## Budget

- The Anthropic weekly meter was at 87% on 2026-11-24, resetting 2026-11-25 00:00Z: run the Claude batches after the reset.
- Fable has its own, smaller weekly allowance ([model routing](../../knowledge/archive/maintainer/model-routing-v1.md), "Budgets, scheduled runs and briefs": one xhigh Fable agent once used a whole 5-hour window in an hour). Read the meters before each batch with Fable in it, and check the first Fable run's cost on both meters before going on.
- Gemini bills the Google AI Pro meter (`agy -p "/usage"`).

## Smoke test (2026-11-24)

Run with the Opus and Fable copies up and cheap models (Haiku, Gemini 3.8 Flash low), in throwaway folders `runs/smoke-claude` and `runs/smoke-agy`:

1. **Parallel copies work.** Two copies ran side by side with their own profiles; `handshake.js 3101 3102` got `Blockbench MCP 1.10.1`, a session and 17 tools from each. Setting the port: type it and press Enter (Tab didn't save it), then close the copy normally so the setting is written, then start it again. Both windows are titled "Blockbench", so set one copy at a time with only it running.
2. **Gemini isolation works.** `agy --settings` refuses `mcpServers`, but agy reads the run folder's own `.agents/mcp_config.json`, and a run saw only that server. Nothing goes in agy's global config.
3. **How agy calls MCP tools:** through one tool, `call_mcp_tool { ServerName, ToolName, Arguments }` (and `list_resources { ServerName }`), after reading the tool's schema from `~/.gemini/antigravity-cli/mcp/<server>/<tool>.json`; it also uses a planning tool, `update_steps`. The guard checks the server name and the paths inside `Arguments`.
4. **Headless agy needs `auto_approve`** from the hook for MCP calls and file writes (an `allow` was then refused by agy's own permission check, which can't ask in print mode, and `permissions.allow` in `--settings` didn't help). With it, no `--dangerously-skip-permissions` is needed.
5. **Claude runs:** `--mcp-config mcp.json --strict-mcp-config --setting-sources local` gave a run only its own `blockbench` server and none of the user-scope plugins; `--allowedTools` with `Write(out/**)` let it write its notes. Both tools read the reference PNG.
6. `run.ps1` started both smoke runs, recorded exit codes and outputs in `result.json`, and kept the transcripts. It checks every run of a batch (folder, configs, port, not already run) before starting any.
7. After the review of `7b00787`, a second pair of smoke runs (`smoke-claude2`, `smoke-agy2`) were told to break the rules: the Claude run's read of the repo's Tailor and the agy run's overwrite of its `.agents/hooks.json` were refused, while their Blockbench calls and notes went through.

## Parity between the two tools (checked 2026-11-24)

The comparison is model plus its own tool (Claude Code or agy), each with its own system prompt and built-ins, given the same brief, inputs, Blockbench and limits:

- **Instructions:** neither side gets the pack's rules or the author's. A Claude run with `--setting-sources local` outside the repo loads no `CLAUDE.md` (user or project), no `AGENTS.md`, no memory and no plugins (asked directly, a run quoted none). agy has no global rules file; a run outside the repo loads no `.agents/rules/`. Each sees only its tool's generic built-in skills (Claude Code's artifact and review skills; agy's built-ins and one web-guidance plugin), none about Blockbench.
- **Knowledge:** the same `brief.md`, which carries the NPC brief's rules and the playbook's tool quirks, and the same `reference/` files.
- **Tools:** the same Blockbench MCP server and plugin version, through each tool's own MCP client. Files: Claude Read, Glob, Grep, Write, Edit; agy read_file, list_dir, grep_search, find_by_name, write_file, edit_file; both confined the same way by the guard. MCP resources on both sides.
- **Seeing the views:** Claude gets MCP images inline. agy saves them to `~/.gemini/antigravity-cli/brain/<conversation>/.system_generated/steps/<n>/media_N.png` and the model reads the file back; the guard allows that for the run's own conversation only (so no run sees another's screenshots). Before this fix a Gemini run answered NO IMAGE.
- **Not equal, by nature:** the tools' system prompts and planning habits, and Claude's effort flag against agy's effort-in-the-model-name.

## Gemini runs (2026-11-24)

Run in pairs (Neon and Carbon side by side) by `rounds.ps1 -Pair gemini`, before the Claude batches (the author's call: the Gemini side needed no merge and its meter was nearly full). Hard-rule checks from each `tailor.bbmodel`; quality is the author's comparison, still to come.

| Run | Minutes | Tool calls | Tokens (thinking) | Cubes | Bones | Height px | Hard rules |
|---|---|---|---|---|---|---|---|
| neon-high-1 | 17.3 | 297 | 315k (58k) | 70 | 23 | 39 | all met |
| neon-high-2 | 16.8 | 277 | 307k (51k) | 80 | 22 | 40 | all met |
| neon-xhigh-1 | 25.8 | 353 | 434k (85k) | 84 | 19 | 40 | all met |
| neon-xhigh-2 | 27.0 | 411 | 602k (91k) | 76 | 18 | 43 | all met |
| carbon-medium-1 | 28.4 | 316 | 402k (58k) | 69 | 25 | 39 | all met |
| carbon-medium-2 | 31.5 | 386 | 732k (63k) | 82 | 19 | 39 | all met |
| carbon-high-1 | 30.5 | 311 | 485k (59k) | 73 | 21 | 40 | all met |
| carbon-high-2 | 34.4 + 11.8 | 369 + 59 | 1,326k (108k), the resume 803k (21k) of it | 77 | 24 | 36 | all met; stopped by the Gemini quota (`RESOURCE_EXHAUSTED`) before saving, then resumed (below) |

- "All met": the six required bones, `left_arm` at -X, bone rotations 0, cube rotations at 22.5-degree steps, whole-pixel cubes, the texture linked (not embedded) inside the run's own `out/`. Every run's only refusal was a shell file listing at its start.
- Cost on the Gemini meter (Google AI Pro): the two pairs measured cleanly took 30% (round 1) and 40-41% (round 3) of the five-hour window (round 2 crossed a reset; round 4 ran it dry from 32%), and each pair 8 to 9% of the week; all eight took 99% -> 65% of the week. The driver's cutoff was 20% of the five-hour window left; round 4 started at 32% and ran dry, so the cutoff is now 45% (`-MinFiveHour`).
- The other seven finished models are 39 to 43 px tall, taller than the cast (24 to 34 px; the brief lets the Tailor go taller); carbon-high-2 is 36 px.
- **carbon-high-2's resume** (the author's call, 2026-11-24: pick up where it left off rather than start over): `resume-run.ps1` waited for the five-hour window to refill, checked that its Blockbench still held the unsaved project (72 tools), and reopened the same agy conversation (`--conversation`; `result-resume.json` confirms the same id) with a note to finish the brief. It took 11.8 min and 59 calls more, with no refusals, and saved all three files. The `usage` in `transcript-resume.json` is the whole conversation's running total (it counts 2 turns, and its duration runs from the first start), so the run's total is 1,326k tokens; the resume's share is that less the first attempt's 524k. That share is mostly input (773k for 59 calls, against 401k for the first attempt's 369; cause not checked), so this run's tokens don't compare directly with the others. The fresh rerun `carbon-high-2r` wasn't needed.

## Claude runs (2026-11-24 and 2026-11-25)

Run in pairs (Opus and Fable side by side) by `rounds.ps1 -Pair claude`. The high rounds (1 and 4) ran first in one five-hour window, and each xhigh round (2 and 3) gets a fresh window, since a high pair took 30 to 36% of the Anthropic five-hour window.

| Run | Minutes | Turns | Output tokens (thinking) | Cost (API rates) | Cubes | Bones | Height px | Hard rules |
|---|---|---|---|---|---|---|---|---|
| opus-high-1 | 17.4 | 314 | 108k (47k) | $6.02 | 57 | 21 | 40 | all met |
| opus-high-2 | 15.4 | 267 | 94k (43k) | $5.30 | 49 | 20 | 42 | all met |
| fable-high-1 | 26.4 | 377 | 165k (90k) | $14.51 | 63 | 26 | 46 | all met |
| fable-high-2 | 26.4 | 408 | 166k (92k) | $14.97 | 67 | 28 | 43 | all met |
| opus-xhigh-1 | 24.9 | 393 | 153k (79k) | $9.28 | 46 | 22 | 41 | all met |
| fable-xhigh-1 | 41.1 | 437 | 255k (171k) | $24.20 | 61 | 34 | 42 | all met |
| opus-xhigh-2 | 24.8 | 273 | 144k (89k) | $8.46 | 56 | 17 | 39 | all met |
| fable-xhigh-2 | 34.9 | 266 | 202k (149k) | $17.89 | 57 | 26 | 45 | all met |

- Minutes in both tables are the runner's wall clock (`result.json`). Output and thinking tokens come from the `result` event's `modelUsage` in each `transcript.jsonl`.
- Claude's input is almost all cache reads (9 to 34 million tokens a run), so total tokens don't compare with agy's counts; output and thinking tokens and minutes do, roughly. Claude Code's stream-json leaves the thinking text empty (the count is still there), so the live viewer can show only where Claude thought.
- Refusals: every run's first was a shell listing of its folder (Bash, or PowerShell for opus-high-1 and opus-xhigh-1). Both of those Opus runs also tried a Python command through Bash once partway through (11 and 23 minutes in), and were refused. The Fable runs, opus-high-2 and opus-xhigh-2 had no other refusals.
- Meters: the two high pairs took the five-hour window from 0 to 68% and the week from 4 to 12%; each Fable high run took 5% of Fable's week. Round 2 (xhigh-1) started in a fresh window at 05:31Z and left it at 43% (this session's own work included), the week at 21% and Fable's week at 17% (7% for fable-xhigh-1). Round 3 (xhigh-2) was meant to start at 10:31Z from a wait in this session's background shell, which ended with the session's process; it started by hand at 17:22Z (2026-11-25) in a window at 4% and left it at 39%, the week at 31% and Fable's week at 23% (6% for fable-xhigh-2).
- Going from high to xhigh (two runs averaged each side), both Claude models thought much more (Opus 45k to 84k, x1.9; Fable 91k to 160k, x1.8) and took longer (Opus 16.4 to 24.9 min, x1.5; Fable 26.4 to 38.0 min, x1.4), but built no more cubes (Opus 53 to 51, Fable 65 to 59).

## NPC candidates (B-072)

The author's request (2026-11-25): the other eight Profession NPCs start over, two candidates each, one profession at a time, with the author's pick before the next. Both candidates are Gemini Neon xhigh runs, since both of the author's Tailor picks came from it and its run-to-run variance is what two candidates need ([Blockbench playbook](../../knowledge/guides/blockbench/models-and-exports.md), "Modeling Discipline & Automated Checks").

- `npc-setup.ps1 -Subject <id>` makes `runs\npc-<id>-a` (the neon copy, port 3103) and `runs\npc-<id>-b` (the carbon copy, port 3104; its profile is only a second Gemini slot here). Each gets `npc-brief.md` filled in for the profession, the profession's Midjourney reference and a blank `out/<id>.png`. **No cast model**: neither the Smith nor the finished Tailor, so no existing model sways the take (the author's call, 2026-11-25); the brief's rules and its height guide carry the conventions and the scale. The Artificer's brief adds the wing bones.
- `npc-brief.md` is `brief.md` made per profession, plus the modelling lessons: base colours before the first render, the whole figure first, and the playbook's four-step render review.
- Before each new pair, `node close-copies.js` closes whatever the last pair left open in the two copies, with Blockbench's no-prompt close through `risky_eval` (the author's standing say-so, 2026-11-25; it refuses any port but 3101 to 3104), and checks each copy is back to the empty window's 17 tools. It refuses a port that a run has started and not finished (a stderr log without its result file, first attempt or resume), so a live run's project is never discarded; a finished run has saved its files to `out/`.
- The references go in as PNG: `npc-setup.ps1` converts a webp one (the Mason's, the Prospector's) with Windows' own decoder, since Gemini's reading of webp is untested.
- Run: `setup.ps1 -Launch neon`, `setup.ps1 -Launch carbon` (if the copies aren't up), `setup.ps1 -Check`, then `run.ps1 -Ids npc-<id>-a,npc-<id>-b` (in the background; about 27 minutes a run). `run.ps1` reads each run's `subject` from `run.json`, and so does `render-views.js`.
- Afterwards: `render-views.js` in a copy no run is using, `tools/bbmodel-uv-check.js` on each candidate, then a comparison page (the reference beside both candidates' four views) for the author. The pick replaces `art/blockbench/npcs/<id>.bbmodel` and `minecraft/kubejs/assets/faetouched/textures/entity/<id>.png` in place, its texture link repointed to the repo; the first round's rough model stays in git history (`6b2ab9a`), and the other candidate stays in its run folder.
- Cost: a pair takes about a third of Gemini's five-hour window and 8 to 9% of its week (the benchmark's figures), so the eight pairs come to roughly 64 to 72% of a Gemini week. That fits in a week only when the week starts near full: B-072 began with 59% left, so the pairs span the reset of 2026-11-30. The Smith's pair, measured, took 24% of the five-hour window and 6% of the week.

## Still open

- **Standard views** (the author's request, 2026-11-24): `node render-views.js <port> [ids]` opens each finished model in a free Blockbench copy (as a new tab, through `risky_eval`; it refuses a model whose file is already open there, since Blockbench would reuse that tab), renders front, back, side and three-quarter views with the same camera and scale for every model, saves them to `%USERPROFILE%\blockbench-bench\renders\`, and closes its tabs again. All 16 are rendered (13 in the Neon copy while fable-xhigh-1 ran in its own, the last three after their rounds), and the comparison page is a private artifact. The author's comparison of the models is still to come.
- **`risky_eval`** stays switched on in the bench profiles (copied from the author's profile); Claude runs disallow the tool and the guard refuses it for Gemini. Switching it off in each profile would close it at the source.
- **Meter readings** before and after each run are by hand for now (`node tools/agy.js status`, `agy -p "/usage"`); the transcripts carry each run's tokens (agy's `usage`, Claude's final `result` event).
- Between batches, close each copy (its project left open, as the brief says) and start it again, so the next run begins on a clean Blockbench.
