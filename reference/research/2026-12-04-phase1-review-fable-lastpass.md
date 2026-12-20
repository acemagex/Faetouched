# Phase 1 review round, the last pass: Claude Fable 5.2 reads the fixes (2026-12-04)

A research note, not a decision. It reads only the fixes: everything that changed between `a1b69782` and the tip of `task/B-114` (`5bfb3359`: Heddle 0.6.0, Qualia 0.9.0) under `suite/`, read in `.tasks/B-114/`. Gemini's answer for this pass was not opened. Nothing in the repository or in `.tasks/B-114/` was changed; every run was in a scratch copy.

**Marks.** **[read]** names the file on the branch. **[run]** gives what was run. **[inferred]** is reasoning, not seen happening. "Sources jar" is NeoForge 21.1.265's, `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`.

**What was run.**

- A scratch test class of five cases beside `ValuesTest`, in a copy of the branch's `suite/` (`gradlew build`): 294 tests, one failing, which is finding 1.
- Eleven mutants of the new code, one build each, in a second copy, after a control build with no change (which passes). All eleven are caught. The table is under "Mutants".
- No server was started by this session. When it looked, the author's game was closed and another session's headless server was already running (a `java.exe` with `nogui`, started 21:50:17), so the rule "no headless run while one is running" applied. That session had just made the two bare runs this pass was asked for; their reports and logs were read instead (finding list, "The install check").

## 1. The rows

Each row was read on the branch. "Closed" means the code and its page agree with the row; the test named is the one that holds it.

### The ledger's rows

| Row | State | Where |
|---|---|---|
| H1, one merger call | **closed, with finding 1** | `api/Merger.java`, `MergePortion`, `HeldPortion`, `MergeContext`, `merge/MergersImpl.java`; Qualia's `value/Values.java:152-347` |
| H2, reserved names | closed | `api/RuleReader.java` (`RESERVED`, `reserved`); `rule/QualeIs.java` (`OWN` is `quale`, `carrier`; any reserved key skipped); `api/Shape.java` (`reserved`); `recipe/Demand.java:59` |
| H3, the threads | closed | `suite/heddle/docs/rules.md:340-341` |
| H4, who implements what | closed | `api/package-info.java:17`; `@ApiStatus.Internal` on `Services`, `install`, `Quale`'s constructors |
| H5, a channel says it was cleared | closed | `sync/Channel.java` (`onClientCleared`, `tellCleared`), `sync/SyncService.java` (two passes) |
| H6, `breed` and `spawned` | closed | `life/Life.java:96-112` (`requireLevel`, `copyBase`); the builder forms are gone from `QualiaApi` |
| H7, `Shape` lists its values | closed | `api/Shape.java` (`namedValues`, `summary`, `long` bounds); `display/Lines.java`; `look/ItemPropertyValues.java` (`written`, no cast) |
| S1, format numbers on the two attachments | closed | `effect/AppliedEffects.java` (`{format, applied}`, the bare map still read); `effect/KeptHealth.java` |
| S2, S3, S4, the tests that were missing | closed, not rerun one by one | `SyncTest`, `PromisesTest`, `ValuesTest`, `SavedFormsTest` exist on the branch; this pass ran its own mutants, below, and did not repeat the builder's |
| S5, the client drops its views on logout | closed | `Effects.clearClient`, `ClientCarry`, `Definitions`, `ClientLook.loggedOut` (`ViewerReport.hook = null`) |
| Q1, `long` arithmetic in the summary | closed | `api/Shape.java` (`hi - lo < 8L` on longs) |
| Q2, a demand on the wrong carrier | closed | `recipe/DemandCheck.java:74-78` |
| Q3, a stored default | closed | `value/Values.java:94-97`; `QualiaCore.values` asks `isStored`; `value/StackValues.java` refuses an empty stack |
| Q4, a hidden effect coming back | closed | `effect/EffectPlan.resurfacesIn`, `effect/Effects.java` (`lookAgain`, `lookAgainDue`) |
| Q5, a script Boolean | closed | `compat/kubejs/QualiaScript.java` (`json`) |
| Q6, the EMI info pages | closed in the code; its wider test is on the "known" list | `compat/emi/client/QualiaEmiPlugin.java` (`keptItems`, `resultItem`) |
| Q7, Q8 | closed | `recipe/DemandWalker.java:41-44`; `recipe/Demand.java:49-53` |
| Q9, the join guard | closed as the row was written; see finding 4 | `effect/Effects.java:283-285`, `EffectPlan.joinReconciles` |
| B1, mixin targets | closed, by reading | `tools/mixin-targets.js`; `tools/suite.js:42,67,423`. Not run here: `check` builds inside the branch folder, which this pass may not touch |
| B2, version ranges | closed | both `neoforge.mods.toml`: `[21.1.265,)`; Qualia on Heddle `[0.6,)`; `README.md:26` |
| B3, the language file | closed | `en_us.json` has 37 quoted lines where it had 11 keys; rule 6 in `tools/suite.js:443` |
| B4, the pages | closed for the lines checked | `look.md:128,136`, `shapes.md:37`, `rules.md:289,339-341`; Qualia's README says 0.9.0. The rest of B4's list was not reread line by line |
| B5, Heddle alone | closed | `tools/suite.js:574-578`; and run by the builder's session, below |

### The rulings (49 items)

| Items | State | Note |
|---|---|---|
| 1 to 10 (Heddle H1) | closed | The remainder is on `MergePortion`; `HeldPortion` carries a map; `Joined` has `remainders()`; every tag is copied in and out (`MergePortion`, `HeldPortion`); the walk takes the union of patched and remainder keys (`MergersImpl`, the `types.addAll` pair); the 0.5 forms take the thread's side (`threadContext`); the holder's duties are in `Merger`'s Javadoc |
| 11, 12 (H2) | closed | above |
| 13 to 15 (H5) | closed | above |
| 16 to 23 (H8) | closed | `answersOnClient(JsonObject)` on the three types; `answersOnClient()` and `answersOn(Level)` on the three rules; `Reader.Recording` is one object per parse; `Bound` works it out again at each re-parse; `light` is no unless `kind` is `sky` or `block` (`WorldRules.lightAnswersOnClient`); script rules answer no |
| 24, 25 (H9) | closed | not built |
| 26, 45 (`install`) | closed | the caller check in both `install` methods; shown under NeoForge's module loading by the bare runs, below |
| 27 to 33 (Qualia H1) | **closed, with finding 1** | the total-over-amount form, `Values.java:300-326`; unusable remainders ignored (`:258-278`, `parseRemainder`); no equal-values shortcut with a usable remainder (`:281`) |
| 34 to 37 (Qualia H8) | closed | `EffectPlan.itemModifier`, `clientFormulaSummary`; `Effects.itemModifier` logs once per file |
| 38, 39 (H6) | closed | above |
| 40, 41 (H7) | closed | above |
| 42, 43 (Qualia H2) | closed | above |
| 44 (Qualia H5) | closed | above |
| 46 to 49 (versions) | closed | Heddle 0.6.0, Qualia 0.9.0, `NETWORK_FORMAT = "5"`, Heddle `[0.6,)` |

## 2. New findings

### 1. Two small parts of one holder, poured together, can store one unit more than either shows

- **Where:** `.tasks/B-114/suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:306-311` (the scaled figure) with `:469-471` (`roundNearest`).
- **Claim:** A portion's exact figure is its remainder's total scaled to its present amount and rounded to nearest, with no bound, so for a small amount the rounded figure can reach the next whole value; two such portions then merge to a stored value above what both showed and above the exact mean of what went in.
- **Evidence:** [run: `LastPassScratchTest.twoPartsOfOneHolderNeverStoreMoreThanBothShow`, a scratch test beside `ValuesTest`.] A holder made by the real merger from 900 mB at 83 and 100 mB at 92 stores 83 with the remainder `{total: "83900", over: 1000, shown: 83}` (exact 83.9). Two parts of it, each handed a copy of that remainder as `Merger`'s Javadoc tells a dividing holder to do, merged together: parts of 1, 2, 3 and 5 mB store **84**; parts of 10 and 100 mB store 83. For a part of 1 mB the figure is `round(83.9) = 84`, so the pair totals 168 over 2. The contract's rule, kept everywhere else: landing rounds down, "so a combine can never give a value higher than the best that went in" (`knowledge/apis/suite-qualia.md`, "What a shape supplies").
- **Check:** In `ValuesTest`: make the holder as above, then `merger.merge(ctx, List.of(new MergePortion<>(tank, 1L, rem), new MergePortion<>(tank, 1L, rem)))` and assert the stored value is 83.
- **Where it ends:** **fix now**, one line and its test: hold a scaled figure inside what its `shown` allows, from `shown * amount` to `(shown + 1) * amount - 1` (exactly `shown * amount` when `shown` is the shape's highest value), which is the same bound `isConsistentWithShown` already applies to a remainder as written. The error is one stored unit, does not grow, and needs an amount of a few units, so it will not be seen on a tank; it will be seen on items, where amounts are counts of 1 to 64, the day a vessel that holds items is divided. Nothing holds a remainder yet, so nothing saved is wrong.

### 2. The 64-cell test cannot see a drift, and this pass's wider test says there is none

- **Where:** `.tasks/B-114/suite/qualia/src/test/java/dev/acemagex/qualia/value/ValuesTest.java:350-388`.
- **Claim:** The test allows the carried total to move by 64,000 (one stored unit per cell) over 6,000 exchanges in a closed set of cells, where a systematic half-unit per exchange would reach only 3,000: it passes whether or not ties round with a bias.
- **Evidence:** The allowance and the step count [read]. This pass suspected such a bias, since `roundNearest` sends every tie upward and two equal cells split an odd total as two ties. It is not there in practice: sixteen cells of 100 mB that even out pairwise with copies of the remainder, while one cell each step takes in 1 mB of fresh gas and vents back to 100 mB, carry a total 13 above the true total of 80,800 after 20,000 steps, against an allowance of 1,600, and no cell ever stores above the highest value that went in [run: `LastPassScratchTest.cellsWithInflowKeepTheirTrueTotal`]. And the mutant that makes the scaling round down is caught by this test and by the drain-and-pour test (the table below), so it does hold the rounding's direction.
- **Check:** Tighten the allowance to what a run needs (the carried total moved by 13 in the wider case), or add the inflow case.
- **Where it ends:** **later** (with Effluvia's port, phase 3a, which is the first real holder of this kind): a weak bound on a promise that holds today. Raised so the suspicion is on record as checked, not as a fault.

### 3. A remainder is dropped without a word when the amounts pass a `long`

- **Where:** `Values.java:319-326`.
- **Claim:** When the portions' amounts add up to more than `Long.MAX_VALUE` the merge keeps the right stored value and writes no remainder, in silence, so a holder that large goes back to rounding down at every merge.
- **Evidence:** The condition `totalAmount.compareTo(MAX_LONG) <= 0` and its comment [read]. Two portions of `Long.MAX_VALUE` at 90 and 51 store 70 (the exact mean is 70.5) with no remainder; three portions past the limit store 69, also right [run: `LastPassScratchTest.amountsNearTheTopOfALong`]. Nothing throws.
- **Check:** The scratch case above.
- **Where it ends:** **later**, as a sentence in `merging.md`: no holder in any plan holds 9 × 10^18 of anything. It is right to refuse the tag; it should say so once.

### 4. The join guard stops helping the moment any effect file names an attribute

- **Where:** `effect/Effects.java:283-285`; `effect/EffectPlan.java` (`joinReconciles`).
- **Claim:** `onJoin` skips the reconcile only while `attributesSeen` is empty, so in a pack with one effect file that has an `attributes` entry, every living entity of every type is reconciled on every join again, as before the fix.
- **Evidence:** `joinReconciles(filesForType, !attributesSeen.isEmpty(), holdsRecord, holdsHealth)` [read]; `attributesSeen` gains every attribute any loaded file names and is emptied only when the server stops [read, `Effects.setServer`, `serverStopped`]. The ledger's row Q9 asked for exactly these four conditions, and this reviewer proposed them, so the row is closed as written; the row was too weak for the pack this is built for, which will have such files.
- **Check:** With one item or entity effect file holding an `attributes` entry loaded, count `reconcile` calls while chunks of mobs of other types load.
- **Where it ends:** **later** (before a pack with effect files is played at length): the third condition should be "this entity holds one of Qualia's modifiers on an attribute seen", which is the check `reconcile` itself makes first, hoisted. It changes no interface.

### 5. Two things the fixes leave for a page

- **A divided holder's rule is stated only in Javadoc.** "Give each a copy of the remainder" and "call the merger even when the incoming value equals your own" are in `Merger`'s Javadoc [read]; `suite/heddle/docs/merging.md` was changed in this slice (51 lines) and was not reread here for whether it carries all four duties. Worth one look when finding 1 is fixed, since that fix changes what a copy is worth for a small part.
- **`time_of_day` on a client in another dimension.** Ruling 36's limit (the server asks an item formula with the overworld, the client with the player's level) is known and written down; it means `answersOnClient` is true for a rule whose answer still differs between the two sides in the Nether and the End. That is a limit of the caller, not a wrong declaration, and it is said in `effects.md` by the ruling. No finding; named so the author's look in game does not take it for a fault.

**Where it ends, both:** **later**, pages.

### Whether the client declaration can give a wrong yes

Read on the branch: every built-in that declares yes does so through `Builtins.clientCondition` or `clientQuantity` (`rule/Builtins.java:39-66`), except `light`, which answers by its settings (`rule/WorldRules.java:43-63`) [read]. Against the sources jar:

| Declares yes | Reads | A client holds it |
|---|---|---|
| `all`, `any`, `not`, `compare`, `constant`, `sum`, `product`, `clamp`, `curve`, `score`, `min`, `max`, `difference`, `quotient`, `round`, `if` (the quantity) | the context and the rules nested in it, whose answers `Reader.Recording` folds in | yes [read] |
| `time_of_day`, `moon_phase` | `level.getDayTime()`, `getMoonPhase()` | yes, within the span between time packets, as the page says [read in the sketch pass: `ClientLevel.java:247-250`] |
| `health` | `getHealth()`, `getMaxHealth()` | yes: health is synced entity data (`LivingEntity.java:163, 1102`: `DATA_HEALTH_ID`), and maximum health is a syncable attribute (`Attributes.java:66-67`: `setSyncable(true)`) that the server sends when a player starts tracking an entity and whenever it changes (`ServerEntity.java:261-263, 334-336`) [read, sources jar]. This was "inferred" in the sketch pass and is now read |
| `fluid_is` | the context's fluid and its tags | yes |
| `light` with `kind` `sky` or `block` | stored light | yes; with `combined` or no `kind` it answers no [read] |
| `qualia:quale`, `qualia:quale_is` | a stack's component, an entity's synced attachment, the synced definitions | yes [read in the first pass] |

No wrong yes was found. The mutant that makes `light` answer yes for every kind is caught (below).

### The install check

`HeddleApi.install` and `QualiaApi.install` each refuse a caller outside their own module and package [read]. Under NeoForge's module loading: the builder's session ran a bare dedicated server with both jars and one with Heddle alone at 21:49 and 21:50, and both logs show the constructors completing, which is the only place `install` is called: "Heddle 0.6.0 loaded", "Qualia 0.9.0 loaded", "Heddle: 8 condition, 19 quantity, 6 outcome types; 1 mergers; 4 sync channels" with both, "7 condition, 18 quantity, 3 outcome types; 0 mergers; 1 sync channels" alone; each report says "all 6 checks passed", mod lists `heddle, minecraft, neoforge, qualia` and `heddle, minecraft, neoforge` [read: `C:\Users\Ace\faetouched-headless\runs\2026-12-05T044951Z-bare` and `...045002Z-bare`, `report.md` and `console.log`; run by the builder's session, not this one]. That another mod's call is refused in the game was not run; the plain `InstallTest` holds the package half, and the mutant below shows it fails when the check is taken out.

### Mutants

One build each in a scratch copy of the branch's `suite/`; "caught" names the first test that failed.

| The promise broken | Result |
|---|---|
| no change (the control) | passes |
| the scaled figure rounds down, not to nearest | caught: `ValuesTest.savedRemainderTagStaysBoundedOverTwoThousandDrainAndPourCycles`, and the 64-cell test |
| a remainder is never checked against its shown value | caught: `ValuesTest.unusableRemaindersAreIgnoredWithoutError` |
| a stale remainder is used | caught: the same test |
| Qualia's merger reads the thread, not the context's side | caught: `ValuesTest.mergeReadsTheContextsSideNotTheCallingThread` |
| a remainder is written even when it is exact | caught: `ValuesTest.threePortionsOfLevels123Give2InEveryOrder` and three more |
| `isStored` ignores the default | caught: `ValuesTest.anEntryThatReadsAsTheDefaultIsNotStored` |
| Heddle's walk forgets a component type that only a remainder names | caught: `MergeTest.manyPortionWalkHandsRemaindersPerComponentAndReturnsThem` |
| `HeddleApi.install` takes any caller | caught: `InstallTest.callFromAnotherPackageIsRefused` |
| `light` answers on a client for every kind | caught: `ClientAnswersTest.everyBuiltinDeclaresItsClientCapability` |
| a portion keeps the caller's tag, not a copy | caught: `MergeTest.tagsAreCopiedInAndOutSoCallerMutationDoesNotChangeResults` |
| a server-only formula is computed on a client | caught: `EffectPlanTest.itemModifierDecisionObeysAnswersOnClientAndRecordsServerOnlyOnce`, `EffectsTest.serverOnlyTooltipLogIsEmptiedOnUpdateAndClear` |

Eleven of eleven are caught [run: `node lp.js mutants`, a scratch script that applies one edit, runs `gradlew build`, and puts the file back]. A twelfth, a server-only rule answering on a client anyway, was not run: it has no single line to change. The promise that no test holds is the one in finding 1, which is a missing bound, not a line a mutant could remove.

## 3. For the author's look in game

Nothing below can be shown by a server run.

1. **A tooltip with a formula of declared types.** An item under an effect file whose `number` uses only `qualia:quale` and arithmetic shows its bonus line, in single-player and joined to a server.
2. **A tooltip with a server-only formula.** The same with a `random`, a `loot_number` or a script quantity: no bonus line for that entry, and one line in the client's log naming the file. The held item's real attribute (`/attribute`) still has the bonus.
3. **`health` on a client.** A look file or tooltip rule that reads a mob's `health` as a share agrees with the server's figure after the mob is hurt.
4. **`light` with `kind: sky` and `block`** agree with F3's two figures; a rule with the default kind is not computed on a client.
5. **`time_of_day` at a threshold** (a rule that flips at dusk) flips on the client within a second of the server.
6. **Leaving a world and joining another.** After a rejoin, `/qualialook status` and `/qualialook recipe <id>` show the new world's definitions, effect files and carry rules, not the last one's.
7. **The EMI info page of an item kept by a carry rule written with `"*"`, a slot or a tag:** the page exists and lists the recipe; an unrelated item in the same tag has no such line.
8. **A levels or labels quale's summary** on an info page lists its names; a label's item model override still fires (the property is named by the written label).
9. **A quale's effect hidden under a stronger timed potion** is gone a tick after the potion ends when the quale was cleared meanwhile (seen on the entity's effect icons).
10. **A 0.8 client joining a 0.9 server** is turned away at login with NeoForge's own message (network version 5).

## 4. Verdict

**The round can close.** One finding of this pass is "fix now" (finding 1), and it is a one-line bound with a three-line test in code that nothing yet calls with a remainder; it does not need a fourth builder pass or another reading. It can be fixed as a commit on `task/B-114` before the merge, through the branch's ordinary review. Findings 2 to 5 are later or pages. Every row of the ledger and every item of the rulings is closed; where this note says "not rerun" or "not reread", it names the row.

Still owed, by the shared file's own list and not by this pass: the pack server run with the test world at 0.6.0 and 0.9.0 (the builder's session had it running when this was written), and the author's look in game, above.

**Can Knack and Stint now be built on these two mods?** Yes. The three things the first pass asked for are done: `Merger` was opened once and carries what a holder needs; the contract with a type's author is written down and enforced where it can be (reserved names, the threads, the client declaration with its safe default, which interfaces are Heddle's); and the stored and synced forms are numbered and pinned by tests that fail when broken, which this pass's own mutants confirm for the new code. What Knack will meet first is the watch service, which is deliberately not built and is its to shape; what Stint will meet first is `RuleContext` without a place for its own state, which is an addition and was left as one. Neither needs anything in Heddle 0.6.0 or Qualia 0.9.0 to change shape.

## Closing read (2026-12-04): the fixes to the last pass's findings

Read: the commits on `task/B-114` after `5bfb3359` that touch `suite/` (`42111537`, `ab351351`, `dc26faad`, `07bd2671`, `8f233941`, `da9ccd29`, `6a39f084`, `d8f98359`), as one diff of main code and by their page changes; and Gemini's last pass, findings 1 and 2. Run: this note's scratch tests, and two new ones, against a fresh copy of the branch at `4ffc8180` (`gradlew build`, exit 0, every test passing). No server was started, and none is needed: on a server each changed line answers as before (the bound touches only a scaled remainder, which nothing in a game holds; an unknown type's answer on a server never passed the client check). Marks as above.

### 1. Finding 1: closed

- `Values.boundToShown` holds a scaled figure between `shown * amount` and `(shown + 1) * amount - 1`, and at exactly `shown * amount` for the shape's highest value [read, `42111537`]. It is the bound this note asked for.
- [run] `LastPassScratchTest.twoPartsOfOneHolderNeverStoreMoreThanBothShow` against the tip: parts of 1, 2, 3, 5, 10 and 100 mB all store **83** (before: 84 for the first four). The other four cases answer as before.
- [run] Gemini's thin cells, written fresh as `ClosingScratchTest.thinCellsDoNotClimb`: sixty-four 1 mB cells of a levels quale, one at step 2 and the rest at step 1, evened pairwise 20,000 times with copies of the remainder. The most cells ever at step 2 is 1 (the one that began there), and none at the end. The builder's own four cases are in `ValuesTest.theBoundHoldsNearTheTopUnderDilutionBelowZeroAndInThinCells` [read, `dc26faad`].

### 2. Gemini's finding 2: a real fault, missed by this note, and closed

At `5bfb3359` `BoundRules`' condition tested `ctx.level().isClientSide() && !r.answersOnClient()` before `r.rule() == null`, and an unknown type resolves to no rule with `answersOnClient` false, so on a client it answered `heddle.rule.server_only` and logged the server-only warning on top of the unknown-type one [read: the lines this note quoted in its own last pass, `BoundRules.java:62-70`, without seeing the order]. At `a1b69782` an unknown type said it was unknown on either side. `07bd2671` puts the unknown check first in the condition and the quantity and gives the focused wrappers `Bound.refusesOnClient()`, read from one resolve [read]. Closed.

### 3. The two measurements

**(a) The half unit under small inflow: the builder is right, and this note's figure was a special case.** Both setups run side by side in one scratch test [run: `ClosingScratchTest.theTwoInflowSetups`, sixteen 100 mB cells evened pairwise, one cell a step taking 1 mB and venting back to 100 mB, 20,000 steps]:

| Setup | After 200 steps | After 2,000 | After 20,000 |
|---|---|---|---|
| this note's: cells at 50 and 51, fresh gas at 50 and 51 | carried 80,820, true 80,800 | off by 12 | off by 10 |
| the builder's: cells at 90 and 11, fresh gas at 50 | off by 85 | off by 561 | carried 80,800, true 80,000: off by **800** |
| the builder's, another seed | off by 86 | off by 565 | off by 800 |

Eight hundred over sixteen cells of 100 mB is half a stored unit per cell, exactly. The cause is the resolution of a remainder scaled to another amount: the total is a whole number of value-times-amount, so a cell of 100 mB at carried 50.5 that takes 1 mB at 50 should fall by 0.005 of a unit, which is half of one whole step of the total, and rounds back to where it was. Any carried figure within half a unit of the inflow's value is a fixed point. This note's setup began inside that band (every value between 50 and 51), so it showed 13; the builder's began outside and walked in from above until it stalled at the band's edge. In general the band is about half a unit divided by the size of the inflow in amount units: half a unit for 1 mB pours, a twentieth for 10 mB. It arises only where a remainder is scaled to a different amount (a vented or divided holder); a tank that only fills is exact. The stored value agreed with the floor of the true mean in every cell at every checkpoint of all three runs. So this note's finding 2 stands as written ("no drift": nothing grows) and its figure understated the standing offset, which can be up to half a unit a cell on the side it came from.

**(b) The bound's cost** (a small part poured back repeatedly lowers the carried mean by up to half a unit, then stops; the stored value never moves) is the same size and the same kind, is pinned by a test and stated in `rules.md` [read, `ab351351`]. Accepted.

**Does this keep A1?** Yes. The author's answer was that the holder keeps the remainder so a fed tank reaches the true mean; the fault it answered was a tank stuck 13 units low and a cloud that fell to its lowest value. What is left is at most half of one stored unit, does not grow, never passes what went in, and shows as a stored value at most one unit from the floor of the true mean (none seen in these runs). That is inside what a whole-number display can say at all. **It is not the author's call**, and it does not need a finer scale before a holder exists.

**Is a finer scale harder to add later?** No. Nothing writes format 1 yet, and a later tag that carries a scale beside `total` reads a format 1 tag as scale 1, so the change is an addition with no conversion. The time to decide is Effluvia's port (phase 3a), the first holder with flows of a millibucket a tick, with a real cloud to measure. **Later**, recorded so it is asked then.

### 4. What the fixes brought in

Nothing wrong. Two leftovers of wording:

- `api/OutcomeType.java:20` still says a type "folds that rule's answer into its own"; `ConditionType` and `QuantityType` were reworded to "declare false unless the settings alone show it" [run: grep on the branch]. An outcome's answer is ignored, so it misleads nobody today; correct it with the next page commit.
- An unknown type still reports `answersOnClient()` false, so a caller that asks first (Qualia's tooltip) logs "names a type that answers only on the server" for a type that is in fact unknown. The rule's own answer and log now say the truth; the caller's line is a second, less exact one. **Later**, a sentence or a third state when the watch service is designed.

### 5. Verdict

**The round closes.** Both fix-now findings of the last pass, this note's and Gemini's, are closed in code and held by tests; the fixes brought in no fault; the half unit of (a) and (b) is a stated limit that keeps the author's answer. Nothing needs another pass. What remains is the list the shared file already names as outside the round: the author's look in game (section 3 above), and the "later" items of this note and the ledger.
