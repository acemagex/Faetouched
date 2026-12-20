# A granular plan for building the systems suite in parallel through Tuesday 2026-12-15 (critic brief)

A brief for a critique run (`node tools/agy.js creative critic <this file>`), started by the systems suite's plan session on the author's word, 2026-12-12. You are asked for a second opinion on a scheduling and dependency plan, and for a more granular version of it. Read-only: change nothing.

## What the author asked

The author, on 2026-12-12, to the plan session:

> "By the way, I have upgraded usage, so we can do a lot more for now. I want to make sure we get through as much as we can by Tuesday. Assess what we can develop reasonably in parallel without causing big dependency problems and such. I reckon only portions of each mod have to be solved sequentially."

The plan session answered with the plan in "The plan session's plan" below. The author replied:

> "I approve of the gist of your plan, but I want you to forward all the context of the suite, our current goal, where we stand, and see what a Neon Xhigh session would recommend doing to maximize pace in a conscientious way. Have it get granular with the plan."

So: maximise pace through Tuesday 2026-12-15 (today is Saturday 2026-12-12, evening, the author's local time), conscientiously, and be granular.

## The project in short

Faetouched is a Minecraft 1.21.1 NeoForge modpack. Its author (one person, who directs; AI agents draft and build) is writing the pack's own mods, the "systems suite", in `suite/` (one Gradle build). The suite's plan session (a Claude session) writes briefs and records, starts nested build sessions (Claude Opus 5.5 or Sonnet 5.5, at high or xhigh effort, picked per job), checks their work, merges their task branches and installs the result in the author's game. It writes no mod code itself.

Read these in the repository (`C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched`), in this order:

- `AGENTS.md`: the rules every agent follows (task branches, reviews, the author's role).
- `knowledge/playbooks/suite-plan-session.md`: how the plan session works, its routine and its traps.
- `knowledge/playbooks/task-branches.md`: one task, one branch; every commit reviewed; fix rounds bundled; the plan session merges.
- `knowledge/now.md`, the "Systems suite" text: where things stand (long; search it for "Systems suite").
- `knowledge/log.md`, the entries under `## 2026-12-12`, `## 2026-12-11` and `## 2026-12-10`: what happened in the last three days, newest first.
- `knowledge/proposals/systems-suite-gameplan.md`: the whole suite's plan, its phases and its rules ("The suite", "The lines between the mods", "Build order", "Readjusted to the measured pace").
- `knowledge/apis/suite-stint.md`: Stint's contract, recut as a library on 2026-12-11. Above all "Stint as a library", "Which systems are mods, and which are data", "What Heddle gains", "Phase 2b in segments" (the segment tables with what each waits for, and "Side by side"), "The author's choices" and "Open questions".
- `knowledge/apis/suite-heddle.md`, "As built in 0.9.0"; `knowledge/mods/heddle.md` (the 0.9.0, 0.9.1 and 0.10.0 paragraphs); `knowledge/mods/knack.md`; `knowledge/mods/qualia.md`.
- `knowledge/proposals/suite-magic.md`: the magic system, named Cantrip, with the author's answers at its head and its segments M0 to M6; `reference/research/2026-12-10-magic-system-gemini-critique.md` (your earlier critique of it); `reference/research/2026-12-11-rift-wizard-mechanics.md` (the mechanics it mirrors).
- `reference/research/2026-12-11-garden-stint-author-spec.md`: the gardening stint, the author's own specification and follow-ups.
- `reference/research/2026-12-10-suite-library-survey.md`: which outside libraries the suite leans on (Photon and GeckoLib through optional hooks only).
- `knowledge/playbooks/testing-loop.md`, Tips: how headless test runs work and what goes wrong.
- `knowledge/backlog.md`, items B-131 and B-135 to B-142: the recent work and what each still waits for.
- `suite/README.md`: the build's rules that `node tools/suite.js check` enforces.

## Where things stand (2026-12-12)

Built, merged and installed in the author's game:

- **Heddle 0.10.0**, the shared library every suite mod requires. 0.9.0 added the server half Stint needs (kinds of target for block blobs, zones and entities; anchors; guards; a break that may take an unbreakable block; a describer; the right-click note as one number; a held zone's watch). 0.9.1 fixed Tempo's late beat sound and added a timing readout and a player calibration. 0.10.0 added the client half (scenes of props, drawings and pick volumes drawn on each client; Heddle's own picker; an effect slot with Photon and GeckoLib hooks; four interface points for carving and tracing). **Nothing of 0.10.0 has been run in a game yet.**
- **Qualia 0.9.0** (qualities carried by items) and **Knack 0.3.1** (abilities on tools).
- A throwaway drawing trial (segment 0) that the author looked at: everything drew correctly with shaders off and on.

Running now:

- **B-142, Stint's core as a library** (segment 3; Opus 5.5 xhigh): resumed today after a usage limit stopped it. Six of its commits had failed review and are being fixed in one round; one test row (water flowing into a held zone does not fail the stint) was failing for a cause not yet found; five headless runs and a review are in flight.

Decided by the author and binding: mechanics are Java tuned by data; Stint is a library that system mods require; "each system that needs Java of its own will be a mod, but otherwise can just be pack data, like ore mining"; the garden is a mod of its own on Stint (real blocks of its own, pests as entities, a shared plot, one timed session); woodcutting is two mods (a Dynamic Trees compatibility mod requiring no suite mod, with the tree and log kinds and the log entity; a woodcutting system mod requiring Stint); carving and tracing are general step types on Stint's shelf; Cantrip (magic) is a mod on Heddle with eight damage types of its own, per-spell charges, gems designed per spell; outside libraries only through optional hooks; no market work.

Open with the author (none blocks Stint's core):

- His look at Heddle 0.10.0 in the game (`suite/heddle/docs/testing.md`, section 6).
- His Tempo timing round and calibration; three Tempo questions (a mode whose tool is gone; a fresh tool and a live run; what a press gives at once).
- A3: whether to try tinting Photon effects from code in the second drawing trial or now.
- For Cantrip: what recharges charges (time, rest, an item); whether its table of creature kinds and resistances is designed next.
- Whether to push `main` to GitHub (102 commits ahead).

## How work is done here, and what limits parallel work

- **One task, one branch.** A nested session claims a backlog item, works in `.tasks/B-NNN` on `task/B-NNN`, and every commit is reviewed by a fresh reviewer subagent, one reviewer per branch at a time; after a FAIL, all open findings go into one fix commit. Review rounds have taken two to four rounds per branch (B-136: 14 commits, seven failing a first review; B-137: four rounds; B-141: eight commits).
- **The plan session merges** (`node tools/task.js merge`), runs `node tools/suite.js check` on main, and **installs with the author's game closed**.
- **Design first:** a library segment starts with a signatures sketch that an analyst subagent checks before any code (22 to 26 findings each time so far).
- **One shared headless test server.** Test rows run on one scratch server folder; a run takes about two minutes plus start-up; two sessions' runs collided once (two seconds apart, each having checked for a running server). No lock exists. No headless server may run while the author's game is open.
- **Nested sessions can only be started from a turn the author begins;** messages to running sessions can go any time. So new lanes start in batches when the author is present.
- **The author's time** is needed for looks in the real game (drawing under shaders, timing by feel), play stops, and choices; he follows remotely and is away for stretches.
- **Measured pace so far:** a throwaway trial took a few hours; a paper contract pass two to four hours with reviews; a library release (Heddle 0.9.0, 0.10.0) most of a day each including review rounds; Stint's core is in its second day.
- **Models:** Opus 5.5 or Sonnet 5.5 at high or xhigh for nested sessions; never Fable for them. Usage has just been upgraded, so several xhigh sessions at once are affordable for now.

## The plan session's plan (what the author approved in gist)

Limits named: one session per mod at a time; Heddle changes in numbered batches; the single test server; paper has no limit; the author's looks gate some steps.

**Start now, beside Stint's core** (six lanes, none touching another's files):

| Lane | Work | Touches | Model |
|---|---|---|---|
| Tooling | A lock on the test server, and a second server slot so two runs can overlap | `tools/` | Sonnet, high |
| Spike | The second drawing trial (segment 13): a body of 1/16 cells chipped live, a guide seen inside it, a growing traced line, on a block and on a moving entity | `suite/spike/` | Opus, high |
| Pack | Tin vein blocks, the spike item, worldgen, placeholder textures (the part of segment 5 that needs no Stint format) | pack data | Sonnet, xhigh |
| Paper | The garden's contract (segment 7) | `knowledge/` | Opus, xhigh |
| Paper | Cantrip's contract (M0) | `knowledge/` | Opus, xhigh |
| Paper | Woodcutting's two contracts | `knowledge/` | Opus, xhigh |

**Then:**

- When Stint's core merges: the vein's mechanics (segment 4), the vein's sequence data (the rest of segment 5), Stint's live sessions and shared plots (segment 8).
- When the author has looked at the second trial: Heddle 0.11.0 (segment 14), with what Cantrip needs of Heddle folded into the same release so Heddle is changed once.
- When each contract lands: the garden mod's server half (segment 9); Cantrip's spell core (M2), which needs only Heddle; the Dynamic Trees compatibility mod with the log entity, which needs only Heddle.

**Guess for Tuesday:** the vein playable end to end, three contracts written, Heddle 0.11.0 out, and the garden, Cantrip and the log entity each partly built; none of those three finished and played.

**One rule the plan session asked the author to lift:** Stint's contract says no garden code is built until the author has played the vein, in case a "no" there changes the kit. Lifting it buys about a day and risks rework in the garden's first slice. Not yet answered.

## What I want from you

1. **Do you agree with the plan?** Where is it wrong about what depends on what, what can run side by side, or what collides (files, versions, formats, the test server, review load, the author's attention)? Check it against the segment tables in `knowledge/apis/suite-stint.md` and the magic proposal's segments.
2. **A granular plan through Tuesday 2026-12-15.** Lane by lane and day by day (Saturday evening, Sunday, Monday, Tuesday): for each piece of work its inputs (what must exist first, as a file or a merged version), its outputs, the folders it touches, the model and effort you would give it and why, how long you expect it to take at the measured pace, what it could collide with, and what "done" is. Say which pieces of a mod truly need an order and which do not; the author's guess is that "only portions of each mod have to be solved sequentially".
3. **How to keep it conscientious at this pace.** Where does going faster most risk quality here (interfaces frozen too early, unseen client code piling up, review rounds skipped or rushed, contracts written against a moving library, test rows that pass for the wrong reason), and what cheap habits prevent each? What should NOT be parallelised or rushed, even with usage to spare?
4. **The shared limits.** The test server (a lock, a second slot, a queue, or tests that need no server), review load (many branches each wanting a reviewer), merges and installs (the game must be closed), and the plan session itself as a bottleneck: what would you change, in what order?
5. **The author's own queue.** He is the scarcest resource. Order his looks, play stops and decisions by what they unblock, say which can be batched into one sitting in the game, and say which work should be planned so it does not wait on him.
6. **The garden rule.** Lift it, keep it, or something in between (for example build only the parts of the garden that the vein's play stop could not change)?
7. **What is missing.** Systems, structural decisions or risks the plan does not account for as well as it could (for example Stint's api freezing while three mods are designed against it; Heddle taking a 0.11.0 and Cantrip's additions at once; version ranges between suite mods; what "partly built" should mean so that nothing half-done is merged).

Be concrete and granular. Where you disagree, say what you would do instead and what it costs. Where a claim rests on a file you read, name it. Where you are guessing, say so.

## Limits

Read-only. Do not start servers, builds or the game. Do not open `minecraft/kubejs/config/web_server.json` or `minecraft/config/resourceful-config-web.json`. Nothing in `unium-port/`.
