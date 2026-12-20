---
type: Proposal
title: A magic system as a suite mod, and where each piece is built
description: The author's gem-and-staff magic design (2026-12-08, B-134) cut into pieces and placed in the systems suite. A spell mod of its own on Heddle, not knacks; gems as items carrying qualia; gem veins and spell sites as stints; spells, gems and trinkets as data over Java effect pieces; casting through the staff's own item use; elements as the game's own damage types; enemies answering a build through qualia on entities. What Heddle gains and what to fold into 0.10.0 now, where it sits in the gameplan, segments with play stops, risks, licence care, and the author's choices.
tags: [java, magic, suite, architecture]
status: draft
mods: { curios: "9.6.1+1.21.1", photon: "2.2.13", geckolib: "4.9.6", bettercombat: "2.4.0+1.21.1", playeranimator: "2.0.4+1.21.1", mbd2: "21.1.3", jade: "15.11.0+neoforge", emi: "1.1.24+1.21.1+neoforge", kubejs: "2101.7.2-build.381", entityjs: "1.5.3", ftbteams: "2101.1.12", modestmagic: "1.4.2", artifacts: "13.2.5", apothic_attributes: "2.11.0", dynamictrees: "1.7.2" }
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
sources:
  - id: rwtalk
    resource: ../../.claude/handoffs/antigravity-rift-wizard-conversation-talk.txt
    title: The Antigravity conversation "Rift Wizard Magic System Design" (8862490b), the author's turn and Gemini's reply, extracted 2026-12-10 (git-ignored; the full steps are in antigravity-rift-wizard-conversation.txt beside it)
  - id: mipltalk
    resource: ../../.claude/handoffs/antigravity-5a694e80-conversation-talk.txt
    title: The Antigravity conversation "Magic System Implementation Plan" (5a694e80), the same opening message and Gemini's plan, written without the pack's knowledge base (git-ignored)
  - id: seed
    resource: /ideas.md
    title: The seed "A staff magic system" (the author's design, 2026-12-08), with the Claude Code session "Gem-and-staff magic system plan" (transcript 3c3fe6a2, 2026-12-08 and 2026-12-09) summarised in it
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "The suite", "Heddle", "The lines between the mods", "Fit to publish", "Build order", "Decisions")
  - id: heddle
    resource: /apis/suite-heddle.md
    title: Heddle, the contract, as built to 0.8.0
  - id: heddledocs
    resource: ../../suite/heddle/docs/
    title: Heddle's pages (actions.md "The unused right-click", activities.md, player-data.md, sync.md, client.md, timed-input.md), Heddle 0.8.0
  - id: qualia
    resource: /apis/suite-qualia.md
    title: Qualia, the contract, as built to 0.9.0 (entities as carriers, effects, look)
  - id: knack
    resource: /apis/suite-knack.md
    title: Knack, the contract, as built to 0.2.3
  - id: tooltype
    resource: ../../suite/knack/src/main/java/dev/acemagex/knack/data/ToolTypeReader.java
    title: Knack's ToolTypeReader, which refuses a tool type with two active slots (lines 85-96)
  - id: stint
    resource: /apis/suite-stint.md
    title: Stint, the contract on main, with the author's answers of 2026-12-10 at its head
  - id: stintrework
    resource: /apis/suite-stint.md
    title: Stint's contract as reworked by B-133 (read on its branch on 2026-12-11, merged into main the same day as 6c2be466): the pieces table and Heddle 0.9.0 and 0.10.0 (H1 to H9)
  - id: survey
    resource: ../../reference/research/2026-12-10-suite-library-survey.md
    title: The suite library survey (Photon, GeckoLib, what stays the suite's own), 2026-12-10
  - id: modlist
    resource: ../../reference/modlist.csv
    title: The pack's mod list (Curios, Photon, GeckoLib, Better Combat, playerAnimator, Jade, EMI, KubeJS, EntityJS, FTB Teams, Modest Magic, Artifacts, Apothic Attributes; no other magic or spell mod)
  - id: critique
    resource: ../../reference/research/2026-12-10-magic-system-gemini-critique.md
    title: Gemini Neon XHigh's critique of this page (2026-12-11 UTC run), saved unedited
  - id: hooks
    resource: /apis/kubejs-hooks.md
    title: KubeJS hooks (the Modest Magic altar has no script hooks and picks an infusing result at random)
---

# A magic system as a suite mod

The author wants a magic system as an additional mod of the systems suite (B-134). This page cuts the author's design into pieces and says where each is built: in Heddle, Qualia, Knack, Stint, a new mod, a compatibility mod or the pack's data and scripts. It builds nothing and decides nothing. Gemini Neon XHigh's critique of it is asked for separately, as the author asked.

**Marks.** **[author]** is the author's call, with the author's words quoted beside it. **[Gemini RW]** is an idea from Gemini in the Antigravity conversation "Rift Wizard Magic System Design";[^rwtalk] **[Gemini MI]** from Gemini in "Magic System Implementation Plan";[^mipltalk] **[Claude 12-08]** from the Claude Code session of 2026-12-08.[^seed] **[built]** is read in the suite's code or pages at Heddle 0.8.0, Qualia 0.9.0, Knack 0.2.3. **[B-133]** is planned in Stint's reworked contract (B-133, merged 2026-12-11), not built.[^stintrework] **A sentence with no mark is this page's own proposal.** A model's idea is only an idea until the author takes it.

# What the author has said

**The design (2026-12-08), word for word.** The same message opens all three sources:[^rwtalk][^mipltalk][^seed]

> "I'd like to plot out a rough plan for implementing a novel magic system once the suite is ready.
>
> The player can find, mine, and refine raw gems. They can find, reveal, and catalogue spells in the world. They can carve, inscribe, and enchant staves. A staff can have up to 4 gems in it, corresponding to a modifier for each spell, which is the maximum number a player can have active. The spells can be swapped at an appropriate workstation with the spellbook only. The spells+gems will behave very much like Rift Wizard 3 spells+upgrades. We will add custom trinkets which grant benefits like the Rift Wizard 3 equipment does. This will allow the player to have emergent complexity and build variety, and will enable us to make more nuanced enemies which get harder or easier based on how the player has designed their staff. They may only have one active staff at a time."

In both Antigravity conversations this is the author's only message; everything after it is Gemini's. In the Claude Code session the author's only other words were "Not yet", to writing that plan up as a proposal page then.[^seed]

**Today (2026-12-10), starting this work:** "We're gonna add a magic system, as an additional mod. [...] Prioritize the info in Antigravity."[^b134] So the system is now a suite mod, no longer "once the suite is ready", and where the sources differ, Gemini's reply in "Rift Wizard Magic System Design" leads among the models' ideas. That conversation read the pack's knowledge base; "Magic System Implementation Plan" did not (it asks whether the game is real time or turn based), so it counts as support only.

**Read as fixed by the design itself:**

1. Gems are found, mined and refined.
2. Spells are found, revealed and catalogued, and the catalogue is a spellbook.
3. Staves are carved, inscribed and enchanted.
4. A staff holds up to four gems; each gem modifies one spell; four is the most spells a player has active.
5. Spells are swapped only at a workstation, and only with the spellbook.
6. Spells and gems behave "very much like Rift Wizard 3 spells+upgrades"; trinkets give benefits as that game's equipment does.
7. The aim is emergent complexity and build variety, and enemies that get harder or easier by how a staff is built.
8. One active staff at a time.

**The author's standing calls that bind this mod** (from the gameplan and Stint's head):[^plan][^stint]

- Every suite mod requires Heddle and no other suite mod (a mod marked standalone apart, B-214). A later suite mod may require another where that is functionally necessary: "if it winds up being functionally necessary for future mods, I don't mind other dependencies being required" (2026-12-09); if used, it is said in the mod's contract with the reason. As recorded, that allowance is about suite mods requiring each other; today no suite mod requires an outside mod (every outside mod a suite mod uses is optional), so requiring Curios would extend it, which is the author's call.
- No blocks or items are defined inside the mods; the pack registers them from classes the mods supply (decision 9). The mods are built to be fit to publish, with documentation and versioned formats (decision 10). Everything works on a dedicated server and in single player (decision 11). Creatures are EntityJS (decision 19).
- Mechanics are written in Java and tuned by data, as Knack's behaviours are (S1, 2026-12-10). Photon for effects through an optional hook, vanilla particles otherwise (L1); GeckoLib through a hook only where a model needs bones (L2).
- "Vanilla enchanting goes. Tools carry abilities that reward a way of using them" (the gameplan's direction). A tool never has two active knacks: "They should be mutually exclusive under all conditions" (2026-12-08).[^knack]
- "Actually, just ignore anything related to the market from now on" (2026-12-10).

**The staff was redesigned by the author on 2026-12-15 and 16, and [the contract](/apis/suite-cantrip.md) holds it (B-203).** What this page says of the staff is the older design and is kept as its history: there is no inscription and no capstone, a gem **is** a spell and no longer changes one, a permanent glyph carved on the same face changes it, every staff has four of each whatever its frame, the wood carries the bonuses by element, the enchantment is the break effect, and trinkets are curios that meet through named effects. The segments M2 to M6 below are re-cut there too.

**The author's answers to this proposal (2026-12-10, after reading it and Gemini's critique; not yet worked into the sections below, so where they differ these win).** **Choice 1, where it sits:** "Paper now, core after stint's play stop". **Choice 2, what a gem does:** "A gem effect is designed per spell. If it's not a valid fit, it just doesn't affect the spell. We can design the effects over time." So option (b): no universal rule by tag is assumed, and a gem with nothing designed for a spell does nothing to it. **Choice 3, what a cast costs:** "A cast costs per-spell charges, just like rift wizard. Spells may also have a cooldown." **Choice 4, elements as damage types:** "I will think on the damage types." Open. **Choice 5, trinkets:** "Optional hook." (Curios through Heddle's hook; no trinkets where Curios is absent.) **Statuses and resistances** (choice 11 and Gemini's objection): "even if statuses and resistances don't need qualia, they should hook into it for information. A qualia should be granted while a status or resistance is active." So the spell mod may own its statuses and its resistance rules, and each one that is active also shows as a quale on its carrier. **The game's hurt cooldown** (Gemini's addition): "we may need to change the damage system to disable in vulnerability periods for spells". **No charges, and what spells may harm:** "a player with no charges just doesn't get to use spells til they get more charges. Spells are tangible and problematic; of a player casts earthquake next to their machines and pets, that's the consequences of their actions". So there is no fallback attack at empty charges, and spells are not softened to spare the caster's own things. Choices 6 to 16 were answered the next day, below.

**The author's second round of answers (2026-12-11).** **4, damage types:** asked back: "Do other mods already have a concept of damage types? I presume Apothic Attributes, maybe Better Combat?" The plan session's answer, read from the installed jars: damage types are the game's own data (a `damage_type` registry with tags), Apothic Attributes 2.11.0 adds five of its own (bleeding, cold damage, fire damage, current-health damage, detonation) and tags such as `is_non_physical`, NeoForge has `is_magic` and `is_physical` tags, and Better Combat 2.4.0 defines none. Still the author's to decide. **6, carve, inscribe, enchant:** "Carving is performed on a felled  and stripped log, consuming it. The player uses a stave pattern, which will grant affinities towards a given playstyle: Summoning (summon damage/health/duration/range/quantity/charges), Sorcery (projectile spell damage/range/radius/num targets/charges), Ritualism (ritual channel time/damage/radius/charges), Enchanting (duration/radius/damage/charges). Inscribing grants bonuses related to a type of magic, depending on what we decide those tags look like, for example bonuses to fire, ice, or blood magic. Enchanting grants a capstone passive, usually framed as a clear tradeoff to build around. Carving will be a stint where the player has to chip around a highlighted model of the staff that is inside the wood, pixel by pixel, until it is free. Inscription will be a stint using a whittling tool to trace symbols on the staff. I will solve enchanting as a system later. Both of those stint systems should be adaptable to other use cases; chiseling away a series of blocks, and tracing a pattern." **7:** (a), the active staff is switched only at the workstation. **8:** (a), known spells are kept on the player and the book is a key. **9:** (a), gems are re-socketable and kept as nested stacks. **10:** (a), cutting a gem is a recipe now and a stint later. **12:** (c), a cycle key with sneak-scroll and four direct keys. **13, what a spell does in the world:** "The spells themselves will have more than just projectiles, and many will behave in novel ways (like lightning bolt damage all along a path that is traced x range in a direction, stopping at walls, passing through entities), so for sure these systems will be defined within the mod" **14:** "A is fine until I care about specific nuances, which we can build as needed" **15, the name:** "Cantrip sounds good" **16, scope:** "the scope should be large and varied, just like it is in Rift Wizard. A, B, and C will all be a part of it." **17, the workstation's screen:** "LDLib2 is fine as long as it's a required dependency anyways" (LDLib2 is in the pack because Multiblocked2 and Photon need it; a suite mod requiring it would be the suite's first required outside mod, which the plan session flags). **18, the first hour:** "A player will be given the questline to begin accessing each system of magic by an appropriate NPC when we design for that; to be specified later" **19, revealing a spell:** "Once per player. These will be in dungeons of scaling difficulty and accessibility, so that a player can't rush the best spells all at once. This also allows us to tailor dungeons to have different layouts, enemy types, etc, according to which spell it possesses, forcing the player to solve useful builds that work for one but not the other." Choice 11 (statuses) stands as answered on 2026-12-10. Only the damage types were open, and the author settled them the same day (next paragraph).

**Damage types (choice 4), the author, 2026-12-11:** "I don't think Apothic Attributes adds anywhere near the granularity we need. We'll have to define damage types ourselves in Cantrip. Fire, Ice, Lightning, Arcane, Physical, Dark, Holy and Poison sound like smart implements. We're basically mirroring the functions defined inside Rift Wizard here. I have the game installed, and I believe the info on what each enemy tag affects is in there. Start a new session to find whatever code we can for Rift Wizard 3. If they have an API, or source code, or anything, we can use whatever is accessible to save some suffering here." So Cantrip declares eight damage types of its own: Fire, Ice, Lightning, Arcane, Physical, Dark, Holy and Poison; whether they are also registered as the game's damage types, so armour and other mods see them, is for Cantrip's contract. A nested session (B-140) looks at what the author's installed copy of the game exposes and writes notes on its mechanics in the pack's own words. The care this page set out under "Rift Wizard's content, and licence care" stands: mechanics are learned from, and no code, names, text, art or lists of the game's content are copied into the mod, its data or this repository.

**The author's third round (2026-12-12), on the three forks Gemini named before Cantrip's contract.** **What recharges charges:** "Build the hybrid solution for cantrip's charges. If we need to rebalance the system will have the capacity for all avenues." So workhorse spells refill over time out of combat and heavy ones on rest, at a workstation or shrine, or by items and triggers, with every avenue built so the balance can move between them. **The screens:** "Cantrip's screens can rest on LDLib2." So Cantrip requires LDLib2, the suite's first required outside mod; the build's rule and check change to allow it. **Gems:** "Gems can be stored in Cantrip's component for now." (Cantrip's own versioned component holding the gem stacks; Heddle's general nested-items service is not built for it.) **Photon:** "Yes we can test Photon'd tint and beam aiming.", in the second drawing trial.

# What the models proposed, and what holds

Each idea below is a model's, not the author's. They agree on more than they differ.

| Idea | Whose | Holds against the suite as built? |
|---|---|---|
| A suite mod of its own, not knacks, since a staff has four active spells and a tool one active knack | Gemini RW, Claude 12-08 | **Yes.** Knack's loader refuses a tool type with two active slots [built: `ToolTypeReader`, lines 85-96][^tooltype] |
| A spell is data (tags, stats, effect pieces); gems and trinkets are data that change stats by tag or add triggers; effect pieces in Java | All three | **Yes**, and it is the author's S1 |
| Gems change a spell's tags before trinkets are checked, so a gem that adds a tag lights up every trinket keyed on it ("order matters") | Gemini RW (seven stages), Gemini MI (seven steps) | **Yes**, and it is the one rule that makes the combinations grow; fixed in the format (below) |
| Combat events (cast, hit, kill, status, summon) with a depth cap and a per-tick budget on chains | All three | **Yes**; needed from the first build |
| Universal gem rules by tag, with optional overrides for chosen spell-and-gem pairs | All three | A real choice for the author (choice 2): Rift Wizard's upgrades are per spell, which is closer to the author's words |
| Charges per spell, workhorse spells refilling on their own, big ones at rest or by triggers | Gemini RW (Gemini MI and Claude leave it open) | A choice (choice 3) |
| One attuned staff, stored on the player, others inert until attuned at the workstation | Gemini RW, Gemini MI, Claude 12-08 | Fits Heddle's `PlayerData` [built] |
| Spellbook knowledge kept on the player; the book is a key at the workstation | Gemini RW | Fits `PlayerData`; a choice (choice 8) |
| Gems re-socketable at the workstation, not destroyed | Gemini RW; Gemini MI weighs both | A choice (choice 9) |
| Carve sets sockets and wood affinity; inscribe wires how the four slots interact; enchant gives one capstone passive | Gemini RW | A strong reading of three verbs the author left open (choice 6) |
| Gem grades as qualia; enemies' resistances as qualia on entities, shown by Qualia's look and Jade | Gemini RW, Claude 12-08 | **Yes**: Qualia 0.9.0 carries values on items and entities and draws looks on mobs [built][^qualia] |
| Gem veins and spell revealing as stints | Gemini RW, Claude 12-08 | **Yes**, and Stint's rework now plans zones, entity targets and drawn props [B-133] |
| Cutting and carving at Hand and Hearth blocks | Gemini RW, Claude 12-08 | Possible, but Hand and Hearth is phase 3b; see the pieces |
| Enchanting at Modest Magic's altar | Gemini RW | **Weak**: the altar has no script hooks and picks an infusing result at random [read][^hooks] |
| Trinkets in Curios slots | Claude 12-08; Gemini RW soft-hooks Curios | Curios 9.6.1 is installed [modlist];[^modlist] whether the mod may require it is a choice (choice 5) |
| Fire spells ignite gas, frost spells emit rime, through Heddle's medium interface | Gemini RW | Possible; the medium interface is built [built], and Effluvia's port is phase 3a |
| FTB Teams so area spells spare friends | Gemini RW | FTB Teams 2101.1.12 is installed [modlist]; through an optional hook |
| A live preview of a staff's final tags and stats at the workstation, computed on the server | Gemini RW, Gemini MI | **Yes**; the main guard against unreadable combinations |
| Headless tests that combine random spells, gems and trinkets to catch loops and runaway numbers | Gemini MI | **Yes** (what it adds over the other two, with a table of enemy archetypes and the question whether staff switching is allowed anywhere outside combat) |
| Four direct-cast keys, beside a select-and-cast default | Gemini RW | A choice (choice 12) |

**Out of date in Gemini RW's reply,** which was written against older pages: it names Heddle 0.6 (0.8.0 is built); it says Heddle's named subjects `caster`, `target`, `staff`, `gem`, `summon` already exist (named subjects exist [built], but no names are reserved: an asker passes any name); it leans on "Heddle's Phase 5 nested-stack service" (planned, not built [plan]); and it puts cutting, carving and scrying in Hand and Hearth, which is phase 3b.

# The pieces, and where each is built

The suite's rule for Heddle: a piece goes there when a second suite mod needs it, or when a mod that may not name the spell mod must implement it.[^plan] The spell mod is called "the spell mod" here; its name is the author's (choice 15).

| # | Piece | Built in | Why there; where it could go two ways |
|---|---|---|---|
| 1 | **Gems as items:** each gem kind an item the pack registers; its grade (clarity, cut) as qualia on the stack | The pack (items, in a KubeJS startup script) and **Qualia** (the qualia, as data) | Qualia already carries graded values on items, shows them in tooltips and Jade, and lets recipes demand a grade [built]. The spell mod reads a gem's grade through Heddle quantities, never naming Qualia |
| 2 | **Finding and mining gems:** gem veins as a tiered vein stint, with the builder's floor (smashing a loose crystal gives a rough gem) | **Stint** (the mechanics), **the pack** (vein blocks, sequences, worldgen) | Exactly the tiered vein phase 2b builds; a gem vein is new data, not new code. Available once 2b ends |
| 3 | **Refining gems:** cutting sets Cut; a cut's style may set which modifier a gem gives | **Two ways.** (a) A stint on a station, phase 4 (Hand and Hearth's station is the target); (b) a stint on the gem itself, placed as a block or held in a zone, available after 2b; (c) a Multiblocked2 machine or a KubeJS recipe with a carry rule, available now but with no skill in it | The author's verb "refine" asks for a hand act. Recommended: (c) as the stand-in for the core's play stops, (b) or (a) for the real loop (choice 10) |
| 4 | **Finding spells:** spell sites in the world (structures, fae places) and veiled spell items in loot | **The pack** (structures, loot tables, items) | Worldgen and loot are pack data. Heddle's loot bridge can run an outcome from a loot table [built] |
| 5 | **Revealing a spell:** a deliberate act at the site or on the veiled item | **Stint** (a stint on a zone or block, an act-driven or live stint [B-133]); conditions (moon phase, a gas present, a lens held) through Heddle | A reveal is "a sequence of physical actions on a target in the world to obtain a resource" (the author's definition of a stint): the resource is knowledge. Its outcome writes a spell into the catalogue through an outcome the spell mod registers, so Stint never names the spell mod |
| 6 | **The catalogue:** which spells a player knows | **The spell mod**, on Heddle's `PlayerData` [built] | Only this mod reads it. Choice 8 says whether the book item holds it instead |
| 7 | **The spellbook item:** a key at the workstation; a codex screen filtered by tag | **The spell mod** (item class and screen), **the pack** (the item) | |
| 8 | **Carving a staff:** sets the frame (wood, socket count 2 to 4, handling) | **Two ways.** (a) A stint on a felled log, which the author allowed to host stints (G3b: "Yes") [stint], once the Dynamic Trees woodcutting exists; (b) a stint on a station, phase 4; (c) a crafting recipe with carry rules from the wood's qualia, now | Recommended: (c) for the core, (a) for the real loop. Which woods give which frames is pack data |
| 9 | **Inscribing a staff:** what it changes (Gemini RW's "wiring" between the four slots is one reading) | **The spell mod** (the rules), **the pack** (the materials) | Choice 6 |
| 10 | **Enchanting a staff:** one capstone passive | **Two ways.** (a) A passive knack conferred on the staff through **Knack**'s own data (a staff tool type with one passive slot); (b) the spell mod's own capstone rule | Knacks are what replaced enchanting in this pack, and a passive slot is one line of Knack's data [plan]. (a) adds no dependency: the staff is just an item Knack's data names. But a knack changes how an ordinary action resolves, and a capstone that changes spells ("every third spell fires twice") needs the spell mod's events, so (b) holds those. Choice 6 |
| 11 | **The staff's four slots:** four pairs of a spell and a gem, the selected slot, the attuned frame | **The spell mod**, as a data component on the staff; gems either as nested stacks (Heddle's planned "this stack contains these named stacks"; Claude 12-08, Gemini RW) or as a list inside the component | Nested stacks let Qualia's tooltip, Jade and other mods see the gems inside, and Haft and Helm needs the same service in phase 5. Choice 9 and "What Heddle gains" |
| 12 | **Swapping spells at the workstation, with the spellbook** | **The spell mod** (a block class and its screen), **the pack** (the block) | A block a player clicks with a screen is a block class the mod supplies, registered by KubeJS, as C1 proved [plan] |
| 13 | **One active staff:** the attuned staff's identity on the player; any other staff is inert | **The spell mod**, on `PlayerData` | Gemini RW, Gemini MI and Claude 12-08 agree. Choice 7 says where attunement may change |
| 14 | **Trinkets:** worn items with rules by tag and by event | **The spell mod** (the rules, as data) and **Heddle** (which stacks a player wears, with a Curios hook) | Knack's carrier order already includes "worn equipment's" knacks [plan], and Qualia has Curios slots on its later list [plan]: a second mod needs "what does this player wear", so it is Heddle's. Choice 5 |
| 15 | **Casting input:** cast the selected slot; change the slot | **The spell mod**, through the staff's own item use, not Heddle's unused right-click | Heddle's unused right-click reports only a click nothing used, the item included [built: actions.md]. A staff is the spell mod's own item class, so its own use is the natural path, and the game's item use already gives holding and releasing (as a bow does), which Heddle's timed input does not [built]. Changing slots needs keys or the scroll wheel: the spell mod's own key mappings (choice 12). A casting pose, if wanted, through playerAnimator (installed [modlist]) by an optional hook |
| 16 | **Targeting:** where a spell goes | **The spell mod** | Aim from the eye, on the server, at cast time. No soft lock in the first version |
| 17 | **Costs, charges, cooldowns** | **The spell mod**, on `PlayerData`, timed on Heddle's player clock ("ends at clock N") [built] | Knack keeps its cooldowns the same way [built]. Choice 3 |
| 18 | **The arbiter:** a channelled spell excludes a stint's session and a knack's mode | **Heddle**'s activities [built], a new priority band for spells written into Heddle's page | A cast is instant and needs no activity; a channel or a held cast is one |
| 19 | **The resolution pipeline:** base spell, then gem, then staff frame and inscription, then trinkets, then cost and arbiter checks, then delivery | **The spell mod** | Gemini RW's order, with the staff before the gem kept a choice inside the contract. Fixed in the format from the first build |
| 20 | **Combat events with provenance and caps:** cast, hit, kill, status applied, summon made and lost, player hurt | **Two ways.** (a) The spell mod's own; (b) a Heddle notice, like the made notice [built], so a combat knack or Effluvia's gas damage could raise and hear the same events | (a) first; (b) when a second mod wants them. The depth cap and per-tick budget are the spell mod's from the first build |
| 21 | **Effect pieces:** bolt, burst, beam or chain, zone, summon, ward, blink, status | **The spell mod** (Java, registered, tuned by data) | The author's S1 |
| 22 | **Elements:** fire, frost and the rest | **The pack** (the game's own damage types and their tags, as datapack files) | Claude 12-08 had "Spell tags as damage kinds"; this page makes them the game's own damage types. The game reads damage types from data in this version. Armour, resistances, other mods and enemy rules then see spell damage as ordinary typed damage, with no hook. Choice 4 |
| 23 | **Statuses:** chilled, burning, marked | **Two ways.** (a) Qualia on the struck entity, written by Heddle outcomes the spell mod's data names, with Qualia's effects driving mob effects, attributes and looks [built]; (b) the game's own mob effects, registered by the pack | (a) gives statuses grades and looks for free and stays visible in Jade; (b) is what every other mod understands. Choice 11 |
| 24 | **Projectiles:** a spell bolt in flight | **The spell mod** (one projectile entity type, drawn from the spell's data) | Decision 9 covers blocks and items; an entity type inside a mod is not covered either way, and Stint's log is the suite's own entity [stint L3]. Choice 13 |
| 25 | **Summons** | **EntityJS** creatures the pack defines (decision 19), spawned by the summon piece, owned by the caster | |
| 26 | **Areas on the ground** | **The spell mod**, drawn with Heddle's face drawing [B-133 H6] | |
| 27 | **Effects in the world** | **Heddle**'s effect slot [B-133 H7]: Photon when installed, vanilla particles otherwise | Planned for Stint in 0.10.0; spells need a beam between two points and an effect that follows a moving entity (see "Fold in now") |
| 28 | **Enemies that answer a build:** resistances by damage type, behaviours (deflect bolts, split on big hits, punish summons) | **The pack** (EntityJS creatures, qualia on entities by spawn rules) and **Qualia** (spawn carry rules, looks) | Gemini RW's three rules stand: steep resistances over immunities, behaviours over multipliers, and telegraphs through looks and Jade. Choice 14 |
| 29 | **Friends spared:** area spells and summons skip teammates | **The spell mod**, with an optional FTB Teams hook | |
| 30 | **What a player sees:** HUD (four slots, charges, the selected slot), tooltips (a staff's spells and gems, a gem's modifier), Jade (an enemy's resistances), EMI (spells and gems as info pages, the workstation) | **The spell mod** (its HUD piece in Heddle's row [built], its EMI and Jade plugins); Qualia's Jade lines for qualia [built]; Heddle's describer for qualia in other mods' lines [B-133 H4] | Heddle's HUD row and Knack's held piece already share one row [built] |
| 31 | **Data and scripting:** spell, gem, trinket and inscription files, each with a format number and a schema; a KubeJS plugin (events on cast, hit, kill; reading a staff) | **The spell mod**; content in **the pack** | As every suite mod [plan] |
| 32 | **Saving and sync:** the catalogue, attunement and charges on `PlayerData`; the staff on its stack; definitions to clients through `SyncChannel` | **The spell mod** on Heddle [built] | `SyncChannel` is guided under 64 KiB [built]: thirty spells fit; a hundred may not, so definitions go in one channel per kind |
| 33 | **Tests:** JUnit for the pipeline; random-loadout tests for loops and runaway numbers; test world rows on a headless server; a debug command that sets a staff | **The spell mod** and the test world | Gemini MI's random-loadout test |

**Spells and knacks, tested against Knack as built.** Knack's one-active-knack rule is enforced at load [built], its activation is one unused right-click with one int note [built], and its hooks are shaped by mining (break speed, the mining button) [built]. A staff with four spells breaks all three. So the 2026-12-08 reading holds: spells are not knacks. What the spell mod shares with Knack is Heddle's, not Knack's: the player clock for cooldowns, the HUD row, the arbiter. A staff can still carry one knack (piece 10), since that is one passive slot, not a fifth spell.

# What Heddle would gain

| | Addition | Needed by | Why Heddle |
|---|---|---|---|
| **M1** | **What a player wears:** one query for the stacks in armour slots and, through a hook loaded only with Curios, in Curios slots | Trinkets (piece 14) | Knack's carrier order names worn equipment [plan]; Qualia lists Curios slots for later [plan] |
| **M2** | **Nested stacks:** "this stack contains these named stacks", the service the gameplan already lists [plan] | Gems in a staff (piece 11), if chosen | Haft and Helm needs it in phase 5; its stored form is designed once |
| **M3** | **The effect slot between two points and on a moving entity,** with a length of time | Beams, chains, bolts in flight (piece 27) | It is H7's message; a field added later changes a synced payload |
| **M4** | **A combat notice,** if a second mod wants it (piece 20) | Combat knacks, gas damage | Like the made notice |
| **M5** | **A priority band for spells** in the arbiter's table, a rule written into Heddle's page | Channelled spells (piece 18) | The bands are a rule every suite mod follows [built] |

**Fold in now, so nothing is changed twice.** Stint's rework splits Heddle into 0.9.0 (the server half) and 0.10.0 (the client half) [B-133]. Of the above:

- **M3 belongs in 0.10.0's signatures sketch:** the effect slot's message gains an optional second anchor and a duration, and an anchor that follows an entity (H1 plans one for activities) is usable by an effect. This is the one addition whose shape is cheaper now. Stint's vein splitting needs only one point, so nothing in 2b waits for it.
- **H8, the right-click note as one `long`** [B-133], suits this mod either way: if casting ever went through the unused right-click, a slot index and a staff hash fit a long's two halves. Nothing to add.
- **M1, M2, M4 and M5 wait** for a Heddle release just before the spell core. Each is new code with new callers, so the gameplan's test, "adding later is harder than adding now", does not catch them [plan]. 0.9.0 is scoped to what Stint's core needs, and widening it would slow 2b.

# Where it sits, and segments

**Recommended place: paper now (B-133 has merged); the core as a phase of its own after 2b's play stop and before Effluvia's port (3a).** The core needs only Heddle, and 2b's client pieces (drawing, picking, effects) are what spells draw with. At the measured pace 3a and 3b are 3 to 5 and 5 to 10 days of building, and the plan reads the author's time for decisions, play and content, not building, as what sets Release 1's date [plan: "Readjusted to the measured pace"]; so the spell core's cost to Release 1 is mostly the author's play stops, and the earning loops of segment M5 below wait for them only where a station is the target. The alternatives are choice 1.

| Segment | Builds | Waits for | Play stop |
|---|---|---|---|
| **M0. The contract** | `knowledge/apis/suite-<mod>.md`: formats, the pipeline's order, the events and caps, the stored forms; a menu of effect pieces for the author to cut; a vertical slice on paper (about six spells, six gems, four trinkets, two inscriptions, three test enemies, as all three sources sized it); an analyst's check; Gemini's critique | B-133 merged; choices 2 to 9 | |
| **M1. Heddle for magic** | M1, M2 (if chosen), M5; M4 if a second user exists | M0 | |
| **M2. The spell core** | The mod; data loaders; the pipeline; the staff item class, its component and attunement; casting by item use and slot keys; costs; the HUD piece; four or five effect pieces; the projectile; statuses by choice 11; a debug command that sets a staff | M1; 2b's Heddle 0.10.0 | **Does casting four spells feel quick in real time, and does a gem change how a spell is played?** |
| **M3. Building a staff** | The workstation and its screen with the live preview; the spellbook and catalogue; gems set in slots; trinkets and their rules; the combat events with caps; inscription and enchant by choice 6; FTB Teams; three EntityJS test enemies with qualia | M2 | **Do two staves play differently against the same enemies, and can a broken combination be found?** |
| **M4. Enemies** | Enemy rules read from the build's damage types and qualia; looks and Jade lines; the first real enemies | M3 | **Does rebuilding a staff turn a hard fight easy, and an easy one hard?** |
| **M5. The earning loops** | Gem veins (Stint data); spell sites (structures, loot) and revealing (stints); carving on a felled log when woodcutting exists; cutting by choice 10; EMI pages | 2b; woodcutting; phase 3b or 4 for station stints | **From a raw gem and a veiled spell to a staff in hand, in survival** |
| **M6. The roster** | Content to the first worth-playing size (below); art and sound from the author | M5 | Pack-wide balance and a multiplayer session |

**Decided early, because changing it later is costly** (the gameplan's test: a signature every type implements, a stored or synced format, a rule every mod follows [plan]):

1. A spell's data shape and the pipeline's order (every content file follows it).
2. The stored forms: the catalogue, attunement and charges on the player; the staff's component; gems nested or listed (choice 9).
3. Elements as the game's damage types (every enemy and resistance keys on them; choice 4).
4. The casting cost model (every spell's numbers are written for it; choice 3).
5. The server decides every hit; the events carry a depth and a budget from the first build.
6. Where trinkets live (choice 5) and whether the mod defines its projectile entity (choice 13).
7. An effect piece's methods take one context object, as Knack's behaviours and Stint's steps do [knack][stint], so a field can be added without changing every piece.

# Risks

- **Multiplayer and lag.** The server decides every cast and hit; the client plays the cast's sound and effect at once and never decides damage. A bolt is a real entity the game already syncs; a beam or burst is computed on the server at cast time and drawn by the effect slot. At a high ping, aim lags; for five friends without anti-cheat that is acceptable, as Heddle's loose timing bound already is [plan].
- **Balance of emergent builds.** Combinations will break; that is the point and the risk. Guards: caps on chain depth and triggers per tick; multipliers added, not multiplied, unless a rule says so; the random-loadout test; the live preview; a debug command listing a staff's computed stats; an analyst's check of the slice's numbers in M0, as for Stint's numbers.
- **Many effects.** Effects are client-only and go through Photon or vanilla particles; caps on active summons, zones and projectiles per player are settings; a zone acts on events and short checks, never every tick on every block.
- **Content volume.** The play stops need the slice (about six spells, six gems, four trinkets). A first version worth playing needs more: Gemini RW put the full roster at 24 to 36 spells, 12 to 18 gems and 20 to 30 trinkets [Gemini RW]. This page suggests about 16 spells, 10 gems, 12 trinkets and 4 enemy kinds for a first worth-playing version, a judgment to test at M3's play stop. Universal gem rules need far fewer files than per-spell upgrades (choice 2).
- **Art and sound, all the author's, by kind:** staff models (by wood and by socket count); gem textures (raw and cut, by kind); the workstation and spellbook (block model, item, screen); spell icons for the HUD and codex; projectile models or textures; Photon effect files per spell and per element; particle textures; cast, travel, hit and status sounds per element; trinket textures; summon and enemy models (EntityJS, GeckoLib where bones are needed); veiled spell items and site structures. Gemini's art drafts are allowed once a placeholder has been tested in the pack ([decision 0015](/archive/decisions/0015-creative-work-on-gemini.md)).
- **Rift Wizard's content, and licence care.** The author's word is "very much like": the mechanics are the model. Game mechanics in general (tags, charges, upgrades, equipment triggers) are not owned; a game's names, text, art, icons and exact lists of spells, upgrades and items are. How this proposal stays clear: (1) the pack's own tag vocabulary, built from its pillars (fae and Unseelie, cold iron, gases, seasons), not Rift Wizard's list of schools and elements; (2) every spell, gem and trinket designed from the pack's own themes, its words written by Gemini's writer under a brief that forbids naming or paraphrasing Rift Wizard content, and no content brief given Rift Wizard's spell or item lists; (3) no Rift Wizard name, text or art in the mod, its pages or its data; the name appears only in the pack's own planning pages, as here; (4) a review step at M0 and M6 that compares the roster with nothing but the author's design. The models' example names in the sources (gems, enemies) are the models' own and still only ideas.
- **The suite becomes the project.** The gameplan's own risk [plan], larger by one mod. The order above keeps the spell core small and puts it behind 2b's play stop.
- **Overlap.** Modest Magic and Artifacts are installed [modlist]; the enchantment ledger still lists Modest Magic [plan]. This system may be what magic means in the pack, and those two may become rewards or leave. Left to the ledger.

# The author's choices

Most consequential first. Each has a recommendation; none is taken.

1. **Where it sits.** (a) Paper now, the core after 2b's play stop and before 3a; (b) after Release 1, protecting the release cut; (c) beside 3a, sharing the Heddle owner with the port. **Recommended: (a).**
2. **What a gem does.** (a) The same rule on any spell, by tag; (b) written per spell, as Rift Wizard's upgrades are; (c) (a) with optional overrides for chosen pairs. **Recommended: (c)**, the models' common pick; (b) is closer to "behave very much like Rift Wizard 3 spells+upgrades" and costs spells times gems in content.
3. **What a cast costs.** (a) Charges per spell, small spells refilling on their own and big ones at rest or by triggers; (b) cooldowns; (c) a shared pool; (d) wear on the staff, as knacks cost wear. **Recommended: (a)**, Gemini RW's case: it lets a big spell be outrageous without making the small one useless.
4. **Elements as the game's damage types,** declared by the pack. **Recommended: yes.**
5. **Where trinkets are worn.** (a) Curios, required by the spell mod (an outside mod required: the author's allowance of 2026-12-09 is recorded for suite mods, so this would extend it); (b) Curios through Heddle's hook (M1), with no trinkets when Curios is absent; (c) slots of the mod's own. **Recommended: (b).**
6. **What inscribe and enchant mean.** (a) Gemini RW's reading: carve sets frame and sockets, inscribe wires the slots together, enchant gives one capstone; (b) enchant as a passive knack through Knack's data; (c) the author's own reading. **Recommended: (a), with the capstone as the spell mod's rule** where it changes spells, and (b) open for capstones that change ordinary actions.
7. **Switching the active staff.** (a) Only at the workstation; (b) anywhere out of combat, with a short attunement; (c) anywhere. **Recommended: (a)**, which keeps "only at a workstation" meaningful.
8. **Where known spells are kept.** (a) On the player, the book a key; (b) in the book, which can be lost or traded. **Recommended: (a)**, with a copy of a spell transcribable for a friend.
9. **Gems in a staff.** (a) Re-socketable at the workstation, kept as nested stacks (M2); (b) re-socketable, kept as a list; (c) fixed once set. **Recommended: (a).**
10. **Cutting a gem.** (a) A recipe with a carry rule for now, a stint later; (b) wait for a stint. **Recommended: (a).**
11. **Statuses.** (a) Qualia on the struck entity; (b) the game's mob effects; (c) both, a status as a quale that drives a mob effect. **Recommended: (c).**
12. **Changing the selected spell.** (a) A cycle key and sneak-scroll; (b) four direct keys; (c) both, as Gemini RW suggested. **Recommended: (c)**, with left-click left to Better Combat and mining.
13. **The projectile entity inside the mod,** as Stint's log is the suite's own entity, or defined by the pack. **Recommended: inside the mod**, one entity drawn from data.
14. **How enemies answer a build.** (a) Fixed resistances and behaviours by kind, telegraphed; (b) also spawns chosen by what the player carries. **Recommended: (a) first.**
15. **The mod's name**, in keeping with Heddle, Qualia, Knack and Stint: *Gramarye* (an old word for magic and learning), *Kenning* (knowing, and the poet's naming), *Cantrip*, *Sigil*, *Wyrd*. None of these is a mod ID in the pack [modlist]. This page leans to Gramarye or Kenning.
16. **Scope.** (a) Fights only; (b) also exploration and builder spells (light, blink, wards, scrying), which Gemini RW argued for the builder pillar; (c) also spells that break or move blocks, through Heddle's acting as a player. **Recommended: (b)**, with (c) later.

[^rwtalk]: The Antigravity conversation "Rift Wizard Magic System Design", `.claude/handoffs/antigravity-rift-wizard-conversation-talk.txt`, extracted 2026-12-10.
[^mipltalk]: The Antigravity conversation "Magic System Implementation Plan", `.claude/handoffs/antigravity-5a694e80-conversation-talk.txt`.
[^seed]: The seed in `knowledge/ideas.md` ("A staff magic system") and the Claude Code session of 2026-12-08 (transcript `3c3fe6a2-...jsonl`; the author's "Not yet" on 2026-12-09).
[^plan]: [The gameplan](/proposals/systems-suite-gameplan.md), sections "The suite", "Heddle", "The lines between the mods", "Fit to publish", "Build order", "Decisions".
[^stint]: [Stint's contract](/apis/suite-stint.md), the author's answers of 2026-12-10 at its head.
[^stintrework]: Stint's contract as reworked by B-133, "The pieces, and where each lives" and "What Heddle gains" (read on `task/B-133` on 2026-12-11; merged into main the same day as `6c2be466`).
[^critique]: `reference/research/2026-12-10-magic-system-gemini-critique.md`, "Verdict", "Problems" P1 to P8.
[^b134]: The author's request of 2026-12-10, in `knowledge/backlog.md` (B-134) and `knowledge/log.md`.
[^knack]: [Knack's contract](/apis/suite-knack.md).
[^tooltype]: `suite/knack/src/main/java/dev/acemagex/knack/data/ToolTypeReader.java`, lines 85-96.
[^qualia]: [Qualia's contract](/apis/suite-qualia.md), entities as carriers, effects and look.
[^hooks]: [KubeJS hooks](/apis/kubejs-hooks.md), "Modest Magic altar".
[^modlist]: `reference/modlist.csv`, searched by quoted ID on 2026-12-11.

## After Gemini's critique

Gemini Neon XHigh's critique is saved unedited in [the critique](../../reference/research/2026-12-10-magic-system-gemini-critique.md); its verdict is "Adopt with changes."[^critique] This page is not rewritten from it, so the author sees both. Where this session agrees it found a real gap (three of its repository claims re-read and confirmed, marked so):

- **Statuses on Qualia (choice 11) were the weaker pick.** Qualia allows values that change over time only on items, and its mob effects are infinite while a value holds **[checked: suite-qualia.md; Qualia's effects.md]**; its tint and overlay do not reach EntityJS creatures **[checked: Qualia's look.md]**; and a status needs who applied it and with what tags. A timed status of the spell mod's own, mirrored onto mob effects, fits better.
- **Nothing enforces a resistance.** Qualia drives attributes and effects, not damage by kind, so enemy resistances and reactions need a rule engine in the spell mod (piece 28 placed them too thinly).
- **The game's hurt cooldown and knockback** would swallow multi-hits, trigger procs and friends' focus fire; a policy for both belongs in M0.
- **Better Combat's fallback list has an entry for IDs containing "battlestaff" or "battle_staff" (the two-handed battlestaff preset) and, after it, one for IDs containing "staff" (the wand preset)** **[checked: `minecraft/config/bettercombat/fallback_compatibility.json`]**. By Better Combat's fallback code, the first matching entry wins and the list applies only to an item carrying an attack damage modifier (two reviewers' reads of `WeaponAttributesFallback` in the 2.4.0 jar). So a staff with a bash meets Better Combat in M2, not later, and a staff with no attack damage gets no preset; and Apothic Attributes' crits, projectile damage and dodge touch spell damage.
- **M2's play stop needs a thin event bus** (cast, hit, kill), or gems can only change numbers; and M3 tested enemies before M4 built their rules.
- **Chain depth must ride on what a cast spawns,** or a loop across ticks escapes the per-tick budget.
- **Co-op and the sandbox:** a portable workstation in a backpack, what a player with no charges left does, area spells that hit Keeper Wisps, NPCs and pets, kill credit for triggers, a first-hour staff, and revealing a world site once per player rather than once per site.
- **Art cost:** effects and staves made of layers (delivery plus element, frame plus inlay plus gem) rather than one file per combination.

Where this session is not yet persuaded, for the author to weigh: Gemini's claim that Photon 2.2.12's beam has no runtime end point is its own jar read, not re-checked here, so M3's fold-in should become a row in B-133's drawing trial before 0.10.0's sketch is fixed, as it says; and its band 30 to 39 for spells (above a stint's session) is a design choice, not a fix.

## Open questions

- Whether the game's item use, held and released, feels right for a cast on a real connection; the first test row of M2.
- How Rift Wizard 3 handles upgrades per spell in detail was not read by this session; the models' readings of it come from a store page and third-party guides (Claude 12-08) and Gemini's web searches.
- Whether a quale-driven status can be strong enough for crowd control (a freeze) through Qualia's effects alone; M2's test.
