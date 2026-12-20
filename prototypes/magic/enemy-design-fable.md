# Cantrip: three mechanical approaches to enemies (the Fable answer)

Written 2026-12-13 by Claude Code (claude-fable-5-2, max effort) for backlog item B-159, second round, answering `prototypes/magic/enemy-design-brief.md` alone, without sight of the Gemini run. Paper only: nothing here is built or decided.

The four stages are in the author's order: the problem, the titles, what they found, three proposals. Then the three compared, and what I could not source.

**The three proposals, one line each:**

1. **Marks.** A spell's element leaves a mark on what it hits, and another element spends that mark. Weakness is something the player makes, in order, in the fight.
2. **Guard.** A dangerous creature holds a small count of guard. Only the right kind of hit takes guard off. At zero it is broken open for a few seconds. Weakness is a window the player earns.
3. **Bans.** A fae creature lives under a ban, an old rule about light, water, iron, thresholds or being seen. Break the ban and it is exposed. Weakness is in the world, and anyone can bring it.

---

# Stage 1. The problem, defined

## What kind of problem this is

It is not "which element beats which creature". That is one family of answers.

The problem underneath is this: **a player locks in a build before the fight, from many small parts, and the enemy must make that choice matter without ever making it a dead end.**

I will call it the **locked build problem**. In full:

> The player assembles a build from many modular parts and commits to it before knowing exactly what they will meet. Enemies must differ in ways that make builds differ in worth, or building is decoration. But the build cannot be changed in the field, so an enemy that refuses a build outright ends the session, and an enemy with one right answer turns building into looking things up. And the set of enemies and parts keeps growing, so whatever rule joins them must stay small enough to learn.

Three things make it this problem and not a simpler one.

- **Commitment comes before information.** The staff is set at a workstation. The enemy is met later, somewhere else.
- **The parts multiply.** Spells, a gem per spell, trinkets, a frame, an inscription. Nobody can balance every build against every enemy by hand, so the rule has to do it.
- **It never stops growing.** Creatures and spells are data and will be added for years. A rule that needs a new row and a new column per addition dies of its own chart.

## What makes it hard here

Cantrip adds four things most games with this problem do not have all at once.

- **Real time.** A player cannot stop to read a table. Whatever the enemy's nature is, it must be readable in a second or two, or it is only learnable by dying.
- **An open world and set places together.** A dungeon can announce what it holds and be built as a puzzle. A forest at night cannot. The same rule has to work in both.
- **Other people.** A friend's spell lands on the same creature. A system that rewards one player's plan can be wrecked, or made trivial, by a second player.
- **Other systems.** Swords, gases, machines and pets share the world. Magic is one way to hurt a thing among several, and the author's audience includes someone who will never build a staff.

And one that is the author's own choice, and a good one: **no fallback.** At zero charges a caster has nothing. So every wasted cast is a real cost, and "the wrong build is slower" already means "the wrong build may not finish".

## The tensions, stated exactly

Each is a pair where more of one costs some of the other. A good answer does not pick a side. It finds the place where both hold.

| # | Tension | The failure on each side |
|---|---|---|
| T1 | **Builds must differ in worth** against **no build may be refused** | Too little: every staff works everywhere and building is cosmetic. Too much: a locked staff meets a wall and the player walks home. |
| T2 | **Commitment** against **being stuck** | If changing is free, nothing was chosen. If it is costly and the cost falls on someone who could not have known, it is a punishment, not a choice. |
| T3 | **A counter the player can see** against **a counter the player must already know** | Seen: fair, but shallow if it is only "match the colour". Known: deep for the veteran, a wiki for everyone else. |
| T4 | **Depth** against **reading it in real time** | A rich rule set nobody can run in their head at speed is played by habit, not by thought. |
| T5 | **Many kinds of enemy** against **a rule set small enough to learn** | Every new creature a special case, or every creature the same creature in a new skin. |
| T6 | **The specialist** against **the generalist** | If matching always wins, carry one of everything. If depth always wins, the enemy's nature never mattered. |
| T7 | **Preparation** against **play in the moment** | All preparation: the fight is decided at the workstation. All moment: the build is decoration again. |
| T8 | **One player's plan** against **a shared fight** | A system tuned for one mind can be broken by a helper, or solved by simply bringing four people with four colours. |
| T9 | **Things that combine** against **numbers that stay bounded** | No combinations: no discovery. Free combinations: one loadout that deletes the game. |

## What a good answer must provide

Eight things. I hold the three proposals to these at the end.

1. **A reason to build differently** for different enemies and places, large enough to feel.
2. **A way through for the wrong build**, that costs effort or wit and not a walk home.
3. **Something to do in the fight** that a better player does better. Not only something to have brought.
4. **A tell.** What matters about a creature can be read from it, or learned once and kept.
5. **A small rule.** New creatures and spells plug into it. It does not grow a chart.
6. **Fair to a second player**, and better with one, without needing one.
7. **Bounded.** Its best case cannot run away.
8. **It still makes sense standing in a meadow**, not only in a dungeon built for it.

## The test for picking titles

A game has had this problem if it answers yes to the first four, and it is a closer match for each of the last three.

1. **Is the build made of many modular parts, with many builds meant to be good?**
2. **Is it committed before the encounter, and costly or impossible to change during it?**
3. **Do enemies differ by nature in ways that change which builds work**, not only by having more health?
4. **Did its makers have to guard against both failures**: the one build that answers everything, and the build that is simply refused?
5. *Closer if:* content was added for years under the same rule.
6. *Closer if:* it is played in real time.
7. *Closer if:* other players share the fight.

A game with elements but no commitment fails the test. A game with no elements at all can pass it.

---

# Stage 2. The titles

Fourteen chosen beside the reference game, in five families, so that no proposal rests on one game or one genre. Then seven turned down, with the reason.

"Q1 to Q7" are the test's questions. "Part" means the game meets it in a weaker form.

## Chosen

| Title | Family | Q1 parts | Q2 locked | Q3 nature | Q4 both failures | Q5 years | Q6 real time | Q7 shared |
|---|---|---|---|---|---|---|---|---|
| Rift Wizard (required) | resistance chart | yes | yes, per level | yes | yes | yes | no | no |
| Diablo II | resistance chart | yes | yes, near permanent | yes | yes, famously | yes | yes | yes |
| Path of Exile | resistance chart | yes | yes | yes | yes | yes | yes | yes |
| Warframe | chart, then simplified | yes | yes, per mission | yes | yes | yes | yes | yes |
| Fatshark's co-op games (Vermintide 2, Darktide) | armour classes | yes | yes, per mission | yes | part | yes | yes | yes |
| Monster Hunter | body and build-up | yes | yes, per hunt | yes | yes | yes | yes | yes |
| Deep Rock Galactic | body and build-up | yes | yes, per mission | yes | part | yes | yes | yes |
| Genshin Impact | weakness you make | yes | part: four characters swap freely | yes | part | yes | yes | yes |
| Divinity: Original Sin 2 | weakness you make | yes | part | yes | yes, by failing one | no | no | yes |
| Shin Megami Tensei and Persona | weakness as tempo | yes | part | yes | yes | yes | no | no |
| Octopath Traveler | weakness as tempo | part | part | yes | part | part | no | no |
| Guild Wars (the first) | locked bar | yes | yes, at the town gate | yes | yes | yes | yes | yes |
| Destiny 2 | lock and key | yes | yes, in hard content | yes | yes, and reversed | yes | yes | yes |
| Slay the Spire | enemies that test a style | yes | part: built during the run | yes | yes | part | no | no |
| Magic: The Gathering | tabletop: hard counters | yes | yes, between games | yes | yes, over decades | yes | no | yes |

**Why each, in a line, and where it does not match:**

- **Rift Wizard.** The author's model. Its charges, tags and resistances are already Cantrip's. *Mismatch:* turns, tiles, and a level you pick after seeing what is in it.
- **Diablo II.** The best-known case of the "refused build" failure, in real time, with a fix shipped twenty years later. *Mismatch:* a party or a hireling can carry a second damage type.
- **Path of Exile.** The same genre answering the same failure the other way, and a recent, public case of enemy modifiers going wrong. *Mismatch:* builds are far deeper than a four-spell staff.
- **Warframe.** Ran a large chart for eleven years in real-time co-op, then cut it down and said why. *Mismatch:* power levels far above Cantrip's.
- **Fatshark's games.** No elements at all. What an enemy is decides which *kind of attack* works. *Mismatch:* I found no developer reasoning, only the rules.
- **Monster Hunter.** Gear is locked for the hunt, and the enemy's nature is its body: where and when you hit matters more than with what. *Mismatch:* one big monster, not mixed groups.
- **Deep Rock Galactic.** Loadout locked for the mission, mixed swarms, weakness by armour, weak point and temperature. The mission's conditions are shown before you commit. *Mismatch:* four fixed classes share the work.
- **Genshin Impact.** Real time, open world and set challenges, years of additions. Weakness is a state you put on the enemy and then use. *Mismatch:* you carry four elements and swap at will, so commitment is weak.
- **Divinity: Original Sin 2.** A clear and admitted failure of this problem in co-op: its two armour bars pushed whole parties into one damage kind. *Mismatch:* turn-based.
- **Shin Megami Tensei and Persona.** Weakness pays in extra actions, not bigger numbers, and has an "absorb" state like Cantrip's healing above 100. *Mismatch:* turn-based, and party members swap.
- **Octopath Traveler.** Weakness is a count of hits, not a percentage, close to Cantrip's wards. *Mismatch:* turn-based, small build space.
- **Guild Wars.** The closest match for Cantrip's lock: eight skills from hundreds, fixed when you leave town. *Mismatch:* its enemy design is the part I could source least.
- **Destiny 2.** Built two lock-and-key enemy systems in a shared real-time world, then walked both back, with stated reasons. *Mismatch:* guns, not spells, and the reasons reached me through the press.
- **Slay the Spire.** Its enemies test a *style of play*, not a damage type, and its makers said so. *Mismatch:* the build is drafted during the run.
- **Magic: The Gathering.** Thirty years of adding parts under one rule set, with public designer writing on why hard counters were pulled back. *Mismatch:* a duel between two builds, not a build against a world.

## Turned down

The reasons here are my judgement of each game from general knowledge. None carries a proposal.

| Title | Why not |
|---|---|
| Pokémon | It is the chart itself, and round one already resembled it. It also fails Q2: the party of six swaps in the fight, so the "locked build" is really six builds. |
| Dungeons & Dragons, 5th edition | A person runs the enemies and fixes a bad match by hand. It never had to solve Q4 by rule. |
| Hades | The build is assembled during the run from what is offered, and enemies differ by armour and pattern more than by which build works. |
| Elden Ring and its kin | A fair match, but what it would add (build-up meters, breaking a stance) is covered by Monster Hunter and Octopath, with better sources. |
| Noita | The closest of all on modular spell parts. But its enemies rarely differ in ways that pick between wands, so it has little to say on the enemy side. |
| Borderlands | Colour matching in its plainest form: three elements against three bar types. It is the shallow end of what Destiny 2 tried. |
| Warcraft III | The origin of "attack type against armour type". But an army is rebuilt during the match, so nothing is locked. One sourced note sits under the armour-class family below. |

---

# Stage 3. What they found

For each title: the mechanism, what it solved, what it cost, what changed, and what carries to Cantrip. Sources are numbered per title and listed under it.

A claim marked **(summary only)** was seen in a search result's summary, not on the opened page. A claim marked **(unsourced)** is from general knowledge and carries no proposal by itself.

## 3.1 Rift Wizard

**Mechanism.** Every creature has a resistance per damage type, as a percentage. 100 is immunity and −100 is double damage [1]. Kinds of creature fill in default resistances the creature has not set itself [L]. Separately, a creature can hold **shields**: each stops one whole hit of any size, to a cap of 20 [2][L].

**How it shapes builds.**

- Immunity is common. In the installed game's creature file, about a third of all the resistance values written are exactly 100, and weaknesses are far rarer than resistances [L]. A one-element wizard meets walls often.
- The community's answer is a second damage type. One guide's example is upgrading a big spell so it also deals two more types, to cover what resists the first three [3].
- Shields beat single huge hits and lose to many small hits or chains [3]. A hit the creature is immune to does **not** remove a shield [2].
- Lowering a resistance exists but is weak unless built around [3].

**What makes walls fair there.** The exits of each level show what the next level holds, the player can step in to look and step back, and can reroll the exits once [1]. Guides say most deaths are avoided by choosing a level the build can handle [3]. Later levels get harder by fielding modified creatures and rarer kinds, with the modifier shown in the name [1].

**What changed.** The second game made the reroll free and stopped "redealt" damage from getting round an immunity [1]. No reason from the developer was found.

**The developer's intent.** In one interview the game is called a "traditional roguelike wizard combat simulator" in which aggressive enemies test the build and little is hidden [4]. Nothing was found on why resistances or shields are as they are.

**Carries over:** the chart only works because the player *sees the enemy and then chooses the fight*. Shields as a count are a second, separate defence that asks for a different shape of spell, not a different element.

**Does not carry:** Cantrip's open world has no exits to preview. Without that, walls this common would be the "refused build" failure.

Sources: [L] the installed game's own files, read 2026-12-13 (`Level.py`, the default-resistance and shield rules; counts taken from `Monsters.py`); and `reference/research/2026-12-11-rift-wizard-mechanics.md`. [1] A community mechanics guide for the second game: https://steamcommunity.com/sharedfiles/filedetails/?id=3366723317 [2] A reply on the game's Steam discussions from an account marked as a developer: https://steamcommunity.com/app/1271280/discussions/0/3082130597031487637/ [3] A community strategy guide: https://steamcommunity.com/sharedfiles/filedetails/?id=2374902713 [4] Interview: https://rogueliker.com/rift-wizard-3-announcement-interview/

*Not used:* a content site's counts of how many late creatures resist each type (https://www.gamebrief.net/blog/rift-wizard-3-late-game-advanced-guide-2026). Its numbers come from its own script and it has retracted earlier claims.

## 3.2 Diablo II

**Mechanism.** On the hardest difficulty, a monster at 100% resistance or more is immune. Two skills can lower a monster's resistance, but against an immune monster they work at one fifth strength, so many immunities cannot be broken at all. Plain "minus enemy resistance" gear cannot break one [1].

**What it cost.** A character built on one damage type meets monsters it cannot hurt. The standing answers were a second damage type, a hireling carrying the breaking aura, or avoiding those areas [1].

**What changed, and why.** In 2022 the remaster added six charms. Each sets an immune monster's resistance to that type to 95%, before other reductions, at the price of a large cut to the wearer's own resistance to it [1][2]. The makers' stated reason: few builds could overcome immunities, so many could not use the new end-game areas, and the charms were to "promote increased class build diversity" [2]. The charm works only for its wearer, not for the party or hirelings [3]. A later patch stopped one class's passive from stacking too well with a broken immunity [1].

**Carries over:**

- A wall that lasts twenty years gets replaced by a *steep slope with a price*. 95% is still twenty times the casts. It turns "cannot" into "can, badly, and you paid for it".
- The price was paid on the player's own defence, not in damage. That is a design lever round one never used.

**Does not carry:** the charm is found by grinding. Cantrip's equivalent would have to be a choice at the workstation.

Sources: [1] https://maxroll.gg/d2/resources/immunities [2] The makers' own patch post: https://news.blizzard.com/en-us/article/23816418/diablo-ii-resurrected-ptr-2-5terror-zones-now-live [3] https://maxroll.gg/d2/news/sunder-charms-in-patch-2-5

*Unsourced:* that the third game dropped immunities by design. Only fan pages say so.

## 3.3 Path of Exile

**Mechanism.** Two things are sourced.

- **Status effects scale with the size of the hit against the monster's toughness.** Each monster has a threshold, usually its full life. A hit's chill or shock is as strong as the hit is large against that threshold, and a hit too small to freeze adds to a build-up counter instead [1] (the sources mix the first and second game).
- **Three separate ways to lower resistance**, applied in a fixed order: a state put on the enemy, a curse, and the attacker's own piercing. Stronger monsters take less of the first [2] (second game's wording).

**The failure it shows.** In 2022 its rare monsters were given modifiers that each bundled several effects under a themed name. The makers' own account of what was wrong: unclear names, bundled effects, fights too complicated to read, and rewards tied to particular modifiers [3][4]. Along the way they cut the modifiers' resistance bonuses and said defensive modifiers had been too punishing to particular builds [5]. The replacement was **single-purpose modifiers with plain descriptive names** [3][4].

**The other failure it lives with.** Some area modifiers stop a build from working at all (no life recovery, for one). The only remedy is to skip or reroll the area, and players ask for a way to play through instead [6].

**Carries over:**

- One modifier, one effect, a name that says it. This is the strongest single finding for tension T4.
- A status that must be *earned by the size of the hit* scales by itself as creatures get tougher. No table.
- "Skip it" is not a way through.

**Does not carry:** its depth of defence layers. Four spells cannot carry three kinds of resistance-lowering.

Sources: [1] https://www.poe2wiki.net/wiki/Elemental_Ailments [2] https://mobalytics.gg/poe-2/guides/resistances and https://www.poe2wiki.net/wiki/Exposure [3] The makers' post: https://www.pathofexile.com/forum/view-thread/3322245 [4] https://www.gamesear.com/news/path-of-exile-update-3-20-making-rare-monsters-rewarding-easier-to-understand-less-hectic-to-fight [5] https://www.pathofexile.com/forum/view-thread/3299347 [6] https://maxroll.gg/poe/getting-started/how-to-roll-maps and https://pathofexile.com/forum/view-thread/3583510

*Unsourced:* that the first game caps monster resistance below immunity on purpose. The wiki that would say so refused the fetch.

## 3.4 Warframe

**Mechanism, 2013 to 2024.** Three physical damage types, four elements that combine in pairs into six more, and thirteen kinds of flesh and armour, each with its own table of weakness and resistance to each type [1][2].

**What it cost,** in the makers' own later words: players had to memorise each enemy's health type and its table. Armour was close to all or nothing: stripping it fully felt compulsory at high levels [3].

**What changed, 2024.** The thirteen types became four layers. Weakness now belongs to the **faction**, not the body: each faction has two types it is weak to, shown on the mission map as "suggested damage". A weakness is ×1.5 and a resistance ×0.5. Armour got a ceiling and a floor, and the formula changed so that stripping part of it is worth doing [3][1].

**Carries over:**

- After eleven years, a large per-body chart was replaced by **one fact per faction, shown before the mission**. That is tension T5 and T3 answered by the people who had the data.
- All or nothing defences make one strategy compulsory. A defence should be worth removing in part.
- Modest numbers: ×1.5 and ×0.5.

**Does not carry:** nothing much. This is the closest thing to a controlled experiment on round one's tables.

Sources: [1] https://wiki.warframe.com/w/Damage and https://wiki.warframe.com/w/Damage_2.0 [2] https://www.warframe.com/en/news/179 [3] The makers' patch notes: https://www.warframe.com/patch-notes/pc/36-0-0

## 3.5 Fatshark's co-op games

**Mechanism.** Enemies have an **armour class**, not an element. In the older game, many attacks do nothing at all to an armoured enemy; a heavy attack, a headshot or a critical hit gets through [1]. One enemy can be armoured in one place and not another [1]. Each attack has separate numbers for damage to flesh, damage to armour, how hard it staggers, and how many bodies it cuts through; patches change these one by one [2]. The newer game has six classes and gives each weapon a share of its damage against each [3] (summary only for the class list).

**What it solved.** No developer statement was found. The effect, read from the guides: weapons differ in *what they are for* (crowds, armour, big targets), so a team covers roles.

**What it cost.** The rules were not shown in the game. One guide tells players to test on a practice dummy [1]; players built outside spreadsheets [4] (not opened). Sources even disagree on which enemies are in which class [5].

**The RTS root.** Each unit has an attack type and an armour type, and the pair sets a multiplier [6] (figures seen in summary only).

**Carries over:**

- A weakness can be about **the shape of the hit** (heavy or light, one target or many, where it lands) and need no elements.
- Stagger as its own axis: a hit can matter by *stopping* a creature, apart from hurting it.
- If the rule is hidden, players leave the game to learn it. That is the cost side of T3.

**Does not carry:** melee timing. And with no developer reasoning found, this family informs but does not anchor.

Sources: [1] https://www.magicgameworld.com/warhammer-vermintide-2-dealing-with-armored-super-armored-enemies/ [2] Patch notes as mirrored: https://devtrackers.gg/vermintide2/p/982b330f-patch-3-1-balance-update and https://devtrackers.gg/darktide/p/ea8ef650-june-update-early-balance-look [3] https://www.gamerguides.com/warhammer-40000-darktide/guide/enemies/enemy-types/darktide-unyielding-enemies-explained [4] https://docs.google.com/spreadsheets/d/1WHSgYThsolCPC_wfBlgTSxWiNsUjDHK-Of6-UKHwPwg/edit [5] https://steamcommunity.com/app/1361210/discussions/0/3824163235268992057 [6] https://warcraft.wiki.gg/wiki/Warcraft_III_armor_and_attack_types

## 3.6 Monster Hunter

**Mechanism.**

- **Each body part has its own value for each kind of damage** [1] (summary only). Element damage is worked out apart from the weapon's main damage, on its own lower scale, so a wrong element still adds a little while the main damage does the work [1] (summary only; the "so that" is partly my reading).
- **Status build-up.** Poison, sleep and the like fill a hidden meter. When it fills the status triggers, and the meter needed next time is higher, up to a cap [2] (summary only).
- **Wounds, in the newest game.** Repeated hits on one part open a wound. A special strike on a wound deals heavy damage and often knocks the monster down [3]. Wounds are shared: any hunter may use one a teammate opened [4].

**What changed, and why.** An earlier game had a tool that made a part weak for a while. Players found it stiff, and tougher monsters made it feel compulsory, something to redo every minute [5]. Later games dropped it [5]. The newest game's wounds come from *ordinary attacks*, with no separate chore; its directors describe the aiming mode around them as "more options for a more diverse player base" [6].

**Carries over:**

- A weakness the player makes must come **from playing normally**, or it becomes upkeep. This is the main caution for any "set up, then exploit" design.
- A threshold that rises each time stops the same trick from looping (T9).
- A made weakness should be usable by a friend (T8).

**Does not carry:** body parts. A Minecraft creature is one box.

Sources: [1] https://mhworld.kiranico.com/guide/damage and https://gamestegy.com/post/monster-hunter-world-iceborne/275/hit-zone-values.-how-do-they-work [2] https://monsterhunterwiki.org/wiki/Template:MHWildsStatusData [3] https://comicbook.com/gaming/news/monster-hunter-mh-wilds-wounds-mechanic [4] https://kotaku.com/monster-hunter-wilds-wounds-hunter-mode-solo-co-op-1851771276 [5] https://mein-mmo.de/en/a-useful-feature-in-monster-hunter-has-been-ruining-my-gaming-enjoyment-for-years-its-finally-gone-in-the-sequel,1202959 [6] https://gamingbolt.com/?p=590460

*Thin:* the hit-zone and build-up rules rest on summaries; the wiki pages refused the fetch. The wound findings rest on opened pages. *Unsourced:* that gear is locked once the hunt starts, and that the field notes record weaknesses.

## 3.7 Deep Rock Galactic

**Mechanism.**

- **Armour in three grades.** Light armour cuts damage a little and breaks. Heavy armour stops direct hits until its plates break. Unbreakable armour stops everything, and needs an area hit or an unarmoured spot. Area damage is not reduced by armour. Damage over time ignores it. Breaking a plate can uncover a weak point [1].
- **Weak points** multiply direct damage. Area and lingering damage mostly cannot use them [2].
- **Temperature.** Heat fills a meter until the creature burns; cold slows it, then freezes it. A frozen creature takes triple damage from direct single-target hits (bosses much less). Heating a frozen creature, or cooling a burning one, deals a burst. Each creature has one number for how fast its meter moves [3].
- **The mission board** shows each mission's hazards before the team commits. There is always a choice without any [4].

**What it solved.** No developer statement on enemies. One of its makers said they "have not spent a ton of time on the class balance aspect", it being co-op [5].

**What it cost.** Direct, area and lingering damage each follow different rules, and the wiki itself says matchups need tables cross-read [2].

**Carries over:**

- **Every shape of damage has a job.** Direct hits want weak points. Area ignores armour. Lingering damage ignores armour and weak points both. No shape is refused; each is best somewhere.
- A meter the player fills, with a strong payoff at the end, and a second payoff for crossing it with the opposite. One number per creature tunes it.
- A place tells you its hazards first, and there is always a plain option.

**Does not carry:** four classes built to cover each other.

Sources: [1] https://deeprockgalactic.wiki.gg/wiki/Creature_Armor [2] https://deeprockgalactic.wiki.gg/wiki/Weakpoint [3] https://deeprockgalactic.wiki.gg/wiki/Temperature [4] https://deeprockgalactic.wiki.gg/wiki/Anomaly [5] https://gamingbolt.com/deep-rock-galactic-interview-heigh-ho-off-to-plunder-we-go

## 3.8 Genshin Impact

**Mechanism.** An element that hits leaves an **aura** on the target, with an amount that drains over time. A second element uses up some of the aura and causes a reaction; which reaction depends on the pair, and how much aura it eats depends on the pair and the order [1]. One reaction lowers the target's resistance to physical damage by 40% for a time [2]. One gear set lowers resistance to whatever element was just spread [3] (summary only).

**What it cost.** The amounts and drain rates are not shown in the game. The community worked them out and needs formulas to state them [1].

**What changed.** A seventh element was added to the live game in 2022 with new reactions. Its designers said they had not found a mechanic they were happy with until the new region's design gave it links to three existing elements [4], and that they wanted each reaction tied to an everyday phenomenon [5] (summary only).

**Carries over:**

- Weakness as a state the player applies and then uses makes the *order of casts* the skill.
- A new element can join a live rule set if it arrives with a few links, not a full row and column.
- Reactions people can guess from everyday sense need no chart.

**Does not carry:** hidden amounts. In a game where the staff is locked and charges are scarce, the player must see the state.

Sources: [1] https://library.keqingmains.com/combat-mechanics/elemental-effects/elemental-gauge-theory [2] https://genshinimpact.wiki.fextralife.com/Superconduct [3] https://www.icy-veins.com/genshin-impact/artifacts/15002 [4] https://comicbook.com/gaming/news/genshin-impact-sumeru-dendro-mihoyo [5] https://www.sportskeeda.com/esports/genshin-impact-3-0-bloom-catalyze-burning-reactions-explained

*Unsourced:* its enemy shields that only some elements strip, and creatures immune to their own element.

## 3.9 Divinity: Original Sin 2

**Mechanism.** Every creature has two armour bars. While the physical bar holds, physical statuses (knocked down, crippled) cannot land. While the magic bar holds, magical ones (burning, stunned) cannot [1]. A resistance above 100 turns damage into healing: the wiki's example is 180, healing 80% of the hit [1]. That is the rule the author chose for Cantrip.

**What it cost.** Players found that a party mixing physical and magical damage wears down two bars where a single-kind party wears down one, so parties specialised [3] (a player's account). The studio defended it at first: its head said some players disliked it because a tactic from the first game no longer worked [2] (as summarised by the fetch). In 2026 the studio said its next game drops the two bars, the report adding that the old design pushed players toward a single damage type [4] (a secondary report of a public question session).

**Carries over:**

- **The clearest warning for co-op in this whole survey.** If two players' damage fills *separate* meters, they are working against each other. Whatever a team builds toward must be **one shared thing**.
- Gating statuses behind a defence is strong and readable. The mistake was two gates.
- Healing above 100 has shipped before, and worked as flavour (the dead healed by poison).

**Does not carry:** surfaces on the ground. I could not source them, though the pack's gases are a cousin.

Sources: [1] https://divinityoriginalsin2.wiki.fextralife.com/Defenses and https://dos2.wiki/wiki/Armour [2] http://www.gamebanshee.com/kdp84 [3] https://steamcommunity.com/app/435150/discussions/0/1734338354738887877 [4] https://www.techporn.ph/larian-reveals-new-divinity-project-details-ama/

## 3.10 Shin Megami Tensei and Persona

**Mechanism.** Each side's turn is a row of action icons. Hitting a weakness uses only half an icon, so the side acts more. A blocked or missed attack costs extra icons. An attack the enemy **absorbs** forfeits all the attacker's remaining actions. Enemies play by the same rule against the party [1][2]. In Persona, hitting a weakness knocks the enemy down and grants another action; with every enemy down the party may make one joint attack [3].

**What it solved.** The team wanted fights less sedate than earlier turn-based ones. The first idea was a meter that lengthened a side's turn when a weakness was exposed [1].

**What changed.** During design they added a second meter so that **enemies would adapt to overused attacks**, then cut it because it cluttered the screen [1]. Persona made repeat knock-downs not chain: only the first counts [2].

**What it cost.** One analyst argues the system is complicated enough to crowd out other mechanics [2] (opinion).

**Carries over:**

- Weakness can pay in **tempo** and not in damage. In Cantrip the nearest thing to an action is a charge, a cooldown, or the half-second of recovery.
- The mistake is punished as hard as the match is rewarded. That is what makes it knowledge worth having.
- A reward that cannot chain off itself stays bounded.
- "Enemies adapt to what you overuse" was tried by its makers and cut for clutter.

**Does not carry:** symmetric rules. Cantrip's players cannot be healed by an element, by the author's ruling.

Sources: [1] https://en.wikipedia.org/wiki/Shin_Megami_Tensei_III:_Nocturne [2] https://www.gamedeveloper.com/design/the-evolution-of-a-mechanic [3] https://en.wikipedia.org/wiki/Persona_3

## 3.11 Octopath Traveler

**Mechanism.** Each enemy shows a number of shield points and has a set of weaknesses among weapon kinds and elements. **Each hit with a weakness removes one point, whatever its damage.** At zero the enemy is Broken: it loses its next turn and takes more damage. When it recovers it acts first, so it cannot be held down [1]. Later games' bosses change their weaknesses during the fight or come back with more points each time [2] (summary only).

**What it solved.** The makers said a plain turn-based fight "wouldn't be turning any heads", and that the count is shown so players can plan [3].

**Carries over:**

- **A weakness as a count is readable at a glance** and makes many small hits worth something that one big hit is not. Cantrip's wards are already this, turned round.
- Break is one shared state: everyone's matching hits count toward it, and everyone benefits. The opposite of Divinity's two bars.
- The brake is built in: act first on recovery, and more points next time.

**Does not carry:** hidden weaknesses found by trying each. With scarce charges and no fallback, guessing costs too much.

Sources: [1] https://en.wikipedia.org/wiki/Octopath_Traveler [2] https://game8.co/games/Octopath-Traveler-0/archives/569792 [3] https://www.siliconera.com/project-octopath-traveler-developers-answer-project-started-troubles-developing-hd-2d/

*Related, thin:* a real-time relative fills a stagger gauge by meeting conditions particular to each enemy, shown by a scan (https://videogames.si.com/guides/ff7-rebirth-pressure-stagger-enemies, summary only).

## 3.12 Guild Wars

**Mechanism.** A player picks eight skills from hundreds, in town. Once they leave, those eight are all they have [1][2]. A lead designer compared it to a card game where no card is strictly better, so a bigger collection means more options, not more power [3].

**What changed.** A later campaign added computer-run party members whose skill bars the player sets, so one person can fill a missing role [4]. Critics said this cut the reason to group with people [4].

**Carries over:**

- The lock is fair when the party as a whole can cover a gap. Cantrip's nearest thing is a summon, a friend, or the world itself.
- "More parts, not more power" is the frame for adding spells for years.

**Does not carry, because unsourced:** how its areas were built around enemy groups, its conditions and their removal, its bonus damage against kinds of creature. The official wiki refused the fetch. I believe these are real and relevant, and I have not built on them.

Sources: [1] https://en.wikipedia.org/wiki/Guild_Wars [2] https://www.engadget.com/2008/06/27/understanding-guild-wars-gameplay/ [3] http://www.gamebanshee.com/k34w [4] https://www.engadget.com/2010/07/26/flameseeker-chronicles-heroes-ruined-guild-wars/

## 3.13 Destiny 2

**Mechanism, first form.** Two lock-and-key systems.

- A modifier that made enemy shields resist any element but their own [1].
- **Champions**: three kinds of elite, each needing one specific counter, at first available only from that season's list of weapon add-ons [2].

In the hardest activities the loadout is locked on entry [1].

**What it cost.** Players asked for the champion system to be reworked: the counters competed for add-on slots and the season's list dictated the loadout [3]. Of the shield modifier, the makers are reported as saying that varying damage types had been "pretty much a requirement", and that they wanted more freedom in builds [4] (summary only; the page refused the fetch). A second outlet agrees on the goal and argues the other side: the modifier had pushed players to try new weapons and rely on each other [5].

**What changed, 2023.** The shield modifier left hard content; non-matching damage against a shield became half, not near nothing [6] (summary only). Every subclass's own effects became champion counters [2][7]. And a new kind of modifier arrived: a **bonus** for bringing the favoured element, in place of a lock for not bringing it [1].

**Carries over:**

- A shared real-time game built "bring the key or fail" twice and withdrew both. The replacement was **reward the match, halve the mismatch, and let many things count as the key**.
- When only one item is the key, the key chooses the build and the player does not.
- The cost of the fix is real too: with no requirement, players stop varying. Something else must make variety worth it.

**Does not carry:** seasonal rotation.

Sources: [1] https://www.destinypedia.com/Modifier [2] https://www.destinypedia.com/Champion [3] https://www.dexerto.com/destiny/destiny-2-players-call-on-bungie-to-fix-champions-entire-system-needs-reworked-1641763/ [4] https://dotesports.com/?p=778595 [5] https://www.thegamer.com/destiny-2-match-game-shield-nightfall/ [6] https://www.bungie.net/7/en/News/article/buildcrafting [7] https://en.wikipedia.org/wiki/Destiny_2

## 3.14 Slay the Spire

**Mechanism.** Enemies test a way of playing.

- One early elite grows stronger each time the player plays a defensive card, so a slow, careful deck feeds it [1].
- One boss counts the cards played and, at a set number, ends the player's turn and grows stronger: a tax on long combination turns [2].
- The last boss hurts the player for every card played [3].
- One boss is a race: the deck needs a certain damage each turn by a deadline [4].
- **Artifact** is a count: each point cancels one weakening effect, with no percentage [3].

The map shows where the hard fights and rest stops are, so the player picks the risk [5].

**What it solved.** One of its two makers said they wanted a wide range of enemies that challenge strategies in different ways so that no single approach dominates [6] (paraphrase of the opened page). They also work to keep endless combinations "really rare", because those make the game trivial [7].

**What it cost.** The card-counting boss needed several patches to say which cards count [2]. Players argue over whether the early elite closes off some decks [8].

**Carries over:**

- An enemy's nature can test the **shape of the build** (fast or slow, one big hit or many, long chains or short) with no damage types at all. In Cantrip the shapes already exist as tags: bolt, line, area, zone, summon.
- A rule that counts the player's actions needs exceptions forever. Keep such rules few.

**Does not carry:** the player there adapts the deck between fights.

Sources: [1] https://slaythespire.wiki.gg/wiki/Gremlin_Nob [2] https://slaythespire.wiki.gg/wiki/Time_Eater [3] https://slaythespire.wiki.gg/wiki/Buffs [4] https://slaythespire.wiki.gg/wiki/Hexaghost [5] https://slaythespire.wiki.gg/wiki/Map_Locations [6] https://www.gamedeveloper.com/disciplines/road-to-the-igf-mega-crit-games-i-slay-the-spire-i- [7] https://gamedeveloper.com/design/how-i-slay-the-spire-i-s-devs-use-data-to-balance-their-roguelike-deck-builder [8] https://steamcommunity.com/app/646570/discussions/0/1745594817431674742/?ctp=3

## 3.15 Magic: The Gathering

**Mechanism.** "Protection from" a colour makes a creature immune to that colour's damage and targeting: a hard counter keyed to a tag [1]. Narrow "hate" cards wreck one kind of deck and are weak against the rest [2][3]. The format's answer for a committed deck is the **sideboard**: fifteen spare cards, swapped in between games of a match [2].

**What changed, and why.** Protection was moved out of the everyday keyword set in 2015; its lead designer later gave the reason as "its complexity" [4]. The newer keyword that replaced the untouchable kind makes the opponent *pay extra* to target the creature. The makers' own article says protection is "a bit heavy-handed", that feeling powerless is not fun, and that they do not need to switch an answer off so much as make it cost more [1]. The same article notes that more people now play single games, where there is no sideboard, so decks with little counterplay are less likely to be supported [1].

**Carries over:**

- Thirty years and the largest parts list in games arrive at the same place as Diablo II and Destiny 2: **replace immunity with a tax.**
- Hard counters were tolerable only while players could re-tool between games. Take the re-tooling away and they must go. Cantrip's open world is the single game with no sideboard.
- A small set of plain keywords carries thousands of parts.

**Does not carry:** two builds facing each other.

Sources: [1] https://magic.wizards.com/en/news/card-preview/introducing-ward-2021-03-25 [2] https://magic.wizards.com/en/articles/archive/making-magic/sideboarding-strategies-and-tactics-part-1-2013-08-29 [3] https://www.hipstersofthecoast.com/?p=106433 [4] https://magic.wizards.com/en/news/making-magic/deciduous-2022-03-28

## 3.16 What the fifteen agree on

Twelve findings, each from more than one title. The proposals cite them as F1 to F12.

| # | Finding | From |
|---|---|---|
| F1 | **Immunity gets replaced by a tax.** Three long-lived games each withdrew a hard "no" for a costly "yes". | Diablo II, Destiny 2, Magic |
| F2 | **Walls are only fair when the player sees the enemy first and can re-tool or choose.** | Rift Wizard, Magic, Deep Rock Galactic, Warframe |
| F3 | **Big per-enemy charts get cut down** to a fact or two per group, shown up front. | Warframe, Path of Exile |
| F4 | **One enemy trait, one effect, a plain name.** Bundles and hidden rules send players to a wiki. | Path of Exile, Fatshark's games, Genshin Impact |
| F5 | **A weakness can be a count**, not a percentage. It is read at a glance and favours many hits over one. | Octopath, Rift Wizard, Slay the Spire |
| F6 | **A weakness can be a state the player makes**, and then the order of play is the skill. | Genshin Impact, Deep Rock Galactic, Monster Hunter |
| F7 | **A made weakness must come from playing normally**, or it becomes upkeep. | Monster Hunter |
| F8 | **Whatever a team works toward must be one shared thing.** Separate meters set players against each other. | Divinity (failed), Octopath, Monster Hunter (worked) |
| F9 | **A reward that grows or loops needs a brake**: a rising threshold, acting first on recovery, no chaining. | Monster Hunter, Octopath, Persona, Slay the Spire |
| F10 | **An enemy can test the shape of a build**, not its element. | Slay the Spire, Deep Rock Galactic, Fatshark's games |
| F11 | **Reward the match and soften the mismatch.** But with no pressure at all, players stop varying. | Destiny 2, Warframe |
| F12 | **Weakness can pay in tempo**, and a mistake can cost tempo. | Shin Megami Tensei, Persona, Octopath |

---

# Stage 4. Three proposals

## How the three differ

Round one's six tables all put the weakness in the same place: **in a fixed entry for the creature**, found by knowing or looking it up. These three each put it somewhere else.

| | Where the weakness lives | Who or what makes it | The skill |
|---|---|---|---|
| **1. Marks** | In the creature's state, a few seconds long | The player's last few casts | Order and patience |
| **2. Guard** | In a count on the creature, shown | The right kind of hit, or a hit at the right moment | Timing and holding back |
| **3. Bans** | In the world around the creature | Light, water, iron, a bell, a watching eye; brought by anyone | Reading a place, choosing ground |

## Ground rules all three share

- **Every creature named is in the entity dump**, from an enabled mod. What I *say* each creature's nature is (that a wraith has no body, that a redcap is fae) is a proposal for the pack's data, not a claim about how its mod behaves. I did not read the mods' code for this. Plain facts about the base game's own creatures (the dead burn in daylight, an enderman is hurt by water) are from general knowledge of the game.
- **Numbers use the contract's test spells** (section 5.1): a Fire bolt of 6 with 12 charges, a Lightning line of 10 with 6, an Ice burst of 7 with 5, a Poison zone of 3 a pulse for 8 pulses, a minion hitting for 4.
- **No proposal uses a wall** except where the author has already ruled one (Poison's opt-out) or where the body is the element (a thing made of fire). That is finding F1, and it is the one piece of advice I would give whichever is chosen.
- **Names are working labels**, mine, and the author's to change.

---

## Proposal 1: Marks

### The mechanism

Every element leaves a **mark** on what it hits. A mark is a short status with a depth of one to three pips, shown on the creature. Hitting a marked creature with a **different** element **spends** the mark: the mark goes off, and how hard depends on its depth. Then the new element leaves its own mark.

So no creature is weak to Fire. A creature is weak to *whatever its current mark does when spent*, and the player put that mark there. The eight elements stop being eight columns in a chart and become eight things a fight can be made to do.

**The whole rule is eight facts**, one per element: what its mark does when another element spends it.

| Element | Its mark | When spent, the mark... | What that is for |
|---|---|---|---|
| Fire | Scorched | flares: Fire damage to everything within 2 blocks | crowds |
| Lightning | Charged | arcs: the spending hit repeats, weaker, on the nearest others | crowds in a line or cluster |
| Ice | Rimed | shatters: the creature is held still, and the spending hit lands harder | one tough thing; things that will not hold still |
| Poison | Sickened | comes due: a lump of Poison damage, and no healing for a while | things that mend themselves |
| Dark | Dread | breaks its nerve: it cannot attack for a moment | staying alive |
| Holy | Judged | mends the spender: a little health, and a ward at full depth | staying alive |
| Arcane | Unbound | opens it: the spending hit ignores the creature's resistance | walls |
| Physical | Staggered | knocks it off its feet: the spending hit ignores armour and interrupts what the creature was doing | armour; casters |

**Depth pays more than it costs.** One pip is a little, two is three times that, three is six times. A depth-three spend is worth about one extra cast of a strong spell. So hitting back and forth, Fire then Ice then Fire, works but pays small change. Building three pips and then spending pays well. Marks fade after about eight seconds unless renewed, so patience has a clock on it.

**Five small rules keep it honest.**

1. One mark at a time on a creature. A new element spends the old mark and leaves its own.
2. One cast deepens a mark on a given creature by one pip at most, however many bolts it has.
3. A single-element caster is not shut out: a mark at three pips, hit a fourth time by its own element, goes off at the two-pip strength. Slower and weaker, but it works.
4. Only a player's paid cast spends a mark. Zones, lingering damage and minions **leave** marks but never spend them. Triggered hits do neither.
5. What a mark does when spent is itself a triggered effect: it cannot leave or spend marks. Nothing chains.

### How it treats the five

- **Enemy types.** A kind is defined by **which marks it cannot bear and which it bears deeply.** A thing with no blood refuses Sickened. A thing with no mind refuses Dread. A thing with no body refuses Staggered. A thing of fire refuses Scorched. And some kinds hold one mark to five pips, where the payoff is larger: that is a weakness, and it still has to be built.
- **Tags.** The kinds are tags, as now. Each is a plain look with one effect: "bloodless: cannot be Sickened" (F4).
- **Resistances.** The percentage engine stays exactly as built, but the pack's data uses it sparingly. "Refuses a mark" is the common, soft form of resistance: the element still hurts in full. It only cannot set anything up.
- **Weaknesses.** Made, not found. The deep marks are the only standing ones.
- **Damage types.** All eight stay. Each gains an identity that is not a column: its mark.

### What it is built from

- **F6, from Genshin Impact, Deep Rock Galactic, Monster Hunter:** weakness as a state the player applies and then uses.
- **F7, from Monster Hunter:** the mark comes from ordinary hits. There is no separate "apply weakness" chore.
- **F3 and Genshin's seventh element:** a new element brings one mark and one payoff. No row, no column.
- **F1, from Diablo II and Magic:** Unbound is the tax that opens a wall. It costs three casts of setting up and an Arcane spell on the staff.
- **F9:** the payoff cannot chain, as Persona's knock-down cannot.

**What it does differently.** Genshin's reaction depends on the pair and the order, with amounts nobody is shown. Here the payoff depends only on the mark, there is no pair table, and the pips are on the creature. Deep Rock's temperature is one meter with two ends; this is eight, but only one is live on a creature at a time.

### What a fight feels like

**One: an `minecraft:enderman`, and a staff of Fire bolt and Lightning line.**
The bolts are wasted: it steps away from them. The line lands, 10 a cast, and it has 40 health, so four lines of six charges, with the thing in the player's face between each.

A player with the Ice burst in a third slot does this instead. Burst (it cannot sidestep an area), burst, burst: 21 damage and Rimed at three pips, inside the mark's eight seconds. Then the line spends it. The enderman is held still for three seconds and the line lands double, 20. It is at zero or a sliver, and held for the bolt.

A player with no Ice at all has another way: the line leaves Charged, and a Fire bolt at point blank, where it has no room to step, spends it. Less tidy, more dangerous, and it works.

**Two: six `twilightforest:kobold` and a staff built for one big target** (the Lightning line, the Poison zone).
The line crosses one or two at a time. Twelve charges of work, and there are six.

Instead: zone under the pack as it comes. Every pulse leaves Sickened on each kobold in it, to three pips. Now each line that crosses a kobold spends three pips of Sickened on it: the Poison comes due at once. Two lines through the cluster end most of them. A staff "for one target" cleared a pack because the player thought about which spell should mark and which should spend.

**Three: a summoner and a `twilightforest:wraith`,** given the kind "bodiless" (Physical resisted, refuses Staggered).
The minions scratch it. They leave no mark it can bear. This is the hard case, and Marks does not make it free. The summoner's way through is whatever else is on the staff: one Ice burst, and the minions hold the wraith's attention while the player builds Rimed and spends it. The lesson Marks teaches a summoner is to carry one spell that is theirs to aim.

### Skill expression

**In preparation.** Choosing a pair is choosing a *job*: which element marks (it should be the cheap, plentiful spell, since it is cast three times) and which spends (the heavy one, since two payoffs multiply the spending hit). The same two elements make two different staves depending on which way round they go. A gem that adds a second element to a spell makes that spell mark and spend by itself on alternate casts, at one pip: convenience, bought with depth.

**In the moment.**

- Counting pips on several creatures at once and choosing which to cash.
- Standing so a flare or an arc catches more than its target.
- Not spending a friend's three pips with a stray cast.
- Deciding, with the mark's clock running, whether to take two pips now or risk the third.

A weak player alternates and gets small change. A strong one clears a room with two payoffs.

### How it sits with the pack's realities

- **A staff that is costly to change.** Any two elements can run the system, so no staff is ever the wrong *kind*. What a place changes is which marks are worth making there.
- **Open world and set places.** In a meadow nothing refuses anything and the system is a small bonus for casting in order. A set place chooses kinds that refuse the popular marks, which is "difficulty by selection" with no number raised.
- **Co-op.** One mark, shared. A friend's different element spends yours. Two players with one element each are a working pair, which is the opposite of the Divinity failure (F8). The cost is the stray cast that spends a mark early.
- **Summons.** Good markers, never spenders (rule 4). Minions keep a target Staggered for the player to cash.
- **Content added later.** A new element is one mark file. A new kind is a list of marks refused or held deep.
- **The first hour.** "Your spell leaves a mark. Hit it with a different kind of spell to set the mark off. Three pips beats one."

### What it asks of the engine

| Item | Against what is built | Size |
|---|---|---|
| A mark is a status in `stack` mode, three stacks, shown as a quale | Built. Data only | nothing |
| A hit leaves its element's mark | Possible today by putting a status piece in each spell. To make it a rule (so a gem that adds an element also adds the mark), the element file gains a `mark` field, applied after a landed hit | code, small: about a day |
| A different element spends the mark | **New.** A step in the damage function: if the target bears another element's mark and this is a player's paid, non-periodic hit, remove it and run the mark's `spent` pieces with the depth as a number | code, medium: three to five days with tests. It touches the damage function's order, so the random-loadout ceilings are run again |
| One pip per cast per creature | The cadence ledger already keys hits by cast and target | code, small |
| A kind refuses or deepens a mark | The kind file gains a small `marks` block | code, small |
| Unbound: the spending hit ignores resistance | Resistance is step 4, before any trigger. Needs a flag read at step 4 | code, small to medium |
| "Held still", "cannot attack" | Root exists. A control that stops a creature attacking is the contract's "more in M4" | code, medium; shared with any proposal |
| Payoffs bounded | They are triggered actions: depth, budgets and the free-cast flag already bind them | nothing |

**Of the author's settled answers it changes: none.** The formula, the rounding, healing above 100, wards and stacking stand. It adds one rule after the hit. The contract's "membership only, no table of tag against tag" still holds: the spend rule is "any other element".

One thing to rule on: **a healed creature.** If a mark is spent by an element the creature is fed by, I would have the mark fizzle with no payoff.

### How it fails

- **Everyone runs the best pair.** Rimed is the obvious one: hold it still, double the hit. *What stops it:* large or bodiless kinds refuse Rimed; the hold shortens each time on the same creature (F9); and it does nothing for a crowd.
- **It becomes a rhythm, not a decision.** If depth paid evenly, back-and-forth would be optimal and thoughtless. *What stops it:* the 1, 3, 6 curve, and the eight-second clock.
- **Too much to track in a swarm.** Six creatures, six marks, real time. *What stops it:* one mark per creature, three pips at most, and area spells mark a whole group alike.
- **It is too kind.** No build is ever in the wrong place, so tension T1's first half ("builds must differ in worth") leans on the refusals. If the pack is shy with those, Marks makes every staff good everywhere.

### Open questions for the author

1. May a friend's cast spend your mark? I say yes, and accept the stray-cast cost.
2. Do swords and other non-spell hits spend marks? Saying yes brings a fighter friend into the system. It needs the staff's planned melee hook, or a wider one.
3. Should the world leave marks: rain, a campfire, a gas cloud? It ties the pack's other systems in. It also adds sources nobody is tracking.
4. Are eight payoffs the right eight? Dread and Judged both mean "staying alive"; one could change.

---

## Proposal 2: Guard

### The mechanism

A dangerous creature holds **guard**: a count of two to six pips, shown over it. While it has any, it is **Guarded**: every spell does half, and it shrugs off being held or silenced.

Beside the pips are its **cracks**: up to three small icons that say what takes a pip off. A hit that matches a crack removes one pip, whatever its size. At zero the creature is **Broken** for four seconds: it cannot attack, statuses land, and everything does half again as much.

Then its guard comes back, one pip larger than before, and for the first second nothing can take a pip.

There are three families of crack, and a creature of note has one from each.

| Family | A crack is... | Examples |
|---|---|---|
| **Element** | one of the eight | Holy, Lightning |
| **Shape** | how the spell arrives: a tag the spell already has | a line, an area, a lingering zone, a minion's blow |
| **Opening** | a moment | **any hit landing in the half second after the creature strikes, or while it is winding up** |

The opening is the one that matters most. **It is the same for every creature, and every build can do it.** A staff with neither the element nor the shape is not refused. It has to fight with timing.

Two limits: one cast takes two pips at most, and lingering damage takes a pip only if "zone" is one of the creature's cracks.

Most of the world has no guard at all. A deer, a zombie, a spider: plain. Guard is for the creatures a place is built around.

### How it treats the five

- **Enemy types.** A kind is **a guard size and three cracks**. That is the whole entry.
- **Tags.** The cracks are tags Cantrip already has: element tags and delivery tags. Nothing new is named.
- **Resistances.** Being Guarded *is* the resistance: one flat half, the same for every element. The per-element grid shrinks to the few cases where the body is the element.
- **Weaknesses.** Being Broken is the weakness. Nothing is weak until someone breaks it. Then it is weak to everyone, for everything, briefly.
- **Damage types.** All eight stay, as keys. An element's worth in a place is how many guards it cracks there.

### What it is built from

- **F5, from Octopath, Rift Wizard's shields, Slay the Spire's Artifact:** defence as a count. Read at a glance, and it favours several hits over one.
- **F8, from Octopath and Monster Hunter's shared wounds, against Divinity:** one guard, one Broken state, for the whole team. Divinity's status gate is kept; its second bar is not.
- **F10, from Slay the Spire and Deep Rock Galactic:** a crack can be the *shape* of a spell. The delivery tags are already there.
- **F11, from Destiny 2:** many things count as the key, the mismatch is halved and not refused, and the match is rewarded.
- **F9, from Octopath:** a second of no stripping on recovery, and one more pip each time.
- **F12, from Shin Megami Tensei:** the payoff is tempo. Four seconds in which the creature does nothing is four seconds of casts.
- **F2:** cracks are shown, never hidden.

**What it does differently.** Octopath hides the weaknesses until tried; with scarce charges and no fallback that would be a tax on guessing, so here they are on the creature from the start. Destiny's champions each needed one key; these have three, one of which is universal. Rift Wizard's shield and the author's ward stop a hit outright; guard only halves it, so a mismatched staff still makes progress.

### What a fight feels like

**One: a `twilightforest:troll`,** say guard 4, cracks: Fire, area, the opening. 60 health for the sake of the sum. **Staff: Lightning line and Poison zone.** No element matches. No shape matches.

Head on, the line does 5 a cast through the guard. Twelve casts; the bar holds six. This is the "wrong build", and brute force fails.

So the player fights it like a duellist. Step out of the swing, and put a line into it in the half second after: a pip. Four times, 5 damage each. The troll breaks. Zone under its feet (5 a pulse now, for four pulses), and the two lines left at 15 each. That is 70 in all, and it is down. Miss one of those lines and it stands up with five pips and a sliver of health, and the player has no lines left: the zone and the next opening have to finish it.

It is a harder fight than a Fire mage has. It is not a walk home.

**Two: the same troll, and a Fire bolt staff with the three-bolt gem.**
Each cast is three matching hits, capped at two pips. Two casts: broken. Then six bolts' worth at half again. This staff was built for this, and it shows. That is tension T1's first half honoured.

**Three: a set room.** Three `twilightforest:redcap` (no guard) around one `twilightforest:skeleton_druid` (say guard 3, cracks: Holy, line, the opening), with the druid given a trait that mends the redcaps.
Nothing dies while the druid stands, and the druid is guarded. The player has to choose: thin the redcaps anyway, or thread a line through them to the druid three times. A friend with a sword cannot crack anything, but can keep redcaps off the caster, and when the druid breaks it cannot mend for four seconds, so everyone turns on the redcaps. The room is a problem with three answers, and a party finds one together.

### Skill expression

**In preparation.**

- Reading a place's cracks, where a place shows them, and bringing a shape as well as an element. A line is a line whatever its element, so a Fire player can cover "line" without leaving Fire.
- Splitting the staff into **strippers and cashers**: cheap, quick or many-hit spells to take pips; the heavy, scarce spells saved for the four seconds.

**In the moment.**

- **Timing the opening.** This is the clearest gap between players. A good player with the wrong staff out-fights a poor player with the right one.
- **Holding heavy charges** until the break, and not panicking them into a guard.
- Choosing which guarded creature in a group to break first.
- Knowing when not to bother: a small guard on a weak creature is cheaper to burn through at half.

### How it sits with the pack's realities

- **A staff that is costly to change.** The opening means no staff is ever locked out. The element and shape cracks mean the right staff is still plainly better.
- **Open world and set places.** In the wild, guard is rare and small: one alarming creature in a night. A set place is built from it: who is guarded, who protects whom, which cracks the room's shape makes hard to deliver.
- **Co-op.** Everyone's matching hits count toward one guard, and one break serves all. A friend with no staff is useful: a creature that is Broken cannot attack.
- **Summons.** "A minion's blow" is a crack for some kinds, so a summoner is a guard-stripper against those, and holds a creature's attention while the player times the opening against the rest.
- **Content added later.** A new creature of note is one number and three tags from lists that already exist. A new spell needs nothing: its tags already say what it cracks.
- **The first hour.** "Some creatures have pips. The pictures by the pips show what knocks one off. Knock them all off and it is helpless for a few seconds. If you have nothing in the pictures, hit it just after it swings."

### What it asks of the engine

| Item | Against what is built | Size |
|---|---|---|
| A guard count on a creature | Wards are a count on the same attachment, with an event when one is lost. Guard is a second count beside it | code, small |
| Matching a hit to a crack | The hit already carries its element and the spell's tags. A check in the damage function against the kind's crack list | code, small to medium |
| The opening | **New.** Cantrip already hears every hurt a creature deals. It records when each creature last struck. "Winding up" needs the creature to say so: known for a few of the game's own creatures, and one call for the pack's EntityJS creatures | code, medium |
| Guarded and Broken | Statuses with resistance changes: data. "Shrugs off being held" and "cannot attack" are new controls | code, medium; shared with any proposal |
| Guard returns larger; a second of no stripping | A timer and a counter | code, small |
| Showing pips and cracks | Statuses already write qualia. The three crack icons need the kind's data sent to clients, as spell data already is | code, small to medium |
| A kind's guard and cracks | The kind file gains two fields | code, small |

In all, I would guess one to two weeks. **Of the author's settled answers it changes: none.** Wards stay what he ruled: the thing that stops one whole hit. Guard is a different thing and should keep a different name and look.

### How it fails

- **The break window deletes things.** Four seconds of free casting at half again. *What stops it:* heavy spells have cooldowns, the recovery caps casts at eight in the window, and guard returns larger.
- **Held down forever by a party.** *What stops it:* the second of no stripping, and the growing guard. Octopath's own brake (F9).
- **The cracks become a chart.** Three icons a kind is still a table somewhere. *What stops it:* it is on the creature, never in the player's memory, and one crack in three is the same everywhere.
- **Players ignore it and burn through.** At half damage, on a small creature, that is correct play. *What stops it mattering:* that is by design; guard is for creatures whose health makes burning through cost the bar.
- **The opening is too hard, or too easy, or unreadable on a creature with no wind-up.** This is the real risk. It needs play to tune, and creatures drawn so a swing can be seen.

### Open questions for the author

1. Should a sword hit in the opening take a pip? It brings fighters fully in. It also means Guard is no longer only Cantrip's.
2. Cracks shown from the start, as proposed, or learned on first break and then kept in the codex?
3. Should a Broken creature also lose its per-element resistances, so that the break is the way through a creature made of fire?
4. Is four seconds right? It is eight casts at the fastest. I would start there and expect to shorten it.

---

## Proposal 3: Bans

### The mechanism

The base game already does this, a little. The dead burn in daylight. An enderman cannot bear water, or being looked at. A blaze is hurt by a snowball. Those are not resistances. They are **rules about the world that a creature lives under**, and every player learns them without a chart.

The old tales about the fae are made of the same thing: creatures that cannot bear iron, or a bell, or the sunrise. This proposal makes that the whole system.

A fae creature has a **ban**: one condition of the world it cannot abide. While its ban is unbroken it is **Hale**: every spell does half, and it keeps its trick, whatever makes it dangerous. While the ban is broken it is **Exposed**: spells land in full, its trick stops, and its **bane**, one element, does half again as much.

A first set of eight bans. Each is one condition with a plain name (F4).

| Ban | The creature is Exposed while... | Brought by the world | Brought by a spell, briefly |
|---|---|---|---|
| **Light** | it stands in bright light | day, torches, lanterns | a Fire or Holy hit: lit for a few seconds |
| **Dark** | it stands in deep dark | night, caves, breaking the lamps | a Dark hit: shrouded |
| **Water** | it is wet | rain, rivers, a bucket | (none: bring a bucket) |
| **Fire** | it is burning or beside a hearth | campfires, lava, flint | a Fire hit |
| **Cold** | it is in snow or frost | snow, powder snow, frozen places | an Ice hit |
| **Iron** | it stands on worked iron | iron floors, bars, rails | a Physical hit: iron-struck |
| **Bell** | a bell has rung nearby in the last few seconds | a bell, by hand or by machine | a Holy hit, or Lightning's thunderclap |
| **Seen** | a player is looking straight at it | someone's eyes | an Arcane hit: named |

**The two columns on the right are the design.**

- The world breaks a ban **for as long as the condition lasts, for everyone, for free**. But the player has to get the creature there, or bring the thing.
- A spell breaks it **for two or three seconds**, anywhere. But it costs a charge and must be followed up fast.

So elements are not columns in a chart here either. **An element is a way of carrying a circumstance in your staff.** Fire carries light and fire. Ice carries cold. Physical carries iron. Arcane carries being seen. A staff that carries the right one is convenient. A staff that does not is not refused: its owner needs a bucket, a lantern, a bell, better ground, or a friend.

**Poison carries nothing, and that is its job.** Poison is not halved by Hale. It is the slow, honest element that works on anything with blood, whatever the ban. That gives the author's "poison everything unless a kind opts out" a role no other element has.

### How it treats the five

- **Enemy types.** A kind is **a ban, a bane and a trick.** Not a biology: two creatures that look nothing alike can share a ban, and that is what makes them kin.
- **Tags.** The bans and banes are the tags. A creature shows its ban's icon once anyone has exposed it, and it is kept in that player's codex.
- **Resistances.** Hale is the resistance: one flat half. Per-element numbers remain only for bodies made of an element and for Poison's opt-outs.
- **Weaknesses.** Exposure. Nothing is weak where it chose to stand. Everything is weak somewhere.
- **Damage types.** All eight stay. Seven carry a circumstance; Poison carries none and ignores Hale. An element is also some kind's bane, a smaller bonus on top.

**Only fae and uncanny things have bans.** A bear has none, and takes every spell in full. The realm's ordinary wildlife is not a riddle.

### What it is built from

- **F2, from Rift Wizard, Magic, Deep Rock Galactic, Warframe:** a hard demand is fair only when the player can see it and re-tool. A locked staff cannot be re-tooled in the field. A backpack can. Bans move the "sideboard" out of the staff and into the world.
- **F1, from Diablo II, Destiny 2, Magic:** Hale is a tax, not a wall.
- **F11, from Destiny 2's withdrawn keys:** many things count as the key (a torch, the dawn, a spell, a friend's lantern), and the mismatch is halved, not refused.
- **F6 and F7, from Deep Rock Galactic's temperature and Monster Hunter's wounds:** the weakness is made by the player, out of ordinary actions. Here some of those actions are not spells.
- **F10, from Slay the Spire:** the enemy tests something other than an element. Here it tests where and when the player chose to fight.
- **F8:** exposure is one shared state. The lantern serves everyone standing in its light.
- **F3 and F4, from Warframe and Path of Exile:** one fact per kind, one effect per name.

**What it does differently from all fifteen.** In every game surveyed, the answer to an enemy is in the player's build. Here part of it is **outside the build, in the world, where any player and any machine can reach it.** I found no title that does this as its main rule. The nearest are Deep Rock Galactic's frozen enemies and the base game's own burning dead.

### What a fight feels like

**One: a `twilightforest:wraith`** in a swamp at night. Say: ban Light, bane Holy, trick: it drifts through walls and its touch drains. **Staff: Poison zone and a Dark spell.** A Dark spell makes things darker. This looks like the worst staff there is.

- *The slow way.* Poison is not halved. Zone, back away, zone. It works, and it takes the heavy charges.
- *The builder's way.* Four torches in a square, and stand in the middle. The wraith is Exposed the moment it comes for the player. It cannot drift and its touch is only a touch. The Dark spell now lands in full.
- *The patient way.* Keep away from it until dawn.
- *With a friend.* Someone who has never made a staff holds the ground with lanterns. They are doing half the work of the fight.

Four answers, and only one needed a different staff.

**Two: `minecraft:drowned`,** say three of them, in a flooded cellar. Say: ban Fire (they must stay wet and cold), bane Lightning, trick: while Hale they mend in water. **Staff: all Ice.** Ice in a flooded cellar against things that like the cold.

The room is the problem, so change the room. A way out of the water, and fight them on the stairs where they dry. A campfire on the landing: anything beside it is Exposed. Or pour lava and stand back, and accept, in the author's words, the consequences. Once they are Exposed the Ice staff works in full; it just does not get the bane's bonus.

A Fire mage here simply casts, and each hit buys three seconds. That is the convenient staff. It was not the only one.

**Three: a `twilightforest:redcap` raid on a workshop,** in the open, at dusk. Say: ban Bell, bane Physical, trick: they come in a rush and hit hard while Hale.

This one is the pack's own. The player is an engineer. A bell on the roof, rung by a machine on a slow loop, means anything that comes within earshot is Exposed while it rings. A redcap raid on a prepared workshop is a different event from a redcap raid on a tent. A staff is one tool for it. The factory is another.

### Skill expression

**In preparation.**

- **Scouting.** What lives there, and what is its ban? The codex keeps what the player has learned. A place can announce itself: what its creatures are, and whether it is dark, dry or cold.
- **Packing.** A bucket, torches, a bell, a stack of iron bars. Inventory is the sideboard.
- **Choosing what the staff carries.** One carrier spell is insurance for the places where the world will not help.
- **Building.** Ground prepared in advance is the strongest play of all, and it belongs to the pack's builders as much as its casters.

**In the moment.**

- **Choosing ground and drawing the creature to it**, when the creature would rather not come.
- **Chaining a spell's short exposure**: the carrier first, then the heavy spell inside its two or three seconds. Miss the window and the heavy spell does half.
- **Keeping it Exposed** while other things are happening: holding a gaze on a Seen creature while dodging something else is a real act of skill.
- **Reading the creature's own moves** to undo it: backing out of the light, putting out the fire.

### How it sits with the pack's realities

- **A staff that is costly to change.** This is the proposal that leans on it least. What a place asks for can be answered from the backpack.
- **Open world and set places.** In the open, the world offers its help freely and a careful player uses it. A set place is defined by what it **withholds**: a crypt is dark and dry, so Light and Water must be carried in. The harder the place, the less the world gives and the more the creatures work to undo what is brought. That is difficulty by selection, with no number raised.
- **Co-op.** The best of the three. Exposure is shared, and breaking a ban is something a player with no staff can do as well as anyone. Of the three, this is the one that most plainly includes the author's newest player.
- **Summons.** A minion is hurt and helped like anything else; a Physical minion carries iron in its blows. A summoner's pets hold a creature on prepared ground.
- **Other systems.** Machines can ring bells, light rooms and wet floors. Gases could carry a circumstance. The magic stops being a sealed box beside the factory.
- **Content added later.** A new creature is a ban, a bane and a trick, from short lists. A new ban is one condition file and one icon. I would hold the list near eight.
- **The first hour.** "You know the dead burn in the sun. Everything strange in this realm has a rule like that. Find it."

### What it asks of the engine

This is the cheapest of the three to start, because of one thing already built: **a creature's resistance may be a Heddle quantity**, and Heddle's quantities can already read the light, the time, the weather, the block underfoot and whether an entity is burning or in water.

| Item | Against what is built | Size |
|---|---|---|
| Hale and Exposed as numbers: "50, or 0 while the light is bright" | A creature file's resistance may be a quantity; `light`, `time_of_day`, and the game's own predicates exist in Heddle 0.10.0. **Data today**, per creature. To verify: that `light` reads the creature's position when the creature is the subject | nothing, or a small fix |
| The same in a kind's file, so a ban is written once | Kind files take plain numbers only | code, small |
| A spell hit "counts as" a circumstance for a few seconds | A status per carrier is data. A condition that asks "does it bear status X" is not in the lists I read | code, small |
| Poison is not halved by Hale | Hale simply sets no Poison value | nothing |
| Seen | A condition: is a player looking at it, within a cone and in line of sight | code, small |
| Bell, and anything else that is an event | An outcome that applies a Cantrip status, so a script, a block or a machine can do it. Only `restore_charges` exists as an outcome today | code, small |
| Showing Hale and Exposed, and the ban's icon | The resistance display is written once, when a creature joins. A changing value needs a check a few times a second on creatures near a fight, and a write when it flips | code, small to medium |
| The trick stopping | Each trick is a behaviour: the contract's M4. The numbers work without any | code, per trick |

A first version with numbers only, no tricks, is a few days. **Of the author's settled answers it changes: none.** It uses kinds for what they were built for, with a condition where a constant was.

### How it fails

- **Noon solves everything.** A Light-banned creature in daylight is trivial. *What stops it:* the base game's own answer: such things come out at night and underground, and a Hale creature avoids its ban when it can. And set places are built without the easy source.
- **The bucket solves everything.** One item, carried always. *What stops it:* eight bans, not one; setting up takes seconds the creature does not give freely; and a place can be built against it (water does not stay on a slope).
- **The exposure farm.** A lit, belled, iron-floored room where everything is permanently Exposed. *I would not stop this.* It is the engineer winning by engineering, which is the pack. What it must not do is print loot, and that is a question for drops, not for this system.
- **It turns into a chart after all:** kind to ban. *What stops it:* eight bans, an icon learned once and kept, and tells that follow sense (things of the dark cannot bear light).
- **It makes the staff matter too little.** If the world always answers, why build? *What stops it:* the carrier's convenience in a fight is real, the bane's bonus is the staff's alone, and the hardest places withhold the world. But this is the true cost of the idea, and it is the mirror of Guard's.
- **Without tricks it is thin.** Half damage or full is a modest swing. The proposal comes alive when exposure also stops the creature doing its worst, and that is new behaviour code, creature by creature.

### Open questions for the author

1. Which eight? These are mine. The fae of the author's realm will have their own, and the right list is a piece of the world's lore before it is a piece of balance.
2. Does a torch in the hand count as Light? It is what a player will try first. It needs a check of what nearby players hold.
3. Should a creature's ban be shown from the start, or found? I lean found: it is the one place in this file where hiding something seems worth it, because the answer is cheap to test (light a torch) and the tale is the fun.
4. How much may a machine do? If a contraption may ring the bell, may it also do the killing?
5. Do swords get the benefit of Exposed? The numbers above are spell resistances. I think the trick stopping is what a fighter feels, and that is enough.

---

# The three compared

## On the eight things a good answer must provide

| What Stage 1 asked for | Marks | Guard | Bans |
|---|---|---|---|
| 1. A reason to build differently | Fair: which element marks, which spends | Strong: shapes and elements both crack | Fair: what the staff carries |
| 2. A way through for the wrong build | Strong: any two elements work | Strong: the opening | Strongest: the answer may not be in the build at all |
| 3. Something to do in the fight | Strongest: every cast is a choice | Strong: timing, holding back | Fair: ground and follow-up |
| 4. A tell | Pips on the creature | Pips and icons on the creature | An icon, once found; and common sense |
| 5. A small rule | 8 facts | 3 families, one of them universal | 8 conditions |
| 6. Fair to a second player | Good, but a stray cast spends your mark | Good: one guard, one break | Best: no staff needed to help |
| 7. Bounded | Payoffs cannot chain | Guard grows; a second of grace | Half or full: little to run away |
| 8. Sense in a meadow | A small bonus everywhere | Nothing there to guard | Wildlife has no bans; the night's things do |

## On the axes that matter

| | Marks | Guard | Bans |
|---|---|---|---|
| **Best at** | Moment-to-moment casting. It makes four spells feel like an instrument | Set places and elites. It makes a hard creature an event | The open world, mixed company, and tying magic to the rest of the pack |
| **Worst at** | Asking anything of the build. Every staff is fine everywhere | The open world, where it is mostly absent | Making the staff matter. And it is thin until creatures have tricks |
| **Who it favours** | The practised caster | The duellist, the planner | The builder, the scout, the newcomer |
| **Cost to build** | Medium: about a week, in the damage function | Medium to large: one to two weeks, and a new control | Small to start (days, mostly data). Then open-ended: a behaviour per trick |
| **Cost in content** | Low: a refusal list per kind | Low: a number and three tags per creature of note | Medium: a ban is nothing without a trick worth stopping |
| **Risk** | Becomes a rhythm nobody thinks about. Or too kind to matter | The opening's feel. If it is wrong, the whole thing is wrong | Cheese: noon and buckets. And the staff fading into one tool among several |
| **Most like** | Genshin Impact, made visible and small | Octopath, in real time, with a way in for everyone | Nothing surveyed. The base game's burning dead, taken seriously |
| **Changes a settled answer** | No | No | No |

## What all three say together

Three things hold whichever is chosen. I would take them even if none is.

1. **No walls outside the two the author already has** (Poison's opt-out; a body made of the element). Three games with decades between them each replaced a wall with a tax (F1). The staff cannot be changed in the field, and the open world gives no preview, so this pack has less room for walls than any of them.
2. **One trait, one effect, one plain name, shown on the creature** (F3, F4). The largest chart in this survey was cut to a fact or two per faction by the people who ran it for eleven years.
3. **Whatever a party works toward is one shared state** (F8).

## A recommendation

**If one: Bans.**

It is the only one of the three I could not find already made, so it is the one the pack could be known for. It fits what the pack is: an engineer in the fae realm, who wins by understanding the place and building for it. It is the only one that gives the author's newest player a real part in a fight. It is the cheapest to try: its first version is data on an engine that is already built, and a play test would show within a day whether the idea has legs. And it answers the hardest part of the problem, the locked staff, by a route none of the surveyed games took: it puts part of the answer where the lock does not reach.

Its weakness is real. It asks the least of the staff, and round one existed because the author wants builds to matter.

**So the hybrid I would argue for is Bans, then Guard on top, and not Marks.** The argument:

- They fail in opposite places. Bans is strong in the open and thin in a duel. Guard is strong in a duel and absent in the open. Neither needs the other to work, so they can be built and judged one at a time.
- **They join at one point, cleanly: a creature's ban is its opening.** A guarded fae creature has three cracks: an element, a shape, and *being Exposed*. Break its ban and every hit takes a pip. That replaces Guard's riskiest part, the half-second timing window, with something the first system already taught.
- Together they give a ladder for difficulty by selection: plain creatures; creatures with a ban; creatures with a ban and a guard; places that withhold the world.

**Why not Marks as well.** It is the best of the three at making casting itself deep, and if the author's heart is in the staff as an instrument, it is the one to pick, alone. But stacked on the others it is a third thing to watch on every creature (a mark, a guard, a ban), and tension T4 breaks. It also overlaps Bans awkwardly: both make a hit leave a short state on the target. One of them should own that.

**If the author wants the build to matter most, above all else: Guard alone.** It is the only one where the right staff is plainly and immediately better, and the wrong one still has a way.

---

# What I could not find, could not source, or assumed

**Could not source at all**

- **Any maker's statement on why their enemy system is as it is**, for Rift Wizard, Fatshark's games, Deep Rock Galactic and Guild Wars. For those four I have rules, not reasons.
- **Guild Wars' enemy side**: areas built around enemy groups, conditions and their removal, bonus damage against kinds. Its official wiki refused the fetch. I believe these are relevant and built nothing on them.
- **Monster Hunter:** that gear is locked for the hunt; the field notes that record weaknesses; exact figures.
- **Genshin Impact:** enemy shields and creatures immune to their own element.
- **Divinity:** surfaces and clouds; the studio's own words on why the two bars were made.
- **Shin Megami Tensei:** a named developer's reason for the turn system; how unknown weaknesses are recorded; the unresisted damage type.
- **Octopath:** whether weaknesses, once revealed, stay recorded.
- **Path of Exile:** that the first game avoids immunity on purpose; its monster resistance caps.
- **Diablo III and IV** dropping immunities: fan pages only.

**Sourced thinly**

- Anything marked **(summary only)** was seen in a search result's summary and not on the opened page. This covers most of Monster Hunter's hit-zone and build-up rules, Fatshark's class list, Destiny 2's "half damage to a mismatched shield" figure and its makers' reason for withdrawing the shield modifier, and Octopath's later bosses.
- Destiny 2's reasons reach this file through the press. The makers' own pages would not render for the fetch.
- Divinity's 2026 change is from one secondary report of a public question session.
- Path of Exile's status rules mix its first and second game.

**Where sources disagree**

- Shin Megami Tensei: the exact cost of a blocked or absorbed attack differs between the two sources and between games.
- Magic: its lead designer gives complexity as the reason protection was demoted; a community history gives sales and the rise of single-game play.
- Guild Wars: 450 skills in a 2004 interview, over a thousand in the encyclopaedia, which is a later count.
- Destiny 2: whether the shield modifier was a burden or a spur to variety. Both are argued.

**Sites that refused the fetch.** Not retried, as instructed: the Fandom wikis (all of them), poewiki.net, wiki.guildwars.com, monsterhunterwiki.org, mtg.wiki, forums.warframe.com, gamespot.com, dotesports.com, sportskeeda.com, twinfinite.net, gameslantern.com, rpgcodex.net, reddit.com, web.archive.org. bungie.net and several press sites returned pages with no article text.

**Read from the installed reference game, not from the web.** The counts in 3.1 (how many written resistance values are 100, how many are weaknesses, the shield cap) are mine, from `Monsters.py` and `Level.py` on this machine, 2026-12-13. They count lines of code that set a value, not creatures, so they show a proportion and not a census. Nothing was copied but the counts.

**Assumed**

- **Every creature's nature.** The IDs are checked against `reference/dumps/entity_type.txt` and their mods against `reference/modlist.csv`. That a wraith is bodiless, a troll slow enough to time, a skeleton druid a healer, a redcap a raider: these are proposals for the pack's data. I did not read the mods' code, and some of those creatures may behave otherwise or be trimmed in B-022.
- **The folklore in Proposal 3** (iron, bells, sunrise, the fae and their prohibitions) is from general knowledge, unchecked. The right bans are the author's lore to write.
- **Health figures** for the troll and the enderman in the worked sums. The enderman's 40 is the base game's; the troll's 60 is a round number for the arithmetic.
- **Sizes of work** are my estimates from reading the contract and the two doc pages, not from the code.
- **Two things about the built engine I did not verify:** that Heddle's `light` quantity reads a creature's position when the creature is the subject of a resistance quantity; and that no condition yet asks whether an entity bears a Cantrip status. Proposal 3's "data today" rests on the first.
- **Turned-down titles:** the reasons are judgement from general knowledge, with no sources. They decide nothing in the proposals.

**Not done**

- No arithmetic here was checked by a second pass or a simulator, as the contract's test numbers were. The three worked sums are simple and I have rechecked them by hand.
- No Gemini critique was run on these proposals. The author asked for two independent answers, so I left that for the plan session.
