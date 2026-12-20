# The staff design, analysed through ten builds that try to break it

Written by the plan session on 2026-12-15, on the author's word. It goes to a Gemini Neon XHigh run alone. Cantrip is the magic mod of Faetouched, a Minecraft 1.21.1 modpack of fae and fantasy. Its rules engine is built and tested; nothing a player can hold or cast exists yet, so every part below can still change cheaply.

## The job, in his words

> "Have Gemini Neon XHigh analyze the staff design, and come up with 10 potential full builds, designed around how a player would try to break a system, and how we would specify each component's limitations to both fulfill their fantasy and not obliterate balance compared to each other."

Three things follow from that, and they are the brief:

1. **Ten full builds.** Full means every part is named: frame, wood, four gems (spells), four glyphs, enchantment, and the curios worn. Not ten themes.
2. **Each one is an attempt to break the game.** Think as the player who reads every tooltip looking for the one combination that makes the rest pointless. Each build should attack a different seam, and you should try to make it work, honestly, with numbers.
3. **Then the limits.** For each, say exactly which limit on which component lets that player keep what they came for (the fantasy) while the build stays in reach of the other nine. A limit that only says "reduce the damage" has missed the point: the player should still feel they built the thing they set out to build.

## The design, as the author settled it on 2026-12-15

| Part | What it does | Fixed by him |
|---|---|---|
| **Frame** | "Drives build focus by heavily buffing specific stats/effects that combine to form playstyles" | Carved from a log after a pattern. One per staff, permanent |
| **Gems** (four) | Each is a spell. A raw gem is processed into one specific spell its type allows ("Like a sapphire only being able to turn into ice spells") | The player chooses among the cuts they know for that gem type; cuts are learned in dungeons, once per player. Gems are swapped at a workstation, not in the field |
| **Glyphs** (four) | Each changes the spell on the same face, "mimicking the upgrades in Rift Wizard" | Carved and permanent: a glyph can never be changed. Every glyph and gem combination is designed freely; a pair with no design does nothing, which "allows us to restrict options to define the identity of different tags". How players get glyphs is undecided |
| **Wood** | "Drives build focus, by buffing specific combinations of attributes not correlated to playstyles, like damage types and radius for a specific type tag (fire, lightning)" | The log the staff is carved from. One per staff, permanent |
| **Enchantment** | "Grants the break effect": what happens on the player's first staff spell hit on each broken enemy, once per break | Nothing else: no passive |
| **Curios** | "Each curio provides a restricted trigger, or a restricted result" | See below |

Every staff, whatever its frame, has exactly four gems and four glyphs. A player has one active staff at a time, changed only at the workstation.

**Curios, in his words:** "These restrictions would look something like "if enemy is poisoned, this provides a chain effect" and "if chain is triggered, it deals 3 damage to each target" or "if spell has a radius, this provides a lingering effect and "if lingering effect is triggered, it reduces afflicted enemies' fire resistance by 50%"." So curios are separate items that meet through a **named effect**. A **source** makes the effect when its condition holds; a **result** adds to every one that is made. He has settled that:

- they use the pack's ordinary curio slots, with no slot type of their own. Take **four worn at once** for your numbers, and say where a build changes if it were six;
- a curio worn without its other half does nothing;
- **two sources of one effect make two separate effects**: "We can be clever about authoring curios so this issue is accounted for in practice." This is a seam worth attacking.

## The rules your numbers must obey

The whole contract is `knowledge/apis/suite-cantrip.md`; the note at the head of its section 1 holds the staff above and overrides anything below it that disagrees. The sections that matter most are 2.3 (stats), 2.4 (damage), 2.7 (charges), 2.9 (triggers, depth, budgets), 2.11 (resistances), 2.13 (enemies and the break) and 5 (a slice with numbers). In short:

- **Stats:** value = base x (100 + the sum of every percentage) / 100 + the sum of every flat bonus, rounded up. Bonuses come in three scopes: one spell, every spell with a tag, every spell. There is no multiplier that compounds.
- **Tags:** a spell carries its school (Summoning, Sorcery, Ritualism, Enchanting), its elements, and how it is delivered (projectile, line, burst, zone, summon, movement, self). Today only a spell's own upgrade, now the glyph, can add a tag or a second damage type; a spell with two damage types deals each in full.
- **Eight elements:** Fire, Ice, Lightning, Arcane, Physical, Dark, Holy, Poison.
- **Charges:** a cast spends one of that spell's charges, kept on the staff. They come back by time out of combat, sleep, a recharge site, items, or a trigger that a spell allows. At no charges there is no fallback attack. Half a second must pass between any two casts. A spell may also have a cooldown.
- **Triggers:** what a trigger does is free and marked so, and most triggers ignore free casts and the pulses of zones and statuses. A chain stops at four steps deep, at 48 triggered actions from one cast and at 24 for one player in one tick. Everything triggered waits for the end of the tick.
- **Enemies** (the author's own system): one **Kind** (construct, living, undead, elemental) with immunities; any number of **Types** whose resistances add up; a **Species** with behaviour. Resistance is a percentage, negative is a weakness.
- **The break:** every enemy has a meter worth 25% of its health by default, filled by damage dealt, a weakness counting extra. When it fills, the hit that filled it lands normally; then for 5 seconds every resistance is halved and every weakness doubled, and immunities can be pierced. Another break cannot begin for 5 seconds after. Every hit of a staff spell counts for the enchantment's break effect, zones and minions included; a break effect never sets off another. Physical resistance never passes 99%.
- **Scale:** an iron sword deals about 10 damage a second. In the slice, small enemies have 12 to 20 health and a tough one 60; a workhorse bolt deals 6 with 12 charges, a strong line 10 with 6 charges.
- **Several players** can fight one enemy, and statuses from different players add up.

**Where the builds must hold up.** Three places he has asked for, each wanting something different: dungeons "designed to counter different playstyles"; "late-game towers that are solo only, designed to test the versatility of a player's build"; and the open world beside friends, one of whom is new to the game and is not playing to win.

## What the output must hold

One document, all of it under the reply's first heading (put the work itself there; use the other headings for what you chose to emphasise, what you assumed, and a short summary).

1. **The seams.** A page: where this design is most likely to break, found by looking at the parts together, not one at a time. For each, why, and how bad. Say plainly which parts of the design you think are strong and which are weak, and whether any part has one right answer whatever the build.
2. **The ten builds.** For each:
   - a working name and **the fantasy** in one or two sentences: what this player wants to feel;
   - **the full loadout:** frame, wood, four gems with the spell each was cut into, four glyphs with what each does to its spell, the enchantment's break effect, and the curios by source and result. Invent them as needed, each with the number it would carry;
   - **the break attempt:** how this player means to ruin the game with it, step by step, and the arithmetic under the rules above: one target, a crowd, and how long a full set of charges lasts. Say where a rule above already stops it;
   - **the limits:** component by component, the exact wording or number that holds it, and why the fantasy survives. Say which limit you would reach for first and what you rejected;
   - **what beats it:** the dungeon or enemy it dreads, and how it does in a solo tower;
   - **its numbers after the limits,** on the same three measures for all ten.
3. **The ten side by side.** One table on those three measures and on how each fares in a counter-dungeon, a tower and a group. Say which are still too strong or too weak after your limits, and by how much. Two or three of the ten should be played together as a group, where their parts multiply each other.
4. **The rules of authoring.** What the ten teach, as short rules the author can apply to the next hundred parts: for frames, woods, gems, glyphs, enchantments, sources and results each. This is the part he will keep. Where a rule needs the engine to enforce it, say so, and what it would enforce.
5. **What you would change in the design itself,** if anything, openly: "this asks to change X, because Y", with what is lost.
6. **What you could not settle on paper,** and what only play would show.

**Spread.** Between them the ten should use all four schools and all eight elements, at least two summoners of different kinds, one build that hardly casts at all, one that lives on breaks, one that lives on curios alone, one made for a group, and one that looks bad on paper and is not. No two should break the game the same way.

## Bounds

- On paper only: no code, no data files, no change to anything in the repository. Read nothing outside the repository if your tools would need a permission prompt to do so: a run that cannot be asked is stopped at the first such read and loses everything.
- The author knows Rift Wizard well and named it. Learn from how such games hold balance; copy no names, text, spell or item lists, or numbers from it or any other game. If a point rests on another game, name the game, and give an address or mark it unsourced.
- Names of spells, parts and builds are working labels, his to change. Invent no Minecraft item or creature IDs; if you name a creature, take it from `reference/dumps/`.
- Earlier work you may read for tone and depth, not to repeat: `prototypes/magic/alchemy-guard-gemini.md` and `prototypes/magic/enemy-design-gemini.md`.
- He judges how things feel himself: don't hand him questions about feel. Pick the number, say why, and mark it as a default.
- Plain words, for a reader on a phone between other things: short paragraphs, every term explained once, tables only where they are clearer. Check every sum: he will use them. Ten honest builds with sound arithmetic matter more than length.
