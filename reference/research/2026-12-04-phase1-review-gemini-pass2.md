# Phase 1 Review (Second Pass): Gemini Answers the Fable Reviewer's 26 Findings

- **Reviewed commit:** `a1b69782` on `main` (mod code last changed in `5ee34918`; confirmed `git diff a1b69782 -- suite` is empty)
- **Inputs:** Fable's blind first pass (`reference/research/2026-12-04-phase1-review-fable.md`, lines 1–275, findings F1–F26) and Gemini's blind first pass (`reference/research/2026-12-04-phase1-review-gemini.md`, findings G1–G19)
- **Reviewer:** Gemini Neon XHigh (read-only run; cannot compile, run tests, start a server/client, or run `jar.js class`)

---

## 1. Verdicts on the Fable findings

### F1. A `weighted` combine applied merge by merge behaves as `lowest`

- **Verdict:** **Confirm** (with one nuance on the author's options).
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/Combines.java:49-59, 88-93` (`weighted` computes `Math.floorDiv(sum, total)`), `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:117` (calls `shape.combine` with exactly two portions), `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java:22` (`merge(T a, int amountA, T b, int amountB)` takes two sides and no context/random source), `suite/qualia/docs/qualia-files.md:75` (warns of pairwise drift for `min_share` only), and `knowledge/apis/suite-qualia.md:212` (*"A merge has no random source"*). The arithmetic holds: `floorDiv(1000 * 70 + 10 * 90, 1010) = 70` indefinitely, and pairwise equilibration of uneven cells drifts downward and depends on merge order (as the Qualia analyst's levels `1, 2, 3` probe also shows).
- **Nuance:** `knowledge/apis/suite-qualia.md:212` explicitly commits that a merge has no random source, so stochastic rounding reverses that design rule (and makes two identical pipe fills disagree); keeping a container-side accumulator in Hand and Hearth vessels or Effluvia cells before landing onto extracted stacks avoids randomness on stacks at the cost of vessel-internal state. Either way, `Merger`'s signature cannot express multi-portion merges or carry context/randomness.
- **Where it ends:** **the author's call** on what repeated blending stores; **fix now** on opening `Merger`'s signature once (multi-portion + context/random/carrier, with F19 and G12).

### F2. Rules are already evaluated on a client, and the types that cannot answer there answer zero in silence

- **Verdict:** **Amend** (fault and outcome confirmed; refine *"in silence"*).
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:171, 468-479` (reads item `number` formulas with `HeddleApi.rules(level.registryAccess())::quantity` and evaluates them on the client level in `onItemModifiers`), `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:63, 78, 82` (one shared `TypeLookup` per JVM), `suite/heddle/src/main/java/dev/acemagex/heddle/compat/kubejs/HeddleKubePlugin.java:40-41` (`ScriptType.SERVER` only), `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/PredicateRules.java:199-200`, `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Bound.java:47`, `suite/heddle/src/main/java/dev/acemagex/heddle/rule/TypeLookup.java:138`, `knowledge/apis/suite-heddle.md:224`, and `suite/qualia/docs/effects.md:70`.
- **Amendment:** `suite-heddle.md:224` still leaves client evaluation open while `effects.md:70` already ships it, and single-player diverges from dedicated-server clients. Refine *"in silence"*: `loot_number` (`PredicateRules.java:199-200`) truly returns `0.0` in total silence on a client level, whereas an absent KubeJS server-script quantity on a dedicated server's client logs once in the client log through `Bound.first()` -> `TypeLookup.warnUnknown` (`Bound.java:47`, `TypeLookup.java:138`), while still showing the wrong/absent bonus in the tooltip. (Confirming the tooltip split end-to-end requires a real client joined to a dedicated server.)
- **Where it ends:** **fix now** (a contract rule every registered type follows before Knack and Stint); which of the two options to take is **the author's call**.

### F3. Heddle's sync has no test, and several of its promises can be broken without one failing

- **Verdict:** **Confirm**.
- **What I read:** `git ls-files suite` (no test class in `suite/heddle/src/test/` touches `sync/`), `git grep SyncPayload suite/heddle/src/test` (0 hits), `git grep NETWORK_FORMAT suite/qualia/src/test` (0 hits), `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java`, `Channel.java`, `SyncPayload.java`, `suite/heddle/src/main/java/dev/acemagex/heddle/client/HeddleClient.java`, `suite/qualia/src/main/java/dev/acemagex/qualia/net/FormatPayload.java:25`, `suite/qualia/src/test/java/dev/acemagex/qualia/value/ValuesTest.java:127-133` (round-trip only, no pinned byte check), `minecraft/kubejs/server_scripts/test_world/tests/h1_heddle_core.js:65`, and `h3_qualia_core.js:100-105` (server channel count only; client row skipped on dedicated headless runs).
- **Where it ends:** **fix now** (tests).

### F4. Two of Qualia's three saved forms carry no format number

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/AppliedEffects.java:16` (`Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT)` — adding a `"format"` field later would parse as `minecraft:format` in today's codec), `suite/qualia/src/main/java/dev/acemagex/qualia/effect/KeptHealth.java:20, 57-59` (writes bare `{health: <float>}`), `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:115-119`, contrasted with `suite/qualia/src/main/java/dev/acemagex/qualia/value/QualiaValues.java:33-37` (`{format: 1, values: {...}}`), and `knowledge/apis/suite-heddle.md:158` / `knowledge/apis/suite-qualia.md:235`.
- **Where it ends:** **fix now** (stored format).

### F5. `gas` is a carrier a pack maker can write and nothing can ever read or write

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/Carrier.java`, `suite/qualia/src/main/java/dev/acemagex/qualia/value/StackValues.java:30-35` (`instanceof` maps every `FluidStack` to `Carrier.FLUID`), `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:111-118, 128-138` (`Carrier.GAS` always yields empty / default / `false`), `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:64, 94-120` (writes refused; merges skip carrier check), `suite/qualia/src/main/java/dev/acemagex/qualia/quale/QualeReader.java:163-168` (confirming the Qualia analyst's addition: `"carriers": ["fluid"], "combine": "lowest"` bypasses the gas check and still merges gas `FluidStack`s), `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryReader.java:257-259`, `suite/qualia/src/main/java/dev/acemagex/qualia/rule/RuleSupport.java:37-43`, `suite/heddle/src/main/java/dev/acemagex/heddle/api/Medium.java:30-33`, and `suite/qualia/docs/qualia-files.md:24, 110`.
- **Where it ends:** **the author's call** before release (since `carriers` is in the stored file schema, and before phase 3a Effluvia).

### F6. The second of the five shapes holds at the `api` and not behind it

- **Verdict:** **Amend** (confirm `QualiaCore.read` and recipe ingredients; refute the item-model-property claim).
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:128` (`read(Object, Quale)` takes no `RuleContext`), `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/QualeIngredient.java:64`, `QualeFluidIngredient.java:59`, `DemandCheck.java:41-44`, `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:546`, and `suite/qualia/src/main/java/dev/acemagex/qualia/look/ItemPropertyValues.java:59-67`.
- **Amendment:** `Ingredient.test(ItemStack)` and `FluidIngredient.test(FluidStack)` genuinely receive no `Level` or game time. Item model properties **do** have a level available: `ClientLook.java:546` receives `(stack, lvl, holder, seed)` from `ItemProperties.registerGeneric` and drops `lvl` (and when `lvl` is null in a GUI slot, `Minecraft.getInstance().level` exists on the client). The other internal callers (`LookPlan`, `Effects`, `Life`, rule types, `QualiaReadScript`) also have a level or `RuleContext` in hand if `QualiaCore.read` later accepts one. Only recipe ingredients are structurally cut off from a level.
- **Where it ends:** **later (phase 3b)**, scoped to recipe ingredients.

### F7. Every living entity that joins a level is reconciled in full, files or no files

- **Verdict:** **Confirm** (with one guard refinement).
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:235-238, 270-334, 345-358`. `onJoin` calls `reconcile` for every server-side `LivingEntity`, and with no effect files `reconcile` still allocates maps/lists/plan, runs `health()` (reading `MAX_HEALTH` modifiers), and performs `particles.computeIfAbsent` followed by `remove`.
- **Refinement:** If the fast-path guard is placed in `reconcile` (not just `onJoin`), it must also check that `le` is absent from `particles.get(level.dimension())`; otherwise removing a particle-only effect file on `/reload` would leave stale particle entries ticking because such an entity carries neither `qualia:effects`, `qualia:health`, nor `attributesSeen`. On `onJoin` alone, F7's four conditions suffice since `onLeave` removes `le` from `particles`.
- **Where it ends:** **fix now** (small).

### F8. A channel that is not sent leaves the client on its old value with no sign, and three channels send whole files as text

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:52, 102-117` (`Manifest` carries `channels.keySet()`, not the channels actually sent; `send` returns on encode failure or `> 1_000_000` bytes without clearing the client), `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:249-257`, `quale/Definitions.java:123-127`, `effect/Effects.java:127-131, 146-150`, and `carry/CarryRules.java:73-77` (all three channels send raw uncompressed JSON strings; see also New Finding N3 on `CarryLoader` missing `SYNC_GUIDANCE`).
- **Where it ends:** **later** (before public release).

### F9. Client code that only a client proves

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/src/main/resources/qualia.mixins.json:2, 13` (`"required": false`, `"defaultRequire": 0`), `suite/qualia/src/main/java/dev/acemagex/qualia/client/mixin/LevelRendererMixin.java:18`, `LivingEntityRendererMixin.java:31-32, 40-41`, `MinecraftMixin.java:18`, `suite/build.gradle`, `suite/qualia/build.gradle`, and `tools/suite.js:104-137, 306, 343` (Rule 4 checks only mixin class placement, never target existence).
- **Note for the build check:** `LevelRendererMixin` (`renderLevel`) and `MinecraftMixin` (`shouldEntityAppearGlowing`) omit descriptors in `method = "..."`, and `@Mixin`/`@At` strings sit in bytecode annotation attributes (not plain constant-pool method refs), so the `tools/suite.js check` rule will need to inspect annotation attributes (or `javap -v`) and resolve both `@Mixin` target methods and `@At(target)` owner/member descriptors against the patched NeoForge jar.
- **Where it ends:** **fix now** for the `tools/suite.js check` mixin-target rule; **later** for an automated client smoke run.

### F10. The version ranges in `neoforge.mods.toml` promise more than was ever run

- **Verdict:** **Confirm**.
- **What I read / ran:** `suite/qualia/src/main/templates/META-INF/neoforge.mods.toml:20, 59` (`neoforge [21.1,)`, `heddle [0.4,)` — plus optional `emi [1.1,)` despite reflecting on internal `WidgetGroup.widgets`), `suite/heddle/src/main/templates/META-INF/neoforge.mods.toml:16` (`neoforge [21.1,)`), `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:109` (`AttachmentType.Builder.sync`), `client/QualiaClient.java:64` (`GatherSkippedAttributeTooltipsEvent`), `suite/qualia/README.md:26` (*"Heddle 0.4 or later"*), `suite/qualia/docs/effects.md:65` (`health`, `light`, `time_of_day`), `entities.md:81-87`, `rules.md:18-24` (`heddle:outcome`, `this_entity`), and `api-sketch-0.8.md:462` (already says `Heddle 0.5`). `git grep entityUntilRemoved suite/qualia/src/main` and `git grep blockSubject suite/qualia/src/main` both returned 0 hits, confirming Qualia uses no Heddle 0.5.0 Java methods while its docs depend on 0.5.0 rule types and the loot bridge.
- **Where it ends:** **fix now** (pin `[21.1.265,)` and `[0.5,)`, plus `qualia/README.md:26`; finding an older minimum NeoForge build would require NeoForge's 21.1 changelog or running older builds).

### F11. A carry rule's `target` is one flat ID for recipes and processes alike

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/MadeEvent.java:30`, `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryRules.java:49-54` (one rule per target ID), `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:223` (`byId.containsKey(target)` — a process sharing an ID with a recipe would also attach its carry lines to that recipe in EMI), and `knowledge/apis/suite-qualia.md:107-115`.
- **Where it ends:** **the author's call** (before phase 2b Stint and Hand and Hearth).

### F12. A plain string in a look file's `name.text` is shown as written, though the page says it reads "as a quale file's `name`"

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/docs/look.md:125` (*"written as a quale file's `name`"*), `suite/qualia/src/main/java/dev/acemagex/qualia/look/LookReader.java:61-63, 262-265` and `client/ClientLook.java:234` (uses `ComponentSerialization.CODEC`, where a bare JSON string decodes as literal text), contrasted with `suite/qualia/src/main/java/dev/acemagex/qualia/quale/QualeReader.java:183-184, 263-264` (`Component.translatable`) and `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:131` (`Component.translatable`).
- **Where it ends:** **fix now** (make bare strings translation keys across all file kinds; **the author's call** only if choosing literal instead).

### F13. `look.md` says a levels quale's item property counts from 0; it counts from 1

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/docs/look.md:136` (*"a level's position from 0"*), `suite/qualia/src/main/java/dev/acemagex/qualia/shape/LevelsShape.java:91-93, 101-103` (`min() = 1`, `read(stored) = stored`), and `suite/qualia/src/test/java/dev/acemagex/qualia/look/ItemPropertyTest.java:40` (expects `2.0f` for stored `2`).
- **Where it ends:** **fix now** (doc).

### F14. Rule settings are never checked for unknown keys, while every Qualia file refuses one

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/ConditionType.java:15` (*"ignore what you do not read"*), `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Builtins.java`, `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeQuantity.java:35-43`, `suite/qualia/src/main/java/dev/acemagex/qualia/rule/SetQuale.java:93-134`, and `suite/qualia/docs/qualia-files.md:32, 96`.
- **Where it ends:** **the author's call** — and **fix now** if the author chooses "refuse", before Knack and Stint register rule types. (I am amending G15 in Section 4 to match this split.)

### F15. Names to settle before a release

- **Verdict:** **Amend** (confirm all four items; expand the missing reserved-name list and note a runtime consequence of the `qualia:quale` collision).
- **What I read:** `suite/qualia/docs/shapes.md:35` vs `api/Shape.java:33`, `rule/QualeQuantity.java:21` vs `recipe/QualiaRecipes.java:20` (both `qualia:quale`), `compat/kubejs/QualiaScript.java:95-107, 124-126` vs `api/QualiaApi.java:53, 87` (`set` and `qualia`), and `suite/qualia/docs/entities.md:81, 90` & `rules.md:18` vs `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/LootBridge.java:151-155` (`this_entity` can be a player breaking a block).
- **Amendment:** (1) `shapes.md:35` omits **both** `stored` (already in `Shape.RESERVED`) and `subject` (missing from `Shape.java:33` too — G7). (2) The `qualia:quale` collision is not only a naming hazard for pack makers: `DemandWalker.java:16, 41` matches any JSON object with `"type": "qualia:quale"` inside any recipe codec, turning a Heddle `qualia:quale` quantity inside a recipe into a `RecipeIndex` parse failure (see New Finding N2).
- **Where it ends:** `shapes.md` (`stored` + `subject`) and the loot warning wording **fix now**; the shared names **the author's call** (with `qualia:quale` either renamed or guarded in `DemandWalker` before Phase 2).

### F16. Stale text

- **Verdict:** **Amend** (confirm every stale-text item and the author's-call batch; promote bare `"quale"` in `Demand.java:48` to **fix now**).
- **What I read:** `suite/qualia/README.md:3, 5` (`0.8.0` vs `gradle.properties:3` `0.8.1`), `lacks` missing from `suite/qualia/docs/qualia-files.md:45`, `effects.md:44`, `look.md:31`, `scripts.md:30`, `commands.md:20`, `suite/heddle/docs/rules.md:191-198, 213, 269, 287`, `suite/qualia/docs/testing.md:7`, `look.md:163-170`, `scripts.md:117` (contradicted by `testing.md:38` and `h3_qualia_core.js:68`), `look.md:139` (`//` in `json` fence); plus the batch items: `QualeReader.java:199` vs `LookReader.java:276-281` (`colour`), `LifeReader.java:56-57` vs `EffectReader.java:56-57` / `LookReader.java:40` (`entities` vs `on`), `QualiaCommands.java:322, 327, 353, 540, 586` (`-1` error return), `HeddleCommands.java:287` (`Math.round`) vs `QualiaCommands.java:568` (`Math.floor`), and `Demand.java:48` (`ResourceLocation.tryParse(q)` without checking `q.contains(":")`).
- **Amendment:** `Demand.java:48` turning `"quale": "purity"` into `minecraft:purity` — which can never be a valid quale because `minecraft` is a refused quale namespace — is an unambiguous bug, not a taste call. Move it from **the author's call** to **fix now** (refuse missing `:` or `minecraft:`/`qualia:` namespaces in `Demand.read`).
- **Where it ends:** **fix now** for the stale docs and `Demand.java:48`; **the author's call** for the remaining batch items.

### F17. Heddle reserves no setting names, and one Qualia rule type breaks on any key Heddle adds

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:33-35, 73, 151-154` (strips `subject`, leaves `type` and `reason`), `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeIs.java:29, 60-65` (`OWN = Set.of("type", "reason", "quale", "carrier")`), and `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/Demand.java:27`. Stripping all Heddle-owned metadata keys (including `reason`) before `parse` while keeping the unstripped JSON on `source()` — and exposing Heddle's reserved key set in `api` so `Shape.RESERVED` can inherit it — prevents future breaks cleanly.
- **Where it ends:** **fix now** (rule every registered type follows).

### F18. A type's `parse` runs on worker threads, in parallel, before the mod's own data, and no page says so

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/HeddleLoot.java:111-118`, `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Bound.java:59-84` (re-parses lazily when `generation` advances after script reload, on whichever thread next evaluates), `suite/qualia/src/main/java/dev/acemagex/qualia/quale/Definitions.java:68, 88-90` (`forReadCheck` workaround proving Qualia had to guard against loot-before-listener order), and `suite/heddle/docs/rules.md:81, 307-337` (mentions threads only once, for `random`, and says nothing about worker-thread parallel `parse` or evaluation threading).
- **Where it ends:** **fix now** (documentation on the registration page and `*Type` Javadocs).

### F19. A merger is told nothing of where it runs

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java:22` and `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:155-159, 243-244` (lines 155–156's own comment acknowledges that `EffectiveSide.get()` answers client outside the server's thread group, yet line 244 still relies on `core.threadSet()` inside the merger because `Merger.merge` passes no side or context).
- **Where it ends:** **fix now**, bundled into the single `Merger` signature update with F1 and G12.

### F20. More promises of Heddle's that no plain test would miss

- **Verdict:** **Confirm**.
- **What I read:** `suite/heddle/src/test/java/dev/acemagex/heddle/rule/RulesTest.java:186-204` (`warnUnknown` never exercised through `Bound`), `SubjectsChanceIfTest.java:173-183, 234-243` (`Outputs.focus` tested only on `Outputs.none()`; `chance` tested only with constant probabilities, never a `random` probability), `QuantitiesPickGuardTest.java:224-262` (`pick` tested only with constant weights), `TestContexts.java:17` (`isClientSide` is always `false`, leaving `BoundRules.java:122`'s client guard untested), and `VanillaBridgeTest.java:1-122` (`LootBridge.enter`/`exit` never tested directly).
- **Where it ends:** **fix now** (tests).

### F21. Smaller things in the engine

- **Verdict:** **Amend** (confirm almost all items; **refute** one claim; note one bytecode check I could not run).
- **What I read:**
  - **Refuted:** F21 says *"inside an outcome focused on a named slot, later steps see the stack as it was when the focus began, which `RuleContext.focus`'s Javadoc states and no pack maker's page does."* False — `suite/heddle/docs/rules.md:75` explicitly states it: *"a focus takes the slot's stack when its outcome starts, so an unfocused `if` inside a focused sequence reads the stack from before the sequence's earlier steps."*
  - **Confirmed:** `Heddle.java:140-142` & `merge/MergersImpl.java:44` (no namespace check on mergers; first-come wins); `api/DataFormat.java:118` (defaults `oldest = current` unless set, vs `suite-qualia.md:236`); `script/ScriptTypes.java:135-136, 172-173, 206-207` (rethrows `VirtualMachineError`, letting `StackOverflowError` escape on self-calling script rules); `api/Outputs.java:125` vs `:87, 93, 155` (`Arrays.asList` allows `set(i, null)` on positional lists while named slots forbid null); `rule/BoundRules.java:53, 90, 127` (Java rule types are not caught, unlike script types); `vanilla/HeddleLoot.java:142, 174` & `LootBridge.java:72` (session-wide `AtomicBoolean` log flags); `vanilla/PredicateRules.java:95, 123` (`WARNED_MISSING` retains a closed world's `ReloadableServerRegistries`); and `api/package-info.java`, `RuleReader.java`, `RuleTypes.java`, `Mergers.java`, `Medium.java`, `SyncChannel.java`, `RegisterHeddleEvent.java:68-69` (only `Registrar` says *"Implemented by Heddle"*; the other five interfaces and `package-info.java` do not forbid third-party implementation).
  - **Unverified in bytecode:** `suite/heddle/docs/rules.md:160` (*"scripts load after loot tables at server start"*). `node tools/jar.js grep kubejs-neoforge AddReloadListenerEvent` confirms `KubeJSServerEventHandler` hooks `AddReloadListenerEvent`, but `jar.js class` is disallowed here; run `javap -c` on `dev.latvian.mods.kubejs.server.KubeJSServerEventHandler` (or log listener order on a headless boot) to settle it.
- **Where it ends:** `package-info.java` and interface Javadocs **fix now** (and clearing `WARNED_MISSING` + resetting `THREW`/`TOO_DEEP_LOGGED` per reload are trivial fixes worth bundling with G16); the `rules.md:75` claim is **withdrawn**; the remaining items stay **the author's call** / **later** as F21 lists.

### F22. A stored value that a changed definition makes equal to the default still counts as stored

- **Verdict:** **Amend** (fault confirmed; move "Where it ends" from **later** to **fix now**).
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:48-56` (`isStored` checks `values.get(quale.id()) != null` without landing or comparing against `defaultValue()`), `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:181-183` (also hardcodes `isStored = true` and emits a `QualeValue` even when `read == defaultValue`), `suite/qualia/docs/display.md:14`, and `qualia-files.md:83-84, 108`.
- **Amendment:** This breaks not only on rare default changes, but immediately on any command/loot stack created with an explicit default entry (`[qualia:values={format:1,values:{"x:y":0}}]`), violating `display.md:14`, `stored: true` ingredients, and omitted-`when` look/effect rules. Because fixing `Values.isStored` and `QualiaCore.values` is a two-line change with zero interface impact, it should not wait.
- **Where it ends:** **fix now** (matching G9).

### F23. Landing a computed number can fall one unit low when a negative part cancels

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/shape/Landing.java:13, 24-29` (`ULPS = 4`, tolerance `4 * Math.ulp(v)`) and `suite/qualia/src/main/java/dev/acemagex/qualia/shape/NumberShape.java:111-118`. In IEEE 754 `double`, `-28 + 0.29 * 100 = 0.9999999999999964` (`|v - 1.0| = 3.55e-15 > 4 * Math.ulp(v) = 4.44e-16`), so `floor` skips the snap and lands on `0` instead of `1` because rounding error scales with operand magnitude rather than result magnitude.
- **Where it ends:** **later** (with a regression test added now).

### F24. Qualia can take off an effect it did not give

- **Verdict:** **Confirm**.
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:377-391`, `suite/qualia/src/main/java/dev/acemagex/qualia/effect/EffectPlan.java:194-198, 237-249`, and `suite/qualia/docs/effects.md:124`. `isQualias` checks only `duration == INFINITE && amplifier == recorded`, so a pre-existing infinite mob effect at the same amplifier is adopted as Qualia's, has its cures rewritten, and is stripped when the quale drops. (I could not check NeoForge's patched `MobEffectInstance.update` in bytecode; F24's `/effect give ... infinite` command on the headless server settles that end-to-end.)
- **Where it ends:** **later** (alongside milk/potion tracking and G10), with the exception added to `effects.md` **now**.

### F25. The `api` package shows Qualia's own wiring, and lacks what a filter screen needs

- **Verdict:** **Amend** (confirm both halves; correct F25's Check; tighten "Where it ends").
- **What I read:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:299, 311` (`install`, `Services`), `api/Quale.java:35, 44, 50, 56`, `api/QualeChangedEvent.java:24`, `api/Shape.java:27-128`, `look/ItemPropertyValues.java:43` (`instanceof LabelsShape` cast because `Shape` cannot enumerate labels), `display/Lines.java:135-139` (bitmask assumption because `Shape` cannot summarize/enumerate unordered values), and `suite/qualia/README.md:34, 46, 49`.
- **Amendments:**
  1. **Check correction:** `new Quale(...)` with a default outside `[shape.min(), shape.max()]` compiles, **but throws `IllegalArgumentException` at runtime** (`Quale.java:56`). What `new Quale(...)` *actually* lets past the loader's checks are: `fluid`/`gas` without `combine`, `gas` with `lowest` and no `min_share`, `minecraft:`/`qualia:` namespace, overlapping `bands`, `bands` on an unordered shape, and an unlanded `labels` default (e.g., two labels from the same mutually-exclusive group).
  2. **Where it ends:** Javadoc alone does not stop `QualiaApi.Services` (and `HeddleApi.Services`) from breaking binary compatibility on every minor release that adds a service method (as `suite/qualia/README.md:34, 46, 49` already documents across 0.4, 0.5, and 0.8); moving `Services`/`install` behind an internal SPI / `ServiceLoader` (G11) is **fix now**. Adding default methods on `Shape` for finite value enumeration/summary (joined with G4) and test wording is also cheapest **fix now** before any third-party `Shape` exists.
- **Where it ends:** **fix now** for hiding `Services`/`install`, tightening `Quale`/`QualeChangedEvent` Javadoc/visibility, and adding default summary/enumeration methods to `Shape`.

### F26. Qualia's rule types and its two biggest classes have no plain test

- **Verdict:** **Confirm**.
- **What I read / ran:** `git ls-files suite/qualia/src/test` (no plain test covers `Life`, `Effects.reconcile`, `SetQuale.apply`, `QualeIs.test`, `QualeQuantity.value`, or `QualiaCore.write`), `suite/qualia/src/test/java/dev/acemagex/qualia/value/ValuesTest.java` (never tests `labels` with groups through `Values` or merging unlanded values), `rule/RuleReadTest.java` (parse refusals only), and `carry/CarryFormulaTest.java:191-205` (fixed `u.draw = 0.6` without verifying `pick` makes exactly one draw).
- **Where it ends:** **fix now** for the three surviving mutants' tests; game-bootstrap classes wait on the open `unitTest` decision.

---

## 2. Overlaps between the two first passes

| Fable | Gemini | Shared fault and where the two passes differ |
|---|---|---|
| **F1, F19** | **G12** (mergers) | Same bottleneck on `Merger`/`Mergers` from three angles: repeated pairwise floor drift and order dependence (F1, run), missing side/context/`EffectiveSide` hazard (F19), and `min_share` evaluated pair by pair (G12). Both end **fix now** to open `Merger` once; F1 adds the author's call on blending behaviour; G12 adds `QualiaScript.json(Boolean)` + `Qualia.carry` named outputs (**fix now**) and later-phase hooks (**later**). |
| **F2** | **G16** (tooltip formulas) | Same fault: client evaluation of item `number` formulas diverges between single-player and dedicated server, while `suite-heddle.md` still treats client evaluation as an open question. F2 frames the contract fix (**fix now** / **author's call**). |
| **F5** | **G2** | Same dead-end `Carrier.GAS`. F5 adds that `"carriers": ["fluid"], "combine": "lowest"` bypasses the gas check; G2 adds `CarryReader`/`RuleSupport` refusals and `Medium`/`MediumEngine` lacking `drain`. Both end **the author's call** on `gas`; G2 asks **fix now** for `drain` (timing could also be phase 3b as a `default` method). |
| **F9**, "Heddle alone" | **G19** | Both flag `tools/suite.js server --bare` never booting Heddle alone (Fable ran Heddle alone by hand and proved it passes today; both want an automated `--bare` check) and Rule 4 gaps (F9 adds mixin-target validation; G19 adds own-`client`-package references, `EmiPluginFirstLoadTest` reaching zero pages, and `TankQualia` per-face fallback). |
| **F12, F13, F15, F16** | **G18** | Shared doc bugs: `look.md:125` literal string (F12), `look.md:136` 0-based `levels` (F13), `shapes.md:35` missing `stored` (F15), stale `README`/missing `lacks`/missing `recipe_viewer`/stale `heddle/docs/rules.md` (F16). G18 adds missing `en_us.json` keys in both mods, `recipes.md:18` false `stored` claim, `effects.md:5`, `commands.md:72`, and `/qualialook status` omitting `recipe_viewer`. F16 adds `testing.md:7`, `scripts.md:117`, `look.md:139`, and the 10-item author's-call batch. |
| **F14** | **G15** | Same fault: Heddle built-ins and Qualia `set_quale*`/`quale` ignore unknown JSON keys. F14 ends **the author's call** (becoming **fix now** if "refuse"); G15 ended **fix now** (amended in Section 4 to match F14). |
| **F15, F17** | **G7** | Same key-reservation gap: G7 catches `"subject"` missing from `Shape.RESERVED` and `Demand.NOT_TESTS`, F15 catches `"stored"` missing from `shapes.md`, and F17 identifies the root cause (Heddle reserves/strips no key list, breaking `QualeIs` on future Heddle keys). All **fix now**, best fixed together. |
| **F21** (flags, `WARNED_MISSING`) | **G16** | Same leaks and error-silencing: `PredicateRules.WARNED_MISSING` pinning closed-world registries and `HeddleLoot`/`LootBridge` session-wide `AtomicBoolean` flags. F21 says **later**; G16 says **fix now** (and adds `Heddle.serverReader` not cleared on `ServerStoppedEvent`). |
| **F21** (last item), **F25** | **G11, G4** | Both flag `Services`/`install` exposed in `api` (F21/F25 suggest Javadoc; G11 wants `Services` hidden behind an internal SPI and adds `QualiaApi.breed`/`spawned` mutating `RuleContext.Builder`). F25's missing `Shape` value enumeration joins G4's `Lines.shapeSummary` bitmask violation (**fix now** via default methods on `Shape`). |
| **F22** | **G9** | Same `Values.isStored` default-equality bug. G9 adds `QualiaCore.values` hardcoding `isStored = true` and `StackValues.set` succeeding on empty stacks; G9 ends **fix now** while F22 ended **later** (see F22 verdict: **fix now**). |
| **F24** | **G10** | Complementary halves of Qualia's infinite mob-effect tracking: F24 strips a pre-existing infinite effect it never gave (**later**, doc **now**), while G10 leaves its own infinite effect permanently active after a stronger timed potion expires (**fix now**). |
| "Order on the wire", **F8** | **G1** | **Direct conflict** on packet order: Fable read `PlayerList.java:205-206, 902`, refuting G1's inferred race (amended in Section 4). Overlap with F8: unsent/pushed channels have no EMI refresh hook; G1 retains `ViewerReport.hook` leak and off-thread `clientRegistries()` read. |

**Non-overlapping findings:**
- **Fable only:** F3 (sync tests & `NETWORK_FORMAT`), F4 (two bare attachments), F6 (recipe ingredients lacking level/time for 3b), F7 (`onJoin` reconcile waste), F8 (unsent channel stale client + raw JSON text), F10 (`neoforge.mods.toml` ranges), F11 (flat carry `target`), F18 (`parse` worker-thread / reload-order docs), F20 (6 Heddle mutants), F23 (`Landing.floor` negative cancellation), F26 (Qualia mutants & untested classes).
- **Gemini only:** G3 (`RuleContext` typed `ContextKey<T>`), G4's `int`-overflow OOM, G5 (`Effects.reapplyItems` — pending bytecode check), G6 (`ClientLook.vanillaChecks` — pending vanilla parity check), G8 (`DemandCheck` carrier check & cache publication), G10 (leaking infinite mob effect after timed potion), G11's mutable `RuleContext.Builder`, G12's `QualiaScript.json(Boolean)` + `Qualia.carry` named outputs, G13 (duplicate-quale refusal, `number`+`through` double-clamp, `Carrying` `IdentityHashMap`), G14 (EMI info-page `*`/`slot`/`#tag` targeting + MBD2 doc wording), G17 (client render hot paths & invisible-mob recolouring), G18's missing `en_us.json` keys and `recipes.md` `stored` claim, G19's `EmiPluginFirstLoadTest`, Rule 4 own-client check, and `TankQualia` side fallback.

---

## 3. New findings

### N1. Leaving a world never clears `Effects.client` (pinning the closed world's `RegistryAccess`), and `SyncChannel` has no clear callback for subscribers

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:144-148`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/SyncChannel.java:28-29`; `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:84, 94, 159-189, 193-196`; `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:174-187`; `suite/qualia/src/main/java/dev/acemagex/qualia/client/QualiaClient.java:69`; `suite/qualia/src/main/java/dev/acemagex/qualia/quale/Definitions.java:39, 103-108`; `suite/qualia/src/main/java/dev/acemagex/qualia/carry/ClientCarry.java:24, 49-53`.
- **Claim:** On client disconnect, `SyncService.clearClient()` clears channel values without notifying listeners, and `ClientLook.loggedOut()` never resets `Effects.client` (or `Definitions.client` / `ClientCarry.view`), keeping the closed world's `RegistryAccess` and compiled effect rules alive in static memory until another world queries item tooltips — and leaving future suite mods with no `SyncChannel` clear hook.
- **Evidence:** `SyncService.clearClient()` (`SyncService.java:145-148`) clears each `Channel`'s `clientValue` silently; `SyncChannel.onClientUpdate(Consumer<T>)` (`SyncChannel.java:29`) fires only on arrival, never on clear. `Effects.client` (`Effects.java:84, 94, 169, 188`) caches `ClientView(source, definitions, registries, files)` holding `level.registryAccess()` and only resets it lazily when `clientFiles()` is next called (`Effects.java:162-163`). `QualiaClient.java:69` hooks `ClientPlayerNetworkEvent.LoggingOut` only to `ClientLook.loggedOut()` (`ClientLook.java:174-187`), which releases `boundRegistries` and `glowLevel` but never clears `Effects.client`, `Definitions.client`, or `ClientCarry.view`. Any future suite mod that caches world-bound state inside `SyncChannel.onClientUpdate` will leak across worlds unless it independently listens to logout.
- **Check:** Join a world with an item effect file, hover a graded item so `Effects.clientFiles()` populates `Effects.client`, disconnect to the title screen, and inspect `Effects.client.registries` (still pointing at the closed world's `RegistryAccess`). In Heddle's new sync tests (F3), verify `SyncService.clearClient()` notifies subscribers.
- **Where it ends:** **fix now** (adding a clear callback or `Optional<T>` update contract on `SyncChannel` is a public `api` interface change before other suite mods register channels, and clearing `Effects.client`/`Definitions.client`/`ClientCarry.view` on logout is a few lines).

### N2. `DemandWalker` turns F15's `qualia:quale` name collision into a runtime `RecipeIndex` failure whenever any recipe JSON embeds a Heddle `qualia:quale` quantity

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/DemandWalker.java:16, 38-45`; `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/RecipeIndex.java:97-109`; `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/QualeIngredient.java:29-33`.
- **Claim:** Because `DemandWalker` matches any JSON object at any depth with `"type": "qualia:quale"`, any recipe codec that embeds a Heddle quantity `{"type": "qualia:quale", "quale": "..."}` (such as a future suite mod's recipe or custom machine recipe) is misclassified as a malformed item ingredient and recorded as a failed recipe in `RecipeIndex`.
- **Evidence:** `DemandWalker.java:16, 40-44` checks only `ITEM_TYPE.equals(t) || FLUID_TYPE.equals(t)` (where `ITEM_TYPE = "qualia:quale"`) and returns `Found(false, o.deepCopy())` without verifying ingredient shape. `RecipeIndex.java:103-105` passes every match to `QualeIngredient.CODEC`, whose `StrictMap` (`QualeIngredient.java:32`) requires `"items"` and `"require"` and rejects `"quale"`. Parsing fails, sets `lost = true`, and increments `failed` (`RecipeIndex.java:109`). This escalates F15's shared name from a documentation ambiguity to a live structural collision in `RecipeIndex`.
- **Check:** Add a unit test passing a recipe JSON containing `{"type": "qualia:quale", "quale": "mypack:purity"}` into `DemandWalker.find`: it emits a match that `QualeIngredient.CODEC` then rejects.
- **Where it ends:** **fix now** for `DemandWalker` (check `o.has("require")` and `o.has("items")`/`o.has("fluids")` before treating a node as an ingredient); renaming the ingredient type itself stays **the author's call** under F15.

### N3. `qualia:carry_files` never measures or warns on Heddle's 64 KiB `SYNC_GUIDANCE`, unlike `qualia:definitions` and `qualia:effect_files`

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryLoader.java:41-49`; `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryRules.java:73-77`; compare `suite/qualia/src/main/java/dev/acemagex/qualia/quale/QualeLoader.java:31, 71-75` and `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:127-131`.
- **Claim:** `QualeLoader` and `Effects` both estimate wire size at reload time and log a `WARN` past `SYNC_GUIDANCE` (64 KiB) before Heddle's 1,000,000-byte cap silently drops the channel (F8); `CarryLoader` never computes or warns on `qualia:carry_files` size at all, even though carry files are the channel most likely to cross 64 KiB first in a full pack.
- **Evidence:** `git grep SYNC_GUIDANCE suite/qualia/src/main` returns only `Effects.java` and `QualeLoader.java`. `CarryLoader.apply` (`CarryLoader.java:45-48`) logs only rule counts and never checks `rules.channelValue()`'s size.
- **Check:** Load >64 KiB of accepted carry files under `data/<ns>/qualia/carry/` and inspect `latest.log`: no `SYNC_GUIDANCE` warning is emitted.
- **Where it ends:** **later** (bundle with F8 before public release).

---

## 4. Changes to my own first pass

- **G1 (EMI info pages race ahead of Heddle's sync packets; `ViewerReport.hook` leaks) — Amend (withdraw the packet-order race claim).**
  My first pass inferred without bytecode that vanilla queues `ClientboundUpdateRecipesPacket` and `ClientboundUpdateTagsPacket` before `OnDatapackSyncEvent`. Fable's first pass ("Checked and found to hold: Order on the wire") directly read NeoForge 21.1.265's `PlayerList.java:205-206` (join) and `:902` (`/reload`), corroborated by `reference/research/2026-12-03-phase1-qualia-in-recipes.md:436-455` (Addendum A1): `OnDatapackSyncEvent` fires **before** recipes on join and before tags and recipes on `/reload`. That primary claim is withdrawn. Three narrower points in G1 still stand: (1) `ClientLook.loggedOut()` never clears `ViewerReport.hook` (**fix now**, one line); (2) `QualiaEmiPlugin.clientRegistries()` (`QualiaEmiPlugin.java:91-94`) reads `Minecraft.getInstance().level` unsafely from EMI's background `ReloadWorker` thread; and (3) a future `SyncChannel.push()` or skipped channel (F8) has no EMI refresh hook (plus one narrow ordering detail still worth verifying on a real client or in NeoForge's `ClientPayloadContext.enqueueWork`: whether `SyncService.onClient`'s `context.enqueueWork(...)` at `SyncService.java:121` executes inline on the main thread or queues behind a subsequent recipes packet).
- **G15 (Heddle/Qualia rules ignore unknown JSON keys) — Amend "Where it ends" from `fix now` to `the author's call`.**
  `ConditionType.java:15` intentionally writes *"ignore what you do not read"*, so switching to strict refusal is the author's call (as F14 frames it). My recommendation remains to refuse unknown keys — and if the author says yes, it becomes **fix now** alongside F17 before Knack and Stint register types.
- **G16 (SP vs dedicated-server divergence, leaks, flags, reload window) — Amend two details.**
  (1) On item-effect tooltip formulas, refine that `loot_number` (`PredicateRules.java:199-200`) returns `0.0` silently on a client whereas a server-only KubeJS script quantity logs once via `TypeLookup.warnUnknown` (`Bound.java:47`, `TypeLookup.java:138`) while still displaying the wrong/absent tooltip line on a dedicated server (matching F2).
  (2) Downgrade `ReloadCommands`'s sticky reload window from **fix now** to **later** (minor): `ReloadCommands.java:15-16` explicitly documents the behaviour and notes it only defers read-time checks to first evaluation.
- **G19 (test & build-rule blind spots) — Amend the Heddle-alone boot check.**
  Fable's first pass ("Checked and found to hold: Heddle alone on a bare server") ran `headless-test.js --bare` with only `heddle-0.5.0.jar` and proved Heddle starts and passes cleanly standalone today (`report 2026-12-04T155756Z-bare`). The code passes today; the automation gap in `tools/suite.js:500-537` (running Heddle alone in `server --bare`) still stands, alongside G19's `EmiPluginFirstLoadTest`, Rule 4 own-client-package check, and `TankQualia` per-face fallback.

---

## 5. After both passes

### Top five findings to fix before anything else

1. **Open and redesign `Merger` once (F1 + F19 + G12).** Decide with the author what repeated `weighted` blending should store (F1), then give `Merger` multi-portion batching, a context (side/level/registries/random), and carrier awareness before Effluvia or Hand and Hearth implements or calls it.
2. **Finish Heddle's contract for mod authors before Knack and Stint register anything (F17 + F18 + F2/G16 + F14/G15 + G7 + F21 + G11).** Reserve and strip Heddle-owned setting keys before `parse` (and feed that list into `Shape.RESERVED` along with `"subject"` and `"stored"`), document `parse`'s worker-thread and reload-order semantics, settle client evaluation (F2) and unknown-key refusal (F14/G15), mark Heddle-only interfaces as non-implementable, hide `Services`/`install` from published `api`, and switch `QualiaApi.breed`/`spawned` from mutable `RuleContext.Builder` to immutable `RuleContext`.
3. **Lock down stored and synced formats with real tests (F4 + F3 + F20 + F26 + N1).** Add `format: 1` to `qualia:effects` and `qualia:health` before real worlds save them; add `SyncService`/`SyncPayload`/`Channel` tests, fixed-bytes `NETWORK_FORMAT` tests, and tests for all 9 surviving Heddle/Qualia mutants; and add a clear callback to `SyncChannel` while clearing `Effects.client` and `ViewerReport.hook` on logout.
4. **Fix Qualia's live correctness and crash bugs (G4 + G8 + G9/F22 + G10 + G14 + N2).** Fix `Lines.shapeSummary`'s 32-bit `int` overflow OOM and unordered-shape bitmask assumption (adding default summary/enumeration to `Shape`, F25); add carrier checks to `DemandCheck` and namespace validation to `Demand.read` (F16); fix `Values.isStored`/`QualiaCore.values` for default-equal stored entries and `StackValues.set` on empty stacks; listen to `MobEffectEvent.Expired` so infinite mob effects cannot leak after a timed potion; fix EMI info-page `*`/`slot`/`#tag` targeting (backed by a real `EmiPluginFirstLoadTest`); and guard `DemandWalker` against `qualia:quale` Heddle quantities.
5. **Close silent client-build and documentation traps (F9 + F10 + F12 + F13 + G18).** Add a `tools/suite.js check` rule verifying every mixin target against the patched NeoForge jar; tighten `neoforge.mods.toml` ranges to `[21.1.265,)` and `[0.5,)`; unify `look` `name.text` bare strings as translation keys; fix `look.md:136`'s 0-based `levels` error; and add the missing `en_us.json` keys in both mods.

### Findings likely to be disputed, and what would settle each

- **G5 (`Effects.reapplyItems` removing while iterating `inst.getModifiers()`):** Marked inferred in my first pass. If vanilla/NeoForge `AttributeInstance.getModifiers()` returns an immutable copy rather than a live map view, there is no CME or skipped removal. *Settled by:* reading `AttributeInstance#getModifiers` in the build's NeoForge 21.1.265 sources jar (or running H10's reload pass with two graded armour pieces still equipped).
- **G6 (`ClientLook.vanillaChecks` early return on scoreboard teams):** Marked against `look.md:128`. If vanilla's `LivingEntityRenderer.shouldShowName` has the identical early return, `ClientLook` matches vanilla and only `look.md:128` is wrong (making stricter F1/camera/rider checks the author's call). *Settled by:* reading `LivingEntityRenderer#shouldShowName` in the NeoForge 21.1.265 sources jar.
- **G1's residual `enqueueWork` ordering detail:** `OnDatapackSyncEvent` sends before recipes on the wire, but `SyncService.onClient` (`SyncService.java:121`) still wraps `receive` in `context.enqueueWork(...)`. *Settled by:* reading NeoForge's `ClientPayloadContext#enqueueWork` (inline when already on `MAIN` vs queued to tail) and testing a real client joining a dedicated server with H12 loaded.
- **G3 (`RuleContext` typed `ContextKey<T>`) and G2's `MediumEngine.drain` (`fix now` vs `later`):** Both are additive (`RuleContext` is `final`, `drain` can be a `default` method), so timing is a scope judgement rather than a technical disagreement. *Settled by:* whether the builder is already modifying `RuleContext` and `Medium` during Phase 1 hardening (F1/F19) or prefers to defer additive extensions to Phase 2b/3b.
- **G13's `number` + `through` double-clamping (`fix now` vs `the author's call`):** `suite/qualia/docs/carry-rules.md:119` already documents landing before `through`, so changing the order changes documented semantics. *Settled by:* the author's call before release.
- **F21's KubeJS script-vs-loot load order (`suite/heddle/docs/rules.md:160`):** Unverified in bytecode here. *Settled by:* `javap -c` on `dev.latvian.mods.kubejs.server.KubeJSServerEventHandler` in `kubejs-neoforge-2101.7.2-build.381.jar` or logging listener order on a headless server boot.

---

## Notes on this run (problems hit)

- **Mid-run edit to `reference/research/2026-12-04-phase1-review-fable.md`:** When re-reading the tail of `fable.md` after context compaction to verify its closing section, a newly appended `## Second pass` section (lines 276–336) had been added to the file while this run was in progress. I stopped using it immediately and excluded every fact and verdict from lines 276–336 so this reply strictly answers Fable's first pass (lines 1–275) and my own direct reads.
- **Read-only/bytecode limits:** `node tools/jar.js class` is disallowed by the read-only guard, and building/running tests or servers is unavailable; bytecode-dependent checks (G5, G6, `enqueueWork`, `KubeJSServerEventHandler`, F24's `MobEffectInstance.update`) and dedicated-server client checks (F2, F9) are explicitly called out as unsettled checks above.
- **Tool errors / guard refusals:** None (0 failed reads, 0 guard refusals; `git grep` exited 1 only on expected zero-match queries).
