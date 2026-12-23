# EntityJS smoke test (B-046)

Tests the claims in the [custom mobs proposal](../../../knowledge/archive/pilot-v1-world/custom-mobs.md) ("A smoke test", "Borrowing without a Java mod"). It passed in game on 2026-11-23.

**In the pack since B-073 (the author's go-ahead, 2026-11-26).** EntityJS 1.5.2 is a pack mod ([EntityJS](../../../knowledge/technical/mods/core-and-tooling/entityjs.md)), and the scripts and placeholders below moved from this folder into `minecraft/kubejs/` (paths in the table are relative to it). Both mobs are summon-only (no natural spawns) and register only when Alex's Mobs is loaded. This folder keeps the checklist and `make-placeholders.js`, which now writes into `minecraft/kubejs/assets/kubejs/` and never overwrites an existing file unless given `--force`. Edit the scripts in place; `/kubejs reload server_scripts` reloads the goals, and the startup script needs a restart.

## The test instance (recycled 2026-11-26)

`Faetouched EntityJS Test`, next to Faetouched in Prism's instances folder (outside git), was a copy made 2026-11-23 of the instance's `minecraft/` without worlds, logs, caches and maps, all 266 enabled mods, plus `entityjs-1.5.2.jar` from Modrinth (SHA-1 `a074823b0e207fd0aeff04d2b90055a023e22f94`, the hash Modrinth lists). Since B-073 the main pack holds everything it had, so the author had it moved to the Recycle Bin (2026-11-26); restore it from there if its logs or world are wanted. The log lines below were read from its logs; in the main instance they appear in its own `logs/`.

## What's in it

| File (under `minecraft/kubejs/`) | What it does |
|---|---|
| `startup_scripts/smoke_entities.js` | Registers `kubejs:smoke_flyer` (an `entityjs:mob` with Alex's Mobs' `FlightMoveController` and `DirectPathNavigator`, a tail hitbox, an idle loop and a triggerable `telegraph` clip) and `kubejs:raccoon_copy` (a `createCustom` copy of Alex's raccoon, drawn with the raccoon's renderer, breeding overridden). |
| `server_scripts/smoke_goals.js` | The flyer's goals: `telegraph` (script-built `CustomGoal` with MOVE and LOOK flags, fires Alex's mosquito spit), Alex's `AnimalAIFleeLight`, and `wander` (script-built, MOVE). |
| `assets/kubejs/...` | **Placeholders** for the flyer, made by `make-placeholders.js`: `geo/entity/smoke_flyer.geo.json`, `animations/entity/smoke_flyer.animation.json`, `textures/entity/smoke_flyer.png`. Flat colours and boxes; no final art. |

Every log line starts with `[smoke]`: search `minecraft/logs/latest.log` and `minecraft/logs/kubejs/*.log` for it (in the test instance's logs for the 2026-11-23 run).

## Checklist

Claude can read the logs; the in-game steps are for the author. Play in survival for the telegraph steps (the goal ignores creative and spectator players).

**Loading**

1. The game reaches the title screen. No mixin errors naming `entityjs` in `latest.log`; no errors in `logs/kubejs/startup.log`; `[smoke] startup script loaded` is there.
2. A world loads; `logs/kubejs/server.log` has `[smoke] goals added to kubejs:smoke_flyer` once a flyer exists.

**The flyer**

3. `/summon kubejs:smoke_flyer ~ ~2 ~` and the spawn egg both work; the placeholder model shows, flaps (idle loop) and stays in the air.
4. It wanders: flies short hops around.
5. **The key test.** Step within 10 blocks: it stops, turns to you, plays the telegraph (rears back, head swells) for 1.5 s, then spits. The pass is in the server log: `overlap ticks so far: 0` after each telegraph and no `FLAGS FAILED` line. If it was wandering, `wander interrupted` comes just before `telegraph start` (vanilla stops the displaced goal first). A `FLAGS FAILED` line means script goals can't claim movement after all.
6. The spit hits you and does damage (borrowed projectile).
7. `[smoke] client sees telegraphing=true` then `=false` in `logs/kubejs/startup.log` (the line comes from the startup script running on the client): the synced value reached the client.
8. Hit the tail (the small hitbox behind it): `tail hit for X, passing X/2` in the log, and the flyer takes damage.
9. In creative (so the telegraph doesn't take over), at night or in a cave, **place** a torch beside it: it flies away from the light, puffing angry-villager particles while the goal runs, with `[smoke] fleeing light start` and `stop` in the server log (borrowed `AnimalAIFleeLight`, wrapped in a script goal that passes every call through: block light 10 or more, a 1-in-50 roll per goal check, about every second tick, so about 5 s on average). A held torch does nothing: the pack has no dynamic-lights mod on the server. In daylight under open sky it also seeks shade, which can make step 4 look odd. The flight away may look short: Alex's `DirectPathNavigator` builds no path, so the goal ends on its next check while the flyer keeps heading for the dark spot until wander sends it elsewhere. That still counts as a pass.

**The raccoon copy**

10. `/summon kubejs:raccoon_copy ~ ~ ~`: it appears with the raccoon's model and animations.
11. Put food in a chest nearby: it opens the chest and takes it (the raccoon's own looting goal, carried over by the copy).
12. Tame two the way you'd tame a raccoon, and breed them: the baby is a `raccoon_copy`, and the log has `raccoon_copy bred: ...raccoon_copy`.

**Stability**

13. Save and quit with flyers and copies in the world, reload, quit again: no errors, and they're still there.
14. Put off until performance hitches show (the author, 2026-11-23). `/summon` 50 flyers, then `/spark profiler start --timeout 60`; note the server tick time against the same spot without them.

Not covered yet: a second player (the synced value seen by another client), and a dedicated server boot.

## Expected weak points

- `setSyncedData`/`getSyncedData` are called by their remapped names (EntityJS's `IEntityJS` has `@RemapPrefixForJS("entityJs$")`). If KubeJS doesn't apply the remap, the log says so; the raw names are `entityJs$setSyncedData`.
- The copy's attributes are EntityJS's generic mob defaults (20 health, speed 0.25), not the raccoon's: EntityJS doesn't read `EntityRaccoon`'s attribute builder. Set `.attributes(...)` on the builder if that matters.
- The copy is drawn with Alex's `RenderRaccoon` class (`setRendererClass`), not `setRendererFromType`: Alex's Mobs registers its renderers after the registry event, so the type lookup would find nothing.
- The raccoon's config switches still apply to the copy.
