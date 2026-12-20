# Phase 1 Review Round (Slice 2): Review of Heddle 0.6.0 and Qualia 0.9.0 Signatures Sketches

Reviewed against `.tasks/B-114/suite/` (Heddle 0.5.1, Qualia 0.8.2 on branch `task/B-114`), `reference/research/2026-12-04-phase1-review-ledger.md`, and `knowledge/proposals/systems-suite-gameplan.md`. Fixed author answers **A1**, **A2**, and **A3** are treated as settled. Every statement of fact is tagged **(read: ...)**, **(run: ...)**, or **(inferred: ...)**.

---

# Part 1: Heddle 0.6.0 Sketch (`.tasks/B-114/suite/heddle/docs/api-sketch-0.6.md`)

## 1. H1: Multi-portion `Merger`, `MergeContext`, and remainders (`api-sketch-0.6.md:15-113`)

**Verdict: build with changes**

### Reasons

1. **Ledger H1 and A1/A3:**
   - The sketch meets A3 by adding `MergeKind.GAS` and deferring the `RuleContext` gas mark to phase 3a **(read: `api-sketch-0.6.md:9, 28`)**.
   - The sketch **fails A1 for two-holder merges** (Effluvia gas cells diffusing pairwise, Hand and Hearth vessel-to-vessel pours, and Qualia's own 64-cell test at `api-sketch-0.9.md:29`). Putting a single `Optional<Tag> remainder()` on `MergeContext` that applies only to portion 0 **(read: `api-sketch-0.6.md:35, 44, 74-75`)** discards portion 1's remainder whenever two holders merge. That breaks commutativity (`merge(A, B) != merge(B, A)`) and causes steady downward drift in pairwise equalization (see **P2**). Every portion needs its own `Optional<Tag> remainder`.
   - `MergersImpl` currently skips calling a merger when `Objects.equals(va, vb)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/merge/MergersImpl.java:80`)** and builds its component set `types` solely from `left.keySet()` and `right.keySet()` **(read: `MergersImpl.java:66-67`)**. With remainders, both shortcuts are wrong:
     - Pouring `1000 mB` at `70` (no remainder) into a vessel holding `1000 mB` at `70` (remainder `70.9`) has equal component values (`70 == 70`). Skipping the merger either drops `70.9` or keeps `70.9` across `2000 mB` instead of diluting to `70.45`.
     - Merging a holder at all-defaults carrying a remainder (`Merged.absent(rem)`) with another default stack has `qualia:values` absent from every patch; unless `types` also unions every portion's `remainders.keySet()`, the merger is never called and the remainder vanishes.
   - `Merger.merge(ctx, portions)` default fold **(read: `api-sketch-0.6.md:71-77`)** must honor `Merger.java:7`'s contract ("Heddle calls it only when the two sides' values differ") **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java:7`)**: folding `[v, v, v2]` without skipping equal adjacent values would pass `(v, a1, v, a2)` to a 0.5 merger that assumes `a != b`. The fold must skip the 2-arg call when `Objects.equals(acc, next.value())` while still summing `accAmount`, must treat `Merged.Absent` as `acc = null` while still adding `next.amount()`, must stop immediately on `Merged.Refused`, and must guard against `long` overflow when summing amounts.

2. **Signature accuracy against `.tasks/B-114/suite/heddle/`:**
   - **Wrong class name:** `api-sketch-0.6.md:100` writes `` `MergeResult.Merged` ``. The actual record in `MergeResult.java:11` is **`MergeResult.Joined`** **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/MergeResult.java:11`)**.
   - **Unimplementable 0.5 shim (`api-sketch-0.6.md:38, 85`):** `MergeContext.of(LogicalSide, HolderLookup.Provider, MergeKind)` requires a non-null `HolderLookup.Provider`, and line 85 says the 0.5 `Mergers.merge(...)` methods build a server `MergeContext`. `MergersImpl` holds no `MinecraftServer` and no registries **(read: `MergersImpl.java:24-37`)**, and plain unit tests (`MergeTest.java:34, 51`) run with no server at all **(read: `suite/heddle/src/test/java/dev/acemagex/heddle/merge/MergeTest.java:34, 51`)**. Furthermore, `Mergers.merge(prototype, a, amountA, b, amountB)` has no stacks and cannot pick `ITEM` or `FLUID`—it must pass `MergeKind.OTHER`. `MergeContext.registries()` must be `Optional<HolderLookup.Provider>` (accepting `@Nullable`, matching `Reader.java:38`).
   - **`Merged.Absent` omitted behind `...` (`api-sketch-0.6.md:55, 58`):** `Merged.Absent<T>` is a singleton `final class` with no fields and reference equality **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merged.java:33-43`)**. Giving it a remainder requires turning `Absent` into a record or value class with `Optional<Tag> remainder()`, `equals`, and `hashCode` (or keeping `INSTANCE` for empty remainder and constructing a value object when non-empty).
   - **Mutable `Tag` exposure:** Minecraft's `net.minecraft.nbt.Tag` (`CompoundTag`) is mutable. `MergePortion`, `Merged.Value`, `Merged.Absent`, and `MergeResult.Joined` must defensively copy tags (`Tag::copy`) on entry and exit, and `Joined.remainders()` must be an unmodifiable map.
   - `Merger.merge(@Nullable T a, long amountA, @Nullable T b, long amountB)` is confirmed unchanged (`long` already; see **P1**) **(read: `Merger.java:24`, `Mergers.java:31`)**.

3. **"Breaks" list (`api-sketch-0.6.md:110`):**
   - Understates two real source/binary breaks in Java 21:
     1. Adding a component to `record Value<T>(T value)` and `record Joined(DataComponentPatch patch)` **(read: `Merged.java:28`, `MergeResult.java:11`)** breaks any Java 21 record deconstruction pattern (`case MergeResult.Joined(var patch)` / `case Merged.Value(var v)`).
     2. Line 57 retains the 1-arg constructor on `Merged.Value`, but line 100 omits retaining the 1-arg constructor on `MergeResult.Joined(DataComponentPatch)`.
     3. Any caller comparing `m == Merged.absent()` breaks once `Absent` carries a remainder; use `m instanceof Merged.Absent`.

4. **Five later mods and Create compat (`knowledge/proposals/systems-suite-gameplan.md`):**
   - **Knack / Stint / Haft and Helm:** Do not merge fluids/gas; only use `Mergers.mergeItems` if combining crafted stacks. Unaffected once 0.5 methods delegate cleanly.
   - **Hand and Hearth (vessels / ladles / pouring):**
     ```java
     // Vessel A pouring into Vessel B (two holders, both may hold remainders):
     MergeContext ctx = MergeContext.of(level, MergeKind.FLUID);
     MergeResult r = HeddleApi.mergers().merge(
         DataComponentMap.EMPTY, ctx,
         List.of(
             new MergePortion<>(vesselB.getComponentsPatch(), vesselB.getAmount(), vesselBRemainders),
             new MergePortion<>(poured.getComponentsPatch(), poured.getAmount(), vesselARemainders)
         )
     );
     ```
     *Where the sketch bends:* Under the sketch's single `holderRemainders` map, pouring from Vessel A into Vessel B drops Vessel A's remainder. Moving per-portion remainders onto the portion record fixes both single-holder and holder-to-holder pours with one call.
   - **Effluvia (gas cells diffusing across neighbors):**
     ```java
     // 7-way cell update (center + up to 6 neighbors, every cell is a holder with remainders):
     MergeContext ctx = MergeContext.of(level, MergeKind.GAS);
     MergeResult r = HeddleApi.mergers().merge(DataComponentMap.EMPTY, ctx, cellPortionsWithRemainders);
     ```
     *Where the sketch bends:* Effluvia cannot equalize 2 to 7 neighboring gas cells accurately unless every portion carries its own remainder. Also note: for high-frequency gas ticks, a convenience overload or reusing `MergeContext` per tick avoids per-cell allocation; `MergeContext` being immutable and free of `remainder` lets Effluvia build **one** `MergeContext` per level tick and reuse it across every cell merge!
   - **Create compatibility (fluid tanks, mixers, basins, pipes):**
     ```java
     // Basin mixing 3 fluid inputs in one call (no order dependence):
     MergeContext ctx = MergeContext.of(level, MergeKind.FLUID);
     MergeResult r = HeddleApi.mergers().merge(DataComponentMap.EMPTY, ctx, fluidPortions);
     ```
     Create fluid tanks that store a remainder must NOT take NeoForge/Create's `FluidStack.isSameFluidSameComponents -> grow()` fast path when their remainders map is non-empty (see **P2**).

5. **Test (`api-sketch-0.6.md:112`):**
   - Misses four failure modes that would silently pass the sketched test:
     1. Equal component values where one portion carries a remainder (`patch(70)` with rem + `patch(70)` without rem) — tests that `MergersImpl` does NOT take the `Objects.equals` shortcut.
     2. All portions absent (`null` component) where one portion carries a remainder (`Merged.absent(rem)`) — tests that `MergersImpl` unions remainder keys into `types`.
     3. Two portions both carrying remainders — tests that every portion's remainder reaches the merger in order.
     4. Default fold skipping 2-arg `merge` when adjacent values match (`[10, 10, 20]`) and handling `Merged.absent()` mid-fold (`[10, 20, 30]` where `10+20 -> absent`, then `null+30`).

### Requested changes

1. Put per-portion remainder on `MergePortion<T>` and remove `remainder()` / `withRemainder(...)` from `MergeContext`; make `registries()` optional:
   ```java
   public record MergePortion<T>(@Nullable T value, long amount, Optional<Tag> remainder) {
       public MergePortion {
           if (amount < 0) throw new IllegalArgumentException("amount below 0");
           Objects.requireNonNull(remainder, "remainder");
           remainder = remainder.map(Tag::copy);
       }
       public MergePortion(@Nullable T value, long amount) {
           this(value, amount, Optional.empty());
       }
       @Override
       public Optional<Tag> remainder() {
           return remainder.map(Tag::copy);
       }
   }

   public final class MergeContext {
       public static MergeContext of(LogicalSide side, @Nullable HolderLookup.Provider registries, MergeKind kind);
       public static MergeContext of(Level level, MergeKind kind);
       public LogicalSide side();
       public Optional<HolderLookup.Provider> registries();
       public MergeKind kind();
   }
   ```
2. Represent a patch portion with its per-component remainders map for `Mergers.merge`, and remove the separate `holderRemainders` argument:
   ```java
   public record PatchPortion(DataComponentPatch patch, long amount, Map<DataComponentType<?>, Tag> remainders) {
       public PatchPortion {
           Objects.requireNonNull(patch, "patch");
           if (amount < 0) throw new IllegalArgumentException("amount below 0");
           Objects.requireNonNull(remainders, "remainders");
           // defensively copy each Tag and store as unmodifiable map
       }
       public PatchPortion(DataComponentPatch patch, long amount) {
           this(patch, amount, Map.of());
       }
   }

   public interface Mergers {
       MergeResult merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB);
       Optional<ItemStack> mergeItems(ItemStack a, ItemStack b);
       Optional<FluidStack> mergeFluids(FluidStack a, FluidStack b);
       boolean hasMerger(DataComponentType<?> type);

       MergeResult merge(DataComponentMap prototype, MergeContext ctx, List<PatchPortion> portions);
   }
   ```
   (The 0.5 methods delegate with `MergeContext.of(LogicalSide.SERVER, currentRegistriesOrNull(), kind)`, using `MergeKind.OTHER` for the 5-arg `merge`, `ITEM` for `mergeItems`, `FLUID` for `mergeFluids`.)
3. Fix the class name `MergeResult.Joined`, keep 1-arg constructors on both `Merged.Value` and `MergeResult.Joined`, define `Merged.Absent` cleanly with `remainder()` and value equality, and defensively copy all `Tag`s:
   ```java
   public sealed interface Merged<T> {
       static <T> Merged<T> value(T value);
       static <T> Merged<T> value(T value, @Nullable Tag remainder);
       static <T> Merged<T> absent();
       static <T> Merged<T> absent(@Nullable Tag remainder);
       static <T> Merged<T> refused(Component reason);

       record Value<T>(T value, Optional<Tag> remainder) implements Merged<T> {
           public Value { /* requireNonNull, copy tag */ }
           public Value(T value) { this(value, Optional.empty()); }
           @Override public Optional<Tag> remainder() { return remainder.map(Tag::copy); }
       }
       record Absent<T>(Optional<Tag> remainder) implements Merged<T> {
           public Absent { /* requireNonNull, copy tag */ }
           public Absent() { this(Optional.empty()); }
           @Override public Optional<Tag> remainder() { return remainder.map(Tag::copy); }
       }
       record Refused<T>(Component reason) implements Merged<T> { }
   }

   public sealed interface MergeResult {
       record Joined(DataComponentPatch patch, Map<DataComponentType<?>, Tag> remainders) implements MergeResult {
           public Joined { /* requireNonNull, copy tags into unmodifiable map */ }
           public Joined(DataComponentPatch patch) { this(patch, Map.of()); }
           @Override public Map<DataComponentType<?>, Tag> remainders() { /* unmodifiable map of tag copies */ }
       }
       record Refused(DataComponentType<?> type, Component reason) implements MergeResult { }
   }
   ```
4. Specify `MergersImpl`'s walk: union every portion's `PatchedDataComponentMap.keySet()` **and** every portion's `remainders.keySet()` into `types`; skip calling the merger ONLY when all portions have equal component values **and** NO portion carries a remainder for that type. If all values are equal, a remainder is present, and no merger is registered for that type, keep the value and drop the orphan remainder (do not refuse).
5. Specify `Merger.merge(MergeContext, List<MergePortion<T>>)`'s default fold: require `portions.size() >= 2` and non-null elements; skip calling 2-arg `merge` when `Objects.equals(acc, next.value())` (still accumulating `accAmount` with overflow check); on `Merged.Absent`, set `acc = null` and accumulate `accAmount`; on `Merged.Refused`, return immediately.
6. Update **Breaks** to note Java 21 record deconstruction patterns on `Merged.Value` and `MergeResult.Joined`, and `== Merged.absent()`. Add the 4 missing test cases above to `MergeTest`.

---

## 2. H2: Setting names Heddle owns (`api-sketch-0.6.md:114-143`)

**Verdict: build with changes**

### Reasons

1. **Ledger H2:** Satisfies ledger H2. Confirmed zero existing `heddle_*` keys in `suite/` and `minecraft/kubejs/` **(run: `git grep heddle_ suite minecraft/kubejs` returned 0 hits)** and zero Java rule types reading `"reason"` from settings (`Reader.java:73` is the sole reader; `QualeIs.java:29`, `Demand.java:27`, and `Shape.java:33` only list it to exclude it) **(run: `git grep reason suite/heddle/src/main suite/qualia/src/main`)**.
2. **Signature accuracy and implementation traps:**
   - `RuleReader.reserved(String key)` at `api-sketch-0.6.md:129` calls `RESERVED.contains(key)`: `Set.of(...)` throws `NullPointerException` on `null`. Must null-guard `key != null`.
   - `Reader.condition` currently reads `typed.settings.get(REASON)` **after** `typed(...)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:72-78`)**. If `typed(...)` strips `reason`, `Reader.condition` must extract and validate `reason` from the original `JsonObject` (or have `typed` return it) before stripping, while `BoundCondition`/`BoundQuantity`/`BoundOutcome` still store the original unmodified `json` as `source()` so `conditionCodec()` round-trips keep `reason`, `subject`, and `heddle_*`.
   - `Reader.typed` currently skips `deepCopy()` when `SUBJECT` is absent **(read: `Reader.java:147`)**. It must copy whenever `reason`, `subject`, or any `heddle_*` key is present so the caller's `JsonObject` is never mutated.
   - `ScriptTypes.java:39` hardcodes `HEDDLE_KEYS = Set.of("type", Reader.REASON, Reader.SUBJECT)` and passes it to `PlainJson.settings(JsonObject, Set<String>)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/script/ScriptTypes.java:39, 126, 163, 198`, `PlainJson.java:24-27`)**. `PlainJson.settings` must accept `Predicate<String>` (`RuleReader::reserved`) so script types also never see `heddle_*` keys even if instantiated directly.
   - `ConditionType.java:28` Javadoc still states `reason` is in `settings` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/ConditionType.java:28`)** — must be updated.
3. **"Breaks" list (`api-sketch-0.6.md:140`):** Holds. Confirmed no Heddle/Qualia type reads `reason` and no pack file uses `heddle_*`.
4. **Five later mods:**
   - Knack (`knack:has_knowledge`), Stint (`stint:station_active`), Hand and Hearth (`handandhearth:vessel_temp`), Haft and Helm (`haftandhelm:part_material`), Effluvia (`effluvia:gas_concentration`) all register types with plain settings keys; none conflict with `heddle_*`, and any future `heddle_*` meta-key is stripped before their `parse` runs.
5. **Test (`api-sketch-0.6.md:142`):** Solid, provided it also asserts `rule.source()` still retains `reason`, `subject`, and `heddle_note` (codec round-trip) and tests `RuleReader.reserved(null) == false` and script types receiving stripped settings.

### Requested changes

1. Null-guard `RuleReader.reserved`:
   ```java
   public interface RuleReader {
       Set<String> RESERVED = Set.of("type", "reason", "subject");
       String RESERVED_PREFIX = "heddle_";
       static boolean reserved(@Nullable String key) {
           return key != null && (RESERVED.contains(key) || key.startsWith(RESERVED_PREFIX));
       }
   }
   ```
2. Update `PlainJson.settings(JsonObject settings, Predicate<String> skip)` and pass `RuleReader::reserved` from `ScriptTypes` (replacing `HEDDLE_KEYS`).
3. Extract `reason` in `Reader.condition` / `Reader.typed` before stripping `reason`, `subject`, and `heddle_*` on a `deepCopy()`, preserving unmodified `json` as `source()`. Update `ConditionType.java:28` Javadoc.
4. Add `source()` preservation and `RuleReader.reserved(null)` assertions to `ReservedKeysTest`.

---

## 3. H5: `SyncChannel.onClientCleared` (`api-sketch-0.6.md:144-164`)

**Verdict: build with changes**

### Reasons

1. **Ledger H5:** Satisfies ledger H5 (`SyncChannel` notifies subscribers on `SyncService.clearClient()`).
2. **Signature accuracy and subtle ordering bug:**
   - `SyncChannel` is Heddle-only **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/package-info.java:17-19`, `SyncChannel.java:14`)**, so adding `void onClientCleared(Runnable listener);` is non-breaking.
   - **Cross-channel ordering bug:** `SyncService.clearClient()` loops `for (Channel<?> c : channels.values()) c.clearClient();` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:162-164`)**. If `c.clearClient()` clears `clientValue` and immediately runs listeners, a cleared listener on channel A (`qualia:definitions`) that touches another view (or triggers a helper reading channel B, e.g. `qualia:effect_files` or `qualia:carry_files`) sees stale `clientValue()` on channel B! `SyncService.clearClient()` must clear `clientValue = null` on **all** channels in pass 1, then fire `onClientCleared` listeners in pass 2.
   - Require `Objects.requireNonNull(listener, "listener")` on `onClientCleared` (and verify `onClientUpdate` does the same).
   - "logged once" (`api-sketch-0.6.md:159`) is ambiguous: once per logout (per `clearClient()` call) is right so a recurring broken listener is not silenced for the rest of the client session.
3. **"Breaks" list (`api-sketch-0.6.md:161`):** Holds (only Heddle implements `SyncChannel`).
4. **Five later mods:**
   - Knack (`knack:trees`), Stint (`stint:boards`), Hand and Hearth (`handandhearth:processes`), Haft and Helm (`haftandhelm:materials`), and Effluvia (`effluvia:gases`) all sync registries/configs via `SyncChannel` and drop client caches in `channel.onClientCleared(cache::clear)`. Clean and natural.
5. **Test (`api-sketch-0.6.md:163`):** Mostly good, but does not test two channels clearing together (channel A's cleared listener checking channel B's `clientValue().isEmpty()`).

### Requested changes

1. Keep the signature with explicit null-rejection Javadoc:
   ```java
   public interface SyncChannel<T> {
       ResourceLocation id();
       Optional<T> clientValue();
       void onClientUpdate(Consumer<T> listener);
       /** Since 0.6.0: told on the client when the value is cleared (leaving a world), after every channel's clientValue() is empty. */
       void onClientCleared(Runnable listener);
       void push(MinecraftServer server);
   }
   ```
2. Implement `SyncService.clearClient()` in two passes: pass 1 sets `clientValue = null` on all channels; pass 2 invokes each channel's cleared listeners (each in its own `try`/`catch (RuntimeException)` logged once per clear).
3. Add a two-channel assertion to `SyncTest.leavingAServerTellsTheSubscribers` proving channel A's cleared listener sees channel B's `clientValue()` already empty.

---

## 4. H8: Client-side rule declaration (`api-sketch-0.6.md:165-214`)

**Verdict: build with changes**

### Reasons

1. **Author's answer A2 and core design flaw:**
   - Default `answersOnClient() == false` matches A2 ("default value to be server-only typing") **(read: `api-sketch-0.6.md:8, 180`)**.
   - **Major flaw — `answersOn(Level)` cannot be asked on a dedicated server or in plain tests without a `ClientLevel`:** `api-sketch-0.6.md:195` exposes only `answersOn(Level level)`. Yet Qualia's `/qualia effect check` runs on the **server** **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/command/QualiaCommands.java:449-462`)** where no `ClientLevel` exists, and plain JUnit tests (`RulesTest`, `EffectReaderTest`) have no `ClientLevel` except by forging one with `sun.misc.Unsafe.allocateInstance` **(read: `suite/heddle/src/test/java/dev/acemagex/heddle/rule/PromisesTest.java:107-115`)**! Adding `default boolean answersOnClient() { return false; }` directly on `Condition`, `Quantity`, and `Outcome` (with `answersOn(Level)` delegating to `!level.isClientSide() || answersOnClient()`) eliminates `Unsafe` in tests and lets server commands and reload listeners check client-answerability directly.
   - **P4 flaw — per-instance / dynamic rules:** Most Java types return lambdas (`Builtins.Rule.Cond`, `WorldRules`) whose `Condition` inherits `answersOnClient() == false`. Thus `BoundCondition` cannot blindly AND `resolved.answersOnClient()`, yet ignoring `resolved` prevents a type whose client-safety depends on its settings (e.g., `light` `sky` vs `combined`) or a rule holding a dynamic/external child rule from answering accurately. Adding `default boolean answersOnClient(Condition parsed) { return answersOnClient(); }` (same for `QuantityType` / `OutcomeType`) solves both cleanly with zero boilerplate for lambda types (see **P4**).
   - **P5 flaw — `{client: true}` on script types is unsafe and breaks SP/MP parity:** Rhino's `InterfaceAdapter.invoke` touches unsynchronized `KubeJSContext` state outside `cx.lock`, AND dedicated-server clients never load `server_scripts` (see **P5**). Drop `{client: true}` and keep script types server-only.
   - **P3 flaw — wrong "yes" on `light` (and `if` self-contradiction):**
     - `api-sketch-0.6.md:203` lists `if (both kinds)` under **Yes**, then immediately lists `every outcome` under **No**. `Builtins.java:52, 59` has only two `if`s: `Outcome` (`ifThen`) and `Quantity` (`ifValue`) **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Builtins.java:52, 59`)**. Only quantity `if` can be Yes.
     - `light` (default `kind: "combined"`) calls `level.getMaxLocalRawBrightness(p)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/rule/WorldRules.java:79`)**, which depends on `Level.skyDarken` — a field `ServerLevel` updates each tick and `ClientLevel` does not (see **P3**). Mark `light` server-only (`false`) unless verified/fixed!

2. **Signature accuracy and internal wiring gaps:**
   - **Missing wrappers in `BoundRules` and `ScriptRules`:**
     - `BoundRules.Constant` (bare numbers, `BoundRules.java:239`) does not extend `BoundQuantity` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/rule/BoundRules.java:239-244`)** -> must override `answersOnClient() { return true; }`.
     - `FocusedCondition`, `FocusedQuantity`, `FocusedOutcome` (`BoundRules.java:150-236`) do not extend `Bound` -> must delegate `answersOnClient()` to `inner`.
     - `ScriptRules.LateCondition/LateQuantity/LateOutcome` (`ScriptRules.java:151-197`) -> keep `false` (or delegate to resolved target).
   - **Late binding + caching trap (`api-sketch-0.6.md:199`):** "work it out once per parse" breaks after script reload or when a late-bound type transitions from unknown to known (or changes). `Bound*.answersOnClient()` must call `current()` (re-parsing if `lookup.generation()` moved) and check `resolved != null && typeAllows && allRecordedChildrenAnswerOnClient()` (evaluating children's `answersOnClient()` live, since a nested child may itself re-bind!).
   - **Thread safety (H3):** `Reader` is shared across parallel loot-table worker threads **(read: `ledger.md:32`)**. Recording nested rules during `parse` MUST use a fresh per-parse `RecordingReader` wrapper (NOT a mutable list on `Reader`), AND `RecordingReader` must also wrap `conditionCodec()`, `quantityCodec()`, and `outcomeCodec()` so types parsing nested rules via codecs are recorded too.
   - **Missing lang key (Build Rule 6):** `api-sketch-0.6.md:199` introduces `heddle.rule.server_only`, which is not in `en_us.json` **(read: `suite/heddle/src/main/resources/assets/heddle/lang/en_us.json:1-22`)**. Must be added or `tools/suite.js check` Rule 6 fails.

3. **"Breaks" list (`api-sketch-0.6.md:211`):** Holds for compile compatibility. On behavior, note that a client evaluating an unknown type now returns `answersOnClient() == false` and logs `heddle.rule.server_only` instead of silently returning the stand-in (confirm whether `unknown_type` or `server_only` wins when evaluated on a client; checking `answersOnClient()` first is consistent).

4. **Five later mods:**
   - **Knack:** `knack:has_knowledge` / `knack:mastery` read client-synced player knowledge -> override `answersOnClient() { return true; }`, so Knack's screen can preview unlocked steps immediately; server-only gates (e.g. `predicate`, `chance`, world-state script types) fall back cleanly to H9 in phase 2a.
   - **Stint:** `stint:station_ready` / `stint:task_progress` default `false` (server-only) unless synced; HUD uses H9 in phase 2a.
   - **Hand and Hearth / Haft and Helm / Effluvia:** Component-backed item/fluid/entity types (`haftandhelm:part_material`, etc.) opt into `answersOnClient() == true`; server-only machine/recipe-state types stay `false` by default.

5. **Test (`api-sketch-0.6.md:213`):**
   - Needs additions: (a) bare number (`Constant`) answers `true`; (b) focused rule (`"subject": "x"`) inherits its inner rule's answer; (c) unknown type answers `false`, then flips to `true` after a client-safe type is registered and generation bumps (late re-binding); (d) nested rule parsed via `reader.quantityCodec()` is recorded; (e) `Outcome` always returns `answersOnClient() == false` even if its `OutcomeType` returns `true`; (f) evaluating a server-only condition on a client returns `Verdict.no` with `heddle.rule.server_only` (not silently passing) and logs once.

### Requested changes

1. Add `answersOnClient()` to both the `*Type` interfaces (with the parsed-rule overload for P4) and the rule interfaces:
   ```java
   public interface ConditionType {         // same pair on QuantityType and OutcomeType
       DataResult<Condition> parse(JsonObject settings, RuleReader reader);
       default boolean answersOnClient() { return false; }
       default boolean answersOnClient(Condition parsed) { return answersOnClient(); }
   }

   public interface Condition {             // same pair on Quantity and Outcome (Outcome overrides answersOnClient() -> false in BoundOutcome)
       Verdict test(RuleContext ctx);
       default boolean answersOnClient() { return false; }
       default boolean answersOn(Level level) {
           return !Objects.requireNonNull(level, "level").isClientSide() || answersOnClient();
       }
   }
   ```
2. Drop `{client: true}` from `HeddleEvents.registerTypes`; keep all script types server-only (`answersOnClient() == false`).
3. Fix the built-in "yes" list (`api-sketch-0.6.md:203`):
   - Remove outcome `if` (only quantity `if` declares `true`).
   - Move `light` to **No (server-only)** unless Fable confirms `ClientLevel` updates `skyDarken` or `WorldRules.light` computes sky darkening identically on both sides (or restrict `true` to `kind != COMBINED` via `answersOnClient(Quantity)`).
   - Document `time_of_day` / `moon_phase` caveats (BetterDays client interpolation; cross-dimension `onItemModifiers` mismatch — see **P3**).
4. Implement `answersOnClient()` on `BoundCondition`, `BoundQuantity`, `BoundOutcome` (always `false`), `BoundRules.Constant` (`true`), `FocusedCondition`, `FocusedQuantity`, `FocusedOutcome` (delegate to `inner`), and `ScriptRules.Late*`. Use a per-parse thread-safe `RecordingReader` that also wraps `conditionCodec()`/`quantityCodec()`/`outcomeCodec()`.
5. Add `"heddle.rule.server_only"` to `suite/heddle/src/main/resources/assets/heddle/lang/en_us.json`.
6. Expand `RulesTest` with the 6 cases listed in point 5 above (and avoid `Unsafe` by testing `answersOnClient()` directly, keeping `PromisesTest`'s `ClientLevel` check only for the runtime guard).

---

## 5. H9: `RuleWatches` (`api-sketch-0.6.md:215-257`)

**Verdict: do not build** *(defer implementation to phase 2a with Knack as recommended, and revise the sketched API before freezing it in phase 2a)*

### Reasons

1. **Deferral decision:** Deferring H9 to phase 2a is right (see **P7**). Nothing in H8 depends on H9, and `RuleWatches` is additive behind a new `HeddleApi.watches()` method.
2. **Design defects in the sketched API (do not freeze as written):**
   - **Type name collision:** `WatchAnswer.Verdict` (`api-sketch-0.6.md:238`) duplicates `dev.acemagex.heddle.api.Verdict` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/Verdict.java`)** in the same package and omits `Verdict`'s invariant (that `passed == false` has a reason, `passed == true` has none). Wrap the existing `Verdict` (`record VerdictAnswer(Verdict verdict)` or `record ConditionAnswer(Verdict verdict)`).
   - **Memory leak — no listener removal:** `onAnswer(ResourceLocation key, Consumer<Optional<WatchAnswer>> listener)` (`api-sketch-0.6.md:230`) returns `void`. Every Knack screen or Stint HUD that opens and closes leaks its lambda forever. Return a `Subscription` / `Runnable` (or `AutoCloseable`) unregister handle.
   - **Clock contradiction & latency:** Line 244 says "evaluated ... every 20 ticks ... at most once per 10 ticks per watch". A 20-tick poll can never hit a 10-tick send cap unless there is also an event-driven trigger! And a 20-tick (1-second) delay before the first answer or after a player clicks a button in Knack feels sluggish. `watch(...)` needs immediate initial evaluation/send plus `Watch.markDirty()` (or `refresh()`) so a mod can request an early re-evaluation (bounded by the 10-tick cap).
   - **Mismatch with Qualia tooltips:** `watch(ServerPlayer, ...)` is server-initiated (`api-sketch-0.6.md:224-225`). Hovering an item in an inventory, chest, or EMI is client-only; the server does not know which stack the mouse is over unless Qualia either watches only equipped/hotbar stacks or phase 2a adds a client-requested query/watch mechanism (see **P7**).
   - **Player lifecycle unspecified:** `ServerPlayer` instances are replaced on respawn (`PlayerEvent.Clone`) and dimension transitions. Key server watches by player `UUID` (resolving live `ServerPlayer` via `server.getPlayerList().getPlayer(uuid)`) or explicitly document whether respawn cancels watches; ensure `Watch.cancel()` sends `heddle:watch_end` and removes the entry.
   - **Floating-point equality:** Specify `Double.compare(a, b) != 0` (or `doubleToLongBits`) for `WatchAnswer.Number` change detection so `-0.0` / `0.0` or `NaN` (though `BoundQuantity` clamps non-finite to `0`) behave deterministically.
3. **"Breaks" list (`api-sketch-0.6.md:254`):** Holds when built (payload version `"1"` -> `"2"`).
4. **Five later mods:** Knack (screen gate explanations) and Stint (station HUDs) both need immediate send on open, `markDirty()` on state change, and listener cleanup on screen close.
5. **Test (`api-sketch-0.6.md:256`):** The sketched test ("evaluated every 20 ticks, at most once per 10 ticks") cannot even exercise the 10-tick cap without `markDirty()`!

### Requested changes (for the paper sketch / phase 2a design)

1. Do not implement H9 in Heddle 0.6.0. Before phase 2a, revise the paper signatures to:
   ```java
   public interface RuleWatches {
       Watch watch(ServerPlayer player, ResourceLocation key, Condition rule, Supplier<RuleContext> context);
       Watch watch(ServerPlayer player, ResourceLocation key, Quantity rule, Supplier<RuleContext> context);
       Optional<WatchAnswer> answer(ResourceLocation key);
       /** Returns a handle that removes this listener when run. */
       Runnable onAnswer(ResourceLocation key, Consumer<Optional<WatchAnswer>> listener);

       interface Watch {
           void markDirty();
           void cancel();
           boolean active();
       }
   }

   public sealed interface WatchAnswer {
       record Number(double value) implements WatchAnswer { }
       record ConditionResult(Verdict verdict) implements WatchAnswer { }
   }
   ```
2. Specify initial send on `watch(...)`, player-UUID keying across respawn, and how client-driven tooltip queries (Qualia) fit (either equipped/inventory-only watches or a separate client-requested watch/query in phase 2a).

---

## 6. Section 6: `Services` and `install` (`api-sketch-0.6.md:258-269`)

**Verdict: build with changes**

### Reasons

1. **Ledger H4 / Section 5 question:** Removes the public `HeddleApi.install` hijack vector while keeping `api` free of internal references (build rule 1). Confirmed `@ApiStatus.Internal` is already on the compile classpath via JetBrains annotations (already imported as `org.jetbrains.annotations.Nullable` in `Merger.java:3`, allowed by `tools/suite.js:97`, and used in `create`, `puzzleslib`, `kubejs`, `jei`) **(read: `Merger.java:3`, `tools/suite.js:97`; run: `node tools/jar.js grep create-1.21.1 ApiStatus` matched 76 classes)**. Confirmed `tools/suite.js` Rule 1 skips non-`.class` resources like `META-INF/services/...` **(read: `.tasks/B-114/tools/suite.js:331-337`)**.
2. **Three bugs/gaps in the sketch:**
   - **Wrong `ServiceLoader.load` overload (`api-sketch-0.6.md:264`):** 1-arg `ServiceLoader.load(HeddleApi.Services.class)` uses `Thread.currentThread().getContextClassLoader()`. On `ForkJoinPool` / loot-table worker threads (H3) or Netty threads, the TCCL is often NOT NeoForge's `ModuleClassLoader`, causing `ServiceLoader` to find zero providers! Must use 2-arg **`ServiceLoader.load(HeddleApi.Services.class, HeddleApi.class.getClassLoader())`** (as Puzzles Lib does in `reference/source/puzzleslib/Common/src/main/java/fuzs/puzzleslib/api/core/v1/ServiceProviderHelper.java:19`) **(read: `ServiceProviderHelper.java:19`)**.
   - **Missing no-arg provider wiring:** `ServiceLoader` requires a `public` provider class with a `public` no-arg constructor. Today `Heddle.Services` is a `private final` non-static inner class of `Heddle` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:158`)**, instantiated only after NeoForge constructs `@Mod Heddle(IEventBus, ModContainer)`. The sketch never says how the `ServiceLoader` provider reaches the `@Mod`-constructed `Heddle` instance (or what happens if called before `Heddle`'s constructor runs, or inside plain JUnit tests where `META-INF/services/` is on the test classpath!).
   - **Unverified JPMS `$` inner-interface name in `META-INF/services/`:** None of the installed NeoForge 1.21.1 mods checked (`puzzleslib`, `balm`, `bookshelf`, `corgilib`) put a `$` nested interface in `META-INF/services/` **(read: `balm/neoforge/.../META-INF/services/net.blay09.mods.balm.api.BalmRuntimeFactory`, `bookshelf/.../Services.java:30`, `corgilib/.../ModPlatform.java:49`)**. Verify on real NeoForge 21.1 client + dedicated server (see **P6**); if JPMS rejects `$`, extract top-level `@ApiStatus.Internal public interface HeddleServices`.
3. **"Breaks" list (`api-sketch-0.6.md:268`):** Holds (`HeddleApi.install` had only `Heddle` as caller; `git grep HeddleApi.install suite` confirms).
4. **Five later mods:** Improves safety — no third-party mod can hijack `HeddleApi`, and `@ApiStatus.Internal` gives IDE warnings on `Services`.
5. **Test (`api-sketch-0.6.md:268`):** Plain test checking a lookup helper with 0, 1, and 2 providers is good, plus a headless server smoke run (`tools/suite.js server --bare`) to actually exercise NeoForge's `ModuleClassLoader` on `META-INF/services/...`.

### Requested changes

1. Use the 2-arg `ServiceLoader.load` with `HeddleApi.class.getClassLoader()`, cache once in a thread-safe lazy holder, and accept a package-private test hook `loadServices(ClassLoader)` so plain tests can test 0 / 1 / 2 providers cleanly:
   ```java
   @ApiStatus.Internal
   public interface Services { ... }
   ```
   Inside `HeddleApi`:
   ```java
   static Services load(final ClassLoader loader) {
       final List<ServiceLoader.Provider<Services>> found = ServiceLoader.load(Services.class, loader).stream().toList();
       if (found.isEmpty()) throw new IllegalStateException("Heddle: no HeddleApi.Services provider found");
       if (found.size() > 1) throw new IllegalStateException("Heddle: multiple HeddleApi.Services providers: " + found.stream().map(p -> p.type().getName()).toList());
       return found.get(0).get();
   }
   ```
2. Add `public static final class ServiceProvider implements HeddleApi.Services` (public no-arg constructor) in `dev.acemagex.heddle` delegating to `Heddle`'s volatile `active` services instance, throwing a clear `IllegalStateException("Heddle is not loaded yet")` if called before `Heddle`'s constructor runs.
3. Verify `META-INF/services/dev.acemagex.heddle.api.HeddleApi$Services` loads on both a real NeoForge 21.1 dedicated server (`tools/suite.js server --bare`) and client; if JPMS mishandles `$`, promote `Services` to a top-level `@ApiStatus.Internal public interface HeddleServices` in `dev.acemagex.heddle.api`.

---

# Part 2: Qualia 0.9.0 Sketch (`.tasks/B-114/suite/qualia/docs/api-sketch-0.9.md`)

## 1. H1: Qualia's merger and remainder (`api-sketch-0.9.md:9-30`)

**Verdict: build with changes**

### Reasons

1. **Ledger H1 and A1/A3:**
   - Rounds once over all portions and reads `ctx.side()` instead of `threadSet()` **(read: `api-sketch-0.9.md:13-14`, `Qualia.java:244`)** — fixes F19 and order-dependence.
   - **Catastrophic `BigInteger` denominator blowup (`api-sketch-0.9.md:18, 21`):** Storing exact lowest-terms `n / d` as unbounded decimal text causes `d` to grow exponentially under repeated pours or gas diffusion (`d` doubles on every pairwise equalization -> $2^{10000}$ = 3,000+ digits in 8 minutes at 20 TPS, 21,000+ digits in an hour), stalling `BigInteger.gcd` on the server tick thread and bloating block-entity / chunk NBT past packet limits.
   - **Two-holder remainder bug (`api-sketch-0.9.md:21, 29`):** Line 21 reads a remainder ONLY for portion 0 ("the first portion ... is read from its remainder"). Yet line 29's own 64-cell test equalizes cells pairwise with their remainders! Under the single-remainder rule, every pairwise merge `(cellA, cellB)` drops `cellB`'s remainder, so `77.5 + 62.5` becomes `77.5 + 62 = 69.75`, then `69.75 + 69.75` becomes `69.75 + 69 = 69.375` -> steady downward drift below 69! Every `MergePortion<QualiaValues>` must carry its own `Optional<Tag> remainder` (matching Part 1 H1).
   - **Two `Values.merge` short-circuit bugs (`suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:101-103, 117-120`):**
     1. `keys` only unions `a.map().keySet()` and `b.map().keySet()` **(read: `Values.java:101-103`)**. When a holder is at default (`values == null`) with a remainder (`0.4`), `keys` misses that quale completely unless remainder keys are unioned too.
     2. `if (va == vb)` skips combining **(read: `Values.java:117-120`)**. When pouring `1000 mB` at `70` (exact) into `1000 mB` at `70` (remainder `70.9`), `va == vb == 70`, so skipping combine fails to dilute `70.9` to `70.45`!
   - **Unstated edge cases:**
     - Drop a quale's remainder entry when exact (`n == shown * d`) so an exact integer carries no stale/unnecessary tag; return `null` remainder tag when the `qualia` map is empty.
     - Corrupt or future-version remainder tags (`format != 1`, bad string, `d <= 0`, non-`weighted` or undeclared quale): must be ignored (log once) rather than throwing and refusing the merge forever.
     - `totalAmount == 0`: match `Combines.java:53-56` (unweighted mean of the portions' exact fractions) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/api/Combines.java:53-56`)**.
     - Custom shapes using `Combines.WEIGHTED`: document that Qualia's remainder math computes the arithmetic weighted mean of stored integers and lands it via `shape.land(...)` (matching `Combines.weighted`), and runs only when `quale.combine()` is `Combines.WEIGHTED` (no `min_share`).
2. **Signature accuracy:** No new public Qualia API signatures; overrides Heddle 0.6's `Merger.merge(MergeContext, List<MergePortion<QualiaValues>>)`.
3. **"Breaks" list (`api-sketch-0.9.md:27`):** Holds. Remainder tag is saved only by future holders, never on stacks.
4. **Five later mods:** Hand and Hearth vessels and Effluvia gas cells work cleanly once per-portion remainders and bounded denominators are in place; Create tanks likewise.
5. **Test (`api-sketch-0.9.md:29`):** The 64-cell test **actually catches** the single-remainder flaw if implemented faithfully (if only portion 0 passes a remainder, the 64-cell test will drift downward; passing each cell's own remainder makes it converge to 69/70!). Add tests for: (a) equal shown values (`70` with rem `70.9` + `70` exact -> rem `70.45`), (b) default-value holder carrying remainder (`0.4` + `0.4` -> `0.4`), (c) stale remainder (`shown != stored`) ignored, (d) corrupt/`format: 2` remainder tag ignored without refusing, (e) 10,000 repeated pours/diffusions keeping denominator `<= MAX_DENOM` and tag size bounded.

### Requested changes

1. Read per-portion remainders from every `MergePortion<QualiaValues>` in `Values.merge(List<MergePortion<QualiaValues>>, Function<ResourceLocation, Optional<Quale>>)`.
2. Bound fraction denominators to `MAX_DENOM = 1_000_000_000L` ($10^9$): compute the exact weighted sum in `BigInteger`, reduce by `gcd`, and if `d > MAX_DENOM`, quantize `n = floor_or_round(n * MAX_DENOM / d)` over `d = MAX_DENOM` and reduce again. Store `n` and `d` as `long` (`LongTag`, exact for common rationals, O(1) NBT and CPU, $< 5 \times 10^{-10}$ max error per quantized step):
   ```
   {format: 1, qualia: {"mypack:purity": {n: 250L, d: 3L, shown: 83}}}
   ```
3. Union all portions' remainder keys into `keys`, never take the `allEqual` shortcut for a `weighted` quale when any portion carries a valid remainder, drop exact-integer remainder entries (`n == shown * d`), and silently ignore (logging once) corrupt, non-`format: 1`, undeclared, or non-`weighted` remainder entries.
4. Add the 5 edge-case tests above to `ValuesTest`.

---

## 2. H6: `breed` and `spawned` leave the caller's builder alone (`api-sketch-0.9.md:31-52`)

**Verdict: build with changes**

### Reasons

1. **Ledger H6:** Ledger H6 asks that `breed` and `spawned` stop mutating the caller's `RuleContext.Builder` **(read: `ledger.md:35`)**. Taking `RuleContext` achieves that.
2. **CRITICAL COMPILE ERROR (ambiguous overload on `null`):**
   - `api-sketch-0.9.md:36-44` keeps `@Deprecated breed(..., @Nullable RuleContext.Builder base)` alongside `breed(..., @Nullable RuleContext base)` (same for `spawned`).
   - `QualiaApi.java:191, 207` explicitly documents passing `null` for `base` **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:191, 207`)**.
   - In Java, calling `QualiaApi.breed(level, a, b, child, player, null)` or `QualiaApi.spawned(level, e, "natural", null, null)` with BOTH overloads present **FAILS TO COMPILE** (`reference to breed is ambiguous`)!
   - Confirmed via `git grep`: zero external callers of `QualiaApi.breed` or `QualiaApi.spawned` exist anywhere in the repo **(run: `git grep breed suite minecraft/kubejs` and `git grep spawned suite minecraft/kubejs` — only `QualiaApi`, `QualiaCore`, `QualiaCommands`, `QualiaScript`, `Life`)**. Since Qualia is pre-1.0 (`0.9.0`), drop the `RuleContext.Builder` overload cleanly instead of introducing an ambiguous deprecation!
3. **False statement about `QualiaScript` (`api-sketch-0.9.md:47`):**
   - Line 47 claims "The script binding (`Qualia.breed`, `Qualia.spawned`) takes a context, as Heddle's binding builds one."
   - False: `QualiaScript.java:225-261` takes `(parentA, parentB, child, Map<String, Object> options)` with keys `player`/`seed`/`type` and constructs a `RuleContext.Builder` internally **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/compat/kubejs/QualiaScript.java:225-261`)**.
4. **Level consistency check missing:**
   - If a caller passes a `RuleContext base` whose `base.level()` is client-side or a different dimension than `ServerLevel level`, `base.toBuilder()` inherits `base.level()`, silently ignoring `ServerLevel level` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/RuleContext.java:200-201`)**. Reject `base.level() != level` (or `base.level().isClientSide()`).
5. **"Breaks" list (`api-sketch-0.9.md:49`):** Wrong as sketched — keeping both overloads breaks every `null` caller at compile time immediately! Dropping `RuleContext.Builder` directly in `0.9.0` breaks only any caller passing a `RuleContext.Builder` (none exist today) and keeps `null` callers compiling (and adding 5-arg / 4-arg convenience overloads without `base` makes the common case cleaner).
6. **Five later mods:** Hand and Hearth / Haft and Helm / Knack custom breeding or summoning calls:
   ```java
   RuleContext base = RuleContext.of(level).seed(seed).build();
   QualiaApi.breed(level, parentA, parentB, child, player, base);
   // or with no base:
   QualiaApi.breed(level, parentA, parentB, child, player, null);
   ```
7. **BROKEN TEST (`api-sketch-0.9.md:51`):**
   - Line 51 claims: "a builder with a seed is passed to `QualiaApi.breed` and to `spawned`; afterwards `build()` on it has no position, no entity and no subjects ... and **a second call with the same builder gives the same draws as the first**."
   - **False!** `RuleContext.Builder.seed(long)` creates ONE `XoroshiroRandomSource` instance **(read: `RuleContext.java:371-373`)**, and BOTH `build()` and `toBuilder()` share that exact `RandomSource` **(read: `RuleContext.java:147, 215, 383`, and even `api-sketch-0.9.md:37`)**! So calling `breed` twice with the same builder/context advances the shared RNG and produces **different** draws! (The test would fail on a correct implementation!)
   - Also `h8_qualia_entities.js` is KubeJS JavaScript; calling Java `QualiaApi.breed` directly works via `Java.loadClass`, whereas `Qualia.breed` does not accept a `RuleContext` or `Builder`.

### Requested changes

1. Replace the `RuleContext.Builder` overloads cleanly in `0.9.0` (do NOT keep both overloads, or `null` calls fail to compile):
   ```java
   public static int breed(ServerLevel level, Entity parentA, Entity parentB, Entity child,
           @Nullable Player player, @Nullable RuleContext base);
   public static int spawned(ServerLevel level, Entity entity, String spawnType,
           @Nullable Player player, @Nullable RuleContext base);
   ```
   (And update `QualiaApi.Services.breed` / `spawned` to take `@Nullable RuleContext base`.) Validate that if `base != null && base.level() != level`, throw `IllegalArgumentException`.
2. Update `QualiaScript.java` to call `base.build()` when forwarding to `core.breed` / `core.spawned` (keep its JS options-map API intact; fix line 47 of the sketch).
3. Fix the H8 test row: build `RuleContext` from a `RuleContext.Builder` (or pass `RuleContext`), verify `base` still has no position/entity/actor/subjects after `breed` and `spawned`, and verify repeatability using two fresh contexts created with the same `seed(long)` (not reusing one shared `RandomSource`).

---

## 3. H7: `Shape` lists and sums up its own values (`api-sketch-0.9.md:53-82`)

**Verdict: build with changes**

### Reasons

1. **Ledger H7:** Ledger H7 asks for `Shape` default methods to list or summarize written values so no caller casts to `LabelsShape` or assumes a bit set **(read: `ledger.md:36`)**.
2. **CRITICAL BUG in `ItemPropertyValues` replacement (`api-sketch-0.9.md:75`):**
   - Line 75 states: "`ItemPropertyValues` takes a labels shape's labels from `namedValues()` and no longer casts. A label's item property is still named by the label (`display` gives the text)."
   - **Two bugs:**
     1. **`display(q.id(), stored)` returns TRANSLATED LOCALIZED text** (e.g., `"Silver Coat"` with spaces/uppercase, changing with client language), NOT the data label ID (`"silver"`) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/shape/LabelsShape.java:205`, `ItemPropertyValues.java:44-47, 64`)**! Passing `display(...).getString()` breaks `ResourceLocation.tryBuild`, breaks `q.shape().test("has", new JsonPrimitive(label))` **(read: `ItemPropertyValues.java:64`)**, and breaks resource-pack model overrides on every non-English locale!
     2. **Both `LevelsShape` AND `LabelsShape` override `namedValues()`** (`api-sketch-0.9.md:75`). If `ItemPropertyValues.properties` registers `<quale>/<name>` for every `namedValues()` entry without checking whether the shape actually supports `"has"`, it registers bogus `m:grade/rough`, `m:grade/fair`, `m:grade/clean` properties for every `levels` quale (breaking `ItemPropertyTest.java:33` and returning `NONE` at runtime because `LevelsShape` has no `"has"` test)!
     3. Returning bare `List<Integer>` from `namedValues()` cannot give `ItemPropertyValues` or Create's filter the data key without calling `written(stored)` — and for `LabelsShape`, `written(1 << i)` returns a `JsonArray` `["silver"]`, not a plain string, still leaking `LabelsShape`'s private representation.
3. **Rule 1 / styling mismatch on `Shape.summary(ResourceLocation quale)`:**
   - `Lines.shapeSummary` applies internal `LineStyle.PLAIN` (`ChatFormatting.GRAY`) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/display/Lines.java:143, 145`)**. `Shape` lives in `dev.acemagex.qualia.api` and cannot reference `LineStyle` (build rule 1). `Shape.summary` must return an unstyled `Component`, and `Lines.shapeSummary(q)` must wrap it in `LineStyle.PLAIN` (note: also watch `LinesTest.java:158-165`!).
   - Subtle behavior change for large `LevelsShape` (>8 steps): 0.8.2 `Lines.shapeSummary` (`Lines.java:140-143`) falls back to `"from s1 to s10"` when `max - min >= 8`; the sketch (`api-sketch-0.9.md:67-68`) lists ALL `namedValues()` unconditionally even for 20 steps. Cap or document explicitly (for `LabelsShape` listing all labels is expected; for ordered `LevelsShape` >8 steps, confirm whether full list or range is wanted).
4. **"Breaks" list (`api-sketch-0.9.md:79`):** Holds (default methods on `Shape`).
5. **Five later mods and Create compat:**
   - **Create compatibility (Qualia attribute filter UI):**
     ```java
     // Filter picker offering discrete choices (levels steps or labels):
     List<Shape.NamedValue> choices = quale.shape().namedValues();
     // Each choice has a stable data key (nv.name()) to store in the filter and nv.stored() for display(q.id(), nv.stored())!
     ```
     *Where the sketch bends:* Returning `List<Integer>` forces Create's filter to call `written(stored)` and special-case `JsonArray` vs `JsonPrimitive` to build a `Demand`. Returning `List<NamedValue>` with `String name` (the data key) and `int stored` serves Create's filter, EMI, and `ItemPropertyValues` with zero casts and zero JSON unwrapping!
6. **Test (`api-sketch-0.9.md:81`):** `LinesTest` + `ShapesTest` are good, AND `ItemPropertyTest` must explicitly test: (a) a `LabelsShape` whose label has a translated display name (e.g., `"Silver Coat"`) still registers property `m:coat/silver` (data key, NOT `"Silver Coat"`); (b) a `LevelsShape` registers ONLY `m:grade`, NOT `m:grade/rough`; (c) a custom non-`LabelsShape` test shape with `namedValues()` + `"has"` test registers properties without any `LabelsShape` cast!

### Requested changes

1. Change `namedValues()` to carry both the untranslated data name and the stored integer, and return an unstyled `Component` from `summary`:
   ```java
   public interface Shape {
       /** One discrete named value of a shape: its untranslated data name (for properties, tests, filters) and stored integer. Since 0.9.0. */
       record NamedValue(String name, int stored) {
           public NamedValue { Objects.requireNonNull(name, "name"); }
       }

       /** Since 0.9.0: discrete named values in order (levels steps, labels); empty for continuous ranges. */
       default List<NamedValue> namedValues() { return List.of(); }

       /** Since 0.9.0: unstyled summary of the shape's values for an info page; callers apply display styling. */
       default Component summary(ResourceLocation quale) { ... }
   }
   ```
2. Update `ItemPropertyValues.properties` (`ItemPropertyValues.java:43-49`) to check `q.shape().tests().contains("has")` (no `instanceof LabelsShape` cast!) and iterate `q.shape().namedValues()`, using `nv.name()` (never `display(...)`) as the property path suffix and `"has"` test argument.
3. Wrap `q.shape().summary(q.id())` in `LineStyle.PLAIN` inside `Lines.shapeSummary(q)` (preserving `Lines.shapeSummary`'s grey styling).
4. Add the 3 `ItemPropertyTest` assertions above.

---

## 4. H2: Qualia's reserved names (`api-sketch-0.9.md:83-100`)

**Verdict: build with changes**

### Reasons

1. **Ledger H2:** Ledger H2 says "`Shape.RESERVED` and `Demand.NOT_TESTS` take it (with `subject` and `stored`)" **(read: `ledger.md:31`)**.
2. **DIRECT CONTRADICTION between spec and test (`api-sketch-0.9.md:85, 99` vs `Demand.java:60`):**
   - Line 85 states: "`Demand`'s **refused** keys are built from Heddle 0.6's `RuleReader.reserved(key)` plus Qualia's own names."
   - Line 99's test states: "a requirement `{"quale": ..., "heddle_note": 1, "at_least": 50}` **reads**."
   - In `Demand.java:60`, every key in `NOT_TESTS` is **REFUSED** (`"\"" + key + "\" is not a test"`) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/recipe/Demand.java:60`)**, and `Demand` is a recipe ingredient JSON (never parsed by Heddle's `RuleReader`, so `heddle_note` is never stripped!). Line 99's test contradicts line 85, `Demand.java:60`, and ledger H2. `Demand.read` must **refuse** `heddle_note` and `subject`, and the test must assert refusal!
3. **Missed call site in `QualeReader.java:123, 126`:**
   - `QualeReader` currently checks `Shape.RESERVED.contains(name)` **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/quale/QualeReader.java:123, 126`)**. Because `Shape.RESERVED` is a finite `Set<String>`, it CANNOT contain the infinite `heddle_*` prefix! `QualeReader` MUST switch to `Shape.reserved(name)` (and `Shape.reserved` must null-guard `name != null`).
4. **Test bypass trap in `RuleReadTest.java:34`:**
   - `RuleReadTest.java:34` calls `QualeIs.type(core()).parse(TestQualia.json(json), null)` directly — bypassing Heddle's `Reader` **(read: `suite/qualia/src/test/java/dev/acemagex/qualia/rule/RuleReadTest.java:34`)**!
   - If `QualeIs.java:61` checks only `OWN` (`type`, `reason`, `quale`, `carrier`) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeIs.java:29, 61`)**, `RuleReadTest` will FAIL on `heddle_note`. If `QualeIs` skips `RuleReader.reserved(key)`, `RuleReadTest` passes even if Heddle's `Reader` forgot to strip `heddle_*`!
   - Fix both: make `QualeIs` skip `RuleReader.reserved(key)` (defensive against direct calls), AND verify stripping in Heddle's `ReservedKeysTest` (spy type through `Reader`) plus a `RuleReadTest` case going through `Reader` (or testing `QualeIs` directly AND Heddle's `Reader` separately).
5. **"Breaks" list (`api-sketch-0.9.md:97`):** Add that any recipe JSON requirement using `subject` or `heddle_*` as a test key is now refused by `Demand.read` (none in pack).
6. **Five later mods:** Any mod registering a custom `ShapeType` via `RegisterShapesEvent` gets clear load-time refusal if a test/write collides with `Shape.reserved(name)`.

### Requested changes

1. Null-guard `Shape.reserved` and include `"subject"` in `Shape.RESERVED` (built from `RuleReader.RESERVED` + Qualia's keys):
   ```java
   public interface Shape {
       Set<String> RESERVED = Stream.concat(
               RuleReader.RESERVED.stream(),
               Stream.of("quale", "carrier", "mode", "value", "score", "outputs", "stored")
       ).collect(Collectors.toUnmodifiableSet());

       static boolean reserved(@Nullable String name) {
           return name != null && (RuleReader.reserved(name) || RESERVED.contains(name));
       }
   }
   ```
2. Switch `QualeReader.java:123, 126` from `Shape.RESERVED.contains(name)` to `Shape.reserved(name)`.
3. Switch `Demand.java:27, 60` to check `RuleReader.reserved(key) || NOT_TESTS.contains(key)` (refusing `subject` and `heddle_*`).
4. Switch `QualeIs.java:29, 61` to skip `RuleReader.reserved(key) || OWN.contains(key)`.
5. Fix the `api-sketch-0.9.md:99` tests: `RecipeDemandTest` asserts `Demand.read` **refuses** `{"quale": "p:purity", "heddle_note": 1, "at_least": 50}` and `"subject": "x"`; `QualeReaderTest` asserts a shape offering test/write `"subject"` or `"heddle_x"` is refused; `RuleReadTest` asserts `qualia:quale_is` with `"heddle_note": "x"` reads with `at_least` as its one test.

---

## 5. H8: Qualia's types, tooltip, and `/qualia effect check` (`api-sketch-0.9.md:101-110`)

**Verdict: build with changes**

### Reasons

1. **Author's answer A2:** `qualia:quale_is` and `qualia:quale` declaring `answersOnClient() == true` is verified safe **(read: `QualeIs.java:89-104`, `QualeQuantity.java`, `Qualia.java:92-93, 108-109` — both read synced `Definitions`, synced `DataComponentType` `VALUES`, and synced `ENTITY_VALUES` attachment)**. The three `SetQuale` outcomes keep `false`.
2. **Signature and command inaccuracies:**
   - **Wrong command (`api-sketch-0.9.md:105`):** Line 105 says "`/qualia effect check` says, for each item file, whether its formula answers on a client." In `QualiaCommands.java:449-462`, `/qualia effect check <name> <json>` checks **one** JSON string via `EffectLoader.check` **(read: `QualiaCommands.java:449-462`, `EffectLoader.java:56-61`)**; `/qualia effect list` (`QualiaCommands.java:431-442`) lists loaded files! Both run on the **server**, where no `ClientLevel` exists, so both require `Quantity.answersOnClient()` (from Part 1 H8).
   - **`Effects.onItemModifiers` log-once leak & reload behavior (`api-sketch-0.9.md:104`, `Effects.java:498-540`):** The per-file "logged once" set must be cleared on `effectChannel` client update and `clearClient()` (logout) so a `/reload` re-warns if a file is still server-only.
   - **`Effects.onItemModifiers` cross-dimension mismatch (`Effects.java:519-525`):** On the server, `onItemModifiers` builds `RuleContext.of(s.overworld())`; on the client, it builds `RuleContext.of(clientLevel)` (the player's current dimension) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:519-525`)**. If `time_of_day` or `moon_phase` declare `answersOnClient() == true`, a player standing in the Nether or End sees fixed-time tooltip numbers that disagree with the Overworld-evaluated server modifiers!
3. **"Breaks" list (`api-sketch-0.9.md:107`):** Holds.
4. **Five later mods:** Knack/Haft and Helm/Hand and Hearth item effect files using `qualia:quale` or pure math show exact tooltip bonuses on dedicated servers; formulas using `chance`, `predicate`, or script types cleanly omit the tooltip bonus until H9 rather than displaying `0`.
5. **Test gap (`api-sketch-0.9.md:109`):** `EffectReaderTest.java:46` currently passes a dummy parser returning `SEVEN`, NOT Heddle's `Reader` **(read: `suite/qualia/src/test/java/dev/acemagex/qualia/effect/EffectReaderTest.java:46`)**! To test `{"type": "sum", "terms": [{"type": "qualia:quale", ...}, 2]}` vs `chance`, `EffectReaderTest` needs a real Heddle `RuleReader` (with Heddle built-ins + `qualia:quale` registered), and `Quantity.answersOnClient()` avoids forging a `ClientLevel`.

### Requested changes

1. In `QualeIs.type(core)` and `QualeQuantity.type(core)`, return anonymous/named `ConditionType` / `QuantityType` instances overriding `answersOnClient() { return true; }`.
2. In `Effects.onItemModifiers` (`Effects.java:517-528`), check `if (clientSide && !a.number().get().answersOnClient())` before evaluating, skip adding the modifier, and log once per file in a set cleared by `onClientUpdate()` and `clearClient()`.
3. Report client-answerability in BOTH `/qualia effect check <name> <json>` (for the checked item file's `number` entries) and `/qualia effect list` (for each loaded item file with a `number` formula), using `Quantity.answersOnClient()`.
4. Specify how `EffectReaderTest` builds its `RuleReader` (either a package/test helper or Heddle test fixture) and assert `answersOnClient()` directly for `sum([qualia:quale, 2]) == true`, `sum([qualia:quale, chance]) == false`, and `loot_number == false`.

---

## 6. H5: Qualia's views follow the channel (`api-sketch-0.9.md:111-116`)

**Verdict: build with changes**

### Reasons

1. **Ledger H5:** Moves `Definitions`, `Effects`, and `ClientCarry` cleanup onto Heddle's `SyncChannel.onClientCleared`, leaving `ViewerReport.hook` and look caches in `ClientLook.loggedOut()` **(read: `ClientLook.java:174-194`)**.
2. **Wiring accuracy:** `Definitions`, `Effects`, and `ClientCarry` are constructed in `Qualia`'s constructor (`Qualia.java:151-170`) **before** `registerHeddle` creates `channel`, `effectChannel`, and `carryChannel` (`Qualia.java:249-258`) **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:151-170, 249-258`)**. Therefore the three `onClientCleared` registrations belong in `Qualia.registerHeddle` (just like `effectChannel.onClientUpdate` at `Qualia.java:254`).
3. **"Breaks" list (`api-sketch-0.9.md:115`):** Holds.
4. **Five later mods:** Good reference pattern for every later suite mod's client views.
5. **BROKEN TEST PLAN (`api-sketch-0.9.md:115`):**
   - Line 115 says: "`DefinitionsTest`: a stand-in channel's cleared listener empties the view (0.8.2's test, driven through the listener instead of the call)."
   - **Two problems:** (a) Heddle's `api/package-info.java:18-19` explicitly forbids mods from implementing `SyncChannel`, "not even as a test double" **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/package-info.java:18-19`)**; (b) `Definitions` does not even take a `SyncChannel`—it takes `Supplier<Optional<DefinitionsValue>>` **(read: `DefinitionsTest.java:40`, `Qualia.java:151-154`)**!

### Requested changes

1. In `Qualia.registerHeddle` (`Qualia.java:249-258`), subscribe `channel.onClientCleared(core.definitions()::clearClient)`, `effectChannel.onClientCleared(effects::clearClient)`, and `carryChannel.onClientCleared(clientCarry::clearClient)`. Remove lines 191–193 from `ClientLook.loggedOut()`.
2. Do NOT write a fake `SyncChannel` in `DefinitionsTest`. Keep `DefinitionsTest.leavingAWorldDropsTheClientsSet()` (`DefinitionsTest.java:59-67`) and add corresponding plain tests for `Effects.clearClient()` (verifying client item files and the H8 warned-file set are emptied) and `ClientCarry.clearClient()`.

---

## 7. Section 7: `QualiaApi.Services`, `install`, and `Quale` constructors (`api-sketch-0.9.md:117-122`)

**Verdict: build with changes**

### Reasons

1. **Same `ServiceLoader` gaps as Heddle Section 6:** Must pass `QualiaApi.class.getClassLoader()`, must define a public no-arg forwarding provider in `dev.acemagex.qualia` delegating to `Qualia.core()` (since `QualiaCore` has no no-arg constructor, **read: `Qualia.java:158`**), and must verify JPMS `$` handling on NeoForge 21.1.
2. **Java visibility contradiction on `Quale` constructors (`api-sketch-0.9.md:119`):**
   - Line 119 says: "`Quale`'s three public constructors: they stay public (the loader needs them), gain `@ApiStatus.Internal`, and no fourth is added: a new field goes through an internal factory instead."
   - `Quale` is in `dev.acemagex.qualia.api` **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/api/Quale.java:1`)**, while `QualeReader` is in `dev.acemagex.qualia.quale` **(read: `QualeReader.java:1`)**. Because they are in different packages and `api` cannot reference internal packages (build rule 1), an internal factory outside `api` CANNOT call a non-public constructor of `Quale`! Any factory creating a `Quale` with a new field must still be `public` (and `@ApiStatus.Internal`) inside `dev.acemagex.qualia.api.Quale` (for example, an `@ApiStatus.Internal` builder or `Quale.create(...)`).
3. **"Breaks" list (`api-sketch-0.9.md:121`):** Holds (`QualiaApi.install` has only `Qualia.java:165` as caller).
4. **Five later mods:** Safe; `@ApiStatus.Internal` flags misuse of `Services` and `Quale` constructors in IDEs.
5. **Test (`api-sketch-0.9.md:121`):** Same as Heddle Section 6 — test 0/1/2 providers via a package-private `load(ClassLoader)` helper plus a headless server smoke run verifying `ServiceLoader` finds `Qualia`'s provider under NeoForge 21.1.

### Requested changes

1. Apply the same 2-arg `ServiceLoader.load(QualiaApi.Services.class, QualiaApi.class.getClassLoader())`, public no-arg `ServiceProvider` forwarding class, and JPMS `$` verification as Heddle Section 6.
2. Mark `QualiaApi.Services` and `Quale`'s three constructors `@ApiStatus.Internal`, and clarify line 119: future fields will go through a single `@ApiStatus.Internal` factory/builder on `dev.acemagex.qualia.api.Quale` (since Java package visibility prevents an out-of-package factory from calling a private/package-private constructor).

---

# Part 3: Answers to P1–P8

### P1, amounts
In the current code on `task/B-114`, amounts are **already `long`** in both `Merger` and `Mergers`:
- `Merger.merge(@Nullable T a, long amountA, @Nullable T b, long amountB)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java:24`)**
- `Mergers.merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB)` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/api/Mergers.java:31`)**
- Qualia's `Portion(int value, long amount)` and `Values.merge(..., long amountA, ..., long amountB, ...)` are also already `long` **(read: `suite/qualia/src/main/java/dev/acemagex/qualia/api/Portion.java:6`, `Values.java:99`)**.

So the sketch does **not** silently change `int` to `long`; keeping `long` in `MergePortion` and `PatchPortion` is consistent and right (handles multi-bucket tanks and large gas volumes without 32-bit overflow).

### P2, the remainder when the contents change behind the merger's back
Checking only `remainder.shown == portion0.stored` misses **four** concrete cases:
1. **Direct write landing on the same `shown` value:** Something calls `QualiaApi.set(fluid, purity, 70)` on a vessel holding `70` (with remainder `70.9`). `shown == 70 == stored`, so the stale `70.9` survives. (Only the holder owns its remainder map; holders must clear their remainder map whenever their contents are replaced outside `Mergers.merge`.)
2. **Holder drained and refilled with the same `shown` value without clearing its map:** If a vessel empties and forgets to clear its remainders map, then receives a fresh `70` stack, `shown == 70` resurrects the dead `70.9` remainder. The holder contract ("when the holder empties, it drops the map") must be strict.
3. **NeoForge/Create `IFluidHandler.fill` taking an `isSameFluidSameComponents -> grow()` shortcut:** If a holder holding `1000 mB` at `70` (remainder `70.9`) accepts `1000 mB` at `70` (no remainder) by calling `stored.grow(1000)` instead of `Mergers.merge`, the remainder stays `70.9` for `2000 mB` instead of diluting to `70.45` — effectively conjuring purity from nothing! The same bug occurs inside `MergersImpl.java:80` and `Values.java:117` if equal component values skip calling the merger! **Rule for holders:** whenever `remainders` is non-empty, EVERY fill MUST go through `Mergers.merge`, never `grow()`.
4. **Two holders merged into one (each with a remainder):** Hand and Hearth pouring Vessel A into Vessel B, or Effluvia equalizing two gas cells. **"The first portion is the holder's own" is NOT enough** — dropping portion 1's remainder breaks commutativity and makes Qualia's own 64-cell test drift downward (e.g., `77.5 + 62.5` drops `.5` on the second cell to `69.75`, then `69.75 + 69.75` drops `.75` to `69.375`, decaying steadily below `69`). Every portion must carry its own `Optional<Tag> remainder` (and `PatchPortion` its own `Map<DataComponentType<?>, Tag>`).

*(Note on a stack split from a holder and poured into another holder: by A1, the stack taken out carries only the rounded value and no remainder. Pouring it into another holder passes an empty remainder on that portion; as long as `MergersImpl` and `Values` do not skip equal values when the receiving holder has a remainder, the receiving holder's exact mean updates accurately.)*

### P3, the types declared to answer on a client
Audit of every type listed as "yes" in `api-sketch-0.6.md:203-204`:

| Type(s) | Verdict | Evidence |
|---|---|---|
| `all`, `any`, `not`, `compare`, quantity `if`, `constant`/bare number, `sum`, `product`, `clamp`, `curve`, `min`, `max`, `difference`, `quotient`, `round` | **Safe YES** | Pure combinators/math over context & nested rules **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Builtins.java`)**. |
| Outcome `if` (`ifThen`) | **NO** | `api-sketch-0.6.md:203` contradicts itself ("`if` (both kinds)" vs "every outcome" No). Outcomes never run on a client **(read: `Builtins.java:52, 59`, `BoundRules.java:122`)**. |
| `score` | **Safe YES** | Reads only `ctx.score().orElse(fallback)` (the caller-supplied 0..1 double on `RuleContext`), NOT Minecraft's `Scoreboard` **(read: `Builtins.java:428-433`)**. |
| `fluid_is` | **Safe YES** | Reads `ctx.fluid()`'s fluid registry key, fluid tags (synced via `ClientboundUpdateTagsPacket`), and `stack.getAmount()` **(read: `WorldRules.java:112-161`)**. |
| `qualia:quale`, `qualia:quale_is` | **Safe YES** | Read client-synced `Definitions`, synced `DataComponentType` `VALUES`, and synced `ENTITY_VALUES` attachment **(read: `QualeIs.java:89-104`, `QualeQuantity.java`, `Qualia.java:92-93, 108-109`)**. |
| `light` | **UNSAFE / MARK NO** | Default `kind: "combined"` calls `level.getMaxLocalRawBrightness(p)` **(read: `WorldRules.java:79`)**, which subtracts `Level.skyDarken`. **(Inferred — exact check for Fable in NeoForge 21.1.265 sources jar: inspect `ClientLevel.tick()`, `ServerLevel.tick()`, `Level.updateSkyBrightness()`, and `Level.getMaxLocalRawBrightness(BlockPos)`)**: `ServerLevel.tick()` calls `updateSkyBrightness()` every tick, while `ClientLevel` does not, leaving `skyDarken == 0` permanently on the client — so `light` (combined) returns **15 outdoors at midnight and during thunderstorms** on a client while the server returns **4**! Even for `sky`/`block`, client light updates lag chunk packets slightly. Under A2's fail-closed default, mark `light` **No** (server-only) unless Fable proves `ClientLevel` updates `skyDarken` identically or `WorldRules.light` computes sky darkening from `getTimeOfDay`/`getRainLevel`/`getThunderLevel` on both sides. |
| `time_of_day`, `moon_phase` | **CAUTION / BORDERLINE** | Call `ctx.level().getDayTime()` and `ctx.level().getMoonPhase()` **(read: `WorldRules.java:43-46`)**. Two hazards: (1) Installed mod `BetterDays` actively rewrites `ClientLevel.setDayTime(...)` every render frame to interpolate between 20-tick server packets **(read: `reference/source/betterdays/Common/src/main/java/betterdays/client/TimeInterpolator.java:152-221`; confirmed installed in `reference/modlist.csv`)**, so `time_of_day` can differ slightly mid-second (and at day rollover, `moon_phase` can lag by <1 s); (2) `Effects.onItemModifiers` passes `s.overworld()` on the server vs the player's current `clientLevel` on the client **(read: `Effects.java:521-524`)**, so in the Nether or End (fixed time) a tooltip using `time_of_day` or `moon_phase` disagrees completely with the server! **(Inferred — exact check for Fable in NeoForge 21.1.265 sources jar: check `ClientLevel.setDayTime(long)` for negative-time `doDaylightCycle=false` sentinel handling, and `ClientLevel.getMoonPhase()` in Nether/End.)** Either fix `Effects.java:521-524` (or mark `time_of_day`/`moon_phase` server-only if strict parity is wanted). |
| `health` | **Likely YES (verify)** | Reads `LivingEntity.getHealth()` and `LivingEntity.getMaxHealth()` **(read: `WorldRules.java:98-103`)**. Jade itself reads `living.getHealth()` and `living.getMaxHealth()` purely client-side without a server data provider **(read: `reference/source/jade/src/main/java/snownee/jade/addon/vanilla/EntityHealthAndArmorProvider.java:31-32`, `VanillaPlugin.java:186, 234`)**. **(Inferred — exact check for Fable in NeoForge 21.1.265 sources jar: verify `LivingEntity.DATA_HEALTH_ID` is synced via `SynchedEntityData` for all living entities including remote players, and `Attributes.MAX_HEALTH` has `setSyncable(true)` and is sent in `ServerEntity.sendPairingData` / `ClientboundUpdateAttributesPacket`.)** |

### P4, a rule a mod wrote itself
`Condition.answersOn(Level)` defaulting to server-only creates two gaps in the sketch as written:
1. **Lambda-returning types vs per-instance types:** Most types return lambdas or anonymous `Condition`s that inherit `default answersOnClient() == false`. So `BoundCondition` cannot blindly AND `resolved.answersOnClient()` without breaking every type that only overrode `ConditionType.answersOnClient()`. Conversely, if `BoundCondition` ignores `resolved`, then a type whose client-safety depends on its JSON settings (e.g., `light` `sky` vs `combined`) or on a dynamically resolved rule has no way to answer `false` per instance.
2. **Recording via `RuleReader` during `parse` is NOT enough when:**
   - A type reads a child rule through `HeddleApi.rules(...)` instead of the passed `reader` parameter;
   - A type wraps a `Condition`/`Quantity` constructed in Java outside `parse`;
   - A type stores a rule ID or raw JSON and resolves/evaluates a child rule lazily after `parse`.

**Clean fix (requested in Part 1 H8):**
- Keep `ConditionType.answersOnClient() { return false; }`, AND add `default boolean answersOnClient(Condition parsed) { return answersOnClient(); }` (same on `QuantityType` / `OutcomeType`).
- `BoundCondition.answersOnClient()` calls `current()` (to catch late reloads), then checks `type.answersOnClient(resolved)` **AND** every child recorded by the per-parse `RecordingReader` (calling each child's `answersOnClient()` dynamically, not caching a stale boolean across reloads).
- Simple types override `answersOnClient() { return true; }` and return lambdas with zero boilerplate. Types with per-setting logic, prebuilt child rules, or lazy lookups override `answersOnClient(Condition parsed)` and delegate to `parsed.answersOnClient()`. Document in `ConditionType` Javadoc that nested rules must be read through the passed `reader` (or handled via `answersOnClient(parsed)`).

### P5, script types
**Drop `{client: true}` and leave script types server-only in 0.6.0. Nothing is lost.** Two independent proofs from the installed sources:
1. **Rhino is NOT thread-safe for concurrent client + server calls on a server script function:** `InterfaceAdapter.create` pins the registration-time `Context cx` inside `AdapterInvocationHandler` **(read: `reference/source/rhino/src/main/java/dev/latvian/mods/rhino/InterfaceAdapter.java:70, 122-147`; confirmed `callSync` present in installed `minecraft/mods/rhino-2101.2.8-build.91.jar`, run: `node tools/jar.js grep rhino-2101 callSync`)**. Although `cx.callSync(...)` acquires `cx.lock`, `InterfaceAdapter.invoke` calls `cx.wrap(...)` (line 126), `cx.wrapAsJavaObject(...)` (line 130), and `cx.jsToJava(...)` (line 144) **outside `cx.lock`**, and `KubeJSContext.javaClassCache` is an unsynchronized `HashMap` **(read: `reference/source/kubejs/src/main/java/dev/latvian/mods/kubejs/script/KubeJSContext.java:36, 198, 216`)**, `Context.microtasks` is an unsynchronized `ArrayDeque` **(read: `reference/source/rhino/.../Context.java:208`)**, and `doTopCall` mutates `isTopLevelStrict` outside `cx.lock` **(read: `Context.java:872, 1190-1222`)**. Concurrent client-thread and server-thread invocations race on `KubeJSContext`.
2. **Dedicated-server parity:** `HeddleKubePlugin.java:41` posts `HeddleEvents.registerTypes` only for `ScriptType.SERVER` **(read: `suite/heddle/src/main/java/dev/acemagex/heddle/compat/kubejs/HeddleKubePlugin.java:41`)**. Dedicated-server clients never load `server_scripts`, so `{client: true}` would work in single-player and be missing on a dedicated server — recreating finding F2 by design. H9 (`RuleWatches`) is the right way to show script-computed answers on clients.

### P6, `ServiceLoader` under NeoForge
- **Does `ServiceLoader` work with `META-INF/services/` in NeoForge 21.1 mod jars?** Yes for top-level service interfaces when given the right `ClassLoader`: multiple installed NeoForge 1.21.1 mods in this pack use it directly (`puzzleslib`, `balm`, `bookshelf`, `corgilib`) **(read: `reference/source/puzzleslib/Common/src/main/java/fuzs/puzzleslib/api/core/v1/ServiceProviderHelper.java:19`, `reference/source/balm/common/src/main/java/net/blay09/mods/balm/api/BalmRuntimeSpi.java:8`, `balm/neoforge/src/main/resources/META-INF/services/net.blay09.mods.balm.api.BalmRuntimeFactory`, `reference/source/bookshelf/common/src/main/java/net/darkhax/bookshelf/common/api/service/Services.java:30`, `reference/source/corgilib/common/src/main/java/corgitaco/corgilib/platform/ModPlatform.java:49`)**.
- **Which class loader must be passed?** **`HeddleApi.class.getClassLoader()`** (and `QualiaApi.class.getClassLoader()`), matching Puzzles Lib's `ServiceLoader.load(clazz, ServiceProviderHelper.class.getClassLoader())` **(read: `ServiceProviderHelper.java:19`)**. The sketch's 1-arg `ServiceLoader.load(HeddleApi.Services.class)` uses the thread context class loader, which fails on worker threads (`ForkJoinPool` / loot loaders / Netty) whose TCCL is not NeoForge's `ModuleClassLoader`.
- **Is `@ApiStatus.Internal` on the compile classpath?** **Yes.** `org.jetbrains.annotations.Nullable` already compiles in Heddle without extra Gradle dependencies **(read: `Merger.java:3`, `suite/heddle/build.gradle`)**, `tools/suite.js:97` already permits `org/jetbrains/annotations/` in `api` **(read: `.tasks/B-114/tools/suite.js:97`)**, and Create (`create/build.gradle` adds no JetBrains dep manually), Puzzles Lib, KubeJS, and JEI all compile `@ApiStatus.Internal` from NeoForge's transitive annotations **(read: `reference/source/create/src/main/java/com/simibubi/create/impl/package-info.java:1`, `create/build.gradle:1-160`; run: `node tools/jar.js grep create-1.21.1 ApiStatus`, `puzzleslib`, `kubejs-neoforge`, `jei-1.21.1`)**.
- **Two remaining items to verify:**
  1. **(Inferred — exact check for Fable on real NeoForge 21.1 client + dedicated server):** Verify `JarModuleInfo` / `ModuleClassLoader` accepts a `$` nested interface name in `META-INF/services/dev.acemagex.heddle.api.HeddleApi$Services` (none of `puzzleslib`/`balm`/`bookshelf`/`corgilib` use a `$` nested interface in `META-INF/services/`).
  2. **Smallest safe alternative if `$` fails:** Promote `Services` to a top-level `@ApiStatus.Internal public interface HeddleServices` (and `QualiaServices`) in `api` with 2-arg `ServiceLoader.load(..., HeddleApi.class.getClassLoader())`. If `ServiceLoader` itself ever had a module-layer issue, the smallest fallback is keeping `@ApiStatus.Internal` on `install` and guarding `install` with `if (!"heddle".equals(ModLoadingContext.get().getActiveNamespace())) throw new SecurityException(...)` (checking NeoForge's active mod container, just as `RegisterHeddleEvent` does in `Heddle.java:120` — **read: `Heddle.java:120`**).

### P7, the watch service now or with Knack
- **Defer H9 to phase 2a with Knack:** Yes. Nothing in H8 becomes harder to change later by leaving H9 unbuilt — `RuleWatches` is purely additive behind a new `HeddleApi.watches()` method, while shipping H8 now locks in the server-only default before Knack and Stint register their first types.
- **Is the sketched API what Knack, Stint, and Qualia will want?** **No, not as sketched:**
  1. **Knack (progression screen "why is this step closed?"):** Needs an immediate answer when the screen opens (not up to 1 second late on a 20-tick clock), a `markDirty()` trigger when the player gains knowledge/items, and an unregister handle from `onAnswer(...)` so closing the screen doesn't leak listeners.
  2. **Stint (station HUD):** Same — needs `markDirty()` on station state changes, `WatchAnswer.ConditionResult(Verdict)` without shadowing `dev.acemagex.heddle.api.Verdict`, and clear player-respawn/dimension semantics.
  3. **Qualia (item tooltip):** **Architectural mismatch.** `RuleWatches.watch(ServerPlayer, ...)` is server-pushed, so the server has no way to know which stack inside an inventory, chest, or EMI grid the client's mouse is hovering over! When H9 is designed in phase 2a, decide explicitly whether Qualia watches only worn/held slots on the server or whether `RuleWatches` also needs a client-requested query/watch for hovered stacks.

### P8, the network version
- **Saved forms:**
  - H1 adds a **new** saved form (Qualia's remainder tag `{format: 1, qualia: {...}}`), stored only by future holders (never on stacks). Existing `QualiaValues` (`{format: 1, values: {...}}`), `qualia:effects`, and `qualia:health` saved forms do **not** change **(read: `QualiaValues.java:27`, `api-sketch-0.9.md:18`)**.
  - H5 and H8 change no saved forms.
- **Synced wire forms (without H9):**
  - Heddle's `SyncService` registrar version (`"1"`, **read: `SyncService.java:83`**) and `SyncPayload` bytes do not change; Qualia's `FormatPayload.NETWORK_FORMAT` (`"4"`, **read: `FormatPayload.java:25`**), `QualiaValues.STREAM_CODEC` (`QualiaValues.java:40-41`), `Demand.STREAM_CODEC` (`Demand.java:92-96`), and `DefinitionsValue.STREAM_CODEC` do not change structurally.
  - **HOWEVER, there IS a subtle wire-compatibility gap in 0.6/0.9 even without H9:** Qualia syncs raw JSON strings in `qualia:effect_files` and `qualia:carry_files` **(read: `Qualia.java:252-257`)**. If a 0.6/0.9 server sends an item effect file whose `number` formula contains a `heddle_*` key inside a `qualia:quale_is` condition (H2), a **0.5/0.8 client** fails to parse `qualia:quale_is` ("two tests") and drops the effect file; and for a server-only formula (H8), a 0.8 client silently evaluates a bogus `0` while a 0.9 client hides it. Because `SyncService` stays `"1"` and `FormatPayload` stays `"4"`, NeoForge will **allow** a 0.5/0.8 client to join a 0.6/0.9 server! Decide explicitly in slice 3 whether to bump `SyncService` `"1"` -> `"2"` (or `FormatPayload.NETWORK_FORMAT` `"4"` -> `"5"`) so 0.5/0.8 clients cannot join 0.6/0.9 servers, or accept mixed-minor-version joins as unsupported.
  - When H9 is built in phase 2a, Heddle adds `heddle:watch` and `heddle:watch_end` and bumps its registrar version.

---

# Part 4: What the Sketches Should Have Covered and Did Not

1. **Qualia's `neoforge.mods.toml` Heddle dependency range (`suite/qualia/src/main/templates/META-INF/neoforge.mods.toml:59`):** Still reads `versionRange="[0.5,)"` **(read: `neoforge.mods.toml:59`)**. Qualia 0.9.0 calls Heddle 0.6.0 APIs (`RuleReader.reserved`, `Merger.merge(MergeContext, List)`, `SyncChannel.onClientCleared`, `ConditionType.answersOnClient`); it MUST bump to `"[0.6,)"` (and update `suite/qualia/README.md` if it mentions the minimum Heddle version).
2. **Missing Heddle lang entry for `heddle.rule.server_only` (build Rule 6):** `suite/heddle/src/main/resources/assets/heddle/lang/en_us.json` **(read: lines 1–22)** lacks `heddle.rule.server_only`; forgetting it fails `tools/suite.js check`.
3. **Missing H8 rule wrappers:** `BoundRules.Constant` (`BoundRules.java:239`), `FocusedCondition`/`FocusedQuantity`/`FocusedOutcome` (`BoundRules.java:150-236`), and `ScriptRules.LateCondition`/`LateQuantity`/`LateOutcome` (`ScriptRules.java:151-197`) were not mentioned in H8 and would silently inherit `false` (breaking bare numbers and `"subject"` rules on clients!).
4. **`Effects.java:519-525` dimension mismatch on `onItemModifiers`:** Server uses `s.overworld()`, client uses player's `clientLevel`. Any client-answerable formula reading `time_of_day` or `moon_phase` disagrees in the Nether and End.
5. **Defensive copying of mutable `Tag`s in H1:** `CompoundTag` is mutable; without defensive `Tag::copy` in `MergePortion`, `PatchPortion`, `Merged`, and `MergeResult.Joined`, any holder mutating its tag corrupts shared state.
6. **Corrupt / future-format remainder tag resilience in Qualia H1:** A malformed or `format != 1` remainder tag must degrade cleanly (ignore + log once), never throw and jam merges with `MergeResult.Refused`.
7. **`QualiaCommands.merge` (`QualiaCommands.java:525, 529`):** Still calls the 0.5 `Mergers.merge` without `MergeContext` **(read: `QualiaCommands.java:525, 529`)**; should pass `MergeContext.of(c.getSource().getLevel(), MergeKind.ITEM / FLUID)`.
8. **Plain-test interaction with `ServiceLoader` and `EffectReaderTest`:** Putting `META-INF/services/` in `src/main/resources` puts the real `ServiceProvider` on the JUnit test classpath. Any plain test calling `HeddleApi` or `QualiaApi` will trigger `ServiceLoader` and fail unless `@Mod` ran, and `EffectReaderTest` currently uses a dummy `SEVEN` quantity parser **(read: `EffectReaderTest.java:46`)** with no documented way to obtain a real Heddle `RuleReader` in Qualia's plain tests without reaching into Heddle's internal `rule` package.
9. **Client-side `RuleSupport.once` generation key (`Qualia`, `RuleSupport.java:74`):** Once `qualia:quale` and `qualia:quale_is` run on dedicated clients under H8, `core.definitions().serverGeneration()` stays `0` on a dedicated client across reconnects/reloads, so client-side once-per-load warnings never reset on reconnect.

---

## Summary

**Overall:** Do **not** build H9 in 0.6.0 (defer to phase 2a and fix its API defects first). Every other section of both sketches is **build with changes**. Highest-priority blockers to fix before slice 3: (1) H1 per-portion remainders (fixing two-holder pours, Effluvia diffusion, and the 64-cell test), `MergeResult.Joined` naming, nullable `registries`, equal-value remainder short-circuit, and bounded denominators in Qualia; (2) H6 `null`-argument compile ambiguity on overloaded `breed`/`spawned` and the broken repeatability test; (3) H7 `ItemPropertyValues` using localized `display()` instead of data keys and mis-firing on `LevelsShape`; (4) H2 `Demand` refusal-vs-reads test contradiction and `QualeReader` using `Shape.reserved`; (5) H8 adding `answersOnClient()` to rules + `answersOnClient(parsed)` to types, dropping script `{client: true}`, removing `light` from client-safe types, and fixing `BoundRules` wrappers; (6) Section 6/7 using 2-arg `ServiceLoader.load(..., XApi.class.getClassLoader())` with a public no-arg forwarding provider; (7) bumping Qualia's `neoforge.mods.toml` Heddle range to `[0.6,)`.

**Problems hit during this run:**
- Two `read_file` calls for `reference/source/puzzleslib/1.21.1/Common/src/main/java/fuzs/puzzleslib/api/core/v1/ServiceProviderHelper.java` failed (file does not exist) — **cause:** assumed a `1.21.1/` subfolder prefix, whereas the cloned tag places `Common/` at repository root; **workaround:** checked `reference/sources.json` and read `reference/source/puzzleslib/Common/src/main/java/fuzs/puzzleslib/api/core/v1/ServiceProviderHelper.java` directly.
- Eight `node tools/jar.js grep` probes (`moonlight`, `balm-neoforge`, `resourcefullib`, `fzzy_config`, `betterdays`, `scalablelux`, `lithium`, `sodium`) exited with code 1 — **cause:** expected exit code 1 for zero matches in `tools/jar.js grep`; **workaround:** treated as confirmed 0-hit scans and checked upstream source clones in `reference/source/` instead.
