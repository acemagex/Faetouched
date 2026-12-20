# Cantrip: three mechanical approaches to enemies, tags, resistances, weaknesses and damage types

Written by the plan session on 2026-12-12, on the author's word. The same brief goes to a Claude Fable 5.2 session at max effort and to a Gemini Neon XHigh run; each answers alone, without seeing the other's work.

## Why this is a second round

A first round asked for "three tables" of creature kinds and resistances, and got them: six tables in `prototypes/magic/creature-kinds-fable.md` and `prototypes/magic/creature-kinds-gemini.md`. The author read them and said the instruction had been poor. His words, in full, which are the job:

> "Huh. So I apparently gave poor instruction; I actually wanted three proposals for three distinct approaches to enemy types, tags, resistances, weaknesses, and damage types, that are not just different sets of names and values, but distinct mechanical approaches, provided after doing research into rift wizard, AND other titles that have had to solve similar types of complex balance problems. So, first, assess what that problem type is defined well enough as, then, find appropriate game title matches. After that, determine what solutions they found that provide usable information, and build up three proposals using the aggregated information. I'm looking for creativity, skill expression, and problem solving."

Read the two first-round files as the thing not to repeat: mostly they vary which names exist and which numbers sit in a grid of kinds against elements. A proposal here is a **mechanism**: how an enemy's nature turns into what a player must do differently, and what a skilled player can do that an unskilled one cannot.

## The four stages, in his order

Do them in order, and show each one in the output, since the later stages are only as good as the earlier ones.

1. **Define the problem type.** Say what kind of design problem this is, well enough that someone could recognise another game that has it. Not "elemental resistances" (that is one family of answers) but the problem those answers are for. Consider what makes it hard here: a player builds from many small modular parts (spells, gems per spell, trinkets, a staff carved and inscribed for a playstyle); builds must be many and none may be the answer everywhere; a build is costly to change in the field; fights are in real time, in a shared open world as well as in set places; content will be added for years by data; other players, and other systems of the pack, share the world. State the tensions precisely (for example: readability against depth; commitment against being stuck; a counter the player can see against one they must already know; variety of enemies against a learnable rule set), and what a good answer must provide. Give the definition as a short test another title can be held against.
2. **Find the titles that match.** Titles, plural: the author added, "Game titles* (plural; the should each find multiple sources to pull info from)". Choose several, at least five beside Rift Wizard, so that no proposal rests on one game's answer. Use that test to pick games, digital or tabletop, that have had to solve this problem under comparable constraints; say for each why it matches and where it does not. Rift Wizard is required (see "The facts" below). Go beyond the obvious, and beyond one genre: the best match may be a game with no elements at all (armour and damage classes, stance or tag systems, keyword interactions, break and stagger systems, status economies, faction traits). Reject candidates in the open, with the reason, so the choice can be checked.
3. **Extract what they found.** For each chosen title: the mechanism in plain words, the specific problem it solved for that game, what it cost them, what they changed over time and why if that is known, and what carries over to Cantrip and what does not. **This stage is research, not memory.** Look the facts up and give a source for each claim about another game (a wiki page, patch notes, a designer's talk or post, the game's own files where they are readable), with its address. **Several sources for each title,** as the author asks: at least two independent ones per game (not two pages of one wiki), and where they disagree, say so. A claim you could not source is marked as unsourced and may not carry a proposal on its own. Each proposal in stage 4 must draw on more than one title.
4. **Build three proposals** from what stage 3 gathered. Each is a distinct mechanical approach to all five things together: **enemy types, tags, resistances, weaknesses and damage types.** Three approaches differ in how the system works, not in vocabulary or in how sharp the numbers are. A proposal may reshape any of the five (fewer or more damage types, no percentages at all, tags that do the work resistances usually do, weaknesses a player creates instead of finds), so long as it says what it changes and why that is worth it.

## What he is looking for

"Creativity, skill expression, and problem solving." Hold each proposal to those three words:

- **Creativity:** an idea this pack could be known for, not the genre's default with new names.
- **Skill expression:** name what a skilled player does better under this system, in the moment and in preparation, and how the system lets that show. If the best play is to look up a chart and bring the matching element, the proposal has not met this.
- **Problem solving:** the system should hand the player problems with more than one good answer, and each proposal should show two or three worked examples: an enemy or a group, a build that seems badly matched, and the ways a thoughtful player gets through anyway.

## The facts to build on

Paths are from the repository's root.

- **Cantrip as it stands.** The contract: `knowledge/apis/suite-cantrip.md` (section 1 for the author's words, 2 for the rules engine, 3 for the playable core, 5 for the test slice, 8 for his choices, whose head holds every answer he has given). The engine is built: `suite/cantrip/` (0.1.0, rules only, no game hooks yet) with its docs in `suite/cantrip/docs/`. The proposal it grew from: `knowledge/proposals/suite-magic.md`.
- **What is settled, and may be built on or argued with** (an argument must be made openly, as "this proposal asks to change X, because Y"):
  - Eight damage types of Cantrip's own: Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison (the author's list). He has now named damage types as in scope for these proposals.
  - One damage function in a fixed order; resistance is a whole percentage, the sum of every contribution; nothing multiplies; hits and whole-number stats round up, as the reference game does.
  - A weakness has no floor. A resistance above 100% heals the creature, by the same formula carried through (150% heals half the hit). A player's total is capped at 100; a player's summon is held like its owner.
  - Poison affects everything unless a kind opts out. The seven elements other than Physical ignore armour.
  - A creature's base value for an element is its own if set, else that of its highest-priority kind that sets one, else the element's default; kinds do not add. Kinds, creatures, statuses, spells, gems and trinkets are all data.
  - Statuses stack in one of four modes (refresh, extend, stack, replace) and show as qualia. Wards: one ward stops one whole spell hit. Events and triggers run under depth and budgets, so chains end.
  - A spell has charges, stored on the staff, with a hybrid recharge; a staff holds a few spells; gems are designed per spell; trinkets add bonuses; a staff is carved and inscribed for a playstyle (summoning, sorcery, ritualism, enchanting).
  - An area spell hits every living thing but the caster; Keeper Wisps and the pack's NPCs are spared. A stint takes a player's click before a spell.
  - "Difficulty by selection": a place chooses which enemies appear and how they are layered, in preference to inflating numbers.
- **Rift Wizard.** `reference/research/2026-12-11-rift-wizard-mechanics.md` holds what an earlier session read from the installed game's source. That note names where the installed game's source is, outside this repository: **read nothing outside the repository if your tools need a permission prompt to do so** (a run that cannot be asked is stopped at the first such read and loses everything); the note, and what can be found on the web, are enough. Start there and go further where this job needs it (its enemy tags and what they do, how its resistances, shields and immunities shape builds, how its levels use enemy mixes). **Licence care: its mechanics may be learned from; none of its names, text, lists of content or code may be copied.** The same care holds for every title in stage 3: learn the mechanism, copy nothing.
- **This pack.** `knowledge/systems/mobs.md` and `knowledge/decisions/0011-fae-and-fantasy-mobs.md` for its creatures; the entity type dump in `reference/dumps/`; `reference/modlist.csv` for its mods (every field is quoted; `enabled` is "True" or "False"); `knowledge/index.md` for the vision and design pillars, which a proposal should serve. Never invent an entity ID; every example creature must be in the dump.

## What the output must hold

One document, in this order:

1. **The problem, defined** (stage 1), ending in the test used to pick titles.
2. **The titles** (stage 2): chosen and rejected, each with its reason.
3. **What they found** (stage 3): per title, with sources.
4. **Three proposals** (stage 4). For each:
   - a name and a one-paragraph statement of the mechanism;
   - how it treats each of the five: enemy types, tags, resistances, weaknesses, damage types;
   - which findings from stage 3 it is built from, and what it does differently from them;
   - what a fight feels like under it, in two or three worked examples with real creatures from this pack;
   - skill expression: what separates a skilled player from an unskilled one, in preparation and in the moment;
   - how it behaves with this pack's realities: a staff that is costly to change, the open world against set places, co-op, summons, content added later by data, and what a new player must learn in their first hour;
   - **what it asks of the engine,** item by item, against what is built: nothing, a data change, or a code change, with a rough size; and what of the author's settled answers it would change, if anything;
   - how it fails: the degenerate strategy it invites, and what stops it;
   - open questions for the author.
5. **The three compared,** on the axes that matter (what each is best and worst at, cost to build, risk), and a recommendation if you have one. Three honest alternatives are the goal; a hybrid is welcome only if it is argued, not as a way to avoid choosing.

## Bounds

- Proposals on paper. No code, no data files, no change to anything in the repository but the one output file.
- Whole proposals, not sketches: a reader should be able to tell how a fight resolves under each. Where a number matters to the mechanism, give it and say why; a full grid of values is not the point and need not be complete.
- Plain words, for a reader on a phone between other things: short paragraphs, tables only where a table is clearer, every game's jargon explained once.
- Say at the end what you could not find, could not source, or assumed.
