---
type: Proposal
title: The systems suite, the spike plan
description: The in-game checks of phase 0 of the systems suite; the author approved its three tiers on 2026-12-01. Twenty checks in three tiers by what they need (nothing but the game and installed mods; throwaway KubeJS scripts behind a local gate; a throwaway Java mod), each with what the author does, a pass mark set beforehand and what changes if it fails; the four that can change the architecture come first. Every row of the gameplan's spike table is either a check here or named as moved out. Tier A, tier B and C1 ran on 2026-12-01; tier A ran again with real Qualia values on 2026-12-05 (B-119).
tags: [java, kubejs, testing, architecture, qualia, stint]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
mods: { create: "6.0.10", kubejs: "2101.7.2-build.381", mbd2: "21.1.3", qualia: "0.9.1", bettercombat: "2.4.0+1.21.1", create_power_loader: "2.0.5-mc1.21.1", effortlessbuilding: "4.2", ftbxmodcompat: "21.1.15", tooltipoverhaul: "2.2.0", polymorph: "1.2.0+1.21.1", create_mobile_packages: "0.7.8", create_better_belt: "0.1.4", supplementaries: "1.21.1-4.1.7", sophisticatedbackpacks: "3.26.27", terrastorage: "1.3.2" }
sources:
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "The spike", "Qualia", "The third review" and "Build order")
  - id: fable5
    resource: ../../../reference/research/2026-11-30-gameplan-round3-fable.md
    title: Third round, Claude Fable 5.2 (what each failed check would change; the classes read)
  - id: gemini5
    resource: ../../../reference/research/2026-11-30-gameplan-round3-gemini.md
    title: Third round, Gemini Neon XHigh (the two short tests it proposed; Multiblocked2's recipe handling)
---

# The systems suite, the spike plan

Part of phase 0 of [the gameplan](/proposals/systems-suite-gameplan.md) (backlog B-086).[^plan] The gameplan's spike is a table of questions, "each row a yes or no in game, with a pass mark set before it is run". **[plan]** This page turns that table into a plan the author can approve: what each check needs, what the author does, what counts as a pass, and what a failure would change.

**Approved.** The author, on 2026-12-01: "The three tiers for the spike look good." **[author]** The verdict is "adopted": the checks below are being prepared as part of backlog B-086, tier A first.

**Marks.** **[author]**: the author's own words, in quotation marks, as the gameplan records them. **[plan]**: stated in the gameplan. A mark covers the sentence or question it follows, and nothing else in its table row. **A sentence with no mark is the session's proposal,** and that includes every pass mark: each is a suggestion for the author to change before the check is run. Where part of a pass mark carries **[plan]**, the plan states what it expects there; using that as the pass mark is still the session's proposal.

**Why it comes before any mod code.** Four of these checks can change the architecture. Learning that after Heddle exists would mean rewriting it.

# What the session cannot do

The session cannot play the game. It can read the game's logs, run the pack's headless dedicated server, read jars, and write scripts and code. So every check that needs eyes or hands is the author's, and the plan is written to keep those short: about an hour for tier A, an hour for tier B, an hour for tier C.

# The three tiers

| Tier | Needs | Written by the session | Risk to the pack |
|---|---|---|---|
| **A** | The game as it is, in a creative test world | A checklist with exact commands | None |
| **B** | Throwaway KubeJS scripts and one Multiblocked2 test machine | Scripts that do nothing unless a local gate file exists | Low: inert without the gate, removed afterwards |
| **C** | A throwaway Java mod | A small Gradle project in `suite/spike/`, beside `fixes/` | Low: its jar is in the mods folder only while testing and never goes into the tester pack |

# How this page follows the gameplan's table, and where it does not

Every row of the gameplan's spike table is a check below or is listed under "Moved out of this spike". The table has fifteen rows; several hold more than one question, so one row can become several checks.

| The gameplan's row, in short | Here |
|---|---|
| 1. A carry rule writes qualia from a KubeJS callback and a Multiblocked2 script; a graded input passes a furnace, the grid and a Create machine with a plain result | B1, B2, A3 |
| 2. Where a fresh stack is made, and whether the component survives | A2, and C2 with the real component |
| 3. The timed strike and the block-face cue | C3 |
| 4. The break-speed attribute | A1 |
| 5. Better Combat's switch | C4 |
| 6. A stalled output slot; two fluids in a pipe, a tank and a basin | B6; A6 |
| 7. Fluid data through a mixer, a spout and blending in a tank; through Multiblocked2's tanks | B8; B7 |
| 8. A Multiblocked2 script writes qualia on an output | B2 |
| 9. Hardness -1 against building mods | B3 |
| 10. A Java mod's block class from a KubeJS startup script | C1 |
| 11. A deployer holding an assembled tool | Moved out |
| 12. A number type beside vanilla's; a stint's prop entities | C5 |
| 13. The tooltip under Tooltip Overhaul; a callback for a few hundred sites; every jar on a dedicated server | C2; B5; moved out |
| 14. A quest or the market asking for "this grade or better" | B4 |
| 15. The recipe pipeline's round trip | Moved out |

Four things differ from the gameplan's table, and each is part of what the author is asked to approve:

1. **The order.** The gameplan says the Multiblocked2 row "moves to the top". **[plan]** It is first here too (B2), but it needs a script written, so A2, which needs nothing written, is run while that script is made.
2. **Where two questions are tested.** The stalled output slot is tested only on the Multiblocked2 test machine (B6), because a vanilla furnace's result carries no data and cannot show it. Fluid data in a mixer and a spout is tested with script-marked water in tier B (B8), not with potions, for the reason B8 gives.
3. **Three checks are not rows of the table.** A4, two kinds fed to one input slot, is the session's addition. A5 is the short test Gemini proposed for Create's stock keepers and gauges, which the gameplan records. **[plan]** A7 tests the chunk-hold fact the reviewers read differently, of which the gameplan says the spike keeps the row, though the table does not hold one. **[plan]**
4. **Four checks are moved out,** listed at the end.

# The checks

"First" marks the four that can change the architecture: B2, A2, C1 and C3.

## Tier A: nothing to write

| # | Question | What the author does | Pass mark | If it fails |
|---|---|---|---|---|
| **A1** | Does the client follow a break-speed attribute set on the server? **[plan]** | Raise the player's block-break-speed attribute with the vanilla attribute command, then mine stone; once in single-player now, and once on a dedicated server when tier C's checks, which need one too, are run | Stone breaks at the faster rate and no block flickers back | Momentum and Surge are driven by NeoForge's break-speed event with a mirror on the client, which is more code in Knack |
| **A2 (first)** | Where is a fresh stack made, and does the component survive? **[plan]** | Take raw iron carrying a custom-data component through each thing the gameplan names: belts, vaults, packages, funnels; Polymorph; storage compacting; Create: Mobile Packages, Create: Better Belt, Sophisticated Backpacks, Supplementaries, Terrastorage | The data is intact after everything that only moves or stores. The two that craft, storage compacting and Polymorph, are expected to give plain items. Wherever the data is lost, that is a place a fresh stack is made, and it is written down | Each such place joins "where qualia are lost"; if belts or vaults are among them, a compatibility hook is needed before phase 1's play stop |
| **A3** | Does a graded input pass through a furnace, the crafting grid and a Create machine as an ordinary input with a plain result? **[plan]** | Smelt, craft and crush the same raw iron, after doing each once with plain raw iron as a control | Accepted each time; the result carries no data | A recipe type that refuses a graded input is listed, and the Qualia contract's central claim gets an exception |
| **A4** | Two stacks that differ only in data, fed to one input slot: does anything get lost? | Feed two kinds of marked raw iron through a hopper into a furnace | The second kind waits; nothing is destroyed or duplicated | A defect in the game or a mod, to report |
| **A5** | What do Create's stock keeper and factory gauge do with ten values of one item? | Put ten differently marked stacks in a vault linked to a stock ticker and a gauge set to plain raw iron | Nothing crashes; the author judges whether what they see is tolerable | A crash is a defect in Create or one of its addons, to report. If the author finds the result intolerable, a filter is needed. The gameplan names a filter that reads "this quale at least X" as the first compatibility hook likely to crop up. **[plan]** It would be needed as soon as graded items reach the pack's stock keepers and gauges, which is phase 2b at the earliest, when veins first give graded ore |
| **A6** | Two fluids of one kind with different qualia in a pipe, a tank and a basin: refused, or can a combine rule be hooked in? **[plan]** | Pump two different potions into one pipe, one tank and one basin; Create holds potions as one fluid with different data, by the reviewers' reading of its classes, which has not been run | The pipe and the tank refuse the second potion. The basin's input holds two fluids (a reviewer read this in Create's basin class), so it may keep both side by side: that is a pass too. In no case are the two blended into one, and nothing is lost | If any of them blends the two into one, find out what it kept: a combine rule would have to hook there |
| **A7** | Does a held chunk still get random ticks with nobody near? | Place Create: Power Loader's chunk loader, turning, beside a crop; plant a second patch far away with no loader as a control; release steam a few blocks from the crop, speed crops up and leave the dimension at once for a few minutes | The crop by the loader has grown and the control has not; and the steam, which is gone from open air within about two minutes when the gas engine runs, is gone on return | If neither patch grew and the steam is gone, the wheat's light and farmland are checked and the run repeated in daylight; only if it repeats is it read as a held chunk without random ticks, and then Effluvia's port must not rest on them. The two reviewers read this fact differently. **[plan]** If steam is left, the chunk was not held and the run is repeated; the checklist says how to read each case |

## Tier B: gated scripts

| # | Question | What the author does | Pass mark | If it fails |
|---|---|---|---|---|
| **B1** | Can a KubeJS callback write data on a crafted result, per craft? **[plan]** | Craft a test recipe by hand, then with a mechanical crafter | The result's data follows the input's both ways | If only by hand: a carry rule on a grid recipe is for hand crafting, and the Qualia contract says so. If a callback cannot write the data at all: carry rules on grid recipes are applied by Qualia's own code when something is crafted, not by a script, and phase 1's first carry rule runs that way |
| **B2 (first)** | Does a Multiblocked2 script write qualia on an output, item and fluid? **[plan]** | Run a test machine twice with two differently marked inputs | The second run's output carries the second input's value, for an item and for a fluid | What pays for a grade in phase 2b is the market alone, and a vessel of the pack's own has to come earlier |
| **B3** | Does anything remove a block of hardness -1? **[plan]** | Aim each thing the gameplan names at a test block: Effortless Building, Sophisticated Building and a Zombie Break & Build zombie. For "mods that set blocks directly", try what is to hand (a Create drill, an explosion) and add anything found in play | The block stays every time | That mod gets a config rule, or Heddle's "break" reservation has to reach it |
| **B4** | Can a quest or the market ask for "this grade or better"? **[plan]** | Hand in two marked items to a test quest that uses FTB XMod Compat's script filter. For the market, which is the pack's own script, run a test command that reads the mark off each stack in a container, as the market's intake reads its block's inventory. This reads tier B's stand-in mark; reading the test mod's own component, which stands in for Qualia's, from a script is part of C2 | The quest takes the one at or above the mark and refuses the other; the command reports each stack's value correctly | Quests ask through a task of the pack's own script. If a server script cannot read the value, the market cannot pay for a grade, and phase 2b has no payer but a machine |
| **B5** | What does a script callback cost for a few hundred sites? **[plan]** | Nothing: the session runs it on the headless server | Under half a millisecond a tick for three hundred sites settling once a second | Callbacks are batched, or the vocabulary of data grows so fewer are needed |
| **B6** | A machine whose output slot holds an item with one value when the next result has another: does it stall? **[plan]** | On B2's test machine, leave the first run's output in the slot and start the second | The machine waits and uses up no input | The pack's Multiblocked2 recipes must never write a value that can differ between runs into a slot that is not emptied. A stalled machine is the pack maker's to design around. **[plan]** |
| **B7** | Does fluid data pass through Multiblocked2's tanks? **[plan]** | Pump two different potions into the test machine's tank, then read the tank from a script | The second is refused; the script reads the first one's data | Graded fluids cannot go through Multiblocked2 machines, and fluid processes wait for Hand and Hearth's vessel |
| **B8** | What happens to fluid data in a mixer, a spout and blending in a tank? **[plan]** | A test command puts water carrying a test mark into a tank. Run it through a mixing recipe and a spout, then pump differently marked water into the same tank. A potion will not do here: Create's spout copies a potion's contents into a fresh bottle whatever else the fluid carries, so it would pass falsely (a reviewer read this in Create's potion class) | The mixer and the spout take the marked water as ordinary water and give a plain result, and the tank refuses the second water, as the gameplan says of ordinary recipes and of tanks. **[plan]** Nothing is lost | A recipe that refuses marked water is an exception to the Qualia contract's central claim for fluids. A tank that blends the two has to be read for what it kept |

B8 depends on a script being able to make a fluid that carries a test mark and put it in a tank. The session confirms that before the author is asked to run it; if a script cannot, B8 moves to tier C's test mod.

## Tier C: a throwaway Java mod

The test mod stands in for Heddle and Qualia. It is neither, and nothing in it is kept.

| # | Question | What the author does | Pass mark | If it fails |
|---|---|---|---|---|
| **C1 (first)** | Can a Java mod's block class, with a block entity, be used from a KubeJS startup script? **[plan]** | Place the test block, put something in it, leave and re-enter the world | It places, saves and reloads; the session confirms it loads on the dedicated server | A startup-folder loader can be added later. **[plan]** It would then have to be built before phase 3a, since Effluvia's blocks are the first to need it |
| **C2** | Does the qualia tooltip show under Tooltip Overhaul? **[plan]** And does a component of the mod's own survive as A2's stand-in did, and can a server script read it? | Repeat A2's belt, vault and package with the real component; read the tooltip; run a test command that reports the component's value from a script | Intact after each; the line is readable; an item at the default value stacks with a plain one; the script reports the right value | The component's encoding is changed, or the tooltip is drawn another way. If a script cannot read the component, Qualia's KubeJS plugin has to give scripts a way to read it before phase 2b, or the market cannot pay for a grade |
| **C3 (first)** | Does a timed strike judged on the client feel right on a real connection, and is the block-face cue drawn correctly under Sodium, Iris and Highlight? **[plan]** | Strike ten beats in single-player and ten on the test server, with shaders off and on | Nine of ten register in single-player and eight of ten on the server; the cue is visible and steady with shaders on | The window is widened in data first; if the cue cannot be drawn on the block, it moves to the HUD |
| **C4** | Does Better Combat stand down when its switch is set, with an axe near a mob? **[plan]** | Mine with an axe beside a mob, switch off, then on | No attack swing while the switch is set | A compatibility patch into Better Combat, which the plan had hoped to avoid |
| **C5** | Can a mod register a number type beside vanilla's, and are a stint's prop entities swept on save and load? **[plan]** Are they made again from the record? | Place a test prop on plain stone, leave the world, return | No clash in the log; exactly one prop is there after the reload | Props are not entities: the client draws them at their anchors from the record it is sent. A vein has no block entity, so a block entity's renderer is not an option. If the number type clashes: Heddle keeps its numbers in a registry of its own, apart from the game's |

## Moved out of this spike

Three of these are rows of the gameplan's spike table; the fourth is a check the gameplan promises elsewhere. Moving them out is part of what the author is asked to approve.

- Every jar on a dedicated server with only its declared dependencies. **[plan]** It needs the real jars, so it is a build check from phase 1 on, run by the session.
- A deployer holding an assembled tool. **[plan]** There is no assembled tool before phase 5.
- The recipe pipeline's in-game round trip. **[plan]** It is unapproved and belongs to another proposal.
- Qualia's hooks into Create's machines, which the gameplan says get their own spike row. **[plan]** The author moved the hooks up to the Tailor's first stages. **[plan]** The session reads Create's classes for where an output is made before phase 3b and proposes the check then.

# What the author was asked, and the answer

**The answer (2026-12-01):** the three tiers are approved, in the words quoted at the top of this page. The three choices were not named in it, so all three are still open to the author. Until they are answered the session works on three assumptions, each of which the author can overturn: the four differences from the gameplan's table stand, the four moved-out checks included; the checks are run in the author's own instance and not in a copy; and every pass mark is a suggestion the author may change before that check is run.

The question as it was put, three approvals:

1. **Tier A.** Nothing is written but a checklist. It asks for about an hour of the author's play.
2. **Tier B.** Scripts under the pack's KubeJS folders that return at once unless a local, git-ignored gate file exists; one generated Multiblocked2 test machine; test IDs of the form `faetouched:spike_...`. All of it is removed when the spike ends.
3. **Tier C.** A Gradle project at `suite/spike/`, built the way `fixes/` is. Its jar is copied into the mods folder for the test and taken out after.

And three choices:

- **The four differences from the gameplan's table** listed above: accept them, or keep the table as it is.
- **Where to test.** In the author's own instance, with the gate file (recommended: nothing to set up), or in a copy of the instance.
- **The pass marks.** Each is a suggestion. C3's, how many strikes of ten must register, is the one that most needs the author's own number.

# The checklists

What the author follows in game is [the spike's checklists](../../../prototypes/suite-spike/README.md): tier A is written there; tiers B and C are added as their scripts and test mod are built.

# Recording the results

Each check gets one line here when it is run: the date, pass or fail, and what was seen. The gameplan's spike table and any contract a result touches are updated in the same commit.

## Tier A, 2026-12-01

Two sources. The author's own play, in their words. And the test world's automatic run (`minecraft/local/test-world/New World/latest.json`, run `2026-12-01T19-37-03-137Z`), which the author let count for A4 and A7: "As long as A4 and A7 are unlikely to be affected by being player ran, they can pass automatically."

- **A2: pass for every row run; four rows not run.** The author: "The create belt, funnel, and chute did not lose the spike:1 data. I did not test the rest of those cases." The test world: a depot, a Supplementaries sack and a Sophisticated backpack each took 8 marked pieces in and out with the mark intact (through their item handlers, not by hand), and 8 marked with 8 plain went through a hopper, chutes and an item vault and came out in separate stacks. Not run: a package, Create: Mobile Packages, Create: Better Belt, Terrastorage's sort. The two rows that craft (the compacting upgrade and Polymorph) were not run either; A3 answers what crafting does.
- **A3: pass.** The author: "smelting, crafting, and crushing all lose the spike:1 data". The test world agrees: marked raw iron smelted like plain (4 of 4) and the ingots are plain; the grid and crushing recipes accept it by recipe lookup.
- **A4: pass.** The author: "The spikes didn't stack, and blocked non-matchine spikes from entering the furnace. Once the furnace smelted a stack, the next one could enter, and smelted like normal, adding to the non-spiked iron output." The test world counted 16 pieces in and 16 ingots out, with none left behind.
- **A6: pass, all three.** The test world: a fluid tank took 1000 of the first potion and refused the second; a basin took 1000 of each and kept them side by side. The pipe, in the later watched run (`2026-12-01T21-20-42-287Z`, with the rig built by script): the first potion went through a pump and pipe into the target tank in about 50 ticks; the second stayed in its source, refused, and nothing was lost.
- **Tier A is finished (2026-12-01).** That watched run passed A2, A3, A4, A6 and A7 again (A7: the loader's wheat at a mean age of 6.8, the control at 0, the same 180 of 180 samples), and the author confirmed the run's chat link to the results file works ("\"open the results\" works."). A1's dedicated-server half is the only part left, and it goes with tier C.
- **A7: pass, both halves.** The test world: the wheat by the loader reached a mean age of 6.0 of 7 (3 7 7 6 4 7 7 7) while the control stayed at 0; of 180 one-second samples the loader's chunk was loaded in 180, the control's in 0, and a player was near a patch in 0; 2 steam blocks were in the loader's chunk at release and none at the end. So a chunk held by Create: Power Loader's loader gets random ticks with nobody near, and gas keeps moving there. That settles, for this loader, the fact the two reviewers read differently.
- **A1: pass, on a dedicated server (2026-12-09, B-121).** The author joined the held server (`runs/2026-12-09T204752Z-hold` in the headless scratch folder: one login, made an operator, no refused connection, no network warning, stopped with exit code 0) and ran the steps of `prototypes/suite-spike/a1-server.md`. The author: "Headless test passed; changing block break speed to 4 increased break speed as expected." So the game follows a break-speed attribute the server sets, and Momentum and Surge can be plain attribute modifiers. The author named the pop-back when asked ("No blocks popped back at break speed 4", 2026-12-09). One limit of what was seen: the server was on the same computer, with no network delay, so it shows a steady value being followed, not the moment a speed falls under real latency (the Knack sketch's margin covers that on paper; the 2a play stop's run on the joinable server is where it is seen). It was also the first real, signed-in join of the held server: NeoForge's mod check let the game in.
- **A5: known from the code, not run; the author judged it tolerable for now** ("Yes, those are tolerable for now.", 2026-12-01; so no filter is needed before graded items reach stock networks, phase 2b at the earliest) (the same researcher's follow-up reads of create 6.0.10, bytecode, in the same note; the screen's drawing code is unread):
  - **The stock keeper's list shows one entry per value.** `InventorySummary.add` splits by item and components, the network summary merges the same way, and the list sent to the keeper's screen is those entries flattened and sorted. Ten marks and plain raw iron are eleven entries; stacks with the same mark merge.
  - **A factory gauge set to plain raw iron counts only the plain stacks.** `FactoryPanelBehaviour.getLevelInStorage` asks the summary for its filter stack with item and components compared, and its requests and promises compare the same way. A gauge set to a marked stack counts that mark alone. A filter item in the gauge would not act as a pattern.
- **A2's four unrun rows: known from the code, not run** (a researcher's bytecode reads of the installed jars, 2026-12-01, `reference/research/2026-12-01-spike-a2-code-reads.md`; nothing was run in game, and with no source clone of Create the reading is of call sequences, not of source). All four keep the component:
  - **Create's packages** (create 6.0.10): a package holds its contents in the vanilla container component, which copies each stack whole; the packager copies and inserts existing stacks and compares with item and components (`PackagerBlockEntity.attemptToSend`), so a request for plain raw iron does not pull marked raw iron; unpacking copies and shrinks.
  - **Create: Mobile Packages** (0.7.8): it moves the package stack itself and saves it with the game's own stack codec.
  - **Create: Better Belt** (0.1.4): its belt's block entity extends Create's and uses Create's belt handler; its mixins touch no stack.
  - **Terrastorage** (1.3.2): sorting and merging compare item and all components and move or copy existing stacks. The bridge that shows a NeoForge container to it (`NeoItemStorage` in the Forgified Fabric API's transfer module) rebuilds the stack from a variant that carries the full component patch, so it keeps them too. Its nearby quick stack probably does not reach an item vault at all, since it uses only slotted storages of 27 slots or more: a question of reach, not of loss.
  - Two side findings about matching, neither a loss: a Create filter set not to respect data treats marked and plain raw iron as one item (`FilterItem.testDirect`), and Create's stock summary keeps them as separate entries (`InventorySummary`), which bears on A5.

# How the checks are run from here **[author, 2026-12-01]**

The author, after the first test world runs: "These are absolutely automatable tests. You could spawn the various test setups with the items loaded in, and check at the end whether they match the expected output. I do not want to construct all of these cases one at a time. That is the whole reason for the test world." And: "this seems like a bunch of unnecessary test cases. The code has been read. We know how item handling should work for basically all of A2. If we are testing things, it should be the cases that we are unsure of."

Three rules follow, and they hold for tiers B and C as well (the session's wording of them):

1. **A check is a test in the test world.** Its setup is placed by script with its items loaded, and its result is read by script. The author is asked only for what a person alone can judge: how something feels, how something looks, whether something is tolerable.
2. **Only what is unsure is tested.** A case whose answer is known from reading the code is written down as known, with the class it was read in, and is not run.
3. **Fewest steps, least time** (added by the author later the same day: "The furnace tests are excessive; you only need to smelt one item to verify whether it loses data. You only need to smelt two items, one for each data type, to verify whether outputs stack. Carry these principles forward; minimize processing time where possible. If something can be tested in fewer steps successfully, it should be tested in as few steps as necessary."). A test uses the smallest setup and the fewest items and steps that answer its question, and ends as soon as the answer is known.

Applied to what is left of tier A (the session's proposal, which the author can change):

| Check | What is left | What happens to it |
|---|---|---|
| A2 | A package, Create: Mobile Packages, Create: Better Belt, Terrastorage's sort | Read in each mod's code first. A row the code settles is written down as known. A row it does not settle becomes an automatic test. **Done 2026-12-01: all four are known to keep the component (lines above), so none becomes a test** |
| A2 | The compacting upgrade, Polymorph | Dropped: both craft, and A3 shows crafting gives a plain result |
| A3, A4, A7 | Nothing | Closed |
| A5 | The whole check | The test world builds the stock network with the ten marked stacks in it and reports how many lines the stock list shows and what the gauge counts. Whether that is tolerable stays the author's judgment, from the report or from one look. **Changed 2026-12-01: the code read settled both numbers (lines above), so no stock network is built; the judgment is put to the author on those** |
| A6 | The pipe | An automatic test: the world builds the pump, the pipe and the tanks and reads what the target tank holds. **Done 2026-12-01: passed** |
| A1 | The single-player half | Dropped: in single-player the two halves of the game cannot disagree, so it could only show that the attribute exists. The dedicated-server half stays with tier C |

The tier A checklist in `prototypes/suite-spike/README.md` is kept as the record of what each check asks; nobody is asked to build its setups by hand any more. Tier B's brief and tier C's are cut the same way before either starts.

## Tier B, cut by the three rules (2026-12-01)

The author: "Tier B first". Before its session was briefed, a researcher read the installed jars and the Multiblocked2 and LDLib2 source clones for the checks that code could settle (`reference/research/2026-12-01-spike-tier-b-code-reads.md`; Create is bytecode only; nothing was run). The cut is the session's proposal.

| Check | Outcome | Why |
|---|---|---|
| **B2 (first)** | **A test** | Whether a Multiblocked2 script can write data on a run's output, item and fluid, has only been read as an API, never run |
| **B1** | **A test** | The same for a KubeJS callback on a crafted result, by the recipe's own call and in a mechanical crafter |
| **B5** | **A test** | A timing: only a run gives it |
| **B4** | **One small test; the rest dropped from the spike** | The test world already reads and writes a custom-data mark on stacks in containers by script, which is what the market's intake needs. Left unsure: whether a script can read a component type that a mod registers, by its ID. The quest half (a custom task, since a filter is impossible) is built with phase 2b, when something pays for a grade |
| **B6** | **Known, not run** | A Multiblocked2 run whose output cannot merge into its slot is refused before any input is taken: the recipe logic simulates the insert, and the slot merges only the same item with the same components. Read for a single output slot |
| **B7** | **Known, not run** | Its tanks fill only with the same fluid and the same components |
| **B8** | **Known, not run; one case moved** | Create's mixing and filling match a fluid by the fluid alone, so marked water passes as water, and their outputs are made fresh from the recipe. One exception read: filling a held item that has its own fluid handler hands it the whole fluid stack, data included. Unread: sequenced assembly, which goes to the check of Create's hooks before phase 3b |
| **B3** | **Known for most; no test in tier B; a finding for the design** | Below |

**B3's finding: a destroy speed of -1 does not by itself protect a block.** Read in code: Zombie Break & Build refuses it; Create's drill, saw, pistons and contraption assembly refuse it; vanilla's pistons refuse it. But Effortless Building's break and replace modes do not test it (in survival its default only lets a player break blocks they placed themselves; how it counts a block placed by a script or by world generation is unread); Sophisticated Building refuses it in survival and not in creative; Create's plough breaks any block with no collision shape; and an explosion looks only at blast resistance. Unread, by name: Dynamic Trees, Harvest with Ease, Lighting Wand, Create Ore Excavation, Create: Mechanical Extruder, Create Cobblestone, and Create's terrain zapper, symmetry wand, schematicannon, roller and rope pulley. So an ore vein cannot rest on -1 alone. It needs what the plan already names as the fallback, Heddle's "break" reservation reaching whatever removes the block, with a high blast resistance and a solid shape. The two unread classes (Effortless Building's placed-block tracker; Sophisticated Building's server-side placement check) and the unread mods are read before phase 2b, when veins are built; tier B places no test block.

## Tier B's results, 2026-12-01

Built by its own session on `task/B-089` (three commits, all reviewed; merged as `4ed239f`) as four tests in the test world behind a gate file, `minecraft/local/spike.json`; how to switch it on and what to remove afterwards is in `prototypes/suite-spike/tier-b.md`. **All four pass on a headless dedicated server** (the session's second run, in a server world given the test dimension by a datapack). **And all four pass in single-player, in the author's own instance** (the author's run, 2026-12-01, 15:48 local, run `2026-12-01T22-48-56-610Z`, two seconds, no script errors in the server or client log). Tier B is finished.

- **B2 (first): pass.** A Multiblocked2 script can write data on a run's outputs, item and fluid, taken from that run's input. Both outputs left the machine plain and each carried its own run's mark, 1 then 2, after the script stamped it. So a designed recipe can run in a Multiblocked2 machine, as the plan assumes. In single-player, where Multiblocked2 also sends its events to scripts on the client side, the result was the same: each run's trace shows the mark read when the run began and stamped when it ended, on an output that carried none before.
- **B1: pass, both rows.** A KubeJS callback writes data on a crafted result per craft, by the recipe's own call and in a Create mechanical crafter. The result must be set with `event.success(stack)`; a returned value is thrown away, which the earlier API note had wrong.
- **B5: pass.** In the author's instance 13.9 microseconds a call, 0.21 ms a tick; on the headless server 10.9 microseconds a call, 0.16 ms a tick for 300 sites settling once a second, against a budget of 0.5 ms. The call is made from Java, so the figure includes the crossing a mod's hook would make.
- **B4: pass.** A server script reads a mod's own component by its ID: `stack.get('create:package_contents')` returns a package's contents.

Tier B alone takes about two seconds of a run.

## Tier C, cut by the same rules (2026-12-01, the session's proposal, awaiting the author)

A researcher read the installed jars for each tier C check (`reference/research/2026-12-01-spike-tier-c-code-reads.md`; bytecode, nothing run).

| Check | Outcome | Why |
|---|---|---|
| **C1 (first)** | **One automatic test, with the smallest possible Java mod** | The route is read in code: a startup script registers another mod's block class with `createCustom` on the block registry; blocks are registered before block entity types, so the mod's block entity type can name the script's block; nothing differs on a dedicated server. But no installed mod and no pack script does it for a block, so it has never run. The mod needs one block class with a block entity and nothing else |
| **C2** | **Known, not run** | A mod's own component with a codec is saved, sent and compared like any other, so A2 need not be repeated with it. Tooltip Overhaul draws vanilla's own tooltip lines, so a mod's lines appear; whether it ever overrides a line's colour is unread and is seen the first time Qualia draws a line, in phase 1 |
| **C4** | **Known, not run; no Java needed** | Better Combat's switch is `CombatFlags.setAttacksDisabled` or the player tag `bettercombat_disabled`, settable from a server script; flagged, it leaves vanilla attack and mining untouched. Confirmed in play when Knack uses it, phase 2a |
| **C5** | **Known, not run** | The number provider registry is an ordinary one (Twilight Forest and FramedBlocks add to it). A prop entity is saved with its chunk like any entity unless its type is made never-saved (`noSave()`), which is what a stint's props need so that a prop respawned from the record is not doubled |
| **C3 (first)** | **A person's judgment; when it is built is the author's choice** | How a timed strike feels on a real connection, and whether its cue shows under shaders, cannot be read. It needs client code and a server a player can join. Nothing before phase 2b depends on it |
| **A1's server half** | **A person's judgment, no mod** | The break-speed attribute on a dedicated server. Needed before phase 2a. Needs the same joinable server. **Passed 2026-12-09** (the results above) |

The headless server tool cannot be joined as it stands (a random port each run, a whitelist with nobody on it, and it stops after its commands); it would need a hold option.

**The author's choice (2026-12-01): "Yes, C1 now".** C1 is built now, as backlog B-092, with the suite's first Gradle project. C3 moves to just before phase 2b, where its client code can be the first step of the real Stint, and A1's dedicated-server half to just before phase 2a, the first phase that uses break speed; the joinable server is built with whichever comes first. With C1 run, the spike is done for phase 0.

## C1's result, 2026-12-01

Built by its own session on `task/B-092` (two commits, both reviewed; merged as `5468f47`): a throwaway mod `faetouched_spike` at `suite/spike/` that supplies one block class and its block entity and registers no block; a startup script that registers `faetouched:spike_c1_block` from that class with `createCustom`; and the test `C1` in a new module C. How it is switched on and off, and what to remove, is in `prototypes/suite-spike/tier-c.md`.

**C1 passes on the headless dedicated server**, all four rows, in six ticks. **In single-player, in the author's instance (2026-12-01, 16:20 local, run `2026-12-01T23-20-58-250Z`): the first three rows pass and the fourth is not yet answered.** The game loaded with the mod and the script-registered block (the only complaint in the log is the expected missing model), the block is the mod's class, it has the mod's block entity, and the marked item reads back. The save-and-reload row ended as `error`: the test took the chunk as unloaded after two ticks, but it came back as the same block entity object, never written out, so that run says nothing about saving. That was a fault in the test's unload signal on the integrated server; nothing in the run pointed at a fault in the registration route. **Fixed and run again by the author the same day (16:51 local, run `2026-12-01T23-51-28-648Z`): all four rows pass in single-player.** The test now waits until the old block entity is marked removed, which happens only after the chunk is saved; the chunk was saved and evicted after six ticks, and a new block entity filled from saved data held the iron with its mark. **C1 is finished, and with it the spike for phase 0:** of the four checks that could change the architecture, A2, B2 and C1 have passed, and C3 is moved to just before phase 2b.

- **The block and its block entity type: pass.** The block is in the registry as the mod's class; the mod's block entity type was built after the script registered the block, the order the code read predicted, and it accepts the block. The mod finds its block by class, so it never names a pack ID.
- **The block entity: pass.** A placed block has one of the mod's class.
- **The item: pass.** A marked raw iron put in reads back with its mark.
- **Save and reload: pass.** The game unloaded the chunk and loaded it again; the block entity there was a new object filled from saved data, still holding the iron and its mark.
- **With the jar out:** the test says `skipped`, nothing is registered, and no script error is logged.

The route used is the plain one, `createCustom`, which needs nothing from the mod but the class. The other route, a builder type the mod registers through a KubeJS plugin class, was read in KubeJS's source and not run: it would add a block item, a loot table so the block drops itself, generated models and a display name, and KubeJS's block property methods, at the cost of a plugin class in every suite mod. Which route the suite's mods offer is a choice for phase 1's design. Not yet seen: the client side, where this block has no model or name.

Also built with it: `tools/spike.js` (installs or removes the test jar without touching `reference/`), and `tools/headless-test.js --test-world <ids>`, which runs test world tests on the dedicated server.

## Tier A's rerun against real qualia (B-119)

Phase 1 (Heddle 0.6.0 and Qualia 0.9.0) is built, so tier A's five value-carrying checks (A2 to A6) are updated to ask their questions with a real quale instead of the stand-in custom-data mark, as the author asked on 2026-12-02 ("We will rerun against real qualia after we are done with phase 1"). **Run on a headless server on 2026-12-05** (`node tools/headless-test.js run --flat --test-world A`, test world run `2026-12-05T20-29-14-975Z`, Heddle 0.6.0 and Qualia 0.9.0 installed): A2, A3, A4 and A6 pass, each as the stand-in mark did on 2026-12-01, so nothing in Qualia's contract is contradicted; A5 the author judged tolerable the same day, after which module A went off again and B-119 closed; A7, which carries no value and was not changed, came back inconclusive (below).

- **A2, pass:** `a_purity` 70 came back intact from the depot, the Supplementaries sack and the Sophisticated backpack, and one graded and one plain raw iron went through the hopper, chutes and item vault and came out in separate stacks with the value intact. Its three rows that were never the script's (the belt, funnel and chute from the author's own play; the two dropped; the four known from the code) say `skipped` as before.
- **A3, pass:** the crafting grid and Create's crushing accepted graded raw iron, and the furnace's ingot is plain (no stored `a_purity`).
- **A4, pass:** the second (`a_purity` 70) waited behind the first (30); both smelted into one plain stack of 2 ingots; nothing lost or doubled.
- **A5, judged tolerable by the author** (2026-12-05: "Yes the stock keeper and guage is tolerable at this time."): by script the stock list holds 11 raw iron entries (1 plain and 10 graded at 10 to 100, 64 each, 704 in all), and the gauge set to plain raw iron counts 64. Every Create call the write run could not confirm on Rhino ran. What the keeper's screen and the gauge show with ten values of one item was the author's to judge (`/test start A5` in a test world, then the blaze burner behind the stock ticker), and it stands as it did on 2026-12-01 with the stand-in mark ("Yes, those are tolerable for now"): tolerable, in words that leave it open to come back to ("at this time").
- **A6, pass, and the one new answer:** plain water at `a_purity` 30 and 80 behaves as the two potions did: a fluid tank took 100 of the first and refused the second, a basin kept both side by side unblended, and a pipe and pump moved the first and left the second in the source, nothing lost. So two values of one fluid stall a tank or a pipe as the two potions did (one fluid, `create:potion`, holding different data), which is the stall the gameplan leaves to the pack maker to design around.
- **A7, inconclusive, cause unknown:** seven of the eight wheat plants beside the loader were gone at the end (ages `-1 -1 -1 -1 -1 -1 -1 7`), so the test rightly says the run tells nothing; the loader's chunk was loaded in 60 of 60 samples and the control's in 0. This is the first recorded run of the shortened A7: its recorded passes on 2026-12-01 were all in the author's single-player world, on the slower version (180 samples), and the test was shortened afterwards the same day (`229f1da9`: crop growth from 100 to 1000, the steam released at Y 316, a one-minute ceiling), with timings the test world's page already lists as unconfirmed; the runner and the headless tool have changed since as well. So the shortening itself, crop growth at 1000 while it runs, is the likely cause, and nobody has checked it. One look at the gas script found nothing that removes a crop. Noted as a seed in `ideas.md` (the reserve was at its cap of 20); it does not bear on qualia.

What each test now asks:

- **Test data and module:** one test quale `faetouched:a_purity` (`percentage`, default 0, `carriers: ["item", "fluid"]`, `combine: "weighted"`, in `minecraft/kubejs/data/faetouched/qualia/quale/a_purity.json`), and module A switched back on in `minecraft/kubejs/server_scripts/test_world/modules.js`. A7 carries no value and is unchanged. Each updated test reports `skipped` (or skips its qualia rows, in A6) when Qualia is not installed.
- **A2:** moves raw iron at `a_purity` 70 beside plain raw iron through the hopper, chutes and item vault column, and round-trips raw iron at `a_purity` 70 through the depot, Supplementaries sack and Sophisticated backpack handlers, reading the value back exactly and checking that graded and plain stay apart.
- **A3:** passes raw iron at `a_purity` 70 through the crafting grid and Create crushing recipe lookups and smelts one piece in a furnace, checking that each accepts it and gives a plain result with no stored `a_purity`.
- **A4:** feeds one raw iron at `a_purity` 30 and one at `a_purity` 70 through a hopper into a fuelled furnace, checking that they do not merge in the input slot, nothing is lost or doubled, and both end as one plain stack of 2 iron ingots.
- **A5:** builds the stock network (item vault holding 1 plain stack and 10 stacks at `a_purity` 10 to 100 of 64 raw iron each, packager, stock link, stock ticker with a blaze burner keeper behind it, and a factory gauge set to plain raw iron), verifies the 11 summary entries and the gauge count by script, and ends asking for the author's judgment on what the keeper screen and gauge show.
- **A6:** keeps its three potion rows (`fluid tank`, `basin`, `pipe and pump`) and adds three matching rows (`fluid tank (qualia)`, `basin (qualia)`, `pipe and pump (qualia)`) using `minecraft:water` at `a_purity` 30 and 80, checking that the tank and pipe refuse the second value intact and the basin keeps both without blending.

[^plan]: The gameplan: "The spike" (the table of questions), "Qualia" (the stall is the pack maker's to design around), "The third review" (the Multiblocked2 row moves to the top; the chunk-hold fact the reviewers read differently; where a grade pays), "The author's answers" (the Create hooks and their spike row) and "Build order".
