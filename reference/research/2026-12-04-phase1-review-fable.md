# Phase 1 review round, first pass: Claude Fable 5.2 reads Heddle 0.5.0 and Qualia 0.8.1 as a whole (2026-12-04)

A research note, not a decision. Written blind: nothing of the Gemini reviewer's first pass was opened. Under review: `main` at `a1b69782` (the mods' code as of `5ee34918`). Backlog item B-112.

**Marks.** **[read]** means read in the named file at that commit. **[run]** means a command or script was run in this pass; the command is given. **[inferred]** means reasoned from what was read, not seen happening. Scratch files named below are in this session's scratchpad and are not kept; each is short enough to rebuild from its description.

**How this pass was made.** The session read the network, stored-form, hot-path and client code itself, and the public `api` packages against the gameplan's later mods. Three `model-router:analyst` subagents (Opus, read-only) read the rule engine, Qualia's data readers and the documentation; their findings are folded in below in sections of their own, and each item says which facts this session read for itself and which rest on the analyst's read or run.

## The order by weight

The findings are numbered in the order they were written: the session's own first (1 to 11, heaviest first), then each analyst's (12 to 16, 17 to 21, 22 to 26, each heaviest first). Across all of them, by weight:

- **Fix now, a signature, a stored form or a rule every mod follows:** 1 (the `Merger` part, with 19), 2, 17, 4, 18, 14 (if the author says "refuse"), 21's last item with 25's first half.
- **Fix now, tests and checks:** 3, 20, 26, 9.
- **Fix now, small:** 7, 10, 12, 13, 15 (two pages), 16.
- **The author's call:** 1 (what a blend stores), 5, 2 (which way), 14, 11, 15 (two names), 16's batch, 21's three.
- **Later:** 6 (phase 3b), 8, 22, 23, 24, the rest of 21 and 25.

## Findings, heaviest first

### 1. A `weighted` combine applied merge by merge behaves as `lowest`

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/Combines.java` (`weighted`, `floorDiv`); `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:117`; `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java`; the contract, `knowledge/apis/suite-qualia.md`, "What a quale declares" (the gas check) and "What a shape supplies" (landing rounds down).
- **Claim:** Because every merge rounds down and remembers nothing, a tank filled at a pipe's rate never rises above the value it started with, and a gas cloud that evens out cell by cell ends at its lowest value, which is the outcome the contract requires `weighted` on gas in order to prevent.
- **Evidence:** `Combines.weighted` returns the floor of the amount-weighted mean [read]. `Values.merge` calls the shape's combine with exactly two portions per merge, and Heddle's `Merger.merge(a, amountA, b, amountB)` can only be asked two sides at a time [read]. A script repeating that arithmetic [run: `node drift.js`, a 15-line emulation of `weighted`'s floor]: 1000 mB at 70 topped up with 200 pours of 10 mB at 90 stores **70**, where the true mean is 83.33; with 20 pours of 100 mB it stores 75. Sixty-four cells, half at 90 and half at 50, evened pairwise until stable, all store **50**; the true mean is 70. The contract's reason for refusing `lowest` on gas is "one stray layer drags a whole cloud down" [read]. `suite/qualia/docs/qualia-files.md:75` states the matching limit for `min_share` only; no page states it for `weighted` [read]. The same through the real classes [run: a scratch JUnit test, `DriftScratchTest`, added to a scratch copy of `suite/` and run with `gradlew build`; it calls `Values.merge` on a `percentage` quale with `"combine": "weighted"`]: both cases fail their assertions with "200 pours of 90 into 70 left the tank at 70" and "a cloud of mean 70 evened out to 50".
- **Check:** A plain test: build two `QualiaValues` for a `percentage` quale with `"combine": "weighted"`, call `Values.merge(tank, amount, pour, 10, lookup)` 200 times feeding the result back in, and assert the result is above 70.
- **Where it ends:** **The author's call** for the behaviour (rounding to nearest does not cure it: a 10 mB pour into 1000 mB moves the mean by 0.2; only a rounding that is random in proportion to the remainder, or a remainder kept somewhere, does, and the second breaks "what is shown is what is stored"). **Fix now** for the one part that is a signature: `Merger.merge` is handed no context and no random source, and takes two sides only, so whichever cure the author picks cannot be built without changing the interface every merger implements, and Hand and Hearth's vessels and Effluvia's cells are its next callers.

### 2. Rules are already evaluated on a client, and the types that cannot answer there answer zero in silence

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:171` and `:468-479`; `suite/heddle/src/main/java/dev/acemagex/heddle/Heddle.java:63,78,82`; `suite/heddle/src/main/java/dev/acemagex/heddle/compat/kubejs/HeddleKubePlugin.java:40-41`; the contract, `knowledge/apis/suite-heddle.md`, "Open questions" ("Is a rule ever evaluated on the client?").
- **Claim:** Heddle's contract still lists client evaluation as an open question with the rule "every type must say whether it can answer on the client", but Qualia 0.6.0 evaluates Heddle quantities on the client for an item's tooltip bonus, and a type that exists only on the server answers 0 there with nothing said.
- **Evidence:** On a client `Effects.clientFiles()` reads an item effect file's `number` with `HeddleApi.rules(level.registryAccess())::quantity` and `onItemModifiers` computes it with `RuleContext.of(at).item(stack)` where `at` is the client's level [read]. Script types are collected only for `ScriptType.SERVER` [read], into the one `TypeLookup` Heddle holds per game process [read]. So in single-player the client thread sees the integrated server's script types (one process), and on a client joined to a dedicated server it sees none: a formula naming a script quantity, or `loot_number`, which the contract says "answers only on a server level", gives the stand-in [inferred: no client was run]. The server applies the real modifier; the tooltip shows another number.
- **Check:** On a dedicated server with a KubeJS script quantity `mypack:bonus` returning 5 and an item effect file whose `number` is `{"type": "mypack:bonus"}`: the held item's attribute is +5 (`/attribute`), and the tooltip on the joined client shows +0 or no line. The same in single-player shows +5. Only a client on a dedicated server shows this; the headless server cannot.
- **Where it ends:** **Fix now**, as a rule every mod must follow before Knack and Stint draw "why is this step closed" on a HUD: either a type declares whether it answers on a client (a default method on the three `*Type` interfaces, which every registered type implements) and Heddle says so when a client asks one that does not, or the contract says rules are never evaluated on a client and Qualia's tooltip takes the server's figure. Which of the two is **the author's call**.

### 3. Heddle's sync has no test, and several of its promises can be broken without one failing

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/sync/` (all three files), `client/HeddleClient.java`; `suite/qualia/src/main/java/dev/acemagex/qualia/net/FormatPayload.java`, `value/QualiaValues.java:40`; `suite/heddle/src/test/`, `suite/qualia/src/test/`.
- **Claim:** No plain test names `SyncService`, `SyncPayload` or `Channel`, and nothing ties `NETWORK_FORMAT` to the wire form it guards, so the promises in `sync.md` and `SyncChannel`'s Javadoc are kept only by reading.
- **Evidence:** `grep -rl "SyncPayload\|SyncService" suite/*/src/test` finds nothing; `grep -rl "NETWORK_FORMAT\|FormatPayload"` finds nothing [run]. The one network test of `qualia:values` is a round trip (`ValuesTest.java:130-131`), which passes for any codec that reads what it writes [read]. The test world's only sync rows count channels on the server (`h1_heddle_core.js:65`, `h3_qualia_core.js:100`) and skip the client row [read]. A scratch copy with eight promises broken at once (manifest sent first; leftover bytes accepted; an unknown channel throws; no size refusal; no clearing on logout; `NETWORK_FORMAT` set back to "3" while `qualia:values` is written with fixed-width ints; the entity attachment saved when empty) builds and passes every plain test of both mods [run: `node mutate.js net`; "BUILD SUCCESSFUL", all eight edits reported as applied].
- **Check:** `node mutate.js net` (the scratch script: copy `suite/` without build output, apply the eight edits, run `gradlew build`); or write the tests: `Channel.decode` with a trailing byte must throw; `SyncService.receive` of an unregistered ID must not throw; a fixed byte string for `QualiaValues.STREAM_CODEC` and for `{format:1, values:{...}}`.
- **Where it ends:** **Fix now** (tests only; the code read correct). The synced and stored forms are exactly what the round's own test calls harder to change later, and they are the least tested part of either mod.

### 4. Two of Qualia's three saved forms carry no format number

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/AppliedEffects.java` (`CODEC`); `effect/KeptHealth.java` (`SERIALIZER`); `Qualia.java:115-119`; the contract, `knowledge/apis/suite-qualia.md`, "The format's version", and `knowledge/apis/suite-heddle.md`, "The public surface" ("A data format carries one whole-number version").
- **Claim:** `qualia:values` is saved as `{format: 1, values: {...}}`, but the two attachments 0.5.0 added are saved bare, so neither can change shape later without guessing which shape a save holds.
- **Evidence:** `AppliedEffects.CODEC` is `Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT)`: an entity saves `"qualia:effects": {"minecraft:regeneration": 0}` [read]. `KeptHealth` writes one tag, `{health: <float>}` [read]. A later `format` key in the first would itself parse as an effect ID (`minecraft:format`) in today's reader [inferred from `ResourceLocation.CODEC`].
- **Check:** `/data get entity <a mob under an h10 effect file> neoforge:attachments` on the headless server: no `format` under `qualia:effects` or `qualia:health`.
- **Where it ends:** **Fix now**: a format that is stored. No world outside the author's test worlds holds these yet, so wrapping both as `{format: 1, ...}` costs nothing today (the old bare form can be read once and rewritten, or dropped, since both are rebuilt by the next reconcile).

### 5. `gas` is a carrier a pack maker can write and nothing can ever read or write

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/Carrier.java` (`GAS`); `value/StackValues.java:30-35` (`carrierOf`); `QualiaCore.java:111-118,128-132`; `suite/qualia/docs/qualia-files.md:24,110`; the gameplan, "Shared services" (the medium passes a fluid stack).
- **Claim:** The medium interface hands gas over as a `FluidStack`, which Qualia classifies as `fluid` by its Java type, so a quale that lists `gas` and not `fluid` reads as its default and refuses every write, and no call exists by which Effluvia could say "this stack is gas" without naming Qualia.
- **Evidence:** `carrierOf` answers by `instanceof` alone; `read` returns the default and `Values.set` refuses when `!quale.carries(carrier)` [read]. `Medium.emit` and `MediumReading` carry `FluidStack` [read]. The docs say gas values "are kept by the gas mod (Effluvia) when it comes" [read], which is true of storage and silent on how any rule, carry entry or merge would then treat the stack as gas. The merger alone does work: `Values.merge` never asks the carrier kind [read].
- **Check:** A quale with `"carriers": ["gas"], "combine": "weighted"`; `/qualia` set on a fluid stack of it is refused; `qualia:quale` on a context whose fluid holds a stored value reads the default.
- **Where it ends:** **The author's call**, to make before Effluvia's port is designed (phase 3a) and better before a release, since `carriers` is a word in a stored file format: either `gas` means "a fluid stack the medium handed over" and Heddle's context says so (a mark on the context, set by the asker), or `gas` is withdrawn from 0.x and a gas quale lists `fluid`.

### 6. The second of the five shapes holds at the `api` and not behind it

- **Where:** `QualiaCore.read(Object, Quale)` and its callers: `recipe/DemandCheck.java:43`, `look/ItemPropertyValues.java:62`, `look/LookPlan.java:113,151`, `effect/Effects.java:286,462`, `life/Life.java:138`, `rule/QualeIs.java:101`, `rule/QualeQuantity.java:51`, `rule/SetQuale.java:213-228`, `compat/kubejs/QualiaReadScript.java:101-138`.
- **Claim:** "Every read of a quale's value goes through the context" is true of `QualiaApi`, but inside Qualia every read funnels through a function that takes no context, and two readers (a recipe ingredient's test and an item's model property) have no level or time to offer at all.
- **Evidence:** The grep above lists thirty read sites outside `QualiaCore`, none passing a `RuleContext` to the read [run: `grep -rn "core\.read(\|Values\.read(" suite/qualia/src/main/java`]. `Ingredient.test(ItemStack)` is the game's signature and has no level [read]; `DemandCheck`'s Javadoc makes a virtue of it ("no level, no player, no position, so the server and a client agree at any time") [read].
- **Check:** Read `QualiaCore.read`; try to write "a value that changes over time" (phase 3b) for an item quale and see which callers cannot supply the time.
- **Where it ends:** **Later (phase 3b)**, recorded now so it is not found then: a time-varying item value will be read at its stored figure by recipe ingredients, and that needs to be a stated rule, not a surprise. No change now.

### 7. Every living entity that joins a level is reconciled in full, files or no files

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:235-238` (`onJoin`), `:270-334` (`reconcile`), `:345-358` (`health`).
- **Claim:** `EntityJoinLevelEvent` runs `reconcile` for every living entity on every chunk load and spawn with no early exit when no effect file is loaded and the entity holds nothing of Qualia's.
- **Evidence:** `onJoin` filters only on side and `LivingEntity` [read]. With no files, `reconcile` still allocates two `LinkedHashMap`s, an `EffectWants`, an `ArrayList` and a plan, reads health twice, and in `health()` copies the maximum-health attribute's modifier set (`getModifiers()`), then does a `computeIfAbsent` and a remove on the particle map [read]. Not measured: the cost is small per entity; the point is that it is paid by every pack, including one with no effect files.
- **Check:** Count calls: a log line or a counter in `reconcile` while flying through loaded chunks with no `qualia/effect/` files in any datapack.
- **Where it ends:** **Fix now**, as a two-line guard (no files for the type, `attributesSeen` empty, no `qualia:effects` or `qualia:health` on the entity: return), or **later** if the builder's time is short; it changes no interface.

### 8. A channel that is not sent leaves the client on its old value with no sign, and three channels send whole files as text

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/sync/SyncService.java:102-117` and the `Manifest` record; `Qualia.java:249-257`; `Effects.java:127-131`.
- **Claim:** When a channel's value fails to encode or passes 1,000,000 bytes it is skipped, the manifest still lists it, and after a `/reload` the client goes on using the previous load's definitions, effect files or carry rules.
- **Evidence:** `send` logs and returns; the manifest carries every registered channel ID and a round number, not which channels were sent in the round [read]. `qualia:carry_files` sends every accepted carry file's JSON, uncompressed [read]; at a few hundred bytes a rule, a pack with one rule per graded recipe reaches the cap near three thousand rules [inferred from the contract's own figure of 160 to 440 definitions per 64 KiB].
- **Check:** A test channel whose value is 1,000,001 bytes: `/reload`, then `clientValue()` on a joined client still holds the old value; the manifest's list still names it.
- **Where it ends:** **Later** (before a public release): the manifest names the channels sent this round, and the client clears the rest. Splitting a large value is additive behind the same interface.

### 9. Client code that only a client proves

- **Where:** `suite/qualia/src/main/resources/qualia.mixins.json`; `client/mixin/*.java`; `compat/emi/client/QualiaEmiPlugin.java:145-163`; `client/ClientLook.java`; `compat/jade/`.
- **Claim:** The mixins are written to fail silent (`"required": false`, `"defaultRequire": 0`), which is right for a player and means a mistyped or drifted target compiles, builds, passes `check` and both headless runs, and does nothing.
- **Evidence:** The three mixins name their targets as strings (`renderLevel`, `getTeamColor()I`, the `renderToBuffer` and `getTextureLocation` descriptors) [read]; no annotation processor is configured in `suite/build.gradle` or `qualia/build.gradle` [read]; `tools/suite.js` rule 4 checks where mixin classes sit, not what they target [read]. `/qualialook status` reports at run time whether each handler has run, which is the right tool and needs a person. Also unchecked by anything automated: that the layer is added to each renderer; `RecolourTextures`' release at a resource reload (the contract says so itself); the EMI decorator against a real `EmiRegistry` (the first-load test passes it no recipes); the read of EMI's internal `WidgetGroup.widgets`; the Jade client registration; the client's half of each sync channel.
- **Check:** Change `getTeamColor()I` to `getTeamColour()I` in `LevelRendererMixin`. In the scratch copy it compiles and the build goes on to the tests [run: `node mutate.js drift`, which carries this edit]; that `check` and the headless runs also pass is [inferred] from reading rule 4, not run.
- **Where it ends:** **Fix now** for one cheap rule in `tools/suite.js check`: read each mixin's `@Mixin` class and every `method` and `@At(target)` string from the built class file and require that the member exists in the NeoForge-patched client class the build already has (`build/moddev/artifacts`). The rest is **later**: a client smoke run is the real answer and is its own piece of work.

### 10. The version ranges in `neoforge.mods.toml` promise more than was ever run

- **Where:** `suite/qualia/src/main/templates/META-INF/neoforge.mods.toml` (`neoforge` `[21.1,)`, `heddle` `[0.4,)`); `suite/heddle/src/main/templates/META-INF/neoforge.mods.toml`.
- **Claim:** Qualia declares it loads on any NeoForge 21.1 build, while it calls attachment sync (`AttachmentType.Builder.sync`) and several events that arrived during 21.1's life, and it has only ever been built and run on 21.1.265.
- **Evidence:** The ranges [read]; `sync(...)` at `Qualia.java:109` [read]. That the method is absent from early 21.1 builds is [inferred] from memory of NeoForge's history, not checked: the changelog is what would settle it.
- **Check:** Find the first 21.1 build with `AttachmentType.Builder.sync` and `GatherSkippedAttributeTooltipsEvent`; or simply start a bare server on an early 21.1 build.
- **Where it ends:** **Fix now**, one line each: state the build the mods were made on (`[21.1.265,)`) until a lower one has been run. Qualia's `[0.4,)` on Heddle is right for the Java it calls (no 0.5.0 method is used [run: grep]) and wrong for what its pages promise: `effects.md`, `rules.md` and `entities.md` give `health`, `light`, `time_of_day` and `heddle:outcome` as working examples, all Heddle 0.5.0's, and beside Heddle 0.4 each would answer as an unknown type's stand-in instead of failing to load [the documentation analyst, read]. So `[0.5,)` there, and the README's "Heddle 0.4 or later" with it.

### 11. A carry rule's `target` is one flat ID for recipes and processes alike

- **Where:** `knowledge/apis/suite-qualia.md`, "Carry rules"; `suite/heddle/src/main/java/dev/acemagex/heddle/api/MadeEvent.java` (`process`); `QualiaEmiPlugin.java:223`.
- **Claim:** A recipe `mypack:iron` and a stint sequence or process `mypack:iron` share one carry rule, since the rule is found by ID alone and there is one rule per target.
- **Evidence:** `MadeEvent`'s `process` is "an ID for what ran: the process, the stint's sequence, the recipe" [read]; the EMI plugin tells them apart only by whether a recipe of that ID exists [read].
- **Check:** Two things of one ID, one carry file: both are graded by it.
- **Where it ends:** **The author's call** (it is a word a pack maker writes): leave it and document the convention ("name processes apart from recipes"), or give `target` a kind before Stint and Hand and Hearth start posting notices in phase 2b.

## A stranger's trip hazards (the documentation analyst's findings, with the session's checks)

Found by a `model-router:analyst` that read only what a stranger has (the READMEs, `docs/`, the `api` Javadoc) and then checked each key against the readers. Its full list, 35 items with evidence, is in the round's shared notes folder as `B-112-fable-analyst-docs.md`. Each item below says whether this session read the cited lines itself.

### 12. A plain string in a look file's `name.text` is shown as written, though the page says it reads "as a quale file's `name`"

- **Where:** `suite/qualia/docs/look.md:125`; `look/LookReader.java:262-264` with `client/ClientLook.java:233-234`; `quale/QualeReader.java:183-184`.
- **Claim:** In a quale's `name` and `description` and in Heddle's `reason` a bare string is a translation key; in a look file's `text` the same string is literal, so a key written there is printed over the mob.
- **Evidence:** `QualeReader` makes `Component.translatable` of a string; `LookReader` hands `text` to `ComponentSerialization.CODEC` [both read by this session]. That vanilla's codec makes a plain string literal text is the analyst's [run: `javap` of the client jar], not rechecked here.
- **Check:** A look file with `"text": "mypack.look.silver_cow"`: the name tag reads the key.
- **Where it ends:** **Fix now**: one reading of a bare string across every file kind, since changing it after a release changes what existing files show. Which reading is **the author's call** only if the answer is not "a key, as everywhere else".

### 13. `look.md` says a levels quale's item property counts from 0; it counts from 1

- **Where:** `suite/qualia/docs/look.md:136`; `shape/LevelsShape.java:101-103`; `suite/qualia/src/test/java/dev/acemagex/qualia/look/ItemPropertyTest.java:40`.
- **Claim:** A model override written from the page fires one step low.
- **Evidence:** The page: "a level's position from 0"; `LevelsShape.read` returns the stored position, which the contract counts from 1; the test expects `2.0f` for a stored 2 [all read by this session].
- **Check:** Read the three lines side by side.
- **Where it ends:** **Fix now** (the page).

### 14. Rule settings are never checked for unknown keys, while every Qualia file refuses one

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/ConditionType.java` (Javadoc: "ignore what you do not read"); Qualia's five rule types; `suite/qualia/docs/qualia-files.md:96`.
- **Claim:** A misspelt or misplaced key in a rule is dropped in silence (the analyst's example: `number` on `qualia:set_quale_from_score`), and no pack maker's page says rules are the exception to "an unknown key is refused".
- **Evidence:** The Javadoc line [read by this session]; that no built-in or Qualia rule type checks is the analyst's reading [read by it, not rechecked].
- **Check:** `/heddle eval` a rule with a made-up key beside `type`: it answers as if the key were absent.
- **Where it ends:** **The author's call**, and the heaviest of the documentation items if the answer is "refuse": it is a rule every registered type would follow (a helper on `RuleReader` that a type hands the keys it read), so it is cheaper before Knack and Stint register theirs.

### 15. Names to settle before a release

- **Where:** `suite/qualia/docs/shapes.md:35` against `api/Shape.java:33`; `suite/qualia/docs/recipes.md`, `rules.md`; `compat/kubejs/QualiaScript.java` against `api/QualiaApi.java`; `suite/qualia/docs/entities.md:81`.
- **Claim:** Four places where one name means two things or a list is short: `shapes.md`'s reserved names leave out `stored` (in `Shape.RESERVED` since 0.8.0) [read by this session]; `qualia:quale` is both the Heddle quantity and the item ingredient; the script's `Qualia.set` takes a written value where Java's `QualiaApi.set` takes the stored number, and the script's `Qualia.qualia(carrier)` lists a carrier's values where Java's `qualia()` lists every declared quale; and the loot warning speaks of "the dying mob" where an unfocused outcome writes whatever entity the loot table hands over, a player breaking a block included [the last three read by the analyst].
- **Check:** Each is two lines side by side; the analyst's file gives them.
- **Where it ends:** `stored` in `shapes.md` and the loot warning's wording: **fix now** (pages). The two shared names: **the author's call**, since each is a word a pack maker writes.

### 16. Stale text

- **Where and claim:** Qualia's README says 0.8.0 where the jar is 0.8.1; `lacks` is missing from six lists of tests; Heddle's `rules.md` still describes Qualia 0.3.0 and speaks of "segment 2b"; `testing.md`'s count stops at 0.7.0's 219 (239 now); `look.md`'s config table lacks `recipe_viewer`; `scripts.md` says a script-generated quale is "not yet run" though the test world's H3 runs it; a `json` fence in `look.md:139` holds a `//` comment. [All read by the analyst; none rechecked.]
- **Check:** The analyst's file, items L-1 to L-13, each with its line.
- **Where it ends:** **Fix now**, as one documentation commit. Its ten "author's call" items (a `colour` that takes names in one file kind and only `#RRGGBB` in another; entity lists at the top of two file kinds and under `on` in two others; `-1` as an error return where a number quale can store -1; `/heddle eval` rounding to nearest where `/qualia rule` rounds down; a bare `quale: "purity"` in a recipe read as `minecraft:purity` and then never matching) are for the author as a batch.

Clean, by the analyst's two scripts: all 213 relative links in the 37 pages resolve, and every fenced JSON example's keys are ones its reader takes.

## Heddle's rule engine (the engine analyst's findings, with the session's checks)

Found by a `model-router:analyst` that read `rule/`, `script/`, `vanilla/`, `merge/`, `medium/` and the commands against the contract and `suite/heddle/docs/`, and ran mutants and probe tests in a scratch copy. Its full list, 17 findings with a section of promises checked and kept, is in the shared notes folder as `B-112-fable-analyst-heddle.md`.

### 17. Heddle reserves no setting names, and one Qualia rule type breaks on any key Heddle adds

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/rule/Reader.java:35` (`subject`, taken off before the type sees its settings since 0.4.0); `suite/qualia/src/main/java/dev/acemagex/qualia/rule/QualeIs.java:29,60-65`; `recipe/Demand.java:27`.
- **Claim:** A type is handed every key Heddle does not strip, `qualia:quale_is` treats every key outside `type, reason, quale, carrier` as its test and refuses a second, so the next key Heddle gives every rule (a description for a recipe viewer, a client mark for finding 2) turns each such rule into a read error unless Heddle remembers to strip it.
- **Evidence:** `OWN = Set.of("type", "reason", "quale", "carrier")` and the loop that takes any other key as the test [read by this session]. `subject` is the one name Heddle reserved, after the fact [read].
- **Check:** `/heddle eval condition {"type":"qualia:quale_is","quale":"x:y","at_least":1,"note":"hi"}`: "one test, not two".
- **Where it ends:** **Fix now**: a rule every mod must follow. Heddle names a reserved prefix or list now (the analyst suggests keys Heddle owns are stripped before `parse`, and says so on the registration page), so later keys cost nothing.

### 18. A type's `parse` runs on worker threads, in parallel, before the mod's own data, and no page says so

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/vanilla/HeddleLoot.java:111-118`; `rule/Bound.java:59-84`; `suite/heddle/docs/rules.md:307-337` ("Registering a type"), and `:81`, the page's one mention of a thread.
- **Claim:** Through the loot bridge a type's `parse` is called on vanilla's loot-loading executor, several at once, before that reload's reload listeners have run, and again after every script load on whichever thread next evaluates; `rules.md` tells a type's author none of it, nor that rules are evaluated on the level's thread.
- **Evidence:** `rules.md` names a thread once, for the random source [read by this session: grep]. The rest is the analyst's: `ReloadableServerRegistries.scheduleElementParse` goes through `supplyAsync` [read, bytecode]; the level's `LegacyRandomSource` throws when two threads race it [read, bytecode]; Qualia's own types already cope by checking late (`forReadCheck`), so its builder knew and the page does not pass it on.
- **Check:** A test type whose `parse` records `Thread.currentThread()`, read inside a loot table on the headless server: a `Worker-Main` thread, and a second parse after `/kubejs reload server-scripts`.
- **Where it ends:** **Fix now**, documentation only: the rule every type author must follow, stated where they register.

### 19. A merger is told nothing of where it runs

- **Where:** `suite/heddle/src/main/java/dev/acemagex/heddle/api/Merger.java`; `suite/qualia/src/main/java/dev/acemagex/qualia/Qualia.java:243-244` (`core.threadSet()`).
- **Claim:** `Merger.merge` gets no side, level or registries, so Qualia's merger picks the definitions by the calling thread, and NeoForge's `EffectiveSide` answers "client" for any thread outside the server's thread group: a single-player merge on a worker thread would read the client's definitions.
- **Evidence:** The call at `Qualia.java:244` [read by this session]; `EffectiveSide`'s rule [the analyst: read in FML's `loader-4.0.42.jar`]. Nothing merges off the server thread today [inferred].
- **Check:** Read the two lines; then finding 1.
- **Where it ends:** The same change as finding 1's "fix now" part: one new shape for `Merger` that carries a context. The analyst files it as the author's call; this session files it as **fix now**, because finding 1 forces the signature open anyway and two changes to it are worse than one.

### 20. More promises of Heddle's that no plain test would miss

- **Where:** `suite/heddle/src/test/`; `rule/BoundRules.java:122`; `rule/Builtins.java` (`chance`, `pick`); `vanilla/LootBridge.java` (the loop guard).
- **Claim:** Six mutants, each breaking one documented promise, pass all 116 of Heddle's plain tests; a control mutant (the guard against infinity removed) is caught by three.
- **Evidence:** [run by the analyst in its own scratch copy]: the unknown-type warning never fires; `chance` draws after reading its probability, and `pick` after its weights (the "draws exactly once, first" order a seeded rule depends on); an outcome runs on a client; `Outputs.focus` hands over every output; the loop guard's depth counter leaks. The outcome-on-a-client case has no test anywhere, plain or in the test world; the `Outputs.focus` case is expected to be caught by the test world's H6, which was not run with the mutant.
- **Check:** The analyst's `mutants.js` and `mutant-list.js`, described in its file; or write the six tests.
- **Where it ends:** **Fix now** (tests), with finding 3.

### 21. Smaller things in the engine

- **Author's call:** any mod may register the one merger for another mod's, or vanilla's, component type (first come, the second throws); `DataFormat` reads only the current format unless a mod sets `oldest`, where the contract's rule is "the current number and the one before" [the `oldest` builder read by this session]; inside an outcome focused on a named slot, later steps see the stack as it was when the focus began, which `RuleContext.focus`'s Javadoc states and no pack maker's page does.
- **Later:** a script type that evaluates a rule naming itself overflows the stack and the error reaches the caller [run, the analyst's probe test]; positional `Outputs.set` accepts null where a named slot refuses it; a Java type that throws breaks whatever asked, where a script type is contained; once-per-launch log flags hide a second, different failure; a set of warned predicate IDs keeps a closed world's registries alive; `rules.md:160` says scripts load after loot tables where KubeJS's source says before; the `api` never says which interfaces only Heddle implements (`RuleReader`, `RuleTypes`, `Mergers`, `Medium`, `SyncChannel`, the `Registrar`), so none can gain a method safely. That last one is a sentence in `package-info.java` and worth writing **now**.
- **Could not settle (the analyst):** whether Rhino lets two threads call one script function at once; nothing evaluates off the server thread today.

## Qualia's data logic (the Qualia analyst's findings, with the session's checks)

Found by a `model-router:analyst` that read the shapes, the quale, carry, life and effect code, the rule types and the script binding against the contract and `suite/qualia/docs/`, with probe tests and mutants in a scratch copy (239 plain tests pass there unchanged). Its full list is in the shared notes folder as `B-112-fable-analyst-qualia.md`. It reached findings 1 and 5 on its own, and adds to each:

- **To finding 1:** a merge is also order-dependent. Its probe blends levels 1, 2 and 3 in equal amounts pairwise and gets 1 or 2 by the order of the pours, where the shape's own combine over three inputs "rounds once" [run by the analyst]. Qualia can only offer that through an interface that takes more than two sides.
- **To finding 5:** the gas check at load guards nothing. A quale that lists only `fluid`, with `lowest` and no minimum share, loads, and it is what governs a gas stack the medium hands over: its probe merges 1 mB at 10 into 999 mB at 90 and gets 10 [run by the analyst]. So the one case the contract refuses on gas is reachable today by leaving `gas` out.

### 22. A stored value that a changed definition makes equal to the default still counts as stored

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/value/Values.java:54-56` (`isStored`) against `:48-51` (`read`, which lands the value).
- **Claim:** After a reload changes a quale's default, or shrinks its shape onto it, an old stack still shows a line for a value at the default, does not stack with a plain one, and passes "when stored" in effect and look files and `stored: true` in a recipe.
- **Evidence:** `isStored` asks only whether the map holds an entry; `read` lands the entry first [both read by this session]; the analyst's probe confirms the mismatch [run by it]. The contract: "a value equal to the quale's default is never stored".
- **Check:** A stack at 70 of a quale whose default is 10; change the default to 70 and `/reload`: the tooltip still draws the line, and the stack will not merge with a plain one until something writes it.
- **Where it ends:** **Later** (a pack maker's change of default is rare), but the fix is one line: `isStored` compares the landed value with the default. The stack itself cannot be cleaned without a write, which the docs should say.

### 23. Landing a computed number can fall one unit low when a negative part cancels

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/shape/Landing.java` (`floor`, `ULPS`).
- **Claim:** The guard against floating-point noise allows four units in the last place of the result, but the noise is as large as the last place of the operands, so a score or an offset that crosses a negative bound lands one stored unit below the exact answer.
- **Evidence:** `floor` compares `|v - rint(v)|` with `4 * Math.ulp(v)` [read by this session]. The analyst's runs: a `number` shape from -28 to 72, `fromScore(0.29)`, gives 0 where the exact answer is 1; an offset of +5.0 on -4.9 gives 0.0, not 0.1; about 0.1 to 0.2% of the cases it swept, only with a negative lowest value or with decimals [run by the analyst, in Java].
- **Check:** A plain test with those two cases.
- **Where it ends:** **Later**: it errs low, which the rounding rule tolerates, and only for shapes this pack does not yet declare. Worth a test now so the fix has a place to land.

### 24. Qualia can take off an effect it did not give

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/effect/Effects.java:377-391`; `suite/qualia/docs/effects.md` ("Qualia removes only what it gave").
- **Claim:** When an entity already holds an infinite instance of the effect at the same amplifier (`/effect give ... infinite`), Qualia's reconcile records it as its own, rewrites its cures, and removes it when the value no longer holds.
- **Evidence:** After `addEffect`, the code takes the top instance as Qualia's when it "is infinite and has the wanted amplifier", and the record is kept whenever any link in the chain matches that test [read by this session]. That vanilla's `MobEffectInstance.update` leaves such an instance in place is the analyst's [read, `javap` of the unpatched class; NeoForge's patched copy not checked].
- **Check:** `/effect give @e[type=cow,limit=1] regeneration infinite 0`, then give the cow a quale whose effect file grants regeneration at amplifier 0, then clear the quale: the command's effect is gone.
- **Where it ends:** **Later**, with the known milk limit beside it: both need to tell Qualia's instance from another's, and the docs' promise should carry the exception until then.

### 25. The `api` package shows Qualia's own wiring, and lacks what a filter screen needs

- **Where:** `suite/qualia/src/main/java/dev/acemagex/qualia/api/QualiaApi.java:299,311` (`install`, `Services`); `api/Quale.java:35,44,50`; `api/QualeChangedEvent.java`; `api/Shape.java`.
- **Claim:** A later mod can construct a `Quale` that skipped every refusal the loader makes, post a `QualeChangedEvent` nobody wrote, or implement `Services`; and a Create filter or a recipe viewer cannot list a levels quale's steps or a labels quale's labels, nor phrase a mod shape's tests, without naming internal classes.
- **Evidence:** The three public constructors and the public `install` and `Services` [read by this session: grep]; the gap in `Shape` is the analyst's reading [read by it].
- **Check:** From a scratch mod, `new Quale(...)` with a default outside its shape compiles.
- **Where it ends:** The first half is the same sentence as finding 21's last item (say which types only the mod itself makes or implements): **fix now**, in Javadoc. The second, a way to list a shape's written values, is an addition `Shape` will need before the Create filter (phase 2b at the earliest); it is a signature every registered shape implements, so as a default method it is **fix now** only if the builder has room, else **later** with that note.

### 26. Qualia's rule types and its two biggest classes have no plain test

- **Where:** `suite/qualia/src/test/`.
- **Claim:** `Life`, `Effects.reconcile`, `SetQuale.apply`, `QualeIs`, `QualeQuantity` and `QualiaCore.write` are reached only by the test world's rows on a headless server, and three of four mutants in the tested parts survive.
- **Evidence:** [run by the analyst]: surviving mutants are labels' groups no longer landed through `Values`, a merge reading unlanded values, and `pick` drawing more than once; a control mutant is caught. This session's eight network mutants (finding 3) passed the same suite.
- **Check:** The analyst's `mutate.js` and `mutants.json`, described in its file.
- **Where it ends:** **Fix now** for the three survivors' tests, with findings 3 and 20; the untested classes need the game's bootstrap, which is the open `unitTest` question already with the author.

Holding, by the analyst's read and probes: "a default is never stored" on every write path but finding 22's; the minimum-share arithmetic; each refusal at load; `on_death`; a spawn with no rule costs one lookup; **no handler runs per entity per tick**; `/reload` holds the server thread until it ends, so no tick sees new definitions with old rules. One static "log once" set, `RuleSupport.LOGGED`, is never emptied, as `DemandCheck.LOGGED` is not [the second read by this session]: a slow leak of strings over many reloads, **later**.

## Checked and found to hold

- **Order on the wire.** The definitions, effect files and carry rules are sent before the recipes both on joining and after `/reload`: `OnDatapackSyncEvent` is posted at `PlayerList.java:205`, the recipes packet at `:206`; in `reloadResources` the event is at `:902`, tags and recipes after [read, NeoForge 21.1.265's sources jar from the suite's own build]. So a recipe viewer that reloads on recipes finds the definitions already there.
- **A value saved by a newer Qualia.** An entity's attachment that fails to parse is skipped with a log line, not a crash (`AttachmentHolder.java:138`, the `catch` round the read) [read].
- **The demand marker is never saved.** `DataComponentPatch.CODEC` leaves transient components out when it encodes (`DataComponentPatch.java:46`) [read].
- **Heddle alone on a bare server.** It starts, stops cleanly, touches no client class, and the mod list is exactly `heddle, minecraft, neoforge`; its log line reads "7 condition, 18 quantity, 3 outcome types; 0 mergers; 1 sync channels" [run: `node tools/headless-test.js run --pack <root> --mods <root>/minecraft/mods --bare --extra-mod suite/heddle/build/libs/heddle-0.5.0.jar`, after checking no `java.exe` was running; report `2026-12-04T155756Z-bare`]. One gap beside it: `node tools/suite.js server --bare` always loads both jars (`tools/suite.js:514-519`), so nothing in the suite's own checks runs Heddle without Qualia; this run did it by hand. A second `--bare` call in `suite.js` with Heddle's jar alone would keep it true. **Later**, a tool change.
- **Qualia calls nothing of Heddle 0.5.0's Java**, so its `[0.4,)` is honest [run: grep for `entityUntilRemoved`, `blockSubject`, `Subject.block`].

## Runs

- `node tools/agy.js status` before each long step.
- `node drift.js` (scratch): finding 1's figures.
- `node mutate.js net` (scratch): finding 3. A copy of `suite/` with eight edits; `gradlew build` exit 0 in 28 s.
- `node mutate.js drift` (scratch): findings 1 and 9. A copy with `DriftScratchTest` added and one mixin target mistyped; the copy compiles, and the two scratch tests fail as finding 1 says.
- One headless run: a bare dedicated server with Heddle's jar alone ("Checked and found to hold"). The tool's scratch server folder had its 164 pack jars taken out for it, as a bare run does; the next full run copies them back.
- No full headless run: none of the findings above is settled by one, and finding 4's check is left for the builder's failing test.

## The three things to fix before anything else

1. **Open `Merger` once.** Decide what repeated merging should do (finding 1), then give a merger more than two sides, a context with a random source, and the kind of carrier (findings 1, 5 and 19), before Hand and Hearth or Effluvia implements or calls it.
2. **Write Heddle's contract with a type's author.** Which setting names are Heddle's (finding 17), which threads call `parse` and evaluate (finding 18), whether a rule answers on a client (finding 2), whether an unknown key is refused (finding 14), and which interfaces only Heddle implements (finding 21). Qualia works because its builder knew these; the next five mods' builders will read only the page.
3. **Pin the forms that are stored and synced.** A format number on the two bare attachments (finding 4), fixed-bytes tests for the wire and saved forms (finding 3), the surviving mutants' tests (findings 20 and 26), and a build check of the mixins' targets (finding 9).

## What could not be checked, and why

- **Anything a client draws or receives.** No client was started: the author's game is theirs, and every automated run here is a server. Findings 2 and 9 say what a client would show.
- **Finding 10's first NeoForge build.** It needs NeoForge's changelog, which was not fetched.
- **Whether a vanilla client can join a server that has only Heddle.** The `heddle:sync` payload is registered as required (`SyncService.java:82`), and Heddle adds loot condition and function types to vanilla registries; whether NeoForge then turns a vanilla client away was not run.

## Are these two mods ready to have five more built on them?

Nearly, and the gap is narrower than the size of the code suggests. The code is careful: failure paths are thought through, every promise the analysts could probe about defaults, shares, refusals and reload order held, the order on the wire is right, and the build's rules do what they claim. Nothing found here is wrong behaviour a player of this pack would meet today, except the documentation slips of findings 12 and 13. What is not ready sits exactly where the next mods touch, and it is of one kind: things Qualia's builder knew and Heddle never wrote down or put in a signature. A merger cannot be told how many sides, which carrier, which side or what random source (findings 1, 5, 19); a type's author is not told which keys, threads and sides are theirs (findings 2, 14, 17, 18); two saved forms have no number (finding 4); and the forms on the wire are held in place by nothing but reading (finding 3). Each is cheap this week and a breaking change once a second mod is written against the present shape. With the three fixes above made, Knack and Stint can start on Heddle as it is. Effluvia and Hand and Hearth's vessels should not be designed until the author has answered finding 1, since "what does a blend store" is the one question here that no builder can settle.

## Second pass (2026-12-04): Gemini's 19 findings, answered

Gemini's blind first pass is `reference/research/2026-12-04-phase1-review-gemini.md` (commit `ba17cdea`). Its findings are named G1 to G19 here; this note's own keep their numbers 1 to 26. Gemini's answer to this note's findings was not opened. Marks as above; "sources jar" is NeoForge 21.1.265's, `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`, the game's code as the suite's own build decompiled it. No build or server was run in this pass: each disputed point was a fact about the game's code, and the sources settle those more directly than a run. The session's 5-hour meter stood at 81% when the pass began, so nothing was read twice.

### Each of Gemini's findings

- **G1 (EMI pages race ahead of the sync packets; the viewer hook leaks): amend. The race is refuted; the leak is confirmed.** Gemini inferred that recipes are queued before `OnDatapackSyncEvent`. The sources say the opposite: on joining, the event is posted at `PlayerList.java:205` and the recipes packet is sent at `:206`; in `reloadResources` the event is at `:902`, tags at `:903`, recipes after [read, sources jar]. Heddle's payload is handled on the main thread (`PayloadRegistrar.java:29`: `thread = HandlerThread.MAIN`, and Heddle's registrar does not change it) [read], so the three channels are decoded before the recipes packet is, and EMI's worker, which starts on recipes, finds them. Nothing in either mod calls `SyncChannel.push` [run: grep], so there is no later arrival without recipes behind it either. What stands: the pages are built once per EMI reload, so a future `push` would leave them stale, and `ClientLook.loggedOut` does not clear `ViewerReport.hook` (a `volatile` static holding the last `RecipeIndex`) [read]. **Ends:** withdrawn for the race; **fix now**, one line, for the hook; the order deserves the test this note's finding 3 asks for, since it is held by one line of NeoForge's.
- **G2 (`gas` is a dead end; the medium has no `drain`): confirm, the same fault as 5.** Its two refusals (`CarryReader` refusing a fluid selector for a gas-only quale, `RuleSupport` refusing `"carrier": "gas"`) were not reread here; they agree with what 5 and the Qualia analyst found. The `drain` point is new and right as a fact: `Medium` and `MediumEngine` have `emit`, `read` and `simulating` only [read]. **Amend where it ends:** a `default` method on `MediumEngine` can be added in phase 3b without breaking an engine, so `drain` is **later**; the meaning of `gas` is **the author's call**, as in 5.
- **G3 (no typed slot on `RuleContext`): amend.** The first pass weighed this and let it go, on "the owning mod registers the answer and reads its own state". Gemini's Hand and Hearth case changes that: a process settled in memory over unloaded ticks holds a state that differs from the block entity at the position, so a rule type cannot find it through the world. That is a real need no present field meets. But `RuleContext` is a final class made by a builder; a `ContextKey<T>` is an addition no registered type has to implement or notice. **Ends:** **later** (phase 2b, with Stint's `target`), not "fix now" by the round's test, unless the builder is already in `RuleContext` for finding 1's context on `Merger`, in which case do both at once.
- **G4 (`Lines.shapeSummary` overflows, and assumes an unordered shape is a bit set): confirm.** `s.max() - s.min() < 8` is `int` arithmetic, and the loop that follows runs from `min` to `max` [read, `Lines.java:140-141`]; with bounds 3,000,000,000 apart the difference wraps negative and the loop is entered. The unordered branch reads `max()` as a mask of 31 bits [read, `:135-139`], which is `LabelsShape`'s private form and no part of `Shape`'s contract. Reached from the EMI info page and nowhere a server test goes. **Ends:** **fix now**: `long` arithmetic is one line; the summary belongs on `Shape` as a default method, which joins finding 25's "a way to list a shape's written values".
- **G5 (`reapplyItems` removes while iterating): refute.** `AttributeInstance.getModifiers()` is `return ImmutableSet.copyOf(this.modifierById.values());` [read, sources jar, `AttributeInstance.java:60-62`]: the loop walks a copy, and `removeModifier` cannot disturb it. Gemini marked the live view as inferred and asked for this check. **Ends:** **withdrawn.** Its side observation is fair and separate: H10 takes the helmet off before the reload pass, so two of Qualia's modifiers on one attribute is a case no test holds. **Later**, a test row.
- **G6 (`vanillaChecks` skips F1, the camera entity and riders for a mob on a team): amend. The code is the game's own; the page is wrong.** `LivingEntityRenderer.shouldShowName` returns from inside the same team switch, before its own `renderNames()` line (`LivingEntityRenderer.java:246-261`) [read, sources jar], and `ClientLook.vanillaChecks` copies it case for case. So a teamed mob's vanilla name tag behaves the same way. `look.md:128` promises more than the game does. **Ends:** **fix now** for the sentence in `look.md`; whether Qualia should be stricter than vanilla is **the author's call**.
- **G7 (`subject` is not in `Shape.RESERVED`): confirm; one case of 17.** `Reader` takes `subject` off before any type sees its settings [read], so a shape test of that name could never arrive. Add it with `stored` (finding 15), and let `Shape.RESERVED` take Heddle's reserved names from Heddle once finding 17 gives it a list. **Fix now.**
- **G8 (`DemandCheck` never asks whether the quale sits on the carrier; its cache is a plain array): confirm the first, amend the second.** `passes` goes from "is it declared" straight to the test [read, `DemandCheck.java:58-76`], and `QualiaCore.read` answers the default for a kind the quale does not list [read], so `at_most` or `stored: false` on an entity-only quale passes every stack, where every file reader refuses the mismatch. New to this round. The array: each slot holds an immutable record whose fields are final, and a lost write is recomputed to an equal value, so the race is benign under the memory model [inferred]; an `AtomicReferenceArray` costs nothing if the builder is there. **Ends:** **fix now** for the carrier check (one log line per load, and the requirement fails, as for an undeclared quale).
- **G9 (a stored value equal to a changed default; `set` on an empty stack): confirm, the same fault as 22, and this note's 22 moves.** It adds that `QualiaCore.values` writes `true` for "stored" without asking [read, `QualiaCore.java:182`], so the formatter draws the line. On the empty stack: `StackValues.set` has no empty check [read], and `ItemStack.set` is `return this.components.set(...)` with none either [read, sources jar, `ItemStack.java:689-691`], so `QualiaApi.set(ItemStack.EMPTY, ...)` writes into the game's one shared empty stack and reports success. Reads of an empty stack go through an empty map, so nothing shows it, which is the reason to refuse it. **Ends:** **fix now** for both: Gemini is right that 22 is a broken promise with a one-line cure, and "later" in the first pass undersold it.
- **G10 (a quale's effect hidden under a stronger potion comes back for good): confirm.** `effectStep` keeps the record and does nothing while Qualia's instance is under another [read, `EffectPlan.java:237-249`], and Qualia listens to no mob-effect event [read, `Qualia.java:193-205`], so when the potion ends nothing reconciles until the next write, join or reload. It is the mirror of the known milk limit and not the same case. **Ends:** **fix now**: wrong behaviour a player can meet (a cleared quale leaves an infinite effect), and the listener is guarded by one attachment lookup. It should take finding 24 with it, since both are about telling Qualia's instance from another's.
- **G11 (`breed` and `spawned` change the caller's builder; `Services` and `install` are public): confirm both.** `Life.breed` and `runSpawn` call `position`, `entity`, `actor` and `noSubject` on `base` itself [read, `Life.java:107-109,200-203`], and the Javadoc says only that its random source and subjects "are kept". The second half is finding 25's first half and 21's last item. **Ends:** **fix now**: taking a built `RuleContext` and calling `toBuilder()` is a public signature, cheapest before a second mod calls it.
- **G12 (pairwise mergers; missing hooks for later mods; two script faults): confirm.** The merger half is finding 1 with 19; its `min_share` example (two small portions that each look like half in the first pair) is a third way the same shape goes wrong, beside the drift and the order. `QualiaScript.json` turns a Boolean into the text `"true"` [read, `QualiaScript.java:416-426`]: **fix now**, one line. That `Qualia.carry` refuses a map of named outputs was not reread. The rest (`Outputs` cannot gain a stack, no `QualiaApi.test`, no nested-stacks service) is **later**, as Gemini says.
- **G13 (one entry per quale; `number` then `through` clamps first; an identity map of outputs): confirm the first two as facts, not reread the third.** "One entry per quale" is `CarryReader.java:124` [read]; whether two entries may write disjoint outputs is **the author's call**, as Gemini says. `fromNumber`, then `land`, then `through` is the order in `Life.runEntry` [read, `Life.java:128-133`], and the contract says a number is "held in its bounds" on the way in; that `through` then sees the held value is a consequence nobody chose. **Ends:** **the author's call** for that too (a formula can do its own offset before landing), not "fix now": it changes what an existing file computes.
- **G14 (info pages leave out `"*"` and slot selectors and over-attach tags): confirm.** `items(e.to())` handles `ID` and `TAG` and drops the rest [read, `QualiaEmiPlugin.java:277-290`]. Its cure, the recipe's own result, is the right one. That Multiblocked2 has EMI pages with no backing recipe is its own jar read, not rechecked. **Fix now**, with G4's test, since both live in code the first-load test never reaches.
- **G15 (unknown keys in rules are dropped): confirm, the same fault as 14.** Gemini's examples make the case better than this note's did: `{"type": "clamp", "low": 0, "high": 10}` clamps nothing, and a misspelt `carrier` in a loot table writes the mob. It ends "fix now"; this note ended "the author's call". They are not far apart: refusing is a rule a pack maker meets, so the author says yes or no, and if yes it is fix-now work of the kind finding 17 describes. This note's recommendation is to refuse.
- **G16 (single-player and dedicated servers differ; leaks; flags; the reload window): four items, four answers.** The tooltip formula is finding 2, found the same way and confirmed. The once-per-launch flags and the kept registries are finding 21's "later" items, confirmed. "Cache thrashing" of Heddle's one reader slot: **refute as a cost**: `Reader` holds a lookup, a registries reference and three codecs [read, `Reader.java:37-41`], so making one is cheap; that the slot keeps a closed world's registries reachable until the next world is true and small. The sticky reload window: **withdrawn as a finding**: `ReloadCommands`' own Javadoc states it and why it is harmless ("which only defers read-time checks") [read]; a rule is then checked at its first answer.
- **G17 (client hot paths): confirm, and it fills a gap in this note.** The first pass read `LookPlan.plan` being made in `textureFor`, `tintFor`, `layer` and `onNameTag` (`ClientLook.java:384,426,451,502`) and did not write it down as a finding; finding 7 covers only the server's side. Gemini's ordering fact is right: `getRenderType` asks for the texture on its first line, before it looks at visibility (`LivingEntityRenderer.java:143-151`) [read, sources jar], so an invisible mob with no outline has a texture made for it and a mark pushed that nothing takes; the mark is cleared at the next frame's start [read, `ClientLook.frame`]. The `w * h` overflow needs a width and height near 2^32 in a PNG header, which no decoder would then allocate; not reread. **Ends:** **later** for all of it except a per-frame plan cache, which is small and **fix now** only if someone measures a cost; none was measured by either reviewer.
- **G18 (the pages): confirm; the same as 12, 13, 15 and 16.** New and confirmed: Qualia's `en_us.json` holds 11 keys, while the code names 21 distinct keys through `translatableWithFallback` [run: count], so every 0.8.0 line draws from its fallback and a translator cannot see it. Its point that an attribute entry with no `when` always applies, where every other entry applies when stored, is the documentation analyst's author's-call item A-3. **Fix now** for the language file; a line in `tools/suite.js check` comparing the two would keep it true.
- **G19 (blind spots in the tests and the build's rules): confirm, with one item already settled.** Heddle alone on a bare server was run in the first pass and holds ("Checked and found to hold"); both notes ask for the same second `--bare` call. The first-load test reaching no page code is right and is why G4 and G14 went unseen. `Heddle.java:16` does import `client.HeddleClient` from common code [read]; that rule 4 lets a mod's common code name its own `client` package was not rechecked in `tools/suite.js`, and if so it belongs with finding 9's check. The Jade tank asked with a null side only was not reread.

### The same fault under two numbers

| This note | Gemini | Where they differ |
|---|---|---|
| 1, 19 | G12 (mergers) | Same shape, three symptoms: drift under repeated merges (1, run), order (the Qualia analyst, run), `min_share` judged pair by pair (G12). G12 offers `mergeAll` with a pairwise default; this note also wants a context and the carrier kind in the same change |
| 2 | G16 (formulas) | The same |
| 5 | G2 | G2 adds `drain`; this note ends that part "later" |
| 9, and Heddle alone | G19 | G19 adds rule 4 and the first-load test; this note adds the mixin targets |
| 12, 13, 15, 16 | G18 | G18 adds the language file |
| 14 | G15 | "The author's call" here, "fix now" there; see G15 |
| 17 | G7 | G7 is one name; 17 is the missing list |
| 21 (flags, kept registries) | G16 | The same, "later" in both senses |
| 22 | G9 | G9 adds the empty stack; 22 moves to "fix now" |
| 24 | G10 | Two sides of one weakness: taking off another's effect (24), leaving Qualia's own on (G10) |
| 25, 21's last item | G11 (`Services`) | G11 adds the changed builder |

Only in Gemini's note, and standing after this pass: G3 (as "later"), G4, G8's carrier check, G10, G11's builder, G12's script Boolean, G13 (the author's), G14, G17, G18's language file. Only in this note: 3 and 20 and 26 (what the tests would miss, each shown by running mutants), 4 (two saved forms with no format number), 6, 7, 8, 10, 11, 18, 23.

### What changes in this note's own findings

- **22 moves from "later" to "fix now"** (G9): it is a promise broken by one comparison.
- **None is withdrawn.** "Checked and found to hold: order on the wire" stands and is the evidence against G1's race.
- **The verdict stands, with more in the builder's pile.** Gemini found real faults this note missed, mostly in client and recipe-viewer code that no server run reaches (G4, G14, G17) and in single functions (G8, G10, G11, the script Boolean). They are small and local. The three things to fix first are unchanged, and the two notes name the same first one: the interfaces later mods implement.

### What Gemini's note brought to mind

- **`QualiaApi.set` on `ItemStack.EMPTY` writes into the game's shared empty stack** (under G9). Worth a refusal in `StackValues.set` and a test row, since nothing reads it back.
- **Where the two notes disagreed on a fact, the fact was in the game's code and Gemini could not read it** (G1's packet order, G5's modifier set, G6's name-tag rule). Each time it said "inferred" and gave the check. For the ledger: an inferred claim about vanilla or NeoForge is cheap to settle from the sources jar the build already makes, and the builder should do that before writing a fix for one.
- **The first-load test of the EMI plugin proves less than its name says.** With real definitions, two recipes and two carry rules handed to `pages`, it would have caught G4 and G14; it is the one client test that could be made to reach that code without a client.

### Runs in this pass

- Reads of the sources jar, extracted to the scratchpad: `PlayerList`, `AttributeInstance`, `LivingEntityRenderer`, `PayloadRegistrar`, `ItemStack`.
- `grep` for callers of `SyncChannel.push` (none) and a count of translation keys named in Qualia's code (21) against its language file (11).
- Not rechecked, and said so above: G2's two refusals, G12's named outputs in `Qualia.carry`, G13's identity map, G14's Multiblocked2 pages, G17's PNG header, G19's rule 4 and the Jade tank's side.
