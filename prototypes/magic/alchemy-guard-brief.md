# Cantrip: State Alchemy and Guard, interlaced (a workshop, not a verdict)

Written by the plan session on 2026-12-14, on the author's word. It goes to a Gemini Neon XHigh run alone. It is the third round of B-159: the first gave tables of creature kinds, the second gave six mechanical approaches to enemies, and the author has now picked two of the six to work together.

## The job, in his words

> "I would like to workshop an interlaced version of of State Alchemy and Guard, attempting to meld the two systems such that they alleviate each other's risks. I think Gemini Neon XHigh is better for this task, so give it the relevant context and have it ideate the system. If a solution has multiple paths or interpretations, I'd prefer to be presented with those, rather than the output boiling down to only one fully decided proposal. If expanding mechanics and systems bolsters the systems, those should be relayed as well."

Three things follow from that, and they are the brief:

1. **Interlaced, not stacked.** He is not asking for State Alchemy with a guard bar bolted on, or the reverse. The two should share parts, so that each one's weak place is covered by something the other already does.
2. **Paths, not a verdict.** Wherever the melding can go more than one way, show the ways. A workshop he can choose within is the deliverable. Do not collapse it into one proposal, and do not end on "the one I would build" as if the rest were decoration. You may say which you favour, in a line, after every path has had a fair hearing.
3. **Expansions are welcome.** If a new mechanic or a wider system would make the melded design stronger, say what it is, what it adds and what it costs, kept apart from the core so he can take or leave each.

## What to read first

Paths are from the repository's root. Read nothing outside the repository if your tools would need a permission prompt to do so: a run that cannot be asked is stopped at the first such read and loses everything.

- **The two systems, as written in the second round:**
  - `prototypes/magic/enemy-design-gemini.md`: your own earlier answer. Proposal 1 is **State Alchemy**; Proposal 2 is **Guard and Break**. Section 5 compares them and names a hybrid you thought possible, with a warning about readability.
  - `prototypes/magic/enemy-design-fable.md`: a Claude Fable session's answer to the same brief, written without seeing yours. Its Proposal 2 is **Guard**: pips shown on a creature, and up to three "cracks" that take a pip off (an element, a spell's shape, and an "opening", a timing window that every build can hit). Read its Proposal 1 (**Marks**) and Proposal 3 (**Bans**) too: Marks is a neighbour of State Alchemy, with rules that stop chains and spam, and Bans shows a way for the world to do a spell's job. Its sections "How it fails", "The three compared" and "A recommendation" hold arguments you should answer, among them that a mark and a guard and a third thing on one creature is too much to watch.
- **He said "Guard", and there are two.** Treat both Guard designs as raw material. Say, for each path, which parts of which Guard it takes and why. If the two Guards pull in different directions, that is itself a fork worth showing.
- **The facts that still hold:** `prototypes/magic/enemy-design-brief.md`, the sections "The facts to build on" (Cantrip as it stands, what is settled, the pack) and "What he is looking for" ("Creativity, skill expression, and problem solving"). Everything settled there is still settled. A path may ask to change a settled answer only openly: "this asks to change X, because Y".
- **Cantrip itself:** `knowledge/apis/suite-cantrip.md` (the contract; section 8's head holds every answer he has given), `suite/cantrip/` and `suite/cantrip/docs/` (the rules engine, 0.1.0, now installed; still no game hooks, so nothing of this exists in play), `knowledge/mods/cantrip.md`.
- **The pack's other systems a state could come from:** `knowledge/systems/gases.md` (the pack's gas system, which your State Alchemy already named), `knowledge/mods/qualia.md` and `knowledge/apis/suite-qualia.md` (how a status is shown on a thing), `knowledge/systems/mobs.md` and `knowledge/decisions/0011-fae-and-fantasy-mobs.md` (its creatures), the entity dump in `reference/dumps/`. Never invent an entity ID: every creature in an example must be in the dump.

## What has changed since the second round

- **The author has dropped the pack's one rhythm mechanic.** A pickaxe knack that asked for strikes on a beat is being archived. His words, 2026-12-13: "I'm coming to the conclusion that a rhythm system in Minecraft isn't gonna be particularly enjoyable." And of timing against a network: "I don't think momentum is gonna ever sync super well." Weigh this against any part of Guard that rests on a narrow timing window (Fable's "opening": a hit within half a second of the creature's strike). He has not ruled such a window out; he has shown what he thinks of tight timing in this game. If a path keeps a timing element, say how wide it is, why it would survive a real connection, and what the path looks like without it.
- **He prefers to be shown things on the target.** In the pack's mining he chose outlines seen through blocks, colours that run in order, and a highlight on each right answer. A design that needs a wiki has missed him.
- **He judges feel himself and does not want to be asked about it.** Do not hand him questions like "does four seconds feel right?". Pick the number, say why, and mark it as a default.

## The risks to work on

These are the two systems' own stated weak places, from the documents above. The melding is judged by what it does to each. Add any you find.

**State Alchemy**
- One primer spammed until every fight sits in the same state (your "primer spam flattening all fights into permanent Brittle").
- The reaction matrix: it must be authored without contradictions, and it grows with every state and element added over years of data.
- It asks little of the build: with enough elements on a staff, everything is solvable everywhere (Fable says the same of Marks).
- A stray cast from a second player can undo a state the first was building.

**Guard (both versions)**
- A break loop that feels the same on every creature that has one, if it is on too many creatures.
- It is absent from the open world: most creatures have no guard, so most fights never touch the system.
- The timing window, if it is kept (see above).
- The cost: a new count on creatures, a break state, and for Fable's version a new control.

**Together**
- Too much to read on one creature in a real-time fight: a state, a guard, their icons, and what each wants.
- Two systems that each make "a short state on the target" stepping on each other.

## What the output must hold

One document. Put all of it under the reply's **Work** heading (the tool wants the reply's headings to be Work, Direction, Summary; under **Direction** say what you chose to emphasise and anything you assumed or invented; under **Summary** give the map in section 2 below, short).

1. **The joint.** In a page: what the two systems have in common, where they overlap wastefully, and the places they could share a part (for example, and only as examples of the kind of thing meant: a state that is a crack; a guard that is itself a state; a break that is the moment a state changes; a state that says how a guard is broken). This is the ground the paths stand on.
2. **The map of forks.** A table or list of the real decisions in melding them: each fork, its options, what each option buys and costs, and which options at one fork rule out options at another. He should be able to read this alone and see the space.
3. **The paths.** At least three, and as many as are honestly distinct: each a coherent set of choices through the map, different from the others in how it works and what it is like to play, not in names or numbers. For each:
   - a name and one paragraph on the mechanism;
   - **what a player sees on a creature,** counted: how many things, shown how;
   - which parts it takes from State Alchemy, from which Guard, and anything from Marks or Bans;
   - **the risk ledger:** for each risk above, what this path does to it, including the risks it makes worse;
   - two or three fights, with real creatures from the dump: a build that seems badly matched and how a thoughtful player gets through; one of them in the open world and one in a set place; one with two players;
   - what a skilled player does better, in preparation and in the moment;
   - how it sits with a staff that cannot be changed in the field, summons, and content added later by data;
   - what it asks of the engine against Cantrip 0.1.0, item by item (nothing, data, or code with a rough size), and any settled answer it would change;
   - how it fails: the degenerate play it invites, and what stops it.
4. **Expansions.** Mechanics or systems beyond the core that would strengthen one or more paths: what each is, which paths it fits, what it adds, what it costs, and whether a path can ship without it. The pack's own systems are fair ground (gases, water and weather, light, the places a dungeon is built in, qualia on items, trinkets, the staff's carving and inscription, creatures' own tricks), and so is anything new.
5. **Where the paths can be mixed, and where they cannot.** Which pieces move between paths cleanly, and which combinations break something.
6. **What you could not settle on paper,** and what only a play test would show.

## Bounds

- On paper only. No code, no data files, no change to anything in the repository.
- Whole paths, not sketches: a reader should be able to tell how a fight resolves under each. Where a number matters to the mechanism, give it and say why.
- The research of the second round stands: you need not survey games again. If a path leans on another game's mechanism that the second round did not cover, name the game and give an address for the claim, or mark it unsourced. Learn mechanisms; copy no game's names, text, content lists or code.
- Plain words, for a reader on a phone between other things: short paragraphs, tables only where a table is clearer, every term explained once. Names for states, guards and paths are working labels of yours, and his to change.
- Length is not a goal. Three well-made paths and an honest map beat six thin ones.
