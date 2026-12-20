# Phase 1 review round: the ledger (2026-12-04)

A research note kept by the plan's session (Claude Code f6861012), backlog item B-112. It merges the two reviewers' notes into one list. It decides nothing that is the author's: those rows are in section 2 and wait.

**Under review:** `main` at `a1b69782`, Heddle 0.5.0 and Qualia 0.8.1.

**The notes, kept unedited:**

| Short name | File | What |
|---|---|---|
| F1 to F26 | `2026-12-04-phase1-review-fable.md`, lines 1 to 274 | the Fable 5.2 reviewer's blind first pass, several findings shown by runs |
| G1 to G19 | `2026-12-04-phase1-review-gemini.md` | Gemini Neon XHigh's blind first pass, read-only |
| Fable on G | `2026-12-04-phase1-review-fable.md`, "Second pass" | a verdict on each of G1 to G19, from the game's sources |
| Gemini on F, N1 to N3 | `2026-12-04-phase1-review-gemini-pass2.md` | a verdict on each of F1 to F26, three new findings, changes to its own |

**How this ledger was made.** The plan's session read the Fable note and Gemini's second pass in full, and Gemini's first pass through its headings and through both second passes' accounts of each finding; it did not reread the code. Where the two reviewers agree, the row says so. Where they differ, section 5 says how it was settled and by what rule (a fact: by the cited line or a run; scope: by the plan's session; taste or a word a pack maker writes: by the author).

**One slip in blindness.** The Fable reviewer appended its second pass to the file Gemini's second run was reading. Gemini's run noticed the new section mid-run and says it used none of it. Its verdicts on F1 to F26 do not lean on that section in anything read here. In the next round each pass gets a file of its own.

**After one exchange nothing is disputed as a fact.** The three facts Gemini had marked "inferred" (G1's packet order, G5's modifier set, G6's name-tag rule) were settled from NeoForge 21.1.265's sources jar, in the way Gemini's own note asked. No second exchange was run.

## 1. Fix now: agreed by both reviewers (the builder's rows)

Each row is worked test first: the failing test or check is written, seen to fail, then the fix. Rows marked **(sketch)** change a public signature: the builder writes the new signatures on paper first, both reviewers read them, and only then is it built.

### 1a. Heddle's contract with a type's author

| Row | What | From | Test or check first |
|---|---|---|---|
| H1 **(sketch)** | `Merger` opened once: more than two portions in one call, a context (side, registries, a random source, the kind of carrier). What a blend then stores is A1 and is not built until answered | F1, F19, G12 | `DriftScratchTest`'s two cases kept as plain tests of whatever A1 decides; a merge off the server thread reads the server's definitions |
| H2 **(sketch)** | Heddle reserves its setting names: every key Heddle owns is taken off before a type's `parse`, the list is public in `api`, and `Shape.RESERVED` and `Demand.NOT_TESTS` take it (with `subject` and `stored`) | F17, G7, F15 | `qualia:quale_is` with one test and a Heddle-owned key beside it reads without error |
| H3 | `rules.md`, "Registering a type", and the three `*Type` Javadocs say which threads call `parse` (loot workers, in parallel, before the mod's reload listeners, again after a script reload) and that rules are evaluated on the level's thread | F18 | a test type recording its thread, read in a loot table on the headless server |
| H4 | `package-info.java` and each interface's Javadoc say which `api` interfaces only Heddle implements; the same for Qualia's `Quale` constructors, `QualeChangedEvent`, `Services` and `install` | F21 (last item), F25, G11 | reading |
| H5 **(sketch)** | `SyncChannel` tells its subscribers when the client's value is cleared (a clear callback or an update that may be empty) | N1 | `SyncService.clearClient()` notifies a subscriber |
| H6 **(sketch)** | `QualiaApi.breed` and `spawned` no longer change the caller's `RuleContext.Builder` | G11 | a builder passed in is unchanged after the call |
| H7 **(sketch)** | `Shape` gains default methods to list or summarise its written values, so no caller casts to `LabelsShape` or assumes a bit set | F25, G4 | a test shape that is unordered and not a bit set summarises correctly |

### 1b. Stored and synced forms

| Row | What | From | Test or check first |
|---|---|---|---|
| S1 | `qualia:effects` and `qualia:health` are saved as `{format: 1, ...}`; the old bare form is read once or dropped (both are rebuilt by the next reconcile) | F4 | `/data get entity` on the headless server shows `format`; a bare save still loads |
| S2 | Plain tests for `SyncService`, `SyncPayload` and `Channel`: a trailing byte refused, an unknown channel harmless, the size refusal, clearing on logout, the manifest's order; fixed byte strings for `QualiaValues.STREAM_CODEC`, `{format:1, values}` and `NETWORK_FORMAT` | F3 | the Fable reviewer's eight network mutants each fail a test |
| S3 | Tests for the six Heddle mutants that survive (the unknown-type warning, `chance` and `pick` drawing first and once, an outcome on a client, `Outputs.focus`, the loop guard's counter) | F20 | each mutant fails |
| S4 | Tests for the three Qualia mutants that survive (labels' groups landed through `Values`, a merge reading unlanded values, `pick` drawing once) | F26 | each mutant fails |
| S5 | On logout the client drops `Effects.client`, `Definitions.client`, `ClientCarry.view` and `ViewerReport.hook` | N1, G1 (what stands of it) | plain test of the logout path where one can be written; else `/qualialook status` after a rejoin |

### 1c. Qualia's behaviour

| Row | What | From | Test or check first |
|---|---|---|---|
| Q1 | `Lines.shapeSummary` uses `long` arithmetic (bounds 3,000,000,000 apart no longer loop) | G4 | plain test with wide bounds |
| Q2 | A recipe demand on a quale that does not sit on the ingredient's carrier fails and logs once per load, as an undeclared quale does | G8 | `at_most` on an entity-only quale no longer passes every stack |
| Q3 | `isStored` compares the landed value with the default, and `QualiaCore.values` asks it; `StackValues.set` refuses an empty stack | F22, G9 | a stack holding an explicit default entry shows no line, stacks with a plain one, and fails `stored: true` |
| Q4 | A quale's infinite effect hidden under a stronger timed potion is reconciled when that potion ends | G10 | headless row: quale cleared while hidden, potion expires, the effect is gone |
| Q5 | `QualiaScript.json` keeps a Boolean a Boolean | G12 | plain test |
| Q6 | EMI info pages take a carry rule's targets from the recipe's own result, so `"*"` and slot selectors are not dropped and a tag is not over-attached; `EmiPluginFirstLoadTest` is handed real definitions, two recipes and two carry rules | G14, G19 | the widened first-load test fails before the fix |
| Q7 | `DemandWalker` treats a node as an ingredient only when it has `require` and `items` or `fluids` | N2 | a recipe JSON holding a Heddle `qualia:quale` quantity is not counted as a failed recipe |
| Q8 | `Demand.read` refuses a quale written without a namespace, or in `minecraft:` or `qualia:` | F16 (Gemini's amendment) | `"quale": "purity"` is refused at load with a line saying why |
| Q9 | `Effects.onJoin` returns at once for an entity with nothing of Qualia's when no effect file covers its type (in `onJoin`, where the four conditions suffice) | F7, with Gemini's refinement | a counter shows no reconcile with no effect files loaded |

### 1d. The build's checks and the pages

| Row | What | From |
|---|---|---|
| B1 | `tools/suite.js check` reads each mixin's target class, `method` and `@At(target)` from the built class file's annotations and requires each to exist in the NeoForge-patched client class; a mutant with a mistyped target must fail it | F9 |
| B2 | `neoforge.mods.toml`: `neoforge` `[21.1.265,)` in both mods, `heddle` `[0.5,)` in Qualia, and the README's "Heddle 0.4 or later" with it | F10 |
| B3 | Qualia's `en_us.json` gains the 10 keys the code names and the file lacks (11 of 21 today); `check` compares the two | G18 |
| B4 | Pages corrected to match the code: `look.md:136` (levels count from 1); `look.md:128` (the name tag follows vanilla's own team rule); `shapes.md:35` (`stored` and `subject` reserved); the loot warning's "the dying mob"; `effects.md`'s "removes only what it gave" gains its exception (F24); every stale item of F16's list; `recipes.md`, the 0.8 sketch's section 15 and `testing.md` on the demand marker and on when the test gate comes out | F13, G6, F15, F16, F24, G18, known before the round |
| B5 | `tools/suite.js server --bare` also starts Heddle with no Qualia | F's "Heddle alone", G19 |

## 2. The author's calls (nothing here is built until answered)

| # | The question | From | The reviewers' lean |
|---|---|---|---|
| A1 | **What does a repeated `weighted` blend store?** Today 200 pours of 10 mB at 90 into 1,000 mB at 70 stay at 70, and a cloud of mean 70 evens out to 50. The cures: a remainder kept by the holder (a vessel or a gas cell) so stacks stay exact; rounding at random in proportion to the remainder, which reverses "a merge has no random source"; or accepting the drift and saying so | F1 | none agreed; H1 is shaped to allow any of the three |
| A2 | **Is a rule ever evaluated on a client?** Either each type says whether it can answer there and Heddle says so when it cannot, or never, and Qualia's tooltip takes the server's figure | F2, G16 | both: must be settled before Knack and Stint; neither picks |
| A3 | **What does `gas` mean as a carrier?** Either "a fluid stack the medium handed over", marked in the context by the asker, or `gas` is withdrawn from 0.x and a gas quale lists `fluid` | F5, G2 | before Effluvia's port is designed |
| A4 | **Does a rule refuse a key it does not know?** Today `{"type": "clamp", "low": 0, "high": 10}` clamps nothing and says nothing | F14, G15 | both: refuse. If yes it joins H2 |
| A5 | **Does a carry rule's `target` say what kind of thing it names?** Today a recipe and a process of one ID share one rule | F11 | before phase 2b |
| A6 | **Two names that mean two things:** `qualia:quale` is both the Heddle quantity and the item ingredient type; a script's `Qualia.set` and `Qualia.qualia` take and list different things from Java's | F15, N2 | rename or keep; Q7 removes the fault either way |
| A7 | **A bare string in a look file's `name.text`:** a translation key, as in every other file kind, or literal as today | F12 | both: a key |
| A8 | **Carry rules:** may two entries for one quale write to different outputs; and should `through` see a number before or after it is held in its bounds | G13 | the author's; the second changes what an existing file computes |
| A9 | **A batch of small ones:** `colour` takes names in one file kind and only `#RRGGBB` in another; entity lists sit at the top of two file kinds and under `on` in two; `-1` as an error return where a number quale can store -1; `/heddle eval` rounds to nearest where `/qualia rule` rounds down; an attribute entry with no `when` always applies where every other entry applies when stored; any mod may register the one merger for another's component type; `DataFormat` reads only the current format unless a mod sets `oldest`; whether Qualia's name tag should be stricter than vanilla's | F16's batch, F21, G6, G18 | as a batch, when convenient |

Still open from before the round, unchanged: American spellings in the mods' files, a licence, `ModDevGradle`'s `unitTest`.

## 3. Later (recorded so it is not found again)

| What | From | When |
|---|---|---|
| A value that changes over time is read at its stored figure by recipe ingredients, the one reader with no level or time | F6, scoped by Gemini | phase 3b |
| The manifest names the channels sent this round and the client clears the rest; large values split; `qualia:carry_files` warns past 64 KiB as the other two channels do | F8, N3 | before a public release |
| `MediumEngine.drain` as a default method | G2 | phase 3b |
| A typed slot on `RuleContext` for a mod's own state (a process settled in memory differs from the block entity at the position) | G3 | phase 2b, or with H1 if the builder is already in `RuleContext` |
| `Landing.floor` can land one unit low when a negative part cancels (a regression test now is welcome) | F23 | when a shape with a negative bound is declared |
| Qualia adopts and later removes an infinite effect it did not give | F24 | with the milk limit; the page's exception is B4 |
| Client hot paths: `LookPlan.plan` made up to four times a frame, a texture made for an invisible mob | G17 | when a cost is measured; none was |
| Once-per-launch log flags, a warned-ID set and a reader slot that keep a closed world's registries reachable; two "log once" sets never emptied | F21, G16, F26 | later; welcome now if the builder is in the file |
| A script type that names itself overflows the stack; positional `Outputs.set` accepts null; a Java type that throws breaks its asker | F21 | later |
| Hooks later mods will want: `Outputs` gaining a stack, `QualiaApi.test`, a nested-stacks service, named outputs in `Qualia.carry` | G12 | with the mod that needs each |
| H10 never holds two of Qualia's modifiers on one attribute through a reload; the Jade tank is asked with a null side only | G5's side note, G19 | test rows, later |
| A client smoke launch for the suite's mods | F9 | its own piece of work (a seed in `knowledge/ideas.md`) |

## 4. Withdrawn or refuted

| Finding | Why | Settled by |
|---|---|---|
| G1, the race (EMI pages ahead of the sync packets) | `OnDatapackSyncEvent` is posted before the recipes packet on join and on reload (`PlayerList.java:205-206`, `:902-904`), and the payload is handled on the main thread | the sources jar; Gemini withdrew it |
| G5 (`reapplyItems` removes while iterating) | `AttributeInstance.getModifiers()` returns an immutable copy | the sources jar |
| G6 as a code fault | `vanillaChecks` copies vanilla's `shouldShowName` case for case; what is wrong is the page (B4) | the sources jar |
| G16's sticky reload window and "cache thrashing" | stated in `ReloadCommands`' own Javadoc; the reader costs nothing to make | reading; Gemini moved it to later |
| F21's claim that no pack maker's page states the focus rule | `suite/heddle/docs/rules.md:75` states it | Gemini's read |
| F25's check as written | `new Quale(...)` with a default outside its shape throws; what it lets past are the loader's other refusals | Gemini's read |

## 5. Where the two differed, and how each was settled

| Point | Fable | Gemini | Settled as | By |
|---|---|---|---|---|
| F22 / G9 | later | fix now | fix now (Q3) | the Fable reviewer moved it |
| F14 / G15 | the author's call | fix now | the author's call (A4) | Gemini moved it |
| G3, G2's `drain` | later | fix now | later | scope: both are additive, as both notes say |
| `Services` and `install` in `api` | say so in Javadoc | hide behind an internal interface | H4 now; hiding them is put to the signatures sketch, where both read it | scope, then the sketch |
| F21 / G16 flags and kept registries | later | fix now, trivial | later, welcome now | scope |
| F7's guard | in `reconcile` or `onJoin` | `onJoin`, or also check the particle map | `onJoin` (Q9) | Gemini's refinement, a fact |
| F16's bare `quale` | the author's batch | fix now, a bug | fix now (Q8) | a fact: `minecraft` is a refused namespace |

## 6. Facts nobody could settle here

- Whether `SyncService.onClient`'s `enqueueWork` runs inline on the main thread or queues behind the recipes packet (G1's residue): NeoForge's `ClientPayloadContext`, or a real client joining a dedicated server.
- What a client joined to a dedicated server shows for a tooltip formula naming a script quantity (F2): only such a client shows it.
- Whether KubeJS scripts load before or after loot tables (`rules.md:160`): `javap -c` on `KubeJSServerEventHandler`.
- The first NeoForge 21.1 build both mods run on (F10): the changelog, or a run on an early build.
- Whether a vanilla client can join a server that has only Heddle.

## 8. How the round closed (added 2026-12-04, evening)

One round of fixing was enough; the round allowed three.

- **The fixes** (backlog B-114, branch `task/B-114`): slice 1, every row that changes no signature (Heddle 0.5.1, Qualia 0.8.2; merged as `d84a24f1`); slice 2, a signatures sketch, read by both reviewers and by the branch's own reviewer and revised to [49 changes](2026-12-04-phase1-review-sketch-rulings.md); slice 3, that sketch built in nine parts (Heddle 0.6.0, Qualia 0.9.0; merged as `e824c3e2`). The author answered A1, A2 and A3 before slice 3; A4 to A9 are still open.
- **Who built slice 3:** Gemini Neon XHigh write runs through Antigravity, which cannot compile or run anything, one part each; the B-114 session on Claude then built, tested and mutant-checked each part, and a reviewer read each commit. Nine parts needed four one-line fixes, all in tests or notes.
- **The last pass** (`2026-12-04-phase1-review-fable-lastpass.md`, `2026-12-04-phase1-review-gemini-lastpass.md`): both reviewers read only the fixes and found every row and every one of the 49 changes closed but for the gaps below. **Both found the same new fault, independently:** a portion's exact figure was scaled to its amount and rounded to nearest with no bound, so two small parts of one holder could merge to a value above what the holder showed (83.9 shown as 83, parts of 1 to 5 mB storing 84), and thin cells could ratchet a whole cloud upward. Fixed by holding the scaled figure within what `shown` allows (`42111537`, `ab351351`), with both reviewers' cases as tests (`dc26faad`). Gemini alone found that an unknown rule type evaluated on a client answered "needs the server" (`07bd2671`, `8f233941`, `da9ccd29`). Merged as `4ffc8180`.
- **The closing read** (the Fable reviewer, appended to its last-pass note): both findings closed; the fixes brought in nothing wrong; the round closes.
- **Not done as section 1 asked:** Q6's wider first-load test and S3's mutant M5 (both need real item stacks); Q3's "stacks with a plain one" became a sentence in a page; H3's thread probe on a headless server was not built (the rule is stated in the pages).
- **A limit both reviewers accept:** under transfers of about a millibucket a holder's carried figure can sit up to half a stored unit from the true mean; the stored value stays within one unit and never above what went in. A finer figure is a question for Effluvia's port and is not harder then (a tag with a scale reads the present form as scale 1).
- **Later, from the last pass:** Q9's join guard stops helping once any effect file names an attribute; twelve tag copies and a text round trip per two-portion merge, to profile with Effluvia; `tools/mixin-targets.js` does not read `@Slice`, `@Shadow`, `@Accessor` or `@Invoker` and would reject a target outside the game's classes; a type's author cannot fold in a rule read out of band (Knack's question); `EffectsTest` does not hold `Effects.clientFiles()`'s choice of reader; a remainder is dropped silently when amounts pass a `long`; the 64-cell test's allowance is loose; `OutcomeType`'s Javadoc keeps one sentence the other two types lost; an unknown type shows in Qualia's tooltip log as server-only.
- **Owed to the author's eye:** everything a client draws or receives. The play stop for it is H13.

**What the round taught about running one:**

- Each pass gets a file of its own, and a reviewer reads a commit, never a working folder. Twice a reviewer saw the other's work appear in what it was reading (an appended section; uncommitted test names), and each time said so and set it aside.
- An "inferred" claim about the game or NeoForge is settled from the sources jar the build already makes before anyone acts on it. Three of Gemini's first-pass findings turned on such claims; two were refuted that way.
- A sketch on paper, read before building, caught the round's largest design fault (one remainder per merge) at no cost; the branch's own reviewer proved it by simulating the sketch's test.
- A builder that cannot compile works when the specification gives every signature in full, the parts are small, and its brief names the tests and the searches it cannot make.
- Two reviewers on different models earned their cost at the end: the one fault that survived every part's review was found by both, by different means.

## 7. Both reviewers' verdict

Nearly ready. Neither found wrong behaviour a player of this pack meets today beyond two documentation slips. What is not ready sits where the next mods touch: things Qualia's builder knew that Heddle never wrote down or put in a signature. Knack and Stint can start once 1a and 1b are in. Effluvia and Hand and Hearth's vessels wait on A1 and A3.
