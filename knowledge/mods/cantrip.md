---
type: Mod
title: Cantrip
description: The pack's own magic mod, built to 0.4.0, the first playable staff: a staff and cut gems the pack registers, spells cast by a click, four keys or the wheel, the engine over real levels (bolts, lines, bursts, zones, summons, blinks), creatures that keep what magic did to them, and the test world's pens and ready staves; a workstation, curios and channelled spells come later.
tags: [pack-own, systems-suite, magic]
mods: { cantrip: "0.5.0", heddle: "0.20.0" }
integrates: []
testpack: test
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:55:24Z }
sources:
  - id: src
    resource: ../../suite/cantrip/
    title: The mod's source in this repository
  - id: readme
    resource: ../../suite/cantrip/README.md
    title: Cantrip's README (what 0.1.0 holds, its public surface, what it depends on)
  - id: formats
    resource: ../../suite/cantrip/docs/data-formats.md
    title: Cantrip's data files, each with its schema
  - id: sketch
    resource: ../../suite/cantrip/docs/api-sketch-0.1.md
    title: The signatures sketch for 0.1.0 (the engine in sections 5 and 6, the elements in 7, the vertical slice in 8)
  - id: sketch4
    resource: ../../suite/cantrip/docs/api-sketch-0.4.md
    title: The sketch for 0.4.0, the first playable staff (the delay, casting, what the client shows, saving, the pack's side)
  - id: contract
    resource: /apis/suite-cantrip.md
    title: Cantrip, the contract on paper (the author's words, the rules engine, the playable core, the author's choices)
  - id: proposal
    resource: /proposals/suite-magic.md
    title: A magic system as an additional suite mod, the proposal and the author's first answers
  - id: enemies
    resource: ../../prototypes/magic/
    title: The creature-kind tables and the six mechanical approaches to enemies, from a Fable session and a Gemini run (B-159)
  - id: run
    resource: ../../reference/research/2026-12-12-author-answers.md
    title: The author's answers of 2026-12-12 to 2026-12-14, word for word (Cantrip's rounds among them)
files: [../../suite/cantrip/, ../../tools/suite.js, ../../minecraft/kubejs/startup_scripts/faetouched_cantrip.js, ../../minecraft/kubejs/server_scripts/test_world/cantrip_pens.js, ../../prototypes/magic/pack-slice.js]
---

# What it does

Cantrip is the suite's magic mod: a carved staff with four faces, each holding a gem that is a spell and a glyph that
changes it, with per-spell charges, statuses, enemies that can be broken, and triggers whose chains are
bounded.[^contract] It began as a
proposal the author asked for on 2026-12-10.[^proposal] It requires [Heddle](/mods/heddle.md) and names only Heddle's
api.[^readme][^src]

**Version 0.1.0 is the rules engine alone** (the contract's M2a, B-154), and nothing a player sees. It was built before
the author redesigned the staff (2026-12-15) and settled his enemy system (2026-12-14), so it reads gems as
modifiers, trinkets, inscriptions and creature kinds:[^sketch]

- **Eight elements** (Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison), each a game damage type, with the
  damage type tags that set how armour, knockback, the hurt cooldown and other mods treat a spell's hit.[^sketch]
- **Loaders and JSON Schemas for every data file:** elements, tags, spells, gems, gem effects, statuses, recharge
  profiles, trinkets, frames, inscriptions, creature kinds, creatures and resistance displays.[^formats]
- **The engine:** stats from three scopes, one damage function, the pipeline from a staff slot to a resolved spell,
  events with depth and budgets, statuses, resistances, charges and recharge, behind interfaces the playable core
  (M2b) implements.[^sketch]
- **A vertical slice as test data** (six spells, six gems, four trinkets, three creature kinds), in a built-in datapack
  loaded only with `-Dcantrip.test=true`.[^sketch]

**Version 0.2.0 (B-208, 2026-12-16) brings the engine in line with his staff;** built, and installed once it is merged.
A gem is the spell and a glyph changes it; frames and woods; every staff has four faces; worn curios join through named
effects, and one source's chain may set off another's but never its own; a hit is rounded once; the hit limit is each
player's own; clarity follows every hold; and `node tools/suite.js staves` runs the random-loadout test over any folder of
data files. Still nothing a player sees.[^readme] What each part became is in [the contract](/apis/suite-cantrip.md), 2.14.

**Version 0.3.0 (B-210, 2026-12-16) adds his enemies' rules;** built, and installed once it is merged. Every creature has
one Kind, any number of Types and perhaps a Species; what lands on it fills a break meter; broken, its resistances are
halved, its weaknesses doubled, and the enchantment of each player who strikes it fires once; swords fill the meter too;
and creatures react to what happens near them, on a budget of their own. Still nothing a player sees.[^readme]

**Version 0.4.0 (B-212, 2026-12-16) is the first playable staff;** merged, installed and played by the author the same day ("M is good"). The staff is cast by
right-click, by four keys or after turning it with the wheel, and what a cast shows comes at the press, before the server's
word; presses during the recovery wait their turn. Bolts, lines, bursts, zones, summons and blinks work over real levels, a
player's weapon fills the break meter, and a creature keeps its statuses and its break through an unloaded chunk and a
restart. It is set up by command until the workstation.[^readme][^sketch4] What changed against the paper is in
[the contract](/apis/suite-cantrip.md), 3.12.

Its public surface is `dev.acemagex.cantrip.api`; a mod may add effect pieces in `RegisterCantripEvent`.[^readme]

# In the pack

Installed in the author's instance since 2026-12-14. It had been built and checked on 2026-12-12 and held out of the
install (`notInstalled` in `tools/suite.js`, B-169) until it had run in the full pack. That run is
`2026-12-14T075759Z-pack-1` on the headless server: 253 jars loaded with no mod loading error, all 13 checks passed, and
the server's log names Cantrip in no error or warning: it says "Cantrip 0.1.0 loaded", 15 pieces registered, and
"loaded 8 elements, 15 tags, 0 spells, 0 gems" (the pack had no Cantrip data then). Read by the plan session.

From 0.4.0 the pack has a test staff, five cut gems, five test creatures and the vertical slice's parts under `faetouched:`, all
placeholders with plain names, with no recipe; in the test world `/cantrip test pens` and `/cantrip test staff <1-2>` set up
the play stop. The parts' files are written from the mod's own test slice by `prototypes/magic/pack-slice.js`. What shows on a
creature (an outline and a word when it is broken, rooted or clear) reaches the five test creatures only; the break meter
itself is on every creature. The staff is to be carved and its glyphs traced as stints
([Stint's contract](/apis/suite-stint.md), segments 15 and 16).

# Test pack

`test`: Cantrip adds its eight damage types and their tags, and from 0.4.0 a staff, gems, spell entities and the test creatures.

# Open questions

- **The staff as the author redesigned it is in the contract, whole (B-203, 2026-12-16; its rules built in 0.2.0, B-208, and 0.3.0, B-210).** The frame buffs a
  playstyle and the wood elements and the like, both for good; every staff has four faces, each with a gem, which is the
  spell and can be swapped, and a glyph, which changes it and is carved for good; the enchantment is the break effect;
  curios worn are sources and results that meet through a named effect. With his standard for keeping parts in bounds:
  one rounding a hit, a hit limit for each player, clarity after crowd control, four writing rules. **What is next:**
  the workstation (0.5.0). The play stop on 0.4.0 is passed, and the author set the spells' balance aside: "Not worrying about
  any of the balance and such for spells yet. We will author final versions of each component from the ground up later,
  everything now is just placeholder for testing." (2026-12-16).
- **The enemy system is in the contract (B-188, merged 2026-12-14) and built in the engine (0.3.0, B-210, 2026-12-16).** [The contract](/apis/suite-cantrip.md) now holds Kind, Type and Species, the break meter and its place in the damage function, the staff's break effect, weapon hits, and what the engine changed for it (2.14). Defaults, each a number in data: the meter at 25% of health, a hit on a weakness filling double, a 5-second window. An analyst's check changed three things before the merge: enemies' reactions get a budget of their own (they had drained the player's), the break effect runs after the breaking hit (it had taken the kill), and nothing an effect causes can trigger another effect. His answers (2026-12-14): every hit of a spell on the staff can trigger the effect, zones and minions included ("127 - A"); the meter pauses after each break by one number for every creature, "with the capacity to specify per species if we opt for that" ("128 - B"). The frame carried the break effect ("126 - A feels like the best recipient for the break effect") until 2026-12-15, when he gave it to the enchantment. A break effect does not trigger break effects on other creatures ("129 - C", after the rule's narrowness was explained: "Ah ok, yeah that's fine, regarding break chaining"). Nothing is open on the enemy system; the answers are in the contract (merged 2026-12-14), with a pause after a break of 100 ticks by default, the contract session's pick.
- **The author's answers on his enemy system (2026-12-14, questions 120 to 125; word for word in the answers file).** The break meter is filled by damage dealt, with a hit on a weakness counting extra (120 C), and whether it is filled is worked out before the hit's damage is dealt: "an on break effect should be able to be triggered if even if you one shot an enemy with their weakness". That hit is itself dealt at the unbroken values: "The hit that fills the meter does not deal damage at the broken value." Its size is a share of the creature's health, one number for the pack, which a species may override (121 A). After a break there is a window, then the same meter again (122 C). A staff's break effect triggers once per break for each player, on that player's first damaging spell on the broken creature (123 A). A player's weapon hits meet Physical resistance and fill the meter; other damage does neither (124 A). Several Types' resistances add up, and the Kind's immunities override the total (125 A). **State Alchemy stays,** "but not as an innate factor for every enemy. It's just a consequence of a specified kind, type, or species interaction." **A note he asked to be kept:** "when we design the smithing/enchanting/engraving systems, non-staves will be able to deal typed damage and trigger effects as well", so the weapon-hit path is built for any element and for effects, not for plain Physical alone. In [the contract](/apis/suite-cantrip.md) since B-188.
- **The author settled the enemy system himself (2026-12-14), closing B-159's choice.** Every enemy has one **Kind** (construct, living, undead, elemental; each with its immunities), any number of **Types** (tags in the reference game's manner, granting weaknesses, resistances and damage type interactions) and a **Species** within its Kind (how it acts and reacts: "This is where the unique mechanics live"). Every enemy has a **break meter** that damage fills; a broken enemy's resistances are halved and its weaknesses doubled; Physical resistance never passes 99%, "so that a player can always trigger a break, even on a ghost with no spell charges using a non-magical weapon"; and every staff has a break effect that triggers on hitting a broken enemy with a damaging spell. His words are in `reference/research/2026-12-12-author-answers.md`. It is in [the contract](/apis/suite-cantrip.md) since B-188 (2.11 to 2.13).
- **Which mechanical approach to enemies (B-159): closed by his own system, above.** Six were put to the author, three from a Fable session (Marks, Guard,
  Bans) and three from a Gemini run (State Alchemy, Guard and Break, Sympathetic Vectors and Reprisal).[^enemies] Both
  writers reached a guard-and-break system on their own. Summarised for him on 2026-12-14, and he chose two to work
  together: "I would like to workshop an interlaced version of of State Alchemy and Guard, attempting to meld the two
  systems such that they alleviate each other's risks", shown as several paths and not one decided proposal, with any
  expansions that strengthen it. Gemini Neon XHigh's answer is `prototypes/magic/alchemy-guard-gemini.md` (2026-12-14):
  four ways the two can join (the guard is the state; a reaction cracks the guard; alchemy changes the guard's form; the
  break sets off a state loaded into it), six forks, a path built on each join (Living Mantles, Catalyst Guard,
  Transmuted Forms, Crucible Break), seven expansions kept apart, and what only play would settle. Its 16 creature IDs
  are in the entity dump (checked by the plan session); its claims about the engine's classes are not checked.
- **Nothing of Cantrip has been seen in a game.** The first playable staff (the contract's segment 3) is built and waits for the
  author's play stop: whether casting four spells is quick enough in real time, and whether a glyph changes how a spell is
  played.
- **The broken staff** a failed carving gives is Cantrip's item (the author's 101 A), with a furnace fuel value and a
  recipe to four sticks (102 A): segment 16.

[^src]: `suite/cantrip/` in this repository.
[^readme]: `suite/cantrip/README.md`.
[^formats]: `suite/cantrip/docs/data-formats.md`.
[^sketch]: `suite/cantrip/docs/api-sketch-0.1.md`.
[^sketch4]: `suite/cantrip/docs/api-sketch-0.4.md`.
[^contract]: [Cantrip, the contract](/apis/suite-cantrip.md).
[^proposal]: [The magic system's proposal](/proposals/suite-magic.md).
[^enemies]: `prototypes/magic/enemy-design-fable.md` and `enemy-design-gemini.md`; the creature-kind tables beside them.
[^run]: `reference/research/2026-12-12-author-answers.md`.
