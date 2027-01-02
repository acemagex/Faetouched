---
title: Testing & Verification
summary: Dev testing workflow, author playtest rules, headless server slots and checks, and light/test pack tiers.
kind: router
status: active
updated: 2027-01-01
---

# Testing & Verification

How Faetouched changes are verified — from automated headless servers and test-world runs down to concise author in-game checks.

| Guide | Scope |
|---|---|
| [How Much Is Tested](how-much-is-tested.md) | Read first: which tests a change needs, which wait for a release, and when a result still counts |
| [Dev Loop & Author Playtest Rules](dev-loop-and-author-checks.md) | Reload vs restart matrix, reading game/crash logs, the 4 automation rules, the 9 author check-writing rules, and dev instance settings |
| [Headless Server & Slots](headless-server.md) | Running `tools/headless-test.js`, slots & memory budgets, `--bare`, `--test-world`, `hold`, ID/recipe checks, and runtime traps |
| [The Whole Computer & Places](whole-computer.md) | `whole`: a turn with nothing beside it, for timed runs and scripted clients; `place`: one slot for another program |
| [Hidden Test Clients](hidden-clients.md) | `tools/hidden-desktop.js`: a client on a desktop that nobody sees, ending it from outside, what the proof showed |
| [Scenes on Another PC](scenes-on-another-pc.md) | `tools/play-scene.js`: one listed scene of the game, played and judged in a fresh clone elsewhere |
| [Waiting in Line](waiting-in-line.md) | `tools/line.js`: a job that waits is a file, not a program; being woken, results |
| [While the Author Plays](while-the-author-plays.md) | What stands still beside Minecraft, and the choice for other heavy games |
| [Where Jobs Run](where-jobs-run.md) | `tools/jobs.js`: this PC, GitHub or a cloud session; whose result counts, and the switch |
| [Test Pack Tiers](test-packs.md) | Rules for `light`, `test`, and `full` tiers, `reference/testpack-tiers.json`, running `tools/testpack-list.ps1`, and open tier pins |

## Generated Artifacts & Related Lessons

- **Auto-generated mod drop lists:** [Test Pack Drop Lists](../../generated/testpack-drop-lists.md)
- **Suite & headless engineering lessons:** [Suite Builds](../../lessons/suite-and-testing.md), [Headless Runs](../../lessons/headless-runs.md), [Server Rows](../../lessons/server-rows.md), [Planted Faults](../../lessons/planted-faults.md)
