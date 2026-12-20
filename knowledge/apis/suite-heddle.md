---
type: Scripting API
title: Heddle (Suite Library)
summary: Present-tense index and Faetouched pack integration notes for Heddle (0.20.0), linking its canonical modular docs under suite/heddle/docs/.
tags: [java, library, architecture, heddle]
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T02:49:42Z }
files: [../../suite/heddle/README.md, ../../suite/heddle/docs/architecture.md, ../../suite/heddle/typings/heddle.d.ts]
---

# Heddle

Heddle (`heddle`, package `dev.acemagex.heddle`, version `0.20.0`, network version `"9"`) is the shared foundation library for the systems suite. It defines cross-mod registries, hooks, and shared services so suite mods stay isolated from each other and free of pack-specific code.

> **Canonical technical documentation lives beside the code** in [suite/heddle/README.md](../../suite/heddle/README.md) and [suite/heddle/docs/architecture.md](../../suite/heddle/docs/architecture.md).
> **Historical Phase 0 contract & `0.2.0`–`0.20.0` build diary:** preserved verbatim in [archive/apis/suite-heddle-legacy.md](/archive/apis/suite-heddle-legacy.md).

## Canonical Documentation Map (`suite/heddle/docs/`)

| Area | Canonical Doc | Scope |
|---|---|---|
| Architecture & invariants | [architecture.md](../../suite/heddle/docs/architecture.md) | Core principles, settled author decisions, service roadmap, open items |
| Rules & registries | [rules.md](../../suite/heddle/docs/rules.md) | Conditions, quantities, outcomes, subjects, random seeds, vanilla/loot bridge, `answersOnClient` |
| Cross-mod hooks | [merging.md](../../suite/heddle/docs/merging.md), [made-notice.md](../../suite/heddle/docs/made-notice.md), [describers.md](../../suite/heddle/docs/describers.md) | Multi-portion component mergers + remainders, `MadeEvent`, `Describers` |
| Medium & sync | [medium.md](../../suite/heddle/docs/medium.md), [sync.md](../../suite/heddle/docs/sync.md), [data-formats.md](../../suite/heddle/docs/data-formats.md) | Cell emission/reading interface, server-to-client sync channels, `"format"` checks |
| World & player services | [actions.md](../../suite/heddle/docs/actions.md), [activities.md](../../suite/heddle/docs/activities.md), [player-data.md](../../suite/heddle/docs/player-data.md), [targets.md](../../suite/heddle/docs/targets.md), [claims.md](../../suite/heddle/docs/claims.md) | `PlayerActions`, `TouchGuard`, `ZoneWatches`, `Worn`, `Activities`, `PlayerData`, `Targets`, `InputClaims` |
| Timed input | [timed-input.md](../../suite/heddle/docs/timed-input.md), [timing-readout.md](../../suite/heddle/docs/timing-readout.md) | Beat/window input, server real-time bounds, `/heddle calibrate`, CSV readout |
| Scenes, carving & client | [scenes.md](../../suite/heddle/docs/scenes.md), [client.md](../../suite/heddle/docs/client.md) | Props, drawings (`Blend.DARKEN` + grain), picking, `EffectRun`, `CellGrid` carving/planing, cues, HUD, outlines |
| Pack scripting & tooling | [scripts.md](../../suite/heddle/docs/scripts.md), [commands.md](../../suite/heddle/docs/commands.md), [schemas.md](../../suite/heddle/docs/schemas.md), [typings.md](../../suite/heddle/docs/typings.md), [testing.md](../../suite/heddle/docs/testing.md) | KubeJS `Heddle` / `HeddleEvents`, `/heddle` commands, JSON Schemas, `.d.ts` typings, test matrix |

## Faetouched Pack Integration

- **Script gas engine bridge:** Faetouched's KubeJS gas simulation registers as `faetouched:gases` via `HeddleEvents.medium` until Effluvia's Java port replaces it without changing callers ([Gases](/systems/gases.md)).
- **Test switch & test world:** `/heddle test on|off` writes git-ignored `minecraft/local/heddle-test.json` for single-player inspection; headless verification runs use `--jvm-prop heddle.test=true` and cover modules `H1`–`H26`.
- **Installed shader & mod interactions:**
  - **Iris & ImmediatelyFast:** Heddle flushes drawings on its own buffer source per render type and uses `SeenThrough.STATE` for see-through passes; `cue_draw = "shared"` (default, `"own"` fallback) keeps cues visible over chests and under water, and `drawing_darken = "tint"` provides a fallback for shader packs that alter block-crack rendering.
  - **Amendments:** `pixel_consistent` converts standard wooden signs into terrain block models, so signs render under cues on both `shared` and `own` paths while real block entities (chests, hanging signs, sign text) respect the path order.
  - **Better Combat:** Right-click compatibility during sword swings is deferred until an actual gameplay conflict arises (author call, 2026-12-09).

## Key Settled Pack-Facing Invariants

- **Standalone contract:** Heddle never references `faetouched:` or adds pack content; pack behaviours live in datapacks and KubeJS scripts.
- **Server-only rule default:** Custom or script rule types never run on clients unless explicitly marked client-safe; non-finite quantity values clamp to `0`.
- **Input priority:** Stint input claims (band `20`) take precedence over Cantrip spell claims (band `10`) on claimed block kinds and on entities running a stint.
- **Zone watches never hold chunks:** Watches read loaded chunks via `getChunkNow` and notify on disturbance without blocking fluid spread or penalizing entity hits inside a plot.
- **Deferred items:** Rule-watch client-to-server service (waits for first caller), later-phase shared services (Phase 3a chunk holds, Phase 3b clocks/curves, Phase 4 stations, Phase 5 assembled-tool stacks), and American/British spelling tolerance in mod data codecs (tracked on GitHub Issue `#40`).
