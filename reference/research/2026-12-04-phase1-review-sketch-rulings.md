# Phase 1 review round: the signatures sketch, one list of changes (2026-12-04)

A research note kept by the plan's session (Claude Code f6861012), backlog items B-112 and B-114. It merges three readings of the builder's signatures sketch (`suite/heddle/docs/api-sketch-0.6.md` and `suite/qualia/docs/api-sketch-0.9.md` on `task/B-114`, commit `c3039df4`) into one numbered list, and rules where they differ. The builder revises the two sketch files to this list in one commit (`Review-fix: c3039df4`); the revised sketch is what slice 3 is built from.

**The three readings, kept unedited:**

| Short name | File |
|---|---|
| Fable | `reference/research/2026-12-04-phase1-review-fable-sketch.md` (the Fable 5.2 reviewer; one scratch build, the game's sources) |
| Gemini | `reference/research/2026-12-04-phase1-review-gemini-sketch.md` (Gemini Neon XHigh, read-only) |
| Queue | `B-114-sketch-queue-review.md` in the round's shared notes folder (the branch's own review-queue reviewer, which failed the commit on 11 factual points and simulated the drift tests) |

**How it was made.** The plan's session read the Fable note and the queue review in full, and of Gemini's note every "Requested changes" list, its answers to P1 to P8, its part 4 and its summary; it did not read Gemini's "Reasons" sections or reread the code. All three agree on every large point. Section 3 lists the places they differ and how each was ruled; a ruling there is a scope call by the plan's session, and none touches one of the author's answers (A1: the holder keeps the remainder; A2: server-only by default, plus the service; A3: gas keeps its mark).

Where an item gives a signature, write it into the sketch in full. Where it says "builder's choice", say in the sketch which you chose and why.

## 1. Heddle 0.6

### H1, one merger call for many portions

1. **The remainder sits on each portion, not on the context.** `public record MergePortion<T>(@Nullable T value, long amount, @Nullable Tag remainder)`, with a two-argument constructor for a portion that has none. Remove `MergeContext.withRemainder` and `MergeContext.remainder()`. (Fable, Gemini, Queue 1: with one remainder per merge two holders evening out lose one side's exact figure each time; the queue reviewer's simulation of the sketch's own 64-cell test gives 65 or 66, not 69 or 70.)
2. **`Mergers`' many-portion form takes a remainder map per portion:** `MergeResult merge(DataComponentMap prototype, MergeContext ctx, List<HeldPortion> portions);` with `public record HeldPortion(DataComponentPatch patch, long amount, Map<DataComponentType<?>, Tag> remainders)` (a two-argument constructor for none). Drop the separate `holderRemainders` argument. Heddle hands each merger its own component's value and remainder per portion.
3. **The result record is `MergeResult.Joined`,** not `Merged` (`api/MergeResult.java:11`); it gains `Map<DataComponentType<?>, Tag> remainders()`, empty from the 0.5 forms.
4. **`Merged.Value` and `MergeResult.Joined` gaining a component is a break, and the sketch says so:** a record pattern `case Merged.Value<T>(var v)` stops compiling, and `== Merged.absent()` stops holding once an absent result can carry a remainder. Keep the one-argument constructors. Nothing is published, so the break is accepted; grep Heddle's and Qualia's own code for record patterns on both before the change. "Only Heddle's factories make it" is wrong (the constructor is public): reword.
5. **Heddle's walk over components (`MergersImpl`):** the component types considered are the union of every portion's patched keys and every portion's remainder keys; the merger is skipped only when every portion's value is equal **and** no portion carries a remainder for that type. (Gemini: an equal-values shortcut otherwise keeps a remainder that should have been diluted.)
6. **The default `Merger.merge(MergeContext, List<MergePortion<T>>)`** folds pairwise in order through the two-portion form, ignores the context, and returns no remainder. Say what it does at each case: fewer than two portions and null elements are refused with an exception; an absent result mid-fold carries on with a null value; amounts add with an overflow check.
7. **The 0.5 forms (`merge` with a patch, `mergeItems`, `mergeFluids`) stay, not deprecated,** and say what they do: the side is the calling thread's, as today (not "a context made from the server", which has no server on a client joined to one); the kind is `OTHER` for the patch form, `ITEM` and `FLUID` for the other two; no remainder in or out. `MergeContext.registries()` may be absent: make it `Optional<HolderLookup.Provider>`. Update "Breaks" for client callers.
8. **Every `Tag` is copied on the way in and on the way out** (`MergePortion`, `HeldPortion`, `Merged`, `MergeResult.Joined`): a holder that changes its own tag must not change a result.
9. **`Merger`'s Javadoc states the holder's duties:** a holder drops its remainders when it empties and whenever anything but a merge sets its contents; a holder that divides its contents between two holders gives each a copy of the remainder; a holder that takes in more of what it holds calls the merger even when the incoming value equals its own (a plain "same contents, so just grow the stack" shortcut keeps a remainder that is no longer true: Gemini's P2 case 3).
10. **Tests added to `MergeTest`:** two portions each with a remainder reach the merger with both; a portion with a remainder and an equal value still reaches the merger; a tag changed by the caller after the call does not change the result.

### H2, setting names Heddle owns

11. As sketched, with: `RuleReader.reserved(null)` answers false; `reason` is read by Heddle before the settings are stripped, and the stripping is done on a copy so `source()` keeps the caller's JSON untouched; the script binding's own key list (`PlainJson.settings`, `HEDDLE_KEYS`) is replaced by `RuleReader::reserved`; `ConditionType`'s Javadoc is updated. The confirmation deferred to slice 3 is done: no type in either mod reads `reason` (Fable, by grep).
12. Tests added: `source()` is unchanged after a read; `reserved(null)`.

### H5, a channel tells its subscribers when it is cleared

13. As sketched, with: the listener may not be null (say so); `SyncService.clearClient()` runs in two passes, first emptying every channel, then telling every channel's listeners, each in its own try, so one channel's listener sees every channel already empty; the Javadoc says "cleared" is also the state before the first value arrives, so a subscriber builds nothing until `onClientUpdate`.
14. The listener that 0.8.2 added is Qualia 0.8.2's, not "0.5.1" (Queue 9): fix both mentions.
15. Test added: two channels; A's cleared listener sees B's `clientValue()` already empty.

### H8, every type says whether it can answer on a client

16. **The declaration is given the rule's settings.** On the three `*Type` interfaces, in place of the no-argument form: `default boolean answersOnClient(JsonObject settings) { return false; }`, called by Heddle after a successful `parse`, with the same settings. (Fable: `light` shows inside Heddle itself that the answer is per rule, not per type.)
17. **The rule says it too, without a level.** On `Condition`, `Quantity` and `Outcome`: `default boolean answersOnClient() { return false; }`, and `default boolean answersOn(Level level) { return !level.isClientSide() || answersOnClient(); }`. A server command can then report it (Queue 7: `/qualia effect check` has no client level to hand). A rule a mod builds itself, outside any type, keeps the default, server-only.
18. **How Heddle works it out.** A rule read through Heddle answers on a client when its type said yes for its settings **and** every rule its `parse` read through the handed reader says yes; worked out again at every re-parse, never kept across a reload. Name every wrapper in the sketch: the bound rules, `BoundRules.Constant` (yes), the three focused wrappers (their inner rule's answer), the script binding's late rules (no), every outcome (no).
19. **The rule for a type's author (P4), written into `rules.md` and the `*Type` Javadocs:** the declaration is the author's promise for everything the rule evaluates; a type that evaluates a rule it did not read through the handed reader (kept JSON read later, a rule built in code, a lookup by ID) must fold that rule's answer into its own, or declare no.
20. **The list of built-ins, corrected:**
    - `light` answers no when its `kind` is `combined` or left out, yes for `sky` and `block`. (All three readings; from the game's source: `ClientLevel` calls `updateSkyBrightness()` once, in its constructor, and `ServerLevel` every tick, so a client's combined light at night or in rain is stale.) Computing the darkening on the client is not done in 0.6: it needs a client to prove.
    - `if` answers yes as a quantity; the outcome `if` is an outcome and answers no (Queue 8). (Corrected the same day: this line first said "as a condition and as a quantity", and Heddle has no condition `if`: `Builtins.java:52` is the outcome, `:59` the quantity. The builder caught it; the revised sketch says "`if` as a quantity".)
    - `time_of_day` and `moon_phase` stay yes, with the page saying a client's clock can differ from the server's by up to a second between time packets (and that a mod which smooths the client's clock, such as BetterDays in this pack, moves it within that span), so a rule at an exact threshold can flip a moment early or late on a client.
    - `health` stays yes; its sync is inferred by both reviewers (Jade reads it on a client the same way). Mark it "to see on a client".
    - `score`, `fluid_is`, the arithmetic and logic types, `qualia:quale` and `qualia:quale_is`: yes, as sketched.
21. **Script types stay server-only; the `{client: true}` option is dropped** (all three; a client joined to a server runs no server scripts, so it could only ever work in single-player, and Rhino's adapter pins the registering thread's context).
22. A rule evaluated anyway on a client where it cannot answer gives the stand-in and logs once per rule; the reason key `heddle.rule.server_only` goes into Heddle's `en_us.json` (the build's check requires it).
23. **Tests:** as sketched, testing `answersOnClient()` directly; plus one per built-in that declares yes, for the settings that matter (`light` with `kind: combined`, and with no `kind`, answers no; with `sky`, yes); a `sum` of a yes and a no answers no; a focused rule follows its inner rule; a bare number answers yes.

### H9, the watch service

24. **Not built in 0.6, and not printed as settled.** Keep the section, headed as a first draft to be redone with Knack's screen in hand (phase 2a), and record what the draft lacks: a request that starts from the client (a tooltip hovers a stack the server knows nothing about, so a server-started watch cannot serve it, and a `ResourceLocation` is a poor key for a hovered stack); a first answer at once when a watch starts, not up to a second later; a way for the owner to say "this changed, look again"; a handle that ends a client's listener; what happens on respawn and on changing dimension; `WatchAnswer`'s two records renamed so they do not shadow `dev.acemagex.heddle.api.Verdict` and `java.lang.Number`. Remove the sentence that names Qualia's tooltip as a caller of the api as drawn.
25. Until it exists, a formula that names a server-only type shows no bonus line in a tooltip (item 34).

### `Services` and `install`

26. **No `ServiceLoader`. `install` stays and checks its caller:**

    ```java
    public static synchronized void install(final Services impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HeddleApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle")) {
            throw new IllegalStateException("HeddleApi.install is Heddle's own");
        }
        ...as today
    }
    ```

    `@ApiStatus.Internal` on `Services` and `install` (it compiles: Fable's scratch build). Say how the plain tests install (from a test class in `dev.acemagex.heddle`, or moved there). Test: a call from another package is refused.

## 2. Qualia 0.9

### H1, Qualia's merger

27. **Reads a remainder from every portion** (item 1), rounds once over all portions, reads `ctx.side()`.
28. **The remainder's form is a bounded total, not a fraction:** `{format: 1, qualia: {"<id>": {total: "<whole number as text>", over: <amount as a long>, shown: <stored value>}}}`. `total` is the sum of value times amount over everything that went in, scaled to the amount `over` that was there when it was written. On the next merge a portion's exact figure is `total * amount / over` at its present amount (rounded to nearest, in `BigInteger`), which is right after some was taken out and right for both halves of a divided holder holding a copy. The new total is the sum of the portions' figures; the stored value is `floor(total / amount)`, landed by the shape. (Fable. The sketch's fraction in lowest terms grows without bound: the queue reviewer measured a 2,413-digit denominator after 2,000 cycles.)
29. **Say how `weighted` with a remainder runs against `Shape.combine`** (Queue 2: `combine` takes whole values and returns one). Builder's choice between Qualia doing the weighted total itself and landing through `Shape.land`, and a new default method on `Shape`; if the first, say plainly whether a mod's shape can redefine `weighted` today and what it loses.
30. **A remainder that cannot be used is ignored, never an error:** a `shown` that differs from the portion's stored value; a `format` that is not 1; a malformed tag; a quale that is not declared or whose combine is not `weighted`. One log line per load at most. A remainder equal to its shown value exactly is not written. Say the limit: a write that lands on the same shown value keeps a remainder that is no longer true, an error under one stored unit that does not grow; and one sentence on a mod shape whose `land` snaps (steps of 5), where a stale remainder passes with a larger error (Queue's note).
31. **No equal-values shortcut for a `weighted` quale when any portion carries a usable remainder** (with item 5).
32. **Tests (`ValuesTest`):** the tank case as sketched (83 with, 70 without); the 64-cell case with a remainder on both sides, asserting also that the sum over all cells of value times amount moves by less than one stored unit per cell from start to end; three portions of levels 1, 2 and 3 give 2 in each of the six orders; a remainder with another `shown`, a newer `format` and a malformed tag is ignored; the server's definitions are read from a plain test thread.
33. `/qualia merge` (`QualiaCommands.java:525, 529`) passes a `MergeContext` made from the command's level.

### H8, Qualia's half

34. `qualia:quale` and `qualia:quale_is` declare yes through item 16's form. `Effects.onItemModifiers` on a client computes a `number` only when it `answersOnClient()`; otherwise it adds no modifier for that entry on the client and logs once per file, in a set emptied when the channel updates and when it is cleared. `effects.md` says it in a pack maker's words: a formula that names a server-only type shows no bonus line in the tooltip until Heddle's watch service exists.
35. `/qualia effect check` and `/qualia effect list` say, for each item file with a `number`, whether it answers on a client, through item 17's rule-level method.
36. **A limit to write down, not to fix in 0.9:** the server evaluates an item file's `number` with the overworld and the client with the player's level (`Effects.java:519-525`), so a formula reading `time_of_day` or `moon_phase` can disagree in the Nether and the End. Say so in `effects.md`.
37. Test: `EffectReaderTest` says how it builds its reader, and asserts `answersOnClient()` for `sum([qualia:quale, 2])` (yes), a sum naming `random` (no; `chance` is a condition, not a number: Queue 11) and `loot_number` (no).

### H6, `breed` and `spawned`

38. **The builder forms are removed in 0.9, not deprecated** (Fable, Gemini: nothing published calls them; keeping both makes a `null` argument ambiguous). The context forms as sketched; `Services` and the script binding follow (the binding builds a context and keeps its own options-map form). A context whose level is not the level given is refused with an exception.
39. Test (a test-world row in H8): after `breed` and `spawned` the context passed in still has no position, entity, actor or subjects; repeatability is shown with two fresh contexts made from the same seed, not by reusing one (Queue 6: `build()` and `toBuilder()` share one random source, so a second call continues the stream).

### H7, `Shape` lists and sums up its values

40. `namedValues()` stays `List<Integer>` and `summary(ResourceLocation)` as sketched, with: the default uses `long` arithmetic for wide bounds; `summary` returns an unstyled component and `Lines.shapeSummary` gives it its style; **a label's item property is named from `Shape.written(value)`, not `display`** (a component may be a translation; a property's ID must come from what a file writes), refused with one log line if it is not a valid path; `ItemPropertyValues` no longer casts to `LabelsShape`.
41. Tests as sketched, plus: a labels quale's properties are named by the written labels.

### H2, Qualia's half

42. `Shape.RESERVED` is Qualia's own names (`quale`, `carrier`, `mode`, `value`, `score`, `outputs`, `stored`, `subject`); `Shape.reserved(name)` is `RuleReader.reserved(name)` or in that set, false for null. Say in the change list that the constant no longer lists `type` and `reason` (they are Heddle's now). `QualeReader` and `QualeIs` use `Shape.reserved`.
43. **A recipe requirement (`Demand.read`) refuses a reserved name as a test:** `type`, `reason`, `subject` and any `heddle_` key are refused, as its other non-test keys are today; `stored` stays its own test. (Ruling: section 3.) So the sketch's test changes: `RecipeDemandTest` asserts `{"quale": ..., "heddle_note": 1, "at_least": 50}` and `"subject": "x"` are refused; `RuleReadTest` keeps the ledger's check, `qualia:quale_is` with one test and a `heddle_note` beside it reads without error, since Heddle strips it first; a shape offering a test or write mode named `subject` or `heddle_x` is refused.

### H5, Qualia's half

44. The three views subscribe to their channel's `onClientCleared`; `ClientLook.loggedOut` keeps only what is no channel's. Tests: keep 0.8.2's `DefinitionsTest` as it is, and add plain tests that `Effects.clearClient()` and `ClientCarry`'s clear empty their views (and item 34's logged set); no stand-in channel.

### `Services`, `install` and `Quale`'s constructors

45. As Heddle's (item 26): the caller check on `QualiaApi.install`; `@ApiStatus.Internal` on `Services`, `install` and `Quale`'s three constructors; no fourth constructor (a new field goes through one internal factory on `Quale`).

### Versions and what else the sketch must say

46. Qualia's `neoforge.mods.toml` asks for Heddle `[0.6,)`, and its README with it.
47. **Qualia's network version goes from "4" to "5" in 0.9.0** (ruling: section 3), so a 0.8 client cannot join a 0.9 server: a 0.8 client would misread a synced effect or carry file whose rule carries a `heddle_` key. Heddle's payload version does not move (H9 is not built). The sketch's last line changes to say so.
48. The one new saved form is the holder's remainder tag (item 28); no existing saved form changes. Slice 1 already gave `qualia:effects` and `qualia:health` their format number (ledger row S1): say so where the sketch lists saved forms.
49. Small corrections: a `chance` in a `number` (Queue 11); "0.5.1" for Qualia's listener (item 14); `if` "(both kinds)" (item 20).

## 3. Where the readings differed, and the ruling

| Point | Fable | Gemini | Queue | Ruling |
|---|---|---|---|---|
| `Services` and `install` | no `ServiceLoader`; a caller check | `ServiceLoader` with the mod's class loader and a public provider class | pass the class loader | The caller check (item 26). A provider made by the loader needs a static holder the mod fills, which is `install` under another name plus a second object; Gemini's own fallback is a guard on `install` |
| The remainder's form | a whole-number total over an amount | the fraction, its denominator capped at 10^9 | a fixed precision, or capped digits | The total over an amount (item 28): bounded by its nature, and right after a holder is drained or divided |
| The client declaration | the type, given the settings | the type with no argument, an overload given the parsed rule, and the rule | the rule | Both ends (items 16 and 17): the type is given the settings, and the rule answers without a level |
| `namedValues()` | whole numbers, named through `Shape.written` | a record of name and number | not raised | Whole numbers and `written` (item 40): the method exists already |
| `Demand` and reserved names | it must skip them itself | it refuses them | it skips `heddle_` keys | It refuses them (item 43): a recipe requirement is not a Heddle rule, Heddle never adds a key to one, and every other Qualia file refuses a key it does not know |
| The 0.5 merge forms | keep, and deprecate | keep | say what they do on a client | Keep, not deprecated (item 7): the Create compatibility mod merging in a tank that is not the suite's needs them |
| `Merged.Value` gaining a component | keep the one-argument constructor | keep it, note the pattern break | a wrapper, or accept the break | Accept and state the break (item 4): nothing is published |
| Qualia's network version | does not move | does not move, but notes the 0.8 client's misread | not raised | It moves (item 47): one number is cheaper than a mixed-version fault |

## 4. Not for slice 3

- **Who may register a merger for another mod's component type** is the author's (the ledger's A9), unchanged.
- **A4** (refusing unknown keys in rules) is still the author's. Slice 3 must hand a type a plain copy of its settings, so that a later "which keys did you read" stays possible.
- `RuleSupport.once`'s key never changes on a client joined to a server, so a once-per-load warning there is once per session (Gemini): later.
- The in-game probe of `ServiceLoader` was built and not run (the author's game was open); with item 26 it is no longer needed.

## 5. Still to see on a client

Nothing in the revised sketch can be shown on a client by an automated run. To be seen once 0.9 is installed: a tooltip with a formula of declared types shows its bonus; one naming a server-only type shows none; `health` read on a client matches the server's; `time_of_day` at a threshold.
