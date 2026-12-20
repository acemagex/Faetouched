# Second research pass: creature behaviour and way-finding (B-225)

Date: 2026-12-17.
Tags used on every finding: **READ** = opened and read the primary page, repository source, or issue text directly; **SAW** = seen only via web search summary/snippet (page not opened).

## Important access note & corrections to the brief / first pass

### Access note (Reddit & refused sites)
Two direct-access blocks occurred at the start of this run and shaped how Reddit was covered:
- **Built-in browser unavailable in headless watcher mode:** Invoking the `browser` subagent failed immediately on both `open` and `list-tabs` with `conversation is not open in any Hub window; please open this conversation in a Hub window and try again`.
- **Direct Reddit HTTP fetch refused (HTTP 403):** One standard GET to a public Reddit `.json` URL returned `403`. Per rules, no alternate route, spoofing, or bypass was attempted.
- **Result for Reddit:** Every Reddit thread cited below was found via web search (with canonical `reddit.com` URLs resolved via `redirect: 'manual'` on the search redirect without touching Reddit itself) and is marked **SAW**. Because comments could not be read directly on Reddit, exact commenter counts and disagreement tallies on Reddit threads are unavailable and explicitly noted as such. To compensate with primary, directly **READ** evidence, this pass opened and read GitHub issue trackers, Modrinth, Funcom (Conan Exiles), Blizzard (WoW), Steam Community, SpigotMC, Chinese modding wiki (`mcmod.cn`), Capcom RE:2023, Guerrilla Games' full `.pptx` decks, Epic's official StateTree docs, Hytale's official blog, *Game AI Pro 3* PDF, Valve's GDC PDF, Hacker News, arXiv, and open-source mod codebases that pass 1 missed.

### Corrections to the brief and first pass
1. **Cataclysm's `CMPathNavigateGround.sweep()` is commented out, and its modern boss AI is in Java, not alphabetical JSON (Q1.4, Q6.5):** Inspecting `lender544/new1.20.1` directly shows `CMPathNavigateGround.sweep()` has its entire voxel-AABB sweep loop commented out and unconditionally returns `true`; modern bosses (`IABoss_monster`) also implement their attack state machines, DPS caps, range immunity, and regen in Java. Its licence (`CC BY-NC-ND 4.0`) forbids derivatives/code reuse.
2. **Several "Pages that refused us" are directly readable (R1–R6):** Epic's official StateTree Selectors & Debugger docs, Hytale's official `hytale.com` NPC blog, all four Guerrilla Games Killzone 3 / Horizon Zero Dawn / Horizon Forbidden West `.pptx` slide decks, Mike Lewis & Dave Mark's *Game AI Pro 3* Ch. 13 IAUS PDF, Ylva Werner's Hazelight `CapabilityExample` repo + GDC 2025 write-up, and Capcom's RE:2023 *Monster Hunter Rise* Navigation AI Q&A all opened cleanly (`200 OK`) and are **READ** below. Only Reddit, CurseForge, Ludeon forums, nexusmods, ESO forums, and TechRxiv refused direct reads (`403`).
3. **Unreal StateTree Utility Selectors use Fuzzy `Min`/`Max`, not multiplicative IAUS (R2):** Unlike Dave Mark / Mike Lewis's IAUS (which multiplies `[0, 1]` scores so any `0` early-outs), Unreal 5.5+ StateTree Utility Selectors combine considerations via `AND = Min(a, b)` and `OR = Max(a, b)` with indent precedence before multiplying by `Weight`.
4. **Shadow of the Colossus & Dragon's Dogma talks cover *player climbing*, not giant AI pathfinding (R6):** Public developer material for those two titles focuses on players clinging to moving skeletal meshes; primary AAA multi-size AI navigation evidence instead came from Capcom RE:2023 (*Monster Hunter Rise* size-grouped AIMaps) and Guerrilla Games (*Horizon* mipmapped heightmaps -> SVO + animation warping + contact-plane slope smoothing).

## Top ten finds that would change a design most

1. **Nobody in Minecraft pulls straight lines across 1-block slopes for wide bodies — we must build a floor-following footprint sweep (Q1):** Across 5 newly read 2026 repos (`saints-dragons`, `AtlasEngineCa/Pathfinding`, `CNPC-npcpathfinding`, Cataclysm, `JerotesWarehouse`), every straight shortcut aborts at `|dy| > epsilon` (and Cataclysm's sweep loop is commented out); combine a 2D-chord `supportHeight(footprint)` sweep + lift-sweep-settle (`WalkMovementExecutor.steppedOverObstruction`, MIT) + Horizon Zero Dawn's 4-probe smoothed contact plane (R4) so a 1.9-wide body climbs stairs smoothly without corner-pinning (`RouteGeometry`, MIT).
2. **Own an immutable chunk-section snapshot for async pathing — generic bytecode-audited async mods reject 100% of modded mobs (Q1, Q12):** PathWeaver's safe `AUDITED` scan rejected **187 of 187** modded mobs on a 221-jar pack, while async search cuts main-thread pathing ~57–60% (480–500 µs -> 195–202 µs main-thread setup) at +12% total CPU; copy Saint's Dragons' `ImmutableBlockSnapshot` (`PalettedContainer.copy()` + server-thread `hasDynamicShape()`, MIT) or CNPC's tick-budgeted `TerrainSampler.Builder.capture(count)` (MIT), backed by Pathetic's zero-GC primitive quaternary heap + bit-packed `long` keys (MIT) and per-stage microsecond telemetry (`DragonPathPerformance`).
3. **Use velocity-pull holds (`CindervaneSlashGrabAbility`, MIT) instead of `startRiding()` for boss grabs (Q2, Q9):** Vanilla riding leaks state and breaks across mods (right-click lockout `twilightforest#2091`, despawn NPE `#2618`, multiplayer observer crashes `Ice_and_Fire#5067`, Netty disconnects `CarryOn#926`, wall suffocation); pulling the victim toward a wall-clamped `holdPos` via server `deltaMovement` + `hurtMarked = true` keeps real collision, survives logout/death cleanly, and leaves camera control intact.
4. **Prevent behavior-transition races with generation-stamped movement ownership & preemptive tag blocking (Q6, Q7, R1):** Saint's Dragons' `DragonMovementOwnership` (MIT) stops an exiting behavior's `stop()` from wiping a newly entered behavior's move intent; Hazelight's *Split Fiction* Capabilities (`YlvaWerner/CapabilityExample`) decouple pure-data Components from self-activating Capabilities coordinated only through reference-counted preemptive tag blockers (`BlockCapabilities(tag, instigator)`), eliminating cross-behavior spaghetti.
5. **Our settled guardian rules match what players ask for — only with 5 concrete safeguards (Q3):** Funcom, Blizzard, and Steam threads explicitly prefer occupancy-based resets ("player leaves the area") over pebble/elevation resets, *provided* we add: a visible arena rim, a 3–5 s re-entry grace before fast healing, symmetric non-aggression + clang feedback on outside hits, real-players-only occupancy (ignoring pets/summons), and `ReturnRadiusInfluence` (MIT) plus auto-lifting no-build protection that blocks modded block mutators and never softlocks pits.
6. **Build 1/2/3-block creature mantling from Valve L4D + Killzone 3 border strips + Horizon animation warping — not global A\* jump fanouts (Q5, R4, R5):** Hytale warns expanding multi-block jump edges everywhere tanks dynamic block-world pathing; instead detect ledges locally with L4D's 6-step hull trace (GDC 2009) or Killzone 3's swept collision-envelope border strips (2011), map directly to 3 integer Minecraft clips (`mantle_1/2/3`), and warp only during feet-off-ground windows around a hand-contact midpoint `P_mid` with clamped playback-speed scaling (HZD GDC 2017).
7. **Good flyers need 3D Lazy Theta\*/SVO + velocity-Bezier smoothing + `Hover`/`Glide` split + angled landing corridors (Q11, R4):** Saint's Dragons (3D Lazy Theta\* + width/speed-scaled turn limits + automatic angled descent when `horiz < -dy * 1.4` + ring-sampled `DragonLandingSites`, MIT) and *Horizon Forbidden West* (64³ SVO + forward-velocity Bezier smoothing + `Hover` vs. `Glide` + validated medium transitions) converge on the exact stack, while `Fowl-Play#196` proves per-tick `FlightNavigation.createPath()` wrecks TPS.
8. **Design the behavior file format for LLM authors around named tiers, small action catalogs, invariant checkers, and replayable traces (Q7, R2, R3, R5):** GARP (`arXiv:2611.11064v1`, Nov 2026) showed LLMs output contradictory raw floats (fixed by named tiers mapped in code), leak concrete worked examples into unrelated outputs, and run >2x faster/more accurately on 3–8 vs. 50+ actions; pair that with Epic StateTree's offline Trace + `Force Condition` / `Disable State` hooks, Mike Lewis's preset curve palette + cheap-switch-first ordering, and static/headless enforcement of unwritten operational invariants (`cubic` 200-team study).
9. **Fast creatures (7 b/s) visually trail their server hitbox by 1.0–2.1 blocks under vanilla's 3-tick tracking cadence (Q8):** Lower `.updateInterval(1)` (or `2` minimum, as Cataclysm does) for fast bosses, sync `(stateId, startTick)` so late/lagging clients seek into animations at the real server tick, trigger damage strictly on server keyframe ticks, and sweep fast charge/grab hit volumes along the 1-tick motion segment.
10. **Dynamic Trees traps vanilla tree predicates — validate guardian arenas with real `VoxelShape` sweeps and a boss-body flood fill (Q4, Q10):** Dynamic Trees `BranchBlock`s evade `#minecraft:logs` checks (permanently trapping Ice & Fire dragons, `#882`) and passable leaves cause AI climb-fall loops (`#430`); use Saint's Dragons' `TREE_NODE_MALUS = 4.0` where breaking is allowed, and inside immutable guardian spheres run a layered pre-placement validator (Valheim `ClearArea`/terrain-delta reject + Saint's Dragons dry footprint + Brogue-style BFS flood fill using the boss's 1.9×4.95/3.4 step/mantle rules).

---

## Question 1: Large bodies on one-block slopes and stairs

**Core finding:** Across every newly inspected 2025–2026 Minecraft navigation codebase (English and Chinese, NeoForge, Forge, Fabric, Minestom, Spigot), **no shipped server-side navigator performs straight-line string-pulling across one-block slopes for wide (>=2-block) bodies.** Every modern swept-box or Theta* implementation explicitly aborts shortcuts whenever Y changes (`|dy| > epsilon`) and falls back to node-by-node stepping on slopes. However, three previously unexamined MIT-licensed 2026 repositories solve almost every adjacent piece of wide-body slope, corner, and async-snapshot movement, and two other repos document exactly what goes wrong with naive approaches.

### 1.1 Saint's Dragons (`LilRicefield/saints-dragons`, branch `1.20.1`, pushed 2026-12-08) — **READ**
- **Link:** https://github.com/LilRicefield/saints-dragons (files read: `PathNavigateGround.java`, `GroundPathGeometry.java`, `DragonWalkNodeEvaluator.java`, `VoxelAabbSweeper.java`, `AsyncGroundPathSearch.java`, `ImmutableBlockSnapshot.java`)
- **Licence:** Dual licence; **MIT** for all source code (`LICENSE.md`, Part 1: `.java`, `.json`, build scripts, docs). Assets are separate.
- **What it solves and how:**
  - **True thread-safe async ground A* with real AABB collision (`AsyncGroundPathSearch` + `ImmutableBlockSnapshot` + `VoxelAabbSweeper`):** On the server thread, `ImmutableBlockSnapshot.capture` copies `PalettedContainer<BlockState>` per chunk section (`chunkSections[i].getStates().copy()`) and pre-resolves collision AABBs for any block with `hasDynamicShape()`, while caching static block shapes in a `ConcurrentHashMap`. Workers never touch live `ServerLevel` or `ChunkAccess` (closing MineColonies/Citadel/Leaf's live-chunk race).
  - **Real footprint support & two-stage step sweeps:** Each node checks the dragon's actual `AABB` against real block collision shapes (`supportHeight(nominalBody)`), shifts the body by `standingOffset`, and tests transitions with a slab-method continuous swept-AABB (`VoxelAabbSweeper.collidesDuringSweep`): ascending (`dy > 0`, up to `maxStepHeight`) sweeps vertically first then horizontally; descending (`dy < 0`) sweeps horizontally first then down. `resolveStartNode()` searches the 3x3 neighborhood when grid-snapping puts a wide body into a wall and checks `isTransitionClear(origin, candidate)`. `hasDiagonalClearance()` requires both orthogonal neighbors to sit at the same Y as the diagonal, stopping wide bodies from clipping inside corners on angled stairs.
  - **Asymmetric vertical node reach (`PathNavigateGround.isAt`):** Ascending nodes count as reached only when `mobY >= nodeY` (or on ground within `-0.5`), whereas descending allows up to `+1.5` above the node. This prevents a wide body from advancing past an uphill step before climbing onto it.
  - **Thin-support plane fix (`PathNavigateGround.followThePath`):** Uses `path.getNode(nextIndex).y` rather than `floor(entityPos.y)` to detect the current plane, because thin supports (carpets, snow, slabs) put `entityPos.y` below the raw node plane and falsely trigger elevation-change fallbacks.
  - **Blocked-ascent jump assist (`tryAssistBlockedAscent`):** If a wide dragon stalls for 4+ ticks on ground with `horizontalCollision` while approaching a waypoint 0.25–1.5 blocks higher, it fires `jumpControl.jump()` (capped at 2 attempts per node, 10-tick cooldown).
- **What its users/authors ran into:**
  - Even with continuous swept-AABB and real support heights, **`GroundPathGeometry.canShortcut` still rejects any elevation change** (`if (Math.abs(movement.y) > 1.0E-5D) return false;`), so slopes still walk node-by-node.
  - The presence of `tryAssistBlockedAscent` proves that even exact-AABB planned step-ups still catch wide dragon hitboxes on real terrain lips and require a stall-triggered jump fallback.

### 1.2 AtlasEngineCa/Pathfinding (Minestom official pathfinder, pushed 2026-12-08) — **READ**
- **Link:** https://github.com/AtlasEngineCa/Pathfinding (files read: `README.md`, `Footprint.java`, `BoxCollision.java`, `RouteGeometry.java`, `WalkMovementExecutor.java`, `GroundEdges.java`, `StartCellResolver.java`, `ShapedStepFollowTest.java`, `MobSizeRouteTest.java`)
- **Licence:** **MIT** (`LICENSE`).
- **What it solves and how:**
  - **Two subtle wide-body pinning bugs fixed in `RouteGeometry.reachedWaypoint`:** (1) Even though movement targets are shifted by `floor(width+1)*0.5`, node-reached checks compare against the unshifted *graph cell center* (`graphX + 0.5`), because comparing against the shifted move target pins a wide entity at its collision boundary beside a wall until timeout. (2) For bodies with `width > 0.75`, a reached node is *not* advanced onto the next `WALK` node until `canSweepTo(position, next.asVec())` passes; otherwise entering the wide reach radius slightly before clearing an inside corner turns the mob early and pins it parallel to the wall indefinitely.
  - **Shape-agnostic step-up sweep (`WalkMovementExecutor.steppedOverObstruction`):** On horizontal collision while grounded, simulates a three-step lift-sweep-settle (`handlePhysics` up by `stepHeight`, across by `movement`, down by `-lifted`) and accepts it only if it gains more horizontal ground than the blocked move. Because it uses raw collision shapes, stairs, slabs, snow layers (5 vs 6 layers), and full blocks follow one unified rule — proven by an automated matrix test (`ShapedStepFollowTest`) across widths `0.6, 0.99, 1.0, 1.4, 1.8` on all 4 cardinal approaches.
  - **Start-cell fallback (`StartCellResolver`):** Checks `Footprint.graphPosition`, then all four footprint corners `(minX/maxX, minZ/maxZ)` when a wide body straddles a ledge or doorway.
- **What its users/authors ran into:**
  - `RouteGeometry.canSkipAheadOf` only skips one node ahead and uses a flat straight-line physics sweep (`canSweepTo`), which fails across vertical steps. `ShapedStepFollowTest.staircasesAreClimbedTreadByTread` verifies a 0.6-wide mob climbing a 6-tread staircase one node at a time; there is no diagonal or multi-node straight-line shortcut up slopes for wide bodies.

### 1.3 CNPC-NPC-Pathfinding (`XiaoBiniaoX/CNPC-npcpathfinding`, branch `1.21.1NeoForge`, pushed 2026-12-06; found via `mcmod.cn`) — **READ**
- **Links:** https://github.com/XiaoBiniaoX/CNPC-npcpathfinding (branch `1.21.1NeoForge`); Chinese mod wiki page https://www.mcmod.cn/class/29095.html
- **Licence:** **MIT** (GitHub repository licence).
- **What it solves and how:**
  - **Time-sliced server-thread snapshot (`TerrainSampler.Builder.capture(int count)`):** Rather than copying a 64x56x64 volume in one tick, captures `count` cells per tick into compact primitive arrays (`byte[] blocks`, `short[] supportHeights` storing `round(maxY * 1000)`, negative for partial snow layers) before freezing into an immutable `TerrainSnapshot` for off-thread planning.
  - **Post-A* any-angle smoother (`ThetaPathSmoother`) + wall/3D surface smoother (`WallRoutePlanner`):** Pulls strings across `Action.WALK` runs using `TerrainSampler.groundLineClear`, which samples every 0.2 blocks (`distance * 5`) and tests full `level.noCollision(npc, body)` plus `standable(feet)` at each sample.
  - **Wide-body edge-pad support (`TerrainSampler.feetPosition`):** Searches the 3x3 neighborhood for a standable cell overlapping the entity's AABB within `0.1` Y when the body center hangs slightly off a pad's edge.
- **What its users/authors ran into:**
  - `ThetaPathSmoother` explicitly comments `"jumps, drops and ladders are never merged"`, and `TerrainSampler.groundLineClear` immediately aborts on any elevation change (`if (Math.abs(from.y - to.y) > 0.05) return false;`). Again, straight legs stop dead at the first 1-block step.
  - On `mcmod.cn/class/29095.html`, the author lists the pain points of stock NPC pathing that motivated writing 8 alternative pathfinders: getting stuck on non-full/modded blocks, never replanning while walking into a foot snag, never taking diagonals, oscillating in/out of ladders, and spamming unused paths during combat causing severe server lag.

### 1.4 L_Ender's Cataclysm (`lender544/new1.20.1`, pushed 2026-10-04) — **READ**
- **Link:** https://github.com/lender544/new1.20.1 (`CMPathNavigateGround.java`, `GroundPathNavigatorWide.java`)
- **Licence:** **CC BY-NC-ND 4.0** (`LICENSE.txt`) — **ideas only; no derivatives or code reuse.**
- **What it solves and how:**
  - `CMPathNavigateGround` is a Mowzie's `MMPathNavigateGround` derivative (flat-plane shortcutting stopping at `path.getNode(i).y != Math.floor(entityPos.y)`). However, lines 111–150 — the entire voxel-AABB sweep loop inside `sweep()` — are **commented out**, making `sweep()` unconditionally return `true`! On flat ground, bosses shortcut straight to the last same-Y node without checking intervening obstacles; on slopes, shortcutting stops completely and falls back to vanilla step-by-step nodes.
  - `GroundPathNavigatorWide` (also copied verbatim as `GroundPathNavigatorFat` in `Polarice3/Goety-2` and `BetterGroundPathNavigation` in `starfish-studios/Naturalist-Archive`) simply sets `maxDistanceToWaypoint = bbWidth * 0.75F` and cuts one corner when the dot product says the next node is ahead. No slope or wide-search logic.
- **What its users ran into:** Commented-out sweep causes bosses to walk straight into pillars/walls on flat arenas, while slopes remain grid-bound.

### 1.5 Failed naive approaches & workarounds seen in smaller mods and Reddit — **READ** (GitHub) / **SAW** (Reddit)
- **Naive flat-slice width expansion (`Jerotes/JerotesWarehouse`, `ImprovedGroundPathNavigation.java`, READ):** Overrides `WalkNodeEvaluator.getBlockPathType` to loop `dx, dz` in `[-ceil(w/2)..+ceil(w/2)]` at the *same Y* and returns `BLOCKED` if any sub-cell is not `WALKABLE`/`OPEN`. On a 1-block slope, the riser block ahead sits inside that flat `y` slice, so the evaluator rejects valid slopes as `BLOCKED`.
  - Link: https://github.com/Jerotes/JerotesWarehouse/blob/044b644ca5b6aace9aff6ab87e906050ca6ec0e5/src/main/java/com/jerotes/jerotes/navigation/ImprovedGroundPathNavigation.java (licence not declared on repo).
- **Crouching-edge anti-cheese (`Insane96/EnhancedAI`, `1.21.1` branch, pushed 2026-12-16, READ):** Mixins `GroundPathNavigation.createPath` to target `livingEntity.getOnPos()` instead of `blockPosition()`, fixing vanilla mobs stalling when a player sneaks over a block edge with air directly under their center.
  - Link: https://github.com/Insane96/EnhancedAI/blob/1.21.1/src/main/java/insane96mcp/enhancedai/mixin/GroundPathNavigationMixin.java (no licence file reported by GitHub API — treat as ARR, idea only).
- **Reddit `r/fabricmc` ("Path finding messes up with large mobs", SAW in search — unread due to Reddit 403):** https://www.reddit.com/r/fabricmc/comments/1g2xrk6/path_finding_messes_up_with_large_mobs/ — confirms wide mobs (>1 block) spin or freeze on negative coordinates and corners due to vanilla's node-margin and center assumptions.
- **Reddit `r/MinecraftCommands` ("Making custom path finding", SAW in search — unread):** https://www.reddit.com/r/MinecraftCommands/comments/crffpf/making_custom_path_finding/ — datapack authors work around wide-entity stair/slope stalls by mounting the large visual mob on an invisible 1x1 pathing carrier (silverfish/chicken), trading away true wide-body collision clearance.

### Synthesis for Question 1
Nobody in Minecraft has implemented **straight-line shortcuts across 1-block slopes for wide bodies**. The reason is clear from reading five independent implementations: a 3D AABB sweep (`startBox -> endBox`) intersects the step risers themselves, so every author gated shortcuts on `|dy| <= epsilon`. Making a 1.9-wide body run straight over 1-block slopes on the server requires writing our own **floor-following footprint sweep**: march the 2D footprint along the XZ segment in ~0.25-block steps, compute `supportHeight(footprint)` at each sample against real block shapes, require `supportDelta` between consecutive samples to stay within `[-maxDrop, +maxStepHeight]` (and no `BLOCKED`/hazard cells under the footprint), and check `noCollision` of the box lifted to that `supportHeight` (plus the lift/drop swept transition across any riser) — paired with `Attributes.STEP_HEIGHT >= 1.05` (or lift-sweep-settle) so the entity glides up 1-block steps without pausing to jump.

---

## Question 2: What players hate and love in boss fights with leaps, charges, grabs and throws

### 2.1 Minecraft modded bosses: real bug reports & player sentiment — **READ** (GitHub issues) & **SAW** (Reddit)
- **Grabs through solid walls/floors (`AlexModGuy/Ice_and_Fire#3751`, 2021-03-31, open, READ):**
  - Link: https://github.com/AlexModGuy/Ice_and_Fire/issues/3751
  - What users ran into: Player dug underground to fight a Cyclops; the Cyclops grabbed the player straight through solid ground and killed them ("all I want is to know why the heck is this even a thing"). Grab checks without line-of-sight and clearance between grabber and target feel broken even when triggered during a cheese attempt.
- **Grab / ride state leaks & multiplayer crashes (`TeamTwilight/twilightforest#2091`, 2024-05-26, closed; `#2618`, 2026-06-07, closed; `AlexModGuy/Ice_and_Fire#5067`, 2024-01-07, open; `#5005`, 2023-10-31, open — all READ):**
  - Links: https://github.com/TeamTwilight/twilightforest/issues/2091, https://github.com/TeamTwilight/twilightforest/issues/2618, https://github.com/AlexModGuy/Ice_and_Fire/issues/5067, https://github.com/AlexModGuy/Ice_and_Fire/issues/5005
  - What users ran into: Mounting another entity while held by a Twilight Forest Pinch Beetle left the beetle confused and locked the player out of all right-click and block-placement actions (`#2091`). Killing a Yeti that mounted a pet left a floating rider and crashed the server with an NPE after despawn (`#2618`). Ice and Fire's Dragon Grab-and-Shake crashed not only the grabbed player but nearby observers in multiplayer (`#5067`), and desynced grabbed models off-center next to the jaw (`#5005`). (See Question 9 for carrying/riding failure modes in detail.)
- **Gap-closer / pull spam vs telegraphed anti-pillar specials (`AlexModGuy/AlexsCaves#644`, 2023-11-19, comment 2023-11-29, open, READ):**
  - Link: https://github.com/AlexModGuy/AlexsCaves/issues/644
  - What users said: Commenter praised the idea of a tongue pull/grab *specifically* to counter pillaring or range, but hated it firing as a basic attack at 1-block melee distance: *"Brainiac tongue attack should be just a special attack imo, like grab or pull you from a far or when player pillaring."*
- **What players love vs hate across Cataclysm, Mowzie's, Twilight Forest, Ice & Fire (Reddit `r/feedthebeast` / `r/ModdedMinecraft`, SAW in search — comments unread due to Reddit 403):**
  - Links: https://www.reddit.com/r/feedthebeast/comments/18eq756/whats_the_most_annoying_boss_youve_faced_in_all/, https://www.reddit.com/r/feedthebeast/comments/1au2k1f/what_is_the_most_annoying_mob_you_have_seen_in_a/, https://www.reddit.com/r/feedthebeast/comments/1l6g0my/boss_order_from_following_mods/, https://www.reddit.com/r/feedthebeast/comments/1hy19i7/any_way_to_cheese_ignis_enders_cataclysm/, https://www.reddit.com/r/feedthebeast/comments/1q6yl6e/how_to_cheese_ignis_from_cataclysm/
  - **Loved:** Mowzie's Mobs (Ferrous Wroughtnaut, Frostmaw, Umvuthi) are repeatedly cited as the fairest modded Minecraft bosses because fights reward reading distinct telegraphs and exploiting clear post-attack punish windows (e.g., Wroughtnaut's axe sticking in the ground exposing its back; Cataclysm's Ancient Remnant crashing a telegraphed charge into a wall to self-stun).
  - **Hated:**
    - *Gimmick waiting & forced invulnerability loops:* Twilight Forest's Lich and Ur-Ghast draw complaints for forcing players to wait around reflecting projectiles rather than fighting.
    - *Lifesteal-on-hit + anti-cheese heal loops:* Cataclysm's Ignis heals heavily when landing melee/grab hits (and full-heals out of combat), so getting caught in a grab/joust undoes minutes of damage and drives players to look up cheese threads (`1hy19i7`, `1q6yl6e`) or percentage-based true-damage builds.
    - *Grabbing/shoving through walls:* Twilight Forest grab/pinch mobs shoving players into labyrinth/tower walls (`1au2k1f`, SAW).
    - *Instant-death terrain griefing:* Surface Ice & Fire dragons one-shotting mid-tier players and shredding terrain, which pushes nearly everyone into tunnel/pillar/bow cheese instead of melee.

### 2.2 Souls-likes & action-game boss design: grabs, leaps, charges, stunlocks — **READ** (Game Developer, Steam) & **SAW** (Reddit)
- **Mike Stout, "Enemy Attacks and Telegraphing" (Game Developer, 2015-09-02, READ):**
  - Link: https://www.gamedeveloper.com/design/enemy-attacks-and-telegraphing
  - What it solves: Frames action combat around *Avoidance* ("Can you avoid my damage? Can you hit me?") vs *Attrition* (tanking hits). Every high-impact attack must telegraph its question clearly during a pre-attack delay using stacked channels (distinct silhouette + audio cue + VFX) so taking damage feels earned, never arbitrary.
- **Cluttered arenas & leaping bosses breaking camera/tells (Steam Sekiro thread, "Demon of Hatred - A case study in poor boss design", 2019-04-11, READ):**
  - Link: https://steamcommunity.com/app/814380/discussions/0/3570700856103858960/
  - What players ran into: High-mobility leaping/charging bosses become unfair when the arena has towers, banners, or clutter that occlude silhouettes/tells or trap the player's movement during leaps ("Is the boss hiding behind a tower? Tough! Prepare to die to arbitrary jumping RNG").
- **Stunlocks and asymmetric stagger (Steam Elden Ring thread, "I just realized what annoys me most about this game - the stunlock", READ):**
  - Link: https://steamcommunity.com/app/1245620/discussions/0/834997553301883441/
  - What players ran into: Multi-hit combo chains that stagger-lock the player out of recovery, compounded by input buffering queueing an action that fires into the follow-up charge.
- **Soulsborne grab attacks: phantom hitboxes, shield-bypass resentment, hidden mash-out (`r/Eldenring` & `r/eldenringdiscussion`, SAW in search — unread due to Reddit 403):**
  - Links: https://www.reddit.com/r/eldenringdiscussion/comments/1eibg2v/i_hate_grab_attacks/, https://www.reddit.com/r/Eldenring/comments/1dl9uzf/can_we_talk_about_how_terrible_unblockable_grab/, https://www.reddit.com/r/Eldenring/comments/1dug9sc/you_can_mash_out_of_some_grab_attacks_in_this/
  - Four recurring complaints: (1) **"Vacuum / teleport grabs"** where an oversized grab box snaps a player who visibly cleared the hand into a multi-second cutscene; (2) **unblockable grabs punishing shield builds** without offering a clear alternate counter (e.g., jumping or strafing); (3) **hidden escape mechanics** — mashing attack/block reduces damage or escapes grabs, yet almost nobody discovers it because it isn't surfaced; (4) **no commensurate punish window** when the player dodges a high-lethality grab or leap.

### Design rules distilled from Question 2
1. **Grabs:** Require unobstructed line-of-sight (no through-wall/floor suction), tight honest hitboxes (smaller than the visual hand, never larger), a loud + unmistakable silhouette wind-up, a visible escape/counter rule (and short hold time), and a generous punish recovery if the grab whiffs.
2. **Charges & Leaps:** Reward dodging with terrain interaction or recovery (like Ancient Remnant wall-stun / Wroughtnaut stuck axe); keep the arena free of view-blocking clutter; never let a knockback/throw push a player inside solid blocks or into the void.
3. **Anti-pillar moves:** Reserve pull/leap attacks for actual height/range gaps rather than spamming them at point-blank melee.

---

## Question 3: Guardians of an area & "no building until the boss is dead"

*(Note settled design rule from brief update: a guardian never leaves its area, hits from outside the area do nothing, and it calms down and heals fast when nobody is in the area.)*

### 3.1 How shipped mods implement guardian range-immunity, leashing, and resets — **READ** (source code)
- **L_Ender's Cataclysm (`lender544/new1.20.1`, `IABoss_monster.java`, pushed 2026-10-04, READ):**
  - Link: https://github.com/lender544/new1.20.1/blob/master/src/main/java/com/github/L_Ender/cataclysm/entity/InternalAnimationMonster/IABossMonsters/IABoss_monster.java (Licence: **CC BY-NC-ND 4.0** — ideas only).
  - How it works:
    - **Distance damage falloff & hard outside-range immunity (`hurt`, lines 383–403):** Computes attacker distance; linear damage falloff from `RangeLimit()` to `1.5 * RangeLimit()`; beyond `1.5 * RangeLimit()`, `hurt()` returns `false` (hits from outside do zero damage).
    - **Leaky-bucket DPS cap + single-hit cap (`damageBucket`, lines 405–423, 478–481):** Clamps burst hits and drains `DpsCap() / 20` per tick; excess damage drops to `0.1F`.
    - **Out-of-combat regen (`NatureRegen` / `HealCooldown`, lines 427–430, 456–464):** Heals once per 20 ticks when `target == null` AND `self_regen <= 0` (hits from `BLOCK_SELF_REGEN` sources reset a 200-tick / 10-second cooldown before healing resumes).
    - **Home tether (`ReturnToHome`, lines 465–510):** Saves `GlobalPos` (dimension + BlockPos). When `target == null` for `HOME_COOLDOWN` ticks, teleports back to `homePos` if >16 blocks away — including **cross-dimension return** if dragged through a Nether/End portal (`canChangeDimensions()` also returns `false`).
  - What users ran into (`r/feedthebeast`, SAW): https://www.reddit.com/r/feedthebeast/comments/1ghldw9/what_mod_is_causing_maledictus_to_regenerate_his/ — players confused why a boss suddenly regenerated at high speed because no UI/effect told them the anti-cheese regen had kicked in.
- **AtlasEngineCa/Pathfinding (`ReturnRadiusInfluence.java` & `AllowedNavigationAreas.java`, MIT, pushed 2026-12-08, READ):**
  - Link: https://github.com/AtlasEngineCa/Pathfinding/blob/master/src/main/java/ca/atlasengine/pathfinding/influence/ReturnRadiusInfluence.java (Licence: **MIT**).
  - How it works: A clean invariant for a tethered guardian's pathfinder — forbids any candidate cell outside `radius` **only if `candidateDistance >= startDistance`**. Thus the guardian can never path *out* of its sphere, yet if knocked or pushed outside, it can always path *back in* without stalling on its own boundary check.
- **Bosses of Mass Destruction (`barribob/bosses-of-mass-destruction`, `StructureRepair.kt` & `DamagedAttackerNotSeen.kt`, LGPL-3.0, READ):**
  - Link: https://github.com/barribob/bosses-of-mass-destruction (Licence: **LGPL-3.0**).
  - How it works: Handles hits from unseen attackers via `DamagedAttackerNotSeen` callback; tracks per-structure arena restoration (`StructureRepair`) so arenas can be repaired after fights. However, `#146` (2025-02-11, READ) shows what happens when a boss's world-level lock (eternal night) loses its entity — if the boss despawns abnormally, the world stayed stuck in night permanently.

### 3.2 How players reacted to area-bound leashing, immunity outside area, and fast healing — **READ** (Funcom, Blizzard, Steam) & **SAW** (ESO, Reddit)
- **Conan Exiles official forum ("Bosses Resetting to 100%", 2020-05-24, READ — 8 posts, 5 distinct players, 0 disagreed):**
  - Link: https://forums.funcom.com/t/bosses-resetting-to-100/121320
  - What players hated: (1) **Invisible reset boundary** wiping long fights ("20 minutes fighting a boss... down to 20%... then it resets to 100% because it passes some invisible trigger"); (2) **instant full heal** leaving no breathing room to step back and drink a potion; (3) **pebble/elevation resets** when standing on a small rock or shooting a bow triggers evade-reset.
- **World of Warcraft official forum ("Enemy evasion issues", 2019-03-04, READ):**
  - Link: https://us.forums.blizzard.com/en/wow/t/enemy-evasion-issues/115128
  - What players hated: **One-way immunity** — an evading enemy becoming immune to player hits while *continuing to throw spears or cast spells* at the player and keeping them locked in combat; also enemies spawning too close to terrain props and evading immediately on pull. The poster's proposed fix: when resetting, drop aggro immediately, return to spawn, and stay briefly untargetable/non-hostile.
- **Steam Enshrouded ("Enemy health resets mid-battle", READ):**
  - Link: https://steamcommunity.com/app/1203620/discussions/0/833872523488714874/
  - Direct validation of our settled rule: After complaining that bosses stumbling on a rock reset to 100% mid-fight, the player explicitly advocated our exact occupancy rule: *"There really needs to be a new system here where the player has to completely leave the area for health to reset."*
- **ESO forums ("World bosses resetting", "Companions causing world bosses to reset" — Cloudflare 403, SAW in search only):**
  - Links: https://forums.elderscrollsonline.com/en/discussion/557071/world-bosses-resetting, https://forums.elderscrollsonline.com/en/discussion/578599/companions-causing-world-bosses-to-reset
  - Failure mode: A player's pet/companion dodge-rolling out of the invisible encounter boundary pulled aggro and caused the boss to reset even while the player stayed inside.

### 3.3 What became of "you cannot build or break here until the boss is dead" — **READ** (GitHub) & **SAW** (Reddit)
- **Softlocks for modded player sizes or pits (`muon-rw/Medieval-Origins-Revival#202`, 2026-10-11, open, READ):**
  - Link: https://github.com/muon-rw/Medieval-Origins-Revival/issues/202
  - What users ran into: In modpacks that disable mining/building in dungeons to stop cheesing, taller classes (or any player trapped in a 2-block hole/terrain crevice) get softlocked because they cannot break a single block or place a step block to get out.
- **Modded bypasses of unbreakable dungeon blocks (Cataclysm, `r/allthemods`, SAW in search — unread due to Reddit 403):**
  - Link: https://www.reddit.com/r/allthemods/comments/1kygirx/how_to_break_dungeon_blocks_from_cataclysm/
  - What happened: Making dungeon walls high-hardness/unbreakable until the boss dies works for vanilla picks, but modded multi-block placers/spells (Ad Astra launch pads, Ars Nouveau Break, Destruction Gadgets) bypass standard block-breaking checks unless block placement/mutation events are intercepted across the whole protected volume.
- **Twilight Forest progression locks (`r/feedthebeast`, SAW in search — unread due to Reddit 403; also `TeamTwilight/twilightforest#2828` closed 2026-09-16):**
  - Links: https://github.com/TeamTwilight/twilightforest/issues/2828, https://www.reddit.com/r/feedthebeast/comments/1au2k1f/what_is_the_most_annoying_mob_you_have_seen_in_a/
  - What users ran into: Players accept area protection *once they understand it*, but hate opaque lockouts (yellow barrier particles with no clear hint) and desynced unlock triggers (killing the boss without picking up its trophy into inventory leaves the zone locked).
- **World-state locks left behind on despawn (`barribob/bosses-of-mass-destruction#146`, READ):** Any protection tied to a live guardian must self-heal (lift automatically) if the guardian entity is missing, removed, or unloaded dead.

### Design checks for our settled guardian rules
Our settled rules (never leaves sphere; hits from outside do nothing; calms down & heals fast when nobody is inside; no building inside until dead) **avoid** the #1 MMO complaint (pebble/pathing-triggered resets mid-fight), **provided** five edge cases are guarded:
1. **Visible boundary:** Mark the sphere edge clearly in-world (subtle border particles/landmarks + HUD/bossbar state) so players never step out by accident while kiting.
2. **Re-entry grace window (3–5 s) before rapid heal starts:** Prevents a single boss knockback/throw or dodge-roll across the rim from instantly wiping a 5-minute fight.
3. **Symmetric non-aggression:** If the guardian ignores hits from outside, it must also stop firing ranged attacks at targets outside, and show unmistakable immunity feedback (deflection particle + clang sound) when struck from outside.
4. **Count only real players inside (not pets/summons) for area occupancy**, and never let a pet outside pull the boss to the rim.
5. **No-build sphere:** Keep the arena geometry free of inescapable 2-deep pits, intercept both player placement/break AND modded block-mutation events, and bind protection strictly to the guardian's live presence so it can never orphan a permanent no-build dead zone.

---

## Question 4: Judging an area before a boss is placed there

**Core finding:** Just as pass 1 suspected, **no shipped Minecraft mod or voxel game was found that runs a body-sized 3D reachability flood-fill inside natural generated terrain to score whether a large walker can fight there.** Shipped games instead use one of three cheaper patterns: (1) terrain-delta / radius flatness sampling with high retry budgets (Valheim), (2) footprint + approach-corridor sampling on concentric rings (Saint's Dragons), or (3) construction-by-accretion + largest-component flood fill in 2D roguelikes (Brogue). Combining those with a body-sized flood fill gives a clear, novel blueprint.

### 4.1 Valheim `ZoneSystem.ZoneLocation` terrain-delta placement (Jötunn docs, READ)
- **Links:** https://valheim-modding.github.io/Jotunn/tutorials/zones.html and https://valheim-modding.github.io/Jotunn/api/Jotunn.Configs.LocationConfig.html
- **Licence:** Documentation / Valheim proprietary game logic (ideas only).
- **What it solves and how:** Boss altars and POIs define `ExteriorRadius` (circle around center), `MinAltitude`/`MaxAltitude`, `MinTerrainDelta`/`MaxTerrainDelta` (max vertical height difference across the circle), `ClearArea` (forbids vegetation/trees inside the radius), and `BiomeArea` (interior vs biome edge). Worldgen runs prioritized locations (boss altars) first with up to **200,000 random placement retries** (100,000 for normal locations) until a flat-enough, un-cluttered circle is found.
- **What users/devs ran into:** Each 64x64m zone holds at most one location; overly tight `MaxTerrainDelta` or too many locations causes placements to fail silently or exhaust slots. Notice how `ClearArea` (suppressing trees/clutter inside the arena circle) directly prevents the Sekiro/WoW clutter & terrain-evade problems found in Q2 and Q3.

### 4.2 Saint's Dragons `DragonLandingSites` (`LilRicefield/saints-dragons`, pushed 2026-12-08, READ)
- **Link:** https://github.com/LilRicefield/saints-dragons/blob/1.20.1/common/src/main/java/com/leon/saintsdragons/server/ai/navigation/async/DragonLandingSites.java
- **Licence:** **MIT** (source code).
- **What it solves and how:** Finds a valid touchdown spot for a wide dragon in arbitrary generated terrain: samples concentric rings (`ring = 0..radius` step 4, 16 angles per ring, deduplicated by packed column key), finds surface ground, scores candidates by `|horizDist - desiredSeparation| * 2 + distFromDragon * 0.1`, and validates **three layered checks (fast to slow)**: (1) `hasDryFootprint` — every block under `[-halfWidth..+halfWidth]` is loaded, non-fluid, and `isFaceSturdy(UP)`; (2) `space.fits(touchdown)` — the full 3D body AABB fits without collision; (3) `space.corridorClear(above, touchdown)` — a swept clearance check on the final vertical approach.

### 4.3 BrogueCE (`tmewett/BrogueCE`, `Architect.c`, READ) and Roguelike Connectivity Patterns
- **Links:** https://github.com/tmewett/BrogueCE/blob/master/src/brogue/Architect.c (AGPL-3.0 — ideas only); walkthrough https://anderoonies.github.io/2020/03/17/brogue-generation.html (2020-03-17, READ).
- **What it solves and how:**
  - Cellular-automata caverns can split into disconnected pockets; Brogue runs `floodFillCount` on each component and keeps only the largest connected blob.
  - Rooms are attached onto existing rooms by accretion (guaranteeing a spanning tree), and `passableArcCount(x, y)` rotates around each cell counting transitions between solid and open neighbors to detect single-tile chokepoints and illegal splits (zero = open, one = wall edge, two = corridor, three = T-junction).
  - Adding shortcuts/loops requires a path-distance threshold (>20 steps) so loops create real tactical flanking routes rather than trivial adjacent doors.
- **How this adapts to our guardian sphere:** Run a **layered validator** before placing a guardian: (1) fast heightmap/terrain-delta & fluid-fraction reject on the sphere; (2) check that the guardian's real 2x5 footprint fits at spawn and has clear sky/ceiling headroom; (3) run a bounded BFS flood-fill inside the sphere using the **boss's own step-able/climbable movement rules** (e.g., step <= 1, mantle <= 3, width 1.9, height 3.4/4.95) and require that the largest boss-reachable component covers a minimum fraction (e.g., >=60% of player-walkable floor cells inside the sphere) and reaches all arena perimeter entries. That directly flags cliffs, narrow boulder canyons, and un-climbable overhangs before a boss ever spawns there.

---

## Question 5: Ledge climbing / mantling by creatures (not players) in block or voxel worlds

**Core finding:** Shipped creature ledge-climbing in dynamic worlds comes down to **one proven algorithmic recipe** (Valve's *Left 4 Dead* Infected, 2009) and **zero shipped Minecraft mods** that do true hand-pull mantling for creatures (`Mobs Attempt Parkour` only does ballistic gap-jumps; `Mob Spider Climb` gives mobs vanilla spider wall-sliding; `Zombie Ladder` stacks entities).

### 5.1 Valve *Left 4 Dead* Common Infected — Algorithmic Ledge Climbing (Mike Booth GDC 2009 slides, READ)
- **Link:** https://steamcdn-a.akamaihd.net/apps/valve/2009/ai_systems_of_l4d_mike_booth.pdf (2009, slides S25–S32, READ directly from PDF streams; proprietary Valve design — ideas only).
- **What it solves and how:** Because L4D environments have complex debris and movable physics props, Valve did **not** rely solely on pre-baked climb links. Instead, Common Infected climb algorithmically using a 6-step hull-trace pipeline (identical in structure to Foothold-Core from pass 1, but shipped for AI hordes):
  1. **Approach (S27):** Periodically trace forward along the path for an obstacle immediately ahead.
  2. **Find Ceiling (S28):** Vertical hull trace above the creature finds available overhead clearance.
  3. **Find Ledge (S29):** Scan upward with horizontal hull traces from lowest to highest to locate the first unobstructed horizontal opening.
  4. **Find Ledge Height (S30):** Downward hull trace from that unobstructed trace measures the exact ledge height.
  5. **Find Ledge Forward Edge (S31):** Step downward traces backward to locate the exact forward lip of the ledge.
  6. **Perform Climb (S32):** *"Pick closest match animation from dozens of motion captured climb animations of various height increments."*
- **What its users/authors ran into (and how it fits 1/2/3 blocks):** In continuous geometry, L4D needed dozens of height-tiered climb clips (and *Dying Light*, Game Developer article https://www.gamedeveloper.com/design/video-how-techland-built-i-dying-light-i-s-remarkable-parkour-system, SAW/skimmed, noted that arbitrary geometry caused hand-clipping without strict grab-height constraints). In Minecraft, block ledges come in **exactly three integer heights (1, 2, 3 blocks)** — eliminating the "dozens of clips" problem: author one climb/mantle clip per integer tier (`mantle_1`, `mantle_2`, `mantle_3`, or `step_up` for 1 and `mantle_2`/`mantle_3` for 2–3), snap the entity to the forward lip `(edgeX, edgeZ)` and facing normal during the wind-up ticks, then drive server position along an authored two-phase trajectory (vertical pull up to `ledgeY`, then horizontal forward pull onto the stand-clear cell) synced to the animation's exact tick marks.

### 5.2 Valve Source SDK `NextBotGroundLocomotion` (`ValveSoftware/source-sdk-2013`, READ)
- **Link:** https://github.com/ValveSoftware/source-sdk-2013/blob/master/src/game/server/NextBot/NextBotGroundLocomotion.cpp (Source SDK licence — ideas only).
- **What it solves and how:** Shows the clean architectural split: `ClimbUpToLedge(landingGoal, landingForward, obstacle)` and `JumpAcrossGap(landingGoal, landingForward)` are **locomotion primitives** invoked by the path follower, setting `m_isClimbingUpToLedge` / `m_isJumpingAcrossGap` so normal steering yields control until the committed traversal finishes. (`NextBotGroundLocomotion::ClimbUpToLedge` in the public TF2 SDK is a stub returning `false`; L4D's infected subclass overrode it.) `JumpAcrossGap` solves a 45-degree ballistic launch velocity (`launchVel = (range / cos45) / sqrt(2*(range - height) / g)`) with a guard `if (height > 0.9 * range) height = 0.9 * range` to avoid divide-by-zero on steep jumps.

### 5.3 Mobs Attempt Parkour (`cambrova/mobs-attempt-parkour`, updated 2026-10-17, READ)
- **Link:** https://github.com/cambrova/mobs-attempt-parkour/blob/main/src/main/java/io/github/traelmyx/parkour/ai/JumpToTargetGoal.java (NeoForge + Fabric 1.21.1–26.x port of Barribob's mod).
- **Licence:** **CC0-1.0** (public domain!).
- **What it solves and how:** Not hand-mantling, but the cleanest CC0 Minecraft gap-jumping goal found. Activates only when vanilla navigation fails (`!path.canReach()`) or hits an obstacle block on the path; scans edge points within 2 blocks, searches `(d, y)` landing offsets sorted by Manhattan distance, solves required horizontal velocity from Minecraft gravity (`GRAVITY = 0.1`, `Y_VELOCITY_SCALE = 1.53`, accounting for `JUMP_BOOST` and block `getJumpFactor()`), checks headroom via a single `ClipContext.Block.COLLIDER` ray at `bbHeight + 1.0`, walks to `edgePos` (40-tick timeout), launches with `±10%` velocity noise, and steers in air for up to 40 ticks.
- **What its limits are for wide bodies:** Only raycasts headroom from a single point (`hasClearance`) — not a swept wide AABB — and does not handle vertical pull-up mantling onto 2–3 block walls. Compare `AtlasEngineCa/Pathfinding`'s `JumpArc.clear` (MIT, Section 1.2) which sweeps the full grown AABB along the parabola and catches diagonal block corners.

---

## Question 6: Frameworks like ours that we have not met (and what users say after a year)

### 6.1 Epic Fight 1.21.1 JSON mob patches & combat behaviors (`Antikythera-Studios/epicfight`, pushed 2026-12-17, READ)
- **Link:** https://github.com/Antikythera-Studios/epicfight (branch `1.21.1`; files read: `MobPatchReloadListener.java`, `CombatBehaviors.java`, `datapack/screen/CombatBehaviorScreen.java` listed)
- **Licence:** **GPL-3.0** (ideas only).
- **What it solves and how:** Loads per-entity combat state tables from datapack JSON (`epicfight_mobpatch/<ns>/<entity>.json`) via `SimpleJsonResourceReloadListener`, synced to clients via `SPDatapackSync`, plus ships an in-game visual datapack editor (`CombatBehaviorScreen`). Each mob defines weighted `BehaviorSeries` containing sequential `Behavior` moves (`weight`, `looping`, `cooldown`, `resetSharingCooldown`) gated by composable JSON `Condition` objects (`TargetInDistance`, `TargetInPov`, `TargetInEyeHeight`, `HealthPoint`, `RandomChance`, `CustomCondition`).
- **What users ran into (SAW in search):** Complex animation-priority conflicts when layered over other mods (e.g., GeckoLib entities failing to blend hit-staggers or recovery states); animations that lunge forward onto slopes breaking out of vanilla navigation states; heavy maintenance cost keeping compatibility datapacks current across Minecraft updates.

### 6.2 Saint's Dragons `DragonBrain` & `DragonAbility` (`LilRicefield/saints-dragons`, pushed 2026-12-08, READ)
- **Link:** https://github.com/LilRicefield/saints-dragons (files read: `DragonBrain.java`, `DragonMovementOwnership.java`, `FlightMovementWatchdog.java`, `DragonDecisionHistory.java`)
- **Licence:** **MIT** (source code).
- **What it solves and how:** Wraps vanilla `Brain` with three ideas we had not seen in other Minecraft mods:
  1. **Generation-stamped movement ownership (`DragonMovementOwnership`):** Every movement command records `(actor, generation, tick, reason, actionOwner)`. During cleanup (`cleanup = true`), an exiting behavior can ONLY cancel or erase a pending intent if it is still the current `owner` at the same `generation` — preventing a classic Brain/Goal bug where an interrupted behavior's `stop()` wipes out the new behavior's movement command on the same tick!
  2. **Coalescing decision ring buffer (`DragonDecisionHistory`):** Keeps the last 24 `(subject, reason, targetId)` entries, coalescing repeats within 20 ticks into `xN` counts so per-tick polls don't drown out real state transitions — rendered live on a client debug HUD (`DragonBrainDebugHud`).
  3. **Watchdog recovery (`FlightMovementWatchdog`):** If an active flight state reports missing movement for 10 consecutive ticks, triggers a recovery behavior with a 20-tick retry backoff.

### 6.3 Touhou Little Maid (`TartaricAcid/TouhouLittleMaid`, pushed 2026-12-17, READ in part)
- **Link:** https://github.com/TartaricAcid/TouhouLittleMaid (`MaidBrain.java`, `ExtraMaidBrainManager.java`, `compat/kubejs/register/task/`)
- **Licence:** Custom ("Other" on GitHub; no top-level `LICENSE` or `LICENSE.txt` on the default branch — treat as ARR / check before reuse).
- **What it solves and how:** Extends vanilla `Brain` via an addon registry (`IExtraMaidBrain` contributing extra `MemoryModuleType`s and `Sensor`s) and exposes task registration to KubeJS (`MaidTaskBuilder`, `MeleeTaskJS`, `RangedAttackTaskJS`, `WalkToBlockTaskJS`, `FarmTaskJS`) so modpacks can script custom maid roles in JS without Java plugins.

### 6.4 MythicMobs, ModelEngine, and BetterModel (Spigot/Paper ecosystem — **READ** BetterModel README & MythicCraft #6598 / SpigotMC, **SAW** Reddit `r/admincraft`)
- **Links:** https://github.com/toxicity188/BetterModel (MIT, pushed 2026-12-16, READ README); https://issues.mythiccraft.io/mythicmobs/i/6598 (2025-09-04, READ); https://www.spigotmc.org/resources/modelednpcs-mythicmobs-modelengine-bettermodel-npcs-quests-dialogues-traders-pathfinding.121287/update?update=593015 (READ); Reddit `r/admincraft` (SAW, unread due to Reddit 403).
- **What authors and users say after a year of MythicMobs + ModelEngine:**
  - **YAML "config hell" / spaghetti:** Over months of adding boss skills, triggers, conditions, and targeters in massive YAML files, configs become unreadable and brittle; minor indentation errors silently break skill trees, and syntax drift across versions makes old examples break.
  - **Version-upgrade breakage:** Every Paper/Spigot/NMS update breaks ModelEngine/MythicMobs/ProtocolLib hooks (e.g., `Server#getMinecraftVersion()` crashes) or breaks cross-play (Geyser) / companion plugins.
  - **Server-thread lag & client FPS drops:** Frequent MythicMobs condition checks, targeter scans (`getNearbyEntities` vs full-world scans — fixed in ModeledNPCs 6.1), and MythicCraft `#6598` ("Lag Spikes Caused by MythicMobs Plugin – High Server Thread Usage") hit main-thread TPS, while ModelEngine's invisible armor-stand / display-entity packet streams degrade client FPS in crowded areas. BetterModel (MIT, 2026) improves rendering by streaming pure packet-based item display entities from `.bbmodel` files, separating visuals cleanly from server behavior.

### 6.5 L_Ender's Cataclysm (`lender544/new1.20.1`, pushed 2026-10-04, READ)
- **Link:** https://github.com/lender544/new1.20.1 (Licence: **CC BY-NC-ND 4.0** — ideas only).
- **What it actually is (correction to pass 1):** Pass 1 noted Cataclysm's attacks as data evaluated alphabetically. Looking directly at `lender544/new1.20.1`, its modern bosses (`IABoss_monster` / `Internal_Animation_Monster` + `LLibrary_Boss_Monster`) keep their attack state machines, damage caps, range limits, and regen rules **in Java**, not external data files — the alphabetical-order JSON attack system in pass 1 referred to a different/datapack tool or older configuration layer, not `IABoss_monster`'s core Java AI.

---

## Question 7: Language models writing behaviour files (reports since 2025)

### 7.1 GARP: Real-Time Generative Agents on Local Hardware in a Game Engine (`arXiv:2611.11064v1`, Studio Atelico & Together AI, 2026-11-08, READ Section VI in full)
- **Link:** https://arxiv.org/html/2611.11064v1 (Licence: CC BY-NC-ND 4.0).
- **What it tested:** Running a 3B open-weight LLM in Godot (backed by a native Rust extension) for ~20 NPCs across 9 evaluation scenarios (25/27 runs passed log-based checks).
- **What broke & what format held (directly from Section VI, "Lessons Learned"):**
  1. **Named discrete labels beat raw numbers:** When asked for a numeric relationship delta, the model wrote that a stranger looked like a thief yet output `-0.05`. Switching the schema to **named options** (e.g., `much colder`) mapped to tuned numbers in code eliminated the mismatch. *Direct takeaway:* Let AI agents author symbolic speed/weight/distance/cooldown tiers rather than arbitrary magic floats wherever possible.
  2. **Schema-valid != semantically valid:** Moving from regex-parsed free text to JSON-schema-constrained output sharply reduced syntax failures, *"although a response can still be unusable even when it matches the schema."* Every generated file/output still needs semantic validation + deterministic fallback.
  3. **Filled-in concrete examples bleed into unrelated runs:** *"Filled-in examples proved risky: a sample birthday invitation was repeated in an unrelated jam-session run and saved as a commitment."* Compare pass 1's BTGenBot-2 finding (one worked example boosts valid action rate to 96–100%): keep worked examples minimal and abstract/synthetic so domain-specific phrases or attacks don't leak into new creatures.
  4. **Small action vocabularies matter:** Sending 50+ candidate actions took ~20 s per call; filtering to 3–8 relevant affordances cut latency to ~8 s and raised accuracy.
  5. **Explicit ownership/reservation prevents overwrite races:** Without reserving both participants during a conversation, a second event overwrote an in-progress interaction — the exact same failure mode Saint's Dragons solved with `DragonMovementOwnership`!

### 7.2 BehaviorCraft (Unreal Engine 5 LLM-to-Behavior-Tree plugin, 2025/2026, READ)
- **Link:** https://mboultoureau.com/projects/behavior-craft/ (by Mathis Boultoureau).
- **What it solves and how:** Embeds Claude/Gemini inside UE5's editor, automatically injects the selected actor's existing Blackboard keys and registered AI task catalog into prompt context (preventing invented task names), and generates/iterates valid Unreal Behavior Tree assets plus auto-created Blackboard keys. Shows the emerging pattern: **contextual catalog injection + engine-native validator**, never blind free-form generation.

### 7.3 Hacker News & engineering postmortems on LLM-authored state machines & production code (2025–2026, READ HN threads & SAW Reddit)
- **David Khourshid (XState author) on statecharts (`news.ycombinator.com/item?id=47908833`, ~May 2026, READ):** Statecharts are most valuable *"when they're treated as executable behavior, not just documentation"* acting as an oracle for `(state, event) -> (nextState, effects)`. In the same discussion ecosystem (SAW in search), engineers warn against asking LLMs to maintain hand-written Mermaid diagrams beside state files because the diagram silently drifts from the broken machine; always generate visualizations *directly from the parsed behavior file*.
- **Paul (cubic, YC X25), "Why AI code fails differently: What I learned talking to 200 engineering teams" (`news.ycombinator.com/item?id=45901525`, 2025-11-12, READ):** Traditional syntax/type/unit CI catches mistakes AIs don't make; AI failures instead violate **unwritten operational invariants** (e.g., turning an async queued call into a synchronous call with a 2 s timeout, passing CI and taking down prod). *Direct takeaway:* Every unwritten creature invariant (interrupt cleanup, cooldown bounds, no unreachable states, bounded loop ticks, no sync world scans inside hot transitions) must be enforced by our pre-launch static checker and deterministic headless simulator, not left in prose.
- **LLM YAML/BT generation pitfalls (`r/ExperiencedDevs` / `r/ClaudeAI` / `r/LocalLLaMA`, SAW in search — unread due to Reddit 403):** Recurring complaints on YAML behavior trees/state machines: models hallucinate indentation levels that parse legally into the wrong parent node, drop edge-case resets/disconnects, or invent action parameters not present in the engine API. Flat/explicit block structure or strict schema validation with zero silent fallbacks (refusing unknown keys/states outright, unlike Bedrock) is what holds up.

---

## Question 8: The server and the client of a fast creature

### 8.1 Root causes of fast-creature hitbox lag and rubber-banding — **READ** (Modrinth/source) & **SAW** (Reddit)
- **Vanilla 3-tick tracking interval + client interpolation:** By default, Minecraft's `EntityType.Builder` sends entity position deltas every **3 ticks** (`updateInterval = 3`, 150 ms), and `LivingEntity.lerpTo` interpolates across `lerpSteps = 3` ticks on the client. For a fast boss moving at **7 blocks/s (0.35 b/tick)**, a 3-tick packet cadence + 3-tick client lerp puts the drawn creature **1.0 to 2.1 blocks behind its true server hitbox** (worse under multiplayer ping or sharp turns), causing melee swings aimed at the rendered model to miss and the boss's strikes to feel like phantom hits.
- **L_Ender's Cataclysm (`lender544/new1.20.1`, `ModEntities.java` & `Maledictus_Entity.java`, pushed 2026-10-04, READ):**
  - Link: https://github.com/lender544/new1.20.1/blob/master/src/main/java/com/github/L_Ender/cataclysm/init/ModEntities.java (Licence: CC BY-NC-ND 4.0 — ideas only).
  - How it copes: Fast combat entities/projectiles explicitly lower `.updateInterval(2)` instead of relying on the default 3-tick cadence. For animation-to-damage sync, `Maledictus_Entity` drives client animations from a single `SynchedEntityData<Integer> ATTACK_STATE` (`onSyncedDataUpdated` starts each `AnimationState` at `this.tickCount`), while server tick counters (`attackTicks`) trigger damage on the exact keyframe tick rather than trusting client animation state.
- **Singleplayer Jitter Fix (`Modrinth: singleplayer-jitter-fix`, MehVahdJukaar, updated 2026-12-12, READ project description; licence: All Rights Reserved):**
  - Link: https://modrinth.com/mod/singleplayer-jitter-fix
  - Documents that even in singleplayer, Minecraft's integrated client-server split causes visible jitter, turning lag, and hitbox-vs-model drift for moving mobs and projectiles because client ticks and server packets decouple.
- **Server-side delayed hit ticks & multiplayer desync (Reddit / SpigotMC / Bedrock docs, SAW in search):**
  - Two structural fixes recur across mods and plugins: (1) **Always schedule damage on server tick counters tied to the clip's keyframe marks**, never on the first tick of an attack trigger, and send `(entityId, stateName, startTick)` (or `SynchedEntityData` state + `stateTick`) so late-joining or lagging clients seek into the clip at the matching tick rather than playing from frame 0; (2) for fast charges/leaps (>6 b/s), set `updateInterval(1)` (or broadcast an explicit position+velocity packet on burst start/stop and sharp turns) and keep server hit volumes slightly generous along the boss's recent motion segment (swept capsule/box over the tick) so players are not cheated by 1-tick lag.

---

## Question 9: A player carried by a creature (held, ridden against their will, swallowed)

**Core finding:** Reading real Minecraft mods' grab code and bug trackers side by side reveals a sharp architectural fork: **vanilla passenger mounting (`startRiding`) breaks constantly** (logout/despawn crashes, right-click lockouts, camera clipping into the boss's chest, Netty packet disconnects), whereas **velocity/position-pull holds without `startRiding`** avoid almost all of those failure modes when the hold is short (<=1.5 s).

### 9.1 Velocity-pull hold WITHOUT vanilla riding: Saint's Dragons (`CindervaneSlashGrabAbility.java`, pushed 2026-12-08, READ)
- **Link:** https://github.com/LilRicefield/saints-dragons/blob/1.20.1/common/src/main/java/com/leon/saintsdragons/server/entity/ability/abilities/cindervane/CindervaneSlashGrabAbility.java
- **Licence:** **MIT** (source code).
- **What it solves and how:** For a 10-tick grab-and-fling (`mountTick = 16`, `dismountTick = 26`), Saint's Dragons deliberately **avoids `startRiding()`**. Instead, each tick on the server it computes the jaw/claw `holdPos`, sets `target.setDeltaMovement(holdPos.subtract(target.position()))`, marks `target.hurtMarked = true` / `target.hasImpulse = true` to sync velocity to the client, and resets `target.fallDistance = 0.0F`.
- **Why this avoids Q9's worst bugs:** (1) Normal block collision stays active, so the boss cannot shove the player inside a wall to suffocate; (2) if the player logs out or dies, `getGrabbedTarget()` becomes null and `clearGrabState()` runs cleanly with no dangling vehicle/passenger references; (3) the player's camera is never locked to a thrashing bone (avoiding motion sickness); (4) no Shift-dismount override or custom mount packet is needed.
- **Limitation:** For multi-second carries over rapid movement or high ping, pure `deltaMovement` pull can lag visibly by 1–2 ticks behind a fast-moving claw on the client; best for brief grabs (0.5–1.5 s) or paired with a client-side interpolation hint.

### 9.2 Forced passenger riding with camera pull-back: L_Ender's Cataclysm (`Maledictus_Entity.java` + `ClientEvent.java`, pushed 2026-10-04, READ)
- **Links:** https://github.com/lender544/new1.20.1/blob/master/src/main/java/com/github/L_Ender/cataclysm/entity/InternalAnimationMonster/IABossMonsters/Maledictus/Maledictus_Entity.java and `client/event/ClientEvent.java`
- **Licence:** **CC BY-NC-ND 4.0** (ideas only).
- **What it solves and how:** Uses `positionRider` with `shouldRiderSit() = false` and `canRiderInteract() = true`, blocks Shift-dismount while displaying an explicit HUD overlay (`"entity.cataclysm.you_cant_escape"`), and pushes the detached camera outward (`event.getCamera().move(-event.getCamera().getMaxZoom(6F), 0, 0)`) via a `MessageEntityCamera` packet so the player isn't trapped staring inside the boss's chest geometry in first person (preventing claustrophobia/motion sickness).
- **Trap visible in the code:** `Maledictus_Entity` only sends the camera-restore packet inside `positionRider` at `attackTicks == 23`. Any forced camera override MUST also reset automatically on client tick whenever `!player.isPassenger()` or vehicle changed, and on `PlayerLoggedOutEvent`, or a mid-grab interrupt/disconnect leaves the player's camera stuck!

### 9.3 Real-world failure modes documented in GitHub trackers — **READ**
- **Right-click / block-place lockout after mount-swap (`TeamTwilight/twilightforest#2091`, 2024-05-26, closed, READ):** When a player grabbed by a Pinch Beetle right-clicked another rideable entity, the beetle lost track of its passenger and the player could no longer right-click or place blocks.
- **Server crash on vehicle despawn (`TeamTwilight/twilightforest#2618`, 2026-06-07, closed, READ):** Killing a Yeti while it was mounting/carrying another mob left a floating rider and crashed the server with an NPE after the Yeti despawned.
- **Multiplayer crash for nearby observers (`AlexModGuy/Ice_and_Fire#5067`, 2024-01-07, open; `#5005`, 2023-10-31, open — READ):** Dragon Grab-and-Shake crashed *nearby players* on a multiplayer server and rendered floating duplicate off-center victim models next to the dragon's jaw.
- **Server-wide Netty disconnect on carry-packet sync (`Tschipp/CarryOn#926`, 2026-02-14, closed, READ):** Picking up a player caused `io.netty.handler.codec.EncoderException` in `carryon:sync_carry_data`, disconnecting **every player on the server**; related bugs left permanent slowness after dismount.
- **Wall suffocation & motion sickness (Reddit `r/Minecraft` / `r/feedthebeast`, SAW in search):** Forced rider offsets pushing the player's hitbox into solid blocks cause instant suffocation damage; violently spinning a player's camera yaw/pitch triggers real motion sickness — keep the player's look direction free (or pull camera smoothly to 3rd person without roll/violent yaw snaps) and clamp `holdPos` against `level.noCollision` / raycast from the boss's center so the carried player is never placed inside solid blocks.


---

## Question 10: Dynamic Trees and big mobs

**Core finding:** Dynamic Trees breaks big-mob navigation in two distinct ways that vanilla-centric pathfinders miss: (1) trunk/branch blocks are thin-collision `BranchBlock` subclasses (radius 1/8 to 8/8) that do **not** match vanilla `#minecraft:logs` or vanilla tree-breaking checks, trapping wide mobs permanently; and (2) making canopies passable causes ground pathfinders to route *into* leaves and loop endlessly climbing and falling. The cleanest working server-side pattern found is Saint's Dragons' **malus-weighted pass-through + bounded passive tree clearing** (prefer clearings via high node cost, break only when forced, cap logs/leaves per clear).

### 10.1 Dynamic Trees issue tracker (`DynamicTreesTeam/DynamicTrees`) — **READ**
- **Links & dates:**
  - `#882` ("Dragons from Ice and Fire can't destroy dynamic trees", 2024-07-27, open): https://github.com/DynamicTreesTeam/DynamicTrees/issues/882
  - `#430` ("Make Dynamic Leaves not obstruct entity movement", 2020-07-13, closed): https://github.com/DynamicTreesTeam/DynamicTrees/issues/430
  - `#592` ("Mobs getting stuck in trees", 2021-07-09, closed stale): https://github.com/DynamicTreesTeam/DynamicTrees/issues/592
- **Licence:** Dynamic Trees is MIT (`LICENSE` in repo; issues are public discussion).
- **What it solves / what users ran into:**
  - **`#882` (2024-07-27):** Ice & Fire dragons destroy vanilla trees as they walk/fly through forests, but **fail to recognize or break Dynamic Trees `BranchBlock`s**, getting wedged indefinitely inside thin branches and roots. Any modpack running Dynamic Trees needs its tree-recognition predicate to check Dynamic Trees' branch/root blocks (or tag/collision predicates) rather than assuming `#minecraft:logs` alone.
  - **`#430` (2020-07-13):** When Dynamic Leaves were changed so mobs could pass through them, **MineColonies citizens broke completely** — their pathfinder treated canopy leaves as climbable/navigable space and looped endlessly trying to climb into trees and falling back down. Passable leaves must still be marked non-standable / blocked-or-high-malus for ground walkers rather than walkable supports.
  - **`#592` (2021-07-09):** Standard mobs wedge between thick trunks, rooty dirt, and low hanging branches because sub-block collision shapes (`2–7` px radius branches) block wide AABBs while looking open to 1-block grid checks.

### 10.2 Saint's Dragons forest routing & passive tree clearing (`LilRicefield/saints-dragons`, pushed 2026-12-08) — **READ**
- **Link:** https://github.com/LilRicefield/saints-dragons (`DragonWalkNodeEvaluator.java`, `AsyncGroundPathSearch.java`, `DragonDestructionManager.java`)
- **Licence:** **MIT** for all source code (`LICENSE.md`, Part 1).
- **What it solves and how:**
  - **Prefer clearings, bulldoze only when forced:** `DragonWalkNodeEvaluator` and `AsyncGroundPathSearch` treat passively breakable tree blocks (logs/leaves checked via `isPassivelyBreakableTreeBlock`) as `PathType.OPEN` during swept-AABB clearance checks, **while charging a heavy traversal penalty (`TREE_NODE_MALUS = 4.0D`)**. Result: wide dragons naturally route around dense forests along roads and clearings when a detour exists, instead of stripping every forest bare or dead-ending on trunks.
  - **Bounded passive breaking (`DragonDestructionManager`):** Only when a dragon actually moves into a tree-obstructed footprint (checked every 3 ticks, never per-tick) does it clear intersecting wood/leaves using a bounded BFS (`MAX_TREE_LOGS = 192`, `MAX_TREE_LEAVES = 768`) so mega-trees cannot freeze a server tick.
- **What its users/authors ran into:**
  - If adapted to a pack with Dynamic Trees, `isPassivelyBreakableTreeBlock` must explicitly include DT `BranchBlock` / `TrunkShellBlock` (and respect the guardian's no-build / no-grief rules — in a protected guardian sphere where terrain is immutable, passive breaking is unavailable, so the arena-validation step from Q4 must reject dense DT canopies or count thin branches as hard obstacles using real `VoxelShape` sweeps, not `#minecraft:logs`!).

### 10.3 Community reports on Dynamic Trees + wide mobs / mods — **SAW**
- **Links & dates:** Create x Dynamic Trees Fix / Reddit `r/feedthebeast` & `r/ModdedMinecraft` search snippets (2023–2025; comments unreadable due to Reddit 403 + headless browser block).
- **What users ran into:** Thin diagonal branches and exposed `RootyBlock` shapes catch 2+ block hitboxes and modded machines; felling large DT trees mid-combat triggers falling-entity physics spikes (`FallingTreeEntity`) that tank TPS right as a boss fights in a forest.

---

## Question 11: Flyers (which Minecraft dragons/birds fly well, and why)

**Core finding:** The two strongest primary architectural finds for flyers — one shipped in Minecraft (`LilRicefield/saints-dragons`, MIT, Dec 2026) and two shipped in AAA open worlds (Guerrilla's *Horizon Zero Dawn* Oct 2017 & *Horizon Forbidden West* Nov 2024, both **READ** in full) — converge on the same core split: **a sparse or simplified 3D pathfinder + path straightening/smoothing + two distinct flight controllers ("hover" vs. "glide") + validated landing-site selection + angled descent corridors.** The biggest Minecraft failure mode (seen in Ice & Fire, Wyrmroost, and Fowl Play) is treating flight as 3D walking with unthrottled per-tick path searches and no banking/descent envelope.

### 11.1 Saint's Dragons 3D flight stack (`LilRicefield/saints-dragons`, pushed 2026-12-08) — **READ**
- **Link:** https://github.com/LilRicefield/saints-dragons (`AsyncFlightPathSearch.java`, `DragonFlightSteering.java`, `DragonLandingSites.java`, `VoxelAabbSweeper.java`)
- **Licence:** **MIT** for all source code (`LICENSE.md`, Part 1).
- **What it solves and how:**
  - **Off-thread 3D Lazy Theta\* with continuous swept-AABB (`AsyncFlightPathSearch`):** Searches the immutable `ImmutableBlockSnapshot` with 26-connectivity, testing line-of-sight using real body-sized `VoxelAabbSweeper` in 4-block segments. Uses **Lazy Theta\*** — assumes ancestor line-of-sight up to 24 blocks when expanding, then runs `repairParent()` only when a node is popped from the open set (saving huge numbers of expensive 3D AABB sweeps). Checks direct-to-goal sweep every 16 pops; caps search at 5,000 nodes.
  - **Agility-scaled steering + automatic angled descent (`DragonFlightSteering`):**
    - Turn rate scales down with body width and speed: `clamp(9.0 * clamp(2.0 / sqrt(max(1, bbWidth)), 0.6, 1.25) / max(1, speed), 2.0, 10.0)` degrees/tick — heavy dragons carve wide arcs instead of spinning on a dime.
    - **Descending approach fix:** When a target sits `> 12` blocks below and the glide slope is too steep (`horiz < -dy * 1.4`), automatically inserts a clear intermediate waypoint (`0° / +40° / -40°` offsets) so the dragon circles/glides down smoothly instead of hovering straight above or nose-diving into the ground.
    - **Obstacle braking (`checkedVelocity`):** If the desired forward velocity vector would collide, steps speed down to `0.5x`, `0.25x`, then `0` before triggering replan — stopping face-planting into cliff faces.
  - **Ring-sampled landing validation (`DragonLandingSites`):** Samples concentric rings around a desired landing spot, verifying (1) sturdy dry footprint across the full body width, (2) 3D standing body fit, and (3) a clear vertical final approach corridor before switching from air mover to ground mover.
- **What its users/authors ran into:**
  - Requires keeping the snapshot capture cheap (see Q12 `DragonPathPerformance` instrumentation) and handling dynamic shape blocks (leaves, fences) on the server thread before handoff.

### 11.2 Guerrilla Games: *Horizon Zero Dawn* (2017) -> *Horizon Forbidden West* (2024) — **READ**
- **Links & dates:**
  - Wouter Josemans, *Putting the AI back into Air* (Game AI North, 2017-10-17): https://www.guerrilla-games.com/read/putting-the-ai-back-into-air (full 44-slide `.pptx` + speaker notes read).
  - David Speck, *Building the AI behaviors for flying and swimming machines for Horizon Forbidden West* (AI and Games, 2024-11-07 / published 2024-11-25): https://www.guerrilla-games.com/read/building-the-ai-behaviors-for-flying-and-swimming-machines-for-horizon-forbidden-west (full 50-slide `.pptx` + speaker notes read).
- **Licence:** Proprietary studio presentations (**ideas only**).
- **What it solves and how:**
  - **Why Horizon Zero Dawn moved from uniform heightmap A\* to mipmaps, and Forbidden West moved to Sparse Voxel Octrees (SVO):**
    - *HZD (2017):* Built a runtime 2D heightmap per tile dilated by agent radius (van Herk–Gil–Werman max filter) + 6-level max-mipmap pyramid (+33% memory, ~190 KB for Stormbird). Plain grid A\* blew up from path symmetry (801 nodes expanded on a diagonal vs. 41 straight), so they ran **budget-capped hierarchical A\*** (1024 cycles total: plan at mip 3 -> refine inside corridor at mip 1 -> mip 0) and binary-split raycast smoothing. Limitation: **one height per XZ cell cannot fly under arches, bridges, or caves.**
    - *HFW (2024):* Upgraded to **64×64×64 Sparse Voxel Octrees (SVO)** (1–2 m voxels, pruned where children match) so flying and swimming machines share one 3D navigator that handles overhangs, caves, and underwater volumes (treating the water surface as a roof separating mediums!).
  - **Why plain steering + string-pulling still looks robotic for flyers (`HFW` notesSlide 27):** Straightened SVO paths produce sharp corners and overshoot. HFW adds **Bezier curve smoothing** with a control point along the flyer's current forward velocity (validated against the SVO; if blocked, retries at half control-point length; if still blocked, falls back to the straight line). Speaker note: *"Flying IRL optimizes for low energy consumption not for shortest paths. Fast turning costs a lot of energy."*
  - **Two movement modes (`Hover` vs. `Glide`) + medium transitions:** Separating `Hover` (helicopter: facing decoupled from velocity, used in combat/search) from `Glide` (airplane: forward locked to velocity, used in travel) immediately sells believable bird/dragon motion. Taking off, landing, diving, and emerging validate the destination first, play the transition clip, disable old nav-clamping, and swap the mover component on an animation event mid-clip.
  - **Combat readability & guided crash-landing (`HZD` notesSlides 35–36):** Non-attacking flyers circle while the single ticketed attacker hovers in front of the player; dying flyers do a **guided crash-landing** toward reachable ground instead of ragdolling off cliffs so loot isn't lost.

### 11.3 Fowl Play (`aqariio/Fowl-Play#196`, 2026-04-06) — **READ**
- **Link:** https://github.com/aqariio/Fowl-Play/issues/196 (opened 2026-04-06, open)
- **What users ran into:** Birds (gulls) using SmartBrainLib's `MoveToWalkTarget` with `FlightNavigation` recalculated `createPath()` **every single tick** (`WalkNodeEvaluator.getNeighbors()` -> `BlockPos.mutable` flood), causing severe server TPS spikes even with modest bird counts. Confirms that 3D flight navigation without replan cooldowns / goal-movement hysteresis is an instant server killer.

### 11.4 Player consensus on Ice & Fire vs. Wyrmroost (Reddit `r/feedthebeast`, `r/ModdedMinecraft`, 2020–2025) — **SAW**
- **Links:** Search summaries across `r/feedthebeast` / `r/ModdedMinecraft` (direct Reddit comments unreadable due to headless browser + HTTP 403).
- **What players say:**
  - **Ice & Fire dragons:** Praised for scale and spectacle, widely criticized for erratic circling/hovering that refuses to land, wedging in forests (especially Dynamic Trees, Q10), excessive terrain griefing when stuck, and severe mounted rubber-banding in multiplayer.
  - **Wyrmroost:** Frequently cited as having nicer flight aesthetics and animations, but left unfinished on older versions with takeoff/terrain snags and tight-space collisions.

---

## Question 12: Cost (real figures from servers for custom pathfinding and boss AI)

**Core finding:** Real 2025–2026 server profiles prove three concrete engineering numbers: (1) synchronous vanilla pathfinding costs **~480–500 µs per search** on the main thread under stress; (2) moving search off-thread cuts main-thread time by **~57–60%** (saving ~19% of `tickServer` on a 221-jar modpack), **at the cost of ~12% more total CPU across all cores** and leaving ~195–202 µs/search of snapshot/setup on the main thread; and (3) **bytecode-audited async mods reject 100% of modded mobs (187/187)** on real modpacks, meaning custom boss/creature systems must own their own immutable-snapshot async pipeline and instrument every stage in microseconds.

### 12.1 PathWeaver (`zimdin12/PathWeaver`, pushed 2026-10-13) — **READ**
- **Links & dates:**
  - README benchmarks (measured 2026-07-31 & v0.8.0): https://github.com/zimdin12/PathWeaver/blob/master/README.md
  - Spark guide: https://github.com/zimdin12/PathWeaver/blob/master/docs/IS-IT-YOUR-BOTTLENECK.md
- **Licence:** **MIT** (`LICENSE`).
- **Real measured figures:**
  - **Stress test (1,024 zombies in walled maze, retargeted every 6 ticks):**
    - Synchronous: mean tick **88.5–96.6 ms** (p99 **832–958 ms**, **10.4–11.3 TPS**), **480–500 µs/request** on the server thread.
    - Async: mean tick **50.0–50.3 ms** (p99 **367–383 ms**, **20.0 TPS**), **195–202 µs/request** remaining on the server thread (region capture + evaluator clone + result install).
    - **Cancellation vs. staleness:** ~82% of dispatched searches install; the other ~18% are cancelled because the mob retargeted before completion; **0%** were rejected as stale on arrival.
  - **Brain-mob test (`brainSinkAsync`, 222-jar pack, 140 villagers + 30 goats, 60 s profiles across all threads):**
    - Server-thread pathfinding fell **325 ms -> 139 ms (-57%)**.
    - Worker-thread pathfinding rose **0 ms -> 227 ms**; **total CPU across all threads rose 325 ms -> 365 ms (+12%)** ("Moving work is not removing it").
  - **Spark profile on real 221-jar modpack (220 mixed mobs retargeted every 6 ticks, 45 s window):**
    - Pathfinding share of `tickServer` fell **40.3% -> 19.8%**; tick time fell **15.47 ms/tick -> 12.52 ms/tick (-19%)**.
    - What remained on the main thread was almost entirely `PathNavigation.createPath` setup (1,872 ms out of 2,216 ms).
- **What its users/authors ran into (crucial warnings):**
  - **Modpack eligibility wall:** PathWeaver's safe `AUDITED` bytecode checker rejected **187 of 187** modded mob classes on a 221-jar modpack (every modded `NodeEvaluator` touches fields/world state that fail strict off-thread audit).
  - **Low-core penalty:** Recommends disabling async pathfinding on servers with `<= 2` CPU cores because total CPU increases.
  - **Spark reading trap:** Warns admins never to sum nested `createPath` / `findPath` / `WalkNodeEvaluator` percentages (double-counting) and always to divide by `tickServer` rather than the raw thread percentage (which is diluted by 60–75% idle time on healthy servers).

### 12.2 Pathetic (`bsommerfeld/pathetic`, pushed 2026-09-28) — **READ**
- **Links & dates:**
  - Repository README: https://github.com/bsommerfeld/pathetic (branch `trunk`, pushed 2026-09-28)
  - Show HN author post: https://news.ycombinator.com/item?id=48024791 (May 2026, 2 comments, no technical dispute)
- **Licence:** **MIT** (GitHub `license.spdx_id: MIT`).
- **What it solves and how (and measured numbers):**
  - Pure Java 8+ async pathfinding engine originally built for Minecraft Paper drone plugins navigating unloaded chunks.
  - Treats Java like C++ to eliminate GC pauses: **primitive quaternary min-heap** backed by three contiguous primitive arrays (zero object allocation, no `HashMap` inside heap), **bit-packed 3D relative coordinates into a primitive `long`**, **Bloom filter pre-check** before closed-set lookup, and squared heuristics to avoid `Math.sqrt()`.
  - Author's Paper benchmarks: **10,000 concurrent paths in ~7 ms**, one **20,000-block path in ~43–60 ms**, one **40,000-block path in ~62 ms**, `< 2%` CPU on 16 cores, flat memory line in spark.
- **Caveats / what users run into:** These figures are for point-grid/1-voxel searches with custom chunk snapshots, *not* wide-body Minecraft `VoxelShape` AABB sweeps; still, the primitive array heap + packed `long` keys + Bloom closed-set filter directly cut A\* overhead for any Java pathfinder.

### 12.3 Real Modpack Spark Bug Reports (2025–2026) — **READ**
- **Fowl Play (`aqariio/Fowl-Play#196`, 2026-04-06):** https://github.com/aqariio/Fowl-Play/issues/196 (spark profile `https://spark.lucko.me/hdIDlQYbUN`). Per-tick SmartBrainLib `MoveToWalkTarget` -> `FlightNavigation.createPath()` -> `WalkNodeEvaluator.getNeighbors()` dominated main-thread tick time.
- **Vampirism (`TeamLapen/Vampirism#1537`, 2025-12-08, comments Oct 2026):** https://github.com/TeamLapen/Vampirism/issues/1537 (spark profile `https://spark.lucko.me/JFHdE0hcIO`). Spark analysis showed base mob `tick` / `aiStep` and repeated goal/target scans across large mob counts dwarf individual combat animations.
- **Nyf's Spiders (`Nyfaria/NyfsSpiders#11`, 2025-08-26, closed):** https://github.com/Nyfaria/NyfsSpiders/issues/11. Server-thread blocking on `Unsafe.park()` caused major lag spikes (classic trap when main thread synchronously waits on an async worker future!).
- **MythicMobs (`issues.mythiccraft.io/mythicmobs/i/6598`, 2025-09-04):** https://issues.mythiccraft.io/mythicmobs/i/6598. Server-thread spikes caused by frequent MythicMobs skill/targeter timer loops scanning entities/blocks every few ticks.

### 12.4 Instrumentation pattern: Saint's Dragons `DragonPathPerformance.java` (`LilRicefield/saints-dragons`, MIT, Dec 2026) — **READ**
- **Link:** https://github.com/LilRicefield/saints-dragons (`DragonPathPerformance.java`)
- **What it solves:** Ships a built-in 100-tick rolling telemetry window splitting pathfinding microseconds into **snapshot capture, section-state copy, repeated-section-copy waste, dynamic-shape capture, queue wait, worker search, and main-thread delivery**. Directly tells an agent or profiler *which* stage blew a budget without needing external spark dumps.

---

## Previously refused pages (revisited)

The brief listed ten groups of pages that refused pass 1's tools. Below is every one we succeeded in opening and reading directly (marked **READ**), followed by the ones confirmed refused (HTTP 403 / headless browser block).

### R1. Hazelight's "Capabilities" (Ylva Werner, GDC 2025, *Split Fiction*) — **READ**
- **Links & dates:**
  - Official reference implementation by Ylva Werner: https://github.com/YlvaWerner/CapabilityExample (pushed 2024-01-30; files read: `README.md`, `Capability.as`, `CapabilityComponent.as`, `CapabilityTickManager.as`, `CapabilityTicker.as`)
  - Detailed Chinese GDC 2025 *Split Fiction* talk write-up: https://cgames.com/contents/92/6798.html (2025)
- **Licence:** `YlvaWerner/CapabilityExample` has **no licence file** declared — **ideas only, no code reuse**.
- **What a "Capability" actually is (answering the brief's exact gap):**
  - Core rule from `README.md`: *"Components aren't allowed to make decisions... Capabilities are isolated files <- No spaghetti or awareness of other capabilities! One way street communication."*
  - **Strict data/logic split:** Components are pure passive data containers (read by capabilities and animation). Capabilities are small, self-contained behavioral units (`UCapability`) that **decide on their own when to activate and deactivate** via five lifecycle methods: `ShouldActivate()`, `ShouldDeactivate()`, `OnActivated()`, `OnDeactivated()`, plus `TickActive(dt)` and `TickInactive(dt)` (tracking `ActiveDuration` and `InactiveDuration`).
  - **Parallel execution with deterministic ordering and tag-based blocking (`Capability.as`, `CapabilityComponent.as`, `CapabilityTicker.as`):**
    - Many capabilities can run simultaneously on one actor (no single-state bottleneck), ordered deterministically by `(ECapabilityTickGroup: First/Input/Gameplay/Last, ECapabilityTickSubGroup: Pre/Early/Normal/Late/Post)`.
    - Capabilities never reference each other directly. Mutual exclusion uses **reference-counted tag blocking**: `BlockCapabilities(FName Tag, UObject Instigator)` adds `Instigator` to every matching capability's `Blockers` list (`check(!bAlreadyBlocking)` catches double-block bugs); `UnblockCapabilities` removes it.
    - In `CapabilityTicker.Tick()`, blocking is **preemptive**: `else if (Capability.bActive && (Capability.ShouldDeactivate() || bIsBlocked))` immediately deactivates a running capability the instant a higher-priority capability blocks its tag!
  - **Reported production outcome (GDC 2025 recap):** 13 programmers built 10,000+ interactive gameplay units for *Split Fiction* with minimal behavior conflicts; emergency fallback behaviors (like falling) sit at the lowest priority so they fire cleanly whenever higher capabilities stop blocking them.
- **What its users/authors ran into:** Reference-counted tag blocking requires strict pairing of `Block` / `Unblock` on every deactivation path (notice the `check(!bAlreadyBlocking)` assertions in `CapabilityComponent.as` — a leaked blocker permanently freezes a tag!).

### R2. Epic's Official StateTree Utility Selectors & Debugger Docs — **READ**
- **Links & dates:**
  - *StateTree Selectors Overview*: https://dev.epicgames.com/documentation/unreal-engine/statetree-selectors-overview (UE 5.5 introduction Nov 2024; current docs UE 5.9, read 2026-12-17)
  - *StateTree Debugger Quick Start Guide*: https://dev.epicgames.com/documentation/en-us/unreal-engine/statetree-debugger-quick-start-guide (read 2026-12-17)
  - *Overview of State Tree* & *UE 5.5 Release Notes*: https://dev.epicgames.com/documentation/en-us/unreal-engine/overview-of-state-tree-in-unreal-engine ; https://dev.epicgames.com/documentation/en-us/unreal-engine/unreal-engine-5-5-release-notes
- **Licence:** Proprietary Unreal Engine documentation (**ideas only**).
- **What it solves and how:**
  - **Utility Selectors (correcting assumptions from generic utility AI):**
    - Six selection behaviors: `Try Enter`, `Try Select Children in Order`, `Try Select Children at Random`, `Try Select Children with Highest Utility` (ties broken by list order), `Try Select Children at Random Weighted by Utility` (filters by Enter Conditions first, then samples proportional to score), and `Try Follow Transitions`.
    - **Scoring math uses Fuzzy Logic (`Min` / `Max`), NOT multiplication:** Each Consideration outputs `[0, 1]`. Multiple considerations combine with **`AND` = `Min(a, b)`** and **`OR` = `Max(a, b)`** (with tree indentation controlling operator precedence), then the combined `[0, 1]` score is multiplied by the state's unnormalized `Weight`: `Weight * Max(A, Min(B, C))`.
    - Three built-in consideration primitives: `Float Input Consideration` (normalized `[0, 1]` input range -> response curve), `Enum Input Consideration` (enum-to-score lookup table; missing values score `0`), and `Constant Input Consideration`.
    - UE 5.5 also added **parallel sub-trees**, **event payload structs** (e.g., damage type/amount or noise loudness/location), **property binding functions**, and a dedicated **StateTree Diff Tool** for multi-author review.
  - **StateTree Debugger (design lessons for an agent-debugged text format):**
    - Built on `TraceServices` / Unreal Insights: records Editor, Client, and Dedicated Server instances simultaneously into **deferred trace files** that can be replayed offline frame-by-frame or by jumping to the **previous/next changed frame** — ideal for headless automated tests and AI agents reading text traces!
    - Live test overrides without editing the tree: **Disable individual States or Tasks**, **Force Condition True/False** (simulate rare states like "hit count > 5" deterministically), and **Break on Enter / Break on Exit** on States, Tasks, and Transitions.

### R3. Dave Mark / Mike Lewis Utility AI (IAUS in *Guild Wars 2: Heart of Thorns*) — **READ**
- **Link & date:** Mike Lewis, *Choosing Effective Utility-Based Considerations*, Chapter 13 of *Game AI Pro 3* (CRC Press, 2017; documents the Infinite Axis Utility System built by Dave Mark & Mike Lewis in GDC 2013/2015): http://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter13_Choosing_Effective_Utility-Based_Considerations.pdf
- **Licence:** Copyrighted book chapter freely hosted at `gameaipro.com` (**ideas only**).
- **What it solves and how (concrete production lessons):**
  - **Multiplicative early-out ordering:** Unlike Unreal's `Min`/`Max`, IAUS multiplies `[0, 1]` consideration scores so any `0` disqualifies the action immediately. Order cheap binary switches first (`not_occupied`, `not_immobilized`) and expensive world queries (`line_of_sight` raycast) **last** — this ordering alone made *Heart of Thorns* AI performant.
  - **Never hard-code "universal" switches:** Prepopulate common switches (`not_immobilized`) in templates as data considerations instead of engine hard-codes, because exceptions always arrive (e.g., *Side/Rear Melee Attack* omits `not_immobilized` so rooted mobs can still swing).
  - **Small palette of preset curves:** Permitting arbitrary math curves intimidates authors; almost every shipped curve comes from a small preset palette (monotonic increasing/decreasing, upside-down U for "arm's length", standardized `runtime = 1 - x^6` to prevent infinite evasion loops, standardized `cooldown = x^5` to prevent strobing).
  - **Oscillation (ping-pong) warning:** Commitment bonuses and weights only *shift* where two similar scores cross; the real fix is adding a differentiating consideration (or exposing a slider tool to inspect competing curves).
  - **Proxy variables:** Replace expensive exact physics predictions (e.g., "can I reach the player before invisibility expires given both velocities?") with simple time-constant proxies — players naturally invent narrative reasons for minor edge mismatches.
  - **Charge attacks & crowd fairness:** Charge DSEs check (1) mid-range sweet spot (not point-blank, not out of reach), (2) influence-map ally count near the target so a third mob won't pile onto a player already fighting two, (3) frontal dot-product cone (prevents ugly instant 180° charge snaps), and (4) LOS last.

### R4. Guerrilla Games: Killzone 3 Automatic Jump-Links + Horizon Zero Dawn Traversal — **READ**
- **Links & dates:**
  - Mikko Mononen, *Automatic Annotations in Killzone 3 and Beyond* (Paris Game/AI Conference, 2011-06-24): https://www.guerrilla-games.com/read/automatic-annotations-in-killzone-3-and-beyond (all 45 raster slides of `PGAIC11.pptx` extracted and read visually).
  - Paul van Grinsven, *Player Traversal Mechanics in the Vast World of Horizon: Zero Dawn* (GDC 2017, 2017-03-02): https://www.guerrilla-games.com/read/player-traversal-mechanics-in-the-vast-world-of-horizon-zero-dawn (full 87-slide `.pptx` + speaker notes read).
  - *(Note: Guerrilla's two aerial/aquatic decks — HZD 2017 & HFW 2024 — are covered in detail under Q11.2 above.)*
- **Licence:** Proprietary studio presentations (**ideas only**).
- **What Killzone 3 solves for voxel jump-links / vaults / drops (directly applicable to Q5):**
  - Starts from the **border edges of walkable voxel space** (from Recast).
  - Defines each traversal animation (vault over, leap across, jump down, climb up) as a geometric **annotation template**: takeoff point `P_start`, landing point `P_end`, and a **swept 3D collision envelope `E_col`**.
  - Samples candidate slices along the walkable border (`N` slices laterally across the edge, `M` depth): rejects any slice whose collision envelope intersects geometry (even a small prop on top of a wall!) or lacks walkable ground at `P_start`/`P_end`, then **merges contiguous valid slices wider than the agent's body into area-to-area navigation strips** (`u`-parameterized bands, never brittle single-point links).
  - **Deformable animations (slides 42–44):** Separates **projected height above the chord `P_start -> P_end`** from endpoint positions so one clip adapts to uneven takeoff/landing heights, and splits around a **hand-contact midpoint `P_mid`** so hands stay locked to the ledge lip while feet warp to real terrain.
- **What Horizon Zero Dawn GDC 2017 solves for uneven terrain, vaulting, and animation warping:**
  - **Smoothed ground slope over bumpy terrain (slides 26–27):** Ignores high-frequency step noise by taking **4 downward probes around the body** (front/back/left/right), rejecting extreme outliers, crossing `(right - left) x (front - back)` to form a contact plane, and smoothing its normal over time. (Directly relevant to Q1: stops a boss's pitch/roll and IK body tilt from jittering wildly on 1-block Minecraft stairs!)
  - **Animation warping rules (slides 41–54):** Spreads extra displacement proportionally to each frame's remaining root displacement **only inside "feet-off-ground" event windows** (preventing foot sliding), allows **any bone** (e.g., a hand grabbing a 3-block ledge) to drive the target offset, supports **user-defined arrival events** (leaving landing recovery unwarped), and **scales playback speed** (`0.5x` when stretched `2x`, clamped per clip) so warped leaps/vaults don't look sped-up!
  - **Postmortem warning (notesSlides 82–83):** Animation networks became unmaintainable because both programmers and animators put decision logic inside them — Guerrilla's takeaway was **moving decision logic out of animation graphs into code/behavior**, and noting that lacking visualization/editor tools caused level designers to neglect traversal setups.
  - *(Also from HFW 2024 notesSlides 37–41: **Combat Warping** tracks a moving target during `Update Target` frames and distributes corrective translation over `Displacement` frames without ground contact, clamped so attacks don't visually teleport, with trigger volumes sized to the clamped warp range!)*

### R5. Hytale Official NPC Technical Rundown (Official Blog, NOT mirror) — **READ**
- **Links & dates:**
  - *NPC Technical Rundown* (by Joe, 2026-02-11): https://hytale.com/news/2026/2/npc-technical-rundown
  - *An Introduction to Building NPC Behaviors* (2019-04-04): https://hytale.com/news/2019/4/an-introduction-to-building-npc-behaviors
- **Licence:** Proprietary game dev blog (**ideas only**).
- **What it solves and what Hytale's own engineers ran into (crucial block-world reality check):**
  - **Instruction lists:** Every node in their JSON tree uses **fallback-selector semantics only** (sensor + actions/motions or nested instruction list; first match runs and stops unless flags override), backed by 150+ Java primitives. Simpler to read than general Behavior Trees.
  - **Combat Action Evaluator (utility layer):** Weighted combat conditions make multi-attack bosses far less verbose than pure trees, **but** Hytale explicitly warns of *"a steeper learning curve and NPCs might not always act the way you expect! It's also not as performant."*
  - **Painful raw-JSON debugging without tooling:** *"most NPC configuration is done directly in JSON files using text editors. It's workable, but painful, and though we provide a variety of avenues for debugging NPCs when they don't work as expected, none of them are intuitive and most require reading through pages upon pages of detailed log files."*
  - **Dynamic block-world pathfinding & gap-jumping cost:** *"We keep the pathfinder off as much as we can otherwise performance is likely to tank!"* And on why cave raptors don't leap gaps: *"We can't pre-populate the world with 'jump points' because the world could change at any time and each block of additional distance an NPC can jump over a gap is a large additional cost for every search."* — directly validating why gap leaps and ledge climbs should be **local/situational edges or reactive traversal checks** rather than expanding full multi-block jump fanouts at every A\* node!
  - **Debug visualizations that actually caught bugs:** Added `/npc debug set <flag>` (or `Debug` property in the Role JSON): `VisAiming`, `VisMarkedTargets`, `VisSensorRanges` (height-bounded spheres/cones), `VisLeashPosition`, and `VisFlock`.

### R6. Monster Hunter / Shadow of the Colossus / Dragon's Dogma / Assassin's Creed — **PARTIALLY READ**
- **Capcom Open Conference Professional RE:2023 Session 01 (*Navigation AI: Overview, and Practical Examples*, Jun Tsukahara & Yuuki Ooi, 2023-10-26) — READ:**
  - **Link:** https://www.capcom-games.com/coc/2023/en/session/01/ (returned `200 OK` on initial fetch with full Q&A; a second automated fetch for slide links returned `403`, not retried).
  - **Licence:** Proprietary Capcom presentation (**ideas only**).
  - **What it solves for multi-size creatures (*Monster Hunter Rise*):** Explains why Capcom builds neither one universal navmesh nor one per monster: *"in the Monster Hunter series, characters of different sizes appear on stage at the same time... The disadvantage is that it is not realistic to provide individual AIMaps for all characters, since memory usage will increase. Therefore, it is preferable to group the AIMaps by size to some extent."* Shrine Ruins uses **5,000–20,000 nodes (2–8 MB)** per map depending on whether it targets large monsters vs. small Palicos (which match player walkable terrain). Dynamic obstacles (`AIMapEffector`) can update multiple size-grouped AIMaps simultaneously.
- **Shadow of the Colossus, Dragon's Dogma, Assassin's Creed — NO PRIMARY LARGE-BODY AI NAVIGATION SOURCE FOUND:**
  - Public GDC/press breakdowns of *Shadow of the Colossus* and *Dragon's Dogma* focus on **player-climbing-monster** local-space skeletal collision and stamina, not monster terrain navigation. *Assassin's Creed* GDC animation/parkour talks (e.g., *AC III* postmortem on `gamedeveloper.com`) cover human-sized player parkour/IK rather than giant AI creatures. A 4Gamer *Monster Hunter: World* technical URL returned HTTP `404`.

### R7. Confirmed Refused Sites (not bypassed per rules)
- **Reddit (`reddit.com`):** Built-in `browser` subagent blocked in headless mode (`conversation is not open in any Hub window`); direct HTTP GET returned `403`.
- **CurseForge (`curseforge.com`):** Direct HTTP GET returned `403`.
- **Ludeon Studios Forums (`ludeon.com/forums/`):** Direct HTTP GET returned `403`.
- **Nexus Mods (`nexusmods.com`):** Known `403` from repository rules (not probed).
- **Elder Scrolls Online Forums (`forums.elderscrollsonline.com`) & TechRxiv (`techrxiv.org`):** Returned `403` Cloudflare JS/cookie challenges on single GET; stopped immediately.

---

## What could not be answered and where we looked

1. **Direct Reddit comment threads, upvote counts, and disagreement tallies across all targeted subreddits** (`r/feedthebeast`, `r/Minecraft`, `r/allthemods`, `r/fabricmc`, `r/Forge`, `r/ModdedMinecraft`, `r/admincraft`, `r/minecraftdevs`, `r/gamedev`, `r/gameai`, `r/unrealengine`, `r/Unity3D`, `r/godot`, `r/VoxelGameDev`, `r/Eldenring`, `r/darksouls`, `r/MonsterHunter`, `r/VintageStory`, `r/valheim`, `r/7daystodie`, `r/Minetest`):
   - *Where we looked:* First invoked the `browser` subagent, which errored immediately (`conversation is not open in any Hub window`). Tested one direct HTTP GET to a public Reddit `.json` URL (`403`). Ran ~20 targeted `search_web` queries across those subreddits and resolved canonical `reddit.com` links without hitting Reddit directly.
   - *Gap remaining:* Search summaries show general themes (marked **SAW**), not per-comment counts, edge-case replies, or minority counter-arguments inside Reddit comment trees. If deep Reddit comment forensics are still wanted for Q1/Q2/Q3, a human-opened Hub browser window (or exporting specific threads) is required.
2. **A shipped Minecraft server-side mod/plugin that performs straight-line diagonal/any-angle smoothing *across* 1-block slopes for >=2-block-wide mobs (Q1):**
   - *Where we looked:* Read source code of `LilRicefield/saints-dragons`, `AtlasEngineCa/Pathfinding`, `XiaoBiniaoX/CNPC-npcpathfinding` (found via Chinese `mcmod.cn`), `lender544/new1.20.1` (Cataclysm), `Jerotes/JerotesWarehouse`, `bsommerfeld/pathetic`, and searched GitHub, SpigotMC, `mcmod.cn`, and web results for wide-entity slope string-pulling.
   - *Gap remaining:* Every inspected implementation aborts straight shortcuts when `|dy| > epsilon`. Either no open-source Minecraft mod has shipped continuous swept-AABB shortcuts across 1-block risers, or one exists only in closed-source/unpublished code. (Designing this requires stepping the swept-AABB along the 2D chord with per-step vertical lift-and-settle up to `maxStepHeight`, similar to extending `WalkMovementExecutor.steppedOverObstruction` along a Bresenham/DDA chord — unshipped in MC so far.)
3. **A shipped Minecraft creature (mob, not player) that algorithmically mantles 2–3 block ledges (Q5):**
   - *Where we looked:* GitHub (`mc-parkour`, `Foothold-Core`, Baritone, Saint's Dragons, AtlasEngineCa, CNPC, Wall-Jump/Smart Moving/Better Combat ecosystems), `mcmod.cn`, and GDC talks.
   - *Gap remaining:* Minecraft creature climbing stops at 1-block step-up, continuous spider wall-crawling, or blind ballistic leaps. The primary working blueprints found are outside Minecraft: Valve's *Left 4 Dead* 6-step hull-trace ledge climb (Mike Booth GDC 2009, **READ**) and Guerrilla's *Killzone 3* swept collision-envelope border slices + deformable hand-contact clips (Mikko Mononen 2011, **READ**).
4. **Closed-source & 403-gated discussions:**
   - CurseForge comment sections (`403`), Ludeon RimWorld AI forum threads (`403`), ESO world-boss reset forum threads (`403`), TechRxiv LLM-behavior paper (`403`), and paywalled GDC Vault videos (Dave Mark GDC 2013/2015 videos — covered via Mike Lewis's primary *Game AI Pro 3* Ch. 13 PDF instead).
   - Primary technical talks on how *Shadow of the Colossus*, *Dragon's Dogma*, or *Assassin's Creed* navigate giant AI bodies (public developer material covers player-climbing-monster or human-scale parkour, not giant AI locomotion; Capcom RE:2023 covered *Monster Hunter Rise* size-grouped navmeshes).
   - Independent real-world server spark profiles specifically measuring Cataclysm / Mowzie's Mobs / Alex's Caves boss fights in isolation (we obtained real spark/benchmark numbers for PathWeaver, Pathetic, Fowl Play, Vampirism, Nyf's Spiders, and MythicMobs, plus Saint's Dragons' built-in profiler, but no standalone public spark dump isolating a single Cataclysm boss fight).
