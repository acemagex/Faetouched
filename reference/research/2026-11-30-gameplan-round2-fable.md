# Gameplan, second round: Claude Fable 5.2 answers the Gemini analysis (2026-11-30)

A research note, not a decision. Written in two passes. The first read the revised gameplan and Gemini Neon XHigh's first-round analysis in full and my own side's first round only for its decision tables, under a tight usage limit. The second, after the author lifted the limit, read my side's first round in full, the passages of the part-by-part page and the textile plan that open points rest on, and the jars behind every conclusion that depended on one. Marks: **concede**, **hold** or **third option** on every open difference; **[checked]** means I read it in a jar or file for this note; **[unverified]** means I did not.

**Verdict in one line:** ready to start phase 0 with ten named changes (section 6). Nothing left between the two analyses needs a third round. Two of the ten are new findings that neither first round made; six things are the author's taste.

**The agreed core, at a glance.** Both sides now agree on: the seven mods; the three registries; the shared services; placed items out of the library; three layers for "professions as data"; the Prospector first, split in two; both floors for the builder; Effluvia deferred behind the medium interface; compatibility mods only where there are mixins; everything `faetouched:`; the item model for equipment; no rebuild of cultivation; and a first release cut after the Tailor's first stages.

## 1. The merge, judged

**It took the right things.** The three registries over a Knack-to-Qualia dependency, the services, placed items out, the three layers for rule 1, the 2a and 2b split, the wear slice, the longer phases: all are what both analyses support, and the marks on them are fair.

**Two things it took are wrong as combined.** Neither first round could see them; both come from putting one side's quality model beside the other side's facts about recipes.

1. **Variants alone do not carry a quality: the ordinary recipe matches a graded stack too, and the first match wins.** The plan says "generated variants are the baseline for every recipe type". A vanilla ingredient ignores components, so raw copper carrying a grade still matches the ordinary smelting recipe. Vanilla picks the first recipe that matches, in the order recipes were loaded **[checked: `RecipeManager.getRecipeFor` is a filter and `findFirst` over its per-type collection]**. So with a variant beside the ordinary recipe, which one runs is an accident of load order, and when the ordinary one runs the grade is lost with no sign. Phase 1's play stop ("a graded item through a furnace and a press") would pass or fail by luck. The fix is small but must be in the plan: Qualia supplies an ingredient type that tests the quality and nothing else, and for every recipe that gets variants the generator also rewrites the ordinary recipe's input to "carries no quality". NeoForge's own component ingredient has a strict mode **[checked: the `strict` field]**, but it would refuse a renamed stack, which is why Qualia should have its own.
2. **"Absence means plain, the middle" opens a laundering route.** Any recipe with no variant gives a fresh stack with no component. If absence is the middle level, a botched, below-plain item passed through such a recipe (nine raw ore into a block and back, a storage mod's compacting, any other mod's recipe) comes out plain. The bottom level then means nothing wherever such a recipe exists, and every recipe added by any mod is a new route. It also sits badly with the floor: if a no-skill finish gives plain, then trying and failing gives worse than not trying, which is the wrong lesson for the newest player. Fix in section 3, row 10.

**Lost from Gemini's analysis, and should be in the plan:**

- **A stint on a station needs more than a lock.** Gemini's `StationSessionTarget`: the stint must hold the piece against hoppers (the plan's reservations cover this), read the station's live state (the bed's heat), and write its result back into the station without destroying it. The plan has the first only. Under the registries the second is a number and the third an outcome, but the plan never says so, and phase 4 is built on it.
- **The real stack travels with every act on the world.** Gemini's `ToolUseEvent`. The plan answers it with "the astral tool must break with its real stack", which is the case, not the rule.
- **A lock that is abandoned must time out** (idle or distance, about thirty seconds). The arbiter row lists logout, death and travel; not a player who is knocked away and never returns.
- **The variant budget.** Both first rounds gave one (Gemini: nine per stackable item, hard cap twelve; Fable: three levels, two qualities at most on anything that stacks). The revised plan kept the three levels and dropped the cap on how many qualities a stackable item may carry. The textile plan already uses two on every product (grade and quality, nine recipes per Create step) **[checked: its sections 1 and 1.6]**, so the cap is already reached there.
- **Trust the client's timing, with a loose bound on the server.** Gemini said it plainly; the plan's timed-input row can be read either way.
- **Effluvia's Create half.** The plan carries this, correctly. I confirmed the fact behind it (section 4).
- **Other mods that add enchanting content** (Gemini names Modest Magic **[unverified]**) belong in the ledger, and the ore viewer's cards (EMI Ores) will mislead once veins are stints.

**Lost from Fable's analysis, and should be in the plan:**

- Two decisions it added: **how the game is hosted** (a dedicated server or a player's world; it sets what the build must test) and **what a gas-coupled process does while unloaded** (the plan mentions it under Effluvia but not among the decisions).
- **Momentum and Surge as a vanilla attribute modifier.** The first round found `BLOCK_BREAK_SPEED` in vanilla 1.21.1 and that `Player` reads it, which turns two of 2a's three knacks from effect code and a sync payload into data. The part-by-part page still describes a break-speed event and a synced value **[checked: its line for Momentum]**; the revised plan does not mention the cheaper route. It shortens 2a.
- **Unbreakable is a property of the block, not of a place.** Ore a player has placed is as unbreakable as ore in the ground, and a builder cannot tunnel through a vein. The no-skill finish covers both, which is a further reason decision 1 should include it and not only loose deposits.
- Two risks: **Create moving the pack's blocks** (a contraption carries a block entity's data, not saved data beside it), and **two quality systems** if AgriCraft stays (its seeds carry their own stats **[unverified]**).
- **Teaching, and reading by colour.** Ponder for KubeJS and Patchouli are installed; no play stop says how a first-time player learns a stint, and nothing says how a player who cannot tell the tempering colours apart reads the bed. Pillar 5 depends on the first.
- **A line on the tooltip of a graded input** saying when a recipe will not keep its grade. With row 10 that loss is always downward and always visible.

**Stated more strongly than its evidence:**

- *"Create's own pipes and tanks compare fluids with their components, so the doubt is now Multiblocked2."* Comparing on transfer is not carrying through a recipe. A mixer or a spout makes a fresh fluid stack exactly as a furnace makes a fresh item stack. The doubt is every fluid recipe, plus Multiblocked2's tanks. The spike row should ask both.
- *"Create's recipe index sets aside ingredients that are not simple."* True, and now read in full (section 4), but narrower than the plan and Gemini's analysis imply: only the basin uses that index, and only a recipe **all** of whose ingredients are component ingredients becomes a candidate for every lookup.
- *"Reliable Remover ... [checked: the mod is enabled]"* and *"Create: Extended Wrenches ... [checked: the mod is enabled]"*: the marks covered only that each is enabled. Both claims are now confirmed further (section 4), so the text can stand with better marks.

**Attribution.** I found none that is wrong. Two choices are marked as one analyst's when they were the session's pick between two: "wear from knacks needs no interface" (against Gemini's event) and "keep Easy Anvils until the bench" (against Gemini's "disable all five and add a scribe's desk"). Both belong in the table of differences. One mark is too generous to my side: the vein stint's length and quit cost are in the ore section but missing from the table of differences.

## 2. Answers to Gemini's points

Only points my side did not make, or made differently.

| Gemini's point | Answer | Reason, and what would settle it |
|---|---|---|
| Knack depends on Qualia | **Disagree** (settled by the merge) | The registries give the same reach and also cover gas and knack grants. Gemini's "Clean Hand" case (a knack that preserves a grade) is an outcome Qualia registers |
| `StationSessionTarget` | **Agree with a change** | No new interface: a reservation for the lock, a number for the read, an outcome for the write. But the plan must name the three as one contract and write it on paper in phase 0 |
| `ToolUseEvent` | **Agree with a change** | No separate event. Heddle's "act as a player" takes the real stack and the kind of action as arguments, always, and calls the ordinary damage method on that stack. Wear then needs no listener that looks at the hand |
| A sparse chunk store in Heddle | **Disagree** | Section 3, row 3 |
| Left-click arbitrator shared with Better Combat | **Agree** | It is the plan's timed input and arbiter. It moves Better Combat's place: section 3, row 6 |
| Generated variants fall out of Create's recipe index | **Agree with a change** | The mechanism is as Gemini says **[checked]**; the reach is the basin only, and only recipes with no ordinary ingredient at all. A graded item mixed with water stays indexed by the water. The benchmark is still worth an hour; it is no longer a reason to expect failure |
| Lean to one pinned patch into Create | **Disagree as the first choice** | Section 3, row 1. But the first new finding in section 1 raises the cost of variants, so the gap between the two routes is smaller than my side said |
| Project an assembled tool's qualities onto its top-level component | **Disagree for now** | Knack and Stint can read into parts through "this stack contains these named stacks". A projection is a second copy that must be kept true. Settles itself if a Create filter on assembled tools is ever wanted |
| Gas carries a tier through distinct gas IDs | **Agree** | As the stated exception to "a gas loses quality". Nothing to build until a chain needs it |
| Trust client timing | **Agree** | Five friends. The spike's feel test is the judge |
| Lock times out after about thirty seconds | **Agree** | Add to the arbiter |
| Phase 2 as one three-to-four-week piece with all five knacks and a stint | **Disagree** | 2a answers "is skill on a pick fun?" two to three weeks sooner, and that answer decides whether 2b is worth building. Gemini's own play stop 1 is kept, as 2b's |
| Hooks named `onSubSlotTick` and the like | **Agree with a change** | Callbacks, yes; none named "tick". The plan's "settle from this state over this many ticks" is what lets an unloaded site catch up. Gemini's own tempering-bed case shows why: a five-second sample skips a ten-second window, so the window must be computed from a curve, not sampled |
| Four host blocks for Hand and Hearth (layer, slot surface, vessel, process site) | **Agree** | As the first list of block kinds for phase 3; the plan names none. Whether it is four is for the paper scripts to show |
| Disable all five anvil and enchanting mods and add a scribe's desk | **Disagree** | Keeping Easy Anvils costs nothing and removes a build item. Once enchantments are gone an anvil only renames and repairs. Revisit when Haft and Helm's bench exists |
| Cut worn-armour drawing from the first version | **Agree** | Both cut lists have it; the plan's phase 5 should say "armour drawing last or never" |
| Four flagship professions first | **Agree with a change** | Section 3, row 13 |
| 20 to 40 weeks hidden in phase 6; 14 to 20 months in all | **Agree** | It is the reason for the cut line. My side gave no total; Gemini's is the one to plan against |
| A scribe, a hammer, a spark test: instruments | **Agree** with the session's wording | A reader is a number shown; one that starts a sequence is a stint |
| The pack's rendering stack is beta and alpha | **Agree** | In the plan's risks already |

## 3. The open differences, closed

| # | Question | Position now | |
|---|---|---|---|
| 1 | Carry through Create | Variants stay the baseline, because furnaces and crafting tables need the generator whatever Create does: a patch saves only Create's share of it. Two things I now grant. Gemini's index point is real, though narrower than stated (section 4). And variants cost more than my side said: each needs the ordinary recipe rewritten as well (section 1). So set the benchmark's pass mark **before** running it, test which recipe wins as well as what it costs, and keep one pinned patch at the one place a result is assembled as the named fallback. Quality carries from one named input per recipe; two graded inputs do not meet on a Create machine | **Hold**, with Gemini's fallback accepted. Same as the session's lean |
| 2 | Qualities on fluids | Gemini's fact removes my "three mods' tanks to check" reason for Create. It does not answer recipes (a fresh fluid stack) or blending in a tank. Write Qualia against "anything that holds components"; decide before the Alchemist, after the tank and mixer checks | **Concede** to the session's lean |
| 3 | State on a site | Of Gemini's four users: process sites are block entities; the vein scar disappears under row 8; placed-block qualities are not in the plan (row 11); gaslogging is parked. No user is left. If the author picks the scar, it is a small saved-data map, still not a chunk store | **Hold** |
| 4 | Knacks per tool | Slots are typed in data. Ship 2a with one active slot, which both sides want. Whether a tool also has a passive slot is a number to set at the 2a play stop, not a shape to argue now | **Third option** |
| 5 | The first stint | 2a already builds a timed strike on a block face: Tempo striking is "the fade from blue to gold on the looked-at block, the window judged locally" **[checked: the part-by-part page]**. So in 2b an in-world strike step is mostly reuse, and a HUD stint would test less than 2a did. In the world first. The HUD step stays as the fallback if the feel check fails | **Concede** |
| 6 | Better Combat | Both first-round answers are wrong on two counts. Timing: the clash is a left click and arrives in phase 2; Haft and Helm is phase 5. Mechanism: no mixin is needed. Better Combat acts only on a stack that carries weapon attributes, yields to mining when a block is targeted, and offers a per-player switch a mod can set **[all checked, section 4]**. So it is a few lines of optional code beside Heddle's arbiter that sets that switch while a timed action runs. No separate jar, by the rule both sides share (a separate mod only for mixins or hard references into a changing mod) | **Third option** |
| 7 | Knack acquisition | Gemini is right that with nothing, phases 2 to 5 cannot test *choosing*. So the "labelled placeholder" becomes a plain item that puts a knack on a tool or swaps it, freely: Gemini's cord with no craft around it. The envelope must therefore allow a conferred knack to be both swappable and fixed. Cords and mastery are the first candidate for the real loop, designed after 2a | **Third option** |
| 8 | What quitting costs | Always resolves, with one clarification my side left out: **beats not played count as the lowest level**, not as the average so far, or one good beat and a walk away gives a perfect vein. Then quitting cannot farm, needs no saved state, and a crash costs part of one vein. Gemini's scar needs saved state and punishes a disconnect as well | **Hold**, clarified |
| 9 | How long | They nest. Five to eight seconds for an ordinary vein, growing with its size to a ceiling of thirty. A number in data, tuned at the 2b play stop | **Concede** |
| 10 | *(not in the table)* What absence means | On anything that exists without the suite (ore, ingots, wood), **absence is the lowest level** and skill only adds: plain, good, fine. Losing the component can then only lower a grade, so no recipe launders, the first-match accident of section 1 fails in the harmless direction, and trying is never worse than the floor. It also matches the textile plan, whose levels run 1 to 3 with 1 lowest. A botch is a named flaw on a part, which no bulk recipe consumes. The pack's own items can write all three levels explicitly, as the textile plan does. If the author wants below-plain stock, the generator must list every recipe that would launder it, including other mods' | **Third option** (changes my side's first round, which asked the author this and recommended the middle) |
| 11 | *(not in the table)* A graded item placed as a block | Loses its quality, like a gas, unless its block is the pack's own and keeps it (the textile plan's fabric block does). Say so in Qualia's rules; row 10 makes the loss harmless | Both would agree |
| 12 | *(not in the table)* Java that one profession needs | The tree reader goes in the Dynamic Trees compatibility mod (both). Creatures are EntityJS. What is left is small and not yet real, so: allowed by exception, **made when the first case appears**, not in phase 0 | **Third option**; shrinks decision 5 |
| 13 | *(not in the table)* The cut | They nest: my line (Prospector, then the Tailor's first stages) is the first release; Gemini's four flagships are the second milestone | Both would agree |
| 14 | *(not in the table)* Wear from knacks | Section 2: the stack is an argument of "act as a player" | **Third option** |
| 15 | *(not in the table)* Renaming and the anvil mods | Keep Easy Anvils until the bench | **Hold** |
| 16 | *(not in the table)* Phase 2 in one piece or two | Two | **Hold** (section 2) |

## 4. Facts checked

Everything here was read on 2026-11-30 with `node tools/jar.js` on the installed jars, `javap` from Prism's bundled JDK on the NeoForge and Minecraft jars, or directly in the pack's configs and scripts. Nothing was run in game.

**Gemini's facts the plan rests on**

| Claim | What I read | Result |
|---|---|---|
| A component ingredient is not "simple" (Gemini: unverified) | `javap -c` on `DataComponentIngredient` in `neoforge-21.1.265-universal.jar` | **Confirmed:** `isSimple()` returns false, always |
| Create's recipe index sets such ingredients aside | The bytecode of `RecipeTrie$Builder.createRecipe`, `RecipeTrie` and `RecipeTrieFinder` in Create 6.0.10; a search for the index's users | **Confirmed, and narrower.** An ingredient that is not simple is replaced by one shared "universal" entry in the recipe's key; the rest of the key is unchanged. A lookup offers the universal entry plus every ingredient that an item or fluid present belongs to, and returns the recipes whose whole key is on offer. So a recipe whose **every** ingredient is a component ingredient is offered on every lookup, and a recipe that also has an ordinary ingredient (water, a second item) stays indexed by it. Lookups are cached by the set of contents (512 entries by default). The only user is `BasinOperatingBlockEntity`: presses, millstones, fans and crushers do not use it |
| Create compares fluids with their components | Not re-read (the session did); see section 1 for why it proves less than the plan says | |
| Better Combat hooks the client's left click | The bytecode of `mixin/client/MinecraftClientInject` | **Confirmed, with the detail that settles row 6.** It does nothing unless the held stack has weapon attributes. With attributes, a click on a block is left to mining when `isMiningWithWeaponsEnabled` is on, unless `isAttackInsteadOfMineWhenEnemiesCloseEnabled` is on and a target is in reach, in which case it swings. Hardness is not consulted for a solid block, so an unbreakable vein is treated like any block. Every path first checks `CombatFlags.isAttackDisabled(player)` and stands down if set |
| *(mine)* Better Combat can be made to stand down without a mixin | `javap` on `api/CombatFlags`; the pack's `config/bettercombat/client.json5` and `fallback_compatibility.json` | **Confirmed:** `CombatFlags.setAttacksDisabled(ServerPlayer, boolean)` is public API. The pack has mining with weapons on and attack-when-enemies-close on. The fallback rules blacklist IDs containing "pickaxe" and give attributes to IDs containing "axe". So a vanilla pick is never touched; an axe is, when a mob is near. An assembled tool can name its attack set per stack through `WeaponAttributesIdComponent` **[name only]** |
| Reliable Remover reaches anvils, loot and trades | `jar.js list` | **Confirmed [names]:** `config/EnchantmentRules`; mixins on `AnvilMenu`, `LootTable`, three loot functions, two villager trades, `EnchantCommand`, `EnchantmentHelper`. Rule syntax not read |
| Create: Extended Wrenches draws a multi-part item from data | `jar.js list` | **Confirmed:** `ExtendedWrenchItemRenderer`, `WrenchMaterialComponent`, and one small JSON file per material under `data/extendedwrenches/extendedwrenches/wrench_material/` |
| Zombies Break & Build breaks any hardness and restores blocks | `zombies-break-build.toml` lines 94 and 132 | **Confirmed:** `maximumBreakableBlockHardness = 0.0`, `brokenBlocksRestoring = true`. That zero means "no limit" is the mod's comment; how it treats hardness below zero is **[unverified]** |
| Easy Anvils edits name tags in hand | `easyanvils-server.toml` line 74 | **Confirmed:** `edit_name_tags_no_anvil = true` |
| The gas engine is 5,040 lines and wired into Create | Line counts and a search of both `faetouched_gases.js` scripts | **Confirmed:** 763 and 4,277 lines; the server script names `create:encased_fan`, `nozzle`, `fluid_pipe` and `mechanical_pump` among others |

**My own claims, checked for this round**

| Claim | What I read | Result |
|---|---|---|
| Vanilla takes the first matching recipe | `javap -c` on `RecipeManager` in the 1.21.1 client jar | **Confirmed:** `getRecipeFor` filters the type's recipes and takes `findFirst`; the collection is an immutable multimap, which keeps the order recipes were added. Whether KubeJS changes that order is **[unverified]** |
| A component ingredient can require an exact match | `javap -p` on `DataComponentIngredient` | **Confirmed:** a `strict` flag and constructors that take it |
| *(first round's risk)* FTB Quests cannot ask for "at least grade 2" | `javap` on `ItemTask` and its `ComponentMatchType` | **Confirmed, slightly better than feared:** an item task matches components as `none`, `fuzzy` or `strict`. "This exact grade" is possible; "this grade or better" needs one task per grade or a filter item. The market was not looked at |
| Tempo striking already draws a timed cue on a block face | The part-by-part page's abilities table | **Confirmed** (row 5) |
| The textile plan uses three levels on two qualities, lowest first | `prototypes/textiles/plan.md` sections 1 and 1.6 | **Confirmed:** `grade` 1 to 3 and `quality` 1 to 3 on every product; nine recipes per Create step; own machines take the minimum across inputs |

**What the checks add to the spike.** One row, in three places: with an ordinary recipe and a variant both present, which runs for a graded input, in a furnace, in the crafting grid and in a basin? And after the generator rewrites the ordinary recipe, does the graded input still find its variant and the ungraded one its ordinary recipe? This is the row phase 1's play stop stands on.

## 5. The sixteen decisions

**✓** marks those where I believe both sides now agree.

1. **The floor for ore:** both floors. A stint can be finished with no skill for the full count at the lowest level, and loose surface deposits stay mineable. ✓
2. **Effluvia:** triggered, not scheduled. Gas answers Heddle's medium interface from script now; port when the script first fails a need, and look again after the phase 3 play stop. ✓
3. **Compatibility:** a separate mod only where there are mixins or hard references into a large, changing mod (Create, Dynamic Trees, AgriCraft if kept); KubeJS, EMI and Jade as plugins inside each mod; Better Combat as a few optional lines beside Heddle's arbiter. ✓ (Better Combat's place is new, row 6)
4. **The Multiblocked2 line:** accept as reworded. ✓ (Gemini did not word it, and does not contradict it)
5. **A shared jar:** allowed by exception, made on first need.
6. **Quality's shape:** three levels, a score sets the mix, "unknown until assayed" cut, time-varying values in, two qualities at most on anything that stacks; and **absence is the lowest level** on anything that exists without the suite (row 10).
7. **A vein stint:** one steady beat ✓; five to eight seconds, thirty at most; quitting resolves it with unplayed beats at the lowest level; in the world first.
8. **The envelope:** typed slots with one active to start; conferred and derived both; wear as the cost; a conferred knack can be swapped or fixed.
9. **IDs and art:** everything `faetouched:`, through block classes the mods supply. ✓
10. **The bar:** removable without a crash, tested together, plus a dedicated-server load check. ✓
11. **Acquiring a knack:** a free swap item as the placeholder from 2a; the loop designed after 2a, cords and mastery first in line.
12. **Building equipment:** the item model now (nested parts, about ten items by verb); the experience after the wear slice. ✓
13. **Carry and fluids:** variants as the baseline, each with its ordinary recipe rewritten, a pass mark set first and a pinned patch as fallback; fluids designed for and decided before the Alchemist. ✓ (the rewrite is new)
14. **Cultivation:** do not rebuild; keep Dynamic Trees; AgriCraft decided late. ✓
15. **Switching enchanting off:** not before the ledger exists and knacks can be got in survival; Silk Touch's replacement first; test Reliable Remover; keep Easy Anvils until the bench.
16. **The cut:** first release at the Prospector and the Tailor's first stages; four flagships as the second milestone. ✓

## 6. Is it ready

**Ready to start phase 0, with these changes to the plan's text, most important first.** None needs code before phase 0; the first is also a spike row.

1. **Carry needs the ordinary recipe rewritten, not only variants added** (section 1). Qualia gets an ingredient type that tests a quality alone; the generator rewrites the ordinary recipe beside every variant; the spike tests which recipe wins in a furnace, the grid and a basin.
2. **Decide what absence means** (row 10): the lowest level, or the middle with a laundering list in the generator.
3. Name the stint-on-a-station contract in Heddle: reserve, read a number, write an outcome. Paper in phase 0, code in phase 4.
4. "Act as a player" always takes the real stack and the kind of action.
5. The quit rule: unplayed beats are the lowest level; a lock times out on idleness or distance.
6. Better Combat moves from Haft and Helm to a few optional lines beside Heddle's arbiter, in phase 2, using its own switch. The spike row becomes a confirmation.
7. Restore the variant budget: two qualities at most on anything that stacks, enforced by the generator.
8. Reword the fluid row of the spike (recipes and blending, not only tanks) and the basin row (only recipes with no ordinary ingredient leave the index), and give both benchmarks a pass mark before they are run.
9. In 2a: a free knack-swap item, so the play stop tests choosing as well as using; and Momentum and Surge as a vanilla attribute modifier if a ten-minute check shows the client follows it.
10. Add to the decisions: how the game is hosted; what a gas-coupled process does unloaded. Add to the play stops: how a new player is taught a stint.

**Left for the author alone:** the floor (decision 1), Effluvia's timing (2), what absence means (6), whether a tool gets a passive slot (8, at the 2a stop), and whether quitting should sting more than "the rest is the lowest level" (7).

## Problems hit and claims not checked

**Problems hit**

- One command in the first pass used `cd` where the brief asked for absolute paths, and the project's command check printed its "prefer absolute paths" note. Nothing failed; every later command used absolute paths.
- The first pass was written under a usage limit that was then lifted. Its concessions and holds all survived the wider read; what changed is the first item of section 1 and of section 6 (found only by reading `RecipeManager`), row 6 (found by reading Better Combat), and the narrower statement of the recipe-index point.
- The global instructions ask that every issue be logged through the lessons triage. This task allows one output file, so nothing was logged elsewhere; this list is the record. None of it is a lesson that would change anything next time.
- No tool call failed. The Blockbench connection is down (refused); it was not needed.

**Not checked (taken from Gemini's analysis, my side's first round, or the gameplan as written)**

- Which recipe a basin takes when several are offered, and whether KubeJS reorders recipes: both need the game.
- How Create's other machines find a recipe (I read only that they do not use the index).
- Terrastorage and the other storage mods' handling of components; EmiAccelerator's digest; the tester-pack tool's local-jar rule; Tooltip Overhaul.
- Multiblocked2 and LDLib2 tanks; Create's fluid recipes; that Multiblocked2's script events can write a quality on an output (the textile plan says so; I did not open `knowledge/apis/mbd2-machines.md`).
- Whether the client follows a server-set break-speed attribute modifier (my side's first round marked it as memory).
- Modest Magic's enchanting content; AgriCraft's per-seed stats; Harvest with Ease; the market's matching of components.
- Reliable Remover's rule syntax; whether Zombies Break & Build tests hardness below zero.
- Every week estimate, Gemini's and mine: judgement, nothing measured.

**What I read:** the round-two brief; the revised gameplan in full; Gemini's first-round analysis in full; my side's first round in full; the abilities rows of `knowledge/proposals/systems-suite-components.md`; the lines of `prototypes/textiles/plan.md` on grade and quality; four pack configs and the two gas scripts' line counts; and classes in five jars (Create 6.0.10, Better Combat 2.4.0, Reliable Remover 3.9.4, Create: Extended Wrenches 2.0.2, FTB Quests 2101.1.39) plus NeoForge 21.1.265 and the 1.21.1 client jar. I did not open the first-round brief, the four research notes, `gas-mod.md`, `mbd2-machines.md`, decision 0013 or the vision: no open point turned on them.
