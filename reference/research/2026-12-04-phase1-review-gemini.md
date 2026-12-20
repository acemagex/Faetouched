# Phase 1 Review (First Pass, Blind): Heddle 0.5.0 and Qualia 0.8.1

- **Reviewed commit:** `a1b69782` on `main` (mod code last changed in `5ee34918`; verified via `git log --oneline -5`, run)
- **Scope:** `suite/heddle/` (0.5.0), `suite/qualia/` (0.8.1), `suite/README.md`, `tools/suite.js`, `knowledge/apis/suite-*.md`, `knowledge/proposals/systems-suite-gameplan.md`, `suite/*/src/test/`, and module H scripts
- **Reviewer:** Gemini Neon XHigh (blind pass; read-only run)

---

## Findings (heaviest first)

### 1. EMI info pages race ahead of Heddle's sync packets on join and `/reload`, and `ViewerReport.hook` leaks across worlds

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:70-94, 208-247`; `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:86-96, 120-142`; `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:249-258`; `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:174-187`.
- **Claim:** `QualiaEmiPlugin.register` builds EMI's info pages once on EMI's background `ReloadWorker` thread when vanilla recipes and tags arrive, racing ahead of Heddle's `OnDatapackSyncEvent` packets (`qualia:definitions`, `qualia:carry_files`) and never rebuilding when those channels arrive late or reload.
- **Evidence:**
  - `emi-1.1.24` (`node tools/jar.js grep emi-1.1.24 RecipesUpdatedEvent`, `TagsUpdatedEvent`, `EmiReloadManager`, run): `EmiClientNeoForge` listens to `RecipesUpdatedEvent` and `TagsUpdatedEvent` and starts `EmiReloadManager$ReloadWorker`, which calls `EmiPlugin.register`.
  - `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:86-96` (read in file): Heddle sends all sync channels (`qualia:definitions`, `qualia:carry_files`, `qualia:item_effects`) inside `OnDatapackSyncEvent`. On the client (`SyncService.java:120-122`), `onClient` defers decoding via `context.enqueueWork(...)` onto the render thread.
  - NeoForge `PlayerList` login and reload packet order (inferred from NeoForge 1.21.1 login/reload sequencing; note that `knowledge/proposals/systems-suite-gameplan.md:107`, read in file, assumed definitions arrive before recipes): vanilla queues `ClientboundUpdateRecipesPacket` and `ClientboundUpdateTagsPacket` before `OnDatapackSyncEvent` fires its custom play payloads. EMI therefore launches `ReloadWorker` before `qualia:definitions` and `qualia:carry_files` have been decoded on the render thread.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:82-85, 208-241` (read in file): `pages(...)` runs once during `register`. On join, if `carry.get()` and `Qualia.core().definitions().client()` are still empty, line 210 returns `List.of()` or line 237 skips every quale (`defs.get(id).isEmpty()`), registering zero info pages for the rest of the session. On `/reload`, `pages(...)` reads the previous reload's definitions and carry rules, freezing stale descriptions, bands, and carry lists until the player manually triggers an EMI reload. (By contrast, the `◆` decorator calls `lines(index, backing.id())` dynamically when drawing widgets at line 127.)
  - `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:249-258` (read in file): neither `definitions` nor `carry_files` registers a client update hook that notifies or refreshes EMI; `ClientCarry` only replaces its map.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:91-94` (read in file): `clientRegistries()` reads `Minecraft.getInstance().level` directly from EMI's background `ReloadWorker` thread, with no thread safety against logout or dimension switch.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:174-187` (read in file): `loggedOut()` never clears `ViewerReport.hook`, retaining the previous world's `RecipeIndex` after leaving a server until EMI reloads again.
- **Check:**
  1. Delay `SyncService.onDatapackSync` by 500 ms (or join a dedicated server with added latency) on a real client with H12 loaded, open EMI on `minecraft:raw_iron` or `minecraft:iron_block`, and check whether Qualia's info page is absent.
  2. Edit a quale's `description`, run `/reload`, and inspect its EMI info page without running `/emiacc reload`: verify whether the old description remains.
  3. Join a world with EMI, disconnect to the title screen, and inspect `ViewerReport.hook` (non-null, holding the closed world's `RecipeIndex`).
- **Where it ends:** **fix now**.

---

### 2. `Carrier.GAS` is a dead end across Heddle's `Medium` and Qualia, and `Medium`/`MediumEngine` cannot consume gas

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/Medium.java:24-40`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/MediumEngine.java:17-35`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/MadeEvent.java:36-49`; `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:111-118, 128-138`; `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryReader.java:257-259`; `suite/qualia/src/main/java/dev/acemagex/qualia/rule/RuleSupport.java:37-43`.
- **Claim:** A quale declared with `"carriers": ["gas"]` cannot be read, tested, set, or carried through any Qualia rule or carry file, and `Medium`/`MediumEngine` have no `drain` operation for gas-consuming processes in Hand and Hearth.
- **Evidence:**
  - Concrete **Effluvia (phase 3a)** and **Hand and Hearth (phase 3b)** calls from `knowledge/proposals/systems-suite-gameplan.md:182, 303, 334` (read in file) and `knowledge/systems/gases.md` (read in file):
    - Effluvia carries qualia on gas cells as `FluidStack`s through `HeddleApi.medium().emit(level, pos, gasStack, action)` and `MediumReading` (`Medium.java:30-33`, read in file), and runs a gas-to-gas reaction by posting:
      ```java
      MadeEvent.post(reactionId, List.of(), List.of(gasA, gasB),
          Outputs.of(List.of(), List.of(productGas)), ctx);
      ```
      (`MadeEvent.java:46-49`, read in file, has only `consumedItems` and `consumedFluids`).
    - A pack declaring a gas-only quale (`"carriers": ["gas"], "combine": "weighted"`) tries to write a carry rule for that reaction (`"from": [{"fluid": "faetouched:chlorine_gas"}]`) or a Heddle condition (`{"type": "qualia:quale_is", "quale": "faetouched:potency", "carrier": "gas", "at_least": 80}`).
    - `CarryReader.java:257-259` (read in file) **refuses** the carry rule because `!quale.carries(Carrier.FLUID)`, and `Selector` has no `"gas"` kind.
    - `RuleSupport.java:37-43` (read in file) **refuses** `"carrier": "gas"` in every Qualia rule type.
    - `QualiaCore.java:111-118` (read in file): `stackOf(ctx, Carrier.GAS)` returns `Optional.empty()` unconditionally, and `StackValues.carrierOf(fluidStack)` (`StackValues.java:30-35`, read in file) returns `Carrier.FLUID`, so `QualiaCore.read`/`isStored` (`QualiaCore.java:128-138`, read in file) return default/`false` and `QualiaCore.put` refuses writes onto a gas `FluidStack` unless `"fluid"` is also listed in `"carriers"`.
    - Meanwhile, a Hand and Hearth gas-consuming block (such as a bleaching chamber or gas-fired kiln drawing gas layers from the surrounding cell) must consume gas without naming Effluvia (`systems-suite-gameplan.md:280`, read in file). `Medium.java:24-40` and `MediumEngine.java:17-35` (read in file) provide `emit`, `read`, `simulating`, and `engine`, with **no `drain` / `take` method**. Adding a method to `MediumEngine` later changes an interface every engine implements (a Phase-1-fixed shape).
- **Check:**
  1. Declare a quale with `"carriers": ["gas"], "combine": "weighted"` and run `/qualia carry check` with a `"fluid"` selector or `/heddle eval condition` with `{"type":"qualia:quale_is","quale":"<id>","carrier":"gas","at_least":1}` — both are refused, and reading/setting it via `QualiaApi` on a `FluidStack` fails.
  2. Inspect `MediumEngine.java:17-35` and try to express a Hand and Hearth block that consumes 125 mB of gas from a cell using only `dev.acemagex.heddle.api.Medium`.
- **Where it ends:** **fix now** for `MediumEngine`/`Medium` adding a `default FluidStack drain(ServerLevel level, BlockPos cell, FluidStack request, IFluidHandler.FluidAction action)` (or `Fluid` + amount + action, returning `FluidStack.EMPTY` when no engine is present); **the author's call** on whether `Carrier.GAS` travels on `FluidStack` (meaning a gas-only quale is readable/writable through a gas subject/carrier bridge or `Carrier.FLUID` compatibility) versus getting its own `Subject`/`MadeEvent`/`Selector` kind in Heddle and Qualia.

---

### 3. `RuleContext` has no typed mod-state extension, forcing Stint, Knack, and Hand and Hearth into `ThreadLocal` side channels or stale world reads

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/RuleContext.java:35-54, 189-217, 229-385`.
- **Claim:** Because `RuleContext` exposes only fixed fields and four `Subject` kinds (`ITEM`, `FLUID`, `ENTITY`, `BLOCK`), Stint, Knack, and Hand and Hearth cannot pass in-flight domain state to their own Heddle rule types without either re-reading stale world state or smuggling data through `ThreadLocal`s.
- **Evidence:**
  - `suite/heddle/src/main/java/dev/acemagex/heddle/api/RuleContext.java:37-51` (read in file): fields are `level`, `position`, `part`, `actor`, `item`, `fluid`, `entity`, `block`, `score`, `subjects`, `random`.
  - Concrete **Stint (phase 2b)** calls from `knowledge/apis/suite-first-vein-stint.md:88-99` and `knowledge/proposals/systems-suite-gameplan.md:377-395` (read in file):
    - The first vein stint's own JSON rule writes `{"type": "stint:target_number", "name": "size"}` and `{"type": "stint:target_number", "name": "richness"}`, and multi-step stints evaluate completion yield/grade rules over each resolved step's score (`step_scores`).
    - Stint wants to build:
      ```java
      RuleContext ctx = RuleContext.of(level).actor(player).position(anchor)
          .item(tool).score(finalScore)
          .with(STINT_RECORD, record)   // <-- impossible today
          .build();
      ```
    - Without typed context data, `stint:target_number` must either look up chunk-attached saved data by `ctx.position()` on every evaluation (breaking unit tests, failing on hypothetical/preview targets, and colliding when two targets share an anchor or a Hand and Hearth station holds the stint) or stash `record` in a `ThreadLocal`.
  - Concrete **Hand and Hearth (phase 3b)** calls from `knowledge/proposals/systems-suite-gameplan.md:353, 356` (read in file):
    - Hand and Hearth settles unloaded ticks in memory (`"settle from this state over this many ticks"`), stepping event to event while evaluating Heddle conditions/quantities (`handandhearth:station_number`, e.g., bed heat or moisture).
    - During catch-up settling, the in-flight `StationState` differs from the `BlockEntity` at `ctx.position()`, so reading the world at `ctx.position()` returns stale state; only a context attachment (e.g., `ContextKey<StationState>`) passes the in-flight state cleanly without a `ThreadLocal`.
  - Concrete **Knack (phase 2a)** calls from `knowledge/proposals/systems-suite-gameplan.md:289, 364-367` (read in file):
    - Knack evaluates trigger conditions and charge/magnitude quantities (`knack:charge`, trigger hardness/distance/combo count) and derived-knack rules over nested tool parts; none fits a single `score()` in `[0, 1]`.
  - `RuleContext.java:189-217` (read in file): adding a small `ContextKey<T>` (keyed by `ResourceLocation` + `Class<T>`, preserved across `focus(...)` and `toBuilder()`, invisible to JSON) gives every suite mod a safe, immutable, thread-safe extension slot with zero coupling between mods:
    ```java
    public final class ContextKey<T> { ... }
    // On RuleContext:
    public <T> Optional<T> data(ContextKey<T> key);
    // On RuleContext.Builder:
    public <T> Builder with(ContextKey<T> key, T value);
    ```
- **Check:** Attempt to implement `stint:target_number` (`knowledge/apis/suite-first-vein-stint.md:89`) or an in-memory Hand and Hearth catch-up settle loop against `RuleContext.java` without a `ThreadLocal` or live `BlockEntity` lookup.
- **Where it ends:** **fix now**.

---

### 4. `Lines.shapeSummary` overflows 32-bit `int` into `OutOfMemoryError` on wide `number` shapes and violates the `Shape` contract on unordered shapes

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/display/Lines.java:132-151`; `suite/qualia/src/main/java/dev/acemagex/qualia/shape/NumberShape.java:72-79`; `suite/qualia/src/main/java/dev/acemagex/qualia/api/Shape.java:15-17, 41-51`.
- **Claim:** `Lines.shapeSummary` computes `s.max() - s.min() < 8` in signed 32-bit `int` (overflowing negative into a multi-billion-iteration allocation on wide `number` shapes) and assumes every unordered shape is a 31-bit bitmask.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/display/Lines.java:140-141` (read in file):
    ```java
    } else if (s.max() - s.min() < 8) {
        for (int v = s.min(); v <= s.max(); v++) parts.add(s.display(q.id(), v));
    ```
    `suite/qualia/src/main/java/dev/acemagex/qualia/shape/NumberShape.java:72-79` (read in file) accepts any `min` and `max` whose scaled integers fit in signed `int` (for example `min: -1500000000, max: 1500000000`, `places: 0`). Then `s.max() - s.min()` overflows to `-1294967296`, which is `< 8`, entering the loop for 3 billion iterations and exhausting the heap inside `QualiaEmiPlugin.register` (and even `Integer.MAX_VALUE` as `max` turns `v <= s.max()` into an infinite loop!). Comparing `(long) s.max() - (long) s.min() < 8L` prevents both.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/display/Lines.java:135-139` (read in file):
    ```java
    if (!s.ordered()) {
        final int all = s.max();
        for (int bit = 0; bit < 31; bit++) {
            if ((all & (1 << bit)) != 0) parts.add(s.display(q.id(), 1 << bit));
        }
    }
    ```
    This breaks `Shape.java:16-17` (read in file: *"Everything Qualia does with a value goes through these members, by name: Qualia never asks what kind of shape it holds"*). A third-party unordered enum shape like `suite/qualia/docs/shapes.md`'s own `OriginShape` (storing indices `0..4` with `ordered() == false, min() == 0, max() == 4`) has `all = 4` (`0b100`), so `shapeSummary` displays only value `4` and drops `0, 1, 2, 3`; an unordered shape with `min() == 10, max() == 12` gets called with out-of-range values `4` and `8`.
  - Giving `Shape` a `default Component summary(ResourceLocation quale)` (overridden by `LabelsShape` for its bit list, with the default handling small ordered ranges using `long` arithmetic and falling back to `"from %s to %s"`) keeps `Lines` shape-agnostic before any third-party shapes are written.
- **Check:** Add a JUnit test in `LinesTest` calling `Lines.shapeSummary` with (a) a `NumberShape` with `min = -1_500_000_000, max = 1_500_000_000, places = 0` and (b) an unordered `Shape` with `min = 0, max = 4, ordered = false`: (a) hangs / OOMs, and (b) renders only `4`.
- **Where it ends:** **fix now**.

---

### 5. `Effects.reapplyItems` mutates `AttributeInstance` while iterating `inst.getModifiers()`, masked by H10 stripping its second armour piece

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:495-500`; `minecraft/kubejs/server_scripts/test_world/tests/h10_qualia_effects.js:282-283, 341, 364-370`.
- **Claim:** On `/reload` or `/qualia effects reload`, `Effects.reapplyItems` removes modifiers from `inst` while iterating the live `inst.getModifiers()` collection, risking `ConcurrentModificationException` or skipped removals whenever an entity wears two or more Qualia-graded items touching the same attribute.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:495-500` (read in file):
    ```java
    for (final ResourceLocation rl : attributesSeen) {
        final AttributeInstance inst = instance(le, rl);
        if (inst == null) continue;
        for (final AttributeModifier m : inst.getModifiers())
            if (EffectPlan.isOurs(m.id()) && !EffectPlan.isEntityModifier(m.id()))
                inst.removeModifier(m.id());
    }
    ```
  - Contrast with `Effects.reconcile` (`Effects.java:309-324`, read in file), which copies modifiers into `present` before calling `inst.removeModifier(...)`.
  - Vanilla 1.21.1 `AttributeInstance.getModifiers()` (inferred from vanilla 1.21.1 `AttributeInstance`): returns `this.modifierById.values()` (a live view of an `Object2ObjectOpenHashMap` or `HashMap`), where calling `removeModifier` during iteration either throws `ConcurrentModificationException` or shifts entries in an open-addressed table and skips the next modifier.
  - `minecraft/kubejs/server_scripts/test_world/tests/h10_qualia_effects.js:282-283, 341, 364-370` (read in file): H10 equips zombie `za` with both a graded helmet and chestplate, then removes the helmet at line 341 (`za.setItemSlot(head, ItemStack.EMPTY)`) before invoking `/qualia effects reload` at line 366 — leaving only one Qualia item modifier on `generic.armor` so the multi-removal path never ran.
- **Check:** Equip a zombie with both an iron helmet and an iron chestplate carrying `faetouched:h10_plating = 100` (two Qualia modifiers on `generic.armor`), then run `/qualia effects reload` or `/reload`: check for `ConcurrentModificationException` or a leftover modifier in `za.getAttribute(Attributes.ARMOR).getModifiers()`.
- **Where it ends:** **fix now**.

---

### 6. `ClientLook.vanillaChecks` bypasses F1 HUD hide, camera-entity, and ridden-mob checks for any entity on a scoreboard team

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:515-535`; `suite/qualia/docs/look.md:128`; `suite/qualia/src/test/java/dev/acemagex/qualia/look/LookPlanTest.java:166-174`.
- **Claim:** For any entity belonging to a scoreboard team, `ClientLook.vanillaChecks` returns early from the team-visibility switch and skips the `Minecraft.renderNames()` (F1), `entity != mc.getCameraEntity()`, and `!entity.isVehicle()` checks.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:522-535` (read in file):
    ```java
    if (entity != player) {
        final Team team = entity.getTeam();
        final Team own = player.getTeam();
        if (team != null) {
            return switch (team.getNameTagVisibility()) {
                case ALWAYS -> visible;
                case NEVER -> false;
                case HIDE_FOR_OTHER_TEAMS -> own == null ? visible : team.isAlliedTo(own) && (team.canSeeFriendlyInvisibles() || visible);
                case HIDE_FOR_OWN_TEAM -> own == null ? visible : !team.isAlliedTo(own) && visible;
            };
        }
    }
    return Minecraft.renderNames() && entity != mc.getCameraEntity() && visible && !entity.isVehicle();
    ```
  - `suite/qualia/docs/look.md:128` (read in file): promises *"allowed by the team's name-tag rule, not with the HUD hidden (F1), not on the camera entity or a mob carrying a rider."* Because lines 526–531 `return` directly instead of computing a `boolean teamAllows` and combining it with line 534, any teamed mob (including any mob put on a team for vanilla glow colour or faction grouping) renders its Qualia name tag even with F1 pressed, when spectated as camera entity, or when ridden.
  - `suite/qualia/src/test/java/dev/acemagex/qualia/look/LookPlanTest.java:166-174` (read in file): passes synthetic `true`/`false` booleans into `LookPlan.nameShows` and never tests `ClientLook.vanillaChecks`.
- **Check:** In-game on H11's Silver Cow, run `/team add t`, `/team join t @e[type=cow,limit=1,sort=nearest]`, look at the cow, and press F1 — the "Silver Cow" name tag stays drawn while the HUD is hidden.
- **Where it ends:** **fix now**.

---

### 7. `Shape.RESERVED` and `Demand.NOT_TESTS` omit `"subject"`, breaking any third-party `Shape` that registers a `"subject"` test or write mode

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/Shape.java:33`; `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/Demand.java:27`; `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:35, 151-154`; `suite/qualia/docs/shapes.md:35`.
- **Claim:** Heddle 0.4.0 reserved `"subject"` on every rule and strips it before rule types see their settings, yet `Shape.RESERVED` (and `Demand.NOT_TESTS` and `shapes.md`) omit `"subject"`, allowing a custom `Shape` to accept a `"subject"` test or write mode that silently fails in `qualia:quale_is`.
- **Evidence:**
  - `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:35, 151-154` (read in file): `Reader` strips `"subject"` from the JSON object before passing settings to any `ConditionType`, `QuantityType`, or `OutcomeType`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/api/Shape.java:33` (read in file): `RESERVED = Set.of("type", "reason", "quale", "carrier", "mode", "value", "score", "outputs", "stored")` — `"subject"` is absent.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/Demand.java:27` (read in file): `NOT_TESTS = Set.of("type", "reason", "carrier", "mode", "value", "score", "outputs")` — `"subject"` is absent, so a requirement accidentally written `{"quale":"p:x","subject":"a"}` falls through to runtime shape failure instead of being refused at parse time.
  - `suite/qualia/docs/shapes.md:35` (read in file): omits both `"stored"` and `"subject"` from the documented reserved-key list.
  - Changing `Shape.RESERVED` changes the contract every `Shape` implementation must obey (a Phase-1-fixed shape).
- **Check:** Inspect `Shape.java:33` and `Demand.java:27`, and write a unit test asserting `Shape.RESERVED.contains("subject")` and that `Demand.read` refuses `{"quale":"p:x","subject":"a"}`.
- **Where it ends:** **fix now**.

---

### 8. `DemandCheck` never checks whether a quale lists the ingredient's `Carrier`, and caches resolved tests in a non-volatile array across threads

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/DemandCheck.java:30, 41-85`; `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:128-138`.
- **Claim:** A `qualia:quale` or `qualia:fluid_quale` ingredient naming a quale that does not sit on that carrier silently passes or fails against the default value with no error, and `DemandCheck` reads and writes its `resolved` cache from multiple threads without safe publication.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/DemandCheck.java:41-44, 58-76` (read in file): `passes` checks `q.isEmpty()`, then evaluates `stored.test(q.get())` or `t.getOrThrow().test(read.applyAsInt(q.get()))` without ever checking `q.get().carries(carrier)`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:128-138` (read in file): when `!quale.carries(kind)`, `read` returns `quale.defaultValue()` and `isStored` returns `false`.
  - Consequently, an item recipe accidentally requiring an entity-only quale with `at_most` or `stored: false` (or an `at_least` at or below the default) silently **matches every stack** with no log error — contradicting `CarryReader`, `EffectReader`, `LifeReader`, and `LookReader`, which all refuse carrier mismatches.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/DemandCheck.java:30, 80-84` (read in file): `private final Resolved[][] resolved` stores mutable references in plain array slots (neither `volatile` nor `AtomicReferenceArray`), yet a single `QualeIngredient` instance is tested from the server thread, the client render thread (tooltips), and EMI's `ReloadWorker` thread. Under Java's memory model (inferred from JLS §17.4), writing a `Resolved` containing non-final fields inside `DataResult` / `IntPredicate` closures into a plain array slot is a data race; using `AtomicReferenceArray<Resolved>` (or an immutable `Resolved[]` behind a `volatile` field) fixes publication cheaply.
- **Check:** Run `/qualia ingredient check minecraft:iron_ingot {"items":"minecraft:iron_ingot","require":[{"quale":"faetouched:h8_vigour","at_most":50}]}` (where `h8_vigour` is entity-only): today it returns `1` (passes) and logs nothing.
- **Where it ends:** **fix now**.

---

### 9. Saved values equal to a changed default violate `isStored`, display, and stacking contracts; `StackValues.set` silently succeeds on empty stacks

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:47-56`; `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:165-185`; `suite/qualia/src/main/java/dev/acemagex/qualia/value/StackValues.java:57-65`; `suite/qualia/docs/display.md:14`; `suite/qualia/docs/qualia-files.md:83-84`.
- **Claim:** When a pack changes a quale's `default` or narrows its bounds after stacks or entities were saved, raw stored entries that now clamp to the default still report `isStored = true`, display tooltip lines, match `stored: true` recipes, and stay unstackable with fresh default stacks; separately, `StackValues.set` silently returns success on empty stacks.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:48-56` (read in file): `read` clamps via `clamp(quale, v)`, but `isStored` returns `values != null && values.get(quale.id()) != null` without comparing the clamped value against `quale.defaultValue()`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/QualiaCore.java:181-183` (read in file):
    ```java
    for (final ResourceLocation id : v.map().keySet()) {
        set.get(id).filter(q -> q.carries(carrier))
            .ifPresent(q -> out.add(new QualeValue(q, read(stack.get(), q), true)));
    }
    ```
    This hardcodes `isStored = true` and emits a `QualeValue` even when `read(stack.get(), q) == q.defaultValue()`.
  - Example: a pack initially ships `purity` with `default: 0`, saves an ingot at `purity: 50`, and in a pack update changes `default` to `50` (or lowers `max` to `50` with `default: 50`), or a command creates `[qualia:values={format:1,values:{"faetouched:h3_purity":0}}]`. Then `Values.isStored` returns `true`, `QualiaApi.lines` prints `"Purity: 50%"` (contradicting `display.md:14`, read in file: *"A value at the default ... shows no line"*), look/effect entries with omitted `when` fire on a default value, and `"stored": true` recipe ingredients accept a stack whose effective value is the default.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/value/StackValues.java:57-65` (read in file): `set` never checks `isEmptyStack(stack)` (`StackValues.java:38-43`), so `QualiaApi.set(ItemStack.EMPTY, ...)` or `QualiaApi.set(FluidStack.EMPTY, ...)` returns `DataResult.success(Unit.INSTANCE)` while silently dropping the write.
- **Check:**
  1. Run `/qualia lines item minecraft:raw_iron[qualia:values={format:1,values:{"faetouched:h3_purity":0}}] 1` — today it prints `Purity: 0%` instead of no lines, and `Values.isStored` returns `true`.
  2. Call `StackValues.set(ItemStack.EMPTY, ...)` in a unit test — returns `DataResult.success` instead of an error.
- **Where it ends:** **fix now**.

---

### 10. Qualia's infinite mob effects permanently leak after a stronger timed potion wears off

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/EffectPlan.java:237-249`; `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:360-402`; `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:193-198`; `minecraft/kubejs/server_scripts/test_world/tests/h10_qualia_effects.js:356-363`.
- **Claim:** When a quale drops below its effect threshold while a stronger timed potion sits on top of Qualia's infinite mob effect, the hidden infinite effect resurfaces when the potion expires and remains permanently because Qualia never listens to `MobEffectEvent.Expired` or `MobEffectEvent.Remove`.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/effect/EffectPlan.java:244-246` (read in file): when Qualia's infinite instance is hidden deeper in the effect chain (`i >= 1`), `effectStep` intentionally leaves `recorded` in place and does nothing until it resurfaces.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:193-198` (read in file): Qualia registers listeners for `QualeChangedEvent`, `EntityJoinLevelEvent`, `EntityLeaveLevelEvent`, `LevelTickEvent.Post`, `ItemAttributeModifierEvent`, and `TagsUpdatedEvent` — **no** listener for `MobEffectEvent.Expired` or `MobEffectEvent.Remove`.
  - `minecraft/kubejs/server_scripts/test_world/tests/h10_qualia_effects.js:356-363` (read in file): in H10's `potion ends` step, the test itself manually runs `/qualia effects refresh` to clear the resurfaced infinite Regeneration I, masking the fact that nothing clears it automatically in real play. A player whose quale cleared while drinking Regeneration II keeps free infinite Regeneration I until relogging or another quale change.
  - Listening to `MobEffectEvent.Expired` (and `MobEffectEvent.Remove`) with an immediate O(1) guard `if (le.getExistingDataOrNull(recordType.get()) == null) return;` costs virtually nothing on entities without Qualia effects and cleans up resurfaced effects immediately.
- **Check:** Repeat H10's `potion ends` scenario without calling `/qualia effects refresh`: clear the quale while Regeneration II (2 s) is active, wait 3 seconds for Regeneration II to expire, and check `cow.getEffect(MobEffects.REGENERATION)` — infinite Regeneration I remains active indefinitely.
- **Where it ends:** **fix now**.

---

### 11. `QualiaApi.breed`/`spawned` mutate the caller's `RuleContext.Builder` in place, and exposing `Services` + `install` inside `api` breaks binary stability on every minor release

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:195-215, 298-362`; `suite/qualia/src/main/java/dev/acemagex/qualia/life/Life.java:103-110, 173-208`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/HeddleApi.java:46-70`; `suite/qualia/README.md:34, 46, 49`.
- **Claim:** `QualiaApi.breed` and `QualiaApi.spawned` accept and mutate the caller's `RuleContext.Builder` across loop iterations and calls, and both `HeddleApi` and `QualiaApi` place their internal `Services` interface and `install(...)` method in the public `api` package, breaking binary compatibility every time a service method is added.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:195-215` and `suite/qualia/src/main/java/dev/acemagex/qualia/life/Life.java:107-109, 200-203` (read in file):
    ```java
    final RuleContext.Builder b = (base != null ? base : RuleContext.of(level))
        .position(BlockPos.containing(x, y, z)).entity(entity)
        .entitySubject(LifeReader.ENTITY, entity);
    if (p != null) b.actor(p).entitySubject(LifeReader.PLAYER, p);
    else b.actor(null).noSubject(LifeReader.PLAYER);
    ```
    If a caller (e.g., a mod spawning a pack of mobs or running breeding rules with a shared base context carrying a seeded random source and extra subjects) passes `base`, `Life` overwrites `position`, `entity`, `actor`, and `"player"` directly on the caller's `Builder`. Accepting an immutable `@Nullable RuleContext base` and calling `base.toBuilder()` eliminates in-place mutation cleanly before any third-party mod calls it:
    ```java
    public static int breed(ServerLevel level, Entity parentA, Entity parentB, Entity child,
            @Nullable Player player, @Nullable RuleContext base);
    public static int spawned(ServerLevel level, Entity entity, String spawnType,
            @Nullable Player player, @Nullable RuleContext base);
    ```
  - `suite/heddle/src/main/java/dev/acemagex/heddle/api/HeddleApi.java:47-70` and `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:299-362` (read in file): both `Services` interfaces are `public` in `api`, with `public static synchronized void install(Services)`. Every minor version that adds a method to `QualiaApi` has had to add abstract methods to `QualiaApi.Services` (`suite/qualia/README.md:34, 46, 49`, read in file, documents this recurring break across 0.4, 0.5, and 0.8), and any mod could call `install(...)` before Heddle/Qualia's constructor runs if load order varies. Discovering the single implementation via `ServiceLoader` (with `META-INF/services/` and a sealed/package-private or internal SPI) or keeping `Services` out of public contract guarantees true additive binary compatibility for published `api` packages.
- **Check:** Write a test passing one `RuleContext.Builder` with `.actor(playerA)` to `QualiaApi.spawned(level, mob, "natural", null, builder)` and inspect `builder.build().actor()` afterward — `playerA` has been wiped to empty.
- **Where it ends:** **fix now**.

---

### 12. Public surface gaps for later mods: `Mergers` is pairwise-only, and concrete calls for Create compat, Stint, Haft and Helm, and KubeJS hit missing hooks

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/Mergers.java:19-38`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/Outputs.java:20-28, 64-72`; `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:245-252`; `suite/qualia/src/main/java/dev/acemagex/qualia/compat/kubejs/QualiaScript.java:174-213, 416-426`.
- **Claim:** Several concrete calls planned for Effluvia, Hand and Hearth, Create compat, Stint, Haft and Helm, and KubeJS scripts either lose precision through pairwise-only `Mergers` or have no clean entry point in `HeddleApi`, `QualiaApi`, or `QualiaScript`.
- **Evidence:** Walking through each later mod from `knowledge/proposals/systems-suite-gameplan.md` (read in file):
  - **Effluvia (phase 3a) & Hand and Hearth (phase 3b) — multi-input merging:** `Shape.combine(Combining, List<Portion>)` (`Shape.java:79-84`, read in file) explicitly takes a whole `List<Portion>` so `weighted` rounds down **once** and `min_share` evaluates the whole batch (`gameplan.md:146`). Yet `Mergers.java:29-35` (read in file) and `Merger<T>` are strictly **pairwise** (`a, amountA, b, amountB`). When an Effluvia collector draws from 6 neighbour cells in one tick or a Hand and Hearth vessel blends 3–4 inputs in one step, chaining `mergeFluids` pairwise rounds down on every step (making result order-dependent) and breaks `min_share` (a 10% portion mixed pairwise with a 10% portion looks like 50% in step 1!). Adding a batch overload (with a default pairwise fold on `Merger<T>` that `QualiaMerger` overrides to pass all portions at once) preserves single-round and `min_share` semantics:
    ```java
    // On Merger<T>:
    default MergeResult<T> mergeAll(List<Portion<T>> portions) { /* default pairwise fold */ }
    // On Mergers:
    Optional<FluidStack> mergeFluids(List<FluidStack> stacks);
    Optional<ItemStack> mergeItems(List<ItemStack> stacks);
    ```
  - **Create compat (phase 3b / Tailor) — `FilterItemStack` & machine hooks:** From `gameplan.md:142, 240` (read in file) and `node tools/jar.js grep create-1.21.1-6.0.10 FilterItemStack` (run, 29 hits): Create's `AttributeFilter` tests stacks against predicate attributes and renders a one-line description for each attribute in the filter GUI. Create compat (which depends only on Heddle + optional Qualia) wants to test a stack against a `Demand` (`QualiaApi.test(stack, quale, test, written)` or `QualiaApi.matches(stack, require)`) and format a demand line (`QualiaApi.demandLine(qualeId, test, written)`). Today `QualiaApi.java:245-252` (read in file) exposes `line(QualeValue)` and `lines(ctx, carrier)` but **no** public `test(...)` or `demandLine(...)` helper, forcing Create compat either to rebuild `RuleContext` + JSON `qualia:quale_is` rules per filter check or duplicate `Lines.demand`.
  - **Stint (phase 2b) — optional steps adding extra yield items:** `gameplan.md:380` (read in file) states *"an optional step adds to the result (a value on a quale, a larger yield)"*. `Outputs.java:20-21` (read in file) makes `items()` and `fluids()` fixed in size (`add` throws). An optional step's outcome can increase an existing stack's count (`stack.grow(...)`), but cannot append a *distinct* bonus drop item (e.g., a trace crystal beside raw ore) unless Stint bypasses `Outputs` or `Outputs` later adds an opt-in bonus list.
  - **Haft and Helm (phase 4) & Knack (phase 2a) — nested part stacks:** `gameplan.md:306, 364, 367` (read in file) requires Heddle's `"This stack contains these named stacks"` service so Knack (derived knacks from parts' qualia/materials) and Qualia rules can inspect nested tool parts without naming Haft and Helm. Heddle 0.5.0 does not yet define that SPI (acceptable to add additively in phase 2a/4 via `RegisterHeddleEvent`, noted here so Knack's derived-knack design does not assume it exists yet).
  - **KubeJS scripts (`QualiaScript`):**
    1. `QualiaScript.java:178-211` (read in file): `Qualia.carry(target, inputs, outputs)` accepts a JS object (`Map`) for named `inputs` (`0.4.0`), but rejects a `Map` for named `outputs` slots (`each(outputs, "outputs")` throws), so a KubeJS script cannot invoke a carry rule that writes to `{"slot": "product"}` / `{"slot": "scraps"}`.
    2. `QualiaScript.java:416-426` (read in file): `QualiaScript.json(Object)` converts `Boolean` into `new JsonPrimitive("true")` (a string!) via `String.valueOf(value)` instead of `new JsonPrimitive((Boolean) value)` (contrast `QualiaScript.object` at line 362, which had to special-case `Boolean` separately). Any third-party shape whose `parse`/`test`/`write` takes a JSON boolean breaks in `Qualia.test` / `Qualia.set` / `Qualia.write`.
- **Check:**
  1. Combine three `ItemStack`s of purity 100 (count 1), 0 (count 1), 0 (count 1) via two `Mergers.mergeItems` calls vs one `Shape.combine` call with `min_share: 40` (`highest` rule): pairwise gives `100` (50% in pair 1, then 67% in pair 2), while true batch `Shape.combine` gives `0` (33% < 40%).
  2. Call `QualiaScript.json(Boolean.TRUE)` in a unit test — returns `"true"` (string) instead of `true` (boolean).
- **Where it ends:** **fix now** for batch `Mergers`/`Merger.mergeAll` (since `Merger` is an interface implemented by mods) and the two `QualiaScript` fixes; **later (phase 2b)** for Stint bonus drops if needed on `Outputs`; **later (phase 3b)** for `QualiaApi.demandLine`/`test` when Create compat lands; **later (phase 2a/4)** for Haft and Helm's nested-stacks service in Heddle.

---

### 13. Carry and breeding rules forbid two entries for the same quale even on disjoint outputs, `number` + `through` double-clamps, and `Carrying` conflates identical positional and named stack references

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryReader.java:117-126`; `suite/qualia/src/main/java/dev/acemagex/qualia/life/LifeReader.java:177, 199`; `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryRule.java:142-150`; `suite/qualia/src/main/java/dev/acemagex/qualia/life/Life.java:128-133`; `suite/qualia/src/main/java/dev/acemagex/qualia/carry/Carrying.java:63-72`.
- **Claim:** Carry and breeding rules refuse two entries for the same quale even when targeting disjoint outputs, `number` + `through` clamps the formula's output into `[min, max]` before `through` runs, and `Carrying`'s `IdentityHashMap` breaks if a caller puts the same stack reference in both positional outputs and a named slot.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryReader.java:117-126` (read in file): `if (!seen.add(q.id())) return DataResult.error(... "one entry per quale")`. A Hand and Hearth refining process or multi-output Multiblocked2 machine producing `{"slot": "product"}` (`purity + 10`) and `{"slot": "slag"}` (`purity - 30`) from the same ore cannot express both in one carry file. Likewise `LifeReader.java:199` (read in file) prevents a breeding rule from writing `vigour` to `offspring` and reducing `vigour` on `parent_a` in `carry` even though `to` permits `parent_a`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/carry/CarryRule.java:142-150` and `suite/qualia/src/main/java/dev/acemagex/qualia/life/Life.java:128-133` (read in file):
    ```java
    final OptionalInt landed = n.isPresent() ? e.quale().shape().fromNumber(n.getAsDouble()) : OptionalInt.empty();
    ...
    final int read = e.quale().shape().land(landed.getAsInt());
    value = e.through().map(t -> t.apply(e.quale().shape(), read)).orElse(read);
    ```
    Because `fromNumber(n)` clamps into `[min, max]` before `through` runs, a formula yielding `120` on a `0..100` percentage with `through: {"offset": -30}` clamps to `100` first and lands on `70` instead of `90`, and a `points: [[0,0], [150,100]]` curve can never observe values above `100`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/carry/Carrying.java:63-72` (read in file): `outs` holds positional outputs and named-slot outputs in one flat list, while `slots` is an `IdentityHashMap<Object, String>`. If a caller registers the same `ItemStack` instance both positionally and under a named slot, `slots.get(s)` returns the slot name for *both* occurrences in `outs`, hiding the positional output from `{"item": ...}` selectors (`CarryRule.java:229`, read in file). Tracking `(stack, Optional<String> slotName)` as a small record pair instead of an `IdentityHashMap` eliminates the bug.
- **Check:**
  1. Write a unit test in `CarryFormulaTest` with `number` returning `120.0` and `through = {"offset": -30}` on a `percentage` shape — returns `70` instead of `90`.
  2. Call `Carrying.run` with an `Outputs.builder().item(s).item("product", s).build()` and a rule targeting `{"item": "*"}` — matches nothing.
  3. Run `/qualia carry check` on a rule with two entries for `faetouched:h3_purity` writing to `{"slot": "product"}` and `{"slot": "scraps"}` — refused at load.
- **Where it ends:** **fix now** for `number` + `through` double-clamping and `Carrying`'s `IdentityHashMap` bug; **the author's call** on permitting multiple entries for the same quale in `CarryReader`/`LifeReader` when their `to` targets are disjoint.

---

### 14. Qualia's EMI info pages omit `{"item": "*"}` / `{"slot": "..."}` carry rules and over-attach `#tag` carry targets to unrelated items

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:222-230, 277-290`; `suite/qualia/docs/recipes.md:128-133`; `suite/qualia/docs/carry-rules.md:43, 251`.
- **Claim:** `QualiaEmiPlugin.pages` chooses which items get info pages from the carry entry's `to` selectors rather than the recipe's own output item, silently dropping `{"item": "*"}` and `{"slot": "..."}` rules while attaching a single recipe to every unrelated item in a broad `#tag`.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/QualiaEmiPlugin.java:222-230, 277-290` (read in file): `items(e.to())` handles only `Selector.Match.ID` and `Selector.Match.TAG` and ignores `Match.ANY` (`{"item": "*"}`) and `Match.SLOT` (`{"slot": "product"}`).
  - Therefore:
    1. A carry rule on a crafting recipe using `"to": [{"item": "*"}]` (explicitly shown as a normal idiom in `carry-rules.md:43`, read in file) produces **no** EMI info page and is omitted from "Kept only by the pack's own recipes", contradicting `recipes.md:129` (read in file: *"every item a carry rule writes"*).
    2. Conversely, a carry rule on `mypack:smelt_iron` using `"to": ["#c:ingots"]` stamps `Iron Ingot (mypack:smelt_iron)` onto the info pages of gold, copper, zinc, brass, and every other `#c:ingots` item.
  - Because `byId.get(target)` is already in hand at line 223, intersecting `e.to()` with `byId.get(target).value().getResultItem(regs)` (when non-empty, falling back to `items(e.to())` only if `getResultItem` is empty or throws) fixes both `{"item": "*"}` and `#tag` over-attachment at once.
  - Also note a doc inaccuracy in `recipes.md:128` and `carry-rules.md:251` (read in file), which claim Multiblocked2 machines have *"no recipe page"* in EMI: `node tools/jar.js grep Multiblocked2-1.21 EmiRecipe` (run) confirms Multiblocked2 21.1.3 ships `MBDEMIPlugin` and `MBDRecipeTypeEmiCategory$MBDEmiRecipe`, and `node tools/jar.js grep Multiblocked2-1.21 getBackingRecipe` (run, 0 hits) shows why Qualia's mark skips them — MBD2's `MBDEmiRecipe` does not implement `getBackingRecipe()`, not because MBD2 has no EMI pages.
- **Check:** Pass a crafting recipe yielding `minecraft:iron_ingot` and a carry rule with `"to": [{"item": "*"}]` (and a second with `"to": ["#c:ingots"]`) into `QualiaEmiPlugin.pages` in a unit test: the first produces 0 pages, and the second attaches `Iron Ingot` to every `#c:ingots` item.
- **Where it ends:** **fix now**.

---

### 15. Heddle's built-in rule types and Qualia's `set_quale*` / `quale` silently ignore unknown JSON keys

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Builtins.java` (`clamp`, `random`, `round`, `ifValue`, `ifThen`, `score`, `constant`, `sum`, `product`, etc.); `suite/heddle/src/main/java/dev/acemagex/heddle/rule/WorldRules.java`; `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/PredicateRules.java`; `suite/qualia/src/main/java/dev/acemagex/qualia/rule/SetQuale.java:93-134`; `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeQuantity.java:35-43`.
- **Claim:** Unlike every Qualia data file (which strictly rejects unknown keys), Heddle's built-in rule types and Qualia's `qualia:set_quale*` / `qualia:quale` silently ignore unrecognized keys, letting typos in optional settings pass load time without a warning.
- **Evidence:**
  - `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Builtins.java` (read in file): none of the built-in readers validates `settings.keySet()`. For example:
    - `{"type": "clamp", "value": x, "low": 0, "high": 10}` silently does no clamping.
    - `{"type": "random", "from": 1, "to": 10, "integer": true}` silently returns a uniform float in `[0, 1)`.
    - `{"type": "if", "condition": c, "then": a, "otherwise": b}` silently returns `0` on the false branch.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/rule/SetQuale.java:93-134` (read in file): `read(...)` never checks `settings.keySet()` for unknown keys. A typo like `{"type": "qualia:set_quale", "quale": "mypack:purity", "carriers": "item", "output": [0], "value": 70}` silently ignores `"carriers"` and `"output"` — and in a loot table (`suite/qualia/docs/rules.md:18-24`, read in file), omitting `"carrier": "item"` silently writes the dying mob as well as every dropped stack.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeQuantity.java:35-43` (read in file): likewise ignores unknown keys (e.g., `"carriers"` instead of `"carrier"`).
  - Tightening key checks now is safe while only test data uses Heddle 0.5.0; tightening it after five mods and external packs ship becomes a breaking change.
- **Check:** Run `/heddle eval quantity {"type":"clamp","value":50,"high":10}` (returns `50` with no error) and `/qualia rule outcome item minecraft:iron_ingot 1 {"type":"qualia:set_quale","quale":"faetouched:h3_purity","carriers":"item","value":70}` (loads and writes with no error).
- **Where it ends:** **fix now**.

---

### 16. Single-player vs dedicated-server divergence, closed-world memory leaks, session-wide loot-error silencing, and `ReloadCommands` sticky reload window

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:68, 82, 100-110`; `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/PredicateRules.java:95, 123`; `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/HeddleLoot.java:142, 174`; `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/LootBridge.java:72`; `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:168-190, 469-480`; `suite/qualia/src/main/java/dev/acemagex/qualia/quale/ReloadCommands.java:9-39`; `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:214-216`.
- **Claim:** Static and single-slot JVM holders leak closed-world registries across world switches, silence unrelated loot-table errors for the entire session, create single-player-only behaviour for scripted item-effect formulas, and leave Qualia's read-time validation disabled after a failed `/datapack` command.
- **Evidence:**
  - **Closed-world leaks and cache thrashing:** `Heddle.java:68, 82, 100-110` (read in file) keeps a single `volatile Reader serverReader`, never cleared on `ServerStoppedEvent` (pinning the closed world's `RegistryAccess`), and in single-player every call to `HeddleApi.rules(clientRegistries)` (such as `Effects.clientFiles()` at `Effects.java:171`) evicts the server's `Reader` and vice versa. `PredicateRules.java:95, 123` (read in file) stores `Server.reloadableRegistries()` as map values in a static `WARNED_MISSING` map that is never cleared on `ServerStoppedEvent`, retaining an entire closed world's `ReloadableServerRegistries`.
  - **Session-wide loot error silencing:** `HeddleLoot.java:142, 174` and `LootBridge.java:72` (read in file) use `static final AtomicBoolean THREW` / `TOO_DEEP_LOGGED` instead of per-rule or per-reload tracking, so one broken `heddle:rule` loot table silences exceptions from every other loot table for the rest of the JVM lifetime.
  - **Single-player vs dedicated-server divergence on item-effect `number` formulas:** `Effects.java:171, 469-480` (read in file) evaluates item-effect `number` formulas on the client for tooltips using `HeddleApi.rules(clientRegistries)`. In single-player, client and integrated server share Heddle's `TypeLookup` (`Heddle.java:63, 78`, read in file), so a KubeJS server-script quantity registered in `server_scripts` **works** in tooltips in single-player, then silently resolves to unknown (`0`, hidden by `ClientLook.onSkips`) on a dedicated server where the client runs no server scripts. (Also `Effects.onItemModifiers` reads `clientFiles()` unsynchronized if EMI's `ReloadWorker` inspects item tooltips/attribute modifiers off the render thread.)
  - **Sticky reload window:** `ReloadCommands.java:15-16, 34-37` and `Qualia.java:214-216` (read in file): any failed `/datapack enable nonexistent` command sets `Definitions.reloading = true` on `CommandEvent` and never resets it until a full reload runs, silently skipping read-time validation of `qualia:quale_is` and `qualia:set_quale*` rules in the meantime. Resetting the flag on the next server tick if no reload listener ran closes the window reliably.
- **Check:**
  1. Run `/datapack enable does_not_exist`, then `/qualia rule condition item minecraft:iron_ingot 1 {"type":"qualia:quale_is","quale":"faetouched:h3_cut","has":"rough"}` — read-time rejection is skipped instead of failing at parse time.
  2. Put a KubeJS server-script quantity in an item effect file's `number` and compare the tooltip in single-player vs connected to a dedicated server.
  3. Trigger a runtime throw in one `heddle:rule` loot condition, then trigger a distinct throw in a second `heddle:rule` loot condition — the second logs nothing.
- **Where it ends:** **fix now**.

---

### 17. Client render/tick hot-path waste (`LookPlan.plan` 4× per frame, invisible mobs recoloured and orphaned in `TintMarks`, JSON parsing every item render frame) and `RecolourTextures.size` signed-`long` overflow

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:295-323, 375-473, 497-512, 565-573`; `suite/qualia/src/main/java/dev/acemagex/qualia/client/mixin/LivingEntityRendererMixin.java:40-45`; `suite/qualia/src/main/java/dev/acemagex/qualia/look/ItemPropertyValues.java:59-67`; `suite/qualia/src/main/java/dev/acemagex/qualia/client/RecolourTextures.java:105-108`.
- **Claim:** Every rendered mob matching a look file allocates and recomputes `LookPlan.plan` up to four times per frame, invisible mobs decode and upload unused recoloured textures and orphan `TintMarks` entries, label item properties parse JSON on every item render frame, and `RecolourTextures.size` can overflow signed 64-bit `long` on a hostile PNG header.
- **Evidence:**
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:384, 426, 451, 502` (read in file): `textureFor`, `tintFor`, `layer`, and `onNameTag` each independently call `LookPlan.plan(files, qualia, core().entities().get(entity))`, allocating fresh `ArrayList`s, `List.copyOf`s, and `Plan` records up to 4× per mob per frame; in addition, `particles` (`ClientLook.java:314`, read in file) calls `LookPlan.plan(List.of(f), ...)` per file per mob every tick. Caching the per-frame `(frame, entityId, Plan)` for the entity currently being rendered collapses 4 evaluations to 1.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/mixin/LivingEntityRendererMixin.java:40-45` (read in file) and vanilla 1.21.1 `LivingEntityRenderer.getRenderType(entity, bodyVisible, translucent, glowing)` (inferred from vanilla 1.21.1): `getRenderType` calls `getTextureLocation(entity)` on its first line *before* checking `bodyVisible || translucent`. When a mob is fully invisible (`!bodyVisible && !translucent`), `qualia$recolour` still calls `ClientLook.textureFor`, which decodes/recolours/uploads a `DynamicTexture` and pushes `entity` onto `RECOLOURED` (`ClientLook.java:389-394`, read in file) even though `renderToBuffer` (and therefore `RECOLOURED.take(entity)`) never runs. Guarding `qualia$recolour` with `@Local(argsOnly = true)` `bodyVisible || translucent` avoids both GPU waste and orphaned marks.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/look/ItemPropertyValues.java:59-67` (read in file): for every rendered stack with a `<quale>/<label>` item-model override, line 64 executes `q.shape().test("has", new JsonPrimitive(property.label().get()))` on every frame, allocating a `JsonPrimitive`, `ArrayList`, linear `indexOf`, `DataResult`, and lambda every render call instead of testing the precomputed bit (or cached predicate) for `property.label()`.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientLook.java:568` (read in file): `onSkips` calls `e.getStack().getAttributeModifiers()` again inside tooltip gathering, firing `ItemAttributeModifierEvent` (and re-evaluating item formulas) a second time per tooltip frame.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/client/RecolourTextures.java:105-108` (read in file): `w` and `h` are unsigned 32-bit values (`0..0xFFFF_FFFFL`). If a crafted resource-pack PNG header sets both `w` and `h` near `2^32 - 1`, `w * h` overflows signed 64-bit `long` (potentially negative, bypassing `w * h > RecolourCache.MAX_PIXELS`). Checking `w > RecolourCache.MAX_PIXELS || h > RecolourCache.MAX_PIXELS || w * h > RecolourCache.MAX_PIXELS` closes the overflow.
- **Check:**
  1. Give H11's Silver Cow `/effect give ... minecraft:invisibility 60`, relog, and run `/qualialook status`: `recoloured textures held now` still allocates a texture for the invisible cow.
  2. Profile `ItemPropertyValues.value` and `LookPlan.plan` on a screen with 50 graded mobs or a chest full of label-overridden items.
- **Where it ends:** **fix now**.

---

### 18. A stranger's trip hazards in `suite/heddle/docs/` and `suite/qualia/docs/` — including a wrong 0-based `levels` index, `stored` misdocumented as valid on `qualia:quale_is`, and missing `en_us.json` keys

- **Where:** `suite/qualia/docs/look.md:125, 136, 163-170`; `suite/qualia/docs/recipes.md:18-26`; `suite/qualia/docs/effects.md:5, 44-46`; `suite/qualia/docs/scripts.md:30`; `suite/qualia/docs/commands.md:20, 72`; `suite/qualia/docs/shapes.md:35`; `suite/qualia/README.md:3, 5`; `suite/heddle/docs/rules.md:191-198, 213, 269, 287`; `suite/heddle/src/main/resources/assets/heddle/lang/en_us.json`; `suite/qualia/src/main/resources/assets/qualia/lang/en_us.json`.
- **Claim:** A pack maker following the shipped documentation alone will hit a factual error on `levels` item-model predicates, a false claim that `stored` works in `qualia:quale_is`, silent inversions across sibling formats, omitted features, stale phase jargon, and untranslatable missing language keys.
- **Evidence (all read in cited files):**
  - **Factual bug that breaks packs (`look.md:136` vs `LevelsShape.java:91-103`):** `suite/qualia/docs/look.md:136` says a `levels` item property reads *"a level's position from 0"*, whereas `LevelsShape.java:91-103` stores and reads positions **from 1** (`min() = 1`, `read(stored) = stored`). A stranger writing `"predicate": {"mypack:cut": 1}` expecting the second step instead replaces the plain item's model at step 1!
  - **False equivalence on `stored` (`recipes.md:18-26` vs `QualeIs.java:29`, `EffectReader.java:332-341`, `LookReader.java:119`):** `recipes.md:18` says *"Each requirement names a quale and exactly one test, written as a `qualia:quale_is` rule writes it"*, then lists `stored` in the table — but `stored` works **only** in recipe ingredients; `qualia:quale_is`, effect `when`, and look `when` all reject `"stored"`.
  - **Silent `when`-omitted default inversion (`effects.md:46` vs `look.md:29`):** omitting `when` on an effect file's `attributes` means **always apply (even at default)**, whereas omitting `when` on `effects`, `particles`, and look entries means **only when stored (non-default)** — easy to overlook, and because `stored` is rejected in `when`, a pack maker cannot even write an attribute entry that applies only when stored (unless the default happens to sit outside an ordered range).
  - **Plain JSON string meaning silently flips between files (`qualia-files.md:27` & `rules.md:212` vs `look.md:125`):** `qualia-files.md` `name`/`description` and Heddle `reason` treat a bare JSON string `"mypack.x"` as a **translation key** (`Component.translatable`), whereas `look.md` `name[].text` parses via `ComponentSerialization.CODEC`, where a bare JSON string `"mypack.x"` is a **literal string** (`Component.literal`), and `look.md:125` says *"as a quale file's `name`"*!
  - **Omitted features & stale text:**
    - `look.md:163-170` and `ClientConfig.java:151-156` (`/qualialook status`) both omit `recipe_viewer`.
    - `effects.md:44`, `look.md:31`, `scripts.md:30`, and `commands.md:20` all omit `lacks` from the labels tests.
    - `commands.md:72` omits `/qualialook recipe <id>` (added in 0.8.1).
    - `effects.md:5` still says *"tints, overlays and the like come in a later version"* (shipped in 0.6/0.7).
    - `suite/qualia/README.md:3, 5` still says `version 0.8.0` / `What 0.8.0 holds` (mod is `0.8.1`).
    - `suite/heddle/docs/rules.md:191-198, 213, 269, 287` contains internal phase jargon (*"segment 2b"*) and stale Qualia 0.3.0 notes (*"Qualia's next version adds a direct write of a number"*, *"Qualia 0.3.0 reads and writes stacks only"*).
  - **Missing `en_us.json` keys (hidden from translators by `translatableWithFallback`):**
    - `suite/heddle/src/main/resources/assets/heddle/lang/en_us.json` omits `heddle.script.failed` and `heddle.script.no` (`ScriptTypes.java:114, 142`).
    - `suite/qualia/src/main/resources/assets/qualia/lang/en_us.json` omits every 0.8.0 key (`qualia.demand.*`, `qualia.carry.*`, `qualia.shape.range`, `qualia.emi.*`; `Lines.java:59-143`, `QualiaEmiPlugin.java:179-262`).
- **Check:** Open each cited file at the exact line numbers above and compare `look.md:136` against `LevelsShape.java:91-103`, `look.md:125` against `LookReader.java` (`ComponentSerialization.CODEC`), `ClientConfig.java:151-156` against `ClientConfig.java:51`, and both `en_us.json` files against `Lines.java`, `QualiaEmiPlugin.java`, and `ScriptTypes.java`.
- **Where it ends:** **fix now** (docs and `en_us.json`; **the author's call** if the author also wants to add `"stored"` to `qualia:quale_is` / effect `when` / look `when` for full consistency).

---

### 19. Test, build-rule, and Jade side-query blind spots (`EmiPluginFirstLoadTest`, Heddle-alone boot, `tools/suite.js` Rule 4, and `Tanks.graded`)

- **Where:** `suite/qualia/src/test/java/dev/acemagex/qualia/compat/emi/client/EmiPluginFirstLoadTest.java:51-81`; `tools/suite.js:330-347, 500-537`; `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:16, 85`; `suite/qualia/src/main/java/dev/acemagex/qualia/display/Tanks.java:25-34`; `suite/qualia/src/main/java/dev/acemagex/qualia/compat/jade/TankQualia.java:53-55`; `suite/qualia/docs/testing.md:202`.
- **Claim:** Key promises — EMI info-page generation, Heddle booting without Qualia, common code never reaching its own `client` package, and per-face Jade tank capabilities — have no check that fails when broken.
- **Evidence:**
  - `suite/qualia/src/test/java/dev/acemagex/qualia/compat/emi/client/EmiPluginFirstLoadTest.java:63-72` (read in file): passes `recipesOf = r -> List.of()` and `carry = Map::of`, so `QualiaEmiPlugin.pages` returns early at line 210 (`lastPages == 0`) and never executes lines 211–290 (`pages`, `block`, `items`, `Lines.shapeSummary`, `EmiInfoRecipe`). That is why both Findings 4 and 14 passed tests undetected.
  - `tools/suite.js:500-537` (read in file): `node tools/suite.js server --bare` always loads **every** jar in `SUITE_MODS` (both Heddle and Qualia together, lines 502, 514–520). Nothing automatically boots **Heddle alone without Qualia** on a bare server (nor a physical client without EMI, without Jade, or without KubeJS).
  - `tools/suite.js:330-347` (read in file): Rule 4 checks that common classes never reference `CLIENT_PREFIXES` (`net/minecraft/client/`, etc.) or mixin classes, but does **not** check whether a common class references its own `client` package (`dev/acemagex/<mod>/client/`). `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:16, 85` (read in file) already imports `dev.acemagex.heddle.client.HeddleClient` directly (safe today only because `HeddleClient.init` exposes no client types in its signature, unlike `QualiaClient` which uses `@Mod(value = ..., dist = Dist.CLIENT)`). A later suite mod copying `Heddle.java`'s pattern with a client type in a method signature passes `suite.js check` and crashes on a dedicated server.
  - `suite/qualia/src/main/java/dev/acemagex/qualia/display/Tanks.java:27` and `suite/qualia/src/main/java/dev/acemagex/qualia/compat/jade/TankQualia.java:54` (read in file): `Tanks.graded` queries `level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null)` with `null` side only. Any modded tank or machine exposing `Capabilities.FluidHandler.BLOCK` only per-face (`Direction`) shows no Jade tank qualia even though `TankQualia` has `accessor.getSide()` available as a fallback when `null` returns `null`.
  - `suite/qualia/docs/testing.md:202` (read in file): explicitly notes that `F3+T` resource-reload release of `RecolourTextures` is still untested on a real client.
- **Check:**
  1. Inspect `EmiPluginFirstLoadTest.java:63-72` (`lastPages == 0`) and add a test with real `Quale` definitions, recipes, and carry rules.
  2. Add a mutant to `tools/suite.js` where a common class calls `dev.acemagex.qualia.client.ClientConfig.look()` and run `node tools/suite.js check` — today it passes silently.
  3. Boot `headless-test.js --bare` with only `heddle-0.5.0.jar` (no `qualia` jar) to verify Heddle truly loads and passes commands standalone.
- **Where it ends:** **fix now** (add the missing EMI page test, Heddle-only server check, Rule 4 check + move `HeddleClient` to `@Mod(dist = Dist.CLIENT)` to match `QualiaClient`, and `accessor.getSide()` fallback in `TankQualia`/`Tanks`).

---

## The three things I would fix before anything else

1. **Close the Phase-1 public-interface gaps before a single Phase 2–3 mod implements or calls them (Findings 2, 3, 7, 11, 12):** add `ContextKey<T>` to `RuleContext`, add `drain` to `MediumEngine`/`Medium` and settle `Carrier.GAS`'s runtime path with the author, add batch `mergeAll` to `Merger`/`Mergers`, add `"subject"` to `Shape.RESERVED` and `default summary(...)` to `Shape`, switch `QualiaApi.breed`/`spawned` from mutable `RuleContext.Builder` to immutable `RuleContext`, and hide `Services`/`install` from the published `api` surface. Every one of these is cheap now and painful once five mods and external packs implement or call them.
2. **Fix the EMI sync race, info-page targeting, and `Lines.shapeSummary` OOM crash (Findings 1, 4, 14):** ensure EMI info pages rebuild (or refresh cleanly via an EMI reload / sync listener) once `qualia:definitions` and `qualia:carry_files` arrive on join and `/reload`, fix `Lines.shapeSummary`'s 32-bit `int` overflow and unordered-shape assumption, resolve carry info-page items against the recipe's output, clear `ViewerReport.hook` on logout, and back all of it with a real `EmiPluginFirstLoadTest` that actually runs `pages(...)`.
3. **Fix the runtime correctness and client bugs that have no failing test today (Findings 5, 6, 8, 9, 10, 17):** snapshot modifiers before removing in `Effects.reapplyItems`, fix `ClientLook.vanillaChecks`'s early return on scoreboard teams, enforce carrier checks + safe cache publication in `DemandCheck`, reconcile saved default-equal values in `Values.isStored`/`QualiaCore.values` and empty stacks in `StackValues.set`, listen to `MobEffectEvent.Expired` so infinite mob effects cannot leak after potions, and guard `LivingEntityRendererMixin.qualia$recolour` on `bodyVisible || translucent` while caching per-frame `LookPlan.plan` and precomputing `ItemPropertyValues` label bits.

---

## What I could not check and why

This was a read-only delegated run: I could not compile `suite/`, run JUnit (`gradlew test`), run `node tools/suite.js check`, `mutants`, or `server --bare`, start a headless server or physical client, attach a profiler, or disassemble class bytecode. Specifically:

- **Bytecode-level verification not run:** `node tools/jar.js class` was refused by the read-only guard (only `list`, `read`, and `grep` are allowed), so vanilla/NeoForge/EMI internals — `AttributeInstance.getModifiers()`'s backing map behaviour in Finding 5, `LivingEntityRenderer.getRenderType`'s call order in Finding 17, exact `PlayerList` packet ordering relative to `OnDatapackSyncEvent` in Finding 1, and `EmiAccelerator`'s interaction with `EmiReloadManager$ReloadWorker` (confirmed to ship `EmiReloadWorkerMixin` and `EmiReloadManagerMixin` via `jar.js grep`, run) — are marked **inferred** and given concrete repeatable checks for the Fable reviewer or builder to verify.
- **Client-only visual and runtime paths not executed:** `F3+T` reload of `RecolourTextures`, Sodium/Iris/EntityJS/Tooltip Overhaul/Apothic Attributes rendering interactions, dedicated-server latency timing for EMI + `SyncService`, and physical-client boot with EMI, Jade, or KubeJS absent could not be run.
- **Problems and guard refusals hit during this run:**
  1. `read_file` on `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/VanillaTypes.java` failed (`file does not exist`) — guessed filename; world rules live in `rule/WorldRules.java`, which I read instead.
  2. `read_file` on `suite/qualia/src/main/java/dev/acemagex/qualia/compat/emi/client/ClientCarry.java`, `ViewerReport.java`, and `suite/qualia/src/main/java/dev/acemagex/qualia/client/ClientTooltipFix.java` failed (`file does not exist`) — wrong package/name guesses; read `carry/ClientCarry.java`, `client/ViewerReport.java`, and `ClientLook.java` instead.
  3. `read_file` on `suite/qualia/src/main/java/dev/acemagex/qualia/compat/jade/Tanks.java` failed (`file does not exist`) — Jade compat class is `compat/jade/TankQualia.java` and `Tanks.java` is in `display/Tanks.java`; read both instead.
  4. `run_command` with `|` inside `node tools/jar.js grep` regexes (`OnDatapackSyncEvent|RecipesUpdatedEvent|TagsUpdatedEvent|reload` on `emi-1.1.24`, and `EmiRecipe|EmiPlugin` on `Multiblocked2-1.21`) was refused by `tools/agy-guard.js` (shell metacharacters disallowed in delegated read-only runs); ran separate plain single-token `node tools/jar.js grep` commands instead.
  5. `run_command` with `node tools/jar.js class` (on `dev.emi.emi.screen.WidgetGroup` and `dev.emi.emi.runtime.EmiReloadManager`) was refused by `tools/agy-guard.js` (`tools/jar.js`: only `list`, `read`, and `grep` allowed in read-only runs); kept to `jar.js grep` and marked bytecode-dependent details as inferred.
  6. `run_command` with `git grep -n ^# knowledge/proposals/systems-suite-gameplan.md` was refused by `tools/agy-guard.js` (metacharacters `^`/`#`); read `systems-suite-gameplan.md` directly with `read_file`.

---

## Are Heddle 0.5.0 and Qualia 0.8.1 ready to have five more mods built on them?

The architectural bones are genuinely strong — the dependency rules enforced by `tools/suite.js`, the pure-Java planning split (`LookPlan`, `EffectPlan`, `CarryRule`, `Values`, `Recolour`), the explicit error-handling discipline, and the thoroughness of the markdown docs put these two mods far ahead of typical early Minecraft library code — **but they are not quite ready to lock down and build five more mods on as they stand today.** A small number of load-bearing seams sit right on the Phase-1 contracts that later mods will implement or depend on (`MediumEngine` lacking `drain` and `Carrier.GAS` having no working path through Qualia, `RuleContext` lacking a typed `ContextKey<T>` for Stint/Knack/Hand and Hearth state, pairwise-only `Merger`/`Mergers`, `Shape.RESERVED` missing `"subject"` and `Shape` lacking `summary`, mutable `RuleContext.Builder` and leaky `Services` SPIs in `api`), alongside real runtime and client faults (`QualiaEmiPlugin`'s sync race and untested info pages, `Lines.shapeSummary`'s `int`-overflow OOM, `Effects.reapplyItems`'s iteration-during-removal, `ClientLook.vanillaChecks`'s scoreboard-team bypass, leaking infinite mob effects, and `look.md`'s 0-based `levels` bug). None of these requires a redesign; a focused hardening pass to close those agreed **fix now** items will put both mods on a genuinely publishable footing for Phase 2a (Knack) and everything after it.
