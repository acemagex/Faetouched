# Data-driven mods, libraries and functionality systems (Gemini Neon XHigh, phase 2, 2026-11-30)

The unedited reply of the `node tools/agy.js creative writer` run of 2026-11-30 on the phase 2 brief (data-driven mods, libraries and functionality systems only). A research note, not a decision.

## Work

### 1. Thesis

Faetouched should own **one modular, data-driven engine jar (`faetouched_engine`)** whose sole job is providing reusable gameplay mechanisms, reactive runtimes, rendering/inspection surfaces, and version-pinned mod bridges that KubeJS, datapacks, and Multiblocked2 cannot express on Minecraft 1.21.1 / NeoForge 21.1.265. Every domain rule, recipe, item, block, quest, encounter, and aesthetic stays in reloadable pack data, KubeJS scripts, and MBD2 specs, while third-party bugfixes remain isolated in `faetouched_fixes` under Decision 0017. The pack should **never** own a custom power/logistics network, multiblock engine, mob-AI framework, quest/staging system, generic RPG stat/leveling tree, or rigid single-purpose content jars: Create 6.0.10, Multiblocked2, EntityJS, FTB Quests, AStages, Easy NPC, and Apothic Attributes already pay the maintenance tax for those layers.

---

### 2. Critique of Phase 1's Section 7s

#### What Both Got Right
- **Exact diagnosis of the script ceiling.** Both grounded their case in `2026-11-29-textile-feasibility.md`: KubeJS 7 cannot register typed `DataComponentType`s (`custom_data` integer/byte mismatches break stacking), Create 6.0.10 processing steps cannot compute output components from inputs, EMI `Comparison` and custom categories need a Java `EmiPlugin`, and KubeJS block entities lack custom `BlockEntityRenderer`s, per-layer `VoxelShape`s, and client `animateTick`.
- **Clean boundary with `faetouched_fixes`.** Both kept third-party compat patches separate from gameplay infrastructure so `fixes/` retains its strict fail-loudly version contract.
- **Pillar 5 discipline.** Both treated automatic EMI and Jade generation from the same data files that drive runtime behavior as a first-class library responsibility, not an afterthought.

#### Where Gemini's Section 7 (`faetouched_core`) Was Wrong or Shallow
- **Hardcoded content disguised as a library.** Primitives 1 and 5 bake Faetouched-specific domain concepts (`AssemblyComponent`, `WearChannel`, `Charter`, `Wood Families`, `threshold_required: "over_flowing_water_at_twilight"`) directly into Java instead of exposing target-agnostic primitives.
- **Hand-waved Create propagation.** It promised "guarded mixins into Create's `RecipeApplier`, basins, and sequenced assembly" without checking a single Create 6.0.10 class, missing the other five `ProcessingRecipe.rollResults` callers (`SawBlockEntity`, `CrushingWheelControllerBlockEntity`, `MillstoneBlockEntity`, `FillingBySpout`, `GenericItemEmptying`, `ManualApplicationRecipe`) and ignoring Create's logistics filters entirely.
- **Ticking-block lag trap.** Primitive 3 (`LayeredProcessBlock`) relies on ticking block entities with no unloaded-chunk catch-up story, violating Pillar 2 at factory scale and breaking multiplayer expectations when chunks unload.
- **Experience mods were content pitches, not mechanisms.** Its eight Part 2 mods (*Fae Calendar*, *Court Commissions*, *Field Notebook*, *Hearth-Warmth*, etc.) were bespoke one-feature mods rather than general data-driven engines.
- **Zero verification or reload/test architecture.** Almost every critical NeoForge and third-party API was left unverified, and it claimed `/reload` freedom without accounting for frozen registries, client payload sync, or headless testing.

#### Where Fable's Section 7 (`Warp`) Was Wrong or Shallow
- **Genuine strengths first:** Fable separated mechanism from content cleanly (zero registered content in *Warp*), actually disassembled NeoForge/mod bytecode (catching `ItemStack.hurtAndBreak`'s durability requirement, Better Combat's `WeaponAttributesIdComponent`, and Dynamic Trees' `BranchDestructionData`), and introduced the right simulation primitive for Pillar 2 (chunk-attached elapsed-time catch-up).
- **Fatal scaling flaw in `Carry` (Static Template Expansion).** Generating one strict-match static recipe per quale combination collapses under its own math: 15 metal stock states (3 purities × 5 origins), 9–27 textile states, and 18–108 wood states across Create steps produce thousands to tens of thousands of duplicate recipes in `RecipeManager`, inflating world-load time, client sync packets, Polymorph resolution, and Create belt/basin scans. Worse, its "one carried input per Create step" rule bans Create from running any two-input quality recipe (alloying, warp+weft assembly, graded spout filling), pushing core processing off Pillar 3's shared backbone. And Fable never verified whether EMI can cleanly collapse generated variants while preserving `[+]` recipe-fill and craft trees.
- **Unrenderable chunk-attached `Processes`.** Moving all process state to chunk `AttachmentType`s solves TPS and catch-up, but omits how blocks draw 16 individual silkworms, dynamic 1–8 layer shapes, colour-shifting vessels, or 3D worktables without a unified presentation/sync layer.
- **Wrong predicate mechanism (`LootItemConditionType`).** Vanilla loot conditions require `ServerLevel` + strict `LootContextParamSet`s, are server-only, and are opaque boolean trees—they cannot tell Jade *why* a block stalled ("cold iron 3 blocks north; needs 1 more open side") or auto-render readable condition badges in EMI.
- **Experience mods were still content designs.** *Dispatches*, *Lleu's Death*, *The Teind*, *Guest-right*, *The Knockers*, *Bells*, and *The Almanac* are memorable features, not reusable engines; the same three underlying engines (periodic ledger, spatial fields, sensory probes) were re-invented across ten separate proposals.

#### What Neither Phase 1 Document Saw (Verified Against Installed Jars)
1. **Create 6.0.10 already has a public `ItemAttributeType` registry** (`CreateBuiltInRegistries` / `com/simibubi/create/content/logistics/item/filter/attribute/ItemAttributeType` **[checked: Create 6.0.10 jar]**). Registering custom attribute types lets Brass Funnels, Smart Chutes, Attribute Filters, and Stock Keepers sort by qualia, wear state, binding state, or lot natively—zero mixins.
2. **EMI 1.1.24 already ships `EmiRecipeDecorator`** (`dev/emi/emi/api/recipe/EmiRecipeDecorator` **[checked: EMI 1.1.24 jar]**). Instead of hiding and rebuilding fake recipes, one decorator attaches qualia-carry and world-condition badges straight onto native Create, MBD2, and vanilla recipe cards.
3. **Jade 15.10.6 exposes `JadeRayTraceCallback` and `JadeBeforeTooltipCollectCallback`** (**[checked: Jade 15.10.6 jar]**). Any illusion/glamour system that ignores Jade is instantly spoiled by looking at the target; this hook makes disguises HUD-honest.
4. **Sodium 0.8.14 natively implements NeoForge's `AddSectionGeometryEvent`** (`NeoForgeLevelRenderHooks` **[checked: nested mod jar in Sodium 0.8.14-beta.3]**), and **Tooltip Overhaul 2.1.1 already has data-driven NBT-conditional frames** (`FrameConditions$NbtRule`, `custom_frames.json` **[checked: Tooltip Overhaul jar]**).
5. **Dynamic Trees 1.7.2 and AgriCraft 4.0.30 both expose pluggable season/condition APIs** (`SeasonProvider` **[checked: DT jar]**; `AgriGrowthConditionRegistry` and `SeasonLogic` **[checked: AgriCraft jar]**), **FTB Teams 2101.1.12 exposes `TeamCollectPropertiesEvent`** (**[checked: FTB Teams jar]**), **Create: Numismatics 1.1.0 exposes `GlobalBankManager` / `BankAccount`** (**[checked: Numismatics jar]**), and **Reliable Recipes 3.9.0 is already installed with `RepairItemRecipeMixin` and `AnvilMenuMixin`** (**[checked: Reliable Recipes jar]**).
6. **Neither noticed three huge cross-mode engines missing from the suite:** (a) a **lazy event-invalidated Spatial Room & Field-Aura Engine** (unifying comfort, wards, acoustics, roofs, thresholds, and iron shadow), (b) a **Perceptual/Lens & Diegetic Probe layer** (unifying disguises, engineering telemetry, Sound Physics acoustics, and audio/visual accessibility), and (c) a **Spatial Encounter & Objective Director** (directly serving `now.md`'s Claim Raids, ZBB terrain safety, ritual defenses, and noble visits).

---

### 3. The Catalogue of Functionality Systems

Eleven distinct, orthogonal mechanisms. **Six of the eleven (Systems 3, 6, 7, 9, 10, 11) appear as functionality systems in neither Phase 1 Section 7**; the other five are re-architected around verified 1.21.1 hooks. All schema sketches use `<placeholder>` names and no real pack IDs.

*(Verification key: **[checked: jar]** = verified directly in the installed jar in this run via `tools/jar.js`; **[checked: repo]** = verified in bytecode/source by cited pack records; **[unverified]** = not disassembled in this run, always paired with a fallback.)*

---

#### System 1: Qualia, Formulaic Carry & Logistics-Filter Engine (`QualiaCore`)
*Re-architected from Phase 1 Qualia + Carry; core spine.*

- **Capability:** Stores canonical, data-defined typed properties on any stack, computes deterministic input-to-output property transforms across Create, MBD2, and vanilla recipes without recipe multiplication, and exposes those properties natively to Create filters and EMI.
- **Player experience:** Materials remember how they were processed through ordinary Create lines and sort cleanly through Brass Funnels and Attribute Filters without choking storage or cluttering EMI with duplicate recipes.
- **Modes reached:** Automation, Craft/Processing, Logistics, Trade & Economy. **Second audience (builder):** Absent by default on decorative/building items so stacks never fragment; visual finishes (patina, figure, dye tint) ride harmlessly without automation gates.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Metal purity/origin/temper, textile grade/quality/grain, and wood seasoning/cut carrying through Create washing, mixing, pressing, and sequenced assembly—including two-input alloying and warp+weft weaving.
  2. *(Points 1–6)* Alchemical preparations carrying principle/potency/clarity axes on a handful of bottle items instead of hundreds of potion IDs.
  3. *(None of 1–6)* **Graded Factory Fillers & Culinary Terroir:** factory filler blocks carry fabrication qualia that scale MBD2 module efficiency without adding tier-block IDs; cooked foods carry ingredient terroir/freshness integrated with `Spice of Life Onion`; mail parcels carry sorting priority tags for Create frogports.
- **Authoring surface:**
  ```json
  {
    "rule_id": "<formula_quench_alloy>",
    "target_recipe_ids": ["<press_or_mix_recipe>"],
    "input_guards": [
      { "slot": 0, "qualia": { "<purity>": { "min": 2 } } }
    ],
    "transforms": [
      { "axis": "<purity>", "op": "min_of_inputs" },
      { "axis": "<origin>", "op": "dilute_or_dominant", "dominant": "<cold_origin>", "mixed": "<salvage>" },
      { "axis": "<temper>", "op": "set", "value": "<annealed>" }
    ],
    "on_guard_fail": { "replace_output": "<cracked_scrap>", "emit_event": "<quench_crack>" }
  }
  ```
  - **KubeJS sees:** `Engine.qualia(stack)` (read/write canonical map), `Engine.qualiaIngredient(tagOrItem, predicate)`, `Engine.registerTransformOp(id, fn)` for bespoke formulas, and recipe-builder helpers.
  - **Stays in Java:** One canonical `DataComponentType<QualiaMap>` (sorted keys, stripped defaults, canonical integer/enum widths), `ICustomIngredient` for qualia range/tag matching, Create/vanilla formula transform execution, `ItemAttributeType` registration, `EmiRecipeDecorator`, and custom `ClientTooltipComponent`.
- **What exists already & why it falls short:** KubeJS `custom_data` is untyped (int vs byte breaks stacking **[checked: repo `textile-feasibility.md` K4]**); Create `ProcessingRecipe` outputs carry only static patches and drop input data (`C3/C4` **[checked: repo]**); `dg_js` `modifyResult` hooks `assemble()` which Create machines never call (**[checked: repo `kubejs-hooks.md`]**); Tooltip Overhaul's `FrameConditions$NbtRule` (**[checked: jar]**) handles decorative frames only, not structured pip renderers or Create filters.
- **1.21.1 NeoForge mechanisms:**
  - `DataComponentType` with `Codec` + `StreamCodec` (**[checked: repo]**).
  - `DataPackRegistryEvent.NewRegistry` for axis/formula definitions (**[checked: repo `fable.md`]**; reload-sync behavior **[unverified]** — fallback: `SimpleJsonResourceReloadListener` + `OnDatapackSyncEvent` custom payload).
  - NeoForge `ICustomIngredient` (**[unverified: exact 21.1.265 registration method]** — fallback: compile-check in ModDevGradle, or vanilla ingredient + recipe-time guard).
  - Create `ItemAttributeType` in `CreateBuiltInRegistries` (**[checked: jar]**; exact registration codec **[unverified]** — fallback: custom filter item if registry is frozen).
  - **Version-pinned MixinExtras bridge** on Create 6.0.10's `RecipeApplier.applyRecipeOn` and the `ProcessingRecipe.rollResults` call sites (`BasinRecipe`, `SawBlockEntity`, `CrushingWheelControllerBlockEntity`, `MillstoneBlockEntity`, `FillingBySpout`, `GenericItemEmptying`, `ManualApplicationRecipe`, plus `SequencedAssemblyRecipe` **[call sites checked: Create 6.0.10 jar; exact parameter descriptors unverified]**). *Fallback:* thread-local input capture scoped around each caller; if a specific Create machine resists hooking, fall back to static template expansion via `pack-data.js` for that single recipe type only.
  - `EmiPlugin` + `Comparison` + `EmiRecipeDecorator` (**[checked: EMI 1.1.24 jar]**; exact `decorateRecipe` signature **[unverified]** — fallback: custom wrapper category).
- **Scale, unloaded chunks, multiplayer, save/reload:** $O(\text{axes})$ per craft (~4–6 entries in an immutable sorted array; negligible allocation). Zero tick cost. Canonical equality means Create vaults, belts, and Sophisticated Backpacks merge stacks identically on server and client. `Codec`-backed component survives save/reload cleanly; axis renames require a small `DataFixer`/alias table in the axis registry.
- **Player discovery (EMI & Jade):** `EmiRecipeDecorator` stamps concise transform icons ("Carries Purity ↓", "Sets Temper") straight onto existing Create, MBD2, and vanilla recipe cards—one recipe per process, zero clutter. Hovering a stack shows compact pips via `ClientTooltipComponent` (complemented by Tooltip Overhaul custom frames for high-grade/special items). Jade shows block-stored qualia automatically on placed/processing blocks.
- **Testing without opening the game:** JUnit 5 tests for canonical map equality, serialization round-trips, dilution/transform algebra, and guard failures. Headless server (`tools/headless-test.js --extra-mod ... --flat --commands ...`) spawns a Create press/fan/basin rig via `/fttest`, runs items with distinct qualia through it, and asserts exact output components and stack merging.
- **Cost, riskiest unknown, update fragility:** **2–3 weeks.** *Riskiest unknown:* passing real input stacks cleanly through Create's `BasinRecipe` (multi-item + fluid) and `SequencedAssemblyRecipe` transitions without breaking Create's batch/parallel processing. *Update fragility:* Create updates may shift `rollResults` callers (mitigated by `FixGate` exact-version pinning); Minecraft component codec refactors affect only `QualiaMap`.

---

#### System 2: Hybrid World-Process, Layered-Surface & Physical Worktable Engine (`SurfaceWorks`)
*Re-architected from Phase 1 Layered Block + Chunk Catch-Up + Trestle.*

- **Capability:** Decouples world-process simulation (chunk-attached, elapsed-time catch-up state machines) from physical presentation (a generic JSON-driven layered/multi-slot 3D block family with dynamic `VoxelShape`, tool-verb interactions, and client `animateTick`).
- **Player experience:** Materials pile up in physical 1–8 layer stacks, silkworms crawl individually on frames, timber dries in sheds while you are away, and tools/vessels are worked directly on 3D benches in the world with zero menu screens.
- **Modes reached:** Craft/Processing, Building & Interior Design, Automation, Exploration. **Second audience (builder):** Supplies tactile, animated domestic surfaces (hearth shelves, flower presses, apothecary displays, curing racks, dyed cloth stacks) that work purely by hand.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Layered fibre piles (shears-only harvest), 16-slot moon-moth bamboo frames, 8-layer lumber seasoning stacks, evaporation crystal pans, and colour-shifting alchemical vessels.
  2. *(Points 1–6)* 3D physical worktables (equipment fitting trestle, armourer's diagnostic bench, threshold ritual lectern) supporting in-world part placement, quarter-turn orientation, and tool strikes.
  3. *(None of 1–6)* **Builder's Interactive Hearth & Domestic Surfaces:** drying/mending shelves by fireplaces, cheese/herb curing racks, bouquet/curio display tables, and decorative weathered planters whose visual state evolves over real days.
- **Authoring surface:**
  ```json
  {
    "surface_id": "<seasoning_stack>",
    "geometry": { "kind": "layers", "max_layers": 8, "step_pixels": 2, "solid_collision": true },
    "simulation": {
      "catch_up": true,
      "poll_interval_ticks": 100,
      "states": {
        "green":    { "duration_ticks": 144000, "condition": "<roofed_two_open_sides>", "on_fail": "check_or_mould", "next": "seasoned" },
        "seasoned": { "terminal": true, "transform": { "set": { "<moisture>": "seasoned" } } }
      }
    },
    "interactions": [
      { "verb": "insert", "item_tag": "<green_board>", "adds_layers": 1, "match_qualia": true },
      { "verb": "harvest", "tool_tag": "<specialty_cutter>", "drops_layers": "all" }
    ],
    "render": { "mode": "layered_tinted", "client_particles": "<gentle_mist_when_steamed>" }
  }
  ```
  - **KubeJS sees:** `Engine.startProcess(level, pos, id, data)`, `Engine.surfaceSlots(level, pos)`, `SurfaceEvents.stateChanged(id, e => ...)`, `SurfaceEvents.interacted(id, e => ...)` (including Create Deployer fake-player support).
  - **Stays in Java:** Sparse `LevelChunk` `AttachmentType<ChunkProcessStore>` (position -> process record + `lastSettledGameTime`), staggered global tick budgeter (capped updates/tick, mirroring `faetouched_gases.js`), generic `LayeredSurfaceBlock` (dynamic `VoxelShape` per layer/slot, `animateTick`, `IItemHandler` capability for direct machine-to-machine handoff), lightweight non-ticking `SurfaceBlockEntity` (sync + JSON-driven `BlockEntityRenderer`), and EMI world-interaction card generator.
- **What exists already & why it falls short:** KubeJS blocks lack per-layer collision shapes, client `animateTick`, and custom `BlockEntityRenderer`s (`K1/K5/K6` **[checked: repo `textile-feasibility.md`]**); KubeJS `blockEntityTick` ticks every placed block continuously and stalls completely when chunks unload; MBD2 excels at large powered machines, not hundreds of passive drying stacks, shelves, or 16-slot organic frames.
- **1.21.1 NeoForge mechanisms:**
  - `AttachmentType` on `LevelChunk` with `Codec` (**[checked: repo `fable.md`]**).
  - `Block.getShape` / `getCollisionShape` per state, `Block.animateTick` (standard vanilla overrides **[unverified: exact signature]** — compile-checked in ModDevGradle).
  - `BlockEntityRenderer` (`EntityRenderersEvent.RegisterRenderers` **[unverified]** — fallback: baked blockstate multipart models where 3D sub-items aren't needed, like Textiles' aggregated frames).
  - `RegisterCapabilitiesEvent` exposing `Capabilities.ItemHandler.BLOCK` so Create funnels/hoppers/MBD2 auto-IO interact directly (**[unverified]** — fallback: `BlockEvents.rightClicked` + deployer handling).
  - `ServerLevel` chunk-load catch-up (`ChunkEvent.Load` **[unverified]** — fallback: lazy settle on first read/interaction/random tick).
- **Scale, unloaded chunks, multiplayer, save/reload:** Idle or deterministic-timer surfaces cost **0 ticks/sec** (they settle from `level.getGameTime() - lastSettledGameTime` on chunk load or inspection). Condition-dependent surfaces poll in offset-staggered buckets (every 40–200 ticks, globally capped per server tick). Non-ticking `BlockEntity`s stay off `Level.tickBlockEntities` completely. Sync packets send only on state/slot delta to tracking players (`ChunkWatchEvent`). Chunk attachments persist natively in region NBT.
- **Player discovery (EMI & Jade):** Auto-generates `EmiWorldInteractionRecipe` cards (**[checked: EMI 1.1.24 jar]**) showing input stack + tool/surface + condition badges + result (and failure outcomes). Jade (`IServerDataProvider` **[checked: Jade jar]**) triggers lazy catch-up on look and displays exact state, remaining time, slot contents, and next valid tool action.
- **Testing without opening the game:** JUnit 5 tests for catch-up arithmetic across arbitrary time jumps, rain/condition interrupts, and machine-to-layer overflow stalling. Headless `/fttest` places a surface, advances world time across chunk unload/reload, verifies settled state, and simulates shears vs bare-hand break drops.
- **Cost, riskiest unknown, update fragility:** **3–4 weeks.** *Riskiest unknown:* Iris shader + Sodium compatibility and frame cost when a player builds 50+ 3D-rendered surfaces (e.g., 16-worm frames) in one room (mitigate with LOD distance cutoff + baked model fallback when far away). *Update fragility:* Low—relies almost entirely on vanilla/NeoForge block, chunk-attachment, and BER APIs.

---

#### System 3: Spatial Enclosure, Field-Aura & Introspectable Condition Engine (`SpatialFields`)
*NEW — absent from both Phase 1 Section 7s.*

- **Capability:** Maintains an event-invalidated 3D room/threshold topology cache and a chunk-section spatial aura index, wrapped in an introspectable JSON condition AST that answers both pass/fail and human-readable reasons why.
- **Player experience:** Architecture becomes real gameplay—roofs, open walls, bridges, doorways, hearth rooms, wool-lined studios, and cold-iron separation zones work reliably without lag, and Jade tells you plainly what is missing or interfering.
- **Modes reached:** Building & Architecture, Automation (factory zoning!), Exploration, Defense/Claiming, Agriculture. **Second audience (builder):** Elevates pure architectural building (cozy enclosed rooms, windows, rugs, hearths, paintings, wood finishes) into a tangible buff/hospitality/acoustic asset for the whole server without touching a single machine.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Threshold checks (bridge over running water, doorway between indoor/outdoor) for Enchanting rites; roofed + open-side checks for Carpenter drying sheds; Cold-Iron Shadow aura separating hard-metal machinery from delicate fae/alchemical lines.
  2. *(None of 1–6)* **Hearth Comfort, Guest-Right Halls & Generalized Claim Wards:** lazy room evaluation scores the fiance's cottages for Comfort buffs, drying soaked linings, and welcoming NPC guests; B-064's spawn-blocking Ward becomes a data-driven `ward_exclusion` field with tiered permissions.
  3. *(None of 1–6)* **AgriCraft Sub-Soil Gas/Field Conditions & Workshop Acoustics:** plugs directly into `AgriGrowthConditionRegistry` (**[checked: AgriCraft jar]**) so crops check gases or magic fields beneath soil with clear magnifying-glass text; caches wool wall absorption + Create `KineticNetwork` noise per room.
- **Authoring surface:**
  ```json
  {
    "condition_id": "<covered_clean_shed>",
    "all_of": [
      { "type": "topology", "roofed": true, "open_horizontal_sides_min": 2, "max_volume": 512 },
      { "type": "field_absent", "field": "<cold_iron_shadow>", "threshold": 0.1 },
      { "type": "gas_relative", "offset": [0, -1, 0], "gas_tag": "<cooling_gas>", "min_layers": 2 }
    ]
  }
  ```
  - **KubeJS sees:** `Engine.testCondition(level, pos, id)` returning `{ passed, reasons: [...] }`, `Engine.sampleField(level, pos, fieldId)`, `Engine.roomAt(level, pos)` (`enclosed`, `volume`, `scoreByTag`, `isThreshold`), `Engine.registerFieldEmitter(blockOrTag, spec)`, `Engine.addTransientField(level, pos, spec)`.
  - **Stays in Java:** Bounded flood-fill room/threshold solver cached per `SectionPos` (dirty-flagged only on block place/break/chunk load—zero per-tick scanning), sparse chunk-section `FieldIndex` (`AttachmentType` on `LevelChunk` + transient runtime layer), introspectable `ConditionNode` AST (`Codec`-dispatched), `AgriGrowthConditionRegistry` bridge, Jade/EMI diagnostic formatter, and gas-block reader (reads `faetouched:*_cloud` `layers` property directly).
- **What exists already & why it falls short:** Vanilla `LootItemCondition`s are opaque server-only booleans requiring strict `LootContext` params and cannot explain failure; Lithostitched's `in_structure` only checks worldgen structures; Create Heat JS only inspects the single block beneath a basin (**[checked: repo `kubejs-hooks.md`]**); AgriCraft's `block_conditions` prints a cryptic riddle and skips at high crop strength (**[checked: repo `gas-mod.md`]**).
- **1.21.1 NeoForge mechanisms:**
  - `AttachmentType` on `LevelChunk` for persistent block-emitter field indices (**[checked: repo `fable.md`]**).
  - Block-change invalidation via NeoForge `BlockEvent.EntityPlaceEvent`/`BreakEvent` + lazy section version counter (`LevelChunkSection` dirtiness or `onNeighborChange` **[unverified: catching non-player edits like pistons/drills/Create contraptions]** — *fallback:* lightweight version stamp check or bounded TTL re-validation every 100–200 ticks on queried rooms only, never unqueried chunks).
  - `AgriGrowthConditionRegistry.getInstance().add(...)` (**[checked: AgriCraft 4.0.30 jar & repo `gas-mod.md`]**).
  - `Create` `EncasedFanBlockEntity.airCurrent` read (**[checked: repo `textile-feasibility.md` C6]**) for fan-current condition nodes.
  - `EmiRecipeDecorator` + Jade `IServerDataProvider` (**[checked: EMI & Jade jars]**).
- **Scale, unloaded chunks, multiplayer, save/reload:** Flood-fill is hard-capped (e.g., 512–1024 blocks) and runs *only* on cache miss after a block edit inside that room's bounding box; subsequent queries are $O(1)$ hash lookups. Field sampling checks only the active emitters registered in the 3×3×3 chunk-section neighbourhood ($O(k)$, typically $k < 5$). Unloaded chunks stay completely inert; persistent emitters reconstruct their section index on chunk load. Multiplayer clients receive only compact diagnostic strings via Jade/probe packets.
- **Player discovery (EMI & Jade):** Every condition node implements `describeRequirement()` (for EMI cards/tooltips) and `diagnose(ctx)` (for Jade: green checkmarks for met terms, red specific callouts for unmet terms like *"Cold-iron shadow active (3m North)"*). AgriCraft magnifying glass displays the exact same diagnostic line.
- **Testing without opening the game:** Pure JUnit 5 tests against an in-memory 3D mock block grid verifying room enclosure, doorway thresholds, wall attenuation of field auras, cache invalidation on block edit, and diagnostic reason strings. Headless `/fttest` builds a mini room, tests enclosed/unroofed/iron-shadow transitions, and verifies AgriCraft condition registration.
- **Cost, riskiest unknown, update fragility:** **3 weeks.** *Riskiest unknown:* catching non-player block mutations (Create contraptions, explosions, drills, pistons) without expensive mixins into `LevelChunk.setBlockState` (which Lithium/ScalableLux touch). *Mitigation/fallback:* bounded TTL re-check (every 5–10s on actively queried rooms) + explicit invalidation hooks on `BlockEvent` and `ExplosionEvent`. *Update fragility:* Low; AgriCraft bridge is isolated and version-gated.

---

#### System 4: Target-Agnostic Rule-Binding & Reactive State Runtime (`RuleBindings`)
*Generalized from Phase 1 Bindings + Wear triggers + Oaths.*

- **Capability:** Attaches data-defined reactive state machines—declaring watched events, standing predicates, grace warnings, breach consequences, and recovery paths—to any ItemStack, Entity, Block, Player, or FTB Team.
- **Player experience:** Promises, curses, tool oaths, medical conditions, boss vulnerabilities, and factory warranties feel alive and consistent: the world watches what you do, warns you before a line is crossed, bites cleanly when broken, and always offers an understandable road back.
- **Modes reached:** Combat, Social & Multiplayer Play, Trade & Economy, Craft/Maintenance, Exploration. **Second audience (builder):** Never attaches uninvited to plain/decorative items or unclaimed homes; enables cozy household rules (hearth brownie terms, hospitality etiquette, gift dedications).
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Tool Charters/Geasa (sworn → strained tremor → broken/turned → atoned at witness) AND non-enchanting bodily/biological states (iron sickness, bog rot, living alchemical Mother dormancy/blight).
  2. *(None of 1–6)* **Multiplayer Oaths, Trade Contracts & Machine Warranties:** enforceable player-to-player promises stored on FTB Teams (`deliver X by cycle Y`, `never trespass in zone Z`), noble trade contracts, and high-tier machine warranties that void if fed impure fuel or run past safe RPM.
  3. *(None of 1–6)* **Conditional Boss & Encounter Rules ("Lleu's Death"):** data-driven vulnerability/phase bindings attached to any EntityJS, Twilight Forest, or Mowzie's mob (immune unless attacked under specific spatial/calendar/material/parry predicates from Systems 1 & 3).
- **Authoring surface:**
  ```json
  {
    "binding_id": "<stand_by_threshold_vow>",
    "target_kinds": ["item_stack", "player"],
    "initial_state": "kept",
    "states": {
      "kept":     { "passive_verbs": [{ "verb": "spoof_enchant", "id": "minecraft:silk_touch", "level": 1 }] },
      "strained": { "on_enter": [{ "verb": "play_cue", "cue": "<oath_tremor>" }], "reset_after_ticks": 24000 },
      "broken":   { "passive_verbs": [{ "verb": "script", "id": "<invert_boon>" }] }
    },
    "transitions": [
      { "from": "kept",     "to": "strained", "on_event": "block_break", "when": "<is_forbidden_block>", "cancel_event": false },
      { "from": "strained", "to": "broken",   "on_event": "block_break", "when": "<is_forbidden_block>" },
      { "from": "broken",   "to": "kept",     "on_event": "item_submerged", "when": "<flowing_water_at_dusk>" }
    ]
  }
  ```
  - **KubeJS sees:** `Engine.bind(target, bindingId, params)`, `Engine.unbind(target, bindingId)`, `Engine.registerVerb(verbId, handlerFn)`, `BindingEvents.transition(bindingId, e => ...)`.
  - **Stays in Java:** Compact `BindingsComponent` (on stacks), `AttachmentType` (on entities/players/chunks), `FTBTeams` team property attachment (`TeamCollectPropertiesEvent` **[checked: FTB Teams jar]**), **trigger-indexed event dispatcher** (watches NeoForge events and routes only to bindings listening for that trigger), built-in core verbs (`spoof_enchant` via `GetEnchantmentLevelEvent`, `attribute_mod` via `ItemAttributeModifierEvent`, `damage_gate` via `LivingDamageEvent`, `stage_grant` via `AStagesUtils`, `bank_transfer` via `GlobalBankManager`, `play_cue`, `script`), and EMI/Tooltip summary builders.
- **What exists already & why it falls short:** FTB Quests + AStages track one-way permanent unlocks (`TemporaryStage` exists in AStages **[checked: AStages jar]**, but only for timed stages—no per-item state machines, no grace warnings, no breach consequences, no entity/block bindings); KubeJS global event listeners don't index by active bindings and require re-implementing persistence, sync, tooltips, and recovery per feature.
- **1.21.1 NeoForge mechanisms:**
  - `DataComponentType` (item bindings) + `AttachmentType` (entity/player/level bindings) (**[checked: repo]**).
  - NeoForge events: `GetEnchantmentLevelEvent`, `ItemAttributeModifierEvent`, `LivingDamageEvent`, `BlockDropsEvent`, `VanillaGameEvent` (**[checked: repo `fable.md`]**); `BlockEvent.BreakEvent`, `LivingEntityUseItemEvent`, `PlayerInteractEvent`, `ServerChatEvent` (**[unverified: exact 21.1.265 event class names]** — compile-checked in ModDevGradle).
  - `FTBTeamsAPI` & `TeamCollectPropertiesEvent` (**[checked: FTB Teams jar]**; exact property registration call **[unverified]** — fallback: Overworld `SavedData` keyed by team UUID).
  - `AStagesUtils` (**[checked: AStages jar]**) and Numismatics `GlobalBankManager` (**[checked: Numismatics jar]**) for optional contract verbs.
- **Scale, unloaded chunks, multiplayer, save/reload:** **Event-indexed dispatch:** maintains a lightweight counter per trigger type across online players and loaded entities/blocks; unsubscribed triggers short-circuit in a single boolean check. Held/worn item bindings are cached per player on inventory change (never scanning all 36 slots on every block break). Unloaded items/entities cost zero ticks. Team/player bindings sync on login and state transition only. All state serializes via `Codec`.
- **Player discovery (EMI & Jade):** Generates an EMI **Bindings & Rules** category directly from datapack JSON (listing valid targets, active verb, standing rule, grace behavior, breach consequence, and atonement/recovery). Item tooltips display active state in plain language; Jade shows active bindings on looked-at entities and blocks (e.g., boss immunity clues or machine warranty status).
- **Testing without opening the game:** Pure JUnit 5 state-machine tests (kept → strained → broken → recovered, grace window reset, competing bindings, invalid transitions). Headless `/fttest` equips a bound test stack on a fake player, fires simulated events, verifies state transitions, `GetEnchantmentLevelEvent` output, and save/reload persistence.
- **Cost, riskiest unknown, update fragility:** **2–3 weeks.** *Riskiest unknown:* event coverage gaps from third-party mods that mutate blocks/entities without firing standard NeoForge events (e.g., `Zombies Break & Build` or Create drills). *Mitigation:* document supported event triggers clearly in schema validation and warn if a binding uses a trigger unobservable for machines. *Update fragility:* Low—NeoForge gameplay event bus is stable across 1.21.x.

---

#### System 5: Composite Item Architecture & Per-Stack Capability Runtime (`CompositeItems`)
*Refined from Phase 1 Assemblies & Wear.*

- **Capability:** Provides a reusable multi-part ItemStack runtime whose parts each hold their own Qualia, discrete wear state, and visual layer—dynamically synthesizing mining rules, tool actions, Apothic combat attributes, Better Combat movesets, hidden-durability wear routing, and layered item/armour visuals.
- **Player experience:** Tools, weapons, shields, garments, and instruments behave, wear, and look like real assemblies of distinct materials—degrading by component with readable symptoms rather than vanishing at durability zero.
- **Modes reached:** Combat, Equipment Craft & Repair, Gathering/Exploration, Cosmetics & Fashion. **Second audience (builder):** Zero durability deletion on favourite tools; lets builders customize garments, cloaks, lanterns, and decorative staves with dyed linings, wood figure, and gleaming repair seams without combat spreadsheets.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Modular tools/weapons (head + haft + joint + wrap) and composite armour/shields (garment chassis + plates + swappable textile lining + *Kintsugi* mend seams), retiring vanilla anvil combining and durability deletion.
  2. *(None of 1–6)* **Modular Instruments & Exploration Lamps:** assembling a lantern, spyglass, or dowsing frame from metal housing + Mason optical lens + Alchemist oil/wick + Tailor cord so its light colour, lens filter (System 6), and fuel endurance follow its parts.
  3. *(None of 1–6)* **Heraldic Keepsakes & Builder's Outfits:** decorative cloaks, banners-in-hand, or ceremonial staves combining wood figure, dyed Jacquard cloth, and metal inlay—giving builders visual customization through the exact same layered renderer.
- **Authoring surface:**
  ```json
  {
    "chassis_id": "<two_part_hafted_tool>",
    "slots": ["<head>", "<haft>", "<joint>", "<wrap>"],
    "rules": [
      {
        "when_parts": { "<head>": "<wedge_form>", "<haft>": "<short_haft>", "orient": "crosswise" },
        "grants": {
          "mining_tag": "<wood_hewing>",
          "item_abilities": ["axe_strip"],
          "better_combat_preset": "<hatchet_preset>",
          "attributes": [{ "attr": "apothic_attributes:armor_pierce", "from_part": "<head>", "scale": 1.0 }]
        }
      }
    ],
    "wear_channels": {
      "<head>":  { "states": ["keen", "working", "dull", "chipped"], "on_zero": "stay_ruined" },
      "<joint>": { "states": ["tight", "loose", "failed"], "on_zero": "eject_part:<head>" }
    }
  }
  ```
  - **KubeJS sees:** `Engine.assembly(stack)` (inspect/swap/add parts, query/step part wear states), `AssemblyEvents.wearProvoked(e => ...)`, `AssemblyEvents.partSwapped(e => ...)`, `AssemblyEvents.symptomTriggered(e => ...)`.
  - **Stays in Java:** `AssemblyComponent` (typed slot map), base `CompositeItem` / `CompositeArmorItem` classes, per-stack `Tool` component synthesizer, `IItemExtension.canPerformAction` + `damageItem` (returns 0 on hidden durability while posting wear events) + `isBarVisible`/`isDamaged` overrides, `ItemAttributeModifierEvent` aggregator (including `Apothic Attributes`), Better Combat `WeaponAttributesIdComponent` + `TrailAppearanceOverride` sync, and layered grayscale-tintable item/armour renderer.
- **What exists already & why it falls short:** Tetra and Silent Gear hardcode fixed stat-matrix schemas and part tables (the exact Tinkers' trap the author rejected); KubeJS cannot override `IItemExtension.damageItem`, `canPerformAction`, or composite item/armour rendering per stack; `Reliable Recipes` 3.9.0 (**[checked: jar]**) already has `RepairItemRecipeMixin` and `AnvilMenuMixin` which can help suppress vanilla grid/anvil repair, so `CompositeItems` doesn't have to re-implement anvil removal from scratch!
- **1.21.1 NeoForge mechanisms:**
  - `DataComponents.TOOL` read per stack by `Item.getDestroySpeed` / `isCorrectToolForDrops` (**[checked: repo `fable.md`]**).
  - `IItemExtension.damageItem`, `isDamaged`, `getMaxDamage`, `canPerformAction(ItemStack, ItemAbility)` (**[checked: repo `fable.md`]**; hidden-durability component required so `ItemStack.hurtAndBreak` invokes `damageItem` **[checked: repo]**).
  - `BetterCombatDataComponents` (`WeaponAttributesIdComponent`) + `TrailAppearanceOverride` (**[checked: Better Combat 2.4.0 jar]**; exact trail override wiring **[unverified]** — fallback: moveset preset only, no custom swing trail).
  - `ItemAttributeModifierEvent` (**[checked: repo]**) + `ApothicAttributes` `ALObjects$Attributes` (**[checked: jar]**).
  - `IClientItemExtensions` (**[checked: repo]**) for composite item rendering (`BlockEntityWithoutLevelRenderer` or custom `BakedModel` geometry loader) and layered armour rendering (**[unverified: layer ordering alongside `CosmeticArmours` 1.6.0.2, `Create: Trimmed` 1.0.1, and Iris 1.8.14]** — *fallback:* tintable layered vanilla `ArmorMaterial` layers with fixed slot count, or 2D item-layer tints + standard armour texture swap per primary chassis/lining).
- **Scale, unloaded chunks, multiplayer, save/reload:** Assemblies are unstackable equipment items; derived attributes and `Tool` components are recomputed *only* when parts/wear states change (dirty-flag/cached on component mutation, never recalculated per frame). Item rendering caches composite `BakedModel` quads by `(partIds + tints)` in a bounded LRU cache so frames stay cheap even in crowded chests/item frames. Fully `Codec`-serialized; zero world-tick overhead.
- **Player discovery (EMI & Jade):** Generates an EMI **Assembly & Maintenance** category directly from chassis/wear JSON (showing valid parts, resulting verbs/movesets, and repair cures per wear state). Custom `ClientTooltipComponent` renders a clean part-status diagram (no durability bar); Jade shows every part's condition and required cure when laid on a `SurfaceWorks` bench.
- **Testing without opening the game:** JUnit 5 tests for part swapping, attribute aggregation, wear-channel routing, hidden-durability zero-loss invariants, and part ejection on joint failure. Headless `/fttest` tests mining speed/drops on target blocks, `canPerformAction`, Better Combat component presence, and Create Deployer compatibility (`Spike 3`).
- **Cost, riskiest unknown, update fragility:** **4–6 weeks** (composite renderer + armour layers take half of this). *Riskiest unknown:* (1) third-party mods checking `stack.getItem() instanceof AxeItem` instead of tags/abilities (Create Deployers, Dynamic Trees felling — must be spiked early; mitigation: register one thin subclass per primary vanilla tool family if needed); (2) layered 3D armour rendering under Iris + `CosmeticArmours`. *Update fragility:* Medium on client rendering across major Minecraft updates (1.21.4+ changed item model specs); low across 1.21.1 updates.

---

#### System 6: Perceptual Layer, Seeming & Anti-Spoiler Lens Engine (`Percepts`)
*NEW — absent from both Phase 1 Section 7s.*

- **Capability:** Attaches conditional disguises ("seemings") to blocks, entities, items, and map regions that deceive both the renderer and Jade/minimap HUDs until viewed through a matching Lens (item, Curio, effect, or condition) or dispelled server-side.
- **Player experience:** The realm genuinely keeps secrets—hidden doors, glamoured ores, counterfeit ingots on belts, disguised fae foes, and veiled glades look completely real (even to Jade!) until you peer through a lens, splash running water, or bring cold iron.
- **Modes reached:** Exploration, Combat, Automation (counterfeit/QA inspection!), Building & Secrets, Social Play. **Second audience (builder):** Lets builders place secret fairy doors, twilight-only garden murals, or cozy diagnostic lenses (checking warm vs drafty rooms without ugly debug overlays), while staying completely non-punitive.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Glamour-veiled ores (`processing-techniques.md`), disguised fae enemies whose true forms shatter on cold iron/parry, and counterfeit "stocks" masquerading as real ingots on Create belts until unmasked.
  2. *(None of 1–6)* **Diegetic Engineering & Architecture Lenses:** wearing Engineer's Goggles or holding a Brass Stethoscope overlays invisible gas plume densities, Cold-Iron Shadow radii, room Comfort leaks, or stressed Create shafts directly in-world without opening F3 or menus!
  3. *(None of 1–6)* **Veiled Glades, Hidden Paths & Map Masking:** hiding rare fae glades/landmarks on Surveyor/Journeymap until discovered with a Scryer's Lens or pinned into mundane reality with an anchor block—plus hidden architectural passages visible only at dusk or through a holed stone!
- **Authoring surface:**
  ```json
  {
    "seeming_id": "<glamoured_ore_veil>",
    "applies_to": "block",
    "disguise_as": { "block_state": "<mundane_stone>", "display_name_key": "<stone_name>" },
    "pierced_by": [
      { "lens_tag": "<scrying_lens>", "slot": ["mainhand", "offhand", "curios:head"] },
      { "condition": "<adjacent_cold_iron_or_flowing_water>" }
    ],
    "on_pierced": { "mode": "client_reveal_only", "shimmer_particle": "<veil_glint>" },
    "on_dispelled": { "trigger_condition": "<splashed_with_water>", "mode": "server_remove_seeming" }
  }
  ```
  - **KubeJS sees:** `Engine.setSeeming(target, seemingId, params)`, `Engine.dispelSeeming(target)`, `Engine.hasLens(player, lensId)`, `PerceptEvents.dispelled(e => ...)`.
  - **Stays in Java:** Sparse block-seeming `AttachmentType` on `LevelChunk`, entity-seeming `AttachmentType`, item-seeming `DataComponentType`, client-side lens state tracker (checked on equip/Curios change), **`JadeRayTraceCallback` / `JadeBeforeTooltipCollectCallback` anti-spoiler hooks**, client disguise rendering (virtual packet spoofing for blocks + entity model swap + item disguise override + `AddSectionGeometryEvent` / `RenderLevelStageEvent` lens overlays), and optional Surveyor/Journeymap marker filters.
- **What exists already & why it falls short:** AStages has `ClientOreUpdateEvent` (**[checked: AStages jar]**) for permanent stage-based ore swapping, which cannot do per-position seemings, spyglass/lens toggle viewing, entity/item disguises, or Jade spoofing; vanilla invisibility hides everything rather than substituting a plausible disguise; no installed mod bridges disguises to Jade or Journeymap/Surveyor.
- **1.21.1 NeoForge mechanisms:**
  - `AttachmentType` (chunk/entity) + `DataComponentType` (item) (**[checked: repo]**).
  - Jade `JadeRayTraceCallback` and `JadeBeforeTooltipCollectCallback` (**[checked: Jade 15.10.6 jar]**; exact parameter signatures **[unverified]** — *fallback:* `HideThingsExtensionProvider` **[checked: Jade jar]** to hide tooltip on glamoured targets).
  - Sodium 0.8.14 `NeoForgeLevelRenderHooks` supporting `AddSectionGeometryEvent` (**[checked: nested mod jar in Sodium 0.8.14]**; Iris 1.8.14 shader pass interaction **[unverified]** — *fallback:* per-player virtual `ClientboundBlockUpdatePacket` spoofing for disguised blocks, which works 100% natively under Sodium + Iris with zero rendering mixins, plus `RenderLevelStageEvent` for simple diagnostic lens wireframes!).
  - Curios `CuriosApi.getCuriosInventory` (**[checked: repo `gases.md`]**) for worn lens charms.
  - Surveyor `WorldLandmarks` / `SurveyorExploration` (**[checked: Surveyor 1.2.4 jar]**) and Journeymap `ServerOverlayAPI` / `ClientAPI` (**[checked: Journeymap 6.0.10 jar]**; exact suppression API **[unverified]** — *fallback:* place veiled glade markers via Surveyor landmarks *only* after discovery rather than trying to erase Journeymap terrain tiles).
- **Scale, unloaded chunks, multiplayer, save/reload:** Seemings are sparse (stored only on glamoured positions/entities/items; zero cost in normal chunks). Lens evaluation runs only when the local client holds/wears a lens or crosses a condition boundary—and only triggers local section re-mesh/packet refresh within lens range (e.g., 24 blocks). Server always stays authoritative on block collisions/drops so clients cannot cheat or desync.
- **Player discovery (EMI & Jade):** EMI gains a **Seemings & Lenses** info/interaction card showing what each Lens reveals and what dispels common glamours (without spoiling hidden world coordinates!). Jade deliberately shows the *disguise* until pierced, then flips cleanly to *"Unveiled: <True Name>"*—teaching the mechanic the very first time a player raises a lens!
- **Testing without opening the game:** JUnit 5 tests for lens-predicate matching, server dispel transitions, and Jade spoof selection logic. Headless `/fttest` places a glamoured block/entity, verifies server truth vs client-packet disguise payload sent to a player without a lens vs with a lens, and tests dispel on water/cold-iron contact.
- **Cost, riskiest unknown, update fragility:** **3–4 weeks.** *Riskiest unknown:* Iris 1.8.14-beta.1 + Sodium 0.8.14 chunk-section geometry rendering for live spyglass reveal transitions (why the packet-spoofing fallback is crucial as the MVP route!). *Update fragility:* Medium for client renderers/Iris/Journeymap; low if anchored on packet spoofing + Jade plugin API.

---

#### System 7: Diegetic Instrumentation, Sensory Probe & Acoustic Telemetry Engine (`Probes`)
*NEW — absent from both Phase 1 Section 7s.*

- **Capability:** Binds held tools, worn curios, placed gauges, or world-hit interactions to any pack query (Qualia, Process, Field, Gas, Create `KineticNetwork`, or bounded vein/structure search) and emits synchronized multi-modal diegetic cues—Sound Physics audio, directional particles, model states, and accessible visual parity.
- **Player experience:** You read the world with real instruments—sparks off a grindstone, the bell-ring of pure metal, a dowsing fork twitching toward a vein, a safety lamp burning blue, or a humming workshop—with clear visual/Jade readouts so muted or colourblind players never miss a cue.
- **Modes reached:** Exploration/Prospecting, Craft/Assaying, Automation/Monitoring, Atmosphere/Listening, Accessibility. **Second audience (builder):** Adds joyful, zero-math sensory toys (musical bells signalling a finished tea or dye vat, wind chimes reacting to weather/cycles, dowsing walks in forests, naturalist's glass for gardens).
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Grindstone Spark Test (metal temper/infusion → spark colour & branching), Anvil Drop Ring (metal purity → harmonic pitch), Touchstone assay, and Sapper's Safety Lamp (gas cell → flame colour/guttering).
  2. *(None of 1–6)* **Factory Acoustic Telemetry & Stethoscope:** samples Create `KineticNetwork` (**[checked: Create jar]**) load/RPM + System 3 room wool-damping to emit gentle harmonic cues, early rattle warnings on overloaded/impure lines, and a Brass Stethoscope HUD waveform!
  3. *(None of 1–6)* **Sound-Only Prospecting & Ecological Surveying:** directional underground knocks warning of firedamp or pointing toward nearby ore tags (bounded search), hazel dowsing rods twitching toward hidden glades/springs, and a naturalist's glass reporting pollinator presence and soil vigour.
- **Authoring surface:**
  ```json
  {
    "probe_id": "<grindstone_spark_test>",
    "trigger": { "kind": "use_item_on_block", "block_tag": "<powered_grindstone>", "requires_rpm_min": 32 },
    "sample": { "source": "held_item_qualia", "axis": "<infusion>" },
    "outputs": {
      "<storm>": { "sound": "<sharp_crackle>", "pitch": 1.35, "particles": "<blue_branching_sparks>", "caption_key": "<spark_storm_desc>" },
      "<none>":  { "sound": "<soft_hiss>",     "pitch": 0.90, "particles": "<orange_trail_sparks>",  "caption_key": "<spark_plain_desc>" }
    },
    "accessibility": { "show_actionbar_cue": "when_captions_or_config_on", "emit_vibration_frequency": 9 }
  }
  ```
  - **KubeJS sees:** `Engine.fireProbe(level, pos, probeId, context)`, `Engine.registerSampler(id, fn)` for custom queries, `ProbeEvents.sampled(probeId, e => ...)`.
  - **Stays in Java:** Declarative probe registry, bounded rate-limited samplers (Qualia, Process, Field, Gas, Create `KineticNetwork`, bounded block/tag search), compact `S2CProbeCuePayload` (sends directional vector + pitch + particle preset + accessible text key), client particle/sound/HUD-waveform renderer, `ItemProperties` predicate provider (for live-updating held lamps/dials), and `VanillaGameEvent` vibration emitter.
- **What exists already & why it falls short:** `Sound Physics Remastered` (**[checked: jar]**) handles realistic sound propagation/occlusion (`OcclusionConfig`, `BlockTagDefinition`) but has no probe/sensor or accessible HUD layer; `Dynamic Sound Culling` only throttles spam; KubeJS can spawn single particles and sounds, but cannot drive smooth client item-model predicates from server queries, render a Brass Stethoscope waveform HUD, or guarantee consistent audio+visual accessibility across 15 instruments.
- **1.21.1 NeoForge mechanisms:**
  - `RegisterPayloadHandlersEvent` for `S2CProbeCuePayload` (**[unverified: exact 21.1.265 signature]** — compile-checked in ModDevGradle).
  - `ItemProperties.register` for live held-item state rendering (lamp flame, dial needle) (**[unverified]** — fallback: `CustomModelData` updated on slow server interval, already proven by the Sapper's Lamp in `gases.md`).
  - Create `KineticBlockEntity.getOrCreateNetwork()` / `KineticNetwork` (**[checked: Create 6.0.10 jar]**; exact getter visibility **[unverified]** — fallback: read local `KineticBlockEntity.getSpeed()` and stress impact).
  - `Sound Physics Remastered` plays naturally on standard Minecraft `SoundEvent`s dispatched at world coordinates (**[checked: `SoundSystemMixin` / `SoundPhysics` in jar]**; dynamic runtime occlusion edits **[unverified]** — fallback: static `BlockTagDefinition` config entries for pack wool/timber tags).
  - Vanilla `Level.gameEvent` for sculk/mob-audible cues (**[checked: repo `gases.md`]**).
- **Scale, unloaded chunks, multiplayer, save/reload:** Probes are strictly pull-based (on player action or slow 10–40 tick poll only for actively held/worn instruments or nearby players within 32 blocks). Zero cost in unloaded chunks; zero persistent save data needed (stateless sensors). Respects `Dynamic Sound Culling` and enforces per-chunk cue cooldowns so big factories never audio-spam.
- **Player discovery (EMI & Jade):** Auto-generates an EMI **Assaying & Instruments** reference page per probe showing what it tests and a visual key of its spark/flame/ring outputs. Held probes display their latest reading cleanly in the actionbar/Jade overlay when accessibility mode or Engineer's Goggles are active.
- **Testing without opening the game:** JUnit 5 tests for sampler band mapping, cooldown throttling, and bounded directional vector math. Headless `/fttest` fires probes against known qualia stacks, gas cells, and Create kinetic shafts, asserting exact `S2CProbeCuePayload` fields emitted.
- **Cost, riskiest unknown, update fragility:** **2 weeks.** *Riskiest unknown:* tuning factory acoustic cues so they remain pleasant and never become auditory noise (solved by strict volume caps, player-held stethoscope opt-in for deep diagnostics, and per-chunk throttling). *Update fragility:* Very low—standard Minecraft sound/particle/payload APIs.

---

#### System 8: Provenance, Lot-Lineage & Lazy Sympathetic Graph Engine (`LineageGraph`)
*Unified & hardened from Phase 1 Deeds + Links + Maker's Hallmarks.*

- **Capability:** Tracks bounded, anti-grind occasion biographies and crafter authorship stamps on stacks/entities/blocks, plus compact Lot/Pair IDs linked through a garbage-collected world graph that propagates cross-world events lazily in $O(1)$ on next access.
- **Player experience:** Tools remember real milestones (not mob-farm counts), bear the hallmarks of every friend who forged, hafted, or lined them, and stay genuinely linked to their kin (a split tally, a living tree, a shared furnace heat, or a cloth bolt) across the whole server without lagging unloaded chunks.
- **Modes reached:** Social & Multiplayer Play, Automation (lot traceability!), Exploration/Discovery, Combat, Emergent Story. **Second audience (builder):** Permanently stamps her authorship and gift dedications onto gear friends wear into battle, and tracks her botanical/world discoveries into shareable notes without hiding a single EMI recipe.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* Tool biographies/epithets unlocking Enchanting boons, Maker's Hallmarks with FTB-Teams trust, and sympathetic kin links (matched shields answering warnings/banes; a haft linked to its parent tree).
  2. *(None of 1–6)* **Industrial Batch Traceability & Quarantine:** stamping a Lot ID onto every furnace heat, vat lineage, or factory run so contaminated metal or a blighted living culture flags downstream products for automated rejection/recall!
  3. *(None of 1–6)* **Empirical Field-Discovery Ledger & Printable Folios:** recording distinct world observations per player/team (first gas reaction witnessed, first vein assayed, first biome explored) into a deduplicated discovery set that can be pressed onto a physical note item and handed to friends (filling Patchouli/journal entries while keeping EMI 100% open).
- **Authoring surface:**
  ```json
  {
    "deed_id": "<deep_delver>",
    "trigger": "block_break",
    "when": "<below_slate_line>",
    "distinct_by": "chunk_pos",
    "mark": 24,
    "grant_epithet": "<epithet_deep_delver>"
  }
  ```
  ```json
  {
    "link_kind": "<shared_batch_kin>",
    "propagates": ["<warning_pulse>", "<bane_turn>", "<batch_taint>"],
    "delivery": "lazy_on_access_or_loaded_broadcast",
    "ttl_ticks": 1728000
  }
  ```
  - **KubeJS sees:** `Engine.biography(target)` (`count`, `hasEpithet`, `addOccasion`), `Engine.stampMaker(stack, player, role)`, `Engine.newLot(kind, meta)` / `Engine.linkPair(a, b, kind)`, `Engine.emitToLot(level, lotId, eventId, payload)`, `LineageEvents.lotSignalReceived(kind, e => ...)`.
  - **Stays in Java:** `BiographyComponent` (fixed-cap counter map + 64-entry deterministic occasion hash ring preventing cobble-gen/spawner grinding), `ProvenanceComponent` (compact `(makerUuid, role, tick)` list + `lotId` + `lastSyncedSeq`), world `SavedData` (`LotGraphData`: `lotId -> { kind, seq, boundedRecentEvents[8], lastTouchedTick }` with periodic compaction/expiry), and lazy catch-up hook invoked on item tick/equip/inventory-open or chunk load.
- **What exists already & why it falls short:** Vanilla advancements track global player booleans, not per-item histories, occasion deduplication, or cross-item lot graphs; `FTB Teams` tracks party membership (`TeamManager` **[checked: jar]**) but not item authorship or cross-chunk propagation; KubeJS `persistentData` on entities/items lacks canonical compaction, occasion deduplication, or a garbage-collected world relation table.
- **1.21.1 NeoForge mechanisms:**
  - `DataComponentType` (`BiographyComponent`, `ProvenanceComponent`) (**[checked: repo]**).
  - Overworld `SavedData` (`DimensionDataStorage.computeIfAbsent`) for `LotGraphData` (standard vanilla mechanism **[unverified: 1.21.1 `SavedData.Factory` signature]** — compile-checked in ModDevGradle).
  - `FTBTeamsAPI` for teammate-trust checks (**[checked: FTB Teams jar]**).
  - `BlockDropsEvent` / `LivingDamageEvent` / `InventoryChange` hooks for biography updates (**[checked: repo]**).
- **Scale, unloaded chunks, multiplayer, save/reload:** **Bounded memory by construction:** every stack carries at most N counters, 5 displayed epithets, 4 maker stamps, and one 64-bit `lotId` + `lastSyncedSeq` (a few dozen bytes; never an unbounded event log!). **Unloaded chunks cost 0 CPU:** `emitToLot` appends one compact record to `LotGraphData` and notifies only currently online/loaded listeners; everything stored in unloaded vaults or offline backpacks settles in $O(1)$ (`item.lastSyncedSeq < lot.seq`) the next time it is touched. Stale lots with no active links expire cleanly after configurable TTL.
- **Player discovery (EMI & Jade):** EMI shows deed/epithet unlock rules alongside Binding cards (so players know what kind of world acts unlock what); hovering an item displays its Maker's Crest, Epithets, and Lot status cleanly. A dedicated Inspection/Reading surface (System 2) lists near-miss deeds ("Needs 6 more distinct deep chunks").
- **Testing without opening the game:** JUnit 5 tests for occasion deduplication (verifying 1,000 breaks in 1 chunk count as 1), `LotGraphData` lazy catch-up across simulated offline time, TTL garbage collection, and `SavedData` NBT round-trips. Headless `/fttest` links two items, unloads one in a chest, fires a lot signal on the other, reloads the chest, and asserts lazy propagation.
- **Cost, riskiest unknown, update fragility:** **2 weeks.** *Riskiest unknown:* stack splitting/merging when a Lot ID is stamped on stackable intermediates (rule: stackable items carry a Lot ID *only* on explicit batch-tracked items or once converted to an unstackable part/crate, preventing unwanted belt fragmentation). *Update fragility:* Very low.

---

#### System 9: World-Clock, Manifest-Intake & Periodic Resolution Engine (`ChronicleLedger`)
*NEW — absent from both Phase 1 Section 7s (unifies Stock Demand, Commissions, War Dispatches, Assessments, and Calendar).*

- **Capability:** Runs a bed-immune multi-cycle world clock (bridged to Dynamic Trees and AgriCraft seasons), provides automated qualia-and-rate-aware manifest intake blocks paying natively through Create: Numismatics, and resolves periodic demands, campaigns, or assessments into physical boards, letters, events, and mutated return items.
- **Player experience:** The server breathes on a shared multi-day rhythm—factories chase sustained throughput and craft quality for rotating markets, artisan commissions, and off-screen war campaigns, receiving prose dispatches and scarred returned heirlooms while unclaimed cottages enjoy seasonal festivals untouched.
- **Modes reached:** Trade & Economy, Automation (throughput + QA at scale!), Social/Server Rhythm, Late-Game Strategy, Building (festivals & commissions). **Second audience (builder):** Unclaimed homes owe zero tithes/assessments; Quarter-Days bring ambient petals/chimes/festivals; artisan commissions reward hand-made textiles, figured wood, and crafts with rare decorative saplings and trims.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* **Artisan Court Commissions & Stage 4 War Dispatches:** rotating small-batch requests requiring exact metal/textile/carpentry/alchemy qualia; war musters grading delivered crates' qualia against campaign conditions, publishing narrative dispatches on a board, and returning battle-scarred gear with new System 8 deeds!
  2. *(None of 1–6)* **Stock Demand's Rotating Rate-Ratchet Economy (Pillar 4):** replaces KubeJS `blockEntityTick` polling + `/numismatics pay` chat commands with deterministic world-seed period rotation, sustained-rate ratchet tracking, saturation pricing, and native Numismatics bank payouts.
  3. *(None of 1–6)* **Shared Multi-Cycle Calendar, Seasonal Ecology & Claim Assessments:** a deterministic multi-cycle calendar (e.g., 7-day × 8-moon-phase = 56-day year with Quarter-Days) feeding System 3 predicates, driving Dynamic Trees' `SeasonProvider` and AgriCraft's `SeasonLogic` natively, and scheduling Claim Production Assessments that peacefully trigger or buy off Claim Raids (System 10)!
- **Authoring surface:**
  ```json
  {
    "ledger_id": "<stock_market_stream>",
    "clock_cycle": "<quarter_period>",
    "scope": "ftb_team",
    "intake": {
      "mode": "rate_ratchet",
      "window_ticks": 1200,
      "step_multiplier": 1.5,
      "qualia_grade_bonus": { "axis": "<purity>", "per_level": 0.25 }
    },
    "payout": { "currency": "numismatics_account", "saturation_curve": "hyperbolic" },
    "on_period_close": { "publish_board": "<market_board>", "script_hook": "<resolve_dispatch_or_tithe>" }
  }
  ```
  - **KubeJS sees:** `Engine.clock(level)` (`day`, `cycle`, `subCycle`, `isQuarterDay`), `Engine.ledger(level, id)` (`activeOrders`, `submitStack`, `teamStanding`), `LedgerEvents.periodRollover(id, e => ...)`, `LedgerEvents.intakeEvaluated(id, e => ...)`.
  - **Stays in Java:** Monotonic `WorldClockData` (`SavedData` on Overworld, immune to bed-skipping, synced to clients on cycle tick), `DynamicTrees` `SeasonProvider` + `AgriCraft` `SeasonLogic` bridges, `ManifestIntakeBlock` + `IItemHandler` capability (event-driven intake on item insertion + slow 20-tick ratchet window settlement, zero empty-tick polling), native `Create: Numismatics` `GlobalBankManager`/`BankAccount` payout bridge, physical `NoticeBoardBlock` screen/renderer, and deterministic RNG seeded by `(worldSeed, periodIndex, ledgerId)`.
- **What exists already & why it falls short:** Create's Stock Ticker/Shop handles player storage logistics, not rotating demand, rate ratchets, or qualia grading (**[checked: repo `stock-demand.md`]**); Numismatics Vendors only trade with a player's hand, not belts/funnels (**[checked: repo & jar]**); FTB Quests has no Numismatics currency provider and cannot run rotating seeded markets or off-screen campaign grading.
- **1.21.1 NeoForge mechanisms:**
  - Overworld `SavedData` for `WorldClockData` and `LedgerSavedData` (**[unverified: exact 1.21.1 `Factory` signature]** — compile-checked in ModDevGradle).
  - `RegisterCapabilitiesEvent` (`Capabilities.ItemHandler.BLOCK`) on `ManifestIntakeBlockEntity` so Create belts/funnels/packagers push directly into intake (**[unverified]** — fallback: KubeJS/MBD2 inventory slot calling `Engine.ledger.submitStack`).
  - `Create: Numismatics` `GlobalBankManager` / `BankAccount` (**[checked: Numismatics 1.1.0 jar]**; exact deposit method signature **[unverified]** — *fallback:* execute `/numismatics pay` server command, already confirmed in `stock-demand.md`).
  - `Dynamic Trees` `SeasonManager` / `SeasonProvider` (**[checked: DT 1.7.2 jar]**) and `AgriCraft` `SeasonLogic` (**[checked: AgriCraft 4.0.30 jar]**; exact registration hook **[unverified]** — *fallback:* keep calendar inside `SpatialFields` predicates only).
  - `FTBTeamsAPI` for team-scoped ledgers (**[checked: FTB Teams jar]**).
- **Scale, unloaded chunks, multiplayer, save/reload:** `ManifestIntakeBlockEntity` processes stacks *on capability insertion* (event-driven, following MBD2's GTNH rule!) and checks ratchet windows only for active intakes once per second—costing microseconds even with dozens of factory lines. Unloaded intakes simply drop their rate ratchet cleanly on the next window check (no chunk-loading forced). Period rollovers run once per in-game day/cycle and resolve deterministically across server restarts.
- **Player discovery (EMI & Jade):** EMI adds a **Market & Commission Pools** tab listing eligible demand pools, qualia bonus rules, and seasonal windows (generated from ledger JSON). Jade on an intake block shows the active order, current ratchet tier, live items/sec vs threshold, and time remaining in the period. A client clock dial / Notice Board shows the calendar without chat spam.
- **Testing without opening the game:** Pure JUnit 5 simulation suite (directly upgrading `tools/market-sim.js` into Java tests!) running 500 simulated periods to verify rate-ratchet math, stockpile resistance, saturation curves, deterministic seeding, and campaign scoring. Headless `/fttest` inserts graded stacks into an intake via hopper/belt, advances clock ticks across rollover, and verifies Numismatics balance delta and generated dispatch text.
- **Cost, riskiest unknown, update fragility:** **3 weeks.** *Riskiest unknown:* Numismatics `BankAccount` persistence/concurrency when crediting offline players' accounts directly in Java (fallback: queue credits in `LedgerSavedData` and pay on login or via `/numismatics pay`). *Update fragility:* Low for core clock/ledger; Numismatics/DT/AgriCraft bridges are isolated and version-gated.

---

#### System 10: Spatial Encounter, Objective & Event Director (`EncounterDirector`)
*NEW — absent from both Phase 1 Section 7s (directly serves `now.md`'s Claim Raids + non-combat events).*

- **Capability:** Orchestrates persistent, crash-safe spatial events anchored to a block, room, or structure—managing phased spawns, squad objective targeting, terrain-diff protection/scoring, bossbars/progress sync, and declarative outcomes.
- **Player experience:** Claim Raids, ritual defenses, mythic hunts, and noble hall visits feel like authored set-pieces rooted in your actual builds and biomes—with clear stakes, zero stuck waves after a restart, and guaranteed safety for builders' homes.
- **Modes reached:** Combat, Defense & Territory Claiming, Social/Co-op Events, Exploration, Building (hall inspections & festivals!). **Second audience (builder):** Powers non-combat storybook events (noble guests visiting to inspect her hall, seasonal moth migrations, village fairs) and provides optional arena terrain-snapshot protection so raids never grief her builds.
- **Three unrelated things built on it:**
  1. *(From `now.md` — Claim Raids!)* Biome-dependent frontier Claim Raids targeting a focal cairn/beacon, spawning dedicated EntityJS raider types (safely scoped for `Zombies Break & Build`!), tracking wave/objective health, and awarding a tiered Ward token upon victory.
  2. *(Points 1–6 / Craft & Combat)* **Active Process/Ritual Defenses & Mythic Hunts:** defending a high-stakes Threshold Enchanting Rite, Tatara smelt, or Lleu's Death boss confrontation where waves/champions spawn with injected System 4 vulnerability bindings and System 6 glamours.
  3. *(None of 1–6 — Non-Combat Builder & Social!)* **Noble Hall Inspections & Quarter-Day Gatherings:** an Easy NPC court party arrives at a player's hearth; the director runs a timed hospitality sequence while System 3 scores the hall's Comfort/variety/craftsmanship and awards commissions, favours, or a resident helper!
- **Authoring surface:**
  ```json
  {
    "encounter_id": "<fen_claim_raid>",
    "anchor": { "kind": "block_or_structure", "radius": 40, "protect_outside_claims": true },
    "terrain_policy": { "mode": "snapshot_and_score", "restore_on_end": "optional_config" },
    "phases": [
      {
        "id": "wave_1",
        "spawns": [{ "entity": "<raider_type>", "count": 6, "bindings": ["<glamour_shell>"], "goal": "assault_anchor" }],
        "advance_when": { "all_defeated": true, "or_timeout_ticks": 2400 }
      }
    ],
    "outcomes": {
      "victory": { "grant_item": "<ward_token>", "set_team_stage": "<tier_claim_unlocked>", "add_deed": "<raid_victor>" },
      "defeat":  { "script_hook": "<apply_tithe_penalty>" }
    }
  }
  ```
  - **KubeJS sees:** `Engine.startEncounter(level, pos, id, params)`, `Engine.activeEncounterAt(level, pos)`, `EncounterEvents.phaseStart(id, e => ...)`, `EncounterEvents.completed(id, e => ...)`.
  - **Stays in Java:** Level `SavedData` (`ActiveEncounterStore` — survives restarts/chunk unloads without leaking orphan mobs), phased wave/timer controller, reusable Java `Goal` wrappers (`AssaultAnchorGoal`, `RallyToLeaderGoal`, `HoldPerimeterGoal` — injected cleanly onto vanilla, modded, or EntityJS mobs via `Mob.goalSelector`), optional bounded arena block-snapshot/diff recorder (captures even non-event terrain edits like `Zombies Break & Build` by diffing the arena's saved palette on phase/end!), synced `ServerBossEvent` progress bar, and declarative outcome runner.
- **What exists already & why it falls short:** Gateways to Eternity and Ravents were already rejected by the author (`now.md`: fixed portal flavor / no hooks); EntityJS handles individual mob definitions, not multi-phase spatial objectives, bossbar state, crash-safe encounter persistence, or terrain-diff protection; `Zombies Break & Build` mutates blocks without firing `BlockEvent.BreakEvent` (**[checked: repo `now.md`]**), so KubeJS scripts cannot detect or undo raid terrain damage!
- **1.21.1 NeoForge mechanisms:**
  - Level `SavedData` for active encounters & arena snapshots (**[unverified: exact 1.21.1 `Factory` signature]** — compile-checked in ModDevGradle).
  - `ServerBossEvent` for progress/objective display (vanilla API **[unverified]** — compile-checked).
  - `Mob.goalSelector.addGoal(...)` + Entity UUID tagging (`AttachmentType` on `Entity` **[checked: repo]**) to bind spawned raiders to an encounter ID and clean them up if abandoned.
  - `InControl` / `EntityJS` / `Easy NPC` interoperability: spawns any registered `EntityType` (including EntityJS custom raiders and Easy NPC presets).
  - Snapshot diffing via chunk-section `BlockState` reads inside the bounded arena radius (avoids risky `LevelChunk.setBlockState` mixins while still detecting ZBB block edits!).
- **Scale, unloaded chunks, multiplayer, save/reload:** Zero idle cost when no encounter is running. Active encounters tick once every 10–20 ticks (checking mob alive counts and phase timers—microseconds). If all players leave the arena's chunks, the encounter pauses cleanly instead of force-loading chunks forever, resuming or timing out gracefully on return. Arena snapshots store only non-air/surface-band block palettes (RLE-compressed, hard-capped radius ≤ 48 blocks) and are discarded as soon as the encounter closes.
- **Player discovery (EMI & Jade):** EMI gains an **Encounters & Raids** info page listing trigger requirements, biome/calendar conditions, and guaranteed rewards (e.g., Ward tokens). Jade on an encounter anchor block shows readiness, biome match, and active wave/objective status; `ServerBossEvent` communicates live phase progress in-world.
- **Testing without opening the game:** JUnit 5 tests for phase state-machine transitions, timeout/abandonment cleanup, and RLE terrain-diff/restore on mock grids. Headless `/fttest` starts an encounter on a flat world, verifies mob spawn counts and injected anchor-assault goals, kills mobs via command, simulates a block edit inside the arena, and asserts victory reward + terrain diff/restore.
- **Cost, riskiest unknown, update fragility:** **2–3 weeks.** *Riskiest unknown:* restoring block entities (chests/Create machines) cleanly if `restore_on_end` is enabled inside a built base. *Mitigation:* never overwrite/restore blocks carrying a `BlockEntity` (or forbid raid anchors inside already-warded bases; snapshot-restore applies only to plain terrain blocks!). *Update fragility:* Very low.

---

#### System 11: Version-Pinned World-Geometry & Third-Party Mod Bridge (`WorldBridges`) — *Plumbing*
*NEW — absent from both Phase 1 Section 7s. Explicitly plumbing + mod-integration infrastructure.*

- **Capability:** Isolates every version-sensitive third-party mod hook (Dynamic Trees branch topology, worldgen structure bounding boxes, Create contraption/deployer/behaviour hooks) behind one `FixGate`-style version-checked bridge module that exposes clean, reloadable data rules to KubeJS and Systems 1–10.
- **Player experience:** *(Plumbing made felt)* Forests become places with specific cuttable timber shapes, generated villages and glades automatically carry living magical territories without command blocks, and custom craft surfaces ride smoothly on Create trains and contraptions.
- **Modes reached:** Exploration/Forestry, Automation (Create contraptions & deployers), Worldgen/Dungeons, Craft (Carpenter). **Second audience (builder):** Lets her inspect living trees with a scribe on walks, keeps her treehouse villages/glades seamlessly warded or veiled, and ensures custom decorative shelves never break when moved on elevators.
- **Three unrelated things built on it:**
  1. *(Points 1–6)* **Dynamic Trees Structural Harvest Rules:** reads `BranchBlock` radius/connections and `BranchDestructionData` (**[checked: DT 1.7.2 jar]**) to evaluate JSON geometry rules (straight bole length, fork angles, roots) for Carpenter timber cuts—without hardcoding Carpenter items in Java.
  2. *(None of 1–6)* **Living Structure Territories:** queries vanilla/YUNG's/Lithostitched `StructureStart` bounding boxes (and Surveyor's `WorldStructures` **[checked: Surveyor jar]**) on chunk load to auto-attach System 3 Field Auras (Veil, Sanctuary, Miasma) or System 10 Encounter anchors to generated structures via pure JSON!
  3. *(None of 1–6)* **Contraption-Safe Surfaces & Deployer Tool Compatibility:** registers `BlockMovementChecks` and `MovedBlockTransformerRegistries` (**[checked: Create 6.0.10 API]**) so `SurfaceWorks` blocks (drying stacks, shelves, vessels) travel safely on Create contraptions without losing chunk-attached process state, and attaches `BlockEntityBehaviourEvent` (**[checked: Create API]**) for custom Create machine integrations.
- **Authoring surface:**
  ```json
  {
    "bridge": "dynamic_trees_geometry",
    "rule_id": "<straight_bole_rule>",
    "species_tag": "<hardwood_family>",
    "predicate": { "min_radius": 6, "min_straight_run": 5, "max_side_branch_radius": 2 },
    "output_item": "<timber_bole>",
    "write_qualia": { "<length>": "$matched_run", "<wood_family>": "$species_family" },
    "volume_deduction": "$matched_volume"
  }
  ```
  ```json
  {
    "bridge": "structure_field_bind",
    "structure_tag": "<veiled_glade_structures>",
    "attach_field": "<veil_field>",
    "padding_blocks": 6
  }
  ```
  - **KubeJS sees:** `Bridges.inspectTree(level, pos)` (standing tree geometry summary), `Bridges.structuresAt(level, pos)`, `BridgeEvents.treeGeometryCut(e => ...)`.
  - **Stays in Java:** Version-gated bridge plugins (copied directly from `fixes/core/FixGate.java`! Each bridge declares its exact tested target mod version; if a mod updates, *only* that bridge logs a loud skip and degrades gracefully), Dynamic Trees felling/preview reader, `StructureStart` chunk-load observer, and Create `BlockMovementChecks` / `MovedBlockTransformerRegistries` / `BlockEntityBehaviourEvent` registrations.
- **What exists already & why it falls short:** Dynamic Trees 1.7.2 publishes no tree-felling event (**[checked: repo `fable.md`]**); Lithostitched's `in_structure` only filters worldgen placement (`structure-placement.md` **[checked: repo]**), not runtime field attachment; KubeJS Create has no contraption-movement or `BlockEntityBehaviourEvent` bindings (**[checked: repo `kubejs-hooks.md`]**).
- **1.21.1 NeoForge mechanisms:**
  - `DynamicTrees` `BasicBranchBlock`, `ThickBranchBlock`, `BasicRootsBlock`, `BranchDestructionData` (**[checked: DT 1.7.2 jar & repo `fable.md`]**). Felling drop-volume interception point (**[unverified: exact method inside `BranchBlock` / `FallingTreeEntity` computing log drops from `NetVolumeNode.Volume`]** — *fallback:* zero-mixin right-click "bucking/scribe" tool inspecting standing `BranchBlock`s and harvesting the shaped segment before felling!).
  - `Create` `BlockMovementChecks`, `MovedBlockTransformerRegistries`, `BlockEntityBehaviourEvent`, `IHaveGoggleInformation` (**[checked: Create 6.0.10 jar]**; exact registration methods **[unverified]** — compile-checked against Create `compileOnly` jar).
  - Vanilla `ServerLevel.structureManager()` / `ChunkAccess.getAllStarts()` + Surveyor `WorldStructures` (**[checked: Surveyor jar]**; exact chunk-load timing under C2ME **[unverified]** — *fallback:* query `StructureManager` lazily on first player proximity/field query inside the chunk).
- **Scale, unloaded chunks, multiplayer, save/reload:** All bridges are strictly event-driven (felling a tree, loading a structure chunk once, assembling a contraption). Zero per-tick polling. Structure-bound fields live in `SpatialFields`'s chunk-section cache and re-populate cleanly on chunk load with zero extra world save bloat.
- **Player discovery (EMI & Jade):** Jade on any standing Dynamic Tree branch (when holding a scribe/axe) displays the exact matching geometry rule (*"Straight Bole of 7 — Hardwood Family"*). EMI lists timber-cut geometry cards via `EmiWorldInteractionRecipe`.
- **Testing without opening the game:** JUnit 5 tests for `FixGate` version gating and branch-graph pattern matching (mock node trees for boles, crooks, forks, burls). Headless `/fttest` verifies bridge arming logs, spawns/places a Dynamic Tree or structure piece, and queries `Bridges.inspectTree` / `Bridges.structuresAt`.
- **Cost, riskiest unknown, update fragility:** **2 weeks.** *Riskiest unknown:* Dynamic Trees' falling-tree animation & leaf decay when deducting volume mid-fall (why the zero-mixin pre-fell tool is a clean, immediate fallback). *Update fragility:* Highest per-target fragility by design—which is *why* isolating all third-party version pins here protects the rest of `faetouched_engine`.

---

### 4. Architecture

#### Jar Boundaries & Module Layout: Three Tiers, Never One Monolith
1. **`faetouched_fixes` (`fixes/`, existing — untouched contract):** Stays a separate jar under Decision 0017. Holds *only* compat patches for third-party bugs (exact version pins, fail loudly, `testpack: full`).
2. **`faetouched_engine` (`engine/`, new Gradle project mirroring `fixes/`):** **One modular jar** containing Systems 1–11 as cleanly decoupled internal packages (`net.faetouched.engine.<module>`), each with an on/off toggle in `config/faetouched_engine.properties` (matching `fixes/core/FixesConfig`).
   - **Why one jar instead of eleven:** Shared canonical types (`QualiaMap`, `ConditionResult`, `LotId`) without cross-jar ABI friction; one Gradle build and source-stamp pipeline (`node tools/engine.js build|check|install`, mirroring `tools/fixes.js`); one `testpack: light` entry for `tools/testpack.js` (client-only renderers guarded cleanly behind `Dist.CLIENT`).
   - **Mixin isolation inside `engine/`:** Core modules (`QualiaCore` data, `SurfaceWorks`, `SpatialFields`, `RuleBindings`, `CompositeItems`, `LineageGraph`, `ChronicleLedger`, `EncounterDirector`, `Probes`) ship **zero mixins**. Every mixin lives inside `engine/.../bridges/` (Create `rollResults` carry, Dynamic Trees felling if used, any packet/render bridge) and passes through the **exact `FixGate` exact-version-pinning mixin plugin** from `fixes/`—so a Create or Dynamic Trees update disables *only* that bridge cleanly with a log line instead of crashing the pack.
3. **Pack Content (`minecraft/kubejs/`, `pack-data/`, `mbd2/machines/`):** Owns **100% of items, blocks, recipes, quests, NPCs, lore, and tuning**. No separate Java "content mod" jar is needed; `faetouched_engine` exposes builders/datapack registries that pack content populates.

#### What Existing Systems Do: Stay, Wrap, or Move
| Existing System | Verdict | Rationale |
|---|---|---|
| **Gases (`faetouched_gases.js`, 17 gases)** | **Stay & Wrap** (move hot loop *only* if `spark` proves lag) | Works in game, author parked a Java gas rewrite on 2026-11-27 (`gas-mod.md`). `SpatialFields` and `Probes` read `faetouched:*_cloud` blocks directly from `Level` with zero coupling to KubeJS. |
| **Wards (B-064 on `task/B-064`)** | **Keep slice 1, then Re-host on `SpatialFields`** | Once System 3 lands, Ward blocks register a `ward_exclusion` field emitter—eliminating per-spawn linear scans and adding Claim-Raid tier rules automatically. |
| **Textiles (`prototypes/textiles/plan.md`)** | **Build directly on `QualiaCore` + `SurfaceWorks`** | Migrating *before* writing temporary KubeJS hacks avoids untyped `custom_data`, 9× Create recipe clutter, `noCollision` layer workarounds, and aggregated moth frames. |
| **Recipe Pipeline (`proposals/recipe-pipeline.md`)** | **Adopt & Extend** | `tools/pack-data.js` generates clean single base recipes + `QualiaCore` formula-carry JSON side-by-side, eliminating N× recipe explosion while preserving explicit `faetouched:` IDs and offline graph checks. |
| **Stock Demand (`proposals/stock-demand-market.md`)** | **Build directly on `ChronicleLedger`** | Replaces KubeJS 20-tick block-entity polling and `/numismatics pay` command strings with event-driven capability intake and native Numismatics payouts. |
| **Claim Raids (`now.md`)** | **Build directly on `EncounterDirector` + EntityJS** | Gives biome-dependent raids crash-safe state, anchor targeting, and ZBB terrain protection while keeping mob definitions in EntityJS. |

#### Reloading Without a Restart
- **Requires restart (frozen at mod init):** Registering new physical item/block IDs, `DataComponentType`s, `AttachmentType`s, `ItemAttributeType`s, or adding/changing mixins.
- **Hot-reloadable via `/reload` (no restart):** Every Qualia axis definition, formulaic carry rule, world-process state machine, spatial field/condition rule, rule-binding/geas/contract, composite chassis/wear/attribute table, seeming/lens rule, sensory probe curve, ledger/market/dispatch table, encounter wave table, and bridge geometry rule—all loaded via `SimpleJsonResourceReloadListener` and synced to clients in one versioned `CustomPacketPayload` on login and `/reload`, followed by `SpatialFields` cache invalidation and EMI recipe/decorator refresh. *(Note: `Fixes.EMI_ACCELERATOR_REGISTRY_KEY` already handles stack-cache invalidation when startup items/blocks change.)*

#### Public Release Assessment
**Do not architect for public release during Faetouched's development.** Designing for arbitrary third-party modpacks adds 40–60% overhead (public API stability guarantees, backwards-compat save migrations, multi-version Create/NeoForge matrices, issue-tracker support) that directly taxes a solo author. *Post-pack candidates worth extracting later:* (1) **`QualiaCore` + Create Carry/Filters** (solves a major unmet need in Create 6 packs) and (2) **`SpatialFields` (Rooms, Auras & Introspectable Conditions with Jade/AgriCraft)**. Extracting them later would require stripping any pack defaults, loosening `FixGate` exact pins into tested version ranges, adding CurseForge/Modrinth docs, and picking an explicit license (MIT or LGPL).

---

### 5. Systems That Are Not For Players (Authoring, Validation, Visualization & Debugging)

Built specifically for **one human author directing AI agents**, plugging directly into the pack's existing `tools/` and `visualizer/` ecosystem:

1. **Codec-Derived Schema Export & Sub-Second Offline Pack Validator (`node tools/engine.js lint-data`):**
   - A Gradle/Java CLI entry point inside `engine/` runs the **exact production `Codec` decoders** and cross-reference checks against `minecraft/kubejs/data/` and `reference/dumps/` in <2 seconds without launching Minecraft.
   - Catches: malformed JSON, unknown qualia axes, dangling condition/probe/binding IDs, unconfirmed item/block/tag IDs (enforcing `AGENTS.md`'s confirmed-ID rule structurally!), unreachable process states, circular carry rules, and missing `en_us.json` keys. Also exports JSON Schema files for IDE/agent autocomplete.
2. **Headless Behavioral Test Runner (`tools/headless-test.js` + `/fttest`):**
   - Pure logic (qualia math, catch-up time deltas, room flood-fill, occasion deduplication, rate ratchets, encounter phases, `FixGate` gating) runs in **JUnit 5** (`gradlew test`, <5 seconds).
   - In-engine integration runs through a dedicated `/fttest run <suite>` command wired into `tools/headless-test.js --extra-mod engine/build/libs/... --flat --commands ...`: constructs minimal test rigs (Create belt/basin/fan, layered surface across chunk unload/reload, bound stack firing events, intake block across clock rollover, encounter arena), asserts expected outcomes, and writes a machine-readable JSON pass/fail report collected via `--collect-dir`.
3. **Pack Visualizer & Recipe-Graph Exporter (`minecraft/local/visualizer/engine-export.json`):**
   - On `/reload` or headless run, `faetouched_engine` dumps all active Qualia axes, **dynamic Formulaic Carry edges** (so `tools/recipe-graph.js` can trace reachability and detect exploit loops across qualia-transforming recipes, not just static JSON!), Process State Machines, Spatial Condition trees, Binding/Geas graphs, and Composite Grammars into `minecraft/local/visualizer/`.
   - Extends the existing React Pack Visualizer (`visualizer/`) with interactive State Machine, Qualia Flow, and Binding Matrix views—giving the author instant visual review of agent-authored data.
4. **In-Game Diagnostic Suite (`/ftdebug` + Client Wireframe Overlay):**
   - `/ftdebug inspect`: dumps exact canonical Qualia, Biography counters/occasion ring, Lot ID & sync seq, active Bindings, and full `ConditionResult` pass/fail tree for the held item or targeted block/entity.
   - `/ftdebug overlay rooms|fields|acoustics|encounters`: renders live client wireframes of cached room enclosures, threshold portals, aura radii, and encounter bounds in-world.
   - `/ftdebug sim <process|ledger> <days>`: dry-runs N in-game days of Stock Demand, Dispatches, or Process transitions instantaneously and prints distribution summaries (generalizing `tools/market-sim.js`).
   - `/ftdebug reload-diff`: after `/reload`, prints added/changed/removed definitions and flags any live chunks/stacks holding orphaned keys.
5. **Performance & Release Pipeline Integration (`tools/engine.js` + `tools/spark-systems.json`):**
   - `tools/engine.js build|check|install` mirrors `tools/fixes.js` (reproducible Gradle build, manifest `Faetouched-Source-Tree` git hash verified by `tools/testpack.js`, automatic `modlist.ps1` / `mod-meta.ps1` refresh).
   - Every engine tick entry point uses a distinct class/method name registered in `tools/spark-systems.json` (`net.faetouched.engine.<module>.<System>.tick`) so `tools/spark-report.js` tracks every subsystem's exact microsecond budget against Pillar 2.

---

### 6. Ranking by Leverage, First Slice & Build Order

#### Leverage Matrix

| Rank | System | Unlocks (Points 1–6 + Beyond) | Cost | Risk | Dependencies | Builder Audience |
|---|---|---|---|---|---|---|
| **1** | **1. `QualiaCore`** | Textiles, Metals, Alchemy, Wood, Graded Fillers, Create Filters, Clean EMI | 2–3 wks | Med (Create hook) | None | Invisible on deco; visual finishes free |
| **2** | **2. `SurfaceWorks`** | Textiles layers/frames, Drying stacks, Salt pans, Trestles, Lecterns, Hearth shelves | 3–4 wks | Med (BER scale) | `QualiaCore` | Tactile home/interior furniture |
| **3** | **3. `SpatialFields`** | Thresholds, Roofed sheds, Iron shadow, Comfort, Wards, Acoustics, AgriCraft | 3 wks | Med (cache invalidation) | None (reads gases) | **Crown jewel:** cottages gain real value |
| **4** | **4. `RuleBindings`** | Geasa/Enchanting, Oaths, Contracts, Warranties, Afflictions, Boss rules | 2–3 wks | Low–Med | `SpatialFields` | Opt-in cozy house rules & gifts |
| **5** | **9. `ChronicleLedger`** | Stock Demand, Commissions, War Dispatches, Calendar, DT/AgriCraft seasons | 3 wks | Low–Med | `QualiaCore`, `SpatialFields` | Festivals; artisan commissions; zero tax |
| **6** | **5. `CompositeItems`** | Equipment building, 3-part wear, Swappable linings, Modular lamps/cloaks | 4–6 wks | High (armour render + `instanceof`) | `QualiaCore`, `SurfaceWorks`, `RuleBindings` | Zero deletion; custom dyed outfits |
| **7** | **8. `LineageGraph`** | Deeds/Epithets, Maker's Hallmarks, Sympathetic lots, Batch QA, Field Notebook | 2 wks | Low | `QualiaCore` | Stamps her gifts permanently; discovery |
| **8** | **7. `Probes`** | Spark tests, Anvil ring, Safety lamp, Factory acoustics, Dowsing, Accessibility | 2 wks | Low | `QualiaCore`, `SpatialFields` | Bells, chimes, dowsing walks |
| **9** | **10. `EncounterDirector`** | Claim Raids (ZBB-safe), Ritual defenses, Mythic hunts, Noble hall visits | 2–3 wks | Med (terrain diff) | `SpatialFields`, `RuleBindings` | Non-combat visits; anti-grief protection |
| **10** | **11. `WorldBridges`** *(Plumbing)* | DT compass timber, Auto-warded structures, Contraption-safe surfaces | 2 wks | Med–High (DT felling) | `QualiaCore`, `SurfaceWorks`, `SpatialFields` | Tree walks; seamless village wards |
| **11** | **6. `Percepts`** | Glamoured ores/mobs/stocks, Veiled glades, Diagnostic lenses, Secret doors | 3–4 wks | High (Sodium/Iris) | `SpatialFields`, `RuleBindings` | Secret doors & twilight gardens |

#### Smallest First Slice That Proves the Approach in Game (2–3 Weeks)
Build the **`faetouched_engine` scaffold** (`engine/` Gradle project + `tools/engine.js` + `FixGate`-style bridge gate + JUnit 5 + offline `lint-data` + `/fttest`) with:
1. **`QualiaCore` MVP:** `QualiaMap` component + `ICustomIngredient` + Create 6.0.10 carry bridge on `RecipeApplier` (fans/press) and `BasinRecipe` + Create `ItemAttributeType` filter + `EmiRecipeDecorator` badge.
2. **`SurfaceWorks` MVP:** `ChunkProcessStore` with elapsed-time catch-up + one `LayeredSurfaceBlock` (dynamic 1–8 `VoxelShape`, shears-only loot, direct machine handoff).
3. **Minimal `SpatialFields`:** introspectable `ConditionResult` AST checking sky/roof + adjacent gas block + Jade diagnostic display.

**Live Acceptance Test:** Implement **Textiles Slices 1–2** (flax retting shedding bog miasma + scutching into 1–8 shearable layers + fan-washing graded wool through *one* Create recipe carrying Grade & Quality, sorted by a Create Attribute Filter on a Brass Funnel, shown as *one* decorated EMI recipe, and verified automatically via `tools/headless-test.js`). If this feels effortless to author and lag-free in game, every downstream system inherits the proven spine.

#### Recommended Order After the First Slice
1. **Complete `SpatialFields` + `WorldBridges` (structure & contraption hooks) + re-host B-064 Wards** → unlocks rooms, Comfort, iron shadow, AgriCraft gas conditions, and architecture-driven factories. *(Playtest gate: builder verifies Comfort & cozy surfaces; engineer verifies zero TPS regression in `spark-report.js`.)*
2. **`ChronicleLedger` + `Probes` (MVP)** → brings Stock Demand (Pillar 4), the shared calendar, DT/AgriCraft seasons, and physical assaying (spark test / ring / safety lamp) online early while metal/wood chains take shape.
3. **`LineageGraph` + `RuleBindings`** → ships silent biography/hallmark tracking early so tools gather real history immediately, and unlocks Charters/Geasa, Multiplayer Oaths, and Contracts.
4. **`CompositeItems` (after a 3-day spike on Create Deployers + Iris armour layers)** → unlocks novel equipment assembly, component wear, and swappable textile linings. *(Playtest gate: 1-week survival test before adding full content breadth.)*
5. **`EncounterDirector`** → powers Claim Raids (with ZBB safety), ritual defenses, and noble visits.
6. **`Percepts` + Dynamic Trees Bridge** → adds high-taste exploration/illusion polish (glamours, lenses, veiled glades, compass timber) on top of a stable, already-playable pack.

---

### 7. What Not To Build

| Tempting System | Why It Is Rejected |
|---|---|
| **Custom Machine, Power, or Multiblock Framework** | Directly duplicates Create 6.0.10 and Multiblocked2 21.1.3 (Pillar 3). Every week spent maintaining pipes or multiblock patterns is a week stolen from gameplay mechanisms. |
| **Custom Mob AI & Animation Engine** | EntityJS 1.5.2 (already installed and smoke-tested in B-046) + GeckoLib 4.9.4 + borrowed Alex's/Twilight/Mowzie's goals already cover almost the entire mechanics menu (`custom-mobs.md`). `EncounterDirector` injects targeted squad goals without rebuilding mob frameworks. |
| **Custom Quest, Dialogue, or Stage Store** | FTB Quests, Easy NPC, FTB Teams, and AStages already exist and have working bridges. `RuleBindings` and `ChronicleLedger` call their APIs instead of maintaining duplicate progression stores. |
| **Full Java Gas Rewrite or Block-in-Block Logging Mod** | Explicitly parked by the author on 2026-11-27 (`gas-mod.md`). Porting ~4,000 lines of tuned gas rules risks silent behavior drift for 15–23 sessions when wrapping the existing cloud blocks gives Systems 3 and 7 everything they need in days. Revisit *only* if `spark` proves gas ticks bottleneck factories. |
| **Generic RPG Skills, XP Trees, or Random Affix-Loot Engine** | Bog-standard number-go-up modding that contradicts the pack's thesis ("verbs and physical memory, not arithmetic"). Apothic Attributes already supplies combat attributes where assemblies or bindings genuinely need them. |
| **Custom Vanilla Recipe-Removal / Anvil-Disabling Mod** | `Reliable Recipes` 3.9.0 (**[checked: jar]** already ships `RepairItemRecipeMixin`, `AnvilMenuMixin`, `GrindstoneMenuMixin`, `PotionBrewingMixin`), `Reliable Remover`, `Item Obliterator`, and KubeJS already cover suppression cleanly. |
| **Structural Physics / Load-Bearing / Finite Realistic Fluids** | High TPS cost at Factorio scale (Pillar 2), endless edge-case griefing for builders (collapsing cottages!), and orthogonal to the fae-engineer fantasy. |

---

### 8. Questions for the Author

1. **Create Component Propagation: Version-Pinned Bridge vs. Static Recipe Expansion?**
   - *Choice:* Use a small, `FixGate`-version-pinned MixinExtras bridge on Create 6.0.10's `RecipeApplier` / `rollResults` callers (zero recipe duplication, supports 2-input Create recipes like alloying and weaving, needs re-checking when Create updates) **vs.** static per-variant recipe generation in `pack-data.js` (zero Create mixins, but explodes recipe count and blocks 2-input Create qualia recipes).
   - *Recommendation:* **Version-pinned Create bridge** with `FixGate` discipline—it protects Pillar 3 (keeping Create as the real mechanical backbone) and Pillar 5 (clean EMI).

2. **Pause Textiles Briefly to Make It the First Client of `faetouched_engine`?**
   - *Choice:* Build `prototypes/textiles/plan.md` immediately in KubeJS (accepting untyped `custom_data`, 9× Create recipes, `noCollision` layers, and aggregated moth frames as throwaway work) **vs.** build the 2–3 week `faetouched_engine` First Slice first so Textiles Slices 1–2 ship cleanly on `QualiaCore` + `SurfaceWorks`.
   - *Recommendation:* **Build the First Slice first** and use Textiles Slices 1–2 as its live acceptance test—saves writing and later tearing out temporary KubeJS workarounds.

3. **One Modular `faetouched_engine` Jar vs. Multiple Smaller Jars?**
   - *Choice:* One modular Gradle project (`engine/`) with per-module toggles beside `fixes/` **vs.** splitting into 3–5 independent mod jars (e.g., Qualia, Spatial, Perception, Ledger).
   - *Recommendation:* **One modular jar with per-module toggles.** Keeps shared types, source stamping, Packwiz releases, and AI-agent iteration fast; individual modules remain cleanly separated by package if anything is ever extracted later.

4. **Client Perception / Disguise Rendering Depth (`Percepts`):**
   - *Choice:* Start with server-sent virtual block-packet spoofing + entity/item disguises + `JadeRayTraceCallback` anti-spoiler (100% compatible with Sodium 0.8.14 and Iris 1.8.14 shaders) **vs.** invest early in custom `AddSectionGeometryEvent` shader-level client mesh swaps for real-time spyglass transitions.
   - *Recommendation:* **Packet spoofing + Jade anti-spoiler first**, adding `AddSectionGeometryEvent` lens overlays only after a 1-day Iris shader spike confirms clean rendering.

5. **Claim Raid Terrain Policy (`EncounterDirector` + `Zombies Break & Build`):**
   - *Choice:* Restrict ZBB to dedicated EntityJS raid mobs and enable optional plain-terrain snapshot-and-restore on raid arenas (keeping builders' creations completely safe) **vs.** permanent terrain destruction restricted strictly to unclaimed frontier zones.
   - *Recommendation:* **Dedicated EntityJS raid mobs + frontier-only anchors + optional plain-terrain restore** (never touching blocks with `BlockEntity`s), giving raids real siege pressure without risking anyone's home.

6. **Strictly Private Infrastructure vs. Designing for Public Release?**
   - *Choice:* Optimize `faetouched_engine` purely for Faetouched's exact mod list and fast iteration **vs.** engineer public APIs and broad version compatibility upfront for Modrinth release.
   - *Recommendation:* **Strictly private during pack development.** Extract high-value pieces (like Create Qualia/Filters or `SpatialFields`) only after Faetouched itself has proven them in play.

---

## Direction

**Stance & Taste Choices Made:**
- **Strict mechanism-over-content discipline:** Treated Phase 1's six content systems (and `now.md`'s Claim Raids, `stock-demand.md`, `textiles.md`, `gases.md`) purely as requirements and test cases. Every proposed system is a domain-agnostic runtime capable of carrying at least three unrelated gameplay systems—including non-combat, builder-facing, and automation-facing uses.
- **Jar-verified leverage over speculative plumbing:** Rather than proposing blank-slate rewrites, audited the actual installed 1.21.1 jars and anchored the architecture on underused public hooks already sitting in the pack (`Create`'s `ItemAttributeType` & `KineticNetwork` & contraption APIs, `EMI`'s `EmiRecipeDecorator`, `Jade`'s `JadeRayTraceCallback`, `Sodium`'s `AddSectionGeometryEvent`, `AgriCraft`'s `AgriGrowthConditionRegistry` & `SeasonLogic`, `Dynamic Trees`'s `SeasonProvider`, `FTB Teams`'s `TeamCollectPropertiesEvent`, `Numismatics`'s `GlobalBankManager`, `Tooltip Overhaul`'s NBT frames, and `Reliable Recipes`'s existing anvil/repair mixins).
- **Zero-lag, zero-content-mod architecture:** Chose one modular `faetouched_engine` jar (zero hardcoded content, zero core mixins, version-pinned `FixGate` bridges) paired with offline Codec validation, `/fttest` headless verification, and Pack Visualizer export—optimized for one human author directing AI agents rather than a traditional multi-developer studio.
- **No invented lore or pack IDs:** All data sketches use `<placeholder>` identifiers; no real pack item, block, or recipe IDs were authored.

---

## Summary

Proposed a modular, data-driven NeoForge 1.21.1 engine (`faetouched_engine`, beside `faetouched_fixes`) comprising eleven orthogonal functionality systems—six absent from both Phase 1 Section 7s (`SpatialFields`, `Percepts`, `Probes`, `ChronicleLedger`, `EncounterDirector`, and `WorldBridges`) plus five re-architected around verified jar APIs (`QualiaCore` with Create `ItemAttributeType` filters and `EmiRecipeDecorator`, `SurfaceWorks`, `RuleBindings`, `CompositeItems`, `LineageGraph`)—alongside offline Codec validation, `/fttest` headless verification, and Pack Visualizer exports. Recommends launching with a 2–3 week First Slice proven directly on Textiles Slices 1–2.

**Problems hit:**
- `node tools/jar.js list create-1.21.1-6.0.10 item/itemAttribute` and `list CreateNumismatics api` exited 1 (no matching paths); located Create's `ItemAttributeType` via `grep` and Numismatics' `GlobalBankManager`/`BankAccount` via `list ... content`.
- Seven `jar.js list` outputs were middle-truncated by tool size limits; target API packages remained readable in the returned output.
- `node tools/jar.js class` is outside this read-only run's allowed commands, and `jar.js` reads only `minecraft/mods/` (not NeoForge/vanilla library jars); exact bytecode parameter descriptors and uninspected NeoForge event signatures are marked `[unverified]` with explicit fallbacks.
- No files were modified and no builds, servers, or web fetches were run.
