---
title: "Tendon: Architecture, Commands & Performance"
summary: Client render-layer pipeline, debug/benchmark commands, four GeckoLib/JOML/VoxelShape invariants, v0.3.1 frame timings, and JUnit test coverage.
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/tendon/src/main/java/dev/acemagex/tendon/**
depends_on:
  - suite/tendon/docs/data-formats.md
---

# Tendon: Architecture, Commands & Performance

## Module Layout

| Package | Responsibility |
|---|---|
| `core/` | Pure-Java limb solver, smoothing, gait walker, and creature-config binding (zero Minecraft imports) |
| `client/` | Visible-entity tracking, `VoxelShape` ground sampling, timing, debug renderer, commands, `config/tendon-client.toml` |
| `compat/geckolib/client/` | GeckoLib `CompileRenderLayers` hook |
| `api/` | Public surface, empty so far: a creature is added by a file, not by code |

## Render Pipeline

1. GeckoLib evaluates the creature's animation into model bones, renders the root bone, and invokes its render layers (including Tendon's layer via `CompileRenderLayers`).
2. `Creatures.fit` reads animated bone transforms, computes model frame placement (`Frames`), and queries the creature's `Walker`.
3. `Walker` solves leg/palm footholds, body crouch, slope lean, and arm fold clearance, writing adjusted transforms back before child bones draw.
4. Whole-model layers (such as glow masks) draw afterwards and follow the solved pose automatically.
5. **A planted foot is read from the pose alone:** low, and moving back under the body (or still, on a standing creature), never from its speed over the ground. A creature that slows into a turn or turns on the spot still plays its walk, and a test of speed finds too few planted feet.
6. **A world that was left** may be drawn once more by another mod (JuxtUI's picture for the title screen). NeoForge's server settings are unloaded by then, and the game reads them to say whether a creature climbs, so nothing is fitted in it (`ServerSettings`).
7. **Shader pass caching:** Because shader pipelines render creatures multiple times per frame, `Walker` caches its solve per game-clock instant and returns the exact pose on repeated passes.

## Four Hard Traps (Each Covered by JUnit Tests)

- **Shared GeckoLib bone dirty-flags:** GeckoLib reuses one model's bone instances across all entities of a type and skips re-applying animation while a bone stays marked changed — Tendon clears changed flags after every write.
- **JOML 1.10.5 `getEulerAnglesZYX` bug:** Minecraft's bundled JOML miscomputes X rotation; `Pose.angles` computes Euler extraction directly instead.
- **JOML 1.10.5 `rotationX` bug:** Mirrors body pitch; `Slope.lean` constructs the quaternion directly.
- **`VoxelShape.max(Axis.Y, a, b)` parameter order:** Takes `Z` first, then `X`.

## Known Limits, Not Bugs

- **Only blocks are ground:** no boats, no other creatures, no moving Create contraptions.
- **Stairs are not perfect:** on a long flight a planted foot still hangs part of the time.
- A hand still goes into a wall higher than about 1.25 blocks.
- **Only bones move:** the hitbox, name tag, fire and lead stay at the real place, so a swing just over the drawn head can hit while the body crouches or climbs. The climb is not eased while something rides the creature.

## Client Commands

Available to all players client-side:

| Command | Effect |
|---|---|
| `/tendon on` / `/tendon off` | Toggles IK fitting on or off until restart for side-by-side comparison |
| `/tendon show on` / `off` | Draws limb debug overlays (green = planted, yellow = swing, red = unreachable, blue = arm fold; load-bearing palms draw as feet) |
| `/tendon record start` / `stop` | Records foothold hang/sink/slide/frame-time telemetry to `tendon-records/` |
| `/tendon cost` | Reports live per-frame IK cost |

## Performance & Test Coverage (v0.3.1)

- **v0.3.1 single-pass optimization:** Computes each bone, block sample, and angle once (matching v0.3.0 angles within `0.00003°`), cutting warm per-creature cost ~4×: **3–3.5 µs** walking and **~6 µs** sprinting in microbenchmarks (~0.05 ms single cold entity; 10 wandering entities measured **0.114 ms avg / 0.278 ms worst** in game).
- **30-creature benchmark:** 0.3–0.4 ms walking (within 0.5 ms target), 0.43–0.74 ms sprinting (occasional 1.6 ms spikes; 100 sprinting = 1.1–2 ms). Re-benchmark live before enabling IK on crowd-spawning mobs.
- **Automated JUnit tests:** Random limb solver fuzzing, multi-surface walking (`WalkTest`) and quadrupedal sprint/cliff/gait-blend simulation (`RunTest` at 60/144/240 FPS), shader repeat-render invariance, scale/block-shape coverage, malformed-JSON fault checks, and what is asked of the settings (`ClientConfigTest`, `ServerSettingsTest`). Live render-layer firing, shaders, and multi-entity in-game sprint cost remain manual in-game checks.

## Sources

- Standalone technical specification for `suite/tendon/` (`0.3.2`).
