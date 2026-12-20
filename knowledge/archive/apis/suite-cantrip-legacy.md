---
type: Scripting API
title: Cantrip, the contract on paper
description: The contract (M0, B-148; reworked whole 2026-12-16, B-203) for Cantrip, the systems suite's magic mod on Heddle. The author's words and what each settles: a carved staff whose frame buffs a playstyle and whose wood buffs elements, with four faces each holding a gem that is a spell and a permanent glyph that changes it, an enchantment that is the break effect, and worn curios that meet through named effects; how parts are kept in bounds (one rounding a hit, the hit limit for each player, clarity after crowd control, four writing rules). A pure rules engine (damage types and the damage function, tags, stats, pairs, charges, events with depth and budgets, statuses, resistances by Kind, Type and Species, the break meter), the playable core (the staff's component, casting, targeting, effect pieces, the HUD, the workstation), stored and sent forms, a slice with its sums, what 0.2.0 (B-208) and 0.3.0 (B-210) changed in the built engine, and the cut into segments with the first playable staff third.
tags: [java, magic, cantrip, suite, architecture]
status: draft
mods: { apothic_attributes: "2.11.0", bettercombat: "2.4.0+1.21.1", curios: "9.6.1+1.21.1", ldlib2: "2.2.51", photon: "2.2.13", ftbteams: "2101.1.12", keeper_wisps: "1.0.4+1.21.1+neoforge", easy_npc: "7.22.2", entityjs: "1.5.3", kubejs: "2101.7.2-build.381" }
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: magic
    resource: /proposals/suite-magic.md
    title: The magic proposal (B-134), with the author's design (2026-12-08) and three rounds of answers (2026-12-10, 2026-12-11, 2026-12-12) at its head
  - id: critique
    resource: ../../reference/research/2026-12-10-magic-system-gemini-critique.md
    title: Gemini Neon XHigh's critique of the magic proposal (P1 to P8, A1 to A5)
  - id: parallel
    resource: ../../reference/research/2026-12-12-suite-parallel-plan-gemini.md
    title: Gemini Neon XHigh's plan for the parallel push to 2026-12-15 (the M2a and segment 3 split, Heddle 0.11.0 as additive)
  - id: rw
    resource: ../../reference/research/2026-12-11-rift-wizard-mechanics.md
    title: The reference game's mechanics in the pack's own words (B-140), sections 3.1 to 3.6 and 4
  - id: damage
    resource: ../../reference/research/2026-12-12-cantrip-damage-path.md
    title: The game's damage path, NeoForge's damage events, Apothic Attributes, Better Combat and Curios, read from the jars for this contract (B-148)
  - id: numbers
    resource: ../../reference/research/2026-12-12-cantrip-numbers-check.md
    title: An analyst's check of the vertical slice's numbers and loops (B-148)
  - id: heddle
    resource: /apis/suite-heddle.md
    title: Heddle's contract, "As built" sections to 0.10.0
  - id: heddledocs
    resource: ../../suite/heddle/docs/
    title: Heddle 0.10.0's pages (scenes.md "Effects", targets.md "Anchors", activities.md "Priority bands", player-data.md, client.md "Pieces on the HUD", describers.md)
  - id: stint
    resource: /apis/suite-stint.md
    title: Stint's contract ("Carving and tracing", segments 13 to 16, choices C21 and C22 as the author answered them)
  - id: qualia
    resource: /apis/suite-qualia.md
    title: Qualia's contract (entities as carriers; the outcomes qualia:set_quale and qualia:set_quale_from_score)
  - id: knack
    resource: /apis/suite-knack.md
    title: Knack's contract (the shape of a contract here; activation and the hand order)
  - id: suitejs
    resource: ../../tools/suite.js
    title: The suite's build check (SUITE_MODS, rule 2 on required mods), read 2026-12-12
  - id: vision
    resource: /design/vision.md
    title: The pack's vision (the fae realm, the merchant, the nobility)
  - id: wisps
    resource: /mods/keeper_wisps.md
    title: Keeper Wisps ("only players can hurt them")
  - id: sketchcheck
    resource: ../../reference/research/2026-12-12-cantrip-01-sketch-check.md
    title: An analyst's check of Cantrip 0.1.0's signatures sketch (B-154), section G (what the contract should take back) and findings A2, B1, B2, B5, B6, E6
  - id: answers
    resource: ../../reference/research/2026-12-12-author-answers.md
    title: The author's answers, from "Cantrip's enemies: the system he settled (2026-12-14)" to the end (questions 120 to 148, 2026-12-14 to 16)
  - id: alchemy
    resource: ../../prototypes/magic/enemy-design-gemini.md
    title: Gemini Neon XHigh's three enemy proposals (B-159), Proposal 1 "State Alchemy" (its reactions and its asks of the engine)
  - id: workshop
    resource: ../../prototypes/magic/alchemy-guard-gemini.md
    title: Gemini Neon XHigh's workshop of State Alchemy and Guard (B-159), "The joint", "The map of forks" and its four paths
  - id: fable
    resource: ../../prototypes/magic/enemy-design-fable.md
    title: The Fable session's enemy proposals (B-159), its Guard among them
  - id: builds
    resource: ../../prototypes/magic/staff-builds-gemini.md
    title: Gemini Neon XHigh's ten staves meant to break the design (2026-12-15); evidence and test cases, none of its parts taken
  - id: recombine
    resource: ../../prototypes/magic/staff-recombine-gemini.md
    title: The same parts recombined (2026-12-16), with the rule gaps in its section 7
  - id: slicesim
    resource: ../../prototypes/magic/slice-sim/
    title: The simulator behind section 5's figures for a full staff (B-203), with its output
  - id: log
    resource: /log.md
    title: The knowledge log, 2026-12-12 (the author's call that a stint takes priority over a spell for a player's input)
---

# Cantrip, the contract on paper

Cantrip is the systems suite's magic mod: a carved staff with four faces, each holding a gem that is a spell and a glyph that changes it, cast in real time. This page fixes what Cantrip promises. It was written before any of its code (M0 of [the magic proposal](/proposals/suite-magic.md), backlog B-148), as [Knack's contract](/apis/suite-knack.md) and [Stint's](/apis/suite-stint.md) were for theirs,[^magic] gained the author's enemy system on 2026-12-14 (B-188), and was reworked whole on 2026-12-16 for the staff he redesigned on 2026-12-15 and 16 (B-203). What is built is the rules engine, which nothing in the game uses yet: 0.1.0 (B-154), 0.2.0 (B-208, 2026-12-16), which brought it in line with the staff, and 0.3.0 (B-210, 2026-12-16), which holds the enemy rules; 2.14 lists what the last two changed.

**Marks.** **[author]** is the author's call, quoted word for word beside it, typing included. **[RW]** is a mechanic read from the reference game's installed source and noted in the pack's own words (B-140).[^rw] **[read]** is read from a jar or the game's code for this page.[^damage] **[built]** is read in the suite's code or pages: at Heddle 0.10.0, Qualia 0.9.0, Knack 0.3.1 and Stint 0.1.0 where the line is older than B-203, at Cantrip 0.1.0 and Heddle 0.18.1 where it is B-203's, **[built, B-208]** at Cantrip 0.2.0 and **[built, B-210]** at 0.3.0.[^heddle] **[Gemini]** is an idea from Gemini's critique or its parallel plan.[^critique][^parallel] **[default]** is B-203's own choice on a point the author has not spoken to, his to overrule; each was small enough not to be put to him. **A sentence with no mark is this page's proposal**, and the author's to accept.

**Licence care.** The rule of the proposal stands: the reference game's mechanics are learned from; no code, names, text, art or lists of its content are copied into Cantrip, its data or this repository. Every spell, gem, glyph, curio and enemy in the vertical slice below is a **structural placeholder with a plain working label** (spells S1 to S6, gem types J1 to J5, glyphs L1 to L6, frames F1 and F2, woods W1 and W2, enchantments N1 to N3, curio sources O1 to O3 and results R1 to R4, enemies E1 to E4); their names and words are the author's and a later writing pass's. The game's own name appears here only inside the author's quoted words and in the file name of the research note on its mechanics. Cantrip's vocabulary (boons, wards, pulses, frames, faces) is plain English chosen for this page, the author's to rename.

# 1. What the author has said, and what each settles

## The staff, as it stands

Settled by the author on 2026-12-15 and 16;[^answers] his words follow the table. Wherever an older line of his says otherwise, the older line is marked superseded in the last table of this section.

| Part | What it does | Can it be changed? | Where |
|---|---|---|---|
| **Frame** (the stave pattern carved) | Heavily buffs a playstyle | No: it is the staff | 2.5 |
| **Wood** (the log carved) | Buffs elements and other attributes that are not a playstyle | No | 2.5 |
| **Four faces,** on every staff | Each holds one gem and one glyph | | 3.1 |
| **Gem** | **Is the spell.** A raw gem is processed into one spell its type allows; the player picks among the cuts they know, and cuts are learned in dungeons | Yes, swapped | 2.6 |
| **Glyph** | Changes the spell on its face. Every pair of glyph and spell is designed freely; a pair with no design does nothing | No: carved, permanent | 2.6 |
| **Enchantment** | The staff's break effect, and nothing else | For good (152 B) | 2.13 |
| **Curios** (worn, not on the staff) | **Sources** make a named effect when their condition holds; **results** add to every one made. One without the other does nothing | Yes, worn and taken off; no cap on how many | 2.9 |

His list, word for word, where **two lines were exchanged the same evening:** his "Glyphs" line is now the gem's and his "Gems" line the glyph's:

> Frame - Drives build focus by heavily buffing specific stats/effects that combine to form playstyles
> Glyphs - Provide spells themselves. This means you discover glyphs in the world and unlock them for carving into any staff.
> Gems - Modify a glyph on the same face, mimicking the upgrades in Rift Wizard
> Wood type - Drives build focus, by buffing specific combinations of attributes not correlated to playstyles, like damage types and radius for a specific type tag (fire, lightning)
> Enchantment - Grants the break effect
> Trinkets - Grant fragments of trigger functions that have to have a condition met to trigger

His answers to 134 to 138, which win over the list where they differ, word for word:

> 134 - lets swap glyphs and gems function, as it makes more sense to be able to swap gems. Glyphs will not be discoverable in world, I will solve the acquisition method for them later. Gems will be processable to grant a specific spell, correlated by gem type. Like a sapphire only being able to turn into ice spells, etc.
>
> 135 - A staff, no matter the type, can always have four glyphs and four gems. I think it will be simpler to balance that way.
>
> 136 - How would you implement B in reality? How do you pair two trinkets modularly?
>
> 137 - A is fine.
>
> 138 - Every glyph and gem combination is designed freely. I think it adds a lot of character and allows us to restrict options to define the identity of different tags.

Then "139 - A", a carved glyph is permanent, and "140 - A", the player chooses among the cuts they know for that gem type, and cuts are learned in dungeons. On 141, neither option but a design of his own:

> 141 - Here's my problem with trinkets: They literally take up curio slots. Are we linking disparate curios together, or building a curio out of parts? Here's my idea: Each curio provides a restricted trigger, or a restricted result. These restrictions would look something like "if enemy is poisoned, this provides a chain effect" and "if chain is triggered, it deals 3 damage to each target" or "if spell has a radius, this provides a lingering effect and "if lingering effect is triggered, it reduces afflicted enemies' fire resistance by 50%". Does that system make sense in practice? What problems will we have to account for with it?

And on what that left open:

> 142 - C. There really aren't many meaningful existing Curios to be honest. If we need more slots, we can solve that later.
> 143 - B.
> 144 - B. We can be clever about authoring curios so this issue is accounted for in practice.

On the two rounds of paper testing (below): "147 - We won't hard-cap magic curios, we'll just author them appropriately, so if we wind up only having 4 curio types, that's a functional cap." and "148 - A", the station shows every gem type a glyph works with before it is carved **[author, 2026-12-16]**.

**How it was tested on paper.** Gemini Neon XHigh built ten staves meant to break the design ([the analysis](../../prototypes/magic/staff-builds-gemini.md)), then took their 110 parts and recombined them ([its second round](../../prototypes/magic/staff-recombine-gemini.md)), both on his word. The plan session recomputed the first round's ten totals and the figures behind its claims (32 sums, all agree); the rotations are Gemini's own. Both are evidence and test cases here: no part, name or number of theirs is adopted, and the guards he turned down stay out.

## How parts are kept in bounds (the author's standard, 2026-12-16)

On 145 and 146 he asked "If we author the components well, which of the engine guards and rules become limitations that are not necessary?", was offered a lighter version, and adopted it with three changes **[author, 2026-12-16]**:[^answers]

> Rather than capping roots+silences, we will just have a "clarity" buff that is applied for a duration whenever a cc type expires. Anything immobilizing gets a clarity buff that prevents any other immobilization, and that style applies to any group of cc type.
>
> -I don't like the one damage bonus per wood rule. We can author around that.
> -The second element thing can be authored around, and does not need to be a rule.
>
> Otherwise, adopt the lighter version, and commit that to knowledge.

**The test for a rule:** a problem that shows in one part alone is the writer's to see, and needs no rule; one that shows only when several parts or several players meet may need one.

**In the engine, always:**

1. **A hit is rounded once,** after resistance and every percentage on it (2.4 steps 4 and 5).
2. **The limit of hits on one target in a tick is counted for each player,** so friends do not cancel each other's hits (2.4 step 2). Gemini's ceiling of 24 for all players together is not taken: it would bring back what this rule removes, and the hits of four players are no load **[default]**.
3. **Clarity** after crowd control, by groups (2.10, "Clarity").

The budgets and depth of 2.9 stay as they are.

**In the engine, for a part to use when its writer wants it:** a source curio firing once a cast, and a cooldown on it; whether minions' attacks set a trigger off; a cooldown for each player on a break effect; a limit of one at a time written on a summon spell itself. How each is written: `once_per_cast`, `cooldown` and `include_minions` in 2.9, the enchantment's `cooldown` in 2.13, `max_active` in 3.5.

**Rules for writing parts,** his to break on purpose:

1. Two bonuses that multiply each other (shots and damage, summons and their damage, a zone's length and its pulse) come with a cost.
2. Each named effect has one result that deals damage; its other results do something else.
3. A result never brings about the condition of a source of its own effect.
4. Mind the rounding up: a spell that hits many times deals at least 3 a hit, and a small percentage penalty vanishes (6 less 15% is still 6), so a penalty is flat or at least 25%.

**Ways of writing that need no rule:** every cut to one element's resistance applies the same status, which refreshes and does not stack, between players too; shields fill up to a number and do not add on (the `ward` piece's `up_to`, 3.5).

**What stands in for the rest:** the engine's random-loadout test grows to run over every real part, and reports each staff past the limits on damage, charges and time held, for him to fix or to let stand (5.7). It sees runaway numbers, never whether a build is dull.

**Considered and not taken:** a cap of 40 points on resistance cuts, five shields at most, a floor under a zone's pulse, a fixed half second between casts, a share of time for roots and silences (clarity instead), one damage bonus a wood, a second element's cost, at most four curios, and the other rules of Gemini's two rounds, which stay there as advice.

## Everything he has said, and what each settles
| The author's words | Date | What it settles here |
|---|---|---|
| "A staff can have up to 4 gems in it, corresponding to a modifier for each spell, which is the maximum number a player can have active. The spells can be swapped at an appropriate workstation with the spellbook only." | 2026-12-08 | **Superseded 2026-12-15 but for the four spells:** the gem is the spell and the glyph its modifier, and every staff has four of each (2.6, 3.1). Where gems are swapped, and whether the spellbook still has a part in it, is question 149 |
| "They may only have one active staff at a time." | 2026-12-08 | Attunement: one staff per player casts; any other is inert (3.2) |
| "Paper now, core after stint's play stop" | 2026-12-10 | This page is the paper; the core's build order is the plan session's (section 7) |
| "A gem effect is designed per spell. If it's not a valid fit, it just doesn't affect the spell. We can design the effects over time." | 2026-12-10 | Stands, with the glyph in the gem's place since 2026-12-15: a design is a file per (spell, glyph) pair; a pair with no file does nothing; no universal rule by tag (2.6) |
| "A cast costs per-spell charges, just like rift wizard. Spells may also have a cooldown." | 2026-12-10 | Charges per spell; an optional cooldown per spell (2.7) |
| "Optional hook." (trinkets) | 2026-12-10 | Curios (his trinkets) through Heddle's hook; none where Curios is absent (3.9) |
| "even if statuses and resistances don't need qualia, they should hook into it for information. A qualia should be granted while a status or resistance is active." | 2026-12-10 | Statuses and resistances are Cantrip's own; each active one also writes a quale through Heddle outcomes the pack names (2.10, 2.11) |
| "we may need to change the damage system to disable in vulnerability periods for spells" | 2026-12-10 | A per-source policy for the game's hurt cooldown (2.12) |
| "a player with no charges just doesn't get to use spells til they get more charges. Spells are tangible and problematic; of a player casts earthquake next to their machines and pets, that's the consequences of their actions" | 2026-12-10 | No fallback attack at zero charges (3.11); area spells are not softened to spare the caster's things (3.5) |
| "I don't think Apothic Attributes adds anywhere near the granularity we need. We'll have to define damage types ourselves in Cantrip. Fire, Ice, Lightning, Arcane, Physical, Dark, Holy and Poison sound like smart implements. We're basically mirroring the functions defined inside Rift Wizard here." | 2026-12-11 | Eight elements of Cantrip's own, each also a game damage type (2.1) |
| "Carving is performed on a felled  and stripped log, consuming it. The player uses a stave pattern, which will grant affinities towards a given playstyle: Summoning (summon damage/health/duration/range/quantity/charges), Sorcery (projectile spell damage/range/radius/num targets/charges), Ritualism (ritual channel time/damage/radius/charges), Enchanting (duration/radius/damage/charges). Inscribing grants bonuses related to a type of magic, depending on what we decide those tags look like, for example bonuses to fire, ice, or blood magic. Enchanting grants a capstone passive, usually framed as a clear tradeoff to build around." | 2026-12-11 | Carving and the frame's bonuses by school stand; the four playstyles are the pack's four school tags (2.2). **Superseded 2026-12-15:** the inscription's bonuses are the wood's, the symbol traced is a glyph, and the capstone passive is gone, the enchantment being the break effect (2.5, 2.6, 2.13) |
| "Carving will be a stint where the player has to chip around a highlighted model of the staff that is inside the wood, pixel by pixel, until it is free. Inscription will be a stint using a whittling tool to trace symbols on the staff. I will solve enchanting as a system later. Both of those stint systems should be adaptable to other use cases; chiseling away a series of blocks, and tracing a pattern." | 2026-12-11 | `stint:carve` and `stint:trace` are Stint's; Cantrip supplies data only (7.3) |
| Choices 7, 8, 9, 10, 12: (a), (a), (a), (a), (c) | 2026-12-11 | The staff is switched only at the workstation; known spells live on the player; gems can be taken out and set again; a cycle key with sneak-scroll and four direct keys (3.1 to 3.3). **Changed by the staff of 2026-12-15:** the book as a key is question 149, and cutting is the workstation's, since a recipe cannot know which cuts a player has learned (2.6) |
| "The spells themselves will have more than just projectiles, and many will behave in novel ways (like lightning bolt damage all along a path that is traced x range in a direction, stopping at walls, passing through entities), so for sure these systems will be defined within the mod" | 2026-12-11 | Effect pieces are Java in Cantrip, tuned by data; the line piece is the author's example (3.5) |
| "A is fine until I care about specific nuances, which we can build as needed" | 2026-12-11 | Enemies answer a build by fixed resistances and behaviours by kind first (2.11) |
| "Cantrip sounds good" | 2026-12-11 | The name; mod ID `cantrip` (in the pack at 0.1.0 since 2026-12-14) |
| "the scope should be large and varied, just like it is in Rift Wizard. A, B, and C will all be a part of it." | 2026-12-11 | Fights, exploration and builder spells, and block-changing spells, all in scope (3.5) |
| "LDLib2 is fine as long as it's a required dependency anyways" and "Cantrip's screens can rest on LDLib2." | 2026-12-11, 2026-12-12 | Cantrip requires LDLib2 for its screens, the suite's first required outside mod (3.8) |
| "A player will be given the questline to begin accessing each system of magic by an appropriate NPC when we design for that; to be specified later" | 2026-12-11 | No first-hour staff here; later |
| "Once per player. These will be in dungeons of scaling difficulty and accessibility, so that a player can't rush the best spells all at once." | 2026-12-11 | What is found is a cut, "cuts are learned in dungeons" as put to him in question 140 (A); finding it writes the spell into that player's known ones; the site is not used up (7.3, segment 6) |
| "Build the hybrid solution for cantrip's charges. If we need to rebalance the system will have the capacity for all avenues." | 2026-12-12 | Every recharge avenue built and set per spell by data (2.7) |
| "Gems can be stored in Cantrip's component for now." | 2026-12-12 | Gems are item stacks inside Cantrip's own versioned staff component; Heddle's nested-stacks service is not built for it (3.1) |
| "Yes we can test Photon'd tint and beam aiming." | 2026-12-12 | Tint and two-point beams are tried in the second drawing trial (B-145) before Heddle takes them (section 6) |
| "I think stint's should take priority over spell, for player inputs. Miscasting a spell when aiming at a garden or vein is much more problematic than the unlikely scenario where you need to cast a spell at the same spot as a garden or stint spot." | 2026-12-12 | A player's input aimed at a stint's target goes to the stint and casts nothing; casting sits below a stint, not above it (3.3, section 6 H-C6). Recorded in [the log](/log.md) on `main`[^log] |
| "Each enemy has the following attributes: -Kind; construct, living, undead, elemental. Each enemy may only be one kind. These each have different immunity profiles. -Type; rift wizard style tags. These grant weaknesses,resistances, and damage type interactions. An enemy can have multiple of these. -Species; a subset of Kinds. These specify behavior, both in terms of how the enemy acts, and reacts to systems. For example, a given species could gain a ward whenever an enemy does, or dies, or takes damage, or an ally heals. This is where the unique mechanics live." | 2026-12-14 | One Kind, any number of Types, one Species per enemy (2.13), replacing creature kinds by priority (2.11) |
| "Every enemy has a break meter, which builds when taking damage. The intent is that you should be able to break any mob. If you have no appropriate damage type, it will be necessary, as achieving the break will be the only way to bypass immunities, but if you have the perfect damage type, not only do you get to kill the enemy quickly anyways, but the on-break effect triggers easily as well as a bonus." | 2026-12-14 | The break meter, and a break as the one way past an immunity (2.13) |
| "breaking an enemy halves all resistances/doubles weaknesses. An addendum to resistances: physical resistance specifically cannot go above 99%, so that a player can always trigger a break, even on a ghost with no spell charges using a non-magical weapon." | 2026-12-14 | Broken: resistances halved, weaknesses doubled; a creature's Physical resistance capped at 99 (2.11, 2.13) |
| "Every staff will have a "break" effect that triggers when you hit a broken enemy with any damaging spell on your staff. This effect can range from a simple instance of damage, to applying a status effect, to spawning an ally, or whatever other system we specify." | 2026-12-14 | The staff's break effect, made of effect pieces (2.13) |
| "Yes, state alchemy will exist, but not as an innate factor for every enemy. It's just a consequence of a specified kind, type, or species interaction." | 2026-12-14 | State Alchemy as triggers a Kind, Type or Species carries; no state layer on every enemy (2.13) |
| "120 - C. The reasoning is that an on break effect should be able to be triggered if even if you one shot an enemy with their weakness, as the calculation would deal damage after calculating whether the break meter was filled." | 2026-12-14 | The meter fills by damage dealt, a hit on a weakness counting extra, and is judged before the hit's damage is dealt (2.4 step 6, 2.13) |
| "121 - A" | 2026-12-14 | The meter is a share of the creature's health, one number for the pack, which a species may override (2.13) |
| "122 - C" | 2026-12-14 | A break lasts a window; then the same meter again, with no growth (2.13) |
| "123 - A" | 2026-12-14 | The break effect fires once per break for each player, on that player's first damaging spell on the broken creature (2.13) |
| "124 - A. It's worth noting that, when we design the smithing/enchanting/engraving systems, non-staves will be able to deal typed damage and trigger effects as well. Make note of that." | 2026-12-14 | A player's weapon hits meet Physical resistance and fill the meter, other damage does neither; the weapon path takes any element and an effect source (2.12) |
| "125 - A" | 2026-12-14 | Several Types' resistances add up; the Kind's immunities override the total (2.11) |
| "The hit that fills the meter does not deal damage at the broken value." (relayed by the plan session) | 2026-12-14 | The breaking hit is dealt at the unbroken values; the break applies from the next hit, the break effect's own hits included (2.4 step 6b, choice 8.18) |
| "127 - A" | 2026-12-14 | Every hit of a spell on the attuned staff fires its break effect, zones' pulses and minions included (2.13, choice 8.20) |
| "128 - B but with the capacity to specify per species if we opt for that" | 2026-12-14 | One pause after each break for every creature, `break_lockout`, which a Species may override (2.13, choice 8.21) |
| "126 - A feels like the best recipient for the break effect" | 2026-12-14 | **Superseded 2026-12-15** ("Enchantment - Grants the break effect"): the enchantment carries it (2.13, choice 8.19) |
| "Ah ok, yeah that's fine, regarding break chaining" and "129 - C" | 2026-12-14 | Nothing a break effect causes fires another break effect: kept as written, after the rule was explained to him and a bounded chain offered (2.13) |

The author's words above are copied from the proposal's head, where the three rounds are quoted,[^magic] except the row of 2026-12-12 on stints, which is copied from the log,[^log] and the rows of 2026-12-14, copied from the answers file, where the questions 120 to 128 they answer are quoted as put; 129 is only described there (A one hop, B two hops, C keep it blocked), not quoted as put.[^answers] Choice 11 (statuses) stands as answered; choice 14 (enemies, "A is fine until I care about specific nuances") is superseded by his system of 2026-12-14; choice 13's projectile entity is read here as "defined within the mod" by the author's answer to it.

**What he has not said** (149 to 152 he answered on 2026-12-16, at the end of section 8): how a player gets glyphs, and how enchanting works, which he has kept for himself; and the Kinds' immunities (2.13). Points too small to ask are marked **[default]** where they stand; those he would meet in play are listed under the questions.

**Binding standing calls** (the gameplan's and Stint's, as the proposal lists them): every suite mod requires Heddle and no other suite mod (a mod marked standalone apart, B-214); no blocks or items are defined inside the mods, the pack registers them from classes the mods supply; mods are fit to publish, with documentation and versioned formats; everything works on a dedicated server and in single player; creatures are EntityJS; mechanics are Java tuned by data.[^magic] Cantrip never names Qualia or Stint: it reaches them through Heddle's registries, as Knack does.[^knack]

# 2. The rules engine

Everything in this section is pure logic: it can be built and tested with plain Java tests and a random-loadout test, with no game running and no new Heddle (M2a, section 7). Where the game is touched (the hit handed to `LivingEntity.hurt`, section 2.4 step 7), the engine works through one small interface the playable core implements, so the tests give it a stand-in.

## 2.1 Eight elements, each a damage type of the game

- **An element** is Cantrip's own word for a kind of damage. Cantrip declares the eight the author named: Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison. **[author, 2026-12-11]** They are data files the mod ships under its own namespace (`data/cantrip/cantrip/element/<name>.json`); a pack may add more in its own namespace, and the engine treats any number alike.
- **Each element is also the game's damage type,** shipped by Cantrip as `data/cantrip/damage_type/<name>.json` (fields `message_id`, `scaling`, `exhaustion`, optionally `effects` and `death_message_type` **[read]**[^damage]). So a spell's hit is an ordinary hit to the game: death messages, the combat tracker, other mods' damage events and scripts all see it, with its type.
- **A hit carries one damage type.** The game's damage source holds exactly one damage type, a causing entity, a direct entity and a position **[read]**. A spell that deals two elements deals two hits (2.4).
- **How Cantrip's types sit beside the game's tags.** Cantrip ships tags of its own that hold its types, and adds those tags into the game's, NeoForge's and Apothic Attributes' tags by reference, so a pack changes a policy by replacing Cantrip's own tag, never a vanilla one:

| Policy (Cantrip's own tag) | Default members | Added into | Effect **[read]** |
|---|---|---|---|
| `cantrip:bypasses_cooldown` | all eight | `minecraft:bypasses_cooldown` | A spell hit is never blocked or cut to a difference by the hurt cooldown (2.12) |
| `cantrip:no_knockback` | all eight | `minecraft:no_knockback` | The game applies no knockback; Cantrip applies its own per piece (2.12) |
| `cantrip:cannot_crit` | all eight | `apothic_attributes:cannot_critically_strike` | Apothic Attributes' 5% base critical strike, which applies to any source with a living causing entity, does not touch spells |
| `cantrip:bypasses_armor` | the seven but Physical | `minecraft:bypasses_armor` | Armour (vanilla's formula as Apothic replaces it) and the shield (`bypasses_shield` includes `#bypasses_armor`) do not reduce these; Physical is reduced by both. Choice 8.2 |
| `cantrip:is_magic` | the seven but Physical | `neoforge:is_magic` | Counts as magic, and so as non-physical to Apothic Attributes; no Apothic fire, cold or current-health extra hits |
| `cantrip:is_physical` | Physical | `neoforge:is_physical` | Counts as physical to other mods |
| `cantrip:panic_causes` | all eight | `minecraft:panic_causes` | A struck animal runs; without it a cow struck by fire stands where it is (from 0.4.0) |

- **Never in the game's elemental tags.** No Cantrip type is put in `minecraft:is_fire`, `is_freezing`, `is_lightning`, `is_projectile` or `is_explosion`, nor in `neoforge:is_poison`. Those tags carry the game's own immunities and multipliers (fire resistance cancels an `is_fire` hit; a freezing hit does five times the damage to some mobs; a shield does not push back the attacker of an `is_projectile` hit **[read]**), which would apply on top of Cantrip's resistances. Cantrip's resistance engine is the one authority for elements; a fire-born vanilla mob is given Fire resistance by a Type, or an immunity by its Kind (2.11; the first text said "by its creature kind"). Choice 8.2.
- **The tag files for Apothic Attributes** are plain data and load harmlessly without it (they are marked `"required": false` entries).
- **Healing** is not an element: a heal piece restores health directly, capped at missing health, and is never resisted.

An element file:

```json
{ "format": 1, "damage_type": "cantrip:fire", "colour": "#E8743A",
  "default_resistance": 0 }
```

`default_resistance` is where every combatant's resistance to the element starts, before its Types, Species and live boons add to it (2.11; the first text made it what a creature with no kind setting the element had, since a kind's value replaced it). The reference game makes every creature immune to Poison unless a kind opts it in **[RW]**; this pack does the opposite: "Poison for us should poison everything unless their kind opts out." **[author, 2026-12-12, choice 8.9]** So Cantrip ships Poison with 0, and a Kind opts out by naming Poison among its immunities (2.13).

## 2.2 One tag namespace

- **A Cantrip tag** is an ID declared in a file, `data/<ns>/cantrip/tag/<path>.json`: `{ "format": 1, "kind": "school" }`. It is not one of the game's item or entity tags; the word "tag" in this page means a Cantrip tag unless it says the game's.
- **One namespace for everything that can be tested by membership:** a spell carries tags; a creature's Kind, Types and Species are tags (2.13); a bonus, a trigger or a resistance names a tag. **[RW]** "fire" on a spell, a wood and a creature is the same ID.
- **Kinds of tag,** fixed by the format so a screen can group them and a loader can refuse nonsense: `element` (the eight and any a pack adds; every element is a tag), `school` (a playstyle a frame favours: the pack's four from the author's words, Summoning, Sorcery, Ritualism and Enchanting **[author, 2026-12-11]**), `theme` (a type of magic a wood may favour beside the elements: the author's example is blood magic, and an element may double as a theme), `delivery` (how a spell reaches its target, one per effect piece: projectile, line, area, zone, summon, movement, self; Cantrip ships these, since the pieces are its own; a chain has none, since it is never a spell's own cast), `creature_kind`, `creature_type` and `species` (a creature's Kind, its Types and its Species, each declared by its own file, 2.13; they replace the one tag kind `creature`, "a kind of creature that sets default resistances", which 0.1.0 reads), `other`.
- **Membership only.** Whether a rule applies is always "does this carry tag T", checked where it is used; there is no rules table of tag against tag. **[RW]**
- **Damage types are tags too:** a spell's damage types are always among its tags, enforced at load and after the pair's stage (2.8).

The schools are the pack's data, not the mod's, so a pack with other playstyles writes its own.

## 2.3 A spell's data, and stats from three scopes

A spell file, `data/<ns>/cantrip/spell/<path>.json`:

```json
{ "format": 1, "gem": "<pack>:j1",
  "tags": ["<pack>:sorcery", "cantrip:projectile", "cantrip:fire"],
  "damage_types": ["cantrip:fire"],
  "level": 2,
  "stats": { "cantrip:damage": 6, "cantrip:range": 32, "cantrip:max_charges": 12, "cantrip:recovery": 10 },
  "recharge": "<pack>:workhorse",
  "cast": { "piece": "cantrip:bolt", "speed": 1.5,
            "on_hit": [ { "piece": "cantrip:damage" } ] } }
```

- **`gem`** is the gem type this spell is a cut of (2.6); absent for a spell that only a trigger casts.
- **`level`** is a spell's weight: what a dungeon's difficulty and the codex sort by. Cantrip gives it no other meaning yet.
- **`cast`** is one effect piece with its settings; a piece may hold further pieces (`on_hit`, `on_end`, `each_pulse`). A spell's behaviour is these pieces, tuned by data (3.5).
- **Stats** are IDs Cantrip registers, each with a rounding rule and a floor: `damage`, `range`, `radius`, `duration`, `max_charges`, `cooldown`, `recovery`, `num_targets`, `num_projectiles`, `num_summons`, `minion_health`, `minion_damage`, `minion_duration`, `pulse`, `speed`, `knockback`, `cast_time`, `heal`, `ward`. **[RW for the list's shape]** A stat a spell does not define does not exist on it, unless its pair's design gives it one (2.6).
- **A bonus** has a scope, a stat, a percent and a flat amount: `{ "scope": "tag", "tag": "cantrip:fire", "stat": "cantrip:damage", "percent": 25 }`. Scopes: `spell` (this spell only), `tag` (every spell carrying the tag), `global` (every spell). **[RW]** An amount may be a Heddle quantity, evaluated once at resolution (a gem's grade, if question 150 gives it a use, is read from the gem stack this way, so Cantrip never names Qualia).
- **The order, one rule everywhere:** collect every bonus that applies to the spell's stat from every source; sum all percents; sum all flats; then

  value = base × (100 + Σ percent) / 100 + Σ flat

  rounded **up** for whole-number stats (all but `radius`, `speed` and `knockback`, kept to 0.01), then floored: at 0, and at 1 for `range`, `duration`, `pulse` and `cast_time` where the spell has them. **[RW]** `knockback` has no floor, so a negative strength pulls as 2.12 says. **[Corrected after the sketch check (E6): the first text floored `knockback` at 0 and counted it whole, against 2.12]**[^sketchcheck] **[Corrected in B-208: `radius` was whole too, which made S4's 2.5 a 3, so 0.1.0's slice wrote it as the piece's own setting, where no wood's bonus and no source's `has_stat` could find it]** Percent applies to the base only, before flat, so a +50% and a +3 never compound.
- **No multiplier compounds.** There is no "more" bonus in the format: every source adds into the same two sums. The only multiplications in the whole engine are this one and the damage function's resistance and pre-hit percents, each applied once and rounded together (2.4). **So a number is rounded twice in all:** once here, when the staff is resolved, which makes the whole number the player sees; and once when the hit lands. His "rounded once" is about the hit, and his rule on small penalties (section 1) about this one. This is the guard against runaway numbers the random-loadout test checks (5.7).
- **A boon** is the one kind of object that holds bonuses: a pair's design on its face, the staff's frame and wood, a status, and a creature's Kind, Types and Species (which hold no bonuses). A curio is not one: it holds half a trigger (2.9). A boon holds bonuses, resistance changes, triggers and (for statuses) controls, and is applied and removed whole. **[RW: every bonus source is a buff]**
- **When the maximum changes,** a spell's current charges move by the same amount, floored at 0 and capped at the new maximum. **[RW]** **The build keeps charges as charges spent instead, a default for the author (choice 8.17):** with the floor, a status that raises the maximum, ended and begun again at 0 charges, makes charges from nothing.[^sketchcheck]
- Results are cached per player and per slot, and thrown away when any boon of that player changes (a version counter), never every tick.

## 2.4 The damage function, in order

Every point of damage a spell does goes through one function, whatever piece asked for it. **[RW: one function applies all damage]** A **hit** is: a target, an amount, one element, and the cast record (who cast, which spell and slot, the spell's tags after the pair's stage, the cast's ID and root ID, its depth, paid or free; 2.9), with a flag for a periodic hit (a status's or zone's pulse) and the piece's key.

1. **Spared?** The target policy (3.5) drops hits on the caster unless the piece says so, on entities the game makes invulnerable, on creative and spectator players, and on entities in the game's entity type tag `cantrip:spared` (empty by default).
2. **Cadence and caps.** The same **piece instance** of a cast (one bolt, one line, one zone) hits the same target at most once per its `pulse` window: a line once, a zone once per pulse. Each bolt of a many-bolt cast is its own instance, and each damage type of a hit is its own hit, so three bolts land three hits and a two-element spell two. (The analyst found the first draft's "same piece" would have dropped both.)[^numbers] A target takes at most `hits_per_target_tick` (a setting, default 8) of **each player's** hits in one tick; more are dropped and counted **[author, 2026-12-16: the limit counted for each player]**. So four friends each have their own eight, and nobody's spell is lost to another's. A creature's hits are counted by creature the same way. **A player's minions are counted apart from the player's own spells** **[default]**: eight minions that strike on one tick (the summon cap is 8) would otherwise use up the whole limit and drop their owner's spell. **[RW: an instance cap, here per tick in place of per turn]**
3. **Redirects.** A boon on the target may pass the hit to another entity (a status that shares harm with its applier). The hit carries the list of entities it has passed through; it never visits one twice, so a redirect loop stops. **[RW]**
4. **Resistance.** The target's resistance to the hit's element is worked out by 2.11, a whole percentage: the sum of every contribution; then a Kind's immunity overrides the sum, a creature's Physical is held at 99, a broken creature's value is halved or doubled (2.13), and last the clamp (only the total; for a player and a player's summon at 100). **The target's state when the hit arrives decides:** a creature not yet broken is resisted at its ordinary values here, and if step 6b then breaks it, this hit keeps those values (choice 8.18, answered). **At 100 the hit stops here** with a `resisted` event; **past 100 it turns into a heal** (below); under 100 it goes on to step 5 with its resistance, **and is not rounded yet:** a hit is rounded once, at the end of step 5 (the author's standard, 2026-12-16; until then it was rounded here and again there). Where no percentage waits at step 5 the hit lands ⌈amount × (100 − resistance) / 100⌉, as every figure below has it. **[RW: summed, rounded up]** The author chose the reference game's rounding on 2026-12-12, after weighing rounding down ("I'd like to mimic that choice, because I'm sure there's a good reason"). The rounding is one rule in one place (`Rounding`), the server setting `rounding`: `UP` by default; `TOWARD_ZERO` is an optional mode, otherwise unused, with its own test. **No clamp at either end by default** (the author, 2026-12-12: "A weakness or resistance is percentage based. It can go over 100% (doubling)", and a resistance above 100% heals): −100 doubles a hit and −200 triples it; past 100 the amount turns negative and **heals** the target by the same formula carried through (150% turns a hit of 10 into a heal of 5). **Rounding, in short** (worked out in B-154 by an analyst over the slice's 1,344 loadouts):
   - **A heal rounds toward zero,** in either setting: a 3-damage pulse heals 1 at 150% and nothing at 125%; 7 at 150% heals 3. **This part is the pack's own**: the reference game has no healing by resistance, and a heal is the one signed formula carried through, a hit rounded up being a heal rounded toward zero. It is truncation, never a floor, which would round −1.5 to −2 (B-154).
   - **By default a hit rounds up:** 3 damage at 50% lands 2, and a hit of 1 gets through any resistance below 100. A heal piece's written amount is made whole the same way (2.5 heals 3).
   - **Under the optional `TOWARD_ZERO`:** 3 at 50% lands 1; a hit of 1 lands nothing against any resistance above 0; a hit of A lands nothing once the resistance passes 100 − 100/A (2 at 51%, 3 at 67%, 6 at 84%, 10 at 91%); a −25 weakness adds nothing to hits of 1 to 3; at a creature's Physical of 99 every hit below 100 lands nothing (a hit of exactly 100 still lands 1), so the author's guarantee of a break by a weapon holds only under `UP` (2.13, "Rounding up"); `resisted` then also means "too small to get through"; and a bare staff's unbroken hits in 5.5 and 5.6 move in three figures (S1 on E3 from 8 to 7, S3 on E2 from 4 to 3, and S3 + L2 on E2 from 3 Ice and 8 Lightning to 2 and 7). The slice's figures in section 5 assume `UP`.

   **A heal is not a hit** (settled in B-154):

   - It has already passed steps 1 to 3: it is spared like a hit, it uses its key's cadence, it counts toward the per-target cap of hits a tick, and it follows redirects. It never reaches step 6, so **a heal fills no break meter and fires no break effect** (2.13), also on a broken creature still past 100.
   - Then it fires `cantrip:healed` and stops. It has no `hit_pre`, spends no ward (wards are step 6, so a heal never reaches them), deals no hurt and fires no `hit` event, so no trigger on hits answers it. It counts no touch for assists and, with no `hurt`, draws no anger in segment 3.
   - Only triggers `on: healed` answer it, under the usual depth and budgets.
   - **Budgets** count actions, not hits. A free cast or a chain that heals a creature resistant past 100 has already paid for its actions, root and depth as any other would; the heal itself spends nothing more. Healing is bounded the same way damage is: by the per-target cap and by cadence.
   - A periodic hit or a zone's pulse on a healer heals it each pulse, within the same cap.
   - **The random-loadout test's damage ceilings** count positive hits only. The slice has no resistance past 100, so its runs hold no heals.
   - **A broken creature** (2.13) can take far larger hits than an unbroken one (a doubled weakness of −100 is −200, triple damage). The test's limits allow for it (5.7).

   **The clamp's two ends are settings** (`resistance_floor`, `resistance_ceiling`, no clamp by default), so a floor or a ceiling for creatures is a change of data. **A player is held at 100** (`player_resistance_ceiling`; the author, 2026-12-12: "A player can't pass 100% resistance"). **Only the total is capped** (the author's answer to question B, 2026-12-12): base plus what the staff's frame and wood give plus statuses, then the cap. So a player is immune at most and never healed by an element; a player in their own fire heals nothing; and parts past 100 can hide a weakness status (parts at 125 with a −25 status leave 100). A creature ceiling, if a pack sets one, caps the total the same way. **A summon whose owner is a player is held the same way** (built on the recommendation, B-154), so a player cannot heal their own minions with their own spells; a creature, and a creature's summon, has no upper cap. **[the author's answers of 2026-12-12; the contract's first text clamped to [−100, 100] and said "never healing"]** A resistance of exactly 100 stops the hit here with a `resisted` event, reason `resistance`.

5. **Before the hit (`cantrip:hit_pre`), and the one rounding.** Carries the raw amount and, for a trigger to read, what it would land with no percentage. **[RW]** Triggers on it run in a fixed order: the target's statuses, the target's Kind, Types and Species, the caster's statuses, the caster's own Kind, Types and Species when a creature casts, the spell's pair design; then scripts. (Curios are never among them: a source makes an effect, it does not change a hit.) Each may add a percent to this hit or cancel it. The percents are summed, and resistance and percents are applied together and rounded once: **amount = ⌈raw × (100 − resistance) × (100 + Σ) / 10000⌉**, by the `rounding` setting, floored at 0. So 3 at −35 with +15% lands ⌈4.66⌉ = 5, where two roundings made 6. An amount of 0 here stops the hit with a `resisted` event, reason `hit_pre` when it would have landed something without the percents and `resistance` when it was too small to get through whatever they did (`TOWARD_ZERO` only); a cancel stops it with a `resisted` event, reason `cancelled` (B-154: both were silent, and a trigger should see every hit stopped before it lands, as it sees a resisted one). Nothing chains multiplications.
6. **Wards, the break, and floors.**
   - **(a) Wards.** If the target holds a ward and the amount is at least 1, one ward is spent, a `ward_lost` event fires, and the hit stops: one ward stops one whole hit of any size. **[RW: shields as a hit count; choice 8.5]** A hit a ward stops fills no break meter.
   - **(b) The break** (2.13; the author's answers 120 C and 123 A, 2026-12-14). If the target has a break meter and is not broken, the hit fills it by its amount as it stands here (after resistance and the pre-hit percents), counting extra on a weakness. **Whether the meter is full is judged here, before the hit's damage is dealt:** "the calculation would deal damage after calculating whether the break meter was filled" **[author, 2026-12-14]**. If it is full, the creature is broken now and `cantrip:break` fires. (**As built in B-212:** what the hit does to the meter is settled here and written down the moment the game has taken the hit, before `hit`, `kill` and `died`, so a one-shot still breaks; a hit the creature refuses writes nothing down, "158 - A" **[author, 2026-12-16]**.) **The break effect is decided here and run after the hit:** if this hit qualifies (2.13), its player joins the break's set at once and their staff's break effect is queued (2.9's queue, at the end of the tick), so it fires even when the hit then kills; it runs after steps 7 to 9, so the breaking hit lands, keeps its kill and fires its own events first. **The breaking hit itself keeps the amount it was judged at:** "The hit that fills the meter does not deal damage at the broken value." **[author, 2026-12-14, choice 8.18]** The halved resistances and doubled weaknesses apply from the next hit on, the break effect's own hits included (they land on a creature already broken). If the target is already broken, the hit fills nothing and may queue the break effect of a player who has not yet had it this break. (The first draft of B-188 ran the effect inline before step 7; the analyst found that an effect that killed the creature then took the kill from the paid hit, so a kill trigger ignoring free casts went silent, and the breaking hit lost its events and knockback.)
   - **(c) Floors.** Then, if a status sets a floor ("cannot drop below N"), the amount is cut so health plus absorption stay at or above it. The meter has already been judged; a floor does not undo a break.
7. **Into the game.** Cantrip calls the target's `hurt` with a source of the element's damage type, the caster as causing entity (none if gone), **no direct entity**, and the impact point as position. **Death messages** (correction in B-154, after review): the game uses an element's plain key `death.attack.cantrip.<element>` both with a killer and, when the source has no entity and the victim no kill credit, with the victim alone, so the plain text names only the victim ("%1$s was killed by fire magic"); `.item` names the killer and their named item, `.player` the kill credit. Naming the caster in the plain case is segment 3's to add, through the damage type's `death_message_type` and a NeoForge `IDeathMessageProvider`, if play wants it. With no direct entity, Apothic Attributes' projectile damage multiplier (which reads a `Projectile` direct entity with a living owner) and its melee dodge do not apply **[read]**; a bolt can still be dodged at impact (2.12). The game then runs its own order **[read]**: NeoForge's incoming-damage event (Cantrip's handler sets the hurt cooldown policy, 2.12), the shield, the cooldown check (passed, by `bypasses_cooldown`), armour unless `bypasses_armor`, the Resistance effect and protection, NeoForge's pre-damage event, absorption, health, the post-damage event.
8. **After the hit (`cantrip:hit`).** Cantrip reads the damage actually taken from NeoForge's post-damage event for its own source and fires `cantrip:hit` with the raw, resisted and dealt amounts; then applies the piece's own knockback (2.12).
9. **Death.** If the target died of the hit, `cantrip:kill` fires, carrying the hit. Kill credit goes to the caster; players whose Cantrip hit or status touched the victim within the last 60 ticks get the same event marked as an assist, which triggers ignore unless they ask for assists (choice 8.12).

**Two elements, two hits.** A spell with two damage types deals its `damage` once per type, each resisted on its own, **in the order of the spell's `damage_types`, the spell's own before a glyph's** (B-188: which of the two hits breaks a creature depends on the order, so S3 + L2 on E2 deals 3 Ice and 8 Lightning and breaks on the Lightning hit, where the other order would break on the first and deal 8 and 4; the oracle and the game must agree). **[RW: a spell may carry several damage types; B-140 read only that an upgrade can add a damage type to a spell, not how each type is then dealt, so this rule is the page's reading]** A glyph that adds a type therefore adds a second hit; its design sets the numbers (choice 8.3).

## 2.5 The staff's parts, and where a spell's stats come from

| Source | What it may give | Scope | Changes tags? | When applied |
|---|---|---|---|---|
| The spell's own base (the cut gem on the face) | tags, damage types, stats, pieces | (base) | its own list | stage 1 |
| The pair's design (that spell with the face's glyph) | bonuses, new base stats, piece settings, added pieces, triggers | spell scope only | **yes**: may add tags and damage types | stage 2 |
| The staff's frame | bonuses, and resistances for the bearer | tag (by school), global | no | stage 3 |
| The staff's wood | bonuses, and resistances for the bearer | tag (by element, theme or delivery), global | no | stage 3 |
| Statuses on the caster | bonuses, resistances, triggers, controls | any | no | stage 4 |
| The staff's enchantment | the break effect only (2.13) | | no | never a stat |
| Worn curios | sources and results only (2.9) | | no | never a stat |

**Only a pair's design changes a spell's tags.** So a glyph that adds Ice to a Fire spell lights up a wood that favours Ice and every source that asks for an Ice hit, and no later part can feed tags back into an earlier one: the pipeline has no loop.

**A frame,** `data/<ns>/cantrip/frame/<path>.json`:

```json
{ "format": 1, "pattern": "<pack>:stave_1",
  "bonuses": [ { "scope": "tag", "tag": "<pack>:sorcery", "stat": "cantrip:damage", "percent": 50 } ],
  "resistances": {} }
```

- "Drives build focus by heavily buffing specific stats/effects that combine to form playstyles" **[author, 2026-12-15]**. `pattern` is the stave pattern carved (7.3), by ID.
- It sets no number of faces: "A staff, no matter the type, can always have four glyphs and four gems." **[author, 2026-12-15]** (0.1.0's `sockets` goes; a file that writes it is refused with that reason.)

**A wood,** `data/<ns>/cantrip/wood/<path>.json`:

```json
{ "format": 1, "logs": ["minecraft:oak_log", "minecraft:stripped_oak_log"],
  "bonuses": [ { "scope": "tag", "tag": "cantrip:fire", "stat": "cantrip:damage", "percent": 25 },
               { "scope": "tag", "tag": "cantrip:ice", "stat": "cantrip:radius", "flat": 1 } ],
  "resistances": {} }
```

- "by buffing specific combinations of attributes not correlated to playstyles, like damage types and radius for a specific type tag (fire, lightning)" **[author, 2026-12-15]**. A wood that names a `school` tag is reported at load, not refused.
- `logs`: block IDs or one block tag of the game's; one wood for a log, a second is refused at load. **A log with no wood file** makes a staff with no wood bonus, and the station says so **[default]**: the pack has more kinds of tree than anyone will write woods for.
- Two damage bonuses on one wood are allowed: "I don't like the one damage bonus per wood rule. We can author around that." **[author, 2026-12-16]**

**A bonus on a stat the spell lacks does nothing** **[built]** (2.3): a wood's radius on a bolt. The station counts, for each frame and wood bonus, how many of the four faces it reaches (3.8), since a part that quietly does nothing was the commonest dud Gemini found.

## 2.6 Gems, glyphs, and the pair of them

"Gems will be processable to grant a specific spell, correlated by gem type. Like a sapphire only being able to turn into ice spells, etc." and "Every glyph and gem combination is designed freely. I think it adds a lot of character and allows us to restrict options to define the identity of different tags." **[author, 2026-12-15]**

- **A gem type** is a file, `data/<ns>/cantrip/gem/<path>.json`: `{ "format": 1, "raw": ["<item>"], "cut": "<item>", "colour": "#4A7FD6" }`. `raw` is the item or items that are this gem uncut (item IDs, or one item tag with a leading `#`, as in every list of the game's things here), `cut` the item a cut one is (one item for each gem type, so each has its art; the pack registers it from a class Cantrip supplies).
- **A cut** is the spell a gem becomes. A spell's file names its gem type, `"gem": "<pack>:j3"`, at most one **[default]**; so a gem type's cuts are the spells that name it, and a pack adds one without editing the gem. A spell with no `gem` can never be cut: it exists only for free casts.
- **A cut gem** is the gem type's `cut` item carrying Cantrip's component `cantrip:cut_gem`, `{ "format": 1, "spell": "<id>" }`, beside whatever the stack already had (its grade as Qualia keeps it).
- **Cutting:** at the workstation the player puts in a raw gem and picks among the cuts they know for its type ("140 - A" **[author, 2026-12-15]**). A plain crafting recipe, which the proposal's choice 10 (a) had for the start, cannot know what a player has learned, so cutting is the workstation's, or the outcome `cantrip:cut_gem` for a command, and for a cutting stint later **[default]**. **A cut is final** **[default]**: another spell is another gem, as in "processed to grant a specific spell".
- **A glyph** is a file, `data/<ns>/cantrip/glyph/<path>.json`: `{ "format": 1, "paths": "<pack>:glyph_1" }`, the symbol `stint:trace` has the player trace (7.3). It holds no bonus of its own: what it does is always a pair's. It is permanent ("139 - A" **[author, 2026-12-15]**). How a player gets one is his to solve: "Glyphs will not be discoverable in world, I will solve the acquisition method for them later."
- **A pair** is a file for each spell and glyph, `data/<ns>/cantrip/pair/<path>.json`:

```json
{ "format": 1, "spell": "<pack>:s1", "glyph": "<pack>:l1",
  "stats": { "cantrip:num_projectiles": { "flat": 2 }, "cantrip:damage": { "flat": -2 } },
  "settings": { "spread": 8 },
  "add_tags": [], "add_damage_types": [],
  "triggers": [] }
```

  - `stats`: bonuses in spell scope; where the spell lacks the stat, the flat amount becomes its base. **[RW]**
  - `settings`: merged into the spell's `cast` piece settings (a bolt that splits, a line that is wider), keys the piece declares as open to pairs; any other key is refused at load. (`piece_settings` does the same for a piece further down the spell's tree, by its path, and `add_children` adds pieces to a list a piece keeps open **[built]**.)
  - `add_tags`, `add_damage_types`: stage 2's tag change.
  - `triggers`: event subscriptions (2.9) that exist only while this spell sits on this glyph's face.
- **Nothing designed:** "If it's not a valid fit, it just doesn't affect the spell." **[author, 2026-12-10]** The glyph sleeps while that gem is on its face and wakes when a gem it works with is set. The station says so before either is set, and the HUD draws the glyph dimmed.
- **Over time:** "We can design the effects over time." **[author, 2026-12-10]** A pack adds a pair by adding one file, without touching the spell or the glyph (choice 8.7).
- **Permanent glyphs under gems that are swapped.** The glyph outlives every gem set on it, so what the player needs before carving is not only "does it work with the gem I have" but "what will it ever work with". The station's answer is in 3.8: every gem type the glyph works with, learned or not ("148 - A" **[author, 2026-12-16]**), **with how many of that type's cuts it works with**, since pairs are by spell and a glyph may suit one sapphire cut and not another.
- **The roles were the other way round until 2026-12-15:** the gem was the modifier and the spell was chosen at the workstation. 0.1.0 was built that way (`gem/`, `gem_effect/`); 0.2.0 exchanged them (2.14, P1). The shape of a design is unchanged.

## 2.7 Charges, cooldowns and the hybrid recharge

"A cast costs per-spell charges, just like rift wizard. Spells may also have a cooldown." **[author, 2026-12-10]** "Build the hybrid solution for cantrip's charges. If we need to rebalance the system will have the capacity for all avenues." **[author, 2026-12-12]**

- **Charges are kept per spell on the staff:** "They are stored on the staff." **[author, 2026-12-12, choice 8.6]** As charges spent (choice 8.17, the author's (a)): current = the maximum less them, never below 0, with the time of the next time recharge and the time each spell is ready again. The maximum is never stored: it is the `max_charges` stat (2.3) of whoever bears the staff, at the moment of use, their statuses included. So a staff handed to another player keeps what was spent and takes its new bearer's maximum; two staves keep two separate books; a status that raises the maximum moves it for every staff its bearer holds, and its end keeps the debt. **The book is by spell, not by gem:** a gem taken off the staff leaves its spell's debt behind, and a gem of the same spell set later finds it (3.1). **The player keeps the tempo:** the recovery after a cast and the time until out of combat stay on the player. A paid cast spends one. (The contract's first text kept the charges on the player.)
- **A cooldown** (`cooldown`, ticks) is optional per spell: the spell is ready again at "player clock now + cooldown". Kept on the staff with its charges (correction in B-154, after the charges moved there), as a time on its bearer's player clock, which stands still while the player is logged out. **Every player's clock is their own, so a staff handed over is rebased:** each of its waits (cooldown, next recharge) keeps the time it had left when it left its last bearer (that bearer's clock then is kept with the book), moved onto the new bearer's clock and never to before its now, so a wait that had run out stays run out and the result does not depend on what the new clock reads; a recharge overdue by several periods pays one at once, not all (`ChargeBook.handOver`, built and tested in 0.1.0; segment 3 calls it when the attuned staff changes hands). **[built]**
- **A recovery** (`recovery`, ticks, default 10) after any paid cast before the next paid cast of any spell, so four direct keys cannot fire four spells in one tick. The reference game has turns instead; real time needs a tempo. Choice 8.8.
- **Every recharge avenue is data,** gathered in a **recharge profile** that spells name, so the balance between avenues moves in one file:

```json
{ "format": 1,
  "time":    { "every": 40, "amount": 1, "in_combat": false },
  "rest":    "all",
  "site":    "all",
  "items":   true,
  "triggers": true,
  "respawn": "keep" }
```

| Avenue | What it is | Values |
|---|---|---|
| `time` | One charge (or `amount`) every `every` ticks of the player clock; with `in_combat: false` it counts only while out of combat, and the count restarts when combat starts | absent means no time recharge |
| `rest` | A completed sleep in a bed (the game's wake-up after a full night) | `"all"`, a number, or `"none"` |
| `site` | Using a recharge site with the staff in hand: the workstation, or any block in the game's block tag `cantrip:recharge_sites` (empty by default; the pack's shrines) | `"all"`, a number, or `"none"` |
| `items` | Whether `cantrip:restore_charges` run by an item may restore this spell | true or false |
| `triggers` | Whether a boon's trigger may restore this spell | true or false |
| `respawn` | What dying does to this spell's charges | `"keep"`, `"all"` (refill) or `"empty"`; choice 8.6 |

- **`cantrip:restore_charges`** is a Heddle outcome Cantrip registers: `{ "type": "cantrip:restore_charges", "spells": "all" | "<spell>" | { "tag": "<tag>" }, "amount": 1 | "all" }`, acting on the context's player. A pack's draught runs it from a KubeJS script; a trigger runs it as a piece. It respects each spell's `items` or `triggers` switch, so a heavy spell can refuse draughts. **Charges a trigger restores belong to that trigger's chain:** the `charges` event carries its record, so depth, marks and budgets hold for whatever answers it; only a recharge by time, rest, a site or an item starts a fresh one.
- **Two profiles in the slice** (5): a workhorse (time out of combat, rest, site, items) and a heavy one (no time; rest, site, items, triggers).
- **Out of combat** means `combat_until` on the player clock has passed. It is pushed to now + `combat_linger` (a setting, default 100 ticks) whenever: the player takes damage whose causing entity is another living entity; the player hurts a living entity other than itself, by any means; a mob takes the player as its target; and, once a second, while any mob within 16 blocks has the player as its target. Fall damage, fire, drowning and gas do not count.

## 2.8 The pipeline's order

From a staff's face to what a cast does. Computed when the loadout changes and cached (2.3); the cast-time checks run at each cast.

1. **The spell's base,** from the cut gem on the face: its tags, damage types, stats and pieces.
2. **The pair's design** for this spell and the face's glyph, if any: tags and damage types added, piece settings merged, spell-scope bonuses and new base stats collected, triggers registered. **The only stage that changes tags.**
3. **The staff's frame and wood:** bonuses read against the tags after stage 2.
4. **Statuses on the caster.**
5. **Stats resolved** from everything collected, by 2.3's rule.
6. **Beside the stats,** once for the loadout: the enchantment's break effect (2.13), and each worn source joined with the worn results of its effect (2.9).
7. **At the cast:** the caster is a real player in survival or adventure mode (creative casts free of charges, a setting), holds the attuned staff (3.2), is not silenced, the spell has a charge, its cooldown and the recovery have passed; then the charge is spent, the cooldown and recovery start, and `cantrip:cast` fires.
8. **Delivery:** the cast piece runs, on the server.

The pair comes before the frame and the wood, so a wood's Ice bonus sees an Ice tag a glyph added. **[Gemini MI's order, which the critique preferred]**[^critique] (Until 2026-12-15 there were stages for an inscription, a capstone and worn trinkets' bonuses; none of the three gives a stat now.)

## 2.9 Events, triggers, depth and budgets

Cantrip's own events, on its own bus, Java and KubeJS (a plugin inside Cantrip, loaded only with KubeJS):

| Event | Fires when | Carries |
|---|---|---|
| `cantrip:cast` | A spell is cast | the cast record; `paid` |
| `cantrip:hit_pre` | 2.4 step 5 | the hit, raw and resisted amounts; may add a percent or cancel |
| `cantrip:hit` | 2.4 step 8 | the hit; raw, resisted, dealt |
| `cantrip:resisted` | A hit stopped before it lands: stopped by a resistance of 100 (step 4) or, under `TOWARD_ZERO`, too small to get through (step 5), taken to 0 by hit_pre's percents, or cancelled by a hit_pre (step 5) | the hit; the reason: `resistance`, `hit_pre` or `cancelled` |
| `cantrip:healed` | A hit turned into healing by a resistance past 100 (2.4 step 4); **from segment 3 also** a `cantrip:heal` piece's heal and any other heal of a combatant the game reports (NeoForge's heal event), so a species can answer "an ally heals" (2.13; the first text fired it for resistance heals only) | the hit, or the healer's record when there is one, else a reactive root; the amount healed; `source` (`resistance`, `piece` or `game`). Not a hit: no trigger on `hit` sees it |
| `cantrip:kill` | 2.4 step 9 | the hit; `assist` |
| `cantrip:died` | **New (B-188):** any combatant dies, of anything; a Cantrip kill fires `kill` first, then this | the victim; the killing hit's record when a Cantrip hit killed it, else a reactive root; the place |
| `cantrip:break` | **New (B-188, raised since 0.3.0):** a creature is broken (2.4 step 6b, or a weapon hit's break, 2.12) | the creature; the breaking hit's record (a weapon hit's is a reactive root); the element; `weapon` |
| `cantrip:break_ended` | **New (B-188):** a break's window runs out, or the broken creature dies | the creature; reason (`window`, `death`) |
| `cantrip:warded` | **New (B-188):** a combatant gains wards (a `ward` piece); not when `up_to` leaves nothing to give | the bearer, the giver's record, the count |
| `cantrip:status_applied` | A status is applied | status, stacks, applier's record; `fresh` (new, not a refresh) |
| `cantrip:status_ended` | A status ends | status; reason (ran out, removed, death, replaced) |
| `cantrip:summon_made`, `cantrip:summon_lost` | A summon is made, or dies, expires or is dismissed | the summon, its record; reason; who killed it, if anyone did |
| `cantrip:ward_lost` | 2.4 step 6 | the hit that spent it |
| `cantrip:hurt` | The bearer takes any damage (not only spells), from NeoForge's post event; a player's weapon hit (2.12) is one of these, a hit of a source not Cantrip's, already resisted and judged for the break | source, amount, the causing entity |
| `cantrip:moved` | A movement piece moves an entity | from, to |
| `cantrip:charges` | A spell's charges change | spell, from, to, why |

- **A trigger** is a boon's subscription: `{ "on": "cantrip:kill", "as": "caster", "when": <Heddle condition>, "include_free": false, "include_periodic": false, "include_minions": false, "include_assists": false, "once_per_cast": false, "cooldown": 0, "do": [<pieces>] }`. **A creature's Kind, Types and Species carry triggers too** (2.13): from B-188 a creature is a bearer like a player, and its match may also test `relation` (what the event's other party is to the bearer: `self`, `ally` or `enemy`, 2.13), `broken` (whether the target is broken) and `same_species`. **The other party** **[built, B-210]** is, for the event's caster, what it was done to; for its target, who did it; for one near, whom it happened to (who casts, for a cast); and for the owner of a lost summon, who killed it, since the summon itself is always an ally: so "when an enemy kills my minion" is `relation` `enemy`, and a spell of one's own is `self`. Any trigger's match may test `target_status` (a status the target holds, whoever put it there; an ID or a list) and `has_stat` (whether the cast's spell has a stat, so "if spell has a radius" is `"has_stat": "cantrip:radius"`) and `reason` (why a summon was lost or a status ended). `as` says which side of the event the boon's bearer must be (caster, target, or near: within `range` blocks of the bearer, which stands in for the reference game's level-wide triggers **[RW: global triggers iterate over one small level]**). `when` is a Heddle condition with the event's parties as named subjects (`caster`, `target`, `staff`, `gem`). `cooldown` is a per-trigger cooldown on the bearer's clock. **`once_per_cast`** lets a trigger act once for each paid cast, whatever that cast leaves behind: its bolts, its zone's pulses and its free casts together count as one. Under a root with no paid cast (a hurt, a weapon's break) it means once for that event. Both are spent only when the action is admitted (below).
- **Paid and free casts.** A cast a player starts is paid; a cast a trigger starts is free: it spends no charge, starts no cooldown or recovery, and triggers ignore it unless they set `include_free`. **[RW: free casts are marked, and most cast-triggered effects ignore them; this is the main thing that stops a cascade]**
- **Periodic hits** (a burning status's pulse, a zone's pulse) are marked, and triggers ignore them unless they set `include_periodic`. A second guard the reference game's turns did not need.
- **Minions' attacks** are marked, and triggers ignore them unless they set `include_minions` **[author, 2026-12-16, as an option; the default is this page's]**: eight minions strike eight times a second with no click from the player. A minion's kill counts as its attack does. This is every trigger's rule, a creature's and a pair's as well as a curio's: a Type that should answer an Ice minion's hit writes `include_minions`. The break effect is not a trigger and takes minions' hits as before (127 A, 2.13).
- **The cast record rides on everything a cast makes.** A bolt in flight, a zone, a status, a summon each carries the record of the cast that made it: its cast ID, root ID (the paid cast at the bottom of the chain), depth, caster, spell. Their hits happen at that record's depth. **[Gemini P3: depth must ride on what a cast spawns, or a loop across ticks escapes the per-tick budget]**
- **Depth.** A paid cast is depth 0. Everything a trigger does is one deeper than the event that set it off, and carries that event's record. **A summon's loss carries the record of the hit that killed it** when a Cantrip hit did, and the summon's own record otherwise (it ran out, or something else killed it); so a minion killed by a free burst is lost in a free event at that burst's own depth, and what its loss sets off is one deeper: a chain of minion deaths grows by one a death and stops at the cap. **[the analyst's fix]**[^numbers] An action deeper than `max_depth` (a setting, default 4) is dropped and counted. **Depth binds everything that carries a record:** a queued action, a status application, a zone, a summon, a free cast and a pulse's pieces deeper than `max_depth` are refused and counted, whatever made them. **[Corrected after the sketch check (B1): the first text checked depth only for queued actions, so a pulse that applied a pulsing status spread with no bound]**[^sketchcheck]
- **Free and periodic are inherited:** everything a free cast or free action causes is free; everything a periodic pulse causes (a hit, a status it applies) is periodic. So a status a zone's pulse applies does not set off a trigger that ignores periodic events. **A third mark, `from_break` (B-188), is inherited the same way:** everything a break effect causes (its hits, statuses, zones, summons, free casts, and what they cause) carries it, and nothing that carries it fires a break effect (2.13). **Two more since B-203,** inherited likewise: `minion`, on what a minion's attack causes, and the curio sources already in the chain ("Curios", below).
- **Events with no cast.** `cantrip:hurt` from a source that is not Cantrip's starts a fresh root at depth 0, marked `reactive`, which counts as free for `include_free`, **unless its causing entity was struck by the bearer's chain within `hurt_link_window` ticks (default 20), when it carries that chain's record one deeper**, with the sources in it, but neither the periodic nor the minion mark: the creature's blow is its own, not a pulse or a minion's attack, though one of those touched it last (B-208: with the marks kept, a summoner's "when I am hurt" would almost never answer) **[corrected after the sketch check (B6): a bounce through the game, such as a script's outcome, otherwise restarted depth at 0]**[^sketchcheck]; a hurt from a Cantrip hit carries that hit's record. So two players' hurt-triggered boons answering each other grow in depth and stop at the cap. **[analyst: the first draft left this loop open]**[^numbers]
- **What counts against budgets:** triggered actions only. A pulse of a zone or status, and a minion's attack, are not triggered actions; they count against the per-target cap (2.4 step 2) alone. **Over a budget, an action is dropped,** not kept in the queue. **Because pulses spend no budget, the pieces that cast or leave something behind, `cast`, `zone` and `summon`, are refused at load inside a status's pulse and a zone's `each_pulse`** **[corrected after the sketch check (B1), which names these three and "any delivery that leaves something behind"]**[^sketchcheck]; **so is `blink`, added beyond the note: a pulse that moves its bearer every period would be a teleport no budget bounds.** A `bolt`, a `line` and a `burst` may stand in a pulse: they carry the record but only hit, each hit bound by the per-target cap and the ledger, and leave nothing that acts again.
- **Free casts are not player input.** A free cast spends nothing and checks only that its caster is alive and in the world: not charges, cooldown, recovery, silence or a stint's claim on the aim (3.3). It resolves the spell through the staff when the spell is on one of its faces, glyph, frame and wood included, and otherwise with the bearer's statuses alone **[built]**. So a spell's own cooldown never refuses a free cast of it.
- **Budgets,** in place of the reference game's per-turn caps **[RW: a recursion cap of 64 and caps on deferred casts]**:
  - per root: at most `root_budget` triggered actions (default 48) in a chain from one paid cast, however long it lasts; a root's count is kept while anything holds its record (a queued action, a status stack, a zone, a bolt, a summon), and `root_expiry` (600 ticks) runs from when the last of them is gone **[corrected after the sketch check (B5): the first text dropped the count 30 s after the last action, while a long status or minion still carried the root]**[^sketchcheck];
  - per player per tick: at most `player_tick_budget` triggered actions (default 24);
  - **per creature per tick** (new, B-188): at most `creature_tick_budget` triggered actions (default 8) set off by one creature's own triggers (its Kind's, Types' and Species'). **A creature's action is never charged to a player:** it gets a root of its own, carrying the depth of the event that set it off plus one (so a chain through creatures stops at `max_depth` as any chain does), and is queued apart from every player's queue (a status's trigger on a creature too, when the creature or another creature put it there; one a player, or their summon or tamed animal, laid on it stays that player's chain's, while whoever laid it is there **[built, B-210]**); it spends no player's root budget, per-tick budget or queue. (The analyst found that charging it to the player's root let a crowd of thirty answering each other's deaths spend the player's root budget by the second death and fill the queue by the third, dropping the player's own triggers; 0.1.0's `CastRecord` already keeps root and depth apart, so this is a constructor call.) Only the root is new: the depth, the marks and the named effects in the chain are carried on.
  - per target per tick: 2.4 step 2.
  Actions over a budget are dropped and counted; `/cantrip budget` shows the counts. What the budgets do to curios, and what the player sees, is under "Curios" below.
- **Queued, not nested.** A trigger's actions run from a queue at the end of the tick, not inside the event that set them off, at most 64 queued per player; so a chain spreads over ticks instead of recursing. **[RW: deferred casts resolved a step per frame]**
- **Every bound is a setting** in `config/cantrip-server.toml`, with the defaults above.

### Curios: sources, results and the named effects between them

"Each curio provides a restricted trigger, or a restricted result. These restrictions would look something like "if enemy is poisoned, this provides a chain effect" and "if chain is triggered, it deals 3 damage to each target" or "if spell has a radius, this provides a lingering effect and "if lingering effect is triggered, it reduces afflicted enemies' fire resistance by 50%"." **[author, 2026-12-15]** Three kinds of file:

- **A named effect,** `data/<ns>/cantrip/named_effect/<path>.json`: what the effect is on its own, with nothing to do yet.

```json
{ "format": 1, "deliver": { "piece": "cantrip:chain", "targets": 3, "range": 5 }, "results": "on_hit" }
```

  `deliver` is one delivery piece (3.5); `results` names the piece's child list that worn results go into (`on_hit` for a chain, `each_pulse` for a lingering zone). A handful for the whole pack, six to eight; which ones is the author's.
- **A source,** `data/<ns>/cantrip/curio_source/<path>.json`:

```json
{ "format": 1, "items": ["<item>"], "effect": "<pack>:chain",
  "on": "cantrip:hit", "as": "caster", "match": { "target_status": "<pack>:chill" },
  "once_per_cast": true, "cooldown": 20,
  "settings": { "targets": 2 } }
```

  Everything a trigger has but its `do`. `settings` changes the named effect for this source alone, on keys the piece opens (a chain's targets and range, a zone's radius, length and pulse); this one chains to two, not three, for an easy condition. (The slice's O1 is this file without `settings` and with `"include_free": true`.)
- **A result,** `data/<ns>/cantrip/curio_result/<path>.json`:

```json
{ "format": 1, "items": ["<item>"], "effect": "<pack>:chain",
  "do": [ { "piece": "cantrip:damage", "element": "cantrip:lightning", "amount": 3 } ] }
```

**How they meet.** When the loadout is resolved, each worn source becomes one trigger whose one action is the effect's delivery piece, with every worn result of that effect in its child list, in the order of the results' IDs. This is how a spell's own pieces nest **[built: `PieceCall.children`]**, so a result needs no event of its own. A source with no result of its effect worn makes no trigger, and a result with no source does nothing: "143 - B" **[author, 2026-12-15]**. The same curio worn twice counts once **[default, as 0.1.0 does for trinkets]**. A curio counts whenever it is worn, whether or not the staff is in hand **[default]**.

**A source's strength is in its effect, never a percentage on results.** Conditions are of unequal worth (a spell's own property is always true, an enemy's state takes setting up, a break is rare). The plan session's first answer was a strength that scales the results; it is not taken, since under the rounding up a 3 scaled to 75% is still 3 (⌈2.25⌉). A weak condition's source makes a smaller effect instead (two targets, not four; a shorter zone) or fires less often.

**Two sources and two results.** "144 - B": two sources of one effect make two effects **[author, 2026-12-15]**, and each carries both results, so one cast can bring four payoffs. What the bounds above do with that, checked against the engine:

- **The budgets count effects, not payoffs.** One source firing is **one** action, however many results it carries and creatures it reaches. Two sources on one cast are 2 actions of the root's 48 and the tick's 24. (The first reading of 2026-12-15, "the bound is the budget of actions a cast may set off", was wrong: the budget never sees the second result.)
- **What bounds payoffs is the named effect itself** (how many creatures it reaches), `once_per_cast` and `cooldown` where the writer wrote them, and the hit limit: a target takes at most 8 of one player's hits in a tick, the spell's own among them.
- **So sums, for one target, 2 sources × 2 results in the slice** (5.3): a chain of 3 Lightning and a chain of a resistance cut, made twice, add 6 damage and one cut (the second refreshes) to a cast, and 16 on the worst enemy (a broken E2 already cut). Over ten seconds they add 20% to a full staff, and every curio of the slice worn together 45% (5.5).
- **A source with neither `once_per_cast` nor a cooldown** fires on every creature a cast hits. Two such sources beside a break effect ask for three actions a creature: 24 at eight creatures, exactly the tick's budget, and 36 at twelve, where 12 are dropped. **That is while neither hears free hits.** Those that do wake each other at every creature their chains reach. Two such sources, C creatures hit and chains that reach T, make 2 × C effects and then 2 × C × T more: 8 from one bolt with three creatures in reach. With a break effect on each creature as well, the tick's budget is exactly full at three creatures and drops 6 effects at four (B-208's analyst and reviewer, on the engine). Each source more adds a round, since the rule that none fires twice in its own chain ends it after as many rounds as there are sources: 15 effects from one hit on a creature alone with three, 40 with four. (From five up, the root's budget of 48 ends it first, in the third round.) Neither option is required, since he turned that guard down; the loader reports a source that has neither.

**The order,** where a budget has to choose **[built, B-208]**: first come, first served. Within an event: the caster's statuses, its curios by the sources' IDs, its pairs by face, then the same for the target, a summon's owner, and whoever is near. A hit's creatures are taken in the order it reached them, so in a crowd it is the farthest that get no effect.

**When one is dropped,** it is dropped whole: the chain never leaves, so the player never sees an effect that did nothing. Refused work costs nothing: **a trigger's cooldown and its once-a-cast are spent only when its action is admitted** (0.1.0 spends the cooldown first **[built: `Battle.admits`]**; P5 turns it round), so a refused source fires on the next chance, as a refused break effect does (2.13). In the HUD, a small mark beside the faces flickers when an action of the player's own was dropped for a budget, at most once a second, and `/cantrip budget` says which **[default]**. What it answered does not come again, though: a kill or a break that was refused an effect has passed, and the next chance is the next kill or break. A source waiting on its cooldown shows nothing: that is how it was written. A single payoff dropped by the hit limit is counted, not shown.

**A source never fires again in the chain it is already part of; another source may, of the same effect too** **[author, 2026-12-16]**: "I think as long as we keep chaining for being recursive (chain a calls chain b which calls chain a), multi-chaining is a cool possibility." (Read as "keep chaining from being recursive".) So the record carries the **sources** already in its chain, not the effects: a chain made by curio A may set off curio B's chain, and B's may not come back to A, nor may A's own chain reaching a second poisoned enemy start A again. A run is thus never longer than the sources worn, and depth (2.9) stops it at four. This replaces the default this page had, that a chain never starts another chain at all. **A source must ask to hear one:** what a curio makes is free, and a source ignores free events like any trigger unless its file says `"include_free": true` (B-208's reading, the simplest: the mark already there, and no second word for it). So whether a curio joins other curios' chains is the writer's choice, part by part, and a source that says it also hears free casts and break effects. The slice's O1 and O2 say it, so its figures show the rule at work (5.5). A friend's copy of the same curio is another source. Two sources of one effect set off by the same spell hit both fire, since neither is in the other's chain; and where both hear free hits, each one's chain may then set off the other: four effects from one hit on a creature alone, and more where the chains reach more, if neither has a once-a-cast or a cooldown. This holds inside Cantrip's records only: **a result that acts through the game** (a regeneration effect healing a summon, whose heal comes back as a fresh event) leaves the chain, which is why writing rule 3 is still needed and the source's cooldown is the only bound there.

**What the loader checks.** Refused: a missing effect, a damage piece in a result, a named effect or an enchantment with no element or amount, or a heal with no amount (none of them has a spell to take it from), a source on `hit_pre` (it makes an effect, it never changes a hit), a piece that may not stand in a pulse inside a pulsing effect. Reported and let stand: an effect with a second damaging result (rule 2), a result that applies the status, ward or heal a source of the same effect waits for (rule 3), an effect with no source or no result, a source with neither limit.

**Slots:** the pack's ordinary Curios slots ("142 - C" **[author, 2026-12-15]**), with no cap (147). **What the player sees:** each curio's tooltip says the effect it makes or adds to and which of their other worn curios it meets, and the staff's screen lists the effects that are whole (3.8, 3.9).

## 2.10 Statuses of Cantrip's own

A status file, `data/<ns>/cantrip/status/<path>.json`:

```json
{ "format": 1, "stacking": "stack", "max_stacks": 5, "duration": 60,
  "boon": { "resistances": { "cantrip:ice": -25 } },
  "pulse": { "every": 20, "do": [ { "piece": "cantrip:damage", "element": "cantrip:fire", "amount": 1, "per_stack": true } ] },
  "mob_effects": [ { "effect": "minecraft:slowness", "amplifier": 0 } ],
  "controls": [],
  "show": { "on_start": <Heddle outcome>, "on_change": <Heddle outcome>, "on_end": <Heddle outcome> } }
```

- **Timers** run on game time for any living entity (a mob has no player clock); each application or stack has its own end time.
- **Who applied it:** every stack keeps the applier's cast record (caster, spell, tags, depth). A trigger can ask "burning from a fire spell, applied by me". **[Gemini P1: provenance]**
- **Stacking: four ways,** each status picks one: `refresh` (re-applying sets the longer of the two times), `extend` (adds the time), `stack` (each application a separate stack with its own timer, up to `max_stacks`; at the cap the oldest is replaced), `replace` (the new one replaces the old whole). **[RW: five ways]** The fifth, a status that transforms its bearer, is left out: it changes what a creature is, which is EntityJS's and the pack's, not a timer's (choice 8.10).
- **A permanent status** (`"duration": "permanent"`) is never overwritten by a timed one. **[RW]**
- **What a status does while active:** its boon (resistance changes, stat bonuses on a caster, triggers); its pulse (pieces every `every` ticks, as periodic hits at the applier's depth plus one; `per_stack` makes **one hit of N** for N stacks, never N hits of 1, so stacks are resisted once); mirrored mob effects (the game's, so other mods and the player's own effect list see a slow or a weakness); controls (`silence`: no casts; `root`: movement speed held at zero through an attribute modifier, which does not stop a blink; `blocks`: a group of controls that cannot take, which is what clarity is; more in segment 5).
- **Shown as a quale while active.** The author: "A qualia should be granted while a status or resistance is active." **[author, 2026-12-10]** Cantrip never names Qualia: a status's `show` holds Heddle outcomes the pack writes, run with the bearer as the context's entity, at start, when the stack count changes, and at the end. The pack names Qualia's own outcomes there (`qualia:set_quale` on a label quale, `add` and `remove` **[built]**[^qualia]), so Jade and Qualia's looks show the status. **Writes happen only at those three moments,** never on a refresh or a pulse, so a frost burst on fifteen mobs is fifteen writes, not fifteen a tick. **[Gemini P1: Qualia reconciles the whole entity and syncs on every write]**
- **Wards** are a counter on the same attachment, given by the `ward` piece and the `ward` stat, spent by 2.4 step 6. Giving one fires `cantrip:warded` (B-188).
- **Statuses and a break** (B-188). A status's resistance change is part of the total that a break halves or doubles (2.11), so a weakness status counts double on a broken creature. A status cannot pass a Kind's immunity: the immunity overrides the whole total, statuses included, so "achieving the break will be the only way to bypass immunities" **[author, 2026-12-14]** holds against a weakness status too. A status's periodic hits fill the meter like any hit. Being broken is not a status: it is kept with the meter (2.13) and shown by its own outcomes, so a status's stacking, `show` writes and four modes never meet it.

### Clarity: what ends a hold

"Rather than capping roots+silences, we will just have a "clarity" buff that is applied for a duration whenever a cc type expires. Anything immobilizing gets a clarity buff that prevents any other immobilization, and that style applies to any group of cc type." **[author, 2026-12-16]** (A gem's grade may also be called clarity in older notes; on this page the word means only this.)

**The gap in it, and how it is closed.** If clarity comes only when a hold expires, a hold renewed before it ends never expires, and a player who roots every three seconds for four seconds holds an enemy for ever. So: **while a target is held by a group, nothing else of that group does anything to it,** the same spell cast again included. Every hold therefore ends on its own time, and clarity always follows. **[default]**: the plan session says it proposed this to him and he did not object, but no exchange is recorded, so it is not taken as his word; it is the first thing to tell him.

- **A group** is a file, `data/<ns>/cantrip/control_group/<path>.json`: `{ "format": 1, "clarity": "cantrip:clear_of_holds" }`, naming the status that is its clarity. Cantrip ships two, for the two controls that exist: **immobilizing** (`cantrip:immobilize`: any `root`) and **silencing** (`cantrip:silence`). A control added later (a fear, a charm, segment 5) comes with its group.
- **A status belongs to the groups it names,** `"groups": ["cantrip:immobilize"]`. One with the `root` or `silence` control that names no group is refused at load, so nothing with Cantrip's own controls can slip past. A stun names both groups. A group whose clarity does not block it, has no end, or is in a group itself is refused **[built, B-208]**. The loader also reports a permanent hold that a spell, pair or curio applies (it never ends, so no clarity follows), and a status that mirrors Slowness at amplifier 6 or more and names none, since the game's Slowness takes 15% of speed a level and stops a creature at the seventh.
- **What is not in a group:** slows (chill), knockback and pulls, and being broken. Nothing outside Cantrip is either: another mod's stun, even one a status mirrors, neither gives clarity nor respects it. **The groups are apart, as he wrote them** ("any group of cc type"), so a root and then a silence keep a creature under one or the other nearly all the time; it can act in one way throughout.
- **Applying a status of a group** is refused when the target is held by any of its groups, or has clarity of any of them, whoever casts it. The rest of the spell lands: its damage, its other statuses. The charge is spent. No `status_applied` fires. So a writer keeps a hold in a status of its own, with no damage or resistance change in it, or those are refused along with it.
- **When a hold ends,** by its time or removed (a cleanse), the target gains the clarity of each of its groups. Death gives none. Clarity is an ordinary status to look at (`refresh`, shown through `show` like any other, so it reads on the target) with one control, `blocks`, naming its group (`"controls": [ { "blocks": "cantrip:immobilize" } ]`). Cantrip ships both clarities, `cantrip:clear_of_holds` and `cantrip:clear_of_silence`, with no `show`: a pack that wants them seen overrides the file **[built, B-208]**. It is applied by the engine: no depth or budget can refuse it, it fires no event a trigger could answer, and `remove_status` takes no status that has `blocks`, clarity or a Species' immunity.
- **How long: 100 ticks (5 seconds) for both groups** **[default]**, in the clarity status's file. A frame or a glyph that lengthens a hold never changes the clarity after it.

| A hold of | With 5 s of clarity: held at most | One full round |
|---|---|---|
| 1 s | 17% of the time | 6 s |
| 2 s | 29% | 7 s |
| 4 s | 44% | 9 s |
| 5 s | 50% | 10 s |
| 10 s | 67% | 15 s |

  A hold longer than its clarity is a fault that shows in one part alone, so it has no guard; the random-loadout test reports any staff that holds a creature more than half of a fight (5.7).
- **In company:** clarity is the target's, not the caster's, so four players hold a creature no longer than one does. A short root cast first does block a friend's long one; its clarity is then the same 5 seconds, so a group is better off taking turns.
- **On a boss:** the same rule **[default]**. A Species may write its own length, `"clarity": { "cantrip:immobilize": 200 }` (4 s held, then 10 s free: 29%), or be immune, by a permanent status with `blocks` among its `statuses`.
- **On a player:** the same rule. A creature's root, or another player's, gives the player 5 seconds in which no other root takes.
- **With a break:** neither touches the other **[default]**: a break does not clear clarity, and a hold does not stretch a break. The numbers still fit on purpose. A break's window and the pause after it are 5 s each (2.13), so a creature is broken at most once every 10 s, and a root of 4 s with its clarity takes 9: a player who saves the root for the break has it ready for every break.

## 2.11 Resistances: Types add, the Kind overrides

**What this replaces.** The first text (and Cantrip 0.1.0) took a creature's base resistance from one place: its creature file's value if it set one, else its highest-priority creature kind's ("set if unset" **[RW]**), else the element's default; kinds did not add. The author's system of 2026-12-14 has Types that add and a Kind whose immunities override: "125 - A" **[author, 2026-12-14]**, against the plan session's question "their resistances add up, and the Kind's immunities override the total". The files that hold Kind, Type and Species are in 2.13.

- **A resistance, worked out at each hit,** in this order:
  1. **The sum:** the element's `default_resistance` (2.1), plus each of the creature's Types' values for the element, plus its Species' own value, plus every live contribution: statuses on the entity (each status once), and for a player, what their attuned staff's frame and wood give. A Type's or Species' value is a number or a Heddle quantity read with the entity as subject (so a quale Qualia's spawn rules set, a "toughness", can move a resistance without Cantrip naming Qualia), rounded toward zero.
  2. **The Kind's immunity overrides:** if the creature's Kind names the element among its immunities, the total is the immunity's value (100 unless the Kind file writes another), whatever the sum, statuses included.
  3. **Physical is held at 99 on a creature:** "physical resistance specifically cannot go above 99%, so that a player can always trigger a break, even on a ghost with no spell charges using a non-magical weapon" **[author, 2026-12-14]**. The setting `physical_ceiling` (99) caps a creature's Physical total after step 2, so a Kind immune to Physical stands at 99. It reads the element `cantrip:physical` by ID; a pack's own physical-like element is not capped unless the setting names it too (`physical_elements`, default `["cantrip:physical"]`). A player is not touched by it: a player has its own ceiling of 100, last.
  4. **Broken:** a broken creature's value is halved if above 0 and doubled if below 0 (2.13).
  5. **The clamp,** as 2.4 step 4: the settings' ends, open by default; a player, and a player's summon, at 100.
  - **Each status counts once, whatever its stacks** (a status's boon is not multiplied by its stack count; only a `per_stack` pulse is). So a `stack`-mode status that lowers a resistance cannot run away now that there is no lower clamp: the lowest a resistance can go is its default, Types' and Species' values plus every distinct status's value, all of it data, and twice that while the creature is broken (step 4). A pack that wants a deeper floor sets `resistance_floor`. The random-loadout test's pens hold no status that changes a resistance, so it does not cover this; a rule test does: a `stack`-mode weakness of −25 held at two stacks counts −25 once (`EngineRulesTest.aStackingWeaknessCountsOnceWhateverItsStacks`, B-154).
  - **A player, and a player's summon** (the B-154 recommendation for summons), are held at the player ceiling of 100 (the author, 2026-12-12). **Only the total is capped** (the author's answer to question B, the same day, against the recommendation to cut gear first): base plus the staff's parts plus statuses, then the ceiling. So parts stacked to 125 with a −25 status leaves 100, and the status is hidden until the surplus is spent (`EngineRulesTest.onlyAPlayersTotalIsCapped`: gear at 200 with −25 stays immune).
  - A player has no Kind, Types or Species and no break meter; its sum starts at each element's default.
- **Shown as a quale while active:** when an entity joins a level with any resistance that is not 0 (steps 1 to 3, unbroken), and when a player's own resistances change (another staff attuned), Cantrip runs the pack's `show` outcome from a resistance display file (one per element, optional) with the value as the quantity `cantrip:resistance`; the pack writes it into a number quale. Statuses already show themselves (2.10). **A break does not rewrite these** (eight writes a creature a break, and again at its end, for what one "broken" label already says, 2.13); Jade's lines through describers (segment 5) can show the broken values on demand, since a describer reads at the moment it is asked.
- **What answers a build is now the author's system** (2.13), not "A is fine until I care about specific nuances, which we can build as needed" **[author, 2026-12-11]**, which fixed resistances by kind first and left behaviours to segment 5. Behaviours (a creature that turns bolts aside, splits on a big hit) stay segment 5's, now written as a Species' (2.13).
- **Difficulty by selection.** A dungeon chooses which Kinds, Types and Species spawn and how many, rather than inflating numbers **[RW]**; that is the pack's dungeons' design (segment 6), not the engine's.

## 2.12 The hurt cooldown and knockback, per source

The author: "we may need to change the damage system to disable in vulnerability periods for spells". **[author, 2026-12-10]**

**What the game does today** **[read]**: a hit opens a window (`invulnerableTime`, 20 ticks by default); while more than 10 ticks of it remain, a hit no larger than the last is dropped and a larger one deals only the difference, unless its damage type is in `minecraft:bypasses_cooldown`. NeoForge lets a handler of its incoming-damage event set how long a hit's window is (`setInvulnerabilityTicks`), read when the hit is not itself a difference hit. Knockback is skipped for a type in `minecraft:no_knockback`.

**Cantrip's policy, per source:**

1. **Spell hits ignore the window.** All eight types are in `bypasses_cooldown` (2.1): a running window never drops or cuts a spell hit. Cantrip's own cadence (2.4 step 2) decides how often the same spell hits the same target: a three-bolt glyph lands three hits, a zone lands once a pulse, a friend's sword never eats your spell.
2. **Spell hits do not hand other hits a window.** Cantrip's incoming-damage handler, for its own sources only, sets the hit's window to 0. **What that does to other mods' hits:** a sword, an arrow or a gas tick right after a spell hit lands in full, where the game would have cut it to a difference; a spell hit also ends a window another hit had opened. The alternative keeps another hit's window exactly as it was, which needs Cantrip to restore the game's protected `lastHurt` after each spell hit (an access transformer). Choice 8.4.
3. **Hits of other sources keep the game's window:** a sword still opens its 20-tick window against other swords and arrows. **What changed (B-188):** the first text left other sources' hits wholly untouched. Now a player's weapon hit is judged by Cantrip (point 7); every other source (a mob's attack, a fall, fire, a gas, another mod's magic, a tamed wolf) is still untouched, meets no Cantrip resistance and fills no meter: "124 - A" **[author, 2026-12-14]**.
4. **Knockback is the piece's.** All eight types are in `no_knockback`, so the game pushes nothing; each piece sets `knockback` (a stat: strength, 0 by default) and where from (`"from": "impact"`, `"caster"`, or a negative strength to pull), applied by Cantrip after the hit lands. Pulses and triggered hits default to 0, so a zone does not juggle what stands in it.
5. **Anger is kept:** no Cantrip type is in `no_anger`, so a mob a spell hits turns on the caster.
6. **Dodge:** Apothic Attributes cancels a projectile's impact on a living entity when that entity's dodge roll succeeds (dodge chance is 0 by default) **[read]**. A bolt is a projectile entity, so a dodging creature can dodge it; a line or an area cannot be dodged. Left as is.
7. **A player's weapon hits** (new, B-188). "124 - A. It's worth noting that, when we design the smithing/enchanting/engraving systems, non-staves will be able to deal typed damage and trigger effects as well. Make note of that." **[author, 2026-12-14]**
   - **What is a weapon hit:** damage whose causing entity is a player and whose direct entity is that player (a swing, the staff's own stab, 3.6) or a projectile that player owns (an arrow, a thrown trident), and whose damage type is none of Cantrip's elements and is not in Cantrip's damage type tag `cantrip:not_weapon_hits` (empty by default; the pack names reflected or indirect damage there, its IDs confirmed from the game's files when segment 3 writes it). The test is by structure, not by a list of the game's damage types, so a modded weapon's hit counts without data.
   - **Where it is judged:** at NeoForge's pre-damage event, after the game's cooldown check, the shield and armour **[read: the order in 2.4 step 7]**, so a hit the game drops or a shield blocks neither fills a meter nor meets a resistance. A weapon hit's amount there is already after armour; a spell's Physical hit fills by its amount before armour (2.4 step 6b). Small, and said here so a test row expects it.
   - **What Cantrip does to it,** in its own order: (1) its **elements**: a list, each with its part of the amount, today always Physical with all of it; a weapon will name its own when smithing, enchanting and engraving are designed (3.1, "Room left"), and Physical is never hard-coded; (2) the target's **resistance** to that element by 2.11, applied as 2.4 steps 4 and 5 (rounded up once to a whole amount; untouched when the resistance is 0; past 100, which a future element could reach, the hit heals as a spell's would); (3) the **break step** 2.4 step 6b: it fills the meter, a weakness counting extra, and may break the creature, firing `cantrip:break` with `weapon` set and a reactive record; (4) the game goes on with the new amount.
   - **What it does not do:** it is not a Cantrip hit. No spared step (the game's own rules decide), no cadence or per-target cap, no `hit_pre`, **no ward** (a ward stops only spell hits, the author's answer to choice 8.5), no `hit` event, no kill credit as a spell. It fires `cantrip:hurt` on the target as any damage does (2.9).
   - **Triggering effects.** Today a weapon hit **never fires a staff's break effect**: "triggers when you hit a broken enemy with any damaging spell on your staff" **[author, 2026-12-14]**; a weapon hit that breaks a creature leaves the effect to that player's first qualifying spell on it (2.13). The break step names an **effect source** for each hit: the item whose enchantment answers the break, which is the attuned staff for a spell's hit and nothing for a weapon's today. When a weapon gains typed damage and effects, it names itself and its enchantment as the hit's effect source and the same once-per-break rule applies to it, with no change to the order.

Whether the policy belongs in Heddle is in section 6: it does not, until a second mod (Effluvia's gas damage, say) wants the same thing.

## 2.13 Enemies: Kind, Type, Species, and the break

The author settled how enemies work on 2026-12-14, after reading the six approaches and the workshop's four paths of B-159, and answered six questions on it the same hour (all quoted in section 1).[^answers] This section is that system as contract. Where it says **default**, the number is this page's pick, with its reason, for the author to change by a setting, never a question put to him.

### Who has what

- **An enemy** is every living entity that is not a player and not a player's summon. It has one Kind (or none, when no file names it), any number of Types, at most one Species, and a break meter. Animals and villagers are enemies in this sense: they can be broken like anything else, since "you should be able to break any mob" **[author, 2026-12-14]**. What `cantrip:spared` holds (Keeper Wisps, the pack's NPCs; 3.5) is never hit by a spell and so is never broken by one.
- **A player and a player's summon** have no Kind, Types, Species or meter (2.11). A creature's own summon (a creature that summons, segment 5) is an enemy like any other.
- **The four Kinds** the author named (construct, living, undead, elemental) are **the pack's data, not the mod's**, as the schools are (2.2): Cantrip ships none, so a pack with other Kinds writes its own. Their immunity profiles ("These each have different immunity profiles") are not yet given by the author; the slice's placeholders are in 5.4.

### The files

All three replace the two kinds of file 0.1.0 read (`creature_kind/` and `creature/`); see "What happens to the names" below. Each needs its tag file under the same ID, as an element does. A Kind or a Type with no `entities` is one only a Species names **[built, B-210]**.

- **A Kind,** `data/<ns>/cantrip/kind/<path>.json`, a tag of tag kind `creature_kind`:

```json
{ "format": 1, "entities": ["minecraft:zombie", "minecraft:skeleton"], "priority": 0,
  "immunities": { "cantrip:poison": 100 },
  "triggers": [] }
```

  - `entities`: entity types, or the game's entity type tags (`#`), that have this Kind when no Species says otherwise.
  - `priority`: only settles which Kind an entity type has when two Kind files name it (higher wins, then the lower ID); it no longer decides any value, since an enemy has one Kind.
  - `immunities`: element to value. The value overrides the creature's total for that element (2.11 step 2); 100 is plain immunity, a value past 100 heals (as any resistance past 100 does, 2.4 step 4), one below 100 fixes the element at that value. **An immunity is the one thing in the system a break must get past:** a break halves 100 to 50 (below).
  - `triggers`: interactions every creature of the Kind has (State Alchemy at the Kind's level, below).
- **A Type,** `data/<ns>/cantrip/type/<path>.json`, a tag of tag kind `creature_type`:

```json
{ "format": 1, "entities": ["minecraft:blaze", "minecraft:magma_cube"],
  "resistances": { "cantrip:fire": 100, "cantrip:ice": -50 },
  "statuses": [],
  "triggers": [] }
```

  - `entities`: entity types or tags that carry this Type when no Species says otherwise. Types are "rift wizard style tags. These grant weaknesses,resistances, and damage type interactions" **[author, 2026-12-14]**: their resistances add (2.11 step 1).
  - `resistances`: numbers or Heddle quantities, added.
  - `statuses`: statuses the creature is given when it joins a level, permanent unless the status file says otherwise (a starting coat, below).
  - `triggers`: the Type's damage type interactions.
- **A Species,** `data/<ns>/cantrip/species/<path>.json`, a tag of tag kind `species`:

```json
{ "format": 1, "entities": ["minecraft:vex"],
  "kind": "<pack>:k_placeholder", "types": ["<pack>:t_placeholder"],
  "resistances": {},
  "break": { "share": 25, "window": 100, "lockout": 100 },
  "statuses": [],
  "triggers": [],
  "behaviours": [] }
```

  - **A Species is the whole answer for its entity types:** its `kind` and `types` stand in place of what Kind and Type files' `entities` lists would give them. Those lists cover every mob no Species names (all of vanilla's and other mods' mobs, before anyone writes a Species for them). One Species per entity type; a second is refused at load, so a Species lists entity types and never one of the game's tags, whose members the loader does not know **[built, B-210]**.
  - `kind` must name a Kind; "Species; a subset of Kinds" **[author, 2026-12-14]**, so a Species without a Kind is refused at load.
  - `resistances`: the Species' own, added like a Type's.
  - `break`: this Species' meter share, window and pause after a window (`lockout`, choice 8.21), each optional, overriding the pack's settings (the author's answer 121 A to the question as put: "a share of the creature's health, one number for the whole pack, which a species may override").
  - `statuses`, `triggers`: as a Type's.
  - `clarity`: how long this Species stays clear of a kind of hold once one has ended, by group, where it differs from the group's own (2.10).
  - `behaviours`: how it acts, Java behaviours Cantrip or another mod registers, each `{ "behaviour": <ID>, ...settings }` (segment 5; "Species and the trigger engine" below). Read and kept since 0.3.0, and reported, since nothing acts on them yet.
- **What happens to the names.** `creature_kind/` becomes `kind/`; `creature/` becomes `species/`; `type/` is new; the tag kind `creature` becomes three. Their files stay format 1: no pack has written one (the installed engine loads 0 creature kinds and 0 creatures outside its test switch), so nothing of a pack's is migrated. Cantrip's own test datapack (`cantrip_slice`, loaded only under `-Dcantrip.test`) holds four; 2.14's E14 rewrites them as Kinds, Types and one Species (5.4). A file left in an old folder is reported at load once ("creature_kind/ is now kind/") and not read.

### The break meter

"Every enemy has a break meter, which builds when taking damage. The intent is that you should be able to break any mob." **[author, 2026-12-14]**

- **Its size** is a share of the creature's maximum health: size = ⌈maximum health × share / 100⌉, at least 1, read when each hit is judged (so a creature whose maximum health changes has a meter that follows). `break_share` is one server setting for the pack; a Species may override it (121 A). **Default: 25.** Why: an unresisted hit of a quarter of a creature's health breaks it, in line with "the on-break effect triggers easily as well as a bonus" **[author, 2026-12-14]**. **So any creature with four hits of life or fewer breaks on the first hit:** in the slice S1, S2 and S3 break E1 and E3 on their first hit, and an area spell breaks the six of a swarm at once; a break effect fires on nearly every small creature a spell touches, and effects are designed and costed knowing it. A larger share would not change that in the slice (S2 and S3 deal more than half of E3's 12) and would double the time to break a large creature with a weapon (5.6). A large creature immune to Physical is given its own share by its Species (121 A): at 10, a 300-health one breaks in 30 sword hits, about 18 seconds, against 46 at 25. (Checked by the analyst of B-188.)
- **What fills it** (120 C): every hit of a spell and every weapon hit of a player that reaches the break step with an amount of at least 1: the amount as it stands there, after resistance, the pre-hit percents and wards (2.4 step 6b); a weapon hit's amount may have a fraction after armour, and fills its amount rounded up (3.33 fills 4), while the health it takes keeps the fraction. **A hit on a weakness counts extra** (120 C, "damage dealt, with hits on a weakness counting extra", as put): when the element's resistance on the unbroken creature (2.11 steps 1 to 3) is below 0, the hit fills ⌈amount × (100 + `break_weakness_fill`) / 100⌉. **Default: 100,** a weakness filling double what it deals. Why: not for the author's one-shot, which breaks first whatever this setting, since a hit that kills from full health fills at least the creature's whole health, four times its meter; the extra is for longer fights, where with the weakness's own extra damage a hit on a weakness of −50 fills three times what the same hit fills unresisted. S2 breaks E2 on its first hit with 30 of 15, where it would without the extra only on a knife edge (15 of 15); a 300-health creature weak to Lightning breaks in 3 casts of S2, not 5 without the extra or 8 unresisted (the analyst of B-188).
- **What does not fill it:** a heal (2.4 step 4), a hit resisted to 0 or cancelled, a hit a ward stops, **a hit the creature itself refuses** (a Lich behind its shield, another mod's cancel: nothing was dealt; "158 - A" **[author, 2026-12-16]**), a hit on a creature already broken, and damage of any other source (2.12, point 3). So a creature immune to an element, or healed by it, cannot be broken by that element alone: "achieving the break will be the only way to bypass immunities" **[author, 2026-12-14]**, and the break comes from another element or a weapon.
- **Judged before the hit is dealt** (2.4 step 6b): when the fill reaches the size, the creature is broken at once, and the hit that broke it may fire the hitter's break effect, decided then and run after the hit lands. **That hit is still dealt at the values it was judged at:** "The hit that fills the meter does not deal damage at the broken value." **[author, 2026-12-14]** His two rules hold together: the meter is judged first, so a one-shot on a weakness breaks the creature and fires the effect; its damage lands as it would have without the break. Fill past the size is dropped.
- **No decay.** A meter keeps its fill until the creature breaks or dies, so a fight left and come back to keeps its progress. A setting, `break_decay` (ticks without a fill after which the meter empties; 0, never, by default), is there for a pack that wants it.
- **Kept beside the statuses:** fill, broken until, and the players whose effect has fired this break. In the engine (segment 2) that is in memory, as 0.1.0 keeps statuses; segment 3 saves both on the entity in the `cantrip:statuses` attachment (4), so a broken creature in an unloading chunk is still broken, for what is left of its window, when it loads.

### Broken

"breaking an enemy halves all resistances/doubles weaknesses" **[author, 2026-12-14]**.

- **For a window,** then the same meter again: "122 - C" **[author, 2026-12-14]**. `break_window` is a server setting in ticks of game time; a Species may override it. **Default: 100** (5 seconds). Why: long enough to answer a doubled weakness: a loadout lands up to ten casts in it (one each 10 ticks of recovery), one spell with a cooldown two to five (S3 3, S2 4, S2 with L4 5). In the slice a fight does end in one break by habit (E1 and E3 break on their first hit and die inside the window, and so does E2 under S2); the window matters for larger creatures. When it runs out, `cantrip:break_ended` fires, the meter empties, and it fills again to the same size: no growth, so a creature can be broken as often as it is filled.
- **How often a large creature is broken.** "The same meter again" keeps a large creature broken much of a long fight. Against a 300-health dummy weak to Lightning (−50, meter 75), with unlimited charges over two minutes, the analyst of B-188 found it broken 71% of the time by one player with a weakness build (17 to 22 breaks), 83% by two and 91% by four; 45%, 63% and 76% with plain S1. A shorter window or a larger share does not bound this in co-op; a pause after each window, in which the meter does not fill, does: with 100 ticks of it, never past half at any number of players (42%, 46%, 49%). So Cantrip has the setting **`break_lockout`** (ticks after a window during which the meter does not fill), one number for the pack, which a Species may override: "128 - B but with the capacity to specify per species if we opt for that" **[author, 2026-12-14, choice 8.21]**. **Default: 100** (5 seconds, the length of the window). Why: it is the pause the analyst measured, holding a large creature to about half the fight at any number of players, and it costs small creatures nothing, since they die inside their first window; with no pause, four players kept a weakness build's target broken 91% of the time (only those two pauses, 0 and 100 ticks, were measured). These are upper bounds: real fights end sooner, and charges run out.
- **While broken** the meter does not fill.
- **What halving and doubling do** (2.11 step 4), every case, for a hit of 10 under the default rounding:

| Resistance | Broken | A hit of 10, before | Broken |
|---|---|---|---|
| 0 | 0 | 10 | 10 |
| 50 | 25 | 5 | 8 |
| 99 (a creature's Physical at most) | 49 | 1 | 6 |
| 100 (an immunity) | 50 | 0 (stopped) | 5 |
| 150 (heals) | 75 | heals 5 | 3 |
| −50 | −100 | 15 | 20 |
| −100 | −200 | 20 | 30 |

  - **Halving rounds toward zero** (99 is 49, 75 is 37), so a break never leaves an odd resistance higher than half; a resistance past 100 that heals becomes one that does not (150 to 75, so a hit of 10 lands 3; 200 or 201 to 100, immune but no longer healing). From 202 it still heals, far less: at 202 (halved to 101) a hit below 100 is stopped (−0.1 rounds to 0) and only a hit of 100 or more heals; at 250 (to 125) a hit of 10 heals 2 where it healed 15. A healing element never fills the meter (a heal stops at step 4), so a healer is broken by another element or a weapon, and nothing loops: a heal fires no `hit`, `hurt` or break effect.
  - **Doubling has no lower clamp**, as weaknesses have none (the author, 2026-12-12): −100 doubles to −200, triple damage; −150 to −300, quadruple. Neither a default `resistance_floor` nor a cap on doubling is set: either would override the author's "doubles" and his open floor. Instead the random-loadout test has limits on what one hit and one cast may do (5.7), and a **data check:** at load, the engine works out each creature's lowest reachable unbroken total per element (its default, Types, Species and every distinct status that lowers it) and its broken double, reports the pack's deepest, and the test fails the slice below −150 broken (5.7; −100 until the slice had a resistance cut).
  - **The player's ceiling of 100** never meets a break: players are never broken. A player's summon is not broken either. **A creature's summon** is broken like any enemy.
- **Rounding up** bears on it in one place worth saying: at a Physical of 99 every hit of 100 or less lands 1 (⌈N/100⌉), so a sword fills 1 a hit whatever its damage until the creature breaks, and a fist as fast as a sword; broken, it lands ⌈N × 51 / 100⌉ (a sword of 6 lands 4). The cap guarantees a break, not a pace: 31 seconds of swinging to break a 200-health creature immune to Physical, 46 for 300 (the analyst's figures in 5.6); the lever is a Species' own share. **Under the optional `TOWARD_ZERO` rounding the guarantee fails:** a hit below 100 at 99 lands nothing and fills nothing (one of exactly 100 lands 1), so 2.11 step 3 holds only under `UP`, and a server on `TOWARD_ZERO` keeps it by setting `physical_ceiling` to at most 100 − 100/A for its smallest weapon hit A (83 for a hit of 6). A rule test covers it.

### The staff's break effect

"Every staff will have a "break" effect that triggers when you hit a broken enemy with any damaging spell on your staff. This effect can range from a simple instance of damage, to applying a status effect, to spawning an ally, or whatever other system we specify." **[author, 2026-12-14]**

- **What it is:** a list of effect pieces (3.5), the same vocabulary a trigger's `do` uses: `damage`, `status`, `summon`, `burst`, `zone`, `ward`, `heal`, `cast`, `outcome` and any piece a mod registers ("or whatever other system we specify"). It runs with the broken creature as its target and the place where that creature stood as its point: a spell that breaks six at once runs six effects, each at its own creature, not six at the area's centre **[built, B-210; the page said the hit's impact]**.
- **Where it lives: the staff's enchantment, which is this and nothing else.** "Enchantment - Grants the break effect" and "137 - A is fine" **[author, 2026-12-15]**, in place of the frame, where his "126 - A" had put it the day before. An enchantment is a file, `data/<ns>/cantrip/enchantment/<path>.json` (Cantrip's own kind of file, not one of the game's enchantments):

```json
{ "format": 1, "cooldown": 0,
  "break_effect": [ { "piece": "cantrip:damage", "element": "cantrip:arcane", "amount": 6 } ] }
```

  A staff with no enchantment has no break effect: a break still halves and doubles, and nothing more happens. How a staff is enchanted is the author's, for later ("I will solve enchanting as a system later" **[author, 2026-12-11]**); until then a command does it. **An enchantment is for good, as a glyph is** **[author, 2026-12-16, 152 B]**: a staff that has one takes no other.
- **A cooldown for each player, where the writer wants one** **[author, 2026-12-16]**: `cooldown`, in ticks of the player's clock, 0 by default. A spell that breaks six creatures at once fires the effect six times, which is right for damage on each and wrong for a ward, a heal or a summon. While it runs the effect is refused, and a refused effect leaves the player out of that break's set (below), so a creature still broken when it ends can fire it.
- **When it fires** (123 A): "once per break for each player, on that player's first damaging spell on the broken creature" (the question as put, which he chose). The break keeps the set of players whose effect has fired; a player in it gets nothing more until the next break. **A qualifying hit** (choice 8.20, answered "127 - A" **[author, 2026-12-14]**) is a hit of the player's whose record names a spell in a slot of the player's attuned staff at that moment and that reaches the break step with an amount of at least 1: a paid or free cast's hits, its zone's and statuses' pulses and its minions' attacks included. It is never a hit whose record names no staff spell (a curio's, such as R1's, or a creature's), and never one marked `from_break` (2.9). A pair's own triggered hits name their spell and qualify (L6's departure burst, L3's burst on S5). So a summoner's minions and a ritualist's zone fire their staff's effect, as "any damaging spell on your staff" **[author, 2026-12-14]** reads; once per player per break bounds them. The breaking hit is a qualifying hit when it is one: so the author's one-shot "on break effect should be able to be triggered if even if you one shot an enemy with their weakness" **[author, 2026-12-14]**. (The first draft left pulses and minions out; the analyst found that a staff whose damaging spells were all zones or summons then never fired its effect, the page's own Summoning example among them.)
- **Its place in the order:** decided at 2.4 step 6b, run after the hit. At 6b, if the hit qualifies and the effect is admitted (its cooldown, depth and budgets), the player joins the break's set **before any of the effect's pieces run**, and the effect is queued as a trigger's actions are (2.9, "queued, not nested"), so it runs at the end of the tick, after the breaking hit has landed, kept its kill and fired its events. An effect refused by its cooldown, depth or a budget leaves the player out of the set, free to fire it on their next qualifying hit. Its actions are a trigger's: free, one deeper than the hit's record, carrying the mark `from_break`, counted against that root's and the player's budgets, and its hits count toward that player's `hits_per_target_tick`. Pieces aimed at a creature the hit killed do nothing; pieces aimed at a point run at its last position. So on a one-shot the effect's damage is never seen on the victim (it dies either way), and a status the effect would put on it never exists: a design such as "marked creatures burst on death" is written instead as a trigger on `cantrip:died` matching `broken`, and `died` fires before `break_ended` (reason `death`), so the victim still counts as broken.
- **The effect's own damage is dealt at the broken values,** since the creature is broken by the time it lands (while the breaking hit keeps its unbroken values, choice 8.18): an effect's 10 Fire on a broken creature with Fire −50 lands 20, where the breaking hit, had it been that 10 Fire, landed 15.
- **Effects never fire effects.** Everything an effect causes carries `from_break` (2.9), and nothing carrying it qualifies. The author first read the rule as blocking chains he wanted ("Explain "effects set off more effects" because that is an intended behavior at face value." **[author, 2026-12-14]**); once told how narrow it is (only a break effect firing another break effect; every trigger and other chain still runs under depth and budgets) and offered a chain bounded to one or two hops, he kept it: "Ah ok, yeah that's fine, regarding break chaining" and "129 - C" **[author, 2026-12-14]**. A hit of the effect on another creature may break it, and that creature's effect waits for the player's next qualifying hit on it. So the effects one cast fires are at most the creatures its own hits touch (six for an S3 on the swarm). (The first draft let an effect's hit on another creature fire the effect there too: a burst effect of 6 Arcane breaks an E3 by itself, so one bolt into a packed swarm broke all six through effects, and a crowd of thirty ran until the per-tick budget dropped the rest.)
- **Co-op:** two players breaking one creature, or hitting it while broken, each fire their own effect once that break. Nobody's effect waits on, replaces or blocks another's. Damage grows with players and no faster: four players deal four times what one does, and every single cast stays within its limit (5.7). N players make N effects a break, each at broken values; effects are sized knowing it. The one way players multiply each other is resistance statuses: distinct statuses each count once and are then doubled, so four players each laying a different −25 Lightning status on E2 make it −150, −300 broken, and a bare S2 lands 40. The slice has one cut for Lightning, and his way of writing them (one status for each element, refreshed and never stacked, between players too) is what prevents it; the data check above shows it if a pack strays.
- **A creature's own summon** (an enemy summoner's adds, often small) breaks on its first hit like any small creature and fires every player's effect; effects that summon allies meet the summon cap of 8 first. If it proves a farm, a Species' own share is the lever.
- **A break by a weapon** fires no effect at once; the weapon's player gets theirs on their first qualifying spell (2.12, point 7). The **effect source** each hit names is what future weapons will fill in.

### What shows on the target

One thing on the target, through Qualia, and Cantrip never names Qualia (as statuses, 2.10): a **break display file** (`data/<ns>/cantrip/break_display/<path>.json`, one for the pack; optional) holds Heddle outcomes Cantrip runs with the creature as the context's entity:

- `on_fill`: when the meter crosses a step, with the quantity `cantrip:break_step` (0 to `steps`); **default `steps`: 4**, so a meter shows in quarters;
- `on_break` and `on_end`: when the creature is broken and when the window ends.

The pack names Qualia's outcomes there: a number quale for the step, a label quale for "broken", which Qualia shows as an outline, a name tag or a Jade line (by the workshop's reading, outlines, particles, name tags and Jade reach every mob, where tints miss some renderers **[Gemini]**[^workshop]). **The cost:** a write only when a step is crossed, at a break and at its end, so at most `steps` + 2 writes a creature a break cycle (6 by default), never one a hit. An area spell on fifteen creatures writes at most fifteen times on the tick it lands, and only for those whose fill crossed a step; a zone pulsing over them writes when a step is crossed, not every pulse. More precise display (a bar that moves every hit) would cost a write per hit per creature, and is left out for that reason.

### Species and the trigger engine

"For example, a given species could gain a ward whenever an enemy does, or dies, or takes damage, or an ally heals. This is where the unique mechanics live." **[author, 2026-12-14]** How the Species reacts is triggers, which the engine has; how it acts is behaviour code, which it does not. Kept honest:

| The author's example | As a Species' trigger | What exists in 0.1.0 | What is needed |
|---|---|---|---|
| Gains a ward whenever an enemy does | `{ "on": "cantrip:warded", "as": "near", "range": 12, "match": { "relation": "enemy" }, "do": [ { "piece": "cantrip:ward", "amount": 1 } ] }` | Triggers, `as: near`, the `ward` piece | The `warded` event; `relation` in a match; a creature as a bearer |
| ... or dies (an enemy, or an ally) | `on: cantrip:died`, `as: near`, `relation` as wanted | `cantrip:kill`, for Cantrip kills only | The `died` event, for any death (segment 3's death event) |
| ... or takes damage | `on: cantrip:hurt`, `as: near` | `cantrip:hurt`, `as: near` | A creature as a bearer only |
| ... or an ally heals | `on: cantrip:healed`, `as: near`, `relation: ally` | `cantrip:healed`, for heals by resistance only | `healed` from heal pieces and the game's heals (2.9) |

- **Self, ally and enemy,** wherever a file says them (a match's `relation`, a piece's `who`, an aim), are read from the bearer's side, and are three separate words: **`ally` never means the bearer itself**, which is `self`.

| For | `self` | `ally` | `enemy` |
|---|---|---|---|
| A player | the player | their summons and tamed animals, and every other player with theirs (151 B) | every other living thing |
| A player's summon | the summon | as its owner's, the owner included | as its owner's |
| A creature | the creature | any other creature (`same_species` narrows it) | players, their summons and tamed animals |

  - **"Allies" leaves the caster out** **[author, 2026-12-16, 151 B]**: a part that says allies does nothing for a player with no friend, summon or tamed animal beside them, and its text says "allies", never "you and allies", unless its file names both (`["self", "ally"]`). So `"allies"` in a piece's `who` is `ally` alone.
  - **Harm asks nothing of this:** an area, a line or a bolt hits whatever is in its way, allies included (3.5).
  - **An aim that picks for itself** (a chain's next target, `nearest_enemy`) takes enemies only, never what is spared, and **passes over a creature at peace** **[default]**: one that is no threat (not hunting the player, their summons or their pets) and that the player has not struck in the last 3 seconds. Struck, as built, is touched by the player's spells, a status or a minion's attack included (B-208); a sword joins with the weapon path (E6). A creature that hunts only a friend is at peace with you. He accepts the cost of a spell he aims beside his animals; a chain that leaps into the sheep is not his aim. This is the engine's rule, simple and fixed; a pack wanting factions writes a `when` condition instead.
- **A heal of nothing fires nothing** **[default]**: a heal on a creature at full health, or the part of one past it, gives no `healed` event, so "when a summon is healed" waits for a wound. And heals, wards and statuses made by a curio or a trigger are free, so a trigger that should answer them says `include_free`.
- **A creature as a bearer:** the engine collects a creature's Kind's, Types' and Species' triggers as its boons, as it collects a player's statuses' and pairs' today. What a creature does at its own death (`died`, as `target`, or as `near` with no `relation`) still runs, though a dead creature casts nothing **[built, B-210]**; nothing else of the dead does. Their actions are a trigger's, free, but never charged to a player: a reaction carries the depth of the event that set it off, one deeper, so a chain through creatures stops at `max_depth` as any chain does; it gets a root of its own, is charged to the creature's `creature_tick_budget` and queued apart, never against a player's root budget, per-tick budget or queue (2.9).
- **The cost of `as: near` on creatures:** each event asks which bearers within range have a trigger for it. With players as the only bearers that was a handful; with every Species that has a near trigger it is every such creature nearby. The engine works out at each load how far any file's near trigger reaches for each event, so an event none waits for looks for nobody, and one that is waited for asks the world for what stands in that range, which the game answers by chunk section, not by a scan of every entity **[built, B-210; the page had an index of bearers kept by chunk, which would have gone stale as they move]**. A swarm of thirty creatures that each answer the others' deaths is thirty triggers a death, bounded by `creature_tick_budget` and depth, and is the case the random-loadout test gains (5.7).
- **What needs behaviour code** ("how the enemy acts"): movement, choosing targets, attacks and their telegraphs, teleporting, splitting, turning a bolt aside. These are Java behaviours, registered as pieces are and named by a Species with settings, or AI the pack writes in EntityJS (the binding call that creatures are EntityJS **[magic]**). Some of the segment 5 list can be data on what exists: "splits on a big hit" is an `on: hit` trigger whose `when` tests the amount and whose `do` summons the Species' own entity; "turns bolts aside" needs a `hit_pre` cancel and a new piece that turns the bolt entity, which is code. **Each behaviour is its own small build** (tens to a couple of hundred lines, with a test row); none is in the engine's change below, which only makes Species able to name them. That is segment 5's, as before.

### State Alchemy, as a Kind's, Type's or Species' interaction

"Yes, state alchemy will exist, but not as an innate factor for every enemy. It's just a consequence of a specified kind, type, or species interaction." **[author, 2026-12-14]** So there is no state layer on every enemy: a reaction exists only where a Kind, Type or Species file writes it, as a trigger on the creature, `as: target`. What the B-159 rounds called a state is an ordinary Cantrip status (a coat with its resistances, shown as a quale); what they called a reaction is a trigger that removes one status and applies another.[^alchemy][^workshop] Two examples, with structural placeholder labels:

- **A Type's coat flipped by a counter element** (Gemini's "a coat quenched into a short weakness", reduced to its shape[^alchemy]). The Type gives its creatures the coat C1 when they join (Fire 100, Physical 75), turns C1 into the opening C2 (8 seconds: Physical −50) when an Ice hit of a spell, its zone or its minion lands on a creature holding it, and puts the coat back when C2 ends:

```json
{ "format": 1, "entities": ["<pack>:placeholder_mob"],
  "resistances": {},
  "statuses": ["<pack>:c1"],
  "triggers": [ { "on": "cantrip:hit", "as": "target",
                  "match": { "element": "cantrip:ice", "target_status": "<pack>:c1" },
                  "include_periodic": true, "include_minions": true,
                  "cooldown": 80,
                  "do": [ { "piece": "cantrip:remove_status", "status": "<pack>:c1" },
                          { "piece": "cantrip:status", "status": "<pack>:c2" } ] },
                { "on": "cantrip:status_ended", "as": "target",
                  "match": { "status": "<pack>:c2" },
                  "include_free": true, "include_periodic": true, "include_minions": true,
                  "do": [ { "piece": "cantrip:status", "status": "<pack>:c1" } ] } ] }
```

  The first trigger's `cooldown` is the guard against flipping a creature back and forth every tick, which the workshop asked for as a re-flip cooldown;[^workshop] the second restores the coat, which would otherwise never come back. **It needs all three marks allowed:** C2 was put on by a trigger, so it is free, and it keeps the mark of a zone or a minion whose hit set that trigger off; the event of its ending carries the same marks, and a trigger that ignored one of them would never put the coat back (an error in this example until B-203). **The first trigger leaves free hits out on purpose:** a curio's chain or a break effect does not flip the coat, and a flip then always starts near the bottom of a chain, so the restoring of the coat, two steps deeper, is never refused for depth. C2 doubles with a break like any status (2.10): its −50 becomes −100 broken, twice a hit; at −75 it would be −150, two and a half times (a sword of 6 lands 15), and with a −25 Physical Type under it −200, three times. A pack writing deeper openings sees them in the data check (2.13).
- **A Kind's interaction:** every creature of an undead Kind, struck by Holy, takes a weakness status for a time: `{ "on": "cantrip:hit", "as": "target", "match": { "element": "cantrip:holy" }, "include_free": true, "include_periodic": true, "include_minions": true, "do": [ { "piece": "cantrip:status", "status": "<pack>:consecrated" } ] }` in the Kind's `triggers`. It answers any Holy hit at all, so it allows all three marks; the status only refreshes, and nothing follows from it. It is written once for the Kind and reaches every undead mob, named or not.

What this asks of the engine, and nothing more: the `remove_status` piece, `target_status` in a match, `statuses` given on joining, and creatures as bearers (2.14). **Statuses given on joining** are applied by the engine under a record of the creature's own at depth 0, refused by no budget, once in its life and not again when its chunk loads. A pack that wants a reaction everywhere writes it on every Kind; nothing in the engine makes it universal.

### What is closed from B-159's earlier rounds

B-159 asked for the enemy design in three rounds: tables of creature kinds (`prototypes/magic/creature-kinds-brief.md`), six mechanical approaches (Fable's and Gemini's, three each[^fable][^alchemy]), and a workshop melding State Alchemy and Guard into four paths.[^workshop] The author's system closes all of them: "This closes B-159's choice: none of the six approaches or four paths as written." **[as the plan session recorded it, 2026-12-14]**[^answers] What the system takes from them, as this page reads it:

- **From the Guards** (Fable's Guard and Gemini's Guard and Break): a break, turned from a count of pips broken by named cracks into a meter that any damage fills. Not taken: pips, cracks by delivery shape, a blanket halving while guarded, flat carapace numbers, hit-count guards.
- **From State Alchemy:** coats and their flips, as statuses and triggers a Kind, Type or Species writes, never on every enemy. Not taken: the eight elements as universal verbs, environmental state from water and gases (a pack may write it as data later, through an outcome), the `no_heal` control (a break already turns a heal by a resistance of 101 to 199 into damage, and one of 200 or 201 into immunity).
- **From the workshop:** its expansion of creature tricks (E5) as what Species do; its warning that two defences on one creature read badly, met by having one (resistances) that a break opens. Its four paths, their forks and the payload-detonation idea are not used.
- **From the creature-kind tables:** the Kinds and Types replace them; no table's numbers are adopted.
- **From Bans, Marks and Vectors:** nothing.

## 2.14 What the built engine changed (0.2.0 and 0.3.0)

Read against `suite/cantrip/` at 0.1.0 (B-154's build) **[built]**. Sizes are rough counts of main code lines, tests apart. Two lists, one for each of the two segments of rules (section 7): the staff's parts and the hit rules, **built in 0.2.0 (B-208, 2026-12-16)**, and the enemy model, **built in 0.3.0 (B-210, 2026-12-16)**; "0.1.0" in the second list is the engine as 0.2.0 left it wherever the first list touched it. Nothing a player has is migrated: the pack holds no Cantrip data, 0.1.0 registers no item and saves nothing, so every format stays 1. Only Cantrip's own test datapack (`cantrip_slice`) is rewritten.

**The staff's parts, the hit and clarity (Cantrip 0.2.0), all built:**

| # | What | Where in 0.1.0 | Rough size |
|---|---|---|---|
| P1 | **Gem and glyph exchange roles.** A spell's file names its gem type; `gem/` holds raw and cut items; the design file is a pair of spell and glyph. `gem_effect/` becomes `pair/` | `Defs.Gem`, `Defs.GemEffect`, `Defs.Spell`, `Definitions.design(spell, gem)`, `Loadout.Slot`, `ResolvedSpell.Design`, the readers; `EffectPiece.openToGems` and `childrenOpenToGems` in the api, renamed (no other mod uses them yet) | 120, mostly renames |
| P2 | **New kinds of file:** `glyph`, `wood`, `enchantment`, `named_effect`, `curio_source`, `curio_result`, `control_group`; `frame` loses `sockets` and gains resistances; `inscription` and `trinket` go. A file in an old folder is reported once, with the new folder's name, and not read | `DataReader` (its `KINDS`, the two `switch`es over them), `Defs`, `Definitions`, the schemas, `schemas/kinds.json`, `docs/data-formats.md` | 380, and the schemas |
| P3 | **The loadout and the pipeline:** frame, wood, enchantment, always four faces of spell and glyph, worn curios; stages as 2.8 | `Loadout`, `Pipeline.frameAndInscription` (frame and wood), `Pipeline.trinketBonuses` (goes), `Battle.wornBoons` (becomes the staff's resistances) | 70 |
| P4 | **Curios joined:** each source with the worn results of its effect, as one `Trigger`, when the loadout is resolved. Each inserted result gets a path of its own (its file's ID): the hit ledger keys a hit on its piece's path, so two results left at the same path with the same element would be one hit, the second dropped as a repeat. A zone's radius, length and pulse open to a source's `settings` (0.1.0's zone opens none) | New beside `Pipeline`; `Battle.bound`, `Battle.nearRange`; `Builtins.Zone` | 120 |
| P5 | **Trigger options:** `once_per_cast` (kept by root, dropped with it), `include_minions` with an inherited mark `minion` on the record, the sources already in its chain on the record (2.9, his answer of 2026-12-16); a match's `target_status` (an ID or a list), `has_stat` and `reason`. Charges a trigger restores report under that trigger's record (0.1.0 starts a fresh root at depth 0, which loses the chain). **A cooldown and a once-a-cast are spent on admission, not before** | `Model.Trigger`, `Model.Match`, `CastRecord`, `Battle.admits` (today it writes `triggerReady` before `enqueue` checks the budgets), `Battle.minionHit`, `Battle.restore` | 125 |
| P6 | **One rounding a hit:** step 4 gives the resistance and settles a heal or an immunity, step 5 gathers the percents, then one division rounds | `DamageFunction.resist` and `preHit` become one, `Battle.hit` steps 4 and 5 | 30 |
| P7 | **The hit limit for each player:** counted by target and caster, minions' attacks apart from their owner's spells | `Battle.targetTick`, keyed by target alone today | 15 |
| P8 | **Clarity:** groups on a status, the `blocks` control, the check when a status is applied, clarity given when one ends for any reason but death, with a length that E1's Species will be able to set | `Run.applyStatus`, `Battle.ended`, `Model.Controls`, `Defs.Status`, `Statuses` | 130 |
| P9 | **Who a piece reaches:** `who` on `burst`, `zone` and `line`; ally and enemy as 2.13 says; automatic aim passing over creatures at peace | `Builtins`, `DeliveryRun`, `Battle.land`, `Arena.aim`; new questions on `Combatant` (at peace, whose pet) | 110 |
| P10 | **The `chain` piece** | `Builtins`, `DeliveryRun`; the arena's `near` answers it | 60 |
| P11 | **Small piece settings:** `up_to` on `ward`, `max_active` on `summon` | `Builtins.Ward`, `Builtins.Summon`, `Run.summon`, `Statuses.addWards` (adds without end today) | 45 |
| P12 | **What the loader reports** without refusing (2.9, "What the loader checks"; a wood naming a school; a permanent hold that a spell, pair or curio applies, and a strong Slowness with no group, 2.10) | `DataReader`, after every file is read | 70 |
| P13 | **A dropped action told to its player:** the engine calls a listener with the player and the reason; the message is the core's | `Instruments.drop` (counts only) | 15 |
| P14 | **Tests:** the slice as section 5 has it; a plain test for each rule above; the oracle with one rounding and the new sources; the random-loadout test with frames, woods, curios and clarity; the same test run over a folder of real data files (5.7) | `SliceFiguresTest`, `RandomLoadoutTest`, `EngineRulesTest`, `SlicePack` | 700 of tests |

About **1,290 lines** of main code and 700 of tests, as estimated before the build.

**What the build settled where this page was silent** (each the simplest reading; the page says it in its place): `radius` is kept to 0.01 (2.3); a curio source hears another's chain only with `include_free` (2.9); the two clarities' names, and what is refused of a group (2.10); "struck" for a creature at peace (2.13); a list of the game's things takes one tag with a leading `#` (2.6); the api's `openToGems` and `childrenOpenToGems` are `openSettings` and `openChildren`, one word for a pair and a curio source; a chain's jump is its own setting, 5 blocks unless written, never the spell's range.

**The enemy model (Cantrip 0.3.0), all built:**

| # | What | Where in 0.1.0 | Rough size |
|---|---|---|---|
| E1 | Kind, Type and Species files replace `creature_kind` and `creature`: three readers and schemas (immunities; resistances; `break`, `clarity`, `statuses`, `triggers`, `behaviours` read and kept), the old folders reported; three tag kinds for one; a Species' clarity length given to P8; the deepest weakness the data can reach worked out and reported (2.13) | `DataReader`, `Defs.CreatureKind` and `Defs.Creature`, `Definitions` | 290 |
| E2 | A combatant's one Kind, its Types and its Species, and its maximum health | `Combatant.kinds()` becomes `kind()`, `types()`, `species()`; `maxHealth()` added | 30; every stand-in in the tests changes |
| E3 | Resistance in 2.11's order: the sum (Types and Species add), the Kind's override, Physical at 99, broken, the clamp | `Resistances.of` and `base` (today one base by priority, then live boons) | 60 |
| E4 | The break meter and its state (fill, size, window, who has had their effect), kept in memory as `Statuses` is; saving it on the entity is the core's, with the statuses' attachment (4) | New beside `Statuses` | 150 |
| E5 | The break step 2.4 6b: fill (a weapon's rounded up), judge, `break` event, the player joined to the set and the break effect queued if admitted (it runs after the hit; the breaking hit keeps its amount); the floor after; `died` before `break_ended` on a death; two-type hits in the order of `damage_types` | `Battle.hit` between step 6's ward and step 7 | 120 |
| E6 | The weapon hit path: an engine call the core makes from the pre-damage event, taking a list of elements with amounts and an effect source, returning the new amount | New in `Battle`, beside `hurt` | 80 |
| E7 | Events `break` (its name is read since 0.2.0; here it is raised), `break_ended`, `died`, `warded`; `healed` from more sources, and none for a heal of nothing (0.1.0 fires one for a resistance heal at full health too); match fields `relation` and `broken`; the inherited mark `from_break` | `Model.EventKind`, `Model.Match`, `Event.Fields`, the trigger matcher, `CastRecord` | 120 |
| E8 | Creatures as bearers: their Kind's, Types' and Species' triggers collected as boons; their actions on a root of their own with the inherited depth, queued apart from players'; `creature_tick_budget`; the near index | `Battle.bound` (today statuses, worn trinkets and designs), `Battle.hitPre` (which builds a list of its own) and `enqueue` | 150 |
| E9 | Pieces: `remove_status` (the engine's half, `Battle.removeStatus`, which refuses a status with `blocks` and gives a hold's clarity, is built in 0.2.0); the `ward` piece fires `warded`; the statuses a Type or Species gives on joining, applied by the engine | `Builtins`, `Statuses`, a call the core makes when a creature joins | 80 |
| E10 | **The enchantment's break effect** resolved into the loadout, with its cooldown for each player (until 2026-12-15 this item read it from the frame) | The `enchantment` reader of P2, `Loadout`, E5's admission | 50 |
| E11 | Settings: `break_share` 25, `break_weakness_fill` 100, `break_window` 100, `break_decay` 0, `break_lockout` 100, `physical_ceiling` 99, `physical_elements`, `creature_tick_budget` 8 | `Settings`, `CantripConfig` | 40 |
| E12 | The break display file (its `steps`, 4 by default, and three outcomes) | New reader beside `resistance_display` | 40 |
| E13 | Halving toward zero, beside the one rounding rule | `Rounding` or `DamageFunction` | 10 |
| E14 | The slice's enemies as Kinds, Types, one Species and a meter (5.4); enchantments N1 to N3; the oracle with the break; the data check of the deepest weakness; the random-loadout test with breaks, a Species pen and the limits and controls of 5.7 | `test/` and `SlicePack` | 500 of tests |

About **1,220 lines** of main code and 500 of tests, as estimated before the build.

**What the build settled where this page was silent** (each the simplest reading): the other party a `relation` asks about, above all for a lost summon (2.9); whose a status's trigger on a creature is (2.9); a Species lists no tags (2.13); a creature's last act (2.13); the near lookup (2.13); a sword ends an animal's peace for three seconds but earns no assist; `from_break` stays on a creature's own blow, as the sources do; a break effect's admission comes after the `break` event's triggers, so those are first in a full budget; a break display writes its last step and then the break; the deepest weakness counts a quantity as 0. **The core calls** `joined` once in a creature's life, `gone` when it unloads, `weaponHit`, `healed` and `died` for what the game does, and answers `Combatant.nature` from `Definitions.nature`.

**Nothing changes** in the statuses' stacking, pulses and `show` writes, the charge book, the queue and the depth rule. **Data, never code:** the pack's gem types, spells, glyphs, pairs, frames, woods, enchantments, named effects, curios, Kinds, Types and Species.

All of it is pure logic, testable without the game, with nothing asked of Heddle and nothing drawn.

# 3. The playable core

Everything here needs the game: items, entities, input, screens, the network. Segment 3 builds 3.1 to 3.7, 3.10 and 3.11, the first playable staff; segment 4 builds 3.8 and 3.9 (section 7).

## 3.1 The staff and its component

- **The staff is Cantrip's item class,** registered by the pack under the pack's ID (decision 9 of the gameplan **[magic]**). Its stack carries Cantrip's own component, `cantrip:staff`, format 1:

| Field | What it holds |
|---|---|
| `format` | 1 |
| `id` | A UUID made when the staff is made; what attunement names |
| `frame` | The frame (from a stave pattern); absent on a staff a command made bare |
| `wood` | The wood file of the log it was carved from; absent when that log has none (2.5) |
| `enchantment` | The enchantment, absent until the staff is enchanted; with none, a break does nothing but break |
| `faces` | **Always four entries,** in order, each `{ glyph: <ID or absent>, gem: <item stack, may be empty> }` |
| `charges` | Per spell: charges spent, the next time recharge, the time it is ready again; once for the staff, the clock of its last bearer read when it left them, which a hand-over needs (`ChargeBook.handOver`, 2.7; "They are stored on the staff." **[author, 2026-12-12]**) |

```json
{ "format": 1, "id": "<uuid>", "frame": "<pack>:f1", "wood": "<pack>:w1", "enchantment": "<pack>:n1",
  "faces": [ { "glyph": "<pack>:l1", "gem": { "id": "<cut gem>", "count": 1, "components": { "cantrip:cut_gem": { "format": 1, "spell": "<pack>:s1" } } } },
             { "glyph": "<pack>:l4" }, { "gem": { "...": "..." } }, {} ],
  "charges": {} }
```

- **What each face can be:** empty; a glyph alone, waiting for a gem; a gem alone, which casts its plain spell; or both, with a design or without.
- **The spell is read from the gem,** never written on the staff, so the two cannot disagree. The staff's faces are its slots: face 1 is the first direct key (3.3).
- **Gems are whole item stacks inside the component.** "Gems can be stored in Cantrip's component for now." **[author, 2026-12-12]** A gem keeps every component it had, so taking it out gives back the same gem. **[Gemini A1: one component keeps a face's gem and glyph together]**
- **Replaced whole, never changed in place;** a change is a new component value, as Heddle's and Qualia's components are. **[built]**
- **A spell sits on one face of a staff at most:** the workstation refuses a second gem of the same spell, and a component that holds one twice (made by a command) casts only the first. The same glyph may be on several faces **[default]**: it does something different with each spell.
- **Charges when a gem is swapped:** the staff keeps what was spent for each spell, gem in or out, so taking an empty spell's gem out and setting another of the same spell gives nothing.
- **Unknown fields are kept** when read and written again (a later format adds a field without losing it on an older server's save); a newer `format` than Cantrip knows makes the staff inert and logged, never wiped. A frame, wood, glyph or enchantment whose file is gone does nothing and is kept, so a pack that brings it back gets it back.
- **The selected face is not on the stack.** Changing a held stack's data makes the game redraw the hand as if the item changed (and resets a block being mined **[built: Knack's contract]**), so the selection lives on the player (3.10).
- **Tooltip:** Cantrip registers a Heddle describer for `cantrip:staff` **[built: describers.md]**: the frame, the wood and the enchantment, then each face's spell and glyph, the glyph dimmed where the pair has no design, and under each gem the lines Heddle's describers give for the gem stack itself (its qualia, without Cantrip naming Qualia).

**Room left for items that are not staves.** "when we design the smithing/enchanting/engraving systems, non-staves will be able to deal typed damage and trigger effects as well. Make note of that." **[author, 2026-12-14]** Nothing is built for it now; what keeps the door open:

- The component's name says staff, and a weapon will have one of its own. What the two share are the files: a wood, an enchantment or a source is named by ID and knows nothing of staves.
- A hit names its **effect source** (2.12, point 7): an item and its enchantment, not "the attuned staff". A sword that carries an enchantment's ID fires that break effect by the same once-a-break rule.
- The weapon path takes a list of elements with amounts (E6), not one hard-coded Physical.
- A trigger's bearer is a player and where the trigger came from is only a key, so an engraving's triggers join statuses', pairs' and curios' without a new path.

## 3.2 Attunement: one active staff

- **The player's attuned staff is the staff ID kept on the player** (3.10). Only a held staff whose `id` matches casts; any other staff is inert, with "Not attuned" in its tooltip. "They may only have one active staff at a time." **[author, 2026-12-08]**
- **Attuning happens only at the workstation** (choice 7 (a) **[author, 2026-12-11]**). In segment 3, before the workstation exists, a debug command attunes the held staff.
- **A lost staff** (burnt, despawned) leaves the player attuned to an ID no staff has: the player attunes another at a workstation. Known cuts are on the player and kept; the staff's four gems, its glyphs and its enchantment are lost with it; **the charges spent go with the lost staff** (they are stored on the staff, choice 8.6), so a new staff starts with every spell full (correction in B-154: the first text kept charges on the player). **[Gemini: strengths, on keeping known spells and attunement on the player]**
- **Two copies of one staff** cannot exist by the game's rules except through creative duplication; both would cast. Accepted.

## 3.3 Casting, the cycle key and the four direct keys

- **The staff's own item use casts the selected face's spell.** **[magic: piece 15]** The game tries the block looked at first, then the item **[built: Knack's contract]**, so looking at a chest opens it; sneaking skips the block and casts. A cast that is refused (no charge, a cooldown) answers "pass", so the off hand's item (a shield, food, a torch) is tried next, as the game always does; a cast that goes ahead uses the click, so an off-hand shield cannot be raised by a click that cast. Choice 8.11.
- **Four direct keys** cast faces 1 to 4 whatever is selected, and do not touch the block looked at or the off hand. **A cycle key** moves the selection forward; **sneak and scroll** move it either way while the attuned staff is held. **[author, 2026-12-11: choice 12 (c)]** The keys are Cantrip's key mappings, unbound by default except the cycle key (choice 8.11).
- **One server path.** Item use, a direct key and a trigger's free cast all reach the same server method with a face's number, which the code and the messages call the slot (or a spell, for a free cast). The keys send Cantrip's message `cantrip:cast` with the slot; for a player's cast the server re-checks everything (2.8 step 7; a free cast checks only what 2.9 says) and refuses quietly what it refuses, sending the reason to that player for the action bar.
- **The staff may be in either hand** for the keys; item use needs it in the hand that clicked.
- **Instant spells** run on the press. **Channelled spells** (`cast_time` above 0) hold the item use as a bow does, and begin a Heddle activity in the spells' band (below a stint's, section 6) that ends on release; the game's own slowdown while using an item applies. The slice has none (segment 4).

**A stint comes first.** The author: "I think stint's should take priority over spell, for player inputs. Miscasting a spell when aiming at a garden or vein is much more problematic than the unlikely scenario where you need to cast a spell at the same spot as a garden or stint spot." **[author, 2026-12-12]**[^log] So a player's press aimed at a stint's target (a vein, a garden plot, a prop or tile of a running stint, a held zone) goes to the stint, and no spell is cast from it:

- **What already holds** **[built: scenes.md]**: Heddle's picker consumes a fresh press on a hovered pick volume that takes that button, before the game's own use runs. Wherever a stint's scene offers a volume that takes use, the staff's item use never runs.
- **What the staff's item use checks besides** (this page's proposal): before casting, it asks Heddle whether the block or entity under the crosshair, within the player's reach, is a place whose player input a mod has claimed (H-C6, section 6). If so the item use answers "pass" and casts nothing: the click goes on through the game's order, and Heddle's unused right-click reports it as before, so a stint that starts from a touch still starts. Cantrip never names Stint: Stint (or any mod with targets) registers the claim, Cantrip only asks.
- **The four direct keys** ask the same, with the aim ray's first hit within reach; aimed at a claimed place they cast nothing. Free casts from triggers are not player input and are not asked.
- **What the player is told:** for item use, nothing: the press does what the stint does with it, which is what the player sees. For a direct key, one quiet action-bar line per press ("Aimed at a stint"; the words for the writing pass), since nothing else would answer the key.
- **A channel already running** when the player turns to a stint's target (this page's proposal): the press that began it was not aimed at the stint, so the channel keeps going until it is released or runs out; it is not extended or restarted by any later press, and a press aimed at the stint's target goes to the stint. If that press begins a stint's session, Heddle's arbiter ends the channel, which sits in a lower band and ends rather than pauses when outranked (section 6). Releasing the use key ends the channel as always.
- **Aiming past a stint's target** at something behind it is not possible with the crosshair on the target: the player steps aside. The author's "unlikely scenario" is accepted as the cost.
- **Survival and adventure only** by default; creative casts without spending charges (a server setting). A machine's stand-in player never casts. **[built: Heddle refuses a fake player's activities]**

## 3.4 Targeting, line of sight and aim

- **Decided on the server at cast time,** from the player's eye and look as the server has them. The client never decides a hit. **[magic: risks]**
- **The aim ray** runs from the eye for the spell's `range`, against blocks by their collision shape (so tall grass, flowers and gas clouds do not stop it) and against entities' boxes grown by the piece's `aim_assist` (0.3 blocks by default; 0 for a bolt, which is a real entity). The first entity or block wins. **[Gemini P7: collider shapes, a little aim assist]**
- **A point spell** (an area, a zone) lands at the hit entity's centre, the block face hit, or the ray's end in mid-air, as the piece says (`"needs_surface": true` refuses mid-air).
- **Ground snapping** for zones, summons and blinks: from the aimed point, down at most 4 blocks to a surface that can be stood on; refused when there is none, or when the destination would put the entity inside a block.
- **Line of sight** for areas: an entity inside a burst's radius is hit only if a ray from the burst's centre to its middle meets no collision shape. So no burst through a wall; a burst still curls round a corner it can see past. **[RW: a burst does not pass walls]**
- **Range is round** (a sphere), as the reference game's is inside its square **[RW]**.

## 3.5 Effect pieces, and who an area hits

**Each piece is Java in Cantrip, tuned by data.** "for sure these systems will be defined within the mod" **[author, 2026-12-11]** A piece's methods take one context object (the cast record, the resolved stats, the piece's settings, the level), so a field can be added without changing every piece. **[magic: "Decided early" 7; built: Knack's behaviours and Stint's steps take one context]** Pieces are registered in a Cantrip registry; another Java mod may add pieces through Cantrip's api.

| Piece | Kind | What it does | Tuned by | First slice |
|---|---|---|---|---|
| `cantrip:bolt` | delivery | Spawns Cantrip's own projectile entity, `cantrip:spell_bolt` (defined inside the mod, one entity drawn from the spell's data; not saved: a bolt in an unloading chunk vanishes); flies straight or under gravity, hits the first entity or block, runs `on_hit` at the impact | `speed`, `range` (its life), `num_projectiles` and `spread`, `pierce`, `gravity` | yes |
| `cantrip:line` | delivery | The author's example: traced from the eye along the aim for `range`; stops at the first collision shape; every living entity whose box (grown by `width`) the segment crosses before that is hit once, in order of distance | `range`, `width`, `num_targets` (a cap) | yes |
| `cantrip:burst` | delivery | Every living entity within `radius` of a point, with line of sight from the centre (3.4) | `radius`, `range` (to the point); `who` | yes |
| `cantrip:zone` | delivery | Cantrip's own lingering entity, `cantrip:spell_zone` (not saved), on the ground at a point; every `pulse` ticks runs `each_pulse` on the entities inside, for `duration` | `radius`, `duration`, `pulse`; `who` | yes |
| `cantrip:summon` | delivery | Spawns `num_summons` entities of a type the data names (an EntityJS creature, decision 19), owned by the caster, with health, attack damage and life from the minion stats; carries the cast record | `num_summons`, `minion_health`, `minion_damage`, `minion_duration`; `max_active` | yes |
| `cantrip:chain` | delivery | **New (B-203):** from the event's target, that creature first, then the nearest enemy within `range` of the last not yet reached, until `targets` are; runs `on_hit` on each. For named effects and triggers, not a first cast | `targets`, `range` | yes |
| `cantrip:blink` | delivery | Moves the caster to the aimed point after ground snapping and a space check | `range` | yes |
| `cantrip:self` | delivery | Runs its pieces on the caster | | no |
| `cantrip:damage` | effect | A hit (2.4) per damage type of the spell, or of the element it names | `damage` or `amount`; `knockback` | yes |
| `cantrip:status` | effect | Applies a status | the status's `duration` may read a stat | yes |
| `cantrip:ward` | effect | Gives wards; with `up_to`, only as many as bring the bearer to that number | `ward`, `up_to` | yes (N2) |
| `cantrip:heal` | effect | Restores health, capped at missing health | `heal` | no |
| `cantrip:cast` | effect | A free cast of a named spell from a point or entity of the event, aimed by a rule (`nearest_enemy`, `away`, `random`) | | yes (L3) |
| `cantrip:restore_charges` | effect | 2.7 | | no |
| `cantrip:outcome` | effect | Runs any Heddle outcome with the event's parties as subjects; block-changing spells go through Heddle's acting as a player, so protection and the touch guards apply **[built]** | | no |
| `cantrip:remove_status` | effect | **New (B-188):** ends a status on the target; never one with `blocks` (2.10) | | no |
| `cantrip:modify_hit` | effect | Adds a percent to a hit or cancels it; the one piece a `hit_pre` trigger may run **[built]** | `percent`, `cancel` | no |

**Summons** carry an attachment of Cantrip's own (owner, the cast record, end time) and a small kit of goals Cantrip adds (follow the owner, attack what the owner attacks or what attacks it), so every summon obeys the same ownership whatever creature it is. **A minion's attack is a Cantrip hit** through 2.4, of the element its spell names (Physical by default), carrying the summon's record, with `minion_damage` as its amount; so resistances, wards and the caps apply to it as to any spell. **[Gemini P6: summons need one ownership]** A summon ends at its end time, when its owner dies or leaves the server (choice 8.16), and on `summon_lost`. A cap of summons per player is a setting (default 8). **A great summon of which there may be one says so itself** **[author, 2026-12-16]**: `max_active` on its piece, counted for each player by the creature it makes, so two spells, or a spell and a break effect, that make the same one share the count. It holds whatever the frame or the glyph adds to `num_summons`, and casting it again replaces the one standing, the oldest first, so the charge is not wasted **[default]**. The one replaced is lost for the reason `dismissed`, so a trigger on a minion's death says `"reason": "killed"` and is not set off by it, nor by one that ran out its time.

**Whom a helpful piece reaches.** `who` on a burst, a zone or a line: `"all"` (the default, and what harm uses), `"allies"`, `"enemies"`, or a list of `self`, `ally` and `enemy` as 2.13 defines them. Without `"allies"` there would be no way to write a ward for friends that does not also ward the enemy beside them.

**Who an area hits.** "Spells are tangible and problematic; of a player casts earthquake next to their machines and pets, that's the consequences of their actions" **[author, 2026-12-10]**. So by default an area, a line and a bolt hit every living entity in their way except: the caster (unless the piece says so), entities the game makes invulnerable, creative and spectator players, and entity types in the game's entity type tag `cantrip:spared` (empty by default). The caster's pets and summons are hit, and so are friends where the server's PvP allows: "ally" (2.13) is a word for helpful effects and for effects that aim themselves, never a shield from a spell. **What the author's words do not settle, and this page does not decide:** other players (the server's own PvP switch applies to player hits as it does to swords), teammates in FTB Teams, Keeper Wisps (which "only players can hurt" **[read: Keeper Wisps' concept]**[^wisps], so a spell near a death spot would scatter the wisp's items), and the pack's NPCs. Choice 8.1, **answered (c) by the author on 2026-12-12: Keeper Wisps and the pack's NPCs are in `cantrip:spared` from the start** (segment 3 writes the tag).

**Spells landing on a stint's place.** A stint's priority is over the player's input (3.3), not over what a spell does where it lands. A burst or zone cast from elsewhere that lands on a garden plot or beside a vein hits the living things there like anywhere else ("that's the consequences of their actions" **[author, 2026-12-10]**). A spell that changes a block inside a held zone (a block-changing spell, through Heddle's acting as a player) is seen by Heddle's zone watch as a disturbance by a player **[built: suite-heddle.md, "As built in 0.9.0"]**, and the stint fails or not by Stint's own rules ("a disturbed held zone fails its stint", the author's rule as Heddle's contract records it). Hitting entities is no intrusion to a zone watch **[built]**, so a garden's pests can be fought with spells without failing the plot.

**Block-changing spells** (the author's scope C, "A, B, and C will all be a part of it" **[author, 2026-12-11]**) use `cantrip:outcome` with Heddle's acting as a player. Heddle 0.10.0 breaks blocks as a player; placing or replacing does not exist yet (section 6). None is in the slice.

## 3.6 Better Combat and the staff

**[read]** Better Combat 2.4.0 gives an item a weapon preset from `minecraft/config/bettercombat/fallback_compatibility.json` only if the item's default attribute modifiers include attack damage; the first entry whose pattern is found anywhere in the full item ID wins. In this pack's file, an ID containing `battlestaff` or `battle_staff` gets the two-handed `battlestaff` preset, and one containing `staff` (or `wand`, `sceptre`, `stave`, `rod`) gets `wand`: one-handed, one forward stab, reach -0.5. A data file `weapon_attributes/<item path>.json` for the item overrides the list.

So, proposed: **Cantrip's staff class gives no attack damage,** so Better Combat leaves it alone whatever its ID, the attack button mines and punches as an empty hand does, and the staff is a focus, not a weapon. If the author wants a bash, the pack gives the staff item attack damage and either accepts `wand` or writes its own preset file. Choice 8.14, **answered (b) by the author on 2026-12-12:** "B is fine. We may add melee staff function later, we'll see. Could be fun to have like, a melee focused build that does spell effects on hit." So the staff gets attack damage and Better Combat's `wand` stab (segment 3), and the door stays open for spell effects on a melee hit (a later event on the staff's own hits). Either way the staff's item ID must not contain `battlestaff`, whose preset is two-handed and would block the off hand.

## 3.7 The HUD

- **Cantrip's own GUI layer,** beside the hotbar (left of it by default; a client setting moves it): four faces, each its spell's icon with its charges, a cooldown sweep, the selected one outlined, the glyph's mark beside it, dimmed where the pair has no design, the recovery as a thin bar, and the small mark for a dropped action (2.9). **[Gemini P6: four icons above the crosshair would block aim]** Choice 8.13.
- **Heddle's HUD row** (above the crosshair **[built]**) gets only a channel's progress, in segment 4.
- **Drawn from what the server sent** (3.10): no rule is evaluated on the client.

## 3.8 The workstation and the codex, on LDLib2 (segment 4)

- **The workstation** is a block class Cantrip supplies (the pack registers it) with a block entity holding its inventory, and a screen. There the player attunes a staff, cuts a raw gem into a spell they know, and sets and takes out gems; it is a recharge site (2.7). Gems are swapped nowhere else, and the spellbook is a reading book: the cuts its reader knows and what each glyph does with them **[author, 2026-12-16, 149 A]**. Cutting stays here for now: "We will likely have a specific gemcutting station and stint later." **[author, 2026-12-16]**
- **What the screen shows of the staff:** its frame, wood and enchantment, the four faces, a **live preview** of each face's resolved tags and stats and what the pair does, and which named effects the worn curios make whole. Computed by the server on request and sent back, never on the client. **[magic: piece 12; Gemini: the preview is the main guard against unreadable combinations]**
- **What it shows of a glyph, before it is carved:** "148 - A" **[author, 2026-12-16]**. Every gem type it works with, cuts not yet learned included, as a list the player can read in one look:
  - each gem type with **how many of its cuts** the glyph works with ("3 of 5"), since a pair is by spell;
  - for a cut the player knows, its name and what the pair does; for one they do not, a blank line that counts but names nothing **[default]**, so the list tells them what carving commits to without giving away a dungeon's find;
  - the staff's own four faces, each marked works, sleeps or empty for this glyph.
- **What it warns about,** each a line on the screen, none a refusal:
  1. **Setting a gem where the face's glyph sleeps:** the spell casts plain.
  2. **A frame or wood bonus that reaches none of the four faces,** by how many it does reach ("Fire: 2 of 4 faces").
  3. **A worn curio whose other half is not worn.**
- **What carving a glyph warns about,** at the station where that is done (next point):
  1. **It is for good:** "This glyph cannot be removed from this face." The carving begins only on a held press **[default]**.
  2. **The gem on that face now has no design with it:** the glyph would sleep at once.
  3. A glyph that suits few of the pack's cuts needs no warning of its own: the count in the list says it.
- **The same list where the glyph is traced.** Glyphs are traced at a station of their own, not at this one (99 B **[author, 2026-12-13]**), which is Stint's and never names Cantrip. So the list is also the glyph's own description, given through a Heddle describer wherever a glyph is shown as an item or named **[built: describers.md]**, and the tracing station needs only to show what it is about to trace, and the two warnings above (7.3).
- **The codex** lists the player's known cuts by gem type, each with the glyphs that have a design for it and what each does (pillar 5, every recipe discoverable). It opens from the workstation and from the spellbook (149 A).
- **On LDLib2.** "Cantrip's screens can rest on LDLib2." **[author, 2026-12-12]** What that means:
  - Cantrip's `neoforge.mods.toml` requires `ldlib2` (version range from the installed 2.2.49 up) from the release that adds the screens (segment 4), not before: the rules engine and the first playable staff name no LDLib2 class, so they stay a two-mod bare run.
  - The build's check lets Cantrip require LDLib2 once that is written down for it; today it still refuses **[built: `tools/suite.js` rule 2, and its mutant "Cantrip requires LDLib2 before its allowance is written"]**.[^suitejs]
  - A bare server for Cantrip is then Heddle, LDLib2 and Cantrip. LDLib2 2.2.49 itself requires only NeoForge (`[21.1.216,)`; JEI optional) **[read]**, so the bare run stays small.
  - LDLib2's client classes stay in Cantrip's client packages (the build's rule 4); its common classes (a screen's menu sync) may be named from common code once LDLib2 is required.
  - Cantrip is then not loadable without LDLib2, which is in this pack because Multiblocked2 requires it and Photon declares it **[read]**.

## 3.9 Curios through Heddle's hook (segment 4)

- "Optional hook." **[author, 2026-12-10]** What a source and a result are is 2.9's. Cantrip asks Heddle which stacks a player wears (`HeddleApi.worn()`) and listens for `WornChangeEvent`, which throws away the player's cached loadout **[built: Heddle 0.11.0, actions.md]**; so Cantrip never names Curios, and with Curios absent no curio counts.
- **Only Curios slots count,** not armour **[default]**.
- **The slots are the pack's ordinary ones** (142 C): no slot type of Cantrip's own, no cap. "If we need more slots, we can solve that later." **[author, 2026-12-15]**

## 3.10 What the player holds, and what the client is told

Section 4 lists the stored and sent forms. Here, what the core keeps on the player: known spells (the cuts they have learned), the attuned staff's ID, the selected slot, the recovery's end, `combat_until`. One `PlayerData` of Cantrip's **[built]**, kept through death. The charges live on the staff (3.1, 2.7), kept at death as the author answered (choice 8.6: "A. They are stored on the staff.").

## 3.11 Zero charges

"a player with no charges just doesn't get to use spells til they get more charges" **[author, 2026-12-10]**. A cast of a spell with no charge is refused: nothing happens, no charge or cooldown is touched, the action bar says so once per press, a quiet sound plays, and the item use passes to the off hand. No fallback spell, no bash from Cantrip. The recharge avenues (2.7) are how charges come back.

## 3.12 What the playable core changed (0.4.0)

Built in B-212 from [its sketch](../../suite/cantrip/docs/api-sketch-0.4.md), whose sections hold the reasons. Where it differs from the pages above, this is what is so:

- **Presses are kept.** A press that meets the recovery waits its turn, one for each face in the order pressed, so a quick roll over four keys casts all four; one that meets the last ticks of a cooldown (`cast_buffer`, 10) waits too. Each is asked everything again when its turn comes. Putting the staff away drops them (3.3) **[default]**.
- **What a refused right-click does** (3.3): with no charge, or a long cooldown, it passes to the off hand as written; **in the recovery it does not**, or holding the button would raise an off-hand shield between two casts **[default]**.
- **The client shows a cast at the press,** before the server's word: the sound, the swing, the line or the burst by its own ray, the charge gone and the bar. The answer puts a wrong guess right. The server's own effect goes to everyone else. No hit is ever decided on a client (3.4).
- **The messages** are `cantrip:cast` (the client's number for the press, face, hand, whether by use, yaw and pitch) and `cantrip:select`; back come `cantrip:cast_answer` (which takes `cantrip:refused`'s place: every press has an answer), `cantrip:charges`, `cantrip:loadout` and `cantrip:dropped`. Of the sync channels only `cantrip:parts` is sent yet: colours and which pairs have a design; the words come with the codex.
- **A spell with nowhere to land is refused before its charge is spent** (a zone, a summon, a blink, a burst that needs a surface), and so is a summon past the most a player may own. A summon is put down within 8 blocks **[default]**.
- **One battle for each level.** Two fights at the same coordinates in two dimensions hear nothing of each other; an enchantment's cooldown and a chain's count do not cross with a player who changes level, what is on them does.
- **What is kept on a creature** (4): its attachment writes the state it holds, if it holds one, and else what its level's battle says, because the game stops tracking a creature before it saves it. Times are ticks left, so a break waits out an unloaded chunk.
- **Where a hit comes from,** for a shield: the caster's eye, or an area's centre (2.4 step 7 says the point of impact, which lies on no side of a body).
- **A summon's own blow is turned into its spell's hit** wherever it comes from, and a summon drops nothing. One whose chunk unloads is lost as dismissed, and one that comes back from a save is taken away, so nothing reads the saved record 4 speaks of; the attachment holds its owner only.
- **A player's own hits that are no weapon's** are named by the pack in `cantrip:not_weapon_hits` (thorns, a thrown potion, Apothic Attributes' extra hits): each names the player as the one who struck (2.12, point 7).
- **For a pack's rules:** `cantrip:restore_charges` (an outcome: `spells`, a spell, `{"tag": ...}` or `"all"`, and `amount`) and `cantrip:break_step` (a quantity, for the break display).
- **Not built, and where it goes:** Jade lines and how a resistance shows (segment 5); spells' own sounds and effects (the game's own by delivery for now); a bolt drawn ahead of the server's.

## 3.13 What building a staff changed (0.5.0)

Built in B-220 from [its sketch](../../suite/cantrip/docs/api-sketch-0.5.md), whose sections hold the reasons. Where it differs from the pages above, this is what is so:

- **The layout is the author's choice:** "170 - A" **[author, 2026-12-16]**, all of it on one screen with the text at two thirds of the usual size (drawn in `suite/cantrip/docs/station-mockup.html`).
- **The preview is sent when something changes, and never asked for** (4): the server holds the menu, so it knows both staves, the gem in hand and what is worn. It shows a staff with nothing that is on the player at the moment **[default]**.
- **Cutting works as the game's stonecutter does:** choosing shows the cut gem, taking it uses up the raw one. What lies in the station stays there, and everyone who opens it sees the same **[default]**.
- **A held spell** (3.3) is one with a `cast_time`, whoever gave it one, a glyph too. Its file's `channel` says how: a **windup** (the default) is held that long and then cast, and costs nothing until it goes off; a **stream** is cast at once and again each `pulse`, for one charge. A stream's first pulse is an ordinary hit and the later ones are periodic (2.9), and it may hold no zone, summon, blink or free cast. Being hurt ends neither **[default]**.
- **The game's own "using an item" is not used** for it, as 3.3 had it: the client lets go of that whenever the use button is up, so no key could hold a spell. The slowdown is the same.
- **Three channels, not six,** tell a client of the parts (4): `cantrip:parts` (spells, gem types, glyphs, which pairs have a design), `cantrip:pairs` (what each does) and `cantrip:curios`.
- **A pair with no line of the pack's** says what its file does, made from the file (3.8).
- **`/cantrip learn` and `forget`** stand in for the dungeons.
- **The random staves leave held spells out** (5.7), and so does `node tools/suite.js staves` over a pack: they are judged by hand until how long a hand holds one is modelled.
- **Not built, and where it goes:** the outcome `cantrip:cut_gem` with its siblings of 7.3, a glyph's description where it is traced, and carving's two warnings (segment 6: there is no glyph item yet); whole effects in `cantrip:loadout`, which nothing shows; a gem's grade (150 A), until there are grades.

# 4. Stored and sent forms

Every stored form carries one whole-number format; every data file carries `"format": 1`, has a schema, and is described in a page written with the code **[magic: "fit to publish"]**.

| What | Where | Format | Saved | Sent, and when |
|---|---|---|---|---|
| **The caster** (`cantrip:caster`): known spells (cuts), attuned staff ID, selected slot, recovery end, `combat_until` (the charges live on the staff: the next row) | Heddle `PlayerData`, kept on death | 1 | With the player | To that player only, on every change **[built]**: a cast changes it once (the recovery end); a recharge changes only the staff, never this row |
| **The staff** (`cantrip:staff`): 3.1, its charges included (per spell: charges spent, next recharge time, ready time; and the clock of its last bearer when it left them, for a hand-over; "They are stored on the staff." **[author, 2026-12-12]**) | The stack's component | 1 | With the stack | With the stack, by the game. A charge spent changes the held stack's component, which resets a block being mined (`suite/README.md`, "Rules every suite mod follows in play", 4): Segment 3 must not write it while the staff mines, or keeps the live count on the player and writes it back to the staff when the staff leaves the hand |
| **A cut gem** (`cantrip:cut_gem`): its spell (2.6) | The gem stack's component | 1 | With the stack | With the stack, by the game |
| **Statuses, wards and the break** (`cantrip:statuses`): per status its stacks, each with end time and applier's record, clarity among them; the ward count; the break meter's fill, the end of a break's window, the pause after one, and the players whose break effect has fired this break; every time as ticks left (B-212) | An attachment on living entities, first written by segment 3 (0.1.0 keeps statuses in memory and saves nothing) | 1, the meter included from the start | With the entity (a mob keeps a status, and a break, through a chunk unload) | Not sent by Cantrip: the client sees the mirrored mob effects and the qualia the `show` and break display outcomes write |
| **A summon** (`cantrip:summon`): its owner | An attachment on the summoned entity | 1 | With it, only so that one back from a save is known for a summon and taken away (3.12) | Not sent |
| **Bolts and zones** | Cantrip's entities | | **Not saved** | The game's own entity sync |
| **Definitions**: spells, gem types, glyphs, pairs, frames, woods, enchantments, curios with their named effects, statuses' names (what tooltips, the HUD and the codex need) | Data files under `data/<ns>/cantrip/` | each 1 | | To every client through Heddle sync channels, **three of them** (3.13: `cantrip:parts` for spells, gem types, glyphs and which pairs have a design, `cantrip:pairs`, `cantrip:curios`; a frame, wood or enchantment is named from its ID and is not sent), on joining and after `/reload` **[built: sync.md]**; each kept under Heddle's 64 KiB guidance, so a roster past about a hundred spells splits a channel further. **Pairs are the one kind that grows by multiplying:** 16 spells by 10 glyphs is up to 160 files, so that channel sends a pair's words and IDs, not its pieces |
| **The loadout**: per face, the resolved tags and stats and whether the pair has a design; which named effects the worn curios make whole | Computed on the server | | No | Cantrip's message `cantrip:loadout` to the player, when anything that feeds it changes (a gem, a curio, a caster status's start or end), with a version number |
| **The preview** (segment 4, 3.13) | Computed on the server for whoever has a workstation open | | No | `cantrip:preview`, to that player when what it shows has changed; nothing asks for it |

**Messages** (network version "2" from 0.5.0): client to server `cantrip:cast` (slot), `cantrip:select` (slot, or a step), `cantrip:release` (a held spell's key is up) and `cantrip:station` (what is asked at the workstation), both from 0.5.0; server to client `cantrip:cast_answer` (each press's, with why not and how long to wait), `cantrip:charges`, `cantrip:loadout`, `cantrip:dropped` (for the HUD's small mark, at most one a second, 2.9), `cantrip:preview` (segment 4).

**Data folders,** all under `data/<ns>/cantrip/`: `element/`, `tag/`, `spell/`, `gem/`, `glyph/`, `pair/`, `frame/`, `wood/`, `enchantment/`, `named_effect/`, `curio_source/`, `curio_result/`, `status/`, `control_group/`, `recharge/`, `kind/`, `type/`, `species/`, `resistance_display/`, `break_display/`. 0.3.0 reads all of these. A file in one of 0.1.0's folders that are gone (`gem_effect/`, `trinket/`, `inscription/`, `creature_kind/`, `creature/`) is reported and not read. Beside them Cantrip ships `data/cantrip/damage_type/` (the eight) and the damage type tags of 2.1.

**Settings:** `config/cantrip-server.toml` (budgets and caps of 2.9, `creature_tick_budget` among them, `hits_per_target_tick`, `combat_linger`, the summon cap, creative casting, `cast_buffer`; from B-188 the break's `break_share`, `break_weakness_fill`, `break_window`, `break_decay`, `break_lockout`, and `physical_ceiling` with `physical_elements`, 2.11 and 2.13) and `config/cantrip-client.toml` (the HUD's place and scale).

# 5. A vertical slice on paper

Six spells in five gem types, six glyphs, two frames, two woods, three enchantments, two named effects with three sources and four results, and four test enemies. **Every name here is a structural placeholder**, a working label for a structure and its numbers; what the pack ships is designed and named later, by the author and a writing pass. Numbers are damage points (2 to a heart) and ticks (20 to a second). An iron sword, for scale, hits 6 about 1.6 times a second, near 9.6 a second before armour.

**What was redone on 2026-12-16 (B-203):** the glyphs take over the old gems' designs, with one changed to keep his writing rules (L1 on S1 now costs damage) and one added (L6 on S4, a hold); the old trinkets and the old placeholder frame are gone; frames, woods, curios and a hold are new, and so is every figure for a full staff. The figures for a bare staff (no glyph, frame, wood, enchantment or curio) are B-148's and B-188's and still hold: no rule under them changed, since the slice has no percentage at step 5 for the one rounding to alter. The full staff's were found with a small simulator of 2.3, 2.4, 2.9 and 2.13 as written (`prototypes/magic/slice-sim/`, its output beside it), and checked by an analyst with arithmetic of their own.[^slicesim] **What the simulator leaves out:** distance (a burst, a line and a zone reach every creature, a chain the first three), L3, range and health bonuses, E1's armour against minions, and the separate count for minions' hits.

**What was worked out again in B-208 (2026-12-16),** after the author let one source's chain set off another's (2.9): the curio rows of 5.5 and the limits of 5.7, in the simulator first (`CHAINS=old` replays the rule before, and gives B-203's output to the digit), then against the engine. **They hardly move** (minions are another matter, 5.5), because `once_per_cast` and the cooldowns already let O1 and O2 each act about once a cast: the rule changes what wakes a source, not how often it may wake. **The engine itself confirms what needs no break** (`SliceFiguresTest`): the table of sums, what a bare staff lands, the hold, and the ten-second row for each part with the simulator's break turned off (`BREAK=off`), where the two programs, written apart, agree within 2%. **With the break (B-210)** they agree within 2% on every row of that table too, and the engine gives 5.6's table hit by hit and 5.5's biggest casts as this page has them, but for one row of the ghost's (5.6).

## 5.1 Spells

| | Gem type | Delivery, tags | Element | Damage | Charges | Cooldown | Profile | Other stats |
|---|---|---|---|---|---|---|---|---|
| **S1** | J1 | bolt; Sorcery, projectile | Fire | 6 | 12 | 0 | workhorse | range 32, speed 1.5, recovery 10 |
| **S2** | J2 | line; Sorcery, line | Lightning | 10 | 6 | 30 | workhorse | range 24, width 0.5 |
| **S3** | J3 | burst; Sorcery, area | Ice | 7, and chill | 5 | 40 | workhorse | range 20, radius 3 |
| **S4** | J4 | zone; Ritualism, zone | Poison | 3 a pulse | 4 | 60 | heavy | range 16, radius 2.5, duration 160, pulse 20 (8 pulses) |
| **S5** | J5 | summon; Summoning, summon | (minion: Physical) | minion 4 a hit, about 1 a second | 3 | 0 | heavy | 1 minion, health 20, life 400 |
| **S6** | J5 | blink; movement, Arcane | Arcane | (none) | 5 | 60 | workhorse | range 12 |

J1, J3 and J5 have two cuts, so a test sees the player's choice; the others have one. (J5 alone until 0.5.0, which added two held spells to the slice: **S7**, a cut of J1, winds up for 30 ticks and bursts; **S8**, a cut of J3, sends a line every 10 for 60. The figures below are of S1 to S6.) Every spell's `recovery` is 10 unless listed. The two profiles: **workhorse**, one charge every 40 ticks out of combat, all on rest and at a site, items yes, triggers no, kept at respawn; **heavy**, no time recharge, all on rest and at a site, items and triggers yes, kept at respawn.

**Statuses:** **chill**, `refresh`, 100 ticks, mirrors Slowness I, shown as a label quale; **burning**, `stack` to 5, 60 ticks a stack, a pulse every 20 ticks of 1 Fire per stack (periodic), shown as a label quale with its count; **rooted**, `refresh`, 40 ticks, the `root` control, in the immobilizing group; **cut-L** and **cut-F**, `refresh`, 100 and 60 ticks, Lightning −25 and Fire −25.

## 5.2 Glyphs: designed pairs

36 pairs; 17 designed, 19 with nothing designed (the glyph sleeps).

| | S1 bolt | S2 line | S3 burst | S4 zone | S5 summon | S6 blink |
|---|---|---|---|---|---|---|
| **L1** | +2 bolts (3, spread 8°), damage −2 | — | radius +1 | — | +1 minion | — |
| **L2** | adds Ice (tag and type), damage −2 | — | adds Lightning (tag and type), damage −2 | — | — | — |
| **L3** | — | on a kill by this spell's paid cast (`include_free` false): a free S2 from the victim at the nearest enemy within 12 | — | — | when a minion is killed (`reason` killed, `include_free` false): a burst of 6 Physical, radius 2, at it (free) | — |
| **L4** | charges +4 | cooldown −10 | charges +2 | duration +60 | — | charges +3 |
| **L5** | each hit applies 1 burning | — | — | each pulse applies chill | — | — |
| **L6** | — | — | chill lasts +60 | each pulse applies rooted | — | on a blink: a burst of 6 Arcane, radius 2, where the caster left (free) |

L1's three bolts cost 2 damage each, by writing rule 1 (shots and damage multiply); the old design had no cost and made a bolt staff the best at everything. L1 on S5 has none of its own: what multiplies a minion's number is F2, which carries it. Burning, at 1 a stack, is under writing rule 4's 3 a hit on purpose, so a test sees a hit of 1.

**What the station says of L6,** as an example of 3.8: J3, 1 of 2 cuts (1 of 1 before S8); J4, 1 of 1; J5, 1 of 2; J1 and J2, none.

## 5.3 Frames, woods, enchantments and curios

| | What it gives |
|---|---|
| **F1** (frame, Sorcery) | Sorcery: damage +50%, range +25% |
| **F2** (frame, Summoning) | Summoning: +1 minion, minion health +50%, minion damage −1 (the cost, by rule 1; flat, by rule 4) |
| **W1** (wood) | Fire: damage +25%. Ice: radius +1 |
| **W2** (wood) | Lightning: charges +2. Poison: duration +40 |
| **N1** (enchantment) | 6 Arcane on the broken creature |
| **N2** (enchantment) | The caster gains 1 ward, `up_to` 2; `cooldown` 100 for each player |
| **N3** (fixture) | A burst of 6 Arcane, radius 2: for a negative control only |

| Named effect | Delivery | Sources | Results |
|---|---|---|---|
| **chain** | `cantrip:chain`, 3 targets, 5 blocks a jump | **O1:** a hit on a chilled creature, `include_free` true; once a cast, cooldown 20. **O2:** breaking a creature, `include_free` true; cooldown 30 | **R1:** 3 Lightning each. **R2:** cut-L each |
| **linger** | `cantrip:zone`, radius 2, duration 80, pulse 20 (4 pulses) | **O3:** a hit of a spell with a radius, `include_periodic` true; once a cast, cooldown 60 | **R3:** 3 Fire a pulse. **R4:** cut-F each pulse |

Each effect has one damaging result (rule 2). O1 and O2 hear free hits, so that a chain of one can set off the other (the author's rule of 2026-12-16, 2.9). **Rule 3 is broken once, on purpose:** R1's damage can break a creature, which is what O2 waits for. A chain of O2's own that does so does not wake O2 again, since O2 is in that chain; one of O1's does, which is the rule at work; and a test sees both.

## 5.4 Test enemies

| | Health | Kind (placeholder K1 to K3), its immunities | Types (placeholder Y1 to Y4), their resistances | Resistances in all | Meter (25%) | Count |
|---|---|---|---|---|---|---|
| **E1**, quick | 20, armour 2 | K1 (living): none | none | all 0 | 5 | 1 |
| **E2**, heavy | 60, armour 0 | K2 (construct): Poison | Y1: Physical 50, Fire 50, Ice 50, Lightning −50 | Physical 50, Fire 50, Ice 50, Lightning −50, Poison 100 | 15 | 1 |
| **E3**, swarm | 12 each | K3 (undead): Poison | Y2: Dark 75, Holy −50; Y3: Arcane 50, Fire −25 | Dark 75, Holy −50, Arcane 50, Fire −25, Poison 100 | 3 | 6 |
| **E4**, large | 300, armour 0 | K1 (living): none | Y4: Lightning −50 | Lightning −50 | 75 | 1 |

E4 is the 300-health dummy 2.13's long fights were measured on, made an enemy of the slice because E1 to E3 do not live long enough to show a full staff anything (5.5). Poison hurts everything unless a Kind opts out (the author's answer to choice 8.9, 2026-12-12), so the slice's K2 and K3 name Poison among their immunities. The Kinds' labels in brackets are the author's four names, used as placeholders for structure only; their real immunity profiles are his to give (2.13). **One Species** stands in the slice's test datapack: C1, for E2's stand-in (an iron golem), with Kind K2, Type Y1 and a Holy resistance of 10 of its own, so a test sees a Species' own value add to its Types'. It sets no `break`, so every slice enemy takes the pack's meter and window.

## 5.5 The arithmetic

**The sums a staff makes,** by 2.3's one rule, every one shown:

| | Bare | F1 | F1 + W1 | F2 | W2 |
|---|---|---|---|---|---|
| S1 damage | 6 | ⌈6 × 1.5⌉ = 9 | ⌈6 × 1.75⌉ = ⌈10.5⌉ = 11 | 6 | 6 |
| S1 + L1, a bolt (three of them) | 6 − 2 = 4 | 9 − 2 = 7 | ⌈10.5 − 2⌉ = 9 | 4 | 4 |
| S2 damage, charges | 10, 6 | 15, 6 | 15, 6 | 10, 6 | 10, 8 |
| S3 damage | 7 | ⌈10.5⌉ = 11 | 11 (and radius 4) | 7 | 7 |
| S3 + L2, each of two elements | 7 − 2 = 5 | ⌈10.5 − 2⌉ = 9 | 9 (and radius 4) | 5 | 5 |
| S4 a pulse, pulses | 3, 8 | 3, 8 | 3, 8 | 3, 8 | 3, 10 |
| S5 minions × damage | 1 × 4 | 1 × 4 | 1 × 4 | 2 × 3 | 1 × 4 |
| S5 + L1 | 2 × 4 | 2 × 4 | 2 × 4 | 3 × 3 | 2 × 4 |

The percents add before they multiply (50 + 25 is 75, never 1.5 × 1.25), and each sum rounds up once, when the staff is resolved: these whole numbers are what the tooltip shows and what a hit starts from.

**Armour,** for Physical only: Apothic Attributes' formula as this pack configures it, damage × a / (a + armour) with a = 10 below 20 damage (the analyst's read of `ALCombatRules` and `minecraft/config/apotheosis/apothic_attributes.cfg`).[^numbers] An iron sword lands near 8 a second against E1.

**Damage a bare staff's hit lands, unbroken** (⌈amount × (100 − r)/100⌉, the default `rounding`; under the optional `TOWARD_ZERO`, S1 on E3 is 7 and S3 on E2 is 3):

| | E1 | E2 | E3 (each) |
|---|---|---|---|
| S1, 6 Fire | 6 | 3 | 8 |
| S2, 10 Lightning | 10 | 15 | 10 |
| S3, 7 Ice | 7 | 4 | 7 |
| S4, 3 Poison a pulse | 3 | 0 | 0 |
| S5 minion, 4 Physical | 3.33 (armour 2) | 2 | 4 |

**The one rounding, on a small hit:** 3 damage on a creature at −35 with a +15% before the hit lands ⌈3 × 1.35 × 1.15⌉ = ⌈4.66⌉ = 5. Rounded twice, as 0.1.0 does, it was 5 and then ⌈5.75⌉ = 6, twice the 3 it started from.

**What each part adds,** in ten seconds on E4, the faces S1 + L1, S2 + L4, S3 + L2 and S4 + L5, casting whatever is ready (the simulator's mean of 4,000 fights, the dummy not dying):

| The staff | Damage in 10 s | Against the line above |
|---|---|---|
| Bare: four gems, nothing else | 194 | |
| and its glyphs | 279 | +44% |
| and F1 | 442 | +58% |
| and W1 | 494 | +12% |
| and N1 | 500 | +1% |
| and one source, one result (O1, R1) | 546 | +9% |
| and two sources, two results (O1, O2, R1, R2) | 602 | +10% (+20% over no curio) |
| and every curio of the slice | 725 | +20% (**+45% over no curio**) |

So the frame and the glyphs make the staff, as he asked of them; the wood is modest here because three of the four faces are not Fire; and **curios are the part that grows with how many are worn**. That is his to watch when he writes them (147): the slice's seven, written to all four rules, are nearly half a staff again.

**Time to kill,** casting whatever is ready, the fastest of 20,000 fights and the usual one:

| | E1 (20) | E2 (60) | E4 (300) |
|---|---|---|---|
| Bare, S1 to S4 | 1 s, 1.5 s | 3 s, 3.5 s | 15 s; often not from one bar |
| With glyphs | 0.5 s | 1.5 s, 2.5 s | 9.5 s, 10.5 s |
| With F1, W1, N1 | one cast | 1 s, 1.5 s | 5 s, 6 s |
| and every curio | one cast | 0.5 s, 1 s | 3.5 s, 4 s |
| A summoner: S5 + L1, S2 + L4, S3 + L2, S4 + L4 on F2, W2, N1 | 0.5 s, 1 s | 1.5 s, 2.5 s | 6.5 s, 7.5 s |

Nothing runs away: each multiplication still happens once. But a full staff is about two and a half times a bare one before a curio is worn, and nearly four times with them all, **so an enemy's health has to be set against full staves,** and the first real enemies (segment 5) are where that is done.

**A hold, in numbers:** S4 + L6 roots for 40 ticks at the first pulse (tick 20); the pulse at 40 finds it held and does nothing; it ends at 60 and clarity runs to 160, through every pulse till then; the last pulse, at 160, roots again to 200. So one zone holds a creature 80 ticks of 200, and one cast over and over never passes 40 of every 140 (29%).

**The biggest single casts** on dummies that cannot die, found by a directed search and by hand, each re-added by an analyst:

| What | How much | How |
|---|---|---|
| One hit | 38; 30 without curios | S2 on F1 (15) on a broken E2 with cut-L: −50 − 25 = −75, broken −150, 15 × 2.5 = 37.5 |
| One cast on one target, on its tick and the next | 60; 65 with N1 | S1 + L1 on F1 and W1 (9 a bolt) on an E3 with both cuts, breaking it: the first bolt at −50 lands 14, the next two at −100 land 18 each, O1's and O2's chains 5 each, then N1's 5. (On one already broken: 54, and one chain of 5) |
| The same, over the cast's whole life, minions aside | 71 | S4 + L4 on W2, on E1 that an earlier cast's O3 left with cut-F: 13 pulses of 3 = 39, O3's zone with both results, every pulse of it cut, 20, and N1 twice, since the zone outlives the break and its pause and breaks E1 again. (69 until B-208, with the first pulse uncut) |
| One cast on all targets | 168; 198 with N1 | S3 + L2 on F1 (9 Ice, 9 Lightning) on six E3 that it breaks, all already cut by two earlier chains: 6 × (9 + 14) = 138, O1's and O2's chains 2 × 3 × 5 = 30, six N1 of 5 = 30. With three of them cut, as the search found it, 153 and 183 |
| A cast of minions, whole life | 180 | S5 + L1 on F2: three minions of 3, 20 hits each (the attack on a minion's last tick counts, as a zone's last pulse does) |
| Free actions from one cast, minions aside | 13 | A long zone (S4 + L4) in the swarm: its pulses fire the break effect on each of the six in a window, and again in the next window: twelve effects, and O3. (The search found 11.) **With minions, 23 and more:** below |
| Actions on one tick | 9 | six break effects and the three sources; the budget is 24 |

**What minions do to these figures** (found by B-208's analyst on the engine, with the break added as this page has it; the simulator has no L3, sends every minion at the first creature and never kills one):

- **A cast of minions makes up to 23 effects over its life,** on creatures that cannot die. S5 + L3 on F2, N1, O1, O2, R1: two minions strike for 400 ticks, long enough to meet three break windows, and each break of each of the six fires N1 (a minion's hit does, 127 A): 18. Each minion, killed 200 ticks apart, bursts and breaks creatures: 2 bursts, O2 twice, O1 once. With the slice's real healths, 17.
- **Your own spell may kill your own minions,** since a line or an area hits whatever is in its way (3.5), and a kill of one's own counts as any kill. S2 + L3 then casts a free S2 for each: on F1 at a broken E4 with cut-L, 76 on one target in a cast with one minion killed and 152 with three, where the most without is 60 (with the six a staff on F1 can own, 274: 5.7). Through a swarm of six E3 and one's own minions (L3 on S5 bursting at each) the same line makes 20 effects with six minions and 24 with eight, the summon cap, and the budget drops none. If the swarm is already wounded (9 health of 12), so that the bursts kill too, it makes up to 25 and 27, the most from one cast, and the tick's budget of 24 cuts in: 1 or 2 dropped with six minions, 3 or 6 with eight. S3 + L2 does it too, with no L3 of its own: each minion it kills bursts by S5's L3.
- Neither comes from the author's chain rule: O1 and O2 hearing free hits adds at most three effects to a cast of these.

**Loops, and what stops each:**

1. **L3 on S2.** A kill by a paid S2 casts a free S2; its kills set off nothing, since L3 ignores free casts. So one paid line causes as many free lines as it kills. Were a pack to write L3 with `include_free` true, a crowd of 30 would see 30 free lines, and depth 4 stops any chain either way.
2. **O1 with L5 on S4.** The zone's pulses apply chill; its own hits are periodic, which O1 ignores, so the zone never sets off O1. Another spell's hit on the chilled creature does.
3. **O1's chain breaks a creature and wakes O2, whose chain reaches a chilled one.** O1 is already in that chain, so it ends there: two links at most from one hit, as many as the sources worn (2.9). With the check on sources taken out, their cooldowns and O1's once a cast would still end it, and depth 4 ends a pair of sources written with neither.
4. **L3 on S5.** A minion's death sets off a free burst one deeper than the event. A minion that burst kills carries its free record (2.9), and L3 ignores free events. Written with `include_free` true, each death would be one deeper than the last and depth 4 would stop the chain.
5. **R1's hit breaks a creature:** in O1's chain it wakes O2 once; in O2's own, nothing. N1 fires for spells on the staff only (a curio's hit names none, 2.13).
6. **Two players' hurt-triggered boons** (none in the slice): bounded by depth, since a hurt from a Cantrip hit carries its record (2.9).

**Knife edges to watch in the first playable staff's rows** (one point decides them): whether a line crosses two or three of the swarm; a pulse and a clarity ending on the same tick (S4 + L6 at 160: statuses end before zones pulse, so the root takes). The numbers also assume the enemies do not fight back, the bolts all meet one target, and how a swarm stands.

## 5.6 The break, in numbers

The meter is ⌈maximum health × 25 / 100⌉ (2.13's defaults); a hit on a weakness fills double what it lands; the breaking hit lands at the unbroken values. For a spell's Physical, "lands" is the amount before armour, which is also what it fills. Checked by B-188's analyst for a bare staff's hits; the glyph and curio rows follow the same sums.

**Hit by hit, a bare staff unless said:**

| | E1 (meter 5) | E2 (meter 15) | E3 (meter 3 each) |
|---|---|---|---|
| S1, 6 Fire | lands 6: breaks on hit 1; broken 6 | 3: hit 5; broken 5 | 8, fills 16: hit 1; broken 9 |
| S2, 10 Lightning | 10: hit 1; broken 10 | 15, fills 30: hit 1; broken 20 | 10: hit 1; broken 10 |
| S3, 7 Ice | 7: hit 1; broken 7 | 4: hit 4; broken 6 | 7: hit 1; broken 7 |
| S3 + L2, 5 Ice and 5 Lightning | 5 + 5: the Ice hit; broken 5 + 5 | 3 + 8, fills 3 + 16: the Lightning hit, one cast; broken 4 + 10 | 5 + 5: the Ice hit; broken 5 + 5 |
| S4, 3 Poison a pulse | 3: pulse 2; broken 3 | immune, fills nothing; broken 2 | immune, fills nothing; broken 2 |
| S5 minion, 4 Physical | 4 (3.33 after armour 2): hit 2; broken 4 (3.33) | 2: hit 8; broken 3 | 4: hit 1; broken 4 |
| R1, 3 Lightning | 3: hit 2; broken 3 | 5, fills 10: hit 2; broken 6 | 3: hit 1 (exactly the meter); broken 3 |
| L3's burst (6 Physical), L6's (6 Arcane) | Physical 6 (5 after armour), Arcane 6: hit 1; broken the same | Physical 3: hit 5, broken 5; Arcane 6: hit 3, broken 6 | Physical 6: hit 1, broken 6; Arcane 3: hit 1 (exactly the meter), broken 5 |
| An iron sword, 6 (a weapon hit, after armour) | 5: hit 1; broken 5 | 3: hit 5; broken 5 | 6: hit 1; broken 6 |

So S1, S2 and S3 break E1 and E3 on their first hit, and S2 breaks E2 on its first; E2 takes five hits of S1, four of S3, eight of a minion. S4 cannot break E2 or E3 (they are immune) but hurts them while they are broken: "the only way to bypass immunities" **[author, 2026-12-14]**. E1 has no resistances, so a break changes nothing on it but the effect.

**A cut makes a weakness.** A creature at 0 with a cut of 25 is below 0, so every hit of that element fills the meter double as well as landing a quarter more: cut-L on E1 turns R1's 3 into 4, filling 8. That is how the rule on weaknesses reads (2.13), and worth knowing when cuts are written: the first effect of a cut is a faster break.

**A ghost:** a Kind immune to Physical, held at 99, armour 0. An iron sword lands 6 about 1.6 times a second, a minion 4 once a second; every hit of 100 or less lands and fills 1 until the break; broken (49), a sword lands 4 and a minion 3.

| Health (meter) | Sword: break | Sword: kill | One minion: break, kill | Sword and minion: break, kill |
|---|---|---|---|---|
| 14 (4) | hit 4, 1.9 s | hit 7, 3.8 s | 4 s, 8 s | 1.3 s, 2.5 s |
| 20 (5) | hit 5, 2.5 s | hit 9, 5.0 s | 5 s, 12 s | 1.9 s, 3.8 s |
| 200 (50) | hit 50, 31 s | hit 158, 98 s (2 breaks) | never in its life (20 hits) | 19 s, 83 s |
| 300 (75) | hit 75, 46 s | hit 256, 159 s (3 breaks) | never | 34 s, 147 s |

(The last row was 244, 152 s and 139 s until B-210: it left out the pause after each break, `break_lockout`.) The sword's rate is vanilla's (Better Combat may change it), which changes nothing about a fill of 1 a hit at 99.

## 5.7 The random-loadout test, and its limits

**Over the slice,** in plain tests: at least 2,000 seeded staves (a frame or none, a wood or none, four faces of any spell and any glyph, an enchantment or none, any curios), each fought against stand-ins of E1 to E4 for 600 ticks, since minions live 400, with every trigger live, and again with minions that go from creature to creature and are killed, by a creature's bite and by their owner's own spells **[built, B-210]**, against an exact oracle written apart from the engine that recomputes every stat and hit by 2.3, 2.4 and 2.11 and keeps a break meter of its own. It fails on an exception, a number that is not finite, a mismatch with the oracle, or a limit below:

| Limit | Value | The slice's most | A runaway it catches |
|---|---|---|---|
| One hit | **45** | 38 | the doubling applied twice (15 × 4 = 60) |
| One paid cast on one target, its tick and the next, break effects apart | **75** | 60 | bolts counted twice (114) |
| The same with its break effects | **80** | 65 | the doubling applied twice (14 + 27 + 27, chains of 6 and 6, N1's 5: 85). A cut counted twice gives 79 and hides: the oracle catches that |
| The same over the cast's whole life, minions aside | **85** | 71 | a zone that never ends |
| One paid cast on all targets, its tick and the next, break effects apart | **180** | 168 | elements counted twice (276) |
| The same with its break effects | **215** | 198 | elements counted twice (306); an effect fired twice a creature can hide under it and is caught by the count below |
| Minion hits | one a 20 ticks, 20 a life, **220** a cast | 180 | a minion too many |
| A spell's most charges | 18, and at most twice its base | 16 | |
| Free actions from one cast, break effects apart (153 C) | **10** (free casts 6) | 8 | an effect on every hit of a long zone |
| Break effects | one for each player, creature and break | 1 | an effect firing twice |
| Drops by the root's budget, the tick's budget or the queue | 0 | 0 | |
| The queue empties | within 5 ticks | 2 | |
| One creature held by one group | half of the fight | 29% | a hold renewed past its clarity |
| The deepest weakness the data can reach, broken (2.13) | **−150** | −150 (E2's Lightning with cut-L) | a status or Type pushing further |

**A cast that kills its caster's own minions has lines of its own [built, B-210].** B-208 found the two ways minions passed the lines above and put them to him. **153 C:** break effects are counted on their own row alone, and every other free action from one cast is held to 10. **154 A:** "A kill is a kill. An enemy kill is an enemy kill. An ally kill is an ally kill." **[author, 2026-12-16]** So a trigger on a kill answers every kill, one's own minions included; a part that means one sort says so with `relation` (2.9); and spending one's own minions is allowed play, not a fault:

| One cast that kills its caster's own minions | Line | The most, with the minions S5's three charges make | How |
|---|---|---|---|
| On one target, break effects included; the same over its life | **300** | 280 | S2 + L3 on F1 through six wounded minions (S5 + L1, all three charges) at a broken E4, chilled and cut to Lightning: seven lines of 38, a chain of 8, N1's 6 |
| On all targets, break effects included | **1,050** | 1,011 | the same through six E3 in a row |
| Free actions, break effects apart | **24** | 18 | S2 + L3 on F2 through six minions with L3 on S5 and six E3 that die; with the break effects the tick's 24 are full and one is dropped |
| Free casts | **16** | 14 | the same with S5 + L1 and eight minions |

These are from the engine, set up by hand (`SliceFiguresTest`); on F1 the simulator (`own.js`) gives the same 280 and 1,011. B-208's worst, 181 on one target and 468 on all, were not the worst. The random staves reach 150, 184, 6 and 6. No line is held on what the budgets drop in such a fight: the engine's own limits stay, 48 effects a cast and 24 a player in a tick.

**The damage limits hold only in runs without a test status** (a test-only caster status of +50%, there so a multiplication that should be a sum shows plainly); the others hold in every run **[corrected after the sketch check (A2)]**.[^sketchcheck]

**Negative controls,** each of which must see its guard act: a fixture built to loop stops at the depth cap, and the test fails when the cap is off; a pair of hurt-triggered boons answering each other; a chain of minion deaths with `include_free` true, one deeper a death; N3 in the swarm, where the effect fires on the first creature only and the bursts' own breaks fire nothing; a break effect that kills its creature, giving one `kill`, one `died`, one `break_ended`; thirty creatures answering each other's deaths while a player's L3 chain runs, with no drop of the player's; two sources that hear each other, each in the other's chain once and never in its own; two results of one effect at the same element, both landing (P4's paths); two players hitting one target nine times each in a tick, eight landing for each (P7); a root cast every tick for a whole fight, holding 29% (P8).

**Over every real part,** once the pack has some: the same fights, run by `node tools/suite.js staves` over the pack's own data folder or any other (`--data`) **[built, B-208]**, with staves drawn from its frames, woods, gems, glyphs, enchantments and curios, against each creature its files describe and then a crowd of six with minions that move about and are killed. There the limits are numbers the author sets for the pack (`--damage`, `--cast`, `--charges`, `--held`, `--effects`, and `--spent` for a cast that kills its caster's own minions; until he does, about what the slice's fullest staff reaches), and nothing fails: it writes a list, worst first, of each staff past a limit on damage in ten seconds, damage in one cast, charges, time held or effects from one cast, with its parts named, for him to fix or let stand. It cannot see a dull staff, a heal that comes back through the game (2.9), or anything that depends on aim.

**What to see in the game** (the first playable staff's rows): S2 bare on E2: the first line lands 15 and breaks it (`/cantrip break` shows the meter full, then broken), the next lands 20; a sword on a 20-health stand-in immune to Physical: 1 a swing, broken on the fifth, then 4 a swing, dead on the ninth; S4's zone on a broken E2: 2 a pulse while broken, nothing after the window; a break effect on a creature low enough for it to matter: one death message and one `kill`; two players on one break: two effects, one each; a root, then 5 seconds in which a second does nothing, and the creature showing it.

# 6. What Cantrip asks of Heddle

Read against Heddle 0.10.0's pages and code **[built]**.[^heddle][^heddledocs] Gemini proposes the new ones as an additive Heddle 0.11.0, apart from the carving release. **[Gemini: parallel plan, P3 and A6]**[^parallel] **The rules (segments 1 and 2) ask nothing new of it:** their display goes through Heddle outcomes the pack names, and the game's half of the enemy model (the weapon hit, deaths, heals) is NeoForge's events in segment 3. **The rework of 2026-12-16 adds no ask:** curios need H-C5 and a glyph's description the describers, both built.

| # | Need | Why | In 0.10.0? | Needed by |
|---|---|---|---|---|
| H-C1 | **A free point as an anchor:** a position (and optional normal) in a dimension, not on a face, zone or entity | An effect at a bolt's impact in mid-air, a burst's centre, a beam's ends | **No.** `Anchor` has face, zone point and entity point; "a line or edge anchor may come later" (targets.md) | **Segment 3**, wanted; without it segment 3 plays vanilla particles sent by the server at the point |
| H-C2 | **An effect between two points:** the effect call gains an optional second anchor | The line spell's look; chains | **No.** `EffectCall(id, target, at, argb, scale)` (scenes.md) | **Segment 3**, wanted, same fallback (particles along the line). How Photon aims a beam is tried in B-145 first: "Yes we can test Photon'd tint and beam aiming." **[author, 2026-12-12]** |
| H-C3 | **An effect for a duration, with a handle to stop it,** following its anchor | A zone's look for its life; a channel; a status's look on a mob | **No** (an effect call has no duration) | **Segment 3** for zones, wanted; fallback: replay the effect at each pulse |
| H-C4 | **A colour passed to a Photon effect** | One delivery effect per piece, tinted by element, instead of an effect per spell and element (the art cost **[Gemini P8]**) | **No** ("Heddle passes no colour to a Photon effect yet") | **Segment 3**, wanted; tried in B-145 |
| H-C5 | **What a player wears:** a query for the stacks in armour slots and, through a hook loaded only with Curios, in Curios slots, **with a change event** | Curios (3.9); Knack's carrier order names worn equipment, and Qualia lists Curios slots for later, so a second mod needs it **[magic: M1]** | **No** | **Segment 4** |
| H-C6 | **Stints come first for a player's input** **[author, 2026-12-12]**: (a) **a claim on places for player input**: a mod running or offering a stint at a target (blocks, a zone's box, an entity) registers that the target takes the player's input, and any mod asks, on either side, "is the block or entity under this player's crosshair claimed for input?"; (b) **a band for spells below a stint's**: a channel's activity in band 10 to 19, beside a knack's mode and claiming only its own name and use, ending when outranked | (a) The staff's item use and the direct keys refuse a cast aimed at a stint's target (3.3), and Cantrip may not name Stint; (b) a stint's session begun while channelling ends the channel, never the other way. Gemini's critique had proposed the reverse, a band above stints (P5); the author turned it round | (a) **Partly:** the picker already consumes a press on a hovered pick volume that takes use (scenes.md); there is no query for a stint's blocks or zone that offer no such volume. (b) **No** (bands 0 to 29 list knacks at 10 to 19 and stints at 20 to 29, activities.md); a table row, no code | (a) **Segment 3**: without it segment 3's casts are refused only where a stint's volume takes use; (b) **Segment 4** (no channel in the slice). Both are rules every suite mod that takes player input follows |
| H-C7 | **Placing and replacing blocks as a player** with the touch guards | Block-changing spells (scope C) | **No** (breaking only, 0.7.0) | Later (segment 7) |
| — | `PlayerData`, the player clock, the arbiter, the HUD row, sync channels, rules (conditions, quantities, outcomes, named entity subjects), describers, entity anchors that follow, acting as a player to break | Everything in sections 2 to 4 | **Yes** | M2a uses the rules and nothing else; segment 3 the rest |
| — | Not asked: the hurt cooldown per source; a combat notice; nested stacks; rule watches | The first two are Cantrip's own until a second mod wants them (Effluvia's gas damage might); nested stacks are not wanted ("Gems can be stored in Cantrip's component for now." **[author, 2026-12-12]**); the preview is Cantrip's own request and answer | | |

So segment 3 can start on Heddle 0.10.0 with server-sent particles where H-C1 to H-C4 are missing, and switch to Heddle's effects when 0.11.0 lands, which changes no stored or sent form of Cantrip's. H-C6 (a) is the one segment 3 should not ship without: until it lands, a cast is kept off a stint's target only where the stint's scene offers a volume that takes use.

**Heddle 0.11.0 has landed** (merged on main as 9477d9ca, 2026-12-12; the table above is as read against 0.10.0). Its report names, for segment 3:
- `under(player, USE)` in the staff's use, which passes when a claim above band 10 holds the place;
- `atHit(player, hit, button)` for the direct keys. It is not a second three-argument `at(player, hit, button)`: a script could not tell it apart from `at(level, pos, button)`, the one `at` of that length (Heddle 0.11.0's `InputClaims`);
- `EffectCall.at(id, point)`, and `EffectRun.between` and `timed`;
- `HeddleApi.worn()` and `WornChangeEvent`;
- the channel claiming `Claims.USE`.

Cantrip's own api follows the same hint once it has a script binding (segment 3 at the earliest; 0.1.0 has none): no overloads of one length that a script may call.

# 7. The cut into segments

Re-cut on 2026-12-16 for the new staff. Each is a backlog item and a nested session on the model the plan session picks. Four are done: **M1**, what magic asked of Heddle (Heddle 0.11.0, B-152), **M2a**, the rules engine (Cantrip 0.1.0, B-154), **segment 1**, the staff's rules (Cantrip 0.2.0, B-208), and **segment 2**, the enemy rules (Cantrip 0.3.0, B-210).

| Segment | Builds | Waits for | What it lets him see | Proposed session |
|---|---|---|---|---|
| **1. The staff's rules** (Cantrip 0.2.0) | 2.14's P1 to P14: gem and glyph exchanged; frame, wood, enchantment files; curios joined through named effects; one rounding; the hit limit for each player; clarity; the chain | This page merged; 149 to 152 are answered | Nothing in the game. The session's report can show him one thing: a staff's sums, face by face, from a command | Opus, xhigh |
| **2. The enemy rules** (Cantrip 0.3.0) | 2.14's E1 to E14: Kind, Type, Species; the break meter; the enchantment's break effect; weapon hits; creatures that react | Segment 1, which holds the enchantment's file and changes the same two classes (`Battle`, `DataReader`), so the two are not built side by side | Nothing in the game | Opus, xhigh |
| **3. The first playable staff** (Cantrip 0.4.0) | 3.1 to 3.7, 3.10 and 3.11: the staff and cut gem items and their components; attuning, gems, glyphs, frame, wood and enchantment all set by commands; casting by right-click, four keys and the cycle; aiming; the slice's pieces with the bolt and zone entities; the game's half of hits, deaths, heals and weapon hits; statuses and the break shown on creatures; the HUD; the summon's behaviour. The pack's side: the items, the slice's data, a placeholder summon, E1 to E4 as creatures in four pens of the test world | Segment 2 | **This is the first staff in his hand.** He takes a ready staff from a command, casts four spells at four kinds of enemy, swaps a gem by command, takes a second staff with other glyphs, breaks an enemy with a spell and with a sword, roots one and sees it refuse the next root | Opus, xhigh |
| **4. Building a staff** (Cantrip 0.5.0) | The workstation and its screen (cutting a gem, setting gems, the glyph's list, the warnings, the preview), the codex, curios worn and named in tooltips, channelled spells; Cantrip requires LDLib2 from here | Segment 3's play stop; his answers to 149 to 151 (152 waits for segment 6) | **Building:** gems cut and swapped by hand, curios put on and their effects named, two staves compared. Frames, woods, glyphs and enchantments still come from commands | Opus, xhigh |
| **5. Enemies** | Behaviours named by Species (2.13), each its own small build; the first real enemies with their Kinds, Types and Species, their health set against full staves (5.5); Jade lines | Segment 4; the four Kinds' immunity profiles from him | A hard fight that gets easy with the right staff | Opus, high |
| **6. Making it in survival** | Gem veins; cuts found in dungeons, once for each player; carving the frame from a log and tracing the glyph (7.3); the enchantment, however he settles it; EMI pages | Segment 5; Stint's segment 16; his designs for how glyphs and enchantments are got | The whole way from a raw gem and a log to a staff | Sonnet, xhigh, beside Stint's own segment 16 |
| **7. The roster** | The pack's real parts, **authored from the ground up with the author; none of the slice's parts or numbers carry over by default** **[author, 2026-12-16: "We will author final versions of each component from the ground up later, everything now is just placeholder for testing."]**, to a first worth-playing size; the random-loadout test over them (5.7); words from Gemini's writer; art from the author | Segment 6 | Play, with friends | Sonnet, high, with Gemini's writer for the words |

**Why two unseen segments come first.** The first playable staff could be built straight after segment 1, with enemies that do not break. It would be in his hand one segment sooner, but half of what the new staff is would be missing from it: the enchantment would do nothing, every enemy would answer alike, and the pens, the HUD's reading of a target and the saved form of statuses would be built twice. The enemy rules are pure logic with their tests beside them, the quicker kind of work. If he would rather hold a staff sooner, segments 2 and 3 can change places with no other change to this page **[default]**.

**Tests.** Segments 1 and 2: a plain test for each rule, the random-loadout test and its controls (5.7), and a bare server that loads Cantrip with the slice. Segment 3: rows on a headless server with a stand-in player: each slice spell cast by command and by the core's own path, its hits and resistances against each pen; a sword hit right after a spell hit (2.12); a zone's cadence; budgets under L3 in the swarm's pen after a burst has hurt it; a root and its clarity; a break by spell and by sword; zero charges; a gem taken out and the same spell set again with its charges still spent. Segment 4: the screen's numbers against the engine's; a curio put on and taken off; a channel interrupted by a stint and the other way.

**Only a real client shows:** casting's feel on a real connection, aim and its assist, the keys and the cycle, the HUD, effects under shaders, an off-hand shield with the staff, and the screens.

**Play stops and their questions.** Segment 3: **"Does casting four spells feel quick in real time, and does a glyph change how a spell is played?"** Segment 4: **"Do two staves play differently against the same enemies, and can a broken combination be found?"** Segment 5: **"Does rebuilding a staff turn a hard fight easy, and an easy one hard?"** Segment 6: **"From a raw gem and a log to a staff in hand, in survival."** **[magic: segments, reworded for the new parts]** How each is handed to him follows [the testing loop](/playbooks/testing-loop.md).

**The old names,** where other pages still use them: M2a+ was segment 2, M2b segment 3, M3 segment 4, M4 segment 5, M5 segment 6, M6 segment 7. Segment 1 is new.

## 7.3 What Cantrip supplies to carving and tracing

`stint:carve` and `stint:trace` are general step types on Stint's shelf, built in Stint 0.7.0 (its segment 15) **[built]**; Cantrip's stave data is Stint's segment 16. **[stint]**[^stint] Cantrip supplies data and outcomes only, and Stint never names Cantrip:

- **Frames** (2.5): the stave pattern, the mask of cells to keep in the format `stint:carve` defines, named by ID.
- **Glyphs** (2.6): the symbol's paths, in the format `stint:trace` defines, named by ID.
- **Heddle outcomes Cantrip registers,** which a stint's yield or a command runs:

| Outcome | What it does |
|---|---|
| `cantrip:make_staff` | Gives the yield item a `cantrip:staff` component with the frame and the wood |
| `cantrip:carve_glyph` | Puts a glyph on a named face of the staff the stint worked on; refused on a face that has one |
| `cantrip:enchant_staff` | Sets the staff's enchantment; refused on a staff that has one (152 B), but for the operator's command |
| `cantrip:cut_gem` | Makes a raw gem a cut one of a named spell its type allows |
| `cantrip:learn_spell` | Adds a cut to those the player knows (segment 6's dungeons) |

- **The sequences** that chain carving and tracing into a staff are the pack's Stint files, written in segment 16.
- **Two things segment 16 must settle with Stint,** found by this rework and neither built:
  1. **Which wood it was.** `cantrip:make_staff` needs the log the workpiece was carved from, to find its wood file. Either the sequence names the wood (one sequence for each wood, no change to Stint), or the workpiece says which log it was.
  2. **Showing what a glyph works with before it is traced** (148 A). The station where glyphs are traced is Stint's and names no Cantrip; it has to show the description of the thing about to be traced, which Cantrip gives through Heddle's describers (3.8).
- Carving is built on a placed workpiece first and on the felled log once woodcutting exists ("Yes" to C22 **[author, 2026-12-11]**); the chip is a cube of 1, 2x2x2 or 3x3x3 cells, set with sneak and scroll on the carving tool, which is Stint's, and a held button drags it along the wood (C21 **[author, 2026-12-11]**, amended after the second drawing trial **[author, 2026-12-13]**). The player can ruin the staff with no warning: any staff cell chipped away ruins it and fails the stint (94 A **[author, 2026-12-13]**), and the ruined workpiece drops a broken staff ("It can drop a broken version of the item type "broken staff" that can either be turned into 4 sticks or used as kindling.", 95). Cantrip registers the broken staff (101 A), with a furnace fuel value and a recipe to four sticks (102 A), and a failed carving gives it through the sequence's `remains` **[built: Stint 0.7.0]**. Glyphs are traced at a station of their own, not at Cantrip's workstation (99 B): the staff turned in quarter turns so each of its six sides faces the player, the view zoomed (97 A, 98 A), which the third drawing trial showed working ("Zoom and rotate feels good. We will restrict this function to a station" **[author, 2026-12-14]**); the staff reaches it as an item.
- **Four faces, six sides:** the glyphs go on the four sides along the staff's length, and its two ends hold none **[default]**.

# 8. The author's choices

**The author's answers of 2026-12-12** (to the plan session's consolidated list; word for word in `reference/research/2026-12-12-author-answers.md`; worked into the body by B-154): an area spell hits every living thing but the caster, with Keeper Wisps and the pack's NPCs spared from the start; the seven elements other than Physical ignore armour; a gem that adds a damage type makes a full hit per type; a sword hit right after a spell hit lands in full; charges at death: "A. They are stored on the staff."; a gem's design is one file per spell-and-gem pair; half a second of recovery after a cast, and out of combat is five seconds after the last fight; "A weakness or resistance is percentage based. It can go over 100% (doubling). Poison for us should poison everything unless their kind opts out."; the staff's right-click casts the selected spell, direct keys optional; kill credit to the killer plus assists within 3 seconds; the HUD beside the hotbar; hitting with the staff: "B is fine. We may add melee staff function later, we'll see. Could be fun to have like, a melee focused build that does spell effects on hit." (a wand stab through Better Combat); summons vanish when their owner dies or logs out; a channelled spell is not extended by a later press and ends if that press starts a stint; charges are kept as charges spent, so a trinket swap makes none (B-154's new choice). **Asked back, then answered the same day:** one ward stops one whole spell hit (after "Wait, remind me what wards are meant to accomplish?"); statuses stack in four modes, refresh, extend, stack and replace (after "What are all the modes?"); and **a resistance above 100% heals the creature** (his choice of the plan session's follow-up, against its recommendation of plain immunity). On what that opens, the same day: "A player can't pass 100% resistance. Yeah that could be problematic for balance otherwise. And yes, the expected healing formula is right." So a player's resistance is capped at 100, and a creature above 100 is healed by the same formula carried through (150% heals half the hit). **Read by the plan session:** his words on weakness as no floor at -100. **The table of creature kinds:** "I'd like to start sessions to ideate this precisely. Start a fable xhigh session and a gemini neon xhigh session. Their goal is 3 separate tables each, with distinct direction and balance reasoning. They can, but don't have to, have overlapping terms. Get creative. Account for the game design decisions that other system have had to make for this style of complex modularity." (B-159, brief `prototypes/magic/creature-kinds-brief.md`).

**Choices 1 to 25 are answered.** 22 to 25 are his questions 149 to 152, answered on 2026-12-16 "149. A 150. A 151. B 152. B": gems swapped at the workstation only, with the spellbook for reading; a better gem makes a better spell in the one way its file names; "allies" leaves the player out; an enchantment is for good. The options and recommendations are kept as they were put, so 3, 7, 17 and 19 speak of gems, trinkets and frames as they were before 2026-12-15: read "glyph" for the gem that modifies a spell in 3 and 7. 19 is superseded.

**The author's answers on healing's details (2026-12-12, the fourth round; `reference/research/2026-12-12-author-answers.md`, questions 67 and 68):** rounding: first "Always round down small heals and damage.", then, once he had seen what that changes, withdrawn the same night: "Hey, actually, how does rift wizard handle rounding small values? I'd like to mimic that choice, because I'm sure there's a good reason. Apply their logic to damage stats as well." The reference game rounds up after resistance and rounds whole-number stats up, so 2.4 and 2.3 stand as first written, and a heal past 100% rounds toward zero by the same formula; and where a player's cap applies: only the total is capped, so gear at 125 with a -25 status leaves the player at 100. A player's summon is held at 100 like its owner (the session's choice on his earlier answer, his to reverse).

1. **Who an area spell hits, beyond "machines and pets".** The author's words settle the caster's own things: hit. Open: (a) every living thing but the caster, other players by the server's PvP switch, and a pack tag `cantrip:spared` the pack fills (Keeper Wisps, NPCs, frames and stands) when play shows a need; (b) (a), and FTB Teams teammates are never hit (an optional hook); (c) (a), with Keeper Wisps and the pack's NPCs in `cantrip:spared` from the start. **Recommended: (c)**: a wisp's scattered items and a dead merchant are losses the author's "consequences" did not name, and teammates then follow the PvP switch as swords do. **Answered by the author (2026-12-12):** (c): Keeper Wisps and the pack's NPCs are spared.
2. **Armour, and the game's own elemental rules.** (a) The seven elements other than Physical ignore armour and the shield and answer only to Cantrip's resistances; Physical is reduced by both; no Cantrip type joins the game's fire, freezing or lightning tags (2.1); (b) every element is reduced by armour; (c) (a), but Fire, Ice and Lightning also join the game's tags, so vanilla fire immunity and the freezing multiplier apply on top. **Recommended: (a)**: one authority for elements, and armour stays meaningful against Physical. Each is a tag the pack can change. **Answered by the author (2026-12-12):** (a). The shipped tags as written.
3. **A gem that adds a damage type.** (a) The spell deals its damage once per type, so the added type is a second full hit, and the design takes some damage back (the slice's G2: −2, roughly double); (b) the damage splits evenly between the types; (c) the added type converts the hit. **Recommended: (a)**, the reference game's reading as far as it was read, with each design setting its own cost; (b) is safer for numbers. **Answered by the author (2026-12-12):** (a), a full hit per type.
4. **Spells and other hits' hurt cooldown.** Spell hits ignore the window either way. (a) A spell hit opens no window and ends a running one, so a sword right after a spell lands in full; (b) a spell hit leaves any running window exactly as it was, which needs an access transformer on the game's `lastHurt`. **Recommended: (a)** for segment 3: no access transformer, and Better Combat's swings are slower than the window anyway; (b) if play shows melee plus spells too strong. **Answered by the author (2026-12-12):** (a): a sword after a spell lands in full.
5. **Wards.** (a) A ward stops one whole Cantrip hit, any size (the reference game's shields); (b) a pool of points that absorbs damage; (c) (a), also stopping other hits. **Recommended: (a)**: readable, and pulses come at a fixed rate, so a zone spends wards at a known pace. **Answered by the author (2026-12-12):** (a), and only spell hits: one ward stops one whole Cantrip hit, never a sword, an arrow or a fall.
6. **Charges at death.** Per profile: (a) kept; (b) refilled; (c) emptied. **Recommended: (a) for both profiles**, so dying is neither a recharge trick nor a lockout on the way back to the wisps. **Answered by the author (2026-12-12):** (a), and the charges are stored on the staff, not the player (2.7, 3.1, 3.10): a staff handed to another player carries its charges spent; the tempo (recovery, combat) stays the player's.
7. **Where a gem's design lives.** (a) One file per pair, naming spell and gem (2.6); (b) inside the spell's file, a list per gem; (c) inside the gem's file, a list per spell. **Recommended: (a)**: a design is added "over time" without editing either file, and a pack can override one pair. **Answered by the author (2026-12-12):** (a), one file per pair.
8. **Tempo and combat.** (a) A recovery of 10 ticks after any paid cast, and "out of combat" as 2.7 defines it, five seconds after the last fight; (b) no recovery (the four keys could fire four spells in one tick), and the same combat rule; (c) other numbers. **Recommended: (a)**, the numbers to tune at segment 3's play stop. **Answered by the author (2026-12-12):** (a): half a second (10 ticks) of recovery; out of combat 5 s after the last fight.
9. **Weakness and Poison.** (a) Resistances clamped to [−100, 100], so a weakness at most doubles; Poison's default resistance 0 for every creature; (b) the clamp, and Poison immune unless a kind opts in (the reference game's rule); (c) no lower clamp. **Recommended: (a)**: the pack's world is full of vanilla and modded mobs with no kind, and an opt-in Poison would leave it useless against most of them until every kind is written. **Answered by the author (2026-12-12):** percentages with no lower clamp, so a weakness can pass 100% (a resistance of −100 doubles, −200 triples); a resistance above 100% heals (2.4 step 4, second round of answers); Poison hurts everything unless a creature kind opts out (2.1). The clamp's two ends are settings, open by default; a player's resistance is held at 100 (the author, 2026-12-12: a player can't pass 100%), only the total capped (his answer B to question 68 in `reference/research/2026-12-12-author-answers.md`), and so is a player's summon's (built on the recommendation); a creature above 100 heals by the same formula carried through (150% heals half the hit), confirmed by the author the same day. Hits and whole stats (a heal spell's amount among them) round up, the reference game's rule (his choice, the same day); a heal from resistance past 100% rounds toward zero, so a 3-damage hit at 150% heals 1 (the pack's own).
10. **How statuses stack.** (a) Four modes: refresh, extend, stack, replace (2.10); (b) the reference game's five, with "transform". **Recommended: (a)**. **Answered by the author (2026-12-12):** (a), four modes, no transform.
11. **The staff's right-click.** (a) Item use casts the selected slot (a click that casts cannot raise an off-hand shield; a refused cast passes to the off hand), and the four direct keys are unbound until the player binds them, the cycle key bound; (b) item use casts only when the off hand is empty or holds nothing usable, keys otherwise; (c) keys only. **Recommended: (a)**, with sensible default bindings chosen at segment 3's play stop. **Answered by the author (2026-12-12):** (a): right-click casts the selected spell; the direct keys are optional.
12. **Kill credit in co-op.** (a) The killing hit's caster, plus an assist for anyone whose spell touched the victim in the last 3 s, which triggers ignore unless they ask; (b) the killing hit only. **Recommended: (a)**. **Answered by the author (2026-12-12):** (a), the killer plus assists within 3 s.
13. **The HUD's place.** (a) Cantrip's own layer beside the hotbar, with only a channel's bar on Heddle's row above the crosshair; (b) all of it on Heddle's row. **Recommended: (a)**. **Answered by the author (2026-12-12):** (a), beside the hotbar.
14. **A bash with the staff.** (a) No attack damage, so Better Combat leaves the staff alone and the attack button mines and punches; (b) attack damage and Better Combat's `wand` stab; (c) a preset of the pack's own. **Recommended: (a)** until the author wants the staff as a weapon. **Answered by the author (2026-12-12):** (b) is fine; a melee staff (a build that lays spell effects on hit) may come later.
15. **The spells' arbiter band: decided by the author on 2026-12-12,** the other way from this page's first draft: stints take priority over spells for a player's input (3.3, H-C6). Left in the list so the numbers below keep their place.
16. **Summons when their owner leaves.** (a) They vanish when the owner dies or logs out; (b) they stay until their life ends. **Recommended: (a)**. **Answered by the author (2026-12-12):** (a): summons vanish when the owner dies or logs out.
17. **Charges when the maximum changes** (added after the sketch check, finding B2[^sketchcheck]). (a) **Charges kept as charges spent:** current = the maximum less what was spent, never below 0; a raised maximum adds, a lowered one keeps the debt, so taking off a trinket that raises the maximum and putting it back makes nothing; a recharge pays the debt first. (b) The reference game's rule (2.3): current charges move with the maximum, floored at 0; then at 0 charges a swap of such a trinket gives charges every time (T3 gives two), and a caster status that raises the maximum, ended and begun again, does the same. **Recommended: (a)**, built as the default in Cantrip 0.1.0 (B-154); (b) is a few lines in the charge book, and changes the caster's saved form segment 3 writes. **Answered by the author (2026-12-12):** (a) stands.

**From B-188** (the author's enemy system, 2026-12-14). Asked through the plan session, which numbered them for him (8.19 as 126, 8.20 as 127, 8.21 as 128, and a fourth, 129, on whether break effects may chain, 2.13); all are answered.

18. **The hit that breaks a creature: at which values is it dealt?** His rule of order judges the meter before the hit's damage is dealt; it does not say at which values the hit itself lands. (a) **At the broken values:** the hit is worked out again once the creature is broken, so a hit on a weakness of −50 that breaks lands at −100 (a 10 lands 20, not 15), and a hit at 50 that breaks lands at 25 (a 10 lands 8, not 5); costs one more pass of step 4 and step 5's sum in the engine. (b) **At the values it was judged at:** the break begins with the next hit; the breaking hit lands as it would have; the break step only fills and judges. **Recommended: (a)**: his reason for judging first was that the break should come before the damage ("the calculation would deal damage after calculating whether the break meter was filled"), which reads most naturally as the hit landing on a broken creature; and the perfect damage type then kills "quickly anyways" as he wrote. (b) is a line simpler and keeps the breaking hit's numbers what the player expected before it landed. **Answered by the author (2026-12-14), through the plan session: (b).** "The hit that fills the meter does not deal damage at the broken value." So the meter is judged first, the creature is broken and the break effect may fire on that hit, and the hit's own damage is dealt at the unbroken values; the effect's own hits, landing after the break, are dealt at the broken values (2.4 step 6b, 2.13). The page's first draft of B-188 built (a).
19. **Which part of a staff carries its break effect?** (a) **The frame** (from the stave pattern, 2.5): a frame of the Summoning pattern spawns an ally, one of Sorcery a burst; carving decides it. (b) **The inscription:** the theme decides it (a fire inscription's effect burns). (c) **A slot of its own** on the staff, set at the workstation from effects the player has found. **Recommended: (a)**: every staff has a frame once carving exists, his examples (damage, a status, an ally) match the four playstyles the frames stand for, and it needs no new slot or screen. (c) is the most player choice and the most to build (a slot, a source of effects, segment 4's screen). **Answered by the author (2026-12-14), through the plan session, as his question 126 (put again with a fourth option, the enchanting capstone):** "126 - A feels like the best recipient for the break effect". **Superseded by him on 2026-12-15:** "Enchantment - Grants the break effect". The enchantment carries it, whatever the frame (2.13).
20. **Which of a player's hits fire their staff's break effect?** He wrote "when you hit a broken enemy with any damaging spell on your staff". (a) **Every hit of a spell on the attuned staff,** paid or free, its zones' and statuses' pulses and its minions' attacks included; never a trinket's or a creature's triggered hit (they name no staff spell), and never what a break effect caused. (b) **Only a cast's own hits,** paid or free: not a pulse and not a minion's attack. (c) **Paid casts only.** **Recommended: (a)**: zones and summons are damaging spells on the staff, and under (b) a staff whose damaging spells are all zones or summons never fires its effect (a Summoning frame's "spawn an ally" would never fire for a summoner, the analyst of B-188 found); once per player per break bounds all three. (b) keeps the effect a thing the player's own cast does, at that cost. (The first draft recommended (b), lettered (a) then.) **Answered by the author (2026-12-14), through the plan session, as his question 127:** "127 - A". Every hit of a spell on the attuned staff qualifies, pulses and minions included (2.13).
21. **A pause after each break, before the meter fills again?** (Before the first boss, segment 5.) His 122 C has the same meter fill again as soon as the window ends; against a large creature that keeps it broken much of a long fight: 71% of two minutes for one player with a weakness build, 91% for four (2.13). (a) **No pause** (`break_lockout` 0): 122 C as he chose it; bosses are broken often, more so in co-op. (b) **A pause of 5 seconds** (`break_lockout` 100): a boss is broken at most about half the time, even with four players. (c) **A pause per Species:** bosses set it, everything else stays at 0. **Recommended: (c)**: small creatures die inside their first window anyway, so the pause only matters for large ones, and a Species is where the pack already sets a large creature's share and window. Each is a setting; none changes the engine beyond `break_lockout`, which is built at 0 either way. **Answered by the author (2026-12-14), through the plan session, as his question 128 (put with the options in another order: A each boss its own pause, B one pause for every creature, C none):** "128 - B but with the capacity to specify per species if we opt for that". So one pack-wide pause, `break_lockout`, which a Species may override; this page's default is 100 ticks (2.13).

**From B-203** (the author's staff of 2026-12-15 and 16). Four questions, numbered in his list; each changes what is built. None is answered. Segments 1 to 3 can start without them (7).

22. **Question 149. Where are gems swapped, and is there still a spellbook?** On 2026-12-08 he wrote "The spells can be swapped at an appropriate workstation with the spellbook only." Then the spell was a page in a book; now it is a gem in the hand, and the book opens nothing a gem does not. (a) **At the workstation only, and the spellbook is a reading book:** it lists the cuts a player knows and what each glyph does with them, and is needed for nothing. (b) **At the workstation only, with the spellbook in its slot,** as he wrote. (c) **Anywhere out of a fight,** gems carried in the bag; the workstation is for cutting and for carving's list. **Recommended: (a)**: it keeps four spells a choice made before leaving home, which the rest of the staff (attuned at the workstation, charges kept on it) is built round, and drops only an item with no work left. (c) makes a bag of gems worth more than four faces.
23. **Question 150. Does a better gem make a better spell?** Gems will have grades from how they are mined and cut. As written, a grade does nothing unless a pair reads it, which the old design did because the gem was the modifier. (a) **Yes, in one way each spell names:** its file says what a better gem improves (a little more damage, a charge, a longer zone), a few points at the best grade. (b) **Yes, always charges:** the best grade gives one or two more, the same for every spell. (c) **No:** a sapphire is a sapphire. **Recommended: (a)**: it gives careful mining and cutting a reward he chooses spell by spell. It costs one optional key in a spell's file. The frame and the glyphs are then plain: carved or not, with nothing for a fine carving **[default]**.
24. **Question 151. When a part says "your allies", who is that?** Wards, heals and buffs that reach allies, and triggers that wait for an ally's, all turn on it. (a) **You, your summons and tamed animals, and every other player with theirs.** (b) **The same without you:** such a part does nothing for a player alone. (c) **The same as (a), but only players on your FTB team.** **Recommended: (a)**: the same staff works alone and in company, and a part that should leave its caster out can say so. Written in 2.13 as (a) until he answers.
25. **Question 152. Can a staff's enchantment be replaced?** The frame, the wood and the glyphs are for good; gems and curios are not. (a) **Yes: a new one takes the old one's place, and the old one is lost.** (b) **No: for good, like a glyph.** (c) **Yes, and the old one can be taken off and kept.** **Recommended: (a)**: the break effect is the one part that has nothing to do with the four spells, so it is what a player would want to try again without carving a new staff. How enchanting works stays his, for later.

**Told to him, not asked** (each a default on this page, his to overrule): while a target is held, another hold of the same kind does nothing; clarity is five seconds for roots and for silences, on bosses and players too, and a Species may set its own; a break does not clear it; a cut gem cannot be cut again; a spell belongs to one gem type; the same glyph may go on several faces; a log with no wood file makes a staff with no wood bonus; the same curio worn twice counts once; curios count whether or not the staff is in hand; effects that aim themselves pass over animals at peace; minions' attacks set off no curio, glyph or creature's reaction unless that part says so; a source never fires again within its own chain (his words of 2026-12-16, 2.9); the station counts the cuts a player has not learned without naming them.

**Put to him first and answered (2026-12-16):** on the held target "The root problem is acceptable", on five seconds of clarity "That's fine", on cutting at the workstation "Yes", and on chains the rule now in 2.9. As they were put: the rule on a held target (it completes his clarity, and means a friend's short root can block your long one); cutting at the workstation, where he had taken a crafting recipe for the start (choice 10 (a)), because a recipe cannot know which cuts a player has learned; and no reward for a finely carved frame or glyph, only for a gem (question 150).

**Smaller still:** a player's minions have a hit limit of their own, apart from the player's spells; calling a one-of-a-kind summon again replaces the one standing; a heal on something at full health sets nothing off; only curio slots count, not armour; a small mark on the HUD shows when an effect was dropped; glyphs go on the staff's four long sides, not its ends.

# 9. Risks, open questions, and what was not read

**Risks**

- **Doubled weaknesses with no lower clamp** (B-188): a broken creature with a weakness of −150 takes four times a hit (−300), one of −200 five times, and a weakness status counts double on it. Section 5.7's limits bound the slice; the data check reports a roster's deepest weakness before play (2.13).
- **Break effects** (B-188): one level, never a chain (nothing an effect causes fires an effect, 2.13), once per player per break; but they fire on nearly every small creature a spell touches at the default share, so a real enchantment's effect is costed against 5.7's limits knowing it lands at broken values, and one that wards, heals or summons wants a cooldown (2.13).
- **A large creature is broken much of a long fight** under "the same meter again" (71% alone, 91% with four players, against a weakness build, 2.13); `break_lockout` bounds it, 100 ticks by default, a Species able to override it (choice 8.21, answered).
- **Creatures as bearers** multiply trigger work in a crowd: the near index and `creature_tick_budget` bound it, and their actions never spend a player's budgets (2.9, 2.13); a server with large mob farms is where it will show first.
- **A Physical of 99 with rounding up** makes every weapon hit fill 1 until the creature breaks, whatever the weapon: against a large creature that is many swings (5.6). The author's rule guarantees a break, not a quick one.

- **Curios are the part that grows with the number worn** (B-203): the slice's seven add 45% to a full staff (5.5), with every writing rule kept. There is no cap, by his choice, so the number of curios he writes, and how many slots the pack gives, is the cap.
- **A full staff is far past a bare one** (B-203): two and a half to nearly four times the damage (5.5). Enemies are balanced against full staves, so a new player's first fights need enemies of their own.
- **Pairs are the work** (B-203): every spell and glyph designed freely means their product in files, and a glyph that suits few cuts is a permanent mistake for whoever carves it. The station's list (3.8) tells the player; a count of pairs per glyph, in the loader's report, tells the writer.
- **A result that acts through the game** (a regeneration effect) comes back as a fresh event and can feed its own source for ever at the source's cooldown (2.9). No check in the engine or the random-loadout test sees it; writing rule 3 does.
- **The numbers are guesses until played.** The sums of section 5 bound the slice on paper; feel, aim and the tempo of real-time casting are segment 3's play stop.
- **The second hit of a two-type spell** (choice 8.3) is where a roster can run away: every glyph that adds a type should be costed in its design; the random-loadout test's limits on a cast are what show it (5.7).
- **Server load in big fights.** Every hit is a server raycast or box query; a swarm under a zone of a friend's is several hits a tick. The per-target and per-player caps bound it; the pulses keep zones off every tick; no Cantrip work runs on blocks each tick.
- **Qualia writes.** A status writes its quale at start, change and end only (2.10); a creature's resistance quale once at join. Fifteen mobs in a frost burst are fifteen writes and fifteen reconciles; more frequent display would need Qualia to change, not Cantrip.
- **LDLib2 as a required dependency** ties Cantrip's screens to LDLib2's api across its updates (it is at 2.2.49 here), and makes Cantrip the first suite mod that cannot load on a bare Heddle. Kept to segment 4 so the engine and the core do not carry it.
- **Other mods' hits after a spell** (choice 8.4 (a)): a mod with rapid ticking damage gets one full tick after each spell hit. Small, and visible in a test row.
- **A stint's target that claims no input** would still let a staff's right-click cast at it: the claim exists since Heddle 0.11.0 (section 6), and segment 3 checks that each kind of stint makes one.
- **Gemini's portable workstation** (a workstation carried in a backpack to every boss door) is part of question 149: a workstation in the bag is "anywhere out of a fight" by another name. **[Gemini P8]**

**Open questions**

- The four Kinds' immunity profiles (construct, living, undead, elemental): the author said each has its own and has not given them; the slice's placeholders stand in (5.4). Data, segment 5.
- How a weapon's typed damage and effect are named, once smithing, enchanting and engraving are designed: the weapon path takes an element (later a list) and an effect source (2.12, point 7), but where that data lives, and whether a two-element weapon hit makes two judged hits as a two-element spell does, waits for those systems.
- Which damage types the pack puts in `cantrip:not_weapon_hits` (reflected damage, and anything else a player causes that is not a swing or a shot): their IDs are not confirmed here; segment 3 reads them from the game's files.
- Whether the break should show to the player who is not looking at the creature (a sound, a flash): the display is the pack's outcomes (2.13), so this is the pack's and segment 3's play stop, not the engine's.

- Whether the game's item use, held and released, feels right for a channel on a real connection (segment 4).
- Whether Cantrip's lines and bursts on the server agree with what the player sees at a high ping; the aim assist is the first lever.
- Whether an access transformer is allowed by the suite's build check, should choice 8.4 (b) be taken; not read.
- Whether Apothic Attributes' protection formula (2.5% a point, capped at 85%) should touch spells at all on players once enchanting is gone; it applies today to anything not marked `bypasses_enchantments` **[read]**.
- How `neoforge:no_flinch` is used (not read), and whether other installed mods add to `bypasses_cooldown` (only source clones were looked at) **[read: "Not confirmed"]**.
- Which bus Curios posts its change event on (not read); H-C5's builder reads it.
- The exact data formats `stint:carve` and `stint:trace` will define for a pattern and a path (Stint's segment 15); 7.3 names them by reference.

**What was not read for this page:** the sources of the reference game's predecessor, also installed, and most of the reference game's content files (B-140 read only its base classes) **[RW]**; Photon's beam classes (B-145 tries them); Easy NPC's invulnerability rules (choice 8.1); FTB Teams' api (an optional hook, segment 4); EntityJS's summon-relevant api beyond the proposal's notes; the gameplan page itself (its rules are cited as the proposal quotes them).

[^magic]: [The magic proposal](/proposals/suite-magic.md): "What the author has said" (the design and three rounds of answers), the pieces table, "Where it sits, and segments", "Decided early", "Risks", "After Gemini's critique".
[^critique]: `reference/research/2026-12-10-magic-system-gemini-critique.md`: P1 (statuses on Qualia), P2 (resistances and Apothic), P3 (the hurt cooldown, knockback, depth across ticks), P4 (the segments), P5 (Heddle's additions, the band), P6 (summons, HUD, zones), P7 (Better Combat, item use, aim), P8 (co-op, art); A1 to A5.
[^parallel]: `reference/research/2026-12-12-suite-parallel-plan-gemini.md`: P3 (Heddle 0.11.0 apart from the carving release; M2a needs no new Heddle), A1 (the Cantrip row), A6.
[^rw]: `reference/research/2026-12-11-rift-wizard-mechanics.md`, sections 3.1 (damage), 3.2 (tags), 3.3 (spells and upgrades), 3.4 (equipment, triggers, chain bounds), 3.5 (creatures), 3.6 (area shapes, summons, stacking), 4 (what translates poorly).
[^damage]: `reference/research/2026-12-12-cantrip-damage-path.md`, sections 2 (the hurt cooldown, knockback, the order of `hurt` and `actuallyHurt`), 3 (NeoForge's damage events), 4 (damage types as data), 5 (Apothic Attributes), 6 (Better Combat), 7 (Curios).
[^numbers]: `reference/research/2026-12-12-cantrip-numbers-check.md`, the analyst's check of section 5.
[^heddle]: [Heddle's contract](/apis/suite-heddle.md), "As built in 0.7.0" (`PlayerData`, the arbiter, the HUD row), "As built in 0.9.0" (kinds of target, describers), "As built in 0.10.0" (scenes, the effect slot).
[^heddledocs]: `suite/heddle/docs/`: `scenes.md` ("Effects": `EffectCall(id, target, at, argb, scale)`; "Heddle passes no colour to a Photon effect yet"), `targets.md` ("Anchors": face, zone, entity; "a line or edge anchor may come later"), `activities.md` ("Priority bands"), `player-data.md`, `client.md` ("Pieces on the HUD"), `describers.md`.
[^stint]: [Stint's contract](/apis/suite-stint.md), "Carving and tracing" (`stint:carve`, `stint:trace`), segments 13 to 16, and the author's answers to C21 and C22 (2026-12-11).
[^qualia]: [Qualia's contract](/apis/suite-qualia.md), "Into Heddle" (the outcomes `qualia:set_quale` with `add` and `remove` on labels) and "Entities as carriers".
[^knack]: [Knack's contract](/apis/suite-knack.md), "What scripts and data can ask" (no other mod names Knack) and "Activation" (the hand order).
[^suitejs]: `tools/suite.js`, `SUITE_MODS` and the dependency check (`mods.toml requires ..., which is not one of its declared dependencies`), read 2026-12-12; B-144 changes it.
[^wisps]: [Keeper Wisps](/mods/keeper_wisps.md), "Wisp behaviour".
[^log]: [The log](/log.md), the entry of 2026-12-12 "the author: a stint takes priority over a spell for a player's input" (commit `2aeb7694` on `main`), relayed to this session by the plan session the same day.
[^answers]: `reference/research/2026-12-12-author-answers.md`, "Cantrip's enemies: the system he settled (2026-12-14)" and "Questions 120 to 125, as put to him, and his answers (2026-12-14)"; and for the staff, "The staff's parts rearranged, and questions 134 to 138 (2026-12-15)", "The ten builds, and questions 145 to 148 (2026-12-15)" and "The parts recombined, and 145 and 147 put again (2026-12-16)".
[^alchemy]: `prototypes/magic/enemy-design-gemini.md`, "Proposal 1: State Alchemy": its reactions (a coat flipped by a counter element into a short weakness) and its table "What it asks of the engine".
[^workshop]: `prototypes/magic/alchemy-guard-gemini.md`, "1. The joint", "2. The map of forks" (F1 to F6) and paths 1 to 4; its note on what Qualia's looks reach.
[^fable]: `prototypes/magic/enemy-design-fable.md`, its three proposals, Guard among them.
[^slicesim]: `prototypes/magic/slice-sim/` (B-203): `slice.js` and its three searches, with `output.txt`. A stand-in for the engine written from this page, not the engine.
[^sketchcheck]: `reference/research/2026-12-12-cantrip-01-sketch-check.md`, an analyst's check of Cantrip 0.1.0's signatures sketch (B-154): section G (what the contract should take back) and findings A2 (the ceilings under the test status), B1 (pulses past every guard), B2 (charges from nothing), B5 (a root's life), B6 (a bounce through the game), E6 (knockback's floor).
