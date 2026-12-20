# Cantrip: creature kinds and resistances, three tables

Written by the plan session on 2026-12-12, on the author's word. The same brief goes to a Claude Fable session and to a Gemini Neon XHigh run; each answers alone, without seeing the other's work.

## The job

Design **three separate tables** of creature kinds and their elemental resistances for Cantrip, the magic mod of the Faetouched modpack (Minecraft 1.21.1, NeoForge). Each table is a complete answer on its own, **with a distinct direction and its own balance reasoning**. The three must differ in idea, not only in numbers.

The author's words, in full:

> "I'd like to start sessions to ideate this precisely. Start a fable xhigh session and a gemini neon xhigh session. Their goal is 3 separate tables each, with distinct direction and balance reasoning. They can, but don't have to, have overlapping terms. Get creative. Account for the game design decisions that other system have had to make for this style of complex modularity."

The direction of each table (its premise, its vocabulary of kinds, its mood, how sharp or gentle its numbers are) is yours. This brief gives the facts and the criteria, and leaves the ideas to you.

## What a table is for

Cantrip is a gem-and-staff magic system: a player carries a staff holding spells, each spell has charges, gems change a spell, trinkets add bonuses, and builds are meant to be many and modular. Creatures answer builds through **resistances by element**, given mostly by the **kinds** a creature belongs to. A table of kinds is therefore what makes one build good in one place and poor in another, and what stops a single build from being the answer everywhere. Difficulty is meant to come from **which kinds a place holds and how they are layered**, not from inflated numbers.

## The facts to build on

Read these before designing. Paths are from the repository's root.

- `knowledge/apis/suite-cantrip.md`: Cantrip's contract. The parts that bind a table: section 2.1 (the eight elements), 2.4 (the damage function, in order; step 4 is resistance), 2.10 (statuses), 2.11 (creature kinds and resistances, as data), 3.5 (who an area spell hits), 5.4 (the placeholder test enemies) and section 8 (the open choices).
- `knowledge/proposals/suite-magic.md`: the proposal the contract grew from, with the author's three rounds of answers at its head.
- `reference/research/2026-12-11-rift-wizard-mechanics.md`: mechanics read from the reference game the author named. **Licence care: its mechanics may be learned from; none of its names, text, lists of content or code may be copied.** Every kind's name and every word in your tables must be your own.
- `knowledge/systems/mobs.md` and `knowledge/decisions/0011-fae-and-fantasy-mobs.md`: what creatures this pack holds and the decision behind them. `reference/modlist.csv` lists every mod; the entity type dump is in `reference/dumps/`. A kind should be something the pack's real creatures can be sorted into; name real examples from the dump for each kind, and never invent an entity ID.
- `knowledge/index.md` leads to the pack's vision and design pillars; a table should serve them.

**The rules of the engine, as they stand:**

- Eight elements: Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison (the author's list).
- A resistance is a whole percentage, the sum of every contribution: the creature's base, plus statuses on it, plus (for a player) worn trinkets. 100 is immunity. Damage after resistance is rounded up.
- A creature's base for an element is its own value if it sets one; else the value of its highest-priority kind that sets one; else the element's default. Kinds do not add together. A creature may belong to several kinds. A player has no kinds.
- A kind is data: which entity types or entity type tags have it, a priority, and default resistances by element.
- Resistances are fixed by kind first. Behaviours that answer a build (a creature that turns bolts aside, or splits on a big hit) come later and are not part of this job, though a table may say which kinds would want one.
- Nothing multiplies: percentages are summed, then applied once.

**The author's answers of 2026-12-12 that bear on a table, word for word:**

- On weakness and Poison: "A weakness or resistance is percentage based. It can go over 100% (doubling). Poison for us should poison everything unless their kind opts out."
- Armour: the seven elements other than Physical ignore armour and answer only to Cantrip's resistances; Physical is reduced by both.
- A gem that adds a damage type makes a second full hit of that type, with that gem's design paying for it.
- An area spell hits every living thing but the caster; Keeper Wisps and the pack's NPCs are spared.
- Added later the same day, after the Gemini run had finished on the brief as it stood: the author chose that **a resistance above 100% heals the creature** (by the same formula carried through, so 150% heals half the hit; a player cannot pass 100%); that one ward stops one whole spell hit; and that statuses stack in four modes (refresh, extend, stack, replace).
- Earlier: "A is fine until I care about specific nuances, which we can build as needed" (resistances fixed by kind first).

If a table needs the engine to work differently from the rules above (kinds that add together, a ninth element, a resistance that changes with a creature's health), say so plainly as **an ask of the engine**, with what it buys. Such a table is welcome; an ask that is hidden is not.

## What each table must hold

1. **A name and a premise:** one or two sentences on the idea that makes this table different from the other two.
2. **The kinds:** each with a name of your own, one line on what it is, and real example creatures from this pack.
3. **The grid:** every kind against all eight elements, in whole percentages (negative for a weakness). Say what an empty cell means in your table.
4. **How kinds combine** on a creature with more than one, under the rule above or under the ask you make.
5. **The balance reasoning:** what this table does to a player who commits to one element, to two, and to a generalist; which builds it rewards and which it punishes; what a place built from these kinds asks of a party; how it avoids both the "one build beats everything" and the "every fight needs a different staff" failures; how it holds up as kinds are layered for difficulty.
6. **What other systems have had to decide.** The author asks you to "Account for the game design decisions that other system have had to make for this style of complex modularity." For each table, name the decisions comparable systems faced (in other games or tabletop designs with modular elements, resistances and builds) and say which way this table goes on each, and why.
7. **Risks and open questions** for the author.

After the three tables: **a short comparison** (what each is best and worst at), and, if you have one, a recommendation. A recommendation is optional; three honest alternatives are the goal.

## Bounds

- Ideas and numbers only. No code, no data files, no entity IDs that are not in the dump.
- Numbers must follow from the reasoning given; a reader should be able to tell why a cell is -50 and not -25.
- Plain words. The author reads this on a phone between other things: tables for the grids, short paragraphs for the reasoning.
