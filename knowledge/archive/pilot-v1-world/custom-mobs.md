---
type: Proposal
title: Custom mobs with real mechanics
description: What the pack can build for its own mobs (models, animation, behaviour) and how to keep them as engaging as Alex's Mobs. Compares a pack-owned Java mod on GeckoLib, EntityJS, KubeJS tweaks to existing mobs, Easy NPC, Citadel and Vitae, and gives a menu of 21 mechanic archetypes drawn from the installed mob mods. EntityJS 1.5.2 read from source, and what it can borrow from the installed mods with no Java of our own: vanilla and modded goals, movement controls and projectiles, script goals given flags, and copies of whole mobs; most of the menu is reachable that way, and the smoke test passed in game (B-046, 2026-11-23). Recommends EntityJS for headline mobs too (the author prefers no Java mod of our own), the Java mod with GeckoLib only for what borrowing misses, and a first mob built as a vertical slice.
tags: [mobs, entities, geckolib, kubejs, design]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
mods: { geckolib: "4.9.6", kubejs: "2101.7.2-build.381", entityjs: "1.5.3", citadel: "2.7.1", easy_npc: "7.22.2", alexsmobs: "1.22.10", alexscaves: "2.0.4" }
sources:
  - id: mobdump
    resource: ../../tools/mob-dump/README.md
    title: The mob dump, a NeoForge mod the project builds with javac and no Gradle (build.ps1, classpath.js, neoforge.mods.toml)
  - id: geckolib-jar
    resource: ../../minecraft/mods/geckolib-neoforge-1.21.1-4.9.4.jar
    title: GeckoLib 4.9.3 (animatable/GeoEntity, animation/AnimationController, renderer/GeoEntityRenderer, renderer/layer/AutoGlowingGeoLayer, renderer/specialty/DynamicGeoEntityRenderer, network/packet/EntityAnimTriggerPacket)
  - id: kubejs-jar
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 2101.7.2 (plugin/builtin/event/EntityEvents, entity/AttributeBuilder, kubejs.classfilter.txt)
  - id: rhino-jar
    resource: ../../minecraft/mods/rhino-2101.2.8-build.91.jar
    title: Rhino 2101.2.8 (dev/latvian/mods/rhino/JavaAdapter, InterfaceAdapter)
  - id: easynpc-jar
    resource: ../../minecraft/mods/easy_npc-neoforge-1.21.1-7.21.0.jar
    title: Easy NPC 7.18.0 (entity/easynpc/ai/goal/, data/attack/ProjectileData, data/model/ModelAnimationData)
  - id: citadel-jar
    resource: ../../minecraft/mods/citadel-2.7.1-1.21.1.jar
    title: Citadel 2.7.1 (animation/IAnimatedEntity, AnimationHandler, client/model/AdvancedEntityModel, TabulaModelHandler)
  - id: am-jar
    resource: ../../minecraft/mods/alexsmobs-1.22.10.jar
    title: Alex's Mobs Neo 1.22.10 (entity/ai/ goal classes; assets/alexsmobs/book/animal_dictionary/en_us/ pages)
  - id: ac-jar
    resource: ../../minecraft/mods/alexscaves-2.0.4.jar
    title: Alex's Caves Neo 2.0.4 (server/entity/ai/ goal classes; assets/alexscaves/lang/en_us.json advancements)
  - id: mm-jar
    resource: ../../minecraft/mods/mowziesmobs-1.21.1-1.8.2.jar
    title: Mowzie's Mobs 1.8.2 (ai/ and ai/animation/ classes)
  - id: tf-jar
    resource: ../../minecraft/mods/twilightforest-1.21.1-4.8.3345-universal.jar
    title: Twilight Forest 4.8.3345 (twilightforest/entity/ai/goal/)
  - id: entityjs-versions
    resource: https://api.modrinth.com/v2/project/entityjs/version?game_versions=%5B%221.21.1%22%5D&loaders=%5B%22neoforge%22%5D
    title: EntityJS versions for 1.21.1 NeoForge (1.5.2, 2026-09-30; needs KubeJS and GeckoLib 4)
  - id: entityjs-gradle
    resource: https://raw.githubusercontent.com/liopyu/EntityJS/EntityJS-1.21-neo/gradle.properties
    title: EntityJS 1.21 branch build targets (KubeJS 2101.7.2-build.368, Rhino 2101.2.8-build.91, GeckoLib 4.8.2)
  - id: entityjs-wiki
    resource: https://github.com/liopyu/EntityJS/wiki
    title: EntityJS wiki, all 16 pages (base registry, AI creation, animations, projectiles, spawn control, createCustom, renderers, callback performance, modification event, attributes, examples)
  - id: entityjs-src
    resource: https://github.com/liopyu/EntityJS/tree/5e49bbf
    title: EntityJS source at 1.5.2 (branch EntityJS-1.21-neo, commit 5e49bbf; EntityJSPlugin, BaseLivingEntityBuilder, util/ai/CustomGoal, util/ai/Behaviors, util/overrides/data/Net and SavedDataJS, PartEntityJS, CallbackInvoker, entityjs.mixins.json); a local clone in reference/source/EntityJS/
  - id: vitae
    resource: https://api.modrinth.com/v2/project/vitae
    title: Vitae on Modrinth (datapack mob framework for 1.21.1 NeoForge, last updated 2026-04-24)
  - id: npcs
    resource: /playbooks/custom-npcs.md
    title: How the pack writes Easy NPC presets and Easy Model Entities models
  - id: mobs
    resource: /systems/mobs.md
    title: The pack's mob catalogue (432 mobs) and the Mobs tab
---

# Custom mobs with real mechanics

The author's request (2026-11-23): research everything the pack can do for custom mobs (models, behaviours and so on), with the rule that new mobs are mechanically engaging, as many of Alex's Mobs are, never a new model on zombie behaviour. This proposal builds nothing.

## The short answer

- **Models and animation are already solved.** Blockbench makes GeckoLib models through its MCP plugin ([Blockbench](/playbooks/blockbench.md)), GeckoLib 4.9.3 is installed, and GeckoLib plays looping clips, clips the server triggers on cue, glow masks and bones moved by code[^geckolib].
- **Behaviour is the real question**, and only a Java mod owned by the pack can do all of it: custom AI goals, synced states, bodies in several parts, projectiles. The project already builds a Java mod without Gradle (the mob dump[^mobdump]), so this is reachable.
- **Engagement is a design rule, not a tech choice:** every mob gets a verb beyond "hit it", a telegraph with an opening, a niche, and a drop or service only it gives (the checklist below).

## The routes

| Route | Can do | Hard limits | Effort | Risks |
|---|---|---|---|---|
| **A. Pack Java mod + GeckoLib** | Everything: entity types, attributes, spawn eggs, custom `Goal`s or the Brain and sensor system, synced entity data, multipart bodies (NeoForge `PartEntity`), projectiles, spawns by biome modifier JSON, loot, GeckoLib renderers and server-triggered clips[^geckolib] | Restart after every code change (models, data and textures still reload); no data generation without Gradle, so JSON is written by hand; mixins and access transformers untried in this build style | M for the first mob (the scaffold), then M per mob (about 5-10 files) | NeoForge or GeckoLib updates can break it; the author keeps compiled Java; a renamed entity ID breaks worlds; a server needs the same jar |
| **B. EntityJS** (KubeJS addon, in the pack since B-073, 2026-11-26) | Nine entity builders plus 31 copies of vanilla classes, about 130 callbacks, script goals, any Java goal, synced values, server-triggered GeckoLib clips, hitbox-only body parts, projectiles, spawns, taming and breeding ("EntityJS in detail" below)[^entityjs-src] | Script goals carry no flags; no new Brain behaviours, sensors or memories; body parts have no renderer; a right-click can't be consumed; no burrowing helper | S-M per mob | Loads and runs on our KubeJS and GeckoLib (checked class by class, then the B-046 smoke test in game, 2026-11-23); one main maintainer; script-registered IDs live in saves |
| **C. KubeJS 7 on existing mobs** | Events for death, before and after hurt, spawn check, spawned and drops, by type; attribute changes[^kubejs] | No new entity types (no entity builder in KubeJS core); no per-tick entity event; Goal subclasses through Rhino's `JavaAdapter` untested[^rhino] | S | Per-tick script work is slow at scale |
| **D. Easy NPC** | A fixed goal menu: melee, bow, crossbow, gun and projectile attacks, strafing, follow, patrol home, panic, avoid, faction targeting; projectile particles; actions and conditions[^easynpc] | No GeckoLib; Blockbench bodies only through Easy Model Entities (rotation and position keyframes, no Molang)[^npcs]; no natural spawning found (0 of 43 types spawn[^mobs]) | S per NPC | Fine for NPC fighters and allies; not for bespoke behaviour |
| **E. Citadel** | The animation system the Alex's mods use[^citadel] | Poses hand-coded in Java model classes, Tabula models; the pack's pipeline is Blockbench and GeckoLib | L | More Java than route A for less; reference reading only |
| **F. Vitae** (not installed) | A datapack mob framework with GeckoLib, phased bosses, abilities, spawn rules, optional KubeJS[^vitae] | Format and code not read | M | One maintainer, 223 downloads, last update 2026-04-24 |

Spawn rules, counts and drops for any of these can also come from In Control (installed), which adds no mobs or AI.

### What route A needs before the first mob

The mob dump's build (`javac --release 21` against NeoForge's Minecraft and libraries, then a jar with the toml)[^mobdump] needs two small changes: put the GeckoLib jar on the classpath (with a dependency entry in the toml), and copy `assets/` and `data/` into the jar. Loot tables, biome spawns and tags can also live in `minecraft/kubejs/data/` instead. Unlike the dump, this mod would be pack content: in the modlist, the dumps and its own Mod concept.

## EntityJS in detail

Read from its source at 1.5.2 (the `EntityJS-1.21-neo` branch at `5e49bbf`, 2026-09-30, `mod_version=1.5.2`, the commit Modrinth's 1.5.2 shipped from; clone in `reference/source/EntityJS/`) and its 16 wiki pages, on 2026-11-23[^entityjs-src][^entityjs-wiki]. Nothing was installed or run. GPL-3.0; it requires KubeJS 2100.7.0-build.83 or later and GeckoLib 4.8.2 or later.

**What it registers.** `entityjs:nonliving`, `living`, `mob` (a `PathfinderMob`), `animal`, `watercreature`, `tamable`, `arrow`, `projectile` and `geckolib_projectile`; builders under 31 vanilla IDs (zombie, wolf, horse, ghast, slime, wither and others) that subclass the vanilla class; and `event.createCustom(id, class, ...)`, which subclasses any entity class, other mods' included, with `override("method(sig)", ...)` on its non-final methods (`DynamicOverrideEntityFactory`, ASM).

**Callbacks.** About 130 on the living builder, grouped: ticking (`tick`, `aiStep`), damage and death (`onHurt`, `onDeath`, `onHurtTarget`, `isInvulnerableTo`, `canAttack`), interaction (`onInteract`, `onItemPickup`, `canHoldItem`), movement (`travel`, `setMoveControl`, `createNavigation`, `onClimbable`), effects, breeding (`canMate`, `setBreedOffspring`), taming (`onTamed`, `tamableFoodPredicate`), riding (`canSteer`, `positionRider`), spawning (`spawnPlacement`, `biomeSpawn`, `eggItem`) and rendering. Only the callbacks a script sets run, but each runs on **both** client and server: scripts check `entity.level.clientSide`.

**AI.** About 35 built-in goal wrappers (melee attack, panic, tempt, follow owner, avoid entity, random swimming and flying) and four target goals; `customGoal(name, priority, canUse, canContinue, interruptible, start, stop, everyTick, tick)` builds a goal from script functions, **with no goal flags**, so it never stops a movement or look goal from running beside it; `arbitraryGoal` takes any Java `Goal`, other mods' too. The Brain works only with the existing memories and sensors and a fixed menu of about 60 vanilla behaviours. Navigation helpers for ground, flying, amphibious, wall-climbing and water-bound mobs, and any Java move control; nothing for burrowing or passing through walls. `watercreature` defaults to ground navigation, so swimmers override both.

**State the client sees.** Not vanilla synced entity data: `addSyncedData`, `setSyncedData` and `getSyncedData` keep values per entity UUID in a world save and push them to nearby players by its own packets (byte, int, long, float, string, boolean, compound tag, UUID, vector, quaternion). Written on the server, read on the client. Fixed for the client as late as July 2026, and no cleanup of a dead mob's entry was found in the source, so the store may grow (not seen in play).

**Animation.** GeckoLib controllers whose conditions run on the client every frame (play, loop, wait, hold, play N times); sound, particle and instruction keyframes; `triggerAnimation(controller, id)` from server code, sent by GeckoLib's own packet, which is how a telegraph works (trigger the wind-up, act after a timer); bone access from client scripts; glow, armour and held-item layers. Models load from `kubejs:geo/entity/<name>.geo.json` with its animation and texture beside it; a missing model crashes the client.

**Body parts.** `addPartEntity(name, width, height, ...)` makes NeoForge part entities with about 45 callbacks of their own (`onPartHurt` names the part hit); the script moves each part every tick with `tickPart(name, dx, dy, dz)`, relative to the body. Hitboxes only: no part renderer, no follow-the-leader for a serpent, so a segmented body is script maths over one model.

**Projectiles and spawns.** Projectile, GeckoLib projectile and arrow builders with hit callbacks; a mob fires one by spawning it from its own goal. Biome spawns go through a NeoForge biome modifier; attributes and spawn eggs by builder. `modifyEntity` gives the same callbacks to existing mobs, except for methods their own class already overrides.

**Our versions.** Every KubeJS, Rhino and GeckoLib class it imports exists in our jars, and the GeckoLib methods it overrides or mixes into match 4.9.3; Rhino is the same build. KubeJS' class filter has no entry against GeckoLib, so scripts can load its classes. Its mixins are marked not required, so a failed one only logs a warning and leaves a feature silently missing: the first test reads the log for mixin errors. Two mixins touch every entity in the game (a per-tick position check and a builder lookup at creation), cheap but pack-wide.

**Upkeep.** 27 issues, one open (non-living entities not spawning); answers within 0-3 days; commits about monthly through 2026-09-30; one main maintainer.

### What it means for the menu

EntityJS covers most of the menu at script level: thieves, barterers with a synced reputation, block work, light and weather reactions, packs, pets with services, mounts, care needs, pacifying, producers, and telegraphs through triggered clips. It falls short where Alex's Mobs leans on Java: serpent bodies drawn segment by segment, burrowing, and a right-click that takes the item instead of running vanilla's too. Goals that own movement (a charge or a dive) work from script: a `CustomGoal` given MOVE and LOOK passed in game (B-046, 2026-11-23; see the smoke test).

A **hybrid** closes most of those gaps: EntityJS for the mob (registration, model, spawns, callbacks) and a small pack-owned Java mod holding only a library of goals with flags and move controls, handed in through `arbitraryGoal` and `setMoveControl`. That keeps the Java small and leaves each mob a script. The next section may make even that unnecessary: scripts can give their own goals flags (passed in game, B-046), and the installed mods lend most of the rest. Segmented bodies and burrowing are out of scope (the author's call, 2026-11-23).

## Borrowing without a Java mod

The author's question (2026-11-23): with no mod of our own, how far do EntityJS plus the Java already in the game go? Read from EntityJS's source, the patched 1.21.1 game jar and the installed mob mods' classes (constructors, flags, casts) by two researchers; nothing run[^borrow].

### Goals that own movement, from script

- **Script goals with flags (the key lever; works in game, B-046, 2026-11-23).** EntityJS's `customGoal` adds its goal without flags, but its goal class `CustomGoal` has a public constructor and isn't on EntityJS' class-filter deny list. So a script builds the goal itself, adds MOVE and LOOK to the live set `goal.getFlags()` returns, and hands it in through `arbitraryGoal`. `EnumSet.of` is ambiguous to Rhino and `setFlags(list)` fails (`smokeFlags` in [`smoke_goals.js`](../../minecraft/kubejs/server_scripts/smoke_goals.js), from [the smoke test](../../prototypes/custom-mobs/smoke-test/README.md)). So a charge, dive or wind-up owns movement like any Java goal, and the hybrid's Java library isn't needed.
- **Wrapping a compiled goal (used in the smoke test, 2026-11-23).** A script goal can wrap a compiled Java goal and pass every call through, to add particles, logging or extra conditions without editing the Java (the smoke test's light-fleeing step wraps Alex's Mobs `AnimalAIFleeLight` this way). It costs a script call per tick.
- **Not a lever:** switching the goal selector's movement off by hand. The selectors are protected in the game's own code (NeoForge 21.1.265 makes them public, so a mod can add a goal to any creature; read 2026-12-17, B-225), and vanilla resets the switches every 5 ticks (`Mob.tick` calls `updateControlFlags`).
- **Maybe:** Rhino's `JavaAdapter` (in the jar; KubeJS 7 has no `Java.extend`) could subclass `Goal` from script. Untested.

### What any script mob can borrow

Goals that take only vanilla types and don't cast to their own mod's classes; flags shown where set[^borrow]:

| Need | Borrow |
|---|---|
| Vanilla basics | melee, panic, avoid, tempt, stroll, flee sun, leap, follow mob, eat grass, open and break doors, look around, nearest-target and hurt-by targeting; breeding, follow parent, follow owner and sit for `animal` and `tamable` mobs |
| Light-shy mob | Alex's Mobs `AnimalAIFleeLight` (MOVE) |
| Bait and lure | Alex's Mobs `AnimalAITemptDistance` (MOVE, LOOK) |
| Families | Alex's Mobs `AnimalAIFleeAdult`, `AnimalAIFollowParentRanged`, `AnimalAIRideParent`, `AnimalAIPanicBaby`; Alex's Caves `AnimalHurtByTargetDefendBabiesGoal` |
| Guard at a post | Alex's Mobs `AnimalAIMeleeNearby` (MOVE) |
| Structure resident | Alex's Mobs `MonsterAIWalkThroughHallsOfStructure`, Alex's Caves `MobWanderThroughStructureGoal` |
| Dodger, skittish | Mowzie's `AvoidProjectilesGoal` (MOVE), `EntityAIAvoidEntity`; Twilight `AvoidAnyEntityGoal` |
| Charging brute | Twilight `ChargeAttackGoal` (MOVE, LOOK; breaks blocks; its casts are guarded, untested on other mobs) |
| Ambusher | Alex's Caves `MobTargetClosePlayers`, `MobTargetUntamedGoal` |
| Squads | Rotten Creatures `ZapFollowLeaderGoal` |
| Flyers and swimmers | targeting in 3D (Alex's Mobs `EntityAINearestTarget3D`, Alex's Caves `MobTarget3DGoal`); swimming and bottom-feeding goals; a rider-steering goal (`TameableAIRide`) |
| Movement | Alex's Mobs `FlightMoveController` with `DirectPathNavigator` (free flight), `SmartClimbPathNavigator` (climbers), `SemiAquaticPathNavigator`; Alex's Caves `AllFluidsPathNavigator` (water and lava), `DirectAquaticMoveControl`, navigators that don't spin; Twilight `NoClipMoveControl` (through walls) |
| Ranged attacks | projectiles from Alex's Mobs (`alexsmobs:mosquito_spit`, `ice_shard`, `void_worm_shot` take a shooter and a direction), Alex's Caves, Twilight (`twilightforest:nature_bolt`, `ice_snowball`) and Mowzie's (`mowziesmobs:poison_ball`, `ice_ball`), spawned and fired from a goal; the mosquito spit fired from a script goal hits and does damage (B-046 smoke test, 2026-11-23); whether homing and shooter credit work for a script mob is untested |
| State | Citadel's `CitadelEntityData` tag (per-mob saved data on any living entity) |

Not borrowable: anything taking a mod interface the script mob doesn't implement (Alex's Mobs' item and chest thieves, herd panic, semi-aquatic; Alex's Caves' packs and egg-laying), goals that are inner classes or take one mob's class (every mob's melee, the seagull's theft, the mantis shrimp's block breaking), Mowzie's attack and ability systems, Easy NPC's goals (they need an Easy NPC), Twilight's flocking (Kobolds only). Citadel has no goals.

### Copying a whole mob

`createCustom` copies a mob's class under a new ID, keeping its goals, synced data, saved data and interaction code, and draws it with a GeckoLib model by default (or the original's renderer). That opens the interface-bound goals above, since the copy implements what the original does. Good bases[^borrow]:

| Base | Gives |
|---|---|
| Alex's Mobs raccoon | a pet that loots chests, begs, washes and picks up items |
| Alex's Mobs seagull | a thief that steals from players and reveals treasure |
| Alex's Mobs capuchin | a tameable item thrower |
| Alex's Mobs crow | a flyer that circles crops and follows its owner |
| Alex's Caves gingerbread man | a thief that stores what it steals |
| Alex's Caves vallumraptor | a pack hunter that raids chests |
| Alex's Caves raycat | a pet that takes orders |

Catches, from the code: the copy breeds the **original** mob unless `getBreedOffspring` is overridden; a class whose constructor isn't public (the raccoon's is protected) probably needs one harmless override to be copyable; config switches stay the original mod's (raccoon theft obeys Alex's Mobs' setting); the original's own animation system keeps running on the server but the GeckoLib model ignores it, so its controllers read the original's public getters (`originalEntity`) and need clips of their own; no one has published a working copy of an Alex's Mobs mob.

### The menu, reached this way

- **Reachable** with script goals, borrowed pieces and callbacks: thief, barterer, sabotage, block work, light and weather, alarm, packs, care needs, pacifying, predator and prey, producers, misdirection; with copies, the item and chest thieves come ready-made.
- **Reachable with a workaround:** mimic (synced appearance), revealer (Twilight's no-clip control), telegraphed reach, boss phases and pets with a service (flagged script goals), mounts (riding hooks; saddles by script), rituals (coordinated goals).
- **Out:** custom navigators beyond those lent (a lava-following serpent), and the two out of scope.

### A smoke test

**Run in game 2026-11-23 (B-046): the core claims hold.** Script goals given flags take movement from other goals (step 5, `overlap 0` every time), the borrowed controller, navigator and projectile work, the synced value reaches the client, the tail hitbox passes damage, and the raccoon copy works; later the light-fleeing goal (each run short, since `DirectPathNavigator` plans no path: pair borrowed goals with a pathing navigator), the copy's looting and breeding, and save and reload passed too; the spark profile is put off until hitches show. It took three fixes, all Rhino overload ties. Setup: the scripts, placeholders and the checklist are in [the smoke test folder](../../prototypes/custom-mobs/smoke-test/README.md), installed in a full copy of the pack, the `Faetouched EntityJS Test` instance, with EntityJS 1.5.2 added. Since B-073 (the author's go-ahead, 2026-11-26) EntityJS is in the pack itself, and the two test mobs live in `minecraft/kubejs/` as the working reference, summon-only (no natural spawns), registered only when Alex's Mobs is loaded. The key check is step 5: it passes with `overlap ticks so far: 0` after each telegraph and no `FLAGS FAILED` line. A review caught KubeJS-renamed vanilla methods (`level()`, `getStringUUID`, `getYRot`, `getType`) and a renderer registered too late before the first run.

The plan as written before the run, in a test instance (EntityJS joined the pack later, B-073): EntityJS 1.5.2 alone (everything else it needs is installed). One flying test mob with placeholder model, an idle loop, a triggered "telegraph" clip, one tail part following it, and a script goal that triggers the clip and sets a synced value. Check: no mixin errors in `latest.log` and the KubeJS startup log; `/summon` and the egg; the clip and the synced value seen from a second client; the tail hitbox following and passing damage on; a dedicated server boots; a world with the mob saves, reloads and exits; a spark profile with 50 of them. Added after the borrowing research: a script-built `CustomGoal` with MOVE and LOOK flags that stops the wander goal while it runs; one borrowed goal and controller (Alex's Mobs `AnimalAIFleeLight`, `FlightMoveController`); one borrowed projectile fired from a goal; and a `createCustom` copy of the raccoon with a placeholder GeckoLib model (does it construct, loot a chest, breed a copy once `getBreedOffspring` is overridden).

## The mechanics menu

Drawn from Alex's Mobs, Alex's Caves, Mowzie's Mobs and Twilight Forest as installed. Class names show a mechanic exists; Alex's Mobs' Animal Dictionary pages and Alex's Caves' advancement texts say what it does[^am][^ac]. Behaviour read only from a class name is marked *(name only)*.

**Engine features** each needs: G custom goal, A synced animation state, MP multipart, PR projectile or beam, BE block edits, IT item handling, PS reading the player's state, NAV custom movement (swim, fly, climb, burrow), FX sound and particles. All are route A; route B covers G, A, PR, IT, PS and some NAV.

### Interaction

1. **Thief.** Raccoons raid chests and villagers (`AnimalAILootChests`), seagulls steal from players (`SeagullAIStealFromPlayers`), Alex's Caves' gingerbread men steal candy and build armour in their barrels (`GingerbreadManStealGoal`). The player guards, baits or hunts it. G, IT, BE.
2. **Barterer with reputation.** Deep Ones trade until they stop avoiding you, then until they sometimes defend you (`DeepOneBarterGoal`, advancement texts)[^ac]. A relationship against a fight. G, per-player memory, IT.
3. **Mimic.** The mimicube copies the attacker's weapons and armour; the mimic octopus matches blocks and imitates other mobs[^am]. Fight it with your best kit, or a weak one on purpose. PS, IT, synced appearance.
4. **Sabotage by item.** Gusters lift and toss dropped items; cockroaches eat dropped food (`CreatureAITargetItems`)[^am]. G, item targeting.

### Environment

5. **Block work.** A tame mantis shrimp breaks only the block you hand it (`MantisShrimpAIBreakBlocks`)[^am]; the relicheirus pushes trees when fed. G, BE.
6. **Revealer.** The underminer walks through walls, and an ore block dropped near it makes it uncover matching veins[^am]. Information for a service. G, BE, `EtherealMoveController`.
7. **Light and weather.** Corrodents fear light and tunnel; underzealots break lights; gloomoths seek them; gusters spawn only in desert storms[^am][^ac]. Light and weather reads, BE.
8. **Burrowing and terrain-bound.** The gum worm digs and leaps (`GumWormDigRandomlyGoal`); the bone serpent follows lava with its own navigator[^ac][^am]. NAV, MP, A.
9. **Alarm.** The skreecher can't fight; it calls a warden from the ceiling unless a projectile drops it first[^am]. Spot it, answer at range. G, a summon, a hit reaction.

### Combat

10. **Telegraphed reach.** The murmur rears up, sweeps its 50-block neck and retreats, with head hits halved; the farseer's beam ignores armour but can be dodged[^am]. A, MP or per-part damage, PR.
11. **Multipart bodies.** Bone serpent, void worm, anaconda, cachalot (`IHurtableMultipart`); Twilight's naga and hydra[^am][^tf]. Which part to hit. MP, a follow-the-leader algorithm; the costliest archetype.
12. **Boss phases, summons, shields.** The Lich's minions and shadows (`LichMinionsGoal`, `LichShadowsGoal`), the yeti that tires (an opening) and rampages (`YetiTiredGoal`, `YetiRampageGoal`)[^tf]; Mowzie's attack and block AI[^mm]. A, a boss bar, PR, a phase field.
13. **Packs and schools.** Froststalkers follow a leader and hunt tusklins; Twilight's flocks panic when one dies (`PanicOnFlockDeathGoal`)[^am][^tf]. G, shared leader state.

### Relationship

14. **Pet with a service.** The cosmaw catches its falling owner over the void; kangaroos carry a pouch inventory; the bald eagle is flown from a glove[^am]. G, IT, commands by sneak-clicking.
15. **Mount with an ability.** The spectre tows you over the void on a lead; the gum worm needs two candy cane hooks at once[^am][^ac]. Rider control, saddle items.
16. **Care needs.** The mimic octopus and mantis shrimp dry out on land and want water or slime[^am]. Upkeep against reward. Timers, IT.
17. **Pacify by offering.** Tusklins calm with a brown mushroom; the froststalker horn helmet hides you from the pack until you misbehave[^am]. The right item skips the fight. PS, IT.

### Ecosystem and work

18. **Predator and prey.** Tarantula hawks hunt spiders; warped toads eat flies[^am]. G targeting rules.
19. **Ritual.** Underzealots march, capture a creature and sacrifice it, which transforms it or summons a watcher[^ac]. A visible event to break up. Coordinated mobs, a transformation.
20. **Producers.** Leafcutter ants forage in caravans, platypuses and seals dig and dive for items (`PlatypusAIDigForItems`)[^am]. IT, loot tables, work timers.
21. **Misdirection.** The grottol hunts minecarts (`EntityAIGrottolFindMinecart`); gorillas charge whoever looks at them (`GorillaAIChargeLooker`)[^mm][^am]. Cheap player-state reads.

## The engagement checklist

What separates these mobs from a zombie with a skin, as a rule every new mob passes before it is built:

1. **A verb beyond attacking:** steal, trade, feed, lead, lure, ride, light. Almost every mob above has an item that changes what it does.
2. **A telegraph and an opening:** a readable wind-up, a tired state, a counter (the skreecher and a bow).
3. **A drop or service only it gives,** tied into a recipe or system (mimicream, the underminer's prospecting).
4. **A niche:** a biome, depth, weather, structure or time.
5. **A rule that isn't "kill it":** harmless unless attacked, better traded with, worth keeping alive.
6. **Stacked small behaviours** rather than one large script: Alex's Mobs mostly combines a few small goals (flee light, herd panic, forage) with one trigger item. *(A reading of the goal lists, not a measurement.)*

## Where the pack's systems could feed them (ideas)

- **Gases** ([gases](/systems/gases.md)): a canary that panics before firedamp, a grazer that thins bog miasma, a swimmer that surfaces in zephyr. Needs a gas read from Java (the cells are blocks, so a block check works) or the gas-sensor registry.
- **Professions** ([profession principles](/systems/profession-principles.md), the design set aside as a plan on 2026-11-21): an underminer-style revealer for the Prospector, a pollinator for the Cultivator, a thief that raids the Tailor's loom; taming taught by a quest.
- **Materials** ([materials](/systems/materials.md)): a mob that eats cinnabar or quicksilver and is the source of something; a mimic of the player's metal tier.
- **The fae** ([the vision](/design/vision.md), [0011](/decisions/0011-fae-and-fantasy-mobs.md)): rule-bound fae (bargains, true names, cold iron as their light-fear), a changeling that mimics an item, will-o'-the-wisp lures.

## Recommendation

1. **Headline mobs: EntityJS** with script goals given flags and borrowed pieces (the author prefers no Java mod of our own, 2026-11-23; the smoke test passed); a pack-owned Java mod (`faetouched` mobs) on GeckoLib only for what borrowing misses. (First written as route A for headline mobs, the only route with multipart bodies, real goals, synced states and server-triggered clips, keeping performance under the pack's control; segmented bodies and burrowing are now out of scope.)
2. **Light and medium creatures: try route B** with the smoke test above (passed; EntityJS added to the pack by the author's go-ahead, 2026-11-26, B-073). Same model pipeline, cheaper per mob, and most of the menu is reachable from script. If it passes, EntityJS with script goals given flags, pieces borrowed from the installed mods and copies of whole mobs ("Borrowing without a Java mod") can carry the headline mobs too, with no mod of our own; the hybrid's Java goal library is the fallback if flagged script goals fail, and route A is needed only for what neither reaches.
3. **Existing mobs:** route C plus In Control for stats, spawns and drops; route D for NPC fighters and companions, as the pack already does.
4. **Build order:** the scaffold, then one mob as a vertical slice that ticks every checklist line with three or four archetypes (for example a fae thief that trades back what it stole, with a telegraphed escape), then the visualizer's Mobs tab shows it like any other mob.

**Rough cost:** the scaffold, a session; each mob after it, a session or two of code plus the author's model, textures and sounds (the author makes the final art; placeholders allowed).

**How it serves the pillars:** each mob is a source, a service or a gate for the systems above, rather than a fight to skip.

## Questions for the author

1. Is a pack-owned Java mod acceptable to keep? It is the strongest route and the one that needs a restart per change and upkeep on NeoForge updates. **Answered (the author, 2026-11-23):** stay with no custom Java mod if possible, borrowing goals from other mods through EntityJS.
2. Try EntityJS (adding a mod) for lighter mobs, or keep to one route? **Answered (the author, 2026-11-26):** EntityJS is added to the pack (B-073).
3. Which archetypes interest you most, and which do you never want (thieves annoy some players)?
4. The first mob: a theme (fae, gas, profession) or a biome that lacks a resident?
5. Where do sounds come from? Claude never makes them, and engaging mobs lean on audio telegraphs.

## Open questions

- Does EntityJS 1.5.2 run on KubeJS build.377 with GeckoLib 4.9.3? Every class and overridden signature checks out statically. The smoke test ran it on these versions in a test instance (B-046, 2026-11-23) and the core claims held (see "A smoke test"); a dedicated server boot and a second client weren't covered. In the pack since B-073 (2026-11-26).
- EntityJS, unconfirmed in source: whether an `entityjs:mob` may call `addSyncedData` past its server-side guard, whether bones set by script survive animation, whether body parts' IDs (`entityId + i + 1`) can collide, and whether the synced-value store grows without cleanup in play.
- Borrowing: answered by the smoke test in game (B-046, 2026-11-23, above): a script-built `CustomGoal` loads and keeps its flags; the copy of the raccoon, whose constructor is protected, constructs and works; a borrowed move control (Alex's `FlightMoveController`) and navigator drive the flyer; a borrowed projectile (the mosquito spit) hits and does damage. Still open: does `JavaAdapter` subclass `Goal`; does the borrowed projectile credit the script mob as its shooter (the test checked damage, not credit); does EntityJS issue #21 (summoning disabled after `addGoalSelectors` on a registered type, closed without a fix) appear.
- Can a mod built in the mob dump's style carry a mixin or an access transformer? Not tried; avoid both until needed.
- Settled (2026-11-23): KubeJS' class filter allows everything not denied, and nothing denies `software.bernie`, so scripts can load GeckoLib classes.
- Can Easy NPC types take biome spawns and keep their preset on a natural spawn?
- Does Rhino's `JavaAdapter` subclass a `Goal` in KubeJS 7? It is in the jar; nothing was run.
- Vitae's data format and code were not read.
- Most archetype mechanics above were read from class names and in-game text, not decompiled code.

[^mobdump]: `tools/mob-dump/README.md`, `build.ps1`, `classpath.js`: javac against Prism's NeoForge and Minecraft libraries, no mod jars on the classpath, a jar of classes and `META-INF/neoforge.mods.toml` only.
[^geckolib]: GeckoLib 4.9.3 jar, listed with `node tools/jar.js list`: `animatable/GeoEntity`, `animation/AnimationController`, `RawAnimation`, `model/DefaultedEntityGeoModel`, `renderer/GeoEntityRenderer`, `renderer/layer/GeoRenderLayer`, `AutoGlowingGeoLayer`, `renderer/specialty/DynamicGeoEntityRenderer`, `network/packet/EntityAnimTriggerPacket`. Bone control by code follows from the renderer design; the code was not read.
[^entityjs-wiki]: EntityJS wiki, the main page and "Entity Animations"; the 1.4.7 changelog on Modrinth (callback caching, `setModelClass` removed).
[^entityjs-src]: EntityJS source at `5e49bbf`, read by a researcher on 2026-11-23: builders in `EntityJSPlugin.registerBuilderTypes`; callbacks in `BaseLivingEntityBuilder`, `MobBuilder`, `AnimalEntityBuilder`, `TameableMobBuilder`; `util/ai/CustomGoal` (no `setFlags`); `util/ai/Behaviors`; synced values in `EntityMixin`, `util/overrides/data/Net`, `SavedDataJS`; `PartEntityJS`; `MobEntityJS.mobInteract` and `triggerAnimation`; `CallbackInvoker`; `entityjs.mixins.json` (`"required": false`); compared class by class against our KubeJS, Rhino and GeckoLib jars. Issues from `gh issue list -R liopyu/EntityJS`.
[^borrow]: Two researchers, 2026-11-23, with `javap` through `node tools/jar.js class`: EntityJS `events/AddGoalSelectorsEventJS.customGoal` (returns void, no `setFlags`), `util/ai/CustomGoal` (public constructor), `kubejs.classfilter.txt` in EntityJS (denies only `util.overrides` and `probe`), `builders/misc/CustomEntityBuilder`, `util/overrides/dynamic/DynamicOverrideEntityFactory` (the subclass adds no interfaces and has only an `(EntityType, Level)` constructor), `client/ClientEventHandlers`; the patched game jar `client-1.21.1-20240808.144430-srg.jar` (`Goal.setFlags` public, `GoalSelector` control-flag methods, `Mob.tick` calling `updateControlFlags` every 5 ticks, the `ai/goal` constructors); Alex's Mobs `entity/ai/*` and `entity/I*` interfaces, Alex's Caves `server/entity/ai/*`, Mowzie's `server/ai/*`, Twilight `entity/ai/goal/*`, Citadel, Easy NPC, Rotten Creatures, Creeper Overhaul, Longwings, Enderman Overhaul; `EntityRaccoon` (protected constructor, offspring from `AMEntityRegistry.RACCOON`). Projectile IDs confirmed in `reference/dumps/entity_type.txt`. Casts were judged from `checkcast` and `instanceof` lines; only `AnimalAIFindWater` was read in full.
[^entityjs-gradle]: EntityJS `EntityJS-1.21-neo` branch, `gradle.properties`; versions from the Modrinth API (1.5.2 of 2026-09-30 the latest for 1.21.1 NeoForge; 2.x is for a later Minecraft).
[^kubejs]: KubeJS jar, `dev/latvian/mods/kubejs/plugin/builtin/event/EntityEvents` (DEATH, BEFORE_HURT, AFTER_HURT, CHECK_SPAWN, SPAWNED, ENTITY_DROPS), `entity/AttributeBuilder`, `kubejs.classfilter.txt` (allows `net.minecraft` and `net.neoforged` apart from fml, access transformers and coremods).
[^rhino]: Rhino jar, `dev/latvian/mods/rhino/JavaAdapter` and `InterfaceAdapter`; present, not run.
[^easynpc]: Easy NPC jar, `entity/easynpc/ai/goal/` (`CustomMeleeAttackGoal`, `BowAttackGoal`, `CrossbowAttackGoal`, `GunAttackGoal`, `ProjectileAttackGoal`, `StrafingRangedAttackGoal`, `FollowLivingEntityGoal`, `MoveBackToHomeGoal`, `CustomPanicGoal`, `AvoidEntityGoal`, `CustomFactionHurtByTargetGoal`), `data/attack/ProjectileData`; a grep for "geckolib" found nothing.
[^npcs]: [Custom NPCs](/playbooks/custom-npcs.md), "Animations".
[^mobs]: [Mobs](/systems/mobs.md), spawns by mod.
[^citadel]: Citadel jar, `animation/IAnimatedEntity`, `Animation`, `AnimationHandler`, `client/model/AdvancedEntityModel`, `ModelAnimator`, `TabulaModelHandler`. Its fit is a judgement, not tested.
[^vitae]: Vitae's Modrinth project page via the API (description, downloads, date); its source was not read.
[^am]: Alex's Mobs jar: goal classes under `entity/ai/`, and the Animal Dictionary pages `assets/alexsmobs/book/animal_dictionary/en_us/<mob>.txt` (mimicube, mimic octopus, guster, mantis shrimp, underminer, skreecher, murmur, farseer, cosmaw, spectre), read in full by a researcher on 2026-11-23.
[^ac]: Alex's Caves jar: goal classes under `server/entity/ai/` and the advancement texts in `assets/alexscaves/lang/en_us.json` (Deep Ones, gingerbread armour, the gum worm, Tremorzilla, the underzealots).
[^mm]: Mowzie's Mobs jar, `ai/` and `ai/animation/` (`AnimationAttackAI`, `AnimationBlockAI`, `UseAbilityAI`, `EntityAIGrottolFindMinecart`).
[^tf]: Twilight Forest jar, `twilightforest/entity/ai/goal/` (`LichMinionsGoal`, `LichShadowsGoal`, `YetiTiredGoal`, `YetiRampageGoal`, `NagaSmashGoal`, `FlockToSameKindGoal`, `PanicOnFlockDeathGoal`).
