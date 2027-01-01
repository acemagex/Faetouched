---
title: Custom Mob Engineering
summary: EntityJS 1.5.x capabilities, flagged script goals, borrowable mod goals/navigators/projectiles, createCustom bases, 21-archetype menu, and engagement checklist.
kind: reference
status: active
updated: 2027-01-01
covers:
  - prototypes/custom-mobs/smoke-test/server_scripts/smoke_goals.js
depends_on:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
relates_to:
  - knowledge/world/creatures/leshy-design.md
  - knowledge/world/creatures/candidates.md
  - suite/tendon/docs/index.md
---

# Custom Mob Engineering

## Invariants

- **Primary mob architecture (author call, 2026-12-19):** Each custom mob is built with **EntityJS 1.5.x + KubeJS scripts** (Blockbench/Cascadeur → GeckoLib 4.9.x animations, borrowed mod goals/projectiles, flagged script goals) while utilizing the pack's relevant custom `suite/` mods (such as [Tendon](../../../suite/tendon/docs/index.md) for client IK and [Instinct](../../../suite/instinct/docs/index.md) for what a creature decides and does, by a state tree). **Goals or a tree, not both:** a creature with an Instinct tree runs none of its flagged goals, but while a state says [`own_goals`](../../../suite/instinct/docs/in-the-game.md).
- **Order of new movement kinds (author call, 2026-12-17):** packs and swarms, then walls and ceilings, then follow-the-leader segmented bodies (none built yet). Block-burrowing movers are out of scope (author call, 2026-11-23).
- **Every new mob is mechanically engaging, never a new model on zombie behaviour** (the author's rule). The checklist below is our test for it.

## EntityJS 1.5.x Core Capabilities

- **Builders:** `entityjs:mob` (`PathfinderMob`), `living`, `animal`, `tamable`, `watercreature` (defaults to ground nav — override both nav and move control for swimmers), `arrow`, `projectile`, `geckolib_projectile`, 31 vanilla class subclasses, and `event.createCustom(id, class, ...)` (ASM subclassing of any non-final entity class/method).
- **Callbacks (~130):** Ticking, damage/death, interaction, movement, taming, riding, spawning, rendering. Callbacks run on **both client and server** — always guard with `entity.level.clientSide`. `onInteract` can't use up the click: the game's own interaction always runs after it. `modifyEntity` gives an existing creature the same callbacks, except for methods its own class overrides.
- **Synced state:** `addSyncedData` / `setSyncedData` / `getSyncedData` persist per entity UUID in world save and sync via EntityJS packets (note: source shows no dead-mob cleanup; monitor growth in long saves).
- **GeckoLib & telegraphs:** `triggerAnimation(controller, id)` fires server-triggered clips over GeckoLib packets for readable wind-ups. Files load from the creature's own namespace: for `faetouched:<name>` that is `assets/faetouched/geo/entity/<name>.geo.json`, `animations/entity/<name>.animation.json` and `textures/entity/<name>.png` (missing model crashes client).
- **Hitbox-only body parts:** `addPartEntity(name, w, h)` creates NeoForge `PartEntity` hitboxes moved via `tickPart(name, dx, dy, dz)` (no separate part renderer).
- **Mixins caveat:** EntityJS marks its mixins `"required": false`, so failed mixins log warnings instead of crashing — check `latest.log` after version bumps.

## From an Idea to a Living Creature

1. **Model and clips:** [Blockbench](../../guides/blockbench/index.md), then [Cascadeur](../../guides/cascadeur/index.md) for the moves; `tools/mob-export.js` writes the files above.
2. **Its body,** in a startup script of its own. The smallest whole one in the pack is `faetouched_hound.js`, which also picks walk or run by its speed:

```js
StartupEvents.registry('entity_type', event => {
  let mob = event.create('faetouched:<name>', 'entityjs:mob')
  mob.mobCategory('creature')
  mob.sized(0.8, 0.95)
  mob.attributes(a => {
    a.add('minecraft:generic.max_health', 20.0)
    a.add('minecraft:generic.movement_speed', 0.3)
  })
  mob.addAnimationController('main', 2, e => {
    e.thenLoop('animation.<name>.idle')
    return true
  })
})
```

3. **What it does:** a tree and a body file in `data/faetouched/instinct/` ([Writing a Creature](../../../suite/instinct/docs/writing-a-creature.md)).
4. **How it comes into the world.** Nothing spawns by itself, so choose one:
   - **A server script** that puts it down near players: the Sheerie and the moon moth (`faetouched_sheerie_appears.js`, `faetouched_moon_moth.js`), each with its numbers in a data file. It can ask for more than a biome, such as a building near by. Let it heed the game rule `doMobSpawning`, as they do.
   - **A guardian of one place:** [Guardians](guardians.md).
   - **The game's own spawning:** `EntityJSEvents.biomeSpawns` in a server script, `e.addSpawn('faetouched:<name>', ['#<biome tag>'], weight, least, most)`, with the builder's `spawnPlacement(...)` for the ground it needs. Read in EntityJS's source; no creature of the pack uses it, so it is untried.
5. **Try it:** restart, then `/summon`.

## Flagged Script Goals & Borrowing (Proven in Game)

- **Script goals owning movement (`MOVE`/`LOOK`):** EntityJS's `customGoal(...)` helper sets no goal flags, so wander goals overlap it. Instead, instantiate `CustomGoal` directly, mutate its live `goal.getFlags()` set with `MOVE`/`LOOK` (avoid `EnumSet.of` and `setFlags(list)` due to Rhino overload ambiguity; see `smokeFlags` in `prototypes/custom-mobs/smoke-test/server_scripts/smoke_goals.js`), and register via `arbitraryGoal`. Verified `overlap: 0` in game.
- **Wrapping compiled goals:** A script goal can wrap any Java goal to layer particles, conditions, or logging (costs one script call/tick).
- **Never toggle `GoalSelector` flags manually:** Vanilla resets them every 5 ticks (`Mob.tick`).

### Borrowable Mod AI Components (Vanilla-Typed, No Mod Casts)

Only the middle column can be loaded today. The right column names classes of mods that are removed (Mowzie's Mobs, Rotten Creatures) or disabled (Alex's Mobs): ideas to rebuild, not to call.

| Archetype Need | Borrow Now (Installed) | Not Installed |
|---|---|---|
| Light-shy / bait | — | Alex's Mobs `AnimalAIFleeLight`, `AnimalAITemptDistance` |
| Families & guards | Alex's Caves `AnimalHurtByTargetDefendBabiesGoal` | Alex's Mobs `AnimalAIFleeAdult`, `AnimalAIFollowParentRanged`, `AnimalAIPanicBaby`, `AnimalAIMeleeNearby` |
| Structure patrols | Alex's Caves `MobWanderThroughStructureGoal` | Alex's Mobs `MonsterAIWalkThroughHallsOfStructure` |
| Dodging & ambush | Twilight `AvoidAnyEntityGoal`, `ChargeAttackGoal` (untested); Alex's Caves `MobTargetClosePlayers`, `MobTargetUntamedGoal` | Mowzie's `AvoidProjectilesGoal`, `EntityAIAvoidEntity` |
| Squads & 3D targeting | Alex's Caves `MobTarget3DGoal` | Rotten Creatures `ZapFollowLeaderGoal`; Alex's Mobs `EntityAINearestTarget3D`, `TameableAIRide` |
| Movement & navigation | Alex's Caves `AllFluidsPathNavigator`, `DirectAquaticMoveControl`, `SemiAquaticPathNavigator`; Twilight `NoClipMoveControl` | Alex's Mobs `FlightMoveController` + `DirectPathNavigator`, `SmartClimbPathNavigator` |
| Projectiles & state | `twilightforest:nature_bolt`, `ice_snowball`; Citadel `CitadelEntityData` | Alex's Mobs `mosquito_spit` (damage was verified), `ice_shard`, `void_worm_shot`; Mowzie's `poison_ball`, `ice_ball` |

### `createCustom` Whole-Mob Bases
Subclassing via `createCustom` inherits interface-bound AI goals (rendering with GeckoLib while reading original getters via `originalEntity`). Bases in the pack: Alex's Caves **gingerbread man**, **vallumraptor**, **raycat** (untried). The method is proven on Alex's Mobs' raccoon (chest-looting & breeding in the smoke test), which needs that disabled mod, as do its seagull, capuchin and crow. **Catches:** Always override `getBreedOffspring` (otherwise it breeds the original mob), and config toggles remain owned by the original mod.

## The 6-Point Engagement Checklist

A design guide drafted from the author's rule. Look at all six before building, and say which one a mob goes without and why:
1. **A verb beyond attacking:** steal, barter, feed, lead, lure, ride, pacify, light.
2. **A readable telegraph & opening:** clear wind-up clip, tired window, or counterplay.
3. **A unique drop or service** tied into a pack recipe or system.
4. **A clear ecological niche:** specific biome, depth, weather, structure, or time.
5. **A non-"kill it" rule:** neutral unless provoked, worth trading with, or worth keeping alive.
6. **Stacked small behaviours:** compose 2–3 focused goals + an item trigger rather than one monolithic script.

## Mechanics Menu (21 Archetypes)

- **Interaction:** (1) Thief (chest/item looting), (2) Barterer with per-player reputation, (3) Mimic (mirrors kit/blocks), (4) Sabotage by dropped item.
- **Environment:** (5) Targeted block work, (6) Wall-phasing ore/vein revealer, (7) Light/weather reactions, (8) Terrain-bound movers *(burrowing out of scope)*, (9) Non-combat alarm caller.
- **Combat:** (10) Telegraphed reach & weak points, (11) Multipart bodies *(segmented bodies come third, after swarms and climbers)*, (12) Boss phases/summons/shields, (13) Leader-driven packs & flock panic.
- **Relationship:** (14) Service pet (rescue/pouch/scout), (15) Ability mount, (16) Care/upkeep needs, (17) Pacify by offering or trophy.
- **Ecosystem:** (18) Predator & prey loops, (19) Interruptible coordinated ritual, (20) Foraging/digging producers, (21) Gaze/minecart misdirection.

## Open Questions

- Whether borrowed projectiles credit the script mob as shooter, and whether EntityJS `addSyncedData` grows unbounded over long saves.
- Whether Rhino `JavaAdapter` subclasses `Goal` cleanly, and whether Easy NPC types support natural biome spawns.

## Sources

- Archived v1 snapshot: [custom-mobs.md](../../archive/pilot-v1-world/custom-mobs.md) (source audit of EntityJS 1.5.2, GeckoLib 4.9.3, KubeJS 2101.7.2, Alex's Mobs/Caves, Mowzie's, Twilight Forest).
- How other games move creatures, warn, surround and cross water, with five proposed steps: [creature movement](../../../reference/research/2026-12-24-creature-movement.md) (research; decides nothing).
- Working reference mobs: `prototypes/custom-mobs/smoke-test/README.md` (scripts beside it).
