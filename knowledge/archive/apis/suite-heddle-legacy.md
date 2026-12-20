---
type: Scripting API
title: Heddle, the contract on paper
description: Phase 0 paper contract for Heddle, the library of the systems suite, before any code. The three registries (conditions, quantities, outcomes), the context they share and how a rule is written in data; two things the reviews found the registries do not cover (merging two carriers' data, and telling other mods that something was made); each shared service with the phase that first needs it; what stays out; the public surface. Nothing is built. A statement marked [author] quotes the author, one marked [plan] is in the gameplan, and anything unmarked is the session's proposal.
tags: [java, library, architecture, heddle]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-17T21:05:41Z }
sources:
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "Heddle", "The third review", "What professions as data means", "Build order" and "Decisions")
  - id: fable5
    resource: ../../reference/research/2026-11-30-gameplan-round3-fable.md
    title: Third round, Claude Fable 5.2 (section 1, row 7, and section 2, "Chunk loading for gas sites": the two additions to the medium service)
  - id: qualia
    resource: /apis/suite-qualia.md
    title: Qualia, the contract on paper (its first open question is answered here)
  - id: stint
    resource: /apis/suite-stint.md
    title: Stint, the contract on paper (a stint on a station)
---

# Heddle, the contract on paper

Part of phase 0 of [the gameplan](/proposals/systems-suite-gameplan.md) (backlog B-086).[^plan] Heddle is the library the other six mods of the suite are written against. This page fixes what it promises before any code is written.

**Marks.** **[author]**: the author's own words, in quotation marks, as the gameplan records them. **[plan]**: stated in the gameplan, which names who reached it (the author, one reviewer, both). A mark covers the sentence it follows; in a table with a Source column, that column covers the row's other cells unless a cell is named as the session's. **A sentence with no mark is the session's proposal.** Nothing here has been run.

# What Heddle is for

- Every mod depends on Heddle and on no other suite mod (since: a system mod may require Stint as well, B-144, and a mod marked standalone requires none, B-214). **[plan]**
- Heddle defines the question; the owning mod registers the answer; no mod names another. **[plan]**
- A compatibility mod treats every suite mod as optional. **[plan]**
- The mods hold no content of their own. The author: "their function is to supply behavior and functionality that can be utilized by either KubeJS or a datapack." **[author]**

So Heddle holds two kinds of thing: the questions mods ask each other (the registries), and work that more than one mod would otherwise write twice (the services).

# The three registries

| Registry | Answers | Examples a mod registers | Source |
|---|---|---|---|
| **Conditions** | Yes or no, with a reason when no | "gas in this cell"; "roofed" | [plan] |
| **Quantities** | A number | a quale on a stack; gas in a cell; a station's heat; a knack's charge | [plan] |
| **Outcomes** | Something done | give graded items; grant a knack; mend a part; write a result into a station | [plan] |

- The second registry is named **quantities**: the author chose the word a pack maker reads in commands, scripts and documentation ("Quantity", 2026-12-01). **[author]** The gameplan first called it "numbers"; a Java type named `Number` would collide with Java's own, and one word for one thing was preferred to two. A quantity answers with a plain number.
- Each takes a context that can name a place and a slot or part in it. **[plan]**
- An unknown type is false, zero or nothing, with one log line. **[plan]** So a pack's data that names a mod which is not installed still loads.
- A type's ID is in the namespace of the mod that registers it (`qualia:`, `stint:`, `effluvia:`). A pack's own script may register types too, in the pack's namespace.

## The context

One kind of context serves all three registries. Every field but the first may be empty.

| Field | Holds |
|---|---|
| `level` | The dimension |
| `position` | A block position |
| `part` | A named slot or part at that position |
| `actor` | The player acting |
| `stack` | The item or fluid stack the question is about |
| `target` | A stint's target, when there is one |
| `score` | A number from 0 to 1, when the question follows a scored step |

A context is made by the mod that asks and is never changed by the one that answers.

## How a rule is written in data

A condition, a quantity or an outcome is written as an object naming its type, with that type's own settings beside it:

```json
{ "type": "<namespace>:<name>" }
```

- Where a quantity is expected, a bare number is short for a constant.
- Heddle supplies the joining types itself: for conditions `all`, `any`, `not`; for quantities a constant, a sum, a product, a clamp between two bounds and a curve; for outcomes a list run in order.
- Data has no variables, loops or functions. **[plan]** Behaviour the vocabulary cannot say goes to a script callback. **[plan]**
- A condition that answers no gives its reason as a translatable text, so the player can be told why.

# Two things the registries do not cover

Both were found while writing [the Qualia contract](/apis/suite-qualia.md), whose first open question is "how does another mod reach a quale's combine?".

## Merging two carriers' data

**The need.** Effluvia's cells and collectors and Hand and Hearth's vessels must blend two amounts of one fluid or gas whose qualia differ, and none of them may depend on Qualia.

**The contract.** A mod registers a **merger** for one type of data component: given two values and the two amounts they sit on, it returns one value. When any suite mod is about to put together two amounts of the same item, fluid or gas whose data differ, it asks Heddle to merge them.

- Heddle goes through the components on both sides. A component that is equal on both is kept. A component that differs is given to its merger. A component that differs and has no merger makes the whole merge fail, and the two amounts stay apart.
- With Qualia absent no merger is registered, so two amounts join only when their data are equal, which is how the game behaves today.
- Qualia registers one merger, for its own component, which applies each quale's combine rule. A quale that differs between the two sides and has no combine rule makes the merge fail, and the two amounts stay apart, as with a component that has no merger.
- A combine rule runs in two places, both Qualia's own: this merger, and a carry rule's aggregate when the rule names none ([the Qualia contract](/apis/suite-qualia.md), "Carry rules").

This fits what the gameplan already says of gas: Heddle's medium interface passes a fluid stack with its data, so Heddle never names Qualia. **[plan]**

## Telling other mods that something was made

**The need.** A carry rule is Qualia's data, and it can sit on a Hand and Hearth process or a stint's harvest; neither of those mods may depend on Qualia.

**The contract.** A mod that turns inputs into outputs posts a **made** notice through Heddle before it hands the outputs over. The notice carries:

- an ID for what ran (the process, the stint's sequence, the recipe);
- the stacks that were used up;
- the stacks about to be given, which a listener may change;
- the context, with the score when there is one.

Qualia listens, finds the carry rules written for that ID, and writes the outputs' qualia. Hand and Hearth posts it at the end of a process step and Stint at a harvest. For a Multiblocked2 recipe and a crafting-grid recipe of the pack's own, Qualia's own plugin code posts it, since those machines belong to other mods.

A stint's or a process's data can also name an outcome directly ("set this quale from this score"). The notice is for the case where the rule should live with the quale's data and the process's data should not mention it.

# Shared services

The Source column covers "What it is". "First needed" is the session's reading of the gameplan's build order.

| Service | What it is | First needed | Source |
|---|---|---|---|
| **Acting on the world as a player** | Break, place, drop on a player's behalf, with the events other mods expect. It always takes the real tool stack and the kind of action, and calls the ordinary damage method on that stack | Phase 2a | [plan] |
| **Reservations** | "May this action touch this block?" by kind: break, extract, insert, interact | Phase 2b | [plan] |
| **A station's hold** | Against hoppers and funnels, lasting while a stint's record on the station is open | Phase 4 | [plan] |
| **Timed input** | The beat and the window; ordinary mining suppressed while a timed action runs. The client's timing is trusted with a bound on the server that is a setting | Phase 2a | [plan] |
| **One arbiter of what a player is doing** | A running knack, a stint, a detached tool: which exclude each other and which pause; what ends on logout, death, travel; a lock that times out when its holder is idle or far away. Beside it, optional code that sets Better Combat's own switch while a timed action runs | Phase 2a | [plan] |
| **A stint on a station** | One contract: reserve the station, read a number from it, write an outcome into it. Built in phase 4 | Phase 4 | [plan] |
| **A medium at a cell, with a reply** | Emit gas and be told how much was accepted. It passes a fluid stack with its data. With no gas engine the reply is "all of it, vented" | Written in phase 1 | [plan] |
| **Keeping a place live** | Over NeoForge's ticket controller, with ticking tickets, over the site's chunk and a margin set in data; a cap on held sites that is a setting; a validation step that drops stale tickets | Phase 3a | [plan] |
| **Two clocks** | Game time and day time | Phase 3b | [plan] |
| **A tool's rules, asked of the stack** | Never an item tag | Phase 2a | [plan] |
| **"This stack contains these named stacks"** | So other mods see into an assembled tool | Phase 5 | [plan] |
| **Curves both sides compute** | A value that changes over time is a start time and a curve, evaluated the same on server and client | Phase 3b | [plan] |
| **Sync and saves, debug and test commands, overlays and where a player struck, HUD pieces** | | Phase 1 onward | [plan] |

Two additions to the medium service come from Fable's third-round note[^fable5] and are not in the gameplan: until the gas engine is ported it stores no qualia, so a reading must say that what it returns is the default and was not stored; and the service answers one more question, "is anything simulating here?", which decides whether a gas-coupled process runs live or settles on load.

Rooms and fields are Heddle's and are built when a profession first needs them. **[plan]**

# What phase 1 builds

The gameplan's phase 1 lists "Heddle's registries and services". **[plan]** Read against the table above, that is:

- the three registries, the context, and loading rules from data with a version on every file;
- mergers and the made notice, because Qualia's core needs both in the same phase;
- the medium interface, with the script gas engine answering it;
- sync, and the debug and test commands.

Every other service is built in the phase that first needs it. A service's interface is written in that phase too, not ahead of it, so that it is shaped by a real use.

**This goes a little further than the gameplan first did, and the author approved it on 2026-12-01:** "The narrowing of the gameplan looks fine". **[author]** The gameplan's phase 1 lists "Heddle's registries and services". **[plan]** It already places three of them later: the station contract is built in phase 4, the chunk-hold service in phase 3a, and rooms and fields when a profession first needs them. **[plan]** The proposal does the same for the rest: acting as a player, timed input, the arbiter and a tool's rules wait for phase 2a, reservations for phase 2b, the two clocks and curves for phase 3b, and "this stack contains these named stacks" for phase 5. So Heddle's interfaces keep growing until phase 5: new ones appear, though existing ones should not change. The gameplan says that after phase 1 Knack, Stint and profession scripts can run side by side if Heddle has one owner and an interface change is its own branch. **[plan]** The gameplan already lists Better Combat's switch, which sits beside the arbiter, under phase 2a. **[plan]**

# Not in Heddle

- Placed items: a stint's prop is a pair of vanilla entities, and a persistent part is data in its block's own block entity. **[plan]** (Changed 2026-12-10: props are drawn on each client from the record and picked by Heddle, backed by a real entity where one is needed, the author's call in [Stint's contract](/apis/suite-stint.md). So Heddle draws and picks props, planned for 0.10.0 (H5 there); what stays out of Heddle is the prop lines, which are Stint's record, and a block's persistent part.)
- A chunk store: the suite's blocks use block entities that do not tick, settled when loaded or touched, and state on blocks that are not the suite's is saved data. **[plan]**
- Any block or item: none is defined inside the mods. **[plan]**

# The public surface

- The public Java surface is the mod's `api` package. **[plan]**
- A data format carries one whole-number version. **[plan]**
- This pack's tastes are settings: the bound on client timing, the cap on held sites, the margin. **[plan]**
- A build check keeps the pack's namespace out of the mods. **[plan]**

# As built in 0.2.0 (segment 2a, B-095, 2026-12-01)

The registries, rules from data, mergers, the made notice, sync and the commands are built; the mod author's documentation is `suite/heddle/docs/` in this repository, and `api-sketch.md` there records each choice. Where the build settled something this page left open, or went past it:

- **The registries are Heddle's own lookups, not game registries,** and a rule read from data binds late: it looks its type up again whenever the set of types changes. So a type that arrives or is replaced after the data was read (segment 2b's script types) needs no reload order and no listener.
- **Two joining types beyond the list above:** `compare` (two quantities and an operator, so a quantity can become a condition) and `score` (reads the context's score, so a curve of the score can be written in data). A type ID with no namespace means `heddle:`; a bare array where an outcome is expected is a `sequence`; any condition may carry its own `reason`.
- **The context** has the item and the fluid stack as two fields and no `target` yet (Stint adds it in phase 2b, which is additive).
- **An outcome is handed the outputs** as well as the context, the same outputs a made notice carries, so "set this quale from this score" writes onto what will be handed over.
- **A data file's format version:** each mod states the oldest format it still reads; Heddle checks the number and names every change since a refused file's version.
- **The made notice is a NeoForge event.** A listener may change or replace an output at its place and may not add or remove one. A KubeJS script reaches it with `NativeEvents.onEvent` and no binding (run headless in test H1).
- **Sync** is one payload per channel, length-prefixed so a channel the other side lacks is skipped; a mod registers a channel with a function of the server; values should stay under 64 KiB and are refused over 1,000,000 bytes (the game's limit is 1,048,576). It is sent on joining and after `/reload`, and reaches the author's client in single-player (launch of 2026-12-01).
- **The second registry is "quantities"** (the author's call, above).

# As built in 0.3.0 (segment 2b, B-096, 2026-12-02)

Types registered from a script and the medium interface are built; `suite/heddle/docs/scripts.md` is the pack maker's page, `medium.md` the mod author's, and `api-sketch-2b.md` records each choice.

- **Script types.** A pack's KubeJS server script registers condition, quantity and outcome types inside `HeddleEvents.registerTypes`. Heddle's plugin collects them each time KubeJS finishes loading server scripts (start-up, `/reload`, KubeJS's own script reload) and replaces the previous load's types whole; rules already read from data follow by late binding. A script function that throws, or answers with the wrong kind of value, gives the stand-in (no, zero, nothing) and one error line per type per load; an outcome that throws partway keeps what it had changed.
- **Namespaces.** A script type may use any namespace except `minecraft` and the ID of a loaded mod, so a script can never shadow a mod's types.
- **KubeJS is optional.** Every class naming KubeJS sits in one package that only KubeJS loads, and the build's check enforces that on the jar; Heddle 0.3.0 loads on a bare server without KubeJS. Heddle compiles against the KubeJS jar installed in this pack, a known limit for publishing (a Maven coordinate replaces it).
- **The medium interface.** A suite mod emits a fluid stack at a cell and gets back how much was accepted and how much of that was vented; it reads a cell as stacks with a mark for stored data or defaults; and it asks whether anything is simulating there. With no engine everything is accepted and vented. If the engine fails nothing is accepted, so the emitter keeps what it offered. It is called on the server thread only.
- **One engine answers.** A Java engine, registered in `RegisterHeddleEvent`, wins over a script engine registered in `HeddleEvents.medium`; a second of either kind is refused. The pack's script gas engine answers as `faetouched:gases` until the port ([Gases](/systems/gases.md)); Effluvia's port then changes who registers and nothing that calls.
- **"Simulating"** means the medium at the cell is being stepped now; the script engine answers by whether the cell's chunk ticks.

# As built in 0.4.0 (segment 6a, B-099, 2026-12-02)

Heddle 0.4.0 adds what entities, breeding and machines with several inputs need from the library. Taken from the building session's report and the mod's pages in `suite/heddle/docs/` (design record: `api-sketch-0.4.md`). Not one line of Qualia changed, and Qualia 0.3.0's jar built against Heddle 0.3 passes its test-world rows against 0.4.0.

- **Named subjects.** A context can hold item stacks, fluid stacks and entities under names the asker picks (`parent_a`, `gas_a`, `offspring`). Any rule in data may carry `"subject": "<name>"`; Heddle reads the key, takes it off before the type sees its settings, and evaluates the rule and everything inside it with that subject as the context's own item, fluid or entity. So no rule type has to know names exist. The key is reserved from 0.4.0 on.
- **A missing subject,** or an entity that is no longer alive (dead, discarded, or unloaded with its chunk), answers as a stand-in: no, 0, nothing, with no log line.
- **Named output slots.** An outcome with a `subject` writes that slot alone; an input, a subject with no slot, is never written. An entity has no slot: an outcome acts on it directly.
- **A random source** rides on the context: the level's by default, or one from a seed, so the same seed and the same order of evaluation give the same answers. A seed uses a generator whose first draw differs between neighbouring seeds, since the game's default one barely moves it.
- **New types.** Conditions: `chance`, whose probability is a quantity. Outcomes: `if` (a condition, a `then`, an optional `else`) and `pick` (exactly one of several outcomes, by weight). Quantities: `if`, `min`, `max`, `difference`, `quotient` (with a fallback for dividing by zero), `round`, `random`. Each random type draws exactly once, and a branch not taken is not evaluated.
- **No quantity hands back infinity or "not a number"** (the author's call): such an answer becomes 0, with one warning per rule. This is the one answer that differs from 0.3.0.
- **Scripts** get a `Heddle` object that builds a context with named subjects and outputs with named slots, and reads and runs a rule from data; a rule read before the server is up is read at its first use.
- **`/heddle eval`** takes `subject` and `seed` options. Tab completion for its older options was lost in the change.
- **Tested** by 99 plain Java tests in Heddle (203 with Qualia's) and the test world's H6 (23 rows on a headless server). A plain Java test cannot make an item stack without the game, so the facts about present subjects are test-world rows.

Left open by the reviews, corner cases only: a whole `random` across nearly the whole range of numbers, and `round` where the value divided by the step overflows, both answer the guard's 0; the guard's once-per-rule warning has no test of its own.

# As built in 0.5.0 (segment 6b, B-100, 2026-12-02)

Heddle 0.5.0 bridges to vanilla's predicates and loot tables, and makes a block a subject. Taken from the building session's report and `suite/heddle/docs/` (design record: `api-sketch-0.5.md`, whose first section holds the feasibility evidence read from the game's classes). Not one line of Qualia changed, and Qualia 0.3.0's jar passes against it.

- **A rule uses vanilla.** The condition `predicate` holds a vanilla predicate, inline or by its file's ID; the quantity `loot_number` holds a vanilla number provider, whose main use is a scoreboard score. Heddle builds a loot context from the rule's context the way `/execute if predicate` does, with the context's own random source, so a seeded rule stays repeatable through a predicate that rolls.
- **A predicate is always tested.** When it says no and reads something the context does not hold, the no names what was missing. A predicate answers only on a server level.
- **A loot table uses a rule.** The loot condition `heddle:rule` tests a Heddle condition; the loot function `heddle:outcome` runs a Heddle outcome on the stack being made. They work wherever vanilla reads a loot condition or function: loot tables, predicate files, item modifiers, advancements, enchantment requirements.
- **Subject names from a loot table are vanilla's own parameter names** (`this_entity`, `attacking_entity`, `tool`, `block_state`), a public promise. Five never cross in either direction: the damage source, explosion radius, enchantment level, enchantment active and block entity. A vanilla condition that reads one goes beside `heddle:rule`, never inside a `predicate`.
- **An entity present until removed.** A mob's loot is rolled at no health, when an ordinary entity subject already reads as gone, so `Subject.entityUntilRemoved` was added and the loot bridge hands every entity over that way. An addition the agreed sketch did not have.
- **A loop guard.** A predicate file that names itself through `heddle:rule` answers no past 16 deep, since vanilla's own guard cannot see a loop that crosses Heddle.
- **A block as a subject:** a position and the block there, live or fixed. It never loads a chunk; in an unloaded one it answers as a missing subject. A focus on it moves the context's position and level to the block. It is read, never written.
- **Where vanilla falls short** (the author's call): the quantities `light`, `time_of_day`, `moon_phase` and `health` (a share of the maximum by default), since a predicate only answers yes or no; and the condition `fluid_is`, since vanilla has no notion of a fluid in a predicate.
- **No conditions of Heddle's own on the world, an entity or an item:** vanilla's predicates say them.
- **Tested** by 116 plain Java tests and the test world's H7 (21 rows on a headless server). Most of this segment needs the game, so most of it is test-world rows.

# As built in 0.5.1 and 0.6.0 (the review round's fixes, B-114, 2026-12-04)

The review round at the end of phase 1 ([the ledger](../../reference/research/2026-12-04-phase1-review-ledger.md)) read Heddle 0.5.0 and Qualia 0.8.1 as a whole. Its agreed fixes came in two versions: 0.5.1 changed no public signature; 0.6.0 built a signatures sketch (`suite/heddle/docs/api-sketch-0.6.md`) that three readers had corrected first ([the 49 changes](../../reference/research/2026-12-04-phase1-review-sketch-rulings.md)). Merged as `d84a24f1`, `e824c3e2` and `4ffc8180`; installed 2026-12-04.

- **0.5.1, no signature changes:** plain tests for the sync service, its payload and channels, and for six promises a mutant could break unseen; `package-info.java` and each interface's Javadoc say which `api` interfaces a mod implements (they gain only default methods) and which only Heddle implements; the page for a type's author says that `parse` runs on loot workers, several at once, before the mod's reload listeners, and again after a script reload; `node tools/suite.js server --bare` also starts Heddle with no Qualia; the build's check gained two rules (every mixin target exists in the patched client class; every translation key the code names in full is in the language file).
- **Setting names Heddle owns (0.6.0):** `RuleReader.RESERVED` (`type`, `reason`, `subject`), the prefix `heddle_`, and `RuleReader.reserved(key)`. Heddle takes `reason`, `subject` and every `heddle_` key off a copy of a rule's settings before any type's `parse` (`type` stays); the caller's JSON is untouched. Every key Heddle adds later is spelt `heddle_<name>`.
- **A channel says when it is cleared (0.6.0):** `SyncChannel.onClientCleared(Runnable)`. Leaving a world empties every channel first, then tells every listener, each in its own try.
- **Whether a rule answers on a client (0.6.0), the author's call A2:** each rule type has `answersOnClient(JsonObject settings)`, false by default; each rule has `answersOnClient()` and `answersOn(Level)`. A rule read through Heddle answers on a client when its type said yes for its settings and every rule it read through the handed reader says yes, worked out again at each re-parse. The arithmetic and logic types, `score`, `fluid_is`, `health`, `time_of_day`, `moon_phase` and `light` with `kind` `sky` or `block` say yes; `light` with the default kind, `chance`, `random`, `pick`, `predicate`, `loot_number`, every outcome and every script type say no. A rule asked on a client where it cannot answer gives its stand-in with the reason `heddle.rule.server_only`, logged once per rule; a condition or quantity of an unknown type still says so. **The service that asks the server is not built:** its first draft is in the sketch and it is redesigned with Knack (phase 2a), since a watch started by the server cannot serve a tooltip.
- **A merge of many portions (0.6.0), the author's calls A1 and A3:** `MergePortion(value, amount, remainder)`, `MergeKind` (`ITEM`, `FLUID`, `GAS`, `OTHER`), `MergeContext` (side, registries if any, kind), `HeldPortion(patch, amount, remainders)`. `Merger` gains a default `merge(context, portions)` that folds pairwise through the old two-portion call; `Mergers` gains `merge(prototype, context, portions)`; `Merged` and `MergeResult.Joined` carry a remainder. Heddle only carries a remainder between a holder and a merger: it neither reads nor saves one, and a component with no merger drops it. Every tag is copied in and out. `Merger`'s Javadoc and `merging.md` state a holder's duties. The 0.5 calls stay, read the calling thread's side as before, and carry no remainder.
- **`HeddleApi.install` checks its caller (0.6.0)** by module and package; `Services` and `install` are marked `@ApiStatus.Internal`. Shown on a bare server: both mods' constructors pass it under NeoForge's module loading.
- **What an existing mod must change for 0.6.0:** a record pattern on `Merged.Value` or `MergeResult.Joined` (each gained a component); a comparison with `Merged.absent()` by identity; a negative amount now throws before the merger runs, an amount overflow is refused, and a merger returning a null value is refused.
- **How it was built and checked:** 0.6.0 was written in nine parts by Gemini Neon XHigh runs that could not compile, each then built, tested and mutant-checked by a Claude session and reviewed alone; 153 plain tests; the test world's module H at 175 rows with none failing; both reviewers' last pass, then a closing read.
- **Seen by no automated run:** a cleared listener on a real logout; the stand-in and its log line on a real client level; a client's `health`, `light` and `time_of_day` against the server's. The play stop H13 (Qualia's `docs/testing.md`, "For the eye: H13"; merged 2026-12-04; run by the author on 2026-12-05, who found everything right but the colour of one tooltip line, which [Qualia's contract](/apis/suite-qualia.md) records as open) shows the first two and `time_of_day`. It cannot show `health` or `light`: today a client works out a rule in one place only, an item effect file's `number` for the tooltip, asked with the stack alone, so both read 0 on both sides. They wait for the first mod that asks a rule about an entity or a place on a client.

# As built in 0.7.0 (phase 2a, segment 1, B-123, 2026-12-09)

Built by a nested session from a signatures sketch (`suite/heddle/docs/api-sketch-0.7.md`, three versions) that an analyst checked against Knack's and Stint's contracts ([the fit check](../../reference/research/2026-12-08-heddle-07-sketch-check.md), thirteen findings, all applied). Merged as `162ab078` (the first five builds) and `245799b1` (the rest), 28 reviewed commits; installed 2026-12-09. No 0.6.0 signature changed; the network version moved to "2". What it was built for is in [Knack's contract](/apis/suite-knack.md), "What Heddle gains first".

- **Cues on block faces (client):** a cue on any face a caller names, and a beat cue that a timed strike and a vein's beat share; `cue_opacity` in `config/heddle-client.toml` softens every cue; the client test command is `/heddle cue` (until 0.18.0 it was `/heddlecue`, a root of its own so that it never met the server's `/heddle`; since 0.18.0 it is a client branch of `/heddle`, and NeoForge merges the two trees). **Seen by the author (2026-12-09):** "everything regarding /heddlecue works as expected, functionally, with some visual problems", three of them. (1) Both test callers (`/heddle cue test` and the test beat) cue every face of the block (`CueFaces.Fixed.all()`), where the author expects the face looked at ("The flash is not on the face I am looking at, it is on the whole block"); the service already has that as `CueFaces.LookedAt`. (2) A cue on a block under water is not drawn at all while the camera is above the water. The likely cause, not a read fact: the cue is drawn at `AFTER_PARTICLES`, after the translucent terrain has written its depth (confirmed in NeoForge's `LevelRenderer.renderLevel` and vanilla's `RenderType`), so the water's surface sits in front of it; vanilla draws its outline and its breaking overlay before that layer, which is why water tints them instead. What keeps it from being fact is Iris, which is installed: shaders on or off it swaps the game's buffer source inside `renderLevel` for a fully buffered one whose `endBatch(type)` does nothing, so everything written through it, entities and block entities included, is drawn at the full flush just before the translucent layer, and by that reading 0.7.0's cue should have been drawn before the next frame's water and seen (the build session's report, 2026-12-09; the author plays on Fancy graphics with Iris and a shader pack on). (3) On a block that is not a full cube (a sign, stairs) the cue is the full cube's face, not the block's shape; the author: "I believe that is fine for now." (1) and (2) went to a fix round on `task/B-123` as Heddle 0.7.1 the same day: built there (`bfba7692`, `67ac8c0a`, `39d0da27`; every server check passing, every commit reviewed), **merged (`97ba3e98`, the branch kept) and installed in the author's instance on 2026-12-09; nothing drawn has been seen yet.** (1), the HUD default and the pages' config folder are done. For (2) the cue moves to `AFTER_BLOCK_ENTITIES`, and two reviews failed on how it is drawn there under Iris: through the game's shared buffer the order is right (after entities, before water) but it is the path 0.7.0's unexplained fault went through; through a buffer of Heddle's own the draw point is known, but Iris draws entities and block entities after it, so a sign, a chest or a mob inside the cued cube covers the cue (a full cube such as ore or stone is unaffected). The plan session's ruling (2026-12-09): both paths are built behind a temporary client command (`/heddle cue draw own|shared`, held for the session, logged at each flip; default Heddle's own), and the author's look chooses (the steps: `suite/heddle/docs/testing.md`, section 4, "The cue's two draw paths"); the other path and the command are then removed on `task/B-123` (every temporary piece is tagged `CUE-DRAW-SWITCH`).
- **A tool's rules:** `ToolRules` (can this stack act as a pickaxe, is it the right tool for this block), asked of the stack on either side, and the condition `heddle:tool_can`, which answers on a client.
- **`PlayerData`:** a value kept on one player, saved, sent to that player only, with a format number, declared as kept or dropped on death.
- **Acting on the world as a player:** breaking a block with the real tool and the events other mods expect, with the checks the game's own method leaves out (reach, protection, an unbreakable block, the right tool, air) and the sound and particles it withholds from the breaker; a cost taken through the stack's ordinary damage method that never breaks the tool; and the point that asks "may this action touch this block?", whose question carries the actor, if there is one, and where it came from. In 0.7.0 guards see the suite's own actions only.
- **The arbiter:** activities with claims and priorities that exclude or pause each other, an end time, a fixed list of end reasons, and per kind what happens on death, logout, a change of dimension, a change of game mode and a reload; saved with the player. The player's own clock is an offset over the world's game time and stands still while the player is logged out. A machine's stand-in player is refused.
- **The unused right-click:** learnt on the client at the end of the game's own right-click and reported once per fresh press, by Heddle's message, so a second mod does not race the first. Two server switches in `config/heddle-server.toml` (NeoForge 21.1 keeps a server config in the instance's `config` folder, a world's `serverconfig` folder holding overrides only; Heddle's pages said `serverconfig/` until the author found no file there, 2026-12-09: corrected in the 0.7.1 round): `input.while_mining` (default true) and `sneaking_at_usable` (default `"allow"`). The defaults are the Knack contract's picks, which the author has not yet answered; an answer is a default's change.
- **Timed input:** a beat with an owner, a period and a window, each press judged on the client from its own moment; the server builds each beat's result (hit, mistimed, not played) and ends a counted run by itself; ordinary mining is suppressed only where the owner says the input applies; a run is restarted after a respawn or a portal and restored at login. **A run's first beat falls one period after it starts,** so a counted run of n beats has n beats to play.
- **A row on the HUD (client):** every mod's pieces in one centred row below the crosshair, with `hud_offset` (12 GUI pixels by default in 0.7.0), `hud_scale` and `hide_hud` in the client config. **From 0.7.1 the default is -12, above the crosshair** (the author, 2026-12-09: "the row overlaps the attack indicator. The row can draw at -12 instead for now, above the crosshair"; "for now" is the author's).
- **From scripts:** break a block as the player, take a cost from a tool, and read a player's activities, clock and `PlayerData`; the typings cover them. Activity kinds, timed inputs and guards are Java only.
- **Not built:** rule watches (the service by which a server answers a rule for a watching client; "Open questions" below), which are drawn in the sketch and **wait for their first caller (the author, 2026-12-09: "Deferring is fine.")**: nothing in Knack 0.1.0 needs them, and until a mod does, a client asked for a server-only rule shows its stand-in; the usable-block test, which only the sneaking question's third option needed and which is not wanted now that the author picked the first (2026-12-09, [the Knack contract](/apis/suite-knack.md)); Better Combat's switch, which the author moved to the first knack on a tool it touches.
- **How it was checked.** By the build session: plain tests with every build; `node tools/suite.js check`, the typings check, the schema check and `mutants` (22 deliberate breaches, each caught); a bare server with both mods and with Heddle alone; and the test world's H14 (24 rows, builds 2 to 5), H15 (13, the unused right-click), H16 (12, timed input) and H17 (3, scripts) on a headless server with the test switch `-Dheddle.test=true`, on a stand-in player. By the plan's session: the check, typings and schema checks again from the task folder and from `main`, and the pack loaded on the headless server with 0.7.0 installed (165 jars, no loading error).
- **The author's checks (2026-12-09; single player with `-Dheddle.test=true`, over a remote link; the steps are in `suite/heddle/docs/testing.md`, section 4).** The cue: works, with the three findings above. The unused right-click: "Right clicking seems to work fine, but honestly it's hard to tell if the actual functionality is any different than vanilla across the board" (as designed: Heddle changes nothing a player sees, it only reports); the game's log holds 42 reports, at blocks and at misses, none at an entity and none marked while mining, and no Heddle error. Timed input: "Timed input works well... All the conditions seem to work well"; the log agrees (59 hits, each scored `HIT`; 23 beats scored `MISTIMED`; the 8-beat run ended `COUNTED_OUT` by itself 5.1 s after its start; a restart after a death or a portal with no end on the server; `LOGOUT`, and the beat back 26 s later at login; `STOPPED`). The HUD row: "Everything regarding the hud works well, but yes, the row overlaps the attack indicator", so its default moves above the crosshair (above). **The author's look at 0.7.1 (2026-12-09, single player, no test switch):** the author compared them on 2026-12-09: "chests specifically are correct, drawn after the cue in 'own' mode, which does correctly change when switched to 'shared' mode. The sign does not seem to draw over the cue in 'own' mode. Everything else is correct", and the cue under water shows on both paths. The game's log sets the limits of that look: the shader pack (Complementary Reimagined) was on only for the first four cues, all through `own`, and every flip to `shared` came after shaders were turned off, so `shared` with a shader pack on is unseen; the sign staying under the cue on `own` is unexplained. `/heddle cue test` sits only on the face looked at (seen). No path is chosen yet (the plan's session asks the author: settle on `own`, seen in both shader states, or look at `shared` with shaders on first). The author also right-clicked while mining and held the right button for 5 seconds, but that run had no `-Dheddle.test=true`, and only with it does the server log a report, so it left no evidence. **A second run the same evening, with the switch on (and shaders off throughout, by the log):** the author looked at the chest and the sign again ("I tested both again, and it's the same without shaders": the chest covers the cue on `own`, the sign does not), and "right-clicked while mining, held the right button, and right clicked during a sword swing". The log holds 19 reports: **12 marked while mining** (a right-click while mining is reported and marked: seen); after single reports the log is quiet for 4.1 s and for 16 s and nowhere holds five seconds of repeats, so **a held button gave one report**, though which report began the hold is not marked; and two reports at a miss in the stretch where the sword was swung. The author: "I right clicked once per sword swing." So if the sword was swung twice, both clicks reached Heddle past Better Combat; the number of swings is not in the log and was not said, so this leans yes and is not settled. The author also saw the HUD row in this run: "The HUD row was above the crosshair." The test switch is out of Prism's Java arguments again ("java argument removed"). **Why the sign differs from the chest (the Heddle session's source read with an analyst's independent second read, 2026-12-09; the plan's session checked the config line and the model file):** in this pack a wooden sign is not drawn as a block entity. Amendments' `pixel_consistent` (on in `config/amendments-client.toml`) makes standing and wall signs of known woods ordinary block models in the terrain, and its mixin stops the sign renderer drawing a board (a blank sign's renderer is cancelled outright; with text, only the text is drawn). Terrain is drawn before the cue, so the board is under the cue on both paths. The 0.7.1 reading of Iris holds for real block entities: Iris, shaders on or off, holds every block entity and entity back to one flush just before the translucent terrain, after the cue on `own` (they cover it) and with the cue on `shared` (solid types first, so the cue lands on top). So on `own`: chests, beds, banners, shulker boxes, skulls, hanging signs, a sign's text and every entity are drawn over the cue wherever they show through it (the cue writes no depth); on `shared` they are under it. With a shader pack the code gives the same order for Complementary Reimagined r5.6.1, which does not set Iris's `separateEntityDraws`; a pack that sets it would draw the `shared` cue after the translucent terrain, which under water is 0.7.0's vanishing cue, while `own` is drawn at the stage whatever the pack says. `CueService`'s class comment ("cover a cue in their cube") is wrong both ways and is corrected with the switch's removal. **Ruled by the author on 2026-12-10: `shared` is the default and `own` stays as a client config fallback** ("Yes, with fallback"). Asked whether a chest drawing over the cue on `own` is intended (it is not: a side effect of when `own` draws) and whether `own` would hide a friend's cues (no: the names are buffers, both paths draw the same cues, and no cue is sent to another player on either), the author took the plan's recommendation: the cue lands over chests as meant, and a player whose shader pack loses the `shared` cue under water sets one config value. The author reports both paths looked the same with and without shaders; the logs of all five runs show `shared` was switched on only with shaders disabled (the switch reset to `own` at each start), so `shared` with a shader pack on is still unseen and the author's ordinary play is its look. **Built, merged (`70215135`) and installed as Heddle 0.7.2 on 2026-12-10:** `cue_draw` in `config/heddle-client.toml`, `shared` by default or `own`, read at each draw so a saved change applies at once, any other word corrected to `shared`; the temporary command and its tags are gone and both paths stay. The first review failed for a real fault: the value was defined with `defineInList` and `List.of`, whose `contains(null)` throws when NeoForge asks a missing key's validator, so every first launch and every older `heddle-client.toml` (the author's among them) would have crashed the client config load, as Qualia 0.6.0 did on 2026-12-03; the fix is a null-safe check and Heddle's first first-load test for its client config. **Still seen by no one:** `shared` with a shader pack on (both runs flipped paths only with shaders off); whether Heddle sees every click that Better Combat cancelled (above: leaning yes; put off by the author on 2026-12-09 until it matters: "Let's worry about the Better Combat problem when it crops up"); and, until Knack has a knack, a reload ending an activity and the clock standing still while logged out.
- **The note's limit was a trap (B-129, 2026-12-10), and the author chose three safeguards (B-130: "Yeah build all three after the fix").** A handler's note is held against 256 by `CompoundTag.sizeInBytes()`, which is the game's estimate of memory use and not a count of bytes: Knack 0.2.0's note of two strings measured 266 with both empty, so it was dropped on every press and no knack could start on a real client, while the test rows handed their notes straight to the server and never met the check. Built, merged (`ae2c2784`) and installed as Heddle 0.8.0 on 2026-12-10: the docs say what the limit measures; `UnusedUseNotes` in the api holds `MAX_SIZE` and `fits(CompoundTag)`, so a mod's test uses Heddle's own measure; and an oversized note is reported on every press (an error line and a red chat line, never a throw, which Heddle's guard would swallow along with the other mods' notes) outside production or under `-Dheddle.test=true`. The test switch widens the author's "outside production": the review found that no run this project makes is outside production, so the safeguard would have fired nowhere; a game without the switch still logs once (told to the author the same day). Not chosen: counting real bytes (it changes the limit's meaning on both sides for headroom no mod needs). **Overtaken in 0.9.0 (B-136, 2026-12-11):** the note is one `long` per mod, so no note can be too big, and the limit, `UnusedUseNotes` and the warning are gone ("As built in 0.9.0").

# As built in 0.9.0 (phase 2b, segment 1, B-136, 2026-12-11)

The server half of what Stint needs, from `suite/heddle/docs/api-sketch-0.9.md` (an analyst's check: 22 findings, all applied) and Heddle's own pages (`targets.md`, `describers.md`, `actions.md`, `activities.md`, `timed-input.md`).

- **Kinds of target (H1):** `TargetKind` and `TargetSpec`, with `heddle:block_blob`, `heddle:zone` (a staked box within `max_size`, 1 to 64 each way, default 16 x 8 x 16, with a `ground` condition) and `heddle:entity`; `Target`, `TargetIdentity`, `TargetId`; `Anchor` with stored and sent forms and `AnchorFrame`; `BlobFill`, which never loads a chunk; `Targets`; `RuleContext.target()` and the quantity `heddle:target_number`; `ActivityAnchor.following(entity)` and `.around(dimension, box)`.
- **Guards from the game's events (H2):** touch guards are asked with origin `GAME` for a player's break, an explosion, a placement and a block a fluid makes (`GameCauses`, `TouchKind.PLACE`, `TouchQuery.placing`). `TouchKind` is open to new members, so a guard that switches over it needs a default branch. A fluid spreading has no event and is not guarded: the author decided against a server-side mixin (2026-12-11).
- **A held zone's watch (the author's rule: a disturbed held zone fails its stint):** `HeddleApi.zoneWatches()`, `WatchRequest`, `ZoneWatch` (`setExpected`, `place`, `check`, `stop`), `ZoneWatchListener`, `ZoneDisturbance` (position, expected, found, cause, the entity if known), `DisturbanceCause` (`PLAYER`, `EXPLOSION`, `FLUID`, `PISTON`, `MOB`, `UNKNOWN`). At most 64 x 16 x 64 positions a watch. What is expected is the box as staked, changed only by the holder's own calls. A change is seen at once where the game notifies neighbours, at the end of the tick where an event named the position, and otherwise by a slow check (1,024 positions a tick, shared by all watches in turn, loaded chunks only) or the holder's `check()`. One change gives one notice; entities are no intrusion; watches are not saved; Heddle fails nothing.
- **A break that may take an unbreakable block (H3):** `BreakRequest.noTool()` and `allowUnbreakable(test)`. The game's own break path runs whole on a destroy speed -1 block (the test world breaks bedrock).
- **A describer per data component type (H4):** `Describer`, `Describing`, `Describers`, `RegisterHeddleEvent.describer`, and `/heddle describe` under the test switch.
- **The note as one `long` per mod (H8):** `OptionalLong` on both sides, network version "3"; `UnusedUseNotes` is removed.
- **The beat on real time (H9):** the server counts "the next beat" on real time from the run's start as well as on the player's clock.

**For Stint's contract, before segment 3** (from the analyst's check and the build): the record should name its target file, since an identity holds the kind and not the file; the identity's `id` carries a type tag, and an entity's identity has no dimension; a vein's Jade preview is built on the server and sent in the summary, since Heddle never runs an outcome on a client; "H4's lines in Jade" belong to the segment where Qualia registers a describer; the example in "The tiered vein" writes `product` with `"terms"`, where Heddle's `product` reads `"factors"`; Stint watches each held zone, calls `place` or `setExpected` for its own changes, and watches again after a restart, comparing for itself what changed while the server was down; and a question for the author then: may a creative player or an operator break a vein block by hand?

# As built in 0.10.0 (phase 2b, segment 2, B-141, 2026-12-11)

The client half of what Stint needs; 0.9.1 (B-138) is inside it. The pages to read are `suite/heddle/docs/scenes.md` (for a mod author) and `suite/heddle/docs/api-sketch-0.10.md` (the sketch, third version; its analyst check is `reference/research/2026-12-11-heddle-010-sketch-check.md`).

- **Scenes:** what a mod sends to be drawn at a target: props (`PropLine`, `PropPose`), drawings (decals, ribbons, meters), pick volumes and effect calls, with size limits (a scene at most 64 KiB when sent). Drawn on each client; a drawing can ride a moving entity.
- **Props:** posed block models that animate when their state changes (a start and a length); a GeckoLib hook for models with bones, the block model standing in without it.
- **Drawings:** within the client setting `drawing_distance`, 32 blocks (the author's A2), in the cue's `shared` or `own` buffer.
- **Picking:** Heddle's own picker. A pick reports its hit point in the target's own frame; a pick's shape is an interface (boxes built); picks report press, samples while held and release, act once per key press (the author's A1), and give way to the beat and to a calibration round. The server hears a pick after checks of rate, order, timing and reach, and cancels a held stroke on logout, death, a change of dimension or a new press.
- **The effect slot:** an effect file played through Photon when installed, vanilla particles otherwise; effects go to every player watching the place. A Photon effect keeps its own colours; tinting from code and aiming a beam are tried in the second drawing trial (the author, 2026-12-12).
- **0.9.1's timing:** the beat's sound on the frame, `[timing]` in `heddle-client.toml` (`cue_lead_ms`, `sound_lead_ms`, `sound_on_frame`, `judge_centre_ms`, `timing_readout`), `/heddle calibrate`, `/heddle timing`. Scene drawing does not use the beat cue's clock: anything lit "each beat" must follow the cue's shifted clock (`cue_lead_ms`).
- **Test commands:** `/heddle test draw` and `/heddle test scene` under `-Dheddle.test=true`; the author's checklist is `suite/heddle/docs/testing.md`, section 6.

**Known faults for the next release:** the zone watch compares fluid types by identity, so still and flowing water differ and a held zone holding water is reported as disturbed when a source forms or flows (one line, `isSame`); the calibration does not cancel the last tap of a finished round. **Asked of a later release:** a public way for a mod to note its own cause at a position, with an open cause key (a gas mod reporting "gas"). All three are in 0.11.0 (below).

# As built in 0.11.0 (B-152, 2026-12-12)

What Cantrip asks of Heddle ([Cantrip's contract](/apis/suite-cantrip.md), section 6, H-C1 to H-C6 (a)) and the faults above; additive over 0.10.0. The pages to read are `suite/heddle/docs/claims.md`, `scenes.md` ("Runs"), `actions.md` ("What an entity wears", the zone watch's causes) and `suite/heddle/docs/api-sketch-0.11.md` (the sketch; its analyst check is `reference/research/2026-12-12-heddle-011-sketch-check.md`).

- **Input claims (H-C6 a):** `HeddleApi.inputClaims()`: places (blocks, a box, an entity) and kinds (blocks and entity types, from `TargetSpec.claimBlocks()` and `claimEntities()`) that take a player's input, in activities' bands (a stint's 20 over a spell's 10); asked on either side about the crosshair (`under`) or a ray's hit within reach (`atHit(player, hit, button)`); sent to clients per dimension. Claims are not saved. `Claims.USE` (`heddle:use`) lets a stint's session end a spell's channel (H-C6 b).
- **A free point (H-C1):** `Anchor.Point` (a position, an optional normal, a dimension); never in a pick.
- **Effect runs (H-C2, H-C3, H-C4):** `EffectRun` (once or for up to 12,000 ticks, at one anchor or between two), `EffectHandle`; late trackers are sent a run with its ticks left. The colour reaches vanilla dust; Photon's colour and a code-built beam sit behind two client switches, off and unseen, until the author has looked at the second drawing trial.
- **What an entity wears (H-C5):** `HeddleApi.worn()`, `WornChangeEvent`; Curios through a common hook (`suite/README.md`, rule 4 widened again).
- **The zone watch:** still and flowing water are one fluid; a mob's griefing guess yielding to other notes and to a plant growing near it sits behind the server setting `mob_guess_yields`, off by default (the author kept today's behaviour, 2026-12-12: a crop growing under a villager is still put on it); `ZoneWatches.noteCause` with `DisturbanceCause.OTHER` and `ZoneDisturbance.key()`.
- **The calibration:** a round's last tap no longer mines or hits.
- **The network version is "5":** a 0.10.0 peer is turned away at login.

# As built in 0.13.0, the carving release (segment 14, B-178, 2026-12-13)

Planned on paper by B-175 after the author looked at the second drawing trial (B-145, `/spiketrial2`) with shaders off on 2026-12-13, with his answers 90 to 100 ([Stint's contract](/apis/suite-stint.md), "After the second trial" and "Before segment 14", where his words are quoted whole); built and merged by B-178 and installed the same night. Additive over 0.12.0. The pages to read are `suite/heddle/docs/scenes.md` ("Bodies of cells"), `client.md`, `testing.md` (H25 and section 8) and `suite/heddle/docs/api-sketch-0.13.md` (the sketch, with "As built" notes; its analyst's check is `reference/research/2026-12-13-heddle-013-sketch-check.md`). Nothing drawn has been seen in the game yet: the author has not played the test list's item 31b.

- **A cell grid,** `CellGrid` (at most 128 cells an axis, 65,536 cells, 32 a block), with an identity and a version, held by a server mod and sent whole once (`CellSnapshot`) and by changes after (`CellChanges`, at most 16,384 cells each); `CellMask` for a guide.
- **A body in a scene,** `Drawing.Body` (at most 4 a scene), meshed from the grid, textured (`BodyLook`), lit and shaded face by face, at a block or riding an entity, kept on the graphics card and rebuilt only when the grid changes (client setting `body_draw`, `buffer` by default, `immediate` kept). A client's `BodyHandle` takes the server's changes and its own predicted chips (undone after a second if never confirmed) and says where the crosshair aims (`CellAim`).
- **The inner guide in x-ray** as one layer at half see-through, the wood solid (his 90 A): drawn to its own target and laid over the picture once (`xray_layer` `target`, `cull` kept), at `xray_alpha` 0.5 (0.1 to 1); `guide_mode` `xray` by default, `tint` kept (91 A).
- **The chip's outline through blocks,** one box round its cube, a box round every cell, or both (`chip_outline`, `cube` by default; `/heddle look outline cube|cells|both` switches it at once, his 92), never red; one see-through pass draws block outlines, then chip outlines, then x-ray guides.
- **A cell pick shape** (`PickShape.Cells`) and **held samples that carry chips** (`CellChip`: a cell, the face, a tag byte for the mod; at most 32 a sample, `PickSample.chips`, `Picks.chip`), replayed on the server by `CellReplay` against `Targets.cellWorld` with its refusals (outside, empty, face covered, out of reach, far from the hit, rate, the change cap) and the mod's bounds (`ReplayLimits`). Which cells a chip takes is the mod's (`take`): Heddle's test handler takes a cube of 1, 2 or 3, buried and staff cells included (his 94 A: nothing refuses a staff cell; ruin is Stint's rule).
- **A collision shape from cells,** `CellShapes.blockShape`, exact to the cell by default, with a grain parameter (96 A).
- **Photon's colour and code-built beam on** (100 A), their keys renamed `photon_colour` and `photon_beams`. **The network version is "6".**
- **Not in it:** the station's view for tracing (97 A, 98 A, 99 B), tried first in the third short trial (B-177); Stint's own carving step (cube chips by its rule, the drag of his 93, ruin by his 94, the broken staff of his 95), which is segment 15.

# As built in 0.14.0: planing (B-183, 2026-12-14)

The author, 2026-12-13, third sitting: "I would like to be able to have a mode where I aim at a face and every cell at that same depth along that plane gets removed at once." Additive over 0.13.0; the wire and the network version ("6") are unchanged.

- **`CellGrid.layer(axis, at)`:** the solid cells of one layer across the whole grid, in index order. A plane is the layer through the aimed cell at right angles to the normal of the face aimed at. A layer holds at most 128 by 128 = 16,384 cells, the change cap exactly, so one plane always fits a change.
- **A plane travels as one chip.** No new kind of sample: the chip's own tag says "plane" (Heddle's test handler: bit 4, `CarveCube.PLANE`), and the server's `take` expands it into the layer, so `CellReplay` replays it with the same checks as any chip (its aimed face must be open and in reach) and the 32 chips a sample carries are never a limit. A mod writing its own plane rule (Stint, segment 15) does the same with its own tag.
- **Its outline:** a `ChipOutline` with no cells is drawn as its box whatever `chip_outline` says; a plane's box is one cell thick and spans the layer's wood.
- **The test switch set in the game** (the author, 2026-12-14: "Can we not have the prism java argument be a toggleable state via a command in game? I'd prefer not having to edit that, it feels clunky."): `/heddle test on|off` writes `local/heddle-test.json` in the game's folder for the next launch (registries, commands and handlers are made at launch, so the command says when a restart is needed); `TestSwitch.on()` in the api is the JVM property or that file, read once a launch, so another suite mod may follow it. Only permission level 4 may use the command (the single-player host with cheats on, a server's console and owners), and it writes a file on that machine only, changing nothing in the running game. `minecraft/local/` is git-ignored, so the pack never ships with it on, and the headless tools start every server with a fresh `local/`, so only `--jvm-prop heddle.test=true` reaches them, as before. The file turns on the test commands, the test block (`heddle:test_workpiece`), the touch guard `heddle:test_guard`, the test kinds, handlers and describer; letting fake players begin activities stays with the property (and `debug.allow_fake_players`), so a played world with the switch on never lets machines act as players. A client whose switch differs from a server's carries a block the server lacks: the switch is for single player.
- **Under the switch:** the size setting's fourth step, after 1, 2x2x2 and 3x3x3, is **plane** (sneak and scroll, or `/heddle test chip plane`), one layer a click: holding the button takes no more layers. Staff cells in a planed layer go like wood, and the first one lost says the staff is ruined, as 0.13.0's cubes do. `/heddle test carve here|ride block|log rough` starts a workpiece roughed down to a column round the staff (its widest part and one cell more, its full height).
- **Choices put to the author** (the plan session numbers them; each is built at the pick given and changes in a line or two): what a plane does to staff cells (taken, the staff ruined); one click a layer, or a held button planing layer after layer at a pace; the outline as the box round the layer's wood; the whole slice at that depth, or only the cells open on the aimed side; one layer a plane, or as many as the cube size.

# As built in 0.15.0: an outline of a set of faces (B-185, 2026-12-14)

For Stint's wireframe on a vein, the author's answer 109 C: "once the whole vein is revealed, the entire vein is outlined with the outline rendering like a wireframe, but only the portion revealed has that rendering til then" ([Stint's contract](/apis/suite-stint.md), "The wireframe outline (109 C)" and "What the new order asks of Heddle", ask 1). Additive over 0.14.0; the wire and the network version ("6") are unchanged. The page to read is `suite/heddle/docs/client.md`, "Outlines of a set of faces".

- **`BlockFace(pos, face)`** (api, common): one face of a block, equal by content.
- **`FaceOutline(Set<BlockFace> faces, int argb, OutlineWidth width, boolean through, boolean flatJoins)`** (client api; at most 4,096 faces, a vein of 64 members having at most 384), shown with **`BlockOutlines.showFaces`**, which gives a **`FaceOutlineHandle`**: `faces(set)` replaces the set as the caller's changes (a vein opening face by face), keeping the rest; `outline()`, `remove()`, `shown()`. It ends with the level, as block outlines do.
- **What is drawn:** a line along every edge of the faces, each shared edge once, 0.002 off the faces. With `flatJoins` false an edge shared by exactly two faces facing the same way (two faces flat in one plane) is left out, so the set's border and the places its surface turns are drawn: the default look Stint asks for. True draws every face's border, a grid of block squares; which one the author means is his choice to make in the game.
- **Seen through** under `outline_through`, drawn with the block outlines in the see-through pass's first part (block outlines, then chip outlines, then x-ray guides), with the same line widths.
- **Under the test switch:** `/heddle test draw faces [grid|off]` outlines the open faces of the blocks connected to the one looked at, like a vein dug into.
- **Not in it:** a pick shape that follows a ribbon (ask 2). B-184's session, which owns `stint:trace`, answered yes after 0.15.0 was merged, so it came as 0.16.0 (below).

# As built in 0.16.0: a pick shape over a set of block faces (B-187, 2026-12-14)

Stint's ask 2 ([Stint's contract](/apis/suite-stint.md), "What the new order asks of Heddle"), in the signature B-184's session gave for `stint:trace`: a web wrapped over a vein's outer shell crosses up to about 120 faces, while a scene holds at most 64 pick volumes of 16 boxes, and a `Boxes` volume reports every sample projected onto its own anchor face, so a box on another face gives a wrong point. Additive in the api. The page to read is `suite/heddle/docs/scenes.md`, "Picking".

- **`PickShape.Faces(List<BlockFace> faces)`:** 1 to 512 faces, picked as one volume. Its frame is the world (its faces are world blocks): the volume's anchor ties it to its scene, its pose places nothing. Each face is a slab 0.01 either side of its plane; the nearest face hit wins.
- **What a sample carries:** `part`, the face's index in the list; `face`, that face's direction; `at`, `Anchor.Face(face.pos(), face.face(), u, v)` of the face actually hit, exact on it to the report's step of 1/65535 of a face (B-184's one requirement; Stint's server trace judges that point). A held stroke moves along it from face to face as on any hold volume; a face behind a nearer solid block is not picked, on hover, at the press and through a held stroke alike (the author's 110 A: no picking through blocks). The point is where the ray crosses the face's plane, found in world doubles.
- **On the server** nothing changes: a pick report names its volume by key, and the pick service checks each sample's place and reach as for any face anchor. Proven headless by H26 (`suite/heddle/docs/testing.md`).
- **The wire:** stored `{ "type": "faces", "faces": [{ "pos": [x, y, z], "face": "up" }, ...] }`, sent as type byte 3 inside a scene. **The network version is "7"**, so a 0.15.0 peer is turned away at login; a pick report's form is unchanged. `BlockFace` gains `CODEC` and `STREAM_CODEC`.

# As built in 0.16.1: the x-ray guide seen through its own body only (B-192, 2026-12-14)

The author, carving for the first time (Stint 0.7.1 on Heddle 0.16.0): "While the xray mode for the staff is cool, I don't think it should show through anything but the wood itself I think it could be less opaque as well, say, 50% of what it's current opacity is. I shouldn't be able to walk away and see it through walls. Additionally, I think it would be helpful for it to also have a wireframe outline, so it's easier to discern the structure of the staff." This narrows his answer 90; it does not undo it. No api change. The page to read is `suite/heddle/docs/client.md`, "Seen through".

- **Through its own wood only:** the world's depth is copied before any body is drawn, and the guide is depth tested against the copy. Walls, terrain, entities and block entities hide it; its own body does not. Glass, water and other bodies do not hide it either. The design is the analyst's (`B-192-sketch-check.md` in the plan session's notes): a first sketch that erased the guide face by face would have holed it wherever one part of the body hides another.
- **Fainter:** `xray_alpha` defaults to 0.25. An existing file keeps its value, so the pack sets the author's at install.
- **A wireframe** of the guide's own edges, `guide_wireframe`, on by default.
- **Under Iris:** the copy holds the terrain. Entities and block entities don't hide the guide there, as before.

# As built in 0.17.0: frontmost edges by default (B-196, 2026-12-14)

The author, on Heddle 0.16.2: "Near edges is better, lets make that the default", and of `/heddle test draw faces`: "The wireframe is a bit too much visual clutter in either mode. It should only be for frontmost faces I think." Additive in the api.

- **The guide's wireframe** draws its near edges by default (`guide_wireframe_edges` `near`; `all` stays a value).
- **A face-set outline** takes `FaceOutline.Edges`: `NEAR` (the default, 0.15.0's constructor included) draws only its frontmost edges, the set seen as one solid thing standing alone (an edge behind a nearer face of the set is left out; rock in front never hides it while it is seen through); `FACING` every edge of a face turned to the camera, even behind a nearer part of the set; `ALL` every edge, as before. How `NEAR` is drawn: `suite/heddle/docs/client.md`, "Outlines of a set of faces". Stint's trace area (an outline round a path's block faces on a wall, depth tested) gets `NEAR`, which there draws its facing edges, the wall's own blocks hiding the rest.
- **Open for the author:** the shape with its corners against every block square (`flatJoins`), and whether `FACING`'s extra edges behind a nearer part of a vein matter to him (both reachable from `/heddle test draw faces`).

# As built in 0.18.1: a watched zone unloads (B-202, 2026-12-15)

Until 0.18.1 a zone watch could keep its chunks loaded for as long as it lasted: the check read with `level.getBlockState`, which on a server takes a ticket for the chunk, good for one tick, before looking whether it is there. With at most 1,024 positions watched in all, the check's budget for a tick, every chunk was read every tick and no watched zone ever unloaded (a garden plot of 896 did this); with more, it depended on the boxes, and a lone one of 56 x 16 x 56 did unload. Since 0.18.1 every read a watch makes takes no ticket and skips a chunk that is not there. A holder can now count on three things: a watched zone unloads once nothing else holds it; the watch goes on, keeping what it expects; and a change made while the zone was away is told once it loads again. The api is unchanged. Nothing else in Heddle reads the world on a tick; a target's `stillThere` reads the same old way, but only when its caller asks, and none of Stint's askings repeats every tick: a touch, a chunk load, an entity joining, a broken block, and a stint's completion. A mod that checks blocks every tick must read through `getChunkSource().getChunkNow`, never `isLoaded` and then `getBlockState`.

# As built in 0.18.2: nothing under the wireframe (B-207, 2026-12-16)

The author, playing Stint 0.8.0 on Heddle 0.18.1: "The outline should not draw in front of spikes/the web." Scenes are drawn before the translucent blocks and face-set outlines after them, laid over the whole frame with no depth test, so a vein's lines crossed every spike and ribbon; drawn after the block outlines, they crossed a flash's too.

- **What is in sight of the frame's scenes is cut out of a face-set outline's picture** (props, drawings and bodies, from any mod) before the picture is laid over the frame. The world's depth is copied before the first prop is drawn, so a spike behind rock cuts nothing, and rock still does not hide the lines.
- **Every face-set outline** goes through that picture, whatever its edges, seen through or depth tested, so a trace area's lines keep off its strokes too.
- **The see-through order** is face-set outlines, block outlines, chip outlines, x-ray guides.
- **A press goes to the nearest pick volume that takes its button.** Before, a right-click on a spike that takes only attack went to the game even with a web that takes use under it (found by the veins' session, for B-206's clicks). The hover stays with the nearest volume.
- **Under the test switch:** `/heddle test draw faces over` shows the case without a vein.
- The author passed it on 2026-12-16: "Test G was a success, works as expected". Its new order hid a flash's outline behind the vein (the next section).

# As built in 0.18.3: lit blocks seen through the vein again (B-209, 2026-12-16)

The author, on 0.18.2: "It appears the recall game no longer lets me see the lighting of blocks through the vein?"

- **The cause:** the game's `NO_DEPTH_TEST` render state sets nothing (a depth function of "always" is skipped), so a type using it is tested or not as the drawing before it left things. Under Sodium the see-through stage starts with the test off, so block outlines drawn first were seen through everything. Since 0.18.2 the face outlines come first and leave the test on.
- **Without Sodium** the game fires that stage with the test on, so there the outlines were never seen through blocks, in any version before this one. The pack has Sodium.
- **Also touched,** whenever a face outline was shown: chip outlines and the x-ray guide drawn the `cull` way (since 0.17.0 with one seen through and drawn frontmost-only, in 0.18.2 with any). The guide's default way sets its own depth test and was never touched.
- **The fix:** `SeenThrough.STATE`, which switches the test off, for every Heddle type seen through blocks; the pass puts the test back as it found it.
- The author saw it working on 2026-12-16.

# As built in 0.19.0: a drawing that darkens its surface (B-219, 2026-12-16)

The author, on the vein's chiselled line: "the tint seems to be more of a full overlay, when it should just be darkening the color of the pixels underneath it".

- **The api (additive):** `Blend` (`TINT`, `DARKEN`) as the last part of `Drawing.Ribbon`, `Drawing.Mark` and `Drawing.Decal`; the old constructors make tints. In `DARKEN` the rgb is what the surface is multiplied by and the alpha the strength; `Blend.dark(strength)` is a plain darkening.
- **On the cracks' ground:** it is drawn with the shader, blend and depth offset of the game's block-breaking cracks, at the stage just before the game draws those. Its blend leaves twice the source times the surface, so the source is half of what the surface keeps. Under Iris that type takes the shader pack's `gbuffers_damagedblock` program; Complementary Reimagined's writes the colour alone, unlit, and leaves the rock's material as it was.
- **Layers hold only if each kind is drawn at once.** Iris keeps the game's buffers until a flush that groups types by their blend (the crack blend last, types of one blend in reverse of their first use), with a shader pack on or off; ImmediatelyFast keeps every buffer source the game makes until it is ended, unsorted types first. So drawings go through a source of Heddle's own, ended whenever the type changes. Two kinds stay in the game's buffers (with `cue_draw = "shared"`), where Iris's order holds and not the layers': those on an entity, which would be covered by it, and tinted decals at a free point.
- **What is drawn later:** under Iris mobs, block entities and props come after the drawings. A drawing on a block has the block's depth behind it; a tinted decal at a free point may reach past the edge (a recall's flash), so it waits and is blended over them.
- **The fallback** is a client setting, `drawing_darken = "tint"`: whether a shader pack draws cracks in a way of its own can't be asked.
- **The flicker was Heddle's:** the cue's render type is sorted by distance from the camera at every draw and writes no depth, so of two strips on one line the one on top changed with the view. Drawings have unsorted types of their own now, decals too, and go by layer over all the scenes; marks lie at their ribbon's height; bodies come first, since a ribbon may lie on one.
- **A ribbon's turn back** (found by B-218): where a web's leg goes out and back, the strip going out took the other's side at its tip and was twisted. Each keeps its own now.
- **The wire:** a sent decal, ribbon and mark each end with the blend; the network version is "8", so client and server must be updated together (a 0.18 side and a 0.19 one refuse each other at login). A stored tint has no word for it, so older files read as before.

# As built in 0.20.0: an uneven dark (B-223, 2026-12-17)

The author, on the same line once it darkened its rock: "The darkening could also use some noise, so it's not all the same darkness. Say, a 30% variance in brightness with where it currently is being the center of that 30%."

- **The api (additive):** `Drawing.Mark` ends with a `grain`, 0 to 1, for a mark in `DARKEN` alone (refused on a tint): how far apart the strengths of its darkening lie, its own in the middle. The old constructors make an even mark.
- **The pattern belongs to the place:** one grey picture over 4 blocks (`assets/heddle/textures/drawing/grain.png`, a placeholder made by `tools/grain-texture.js`), 16 pixels to a block in step with the block's own, laid by world position. It does not move with the viewer, the ribbon or the mark, and every player sees the same.
- **A texture, not a colour for each corner:** Complementary Reimagined takes one colour for a whole quad of a crack. A texture is made for each colour and grain, the last 32 kept, so neither may change from frame to frame.
- **As a tint** (`drawing_darken = "tint"`) it is uneven by the same amount.
- **The wire:** a sent mark ends with its grain; the network version is "9", so client and server must be updated together. A stored even mark has no word for it.

# Open questions

- **Photon's two switches** (the tint from code and the code-built beam, off since 0.11.0): both passed in the second trial with shaders off (the author, 2026-12-13: "Everything regarding photon seems to work"); **answered (100, 2026-12-13): "A. If I see issues we can go from there."**, so they switch on now, in the carving release (above) unless the plan session puts them in a smaller release first.

- **Built in 0.11.0 on the author's answers of 2026-12-12** (B-152, merged the same day; `reference/research/2026-12-12-author-answers.md`): a stint takes input before any spell on blocks by kind, and on entities only while a stint runs on them; Photon's tint and the code-built beam ship behind two client switches, off, until he has looked at trial 2; the zone watch's MOB cause is not narrowed (a crop growing under a mob stays as built); American spellings are accepted beside British ones in the mods' data files (not yet built, B-162: Heddle's own files hold no colour key, so it starts where a mod first needs it, with a helper in Heddle's form codecs that reads either spelling and refuses both together).
- **Wanted by Knack's core, none blocking phase 2a** (B-124's sketch and its fit check, 2026-12-09, `reference/research/2026-12-09-knack-01-sketch-check.md`), to settle when Heddle next changes: (1) an owner's note on `Activity.end`, so "switched off by its player" and "stopped by a command" travel with Heddle's end reason (Knack records its own reason in a map meanwhile); (2) a client-safe condition that asks a stack's item ID or tag, without which an innate knack by item type cannot be declared; (3) a way for a condition type to declare that it reads the stack alone, since a tool type's conditions must (a client-safe condition may still read the world: `time_of_day`, `moon_phase`); (4) a sync channel that splits a large value: today a value past `SyncPayload.MAX_VALUE_BYTES` (1,000,000 bytes) is logged and not sent, so a player who joins holds nothing and one already connected keeps the old value after a `/reload`; 64 KiB is the guidance the pages give, not a cut-off (corrected 2026-12-09: the fit check's finding 8 called 64 KiB a hard ceiling).

- **A describer per data component type, so a mod draws another mod's values?** Proposed by Qualia's display segment (B-098, 2026-12-02), not built, to settle before phase 2b: on the pattern of mergers, a mod registers "the lines for this component's value" (`RegisterHeddleEvent.describer(type, describer)`, a describer giving a list of text lines from a context and a value), and any mod asks Heddle for the lines of a stack's or a cell's data. Qualia would register its formatter, and Stint, Effluvia and Hand and Hearth would show qualia without naming Qualia ([Qualia's contract](/apis/suite-qualia.md), "As built in 0.3.0"). **[proposal]**

- **One merger per component type, or several?** Answered in 0.2.0: one.
- **The made notice or outcomes, or both?** Answered in 0.2.0: both are kept, and they share the outputs.
- **How does the script gas engine answer the medium interface before the port?** Answered in 0.3.0: through `HeddleEvents.medium`, a script engine in the same slot a Java engine takes.
- **Is a rule ever evaluated on the client? Answered [author, 2026-12-04]: "option 1 plus the service, but I want the default value to be server-only typing."** Asked by the review round (the ledger's A2: Qualia's tooltip already evaluates formulas on a client, where a server-only type answers 0). The call, built in 0.6.0 but for the service ("As built in 0.5.1 and 0.6.0"):
  - **Every rule type says whether it can answer on a client, and the default is that it cannot.** A type is server-only unless its author declares otherwise, so a type nobody thought about is never trusted on a client.
  - **A rule is evaluated on a client only when every type in it has declared that it can.** Otherwise the client does not guess: it shows nothing for that rule, or asks the server.
  - **Heddle supplies the asking as a service:** a mod tells Heddle that a player is watching a rule, the server evaluates it and sends the answer when it changes, at a limited rate. Each later mod (Knack, Stint) uses it and builds no syncing of its own.
  - Open inside it, for the signatures sketch: which of Heddle's and Qualia's own types declare that they answer on a client; how fast the service re-evaluates; whether the service is built in the round's fixes or with Knack (answered 2026-12-09: with its first caller, "Deferring is fine.").
- **Does a number need a unit?** A quale's reading, a heat and a gas amount are all plain numbers; a rule that compares two of them cannot tell if they are comparable.

[^fable5]: Fable's third round: section 1, row 7 (what a reading returns before the port), and section 2, "Chunk loading for gas sites" ("is anything simulating here?").
[^plan]: The gameplan: "The suite", "Heddle" ("Three registries", "Shared services"), "The third review" ("Gas sites and chunk loading", "Fit to publish"), "What professions as data means", "Build order" and decisions 9 and 18.
