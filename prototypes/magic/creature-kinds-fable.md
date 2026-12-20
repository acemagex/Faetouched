# Cantrip: creature kinds and resistances, three tables (the Fable set)

Written 2026-12-12 by Claude Code (claude-fable-5-2) for backlog item B-159, answering `prototypes/magic/creature-kinds-brief.md` alone, without sight of the Gemini run. Ideas and numbers on paper; nothing here is built or decided.

The three tables, in one line each:

1. **Bane and Wall.** Eight hosts in four opposed pairs. Each host has exactly one bane (double damage) and one wall (no damage), and its hardest members are fed by the walled element. Sharp, sparse, learned like folklore.
2. **Stock and Mark.** A field guide. Nine stocks (what line a creature comes from) give a full profile in medium numbers; seven marks (what its home has done to it) lay a second, smaller layer over the stock.
3. **Tells.** Sixteen traits you can see, each setting one single cell. A creature is a bundle of traits. Gentle numbers, and almost nothing is ever a wall.

**Revised the same day** for the author's later answers, added to the brief in commit `ec4b81aa`: a resistance above 100 heals the creature (by the same formula carried through; a player can never pass 100, creatures have no cap), one ward stops one whole spell hit, and statuses stack in four modes. Where each table uses the healing rule is marked **(fed)**. Table 1 was first called "Bane and Ward"; it is renamed so its wall is not mistaken for the engine's ward, the charge that stops one hit.

Every kind name and word below is my own. Examples are entity IDs from `reference/dumps/entity_type.txt`, from mods marked enabled in `reference/modlist.csv`. From Mowzie's Mobs only the three kept mobs are used (decision 0011). Which Twilight Forest and Alex's mobs stay is B-022's call, so some examples may be trimmed later.

---

## Before the tables: number sense used in all three

These follow from the engine's rules as they stand, and every number below leans on them.

**What a value does to a hit** (damage after resistance is rounded up):

| Resistance | A hit of 3 | A hit of 6 | A hit of 10 | Casts needed |
|---|---|---|---|---|
| 200 | heals 3 | heals 6 | heals 10 | undoes a cast each cast |
| 150 | heals 2 | heals 3 | heals 5 | undoes half a cast |
| 125 | heals 1 | heals 2 | heals 3 | undoes a quarter |
| 100 | 0 | 0 | 0 | cannot |
| 75 | 1 | 2 | 3 | × 4 |
| 50 | 2 | 3 | 5 | × 2 |
| 25 | 3 | 5 | 8 | × 1.33 |
| 0 | 3 | 6 | 10 | × 1 |
| −25 | 4 | 8 | 13 | × 0.8 |
| −50 | 5 | 9 | 15 | × 0.67 |
| −100 | 6 | 12 | 20 | × 0.5 |

The author has settled the healing formula: it is the damage formula carried through, so 150 heals half the hit and 200 all of it. Creatures have no upper cap; a player can never pass 100. One detail is still open and it only touches odd numbers: which way a heal rounds. The rows above round the heal up in size, as a hit is. If the engine instead rounds the signed number up, as the damage formula literally does, a heal rounds *down* in size: a hit of 3 at 150 heals 1, not 2, and at 125 heals nothing. Small pulses are where the two readings differ.

Five things to take from it:

- **Above 100 the element feeds the creature (fed).** This is the author's later answer. 100 is no longer a ceiling, only the point where a hit does nothing. A fed creature is worse than a wall: the wrong spell undoes the right one, and an area spell that catches it heals it. These tables use 150 wherever they use it at all: half the hit comes back, which is a mistake a player notices and can recover from. 200 would hand back the whole cast.

- **25 is flavour.** It does nothing to a small hit (a 3-damage pulse stays 3) and little to a big one. A player first *feels* a resistance at 50.
- **Resistance costs more than weakness pays.** 50 doubles the casts; −50 saves only a third. The fair mirror of a 50 resistance is a −100 weakness. A table that looks even at ±50 really leans to the defender.
- **Charges are the currency.** There is no fallback attack at zero charges, so a resisted fight is a tax on charges, and a dungeon is as long as the charges last.
- **The staff is locked in the field.** Spells change only at the workstation. So a table must never leave an ordinary two-element staff with no answer in an ordinary place, and the player needs a way to know what a place holds before leaving home.

**Three engine facts used as tools, not asks:**

- *A kind that leaves a cell empty does not override anything.* The base is "the highest-priority kind that sets one", element by element. So two kinds that set different cells simply merge. Tables 1 and 3 are built on this.
- *Statuses add to resistance.* A status with "Ice −25" on a creature with an Ice wall of 100 leaves 75. So a wall at exactly 100 can be pried open by a status. A fed creature at 150 needs −50 just to get back to a wall. The sum also runs the other way: anything that *raises* a resistance on a creature already at 100 makes it fed.
- *A permanent status is a per-creature layer that adds.* A place could give its spawns a permanent status holding resistances. That is a mark on one creature, not on a type, with no change to the engine. Because it adds, its sums must be checked: 75 from a status on top of 50 from a kind is 125, and now that heals.
- *Statuses stack in four modes.* A status that lowers a resistance is assumed here to use `refresh`, so it counts once. In `stack` mode five of them would turn any wall into a weakness, since nothing floors the sum. That is a choice for whoever designs such a status, and every table's "pry" below assumes it counts once.

**Physical** is the only element the game's armour also reduces, and minions deal Physical unless their spell says otherwise. So a summoner is a Physical build for the purposes of every table.

**The author's rule on Poison** ("poison everything unless their kind opts out") is kept in all three: Poison's default is 0, and each table says who opts out.

**The author's rule on weakness** ("It can go over 100% (doubling)"), with the later answer on healing, means there is no clamp at either end. No kind in these tables is set below −100, but sums can pass it (a −100 bane under a −25 status is −125, a hit of 10 landing 23), and no table minds.

**The engine's ward** (one ward stops one whole spell hit, the author's later answer) is not a resistance and no kind here grants one. It matters to these tables in one way: a ward is spent by a hit of at least 1, so many small hits strip wards faster than one big one, and a resistance of 75 that leaves a pulse at 1 still strips a ward.

## Before the tables: nine decisions other systems had to make

Each table says which way it goes on these.

| # | The decision | How others went |
|---|---|---|
| D1 | **Walls or slopes?** May a resistance reach immunity? | Diablo II's hardest difficulty made monsters immune, which forced a second damage type or a party; its later games dropped immunity. Path of Exile caps resistance at 75 and sells ways through. Grim Dawn caps at 80. |
| D2 | **Two kinds on one creature.** | Pokémon multiplies (a double weakness is ×4, and one immunity cancels everything). D&D 5e applies resistance once and never stacks it. This engine: the highest-priority kind per element. |
| D3 | **The shape of the chart.** | A triangle (Fire Emblem's weapons): tiny, fits in the head. Opposed pairs (Magicka's cancelling elements). A big uneven chart (Pokémon's eighteen types): deep, but players keep a lookup open. A free profile per monster (D&D): flexible, unlearnable as a whole. |
| D4 | **Does weakness pay what resistance costs?** | Pokémon is even (×2 and ×½). Shin Megami Tensei and Persona make a weakness worth an extra action, so finding it is the whole fight. Monster Hunter makes element a modest bonus on top of raw damage, so the wrong element is never useless. |
| D5 | **Is there a dependable fallback?** | D&D's force damage is almost never resisted. Divinity: Original Sin 2 split armour in two so a party must pick a track. Many action RPGs let Physical work everywhere but shine nowhere. |
| D6 | **How does a player know before committing?** | Monster Hunter: gear is chosen in camp for a known quarry. Guild Wars: the skill bar is locked outside town, so zones were scouted and builds made for them. Pokémon: four move slots and visible types created the idea of "coverage". |
| D7 | **Can a committed build break a resistance?** | Diablo II's auras and curses broke immunities at a penalty. Path of Exile has penetration and exposure. Divinity uses statuses (wet, then shock). |
| D8 | **Harder by numbers or by layers?** | Diablo II added resistance per difficulty. Hades adds chosen modifiers; Slay the Spire adds elites. The reference game picks stronger kinds and more layers, never bigger stats. |
| D9 | **How much must be remembered?** | Three relations fit in the head. Eighteen types need a chart. Monster Hunter writes the weakness into the hunter's notes once it is found. |

---

# Table 1: Bane and Wall

## Premise

Every creature of note belongs to one of eight **hosts**. A host has one **bane**, an element that deals double, and one **wall**, an element that does nothing. Everything else is plain. The hosts stand in four opposed pairs, and each element is the bane of exactly one host and the wall of exactly one. So the whole table is eight facts, and it reads like folklore: cold iron for the gentry, a blessing for the restless dead.

A host's strongest members go one step past the wall: they are **fed** by it. Fire does nothing to an ordinary Emberkin and heals a great one.

The mood is sharp and lore-like. A fight is easy if you know the tale and brought the right thing, and shut if you brought the one wrong thing.

## The hosts

| Host | What it is | Examples from the pack |
|---|---|---|
| **Emberkin** | Born of fire and deep heat | `minecraft:blaze`, `minecraft:magma_cube`, `minecraft:strider`, `alexsmobs:laviathan`, `alexsmobs:straddler` |
| **Rimekin** | Born of frost and deep cold | `twilightforest:yeti`, `twilightforest:winter_wolf`, `twilightforest:ice_crystal`, `alexsmobs:froststalker`, `yungscavebiomes:ice_cube` |
| **Gentry** | The realm's own speaking folk, and the tall strangers one must not look in the eye | `twilightforest:redcap`, `twilightforest:redcap_sapper`, `twilightforest:kobold`, `twilightforest:troll`, `twilightforest:lower_goblin_knight`, `minecraft:witch`, `minecraft:enderman`, `endermanoverhaul:dark_oak_enderman` |
| **Shades** | Spirits with no body to strike | `twilightforest:wraith`, `twilightforest:knight_phantom`, `minecraft:vex`, `minecraft:phantom`, `alexsmobs:spectre`, `alexsmobs:underminer`, `mowziesmobs:lantern` |
| **Restless** | The dead that walk | `minecraft:zombie`, `minecraft:skeleton`, `minecraft:husk`, `minecraft:drowned`, `rottencreatures:mummy`, `rottencreatures:undead_miner`, `variantsandventures:murk`, `twilightforest:skeleton_druid`, `betternether:jungle_skeleton` |
| **Crawlers** | Things with too many legs, alone or in swarms | `minecraft:spider`, `minecraft:cave_spider`, `minecraft:silverfish`, `twilightforest:swarm_spider`, `twilightforest:king_spider`, `twilightforest:pinch_beetle`, `alexsmobs:centipede_head`, `alexsmobs:tarantula_hawk`, `alexscaves:gammaroach` |
| **Wrought** | Made things: golems, engines, bound objects | `minecraft:iron_golem`, `twilightforest:carminite_golem`, `twilightforest:death_tome`, `alexscaves:magnetron`, `alexscaves:boundroid`, `alexscaves:teletor`, `alexscaves:notor`, `artifacts:mimic` |
| **Thornkin** | Green and growing things that walk | `minecraft:creeper`, `creeperoverhaul:jungle_creeper`, `creeperoverhaul:mushroom_creeper`, `mowziesmobs:foliaath`, `alexsmobs:bunfungus`, `alexsmobs:mungus`, `biomeswevegone:oddion`, `biomeswevegone:pumpkin_warden` |

**Everything else has no host**: beasts, birds, fish, villagers, illagers, piglins, the player. They take every element plainly. The realm's ordinary wildlife is not a riddle.

## The grid

**W** is the wall: 100, the hit does nothing. **B** is the bane: −100, double damage. A dot is an **empty cell: the host does not set it**, so it falls through to another host the creature has, and otherwise to 0.

**(fed)** A creature marked as **fed** sets its own value of 150 in its host's wall element, in its creature file: the element heals it for half the hit. The host's kind stays at 100; being fed belongs to the creature, not the host. Candidates, as the great ones of their hosts: `twilightforest:alpha_yeti` (Ice), `twilightforest:lich` (Poison), `twilightforest:king_spider` (Holy). Which creatures are fed is the author's to pick; the table only says what it means.

| Host | Fire | Ice | Lightning | Arcane | Physical | Dark | Holy | Poison |
|---|---|---|---|---|---|---|---|---|
| Emberkin | **W** | **B** | · | · | · | · | · | · |
| Rimekin | **B** | **W** | · | · | · | · | · | · |
| Gentry | · | · | · | **W** | **B** | · | · | · |
| Shades | · | · | · | **B** | **W** | · | · | · |
| Restless | · | · | · | · | · | · | **B** | **W** |
| Crawlers | · | · | · | · | · | · | **W** | **B** |
| Wrought | · | · | **B** | · | · | **W** | · | · |
| Thornkin | · | · | **W** | · | · | **B** | · | · |

**The tale behind each pair:**

- **Fire and Ice** (Emberkin, Rimekin): the plain one. Each is proof against its own and undone by the other.
- **Arcane and Physical** (Gentry, Shades): the gentry are made of glamour, so spellcraft slides off them, and cold iron is their old bane. A shade is the reverse: nothing to strike, but only held together by a binding that Arcane unpicks.
- **Holy and Poison** (Restless, Crawlers): the dead have no blood to carry poison and no peace, so a blessing burns them. A beetle carries no guilt for Holy to judge, and poison is what one uses on beetles.
- **Lightning and Dark** (Wrought, Thornkin): a made thing has no mind to dread and no life to wither, but a current runs through its workings. A rooted thing is earthed against lightning, and Dark is blight to anything that lives on light.

**Poison opt-out:** in this table only the Restless opt out. That is deliberate and it is a cost: a golem or a wraith can be poisoned here. See the questions.

## How kinds combine

Under the engine's rule as it stands, with no ask. Each host sets only two cells, so a creature in two hosts gets **both walls and both banes**:

| Creature | Hosts | Walls | Banes |
|---|---|---|---|
| `minecraft:stray`, `rottencreatures:frostbitten` | Restless, Rimekin | Poison, Ice | Holy, Fire |
| `minecraft:wither_skeleton`, `rottencreatures:burned` | Restless, Emberkin | Poison, Fire | Holy, Ice |
| `creeperoverhaul:snowy_creeper` | Thornkin, Rimekin | Lightning, Ice | Dark, Fire |
| `endermanoverhaul:snowy_enderman` | Gentry, Rimekin | Arcane, Ice | Physical, Fire |
| `twilightforest:fire_beetle` | Crawlers, Emberkin | Holy, Fire | Poison, Ice |
| `minecraft:snow_golem` | Wrought, Rimekin | Dark, Ice | Lightning, Fire |
| `minecraft:bogged` | Restless, Thornkin | Poison, Lightning | Holy, Dark |

A second host is self-balancing: it adds a wall and an opening together.

Two hosts only ever disagree inside a mirrored pair, because each element appears in exactly two hosts and they are each other's opposite. Priority settles those: **Shades over Gentry** (a goblin's ghost is a ghost), **Restless over Crawlers** (`rottencreatures:scarab` is dead first), **Wrought over Thornkin**. Emberkin and Rimekin never meet in one creature.

## Balance reasoning

**Why ±100 and nothing between.** The wall is a wall because the table's whole push is "do not bring only that". The bane is −100 and not −50 because the bane has to pay for the wall: a bane halves the casts, a −50 would only save a third (see the number sense), and a player who learned the tale should feel it at once. 6 becomes 12; a 12-charge bar goes as far as 24.

**The wall is exactly 100, so it can be pried.** A status that lowers a resistance by 25 turns a wall into 75: a hit of 10 lands 3. That is a crowbar, not a key.

**(fed) Why the host stops at 100 and only chosen creatures reach 150.** If every Emberkin were fed, a Fire build would not merely be useless in an Emberkin place, it would be working for the other side, and with a locked staff that is a punishment for not knowing a tale yet. So the lesson comes in two steps. The common creature teaches "this does nothing" at no cost but the charge. The great one, met later, teaches "this heals it", and by then the player has been told once. 150 and not 200, because half a hit handed back is a mistake that shows on the health bar and can be recovered from; a whole hit handed back makes one careless area spell undo a fight.

**(fed) What a fed creature does to a fight.** Three things no wall does. A two-element spell (a gem that adds a type) hurts with one hit and heals with the other, so a staff built for the host's common members can be wrong for its great one. An area spell must be aimed so it does not catch the fed creature. And a −25 status no longer opens anything: 150 becomes 125, still healing. It takes −50 to get back to a wall.

**One element.** Doubled against one host, shut out by one, plain against six and against everything with no host. A mono build is strong almost everywhere and helpless in one kind of place. With the staff locked, that one place is a trip home.

**Two elements.** Never shut out by a single host, since no host walls two things. Doubled against two hosts. This is the table's natural floor: carry two elements and nothing ordinary stops you.

**Four elements.** A bane against half of all hosts and never a wall. The price is depth: frame, inscription and trinket bonuses that key on one element are spread across four.

**What a place asks.** A place of one host is a known lesson: bring its bane, leave its wall. A place of two hosts shuts out exactly one two-element staff: the one built from their two walls. In general, a place of *n* hosts can only shut out a staff whose every element lies among those *n* walls. So the designer can read off, for any place, exactly which builds it refuses.

**Layers of difficulty, without bigger numbers:**

1. One host. Bring the bane.
2. Two hosts from different pairs. Two banes on offer; one two-element staff refused.
3. A mirrored pair together (Emberkin beside Rimekin). Each one's bane is the other's wall, so one element is both the best and the worst thing in the room, and aim matters.
4. Two-host creatures (the table above). Two walls on one body.
5. **(fed)** A fed creature among its host (own value 150). The walled element now heals it, so a mistake costs more than a charge.
6. **(fed)** A fed creature beside its mirror host: a fed Emberkin among Rimekin. Fire is the bane of everything in the room but one, and feeds that one. This is the sharpest thing the table can say, and it says it with no number above 150.

**One build beats everything?** No: every element has a host that walls it. **Every fight needs a different staff?** No: six hosts in eight are plain to any one element, and nothing with no host resists anything.

**A hook for the author's dungeons** ("builds that work for one but not the other"): the dungeon that holds a Fire spell can be held by Emberkin, so a player who already leans on fire cannot farm it, or by Rimekin, so the spell won there is the one that would have made it easy.

## The nine decisions

| # | This table | Why |
|---|---|---|
| D1 | Walls, one per host, pryable at 100; past the wall for a chosen few (fed) | A wall is the plainest lesson there is; one per host keeps it rare. Healing is kept for creatures the player has been warned about |
| D2 | Union: both walls, both banes | Falls out of the engine's rule because hosts set two cells; no ×4, no cancelling |
| D3 | Opposed pairs, four of them | Eight facts, each with its mirror, so learning one teaches two |
| D4 | Weakness pays in full (−100 against 100) | The Persona school: finding the bane is the fight |
| D5 | No single fallback; "no host" is the fallback | Physical has a wall like every other element, but most of the world has no host |
| D6 | Lore and codex; hosts are few and look their part | Eight things to recognise. A place should announce its host at the door |
| D7 | Yes, by status, from 100 to 75; a fed creature needs −50 only to stop the healing | Rewards the mono build that planned for it, weakly |
| D8 | Layers: more hosts, two-host bodies, fed creatures | The six steps above |
| D9 | Eight facts in four pairs | The smallest of the three tables to hold in the head |

## Risks and questions

- **Surprise walls feel bad with a locked staff.** This table needs a place to say what it holds before the player commits. If dungeons will not announce their hosts, do not pick this table.
- **Sense is bent in three cells.** Fire does not double on plants (it is plain to them), a golem can be poisoned, and endermen sit with the Gentry. Each buys the clean rule "one bane, one wall, each element once". *Question:* should Wrought and Shades also opt out of Poison? It is more sensible, and it gives Poison three walls where every other element has one.
- **Creepers as Thornkin** rests on their leafy look, not on anything in the game's data. *Question:* yes, or no host?
- **The slice's test ceiling.** The contract's random-loadout test sets "one hit, at most 20". A 10-damage line on its bane is 20 before any bonus and 26 with a +25% trinket. The ceiling would have to be measured against a target with no host, or raised.
- **Most of the overworld has no host**, so in open country the table does nothing. I think that is right (deer should not be a puzzle), but it means the table only lives in dungeons and at night.
- **Physical is a wall for Shades**, so a pure summoner cannot touch a ghost at all unless a minion spell names another element. **(fed)** A fed Shade would be healed by the summoner's own minions for as long as they kept swinging, and minions do not stop when told. I would not make any Shade fed until minions can be called off.
- **(fed) Healing through a caster's own area spells and triggers.** A free burst set off by a gem, or a chain from a kill, can land on a fed creature without the player aiming it. The engine marks free casts; whether a free cast may heal an enemy is not a question for a table, but this one makes it come up.
- **(fed) The pry assumes one status.** If a status that lowers resistance stacks, five of them turn a wall into a bane and a fed creature into a plain one. See the number sense.

---

# Table 2: Stock and Mark

## Premise

A field guide in two layers. A creature's **stock** is the line it comes from, and gives a full, medium-strength profile: several leanings, no walls but Poison's. A **mark** is what its home has done to it, and writes two or three cells over the stock. One mark, Blight, goes past the wall: poison feeds what is steeped in it. This pack's roster is already built this way: sixteen biome creepers, twenty-odd biome endermen, frozen, burned and drowned dead. One small table of marks sorts all of them.

The mood is natural history. Numbers are medium: you can fight anything with anything, but the wrong staff runs out of charges first.

## The stocks

| Stock | What it is | Examples |
|---|---|---|
| **Beast** | Warm-blooded animals | `minecraft:wolf`, `minecraft:ravager`, `alexsmobs:grizzly_bear`, `alexsmobs:tiger`, `alexsmobs:dropbear`, `twilightforest:boar`, `twilightforest:hostile_wolf` |
| **Folk** | Anything that speaks, bargains or wears a hat | `minecraft:pillager`, `minecraft:evoker`, `minecraft:witch`, `minecraft:piglin`, `twilightforest:redcap`, `twilightforest:kobold`, `twilightforest:troll`, `alexscaves:deep_one`, `minecraft:enderman` |
| **Crawler** | Insects, spiders, shelled things | `minecraft:spider`, `minecraft:silverfish`, `twilightforest:hedge_spider`, `twilightforest:pinch_beetle`, `alexsmobs:centipede_head`, `alexsmobs:tarantula_hawk`, `crittersandcompanions:jumping_spider` |
| **Growth** | Plants and fungi that move | `minecraft:creeper`, `creeperoverhaul:bamboo_creeper`, `mowziesmobs:foliaath`, `alexsmobs:bunfungus`, `alexsmobs:mungus`, `biomeswevegone:oddion`, `biomeswevegone:pumpkin_warden` |
| **Scaled** | Cold-blooded: reptiles, serpents, great lizards, fish | `alexsmobs:crocodile`, `alexsmobs:komodo_dragon`, `alexsmobs:rattlesnake`, `alexscaves:tremorsaurus`, `alexscaves:vallumraptor`, `twilightforest:naga`, `minecraft:guardian` |
| **Ooze** | Bodies with no fixed shape | `minecraft:slime`, `minecraft:magma_cube`, `twilightforest:maze_slime`, `betterend:end_slime`, `alexscaves:caramel_cube`, `alexsmobs:mimicube` |
| **Dead** | The dead that walk | `minecraft:zombie`, `minecraft:skeleton`, `minecraft:husk`, `rottencreatures:mummy`, `rottencreatures:dead_beard`, `variantsandventures:verdant`, `twilightforest:skeleton_druid` |
| **Made** | Golems, engines, bound objects | `minecraft:iron_golem`, `minecraft:snow_golem`, `twilightforest:carminite_golem`, `twilightforest:death_tome`, `alexscaves:magnetron`, `alexscaves:boundroid`, `artifacts:mimic` |
| **Wisp** | Spirits and living flames | `twilightforest:wraith`, `minecraft:vex`, `minecraft:phantom`, `minecraft:blaze`, `alexsmobs:spectre`, `mowziesmobs:lantern` |

Every creature gets exactly one stock.

## The grid, part one: stocks

A dot is an **empty cell: not set**, so it is 0 unless a mark sets it.

| Stock | Fire | Ice | Lightning | Arcane | Physical | Dark | Holy | Poison |
|---|---|---|---|---|---|---|---|---|
| Beast | −50 | 25 | · | · | · | −25 | 50 | −25 |
| Folk | · | · | −25 | 50 | · | −50 | · | · |
| Crawler | −25 | −50 | · | · | · | 25 | · | −25 |
| Growth | −50 | −25 | 50 | · | −25 | −25 | 25 | 25 |
| Scaled | 25 | −50 | · | · | · | · | · | 25 |
| Ooze | 25 | −50 | −25 | · | 50 | 50 | · | · |
| Dead | −25 | 50 | · | · | · | 75 | −50 | 100 |
| Made | 25 | · | −50 | −25 | 50 | 50 | · | 100 |
| Wisp | · | · | 25 | −50 | 75 | · | −25 | 100 |

**The number language.** ±25 is a leaning, there for flavour and for big hits. ±50 is the cell that defines the stock: each stock has one defining weakness. 75 is "nearly proof", used twice. 100 is only ever Poison's opt-out. No stock is above 100; the one fed cell in the table belongs to a mark.

**Why each defining cell is what it is:**

- **Beast, Fire −50:** every animal fears fire, and fur burns. Holy 50 because Holy judges, and an animal has done nothing.
- **Folk, Dark −50:** Dark is dread, and dread needs a mind. Arcane 50 because folk are the ones with charms and protections of their own.
- **Crawler, Ice −50:** the cold stops them. Dark 25 because they live in it.
- **Growth, Fire −50:** it burns. Lightning 50 because it is rooted and earthed.
- **Scaled, Ice −50:** cold blood.
- **Ooze, Ice −50:** it freezes solid. Physical 50 because a blow sinks in.
- **Dead, Holy −50:** the old rule. Dark 75 because dread and withering have nothing left to take.
- **Made, Lightning −50:** a current through the workings. Arcane −25 because whatever animates it can be unpicked.
- **Wisp, Arcane −50:** it is only a binding. Physical 75, not 100, so a summoner's minions still scratch it (a hit of 4 lands 1).

**Physical cells are only for bodies a blow does not work on** (Ooze, Made, Wisp). Hide, shell and plate are never a Physical resistance here, because the game's armour value already counts them and Physical is the one element armour reduces. Counting them twice would bury the summoner.

**Poison opt-outs:** Dead, Made, Wisp. Three stocks in nine.

**What each element is for, read down its column:**

| Element | Good against | Poor against |
|---|---|---|
| Fire | Beast, Growth (and Crawler, Dead a little) | marks, mostly (below) |
| Ice | Crawler, Scaled, Ooze | Dead |
| Lightning | Made (and Folk, Ooze a little) | Growth |
| Arcane | Wisp, Made | Folk |
| Physical | nothing much | Ooze, Made, Wisp; but never shut out |
| Dark | Folk (and Beast, Growth a little) | Dead, Made, Ooze |
| Holy | Dead, Wisp | Beast |
| Poison | the living | Dead, Made, Wisp (walls) |

Fire and Ice are the broad attackers against stocks. The marks are what take them away.

## The grid, part two: marks

A mark sets only the cells shown. It has a higher priority than any stock, so **its cells replace the stock's**; every other cell stays the stock's.

| Mark | What it is | Sets | Examples |
|---|---|---|---|
| **Ember** | Lives in fire and deep heat | Fire 75, Ice −50 | `minecraft:blaze`, `minecraft:magma_cube`, `minecraft:wither_skeleton`, `rottencreatures:burned`, `twilightforest:fire_beetle`, `endermanoverhaul:nether_wastes_enderman` |
| **Rime** | Lives in frost | Ice 75, Fire −50, Physical −25 | `minecraft:stray`, `rottencreatures:frostbitten`, `variantsandventures:gelid`, `creeperoverhaul:snowy_creeper`, `endermanoverhaul:snowy_enderman`, `yungscavebiomes:ice_cube` |
| **Tide** | Lives in water, soaked through | Lightning −50, Fire 50 | `minecraft:drowned`, `minecraft:guardian`, `alexscaves:deep_one`, `alexscaves:hullbreaker`, `creeperoverhaul:ocean_creeper`, `endermanoverhaul:coral_enderman` |
| **Stone** | Lives in rock; crusted, crystalled | Physical 50, Lightning 50 | `mowziesmobs:grottol`, `alexsmobs:rocky_roller`, `creeperoverhaul:dripstone_creeper`, `endermanoverhaul:cave_enderman` |
| **Veil** | From the thin edge of the realm | Arcane 75, Physical −25 | `minecraft:enderman`, `minecraft:endermite`, `minecraft:shulker`, `endermanoverhaul:end_enderman`, `alexsmobs:enderiophage`, `betterend:end_slime` |
| **Gloam** | Lives where no light comes | Dark 75, Holy −50 | `minecraft:warden`, `alexscaves:watcher`, `alexscaves:underzealot`, `alexscaves:gloomoth`, `creeperoverhaul:dark_oak_creeper` |
| **Blight** | Steeped in poison, rot or worse | Poison 150 **(fed)**, Fire −50 | `alexscaves:nucleeper`, `alexscaves:raycat`, `alexscaves:radgill`, `creeperoverhaul:swamp_creeper`, `variantsandventures:murk`, `rottencreatures:swampy` |

**Why a mark resists at 75 and not 100.** A mark covers a whole place. A wall on everything in a place is Table 1's sharpness, and this table is the medium one. At 75 a small hit still ticks for 1, and a −25 status brings it to 50.

**Why a mark's weakness is −50 and not −100.** For the same reason: it is shared by everything in the place. Double damage against a whole dungeon would make the keyed build walk through it. −50 saves a third of the charges, which is a real edge and not a free pass.

**(fed) Why Blight alone is fed, at 150.** A wall on Poison would say only what three stocks already say. A thing that lives in poison should be the one place where Poison is not merely wasted but wrong, and Poison is the right element to carry that: it is laid down as a zone and left, so the mistake is slow and visible. A 3-damage pulse heals 2 (or 1, by how a heal rounds; see the number sense), so the slice's eight-pulse zone gives back 16 health to each creature in it (or 8), between one and three of its 6-damage bolts. Its Fire −50 is the way out, and it is generous on purpose. The other marks stay at 75: a place whose every creature is healed by Fire or Ice, the two broadest elements, would be Table 1's sharpness in the medium table.

**Why Rime also gives Physical −25 and Veil too:** frozen things are brittle, and Veil creatures are thin. These are the only Physical weaknesses in the table besides Growth, and they are what a summoner hunts for.

## How kinds combine

One stock, any marks. Under the engine's rule as it stands: the mark's cells replace the stock's, cell by cell. Worked through:

| Creature | Stock + mark | Fire | Ice | Ltng | Arc | Phys | Dark | Holy | Pois |
|---|---|---|---|---|---|---|---|---|---|
| `rottencreatures:frostbitten` | Dead + Rime | **−50** | **75** | 0 | 0 | **−25** | 75 | −50 | 100 |
| `creeperoverhaul:snowy_creeper` | Growth + Rime | **−50** | **75** | 50 | 0 | **−25** | −25 | 25 | 25 |
| `minecraft:drowned` | Dead + Tide | **50** | 50 | **−50** | 0 | 0 | 75 | −50 | 100 |
| `minecraft:blaze` | Wisp + Ember | **75** | **−50** | 25 | −50 | 75 | 0 | −25 | 100 |
| `minecraft:enderman` | Folk + Veil | 0 | 0 | −25 | **75** | **−25** | −50 | 0 | 0 |
| `alexscaves:nucleeper` | Growth + Blight | **−50** | −25 | 50 | 0 | −25 | −25 | 25 | **150** |

Bold cells come from the mark. Where two marks sit on one creature, the one the place gave wins over the one the type carries.

**A mark given by a place, not by a type.** A kind is tied to entity types, so "everything in this dungeon is Rime-marked" cannot be said with kinds alone. It can be said today with a permanent status holding the same numbers, put on spawns by the place. But a status *adds* to the base where a kind's mark *replaces* a cell, so the same mark would behave two ways. **(fed)** And since a sum above 100 now heals, a place-given mark is no longer harmless: Rime's 75 as a status over the Dead's own Ice 50 is 125, and the frozen dead of that place would be healed by Ice without anyone having chosen it.

**An ask of the engine (optional): kinds in a "mark" group add to the stock instead of replacing its cell.** What it buys: one rule for marks whether a type carries them or a place gives them; marks that stack with each other; and stocks that still show through a mark (a Rime-marked Growth burns at −100). What it costs, and the healing rule raises the cost: every sum past 100 is a fed creature. Blight's 150 over a stock that already opts out of Poison would be 250. So under this rule the marks must be rewritten for adding (50 and −50, and Blight 50, which makes the bloodless stocks fed at 150 and the living ones merely resistant), and every stock-and-mark sum checked once. The table works without the ask, and after the author's answer on healing I would lean against asking: replacing a cell can never heal by accident.

## Balance reasoning

**One element.** Against stocks alone a mono build meets its defining weakness in one or two stocks of nine, a resistance in one to three, and walls only if it is Poison. It is never shut out, but a 50 or 75 doubles or quadruples the charges. A mono Fire staff is the best thing in a meadow and nearly dead weight in an Ember place.

**Two elements.** The comfortable build. The pairs worth having are the ones whose poor columns do not overlap: Fire with Lightning, Ice with Holy, Arcane with almost anything.

**A generalist.** Finds a −50 on nearly every creature, since every stock has one. Pays in depth, as always.

**What rewards and what punishes.** It rewards reading two things, the body and the place. It punishes Dark and Poison specialists hardest: Dark is resisted by four stocks and Poison is walled by three. Both are meant as hunters of the living, superb in a camp of Folk and Beasts and poor in a crypt. Holy is the mirror, a hunter of the unliving.

**What a place asks.** A place is a few stocks under one mark. The mark gives the whole place one shared weakness (the key) and one shared resistance (the lock), and the stocks decide whether your second element has work to do. A frozen barrow (Dead + Rime) says: Fire and Holy open it, Ice, Dark and Poison are nearly useless. A drowned hall (Dead + Tide) keeps the same bodies and flips the answer: Lightning and Holy open it, and Fire, so good next door, is halved.

**Layers of difficulty:**

1. One stock, no mark.
2. One stock under a mark: a key and a lock.
3. Several stocks under one mark: the key still works on all of them, the second element does not.
4. Two marks in one place: no shared key.
5. Marks whose lock covers the stock's weakness. Rime over Crawler (Ice −50 becomes Ice 75) takes away the element the body taught you to bring.
6. Own values for champions and bosses.

**One build beats everything?** No element is unresisted across stocks and marks; even Arcane meets Folk and Veil. **Every fight needs a different staff?** Nothing but Poison is ever shut out, and every stock has a −50 some element finds.

## The nine decisions

| # | This table | Why |
|---|---|---|
| D1 | Slopes; walls only for Poison's opt-out; one fed cell, Blight's Poison | With a locked staff the wrong build should run short, not stop dead. The single fed cell sits on the slowest element, in places that look poisonous |
| D2 | Layered: the mark writes over the stock, cell by cell | Uses the engine as it is; the ask would make it add |
| D3 | A free profile per stock, plus opposed pairs in the marks | Stocks carry sense, marks carry the simple "own element up, opposite down" |
| D4 | Roughly even on paper (±50), so it leans to the defender in charges | Monster Hunter's school: the wrong element is slower, never useless |
| D5 | Physical is the fallback: never weak by much, never walled | And armour already taxes it, so the table does not tax it again |
| D6 | The body tells the stock, the place tells the mark | Two reads, both possible before the fight; the place's mark can be known at home |
| D7 | Yes: every resistance but Poison's is below 100, so a status always moves it | 75 to 50 halves the casts needed, a real reward |
| D8 | Layers of marks, and marks that cover a stock's weakness | The six steps above |
| D9 | Heavy: nine rows of eight and seven marks | The cost of sense. The codex and Jade must carry it; nobody will hold it all |

## Risks and questions

- **It is the most to learn.** Seventy-two stock cells is a chart, not a tale. It leans hard on the codex showing a creature's row once met.
- **Replace-not-add surprises.** A Rime-marked Crawler loses its Ice weakness entirely. That is step 5 above and I think it is good, but a player will meet it as a surprise once.
- **Fire and Ice are the best columns against stocks**, held down only by marks. In a pack with few marked places they would rule. *Question:* how common are marked places meant to be?
- **Endermen as Folk + Veil** makes them weak to Dark. *Question:* are they folk, or a tenth stock of their own?
- **Blazes as Wisp** means a Physical minion does a quarter to them.
- **Sorting 430 creatures into nine stocks** is real work, though entity type tags do most of it and many stocks match tags the game or the mods already ship.
- **(fed) Blight punishes the element already punished most.** Poison is walled by three stocks and now feeds one mark. I think the look of a Blight place makes it fair, but if Poison turns out weak in play, drop Blight to 100 first.
- **(fed) Place-given marks can heal by accident** (the Rime example above). Any place that gives a mark as a status needs its sums checked against every stock it spawns.
- *Question:* the ask above. Do marks add? After the healing answer I lean no.

---

# Table 3: Tells

## Premise

There are no rows. A **tell** is one thing you can see about a creature, and each tell sets **one single cell**. Eight tells are soft spots, one per element. Eight are proofs, one per element. A creature is whatever bundle of tells its body shows: a skeleton is brittle, unhallowed, mindless and bloodless, and that is its whole entry.

The mood is gentle and observant. Nothing but Poison is ever a wall. The table never tells a player "you cannot"; it tells an attentive player "this would go half again as well".

## The tells

**Soft spots**, each −50 to one element:

| Tell | Element | What you see | Examples |
|---|---|---|---|
| **Tinder** | Fire | It would burn or melt: leaf, wood, fungus, wrappings, snow, ice | `minecraft:creeper`, `creeperoverhaul:bamboo_creeper`, `mowziesmobs:foliaath`, `alexsmobs:bunfungus`, `rottencreatures:mummy`, `minecraft:snow_golem`, `twilightforest:ice_crystal` |
| **Heat-hungry** | Ice | It needs warmth to move: reptiles, insects, and things born of fire | `alexsmobs:crocodile`, `alexsmobs:komodo_dragon`, `alexscaves:tremorsaurus`, `minecraft:spider`, `twilightforest:naga`, `minecraft:blaze`, `minecraft:magma_cube` |
| **Conductor** | Lightning | Metal on it or in it, or soaked through | `minecraft:iron_golem`, `alexscaves:magnetron`, `alexscaves:ferrouslime`, `twilightforest:lower_goblin_knight`, `minecraft:drowned`, `minecraft:guardian`, `minecraft:slime` |
| **Bound** | Arcane | Held together by a working, not by flesh | `minecraft:iron_golem`, `minecraft:vex`, `twilightforest:carminite_golem`, `twilightforest:death_tome`, `twilightforest:wraith`, `alexscaves:teletor`, `mowziesmobs:lantern` |
| **Brittle** | Physical | Bone, crystal, ice, or thin as a reed | `minecraft:skeleton`, `minecraft:stray`, `minecraft:bogged`, `twilightforest:skeleton_druid`, `alexsmobs:skelewag`, `mowziesmobs:grottol`, `minecraft:enderman` |
| **Minded** | Dark | It thinks, so it can dread | `minecraft:pillager`, `minecraft:vindicator`, `minecraft:witch`, `minecraft:piglin`, `twilightforest:redcap`, `twilightforest:kobold`, `alexscaves:underzealot` |
| **Unhallowed** | Holy | Dead and walking, or a thing of shadow | `minecraft:zombie`, `minecraft:skeleton`, `minecraft:phantom`, `minecraft:wither_skeleton`, `twilightforest:wraith`, `rottencreatures:undead_miner`, `minecraft:warden` |
| **Thin-blooded** | Poison | Small and quick; a little poison goes a long way | `minecraft:silverfish`, `minecraft:endermite`, `minecraft:bee`, `twilightforest:swarm_spider`, `twilightforest:mosquito_swarm`, `alexsmobs:crimson_mosquito`, `crittersandcompanions:jumping_spider` |

**Proofs**, each a resistance to one element:

| Tell | Element | Value | What you see | Examples |
|---|---|---|---|---|
| **Fireborn** | Fire | 75 | It lives in flame | `minecraft:blaze`, `minecraft:magma_cube`, `minecraft:strider`, `rottencreatures:burned`, `alexsmobs:laviathan`, `twilightforest:fire_beetle` |
| **Frostborn** | Ice | 75 | It lives in frost | `minecraft:stray`, `minecraft:polar_bear`, `twilightforest:yeti`, `twilightforest:winter_wolf`, `alexsmobs:froststalker`, `creeperoverhaul:snowy_creeper` |
| **Grounded** | Lightning | 50 | Rooted, or made of rock | `mowziesmobs:foliaath`, `mowziesmobs:grottol`, `alexsmobs:rocky_roller`, `creeperoverhaul:dripstone_creeper`, `creeperoverhaul:cave_creeper` |
| **Veiled** | Arcane | 50 | It works magic of its own, or steps between places | `minecraft:enderman`, `endermanoverhaul:end_enderman`, `minecraft:shulker`, `minecraft:evoker`, `minecraft:witch`, `alexscaves:licowitch` |
| **Bodiless** | Physical | 50 | Mist, swarm or jelly: a blow passes through or sinks in | `twilightforest:wraith`, `minecraft:vex`, `minecraft:phantom`, `twilightforest:mosquito_swarm`, `alexsmobs:spectre`, `minecraft:slime`, `betterend:end_slime` |
| **Mindless** | Dark | 50 | Nothing in it to frighten | `minecraft:zombie`, `minecraft:skeleton`, `minecraft:iron_golem`, `minecraft:slime`, `minecraft:creeper`, `alexscaves:boundroid` |
| **Guileless** | Holy | 50 | A plain animal, with nothing to answer for | `minecraft:wolf`, `alexsmobs:grizzly_bear`, `alexsmobs:tiger`, `twilightforest:boar`, `twilightforest:deer`, `alexscaves:vallumraptor` |
| **Bloodless** | Poison | 100 | Bone, stone, metal, ice or spirit: nothing to carry it | `minecraft:skeleton`, `minecraft:iron_golem`, `twilightforest:wraith`, `mowziesmobs:grottol`, `twilightforest:ice_crystal`, `minecraft:blaze` |

## The grid

The grid is the two lists above. Each tell fills one cell and **every other cell is empty, meaning not set**. Laid out by element, the whole table is:

| | Fire | Ice | Lightning | Arcane | Physical | Dark | Holy | Poison |
|---|---|---|---|---|---|---|---|---|
| **Soft spot** | Tinder −50 | Heat-hungry −50 | Conductor −50 | Bound −50 | Brittle −50 | Minded −50 | Unhallowed −50 | Thin-blooded −50 |
| **Proof** | Fireborn 75 | Frostborn 75 | Grounded 50 | Veiled 50 | Bodiless 50 | Mindless 50 | Guileless 50 | Bloodless 100 |

Sixteen kinds, sixteen filled cells. A creature's row is the union of its tells:

| Creature | Its tells | Fire | Ice | Ltng | Arc | Phys | Dark | Holy | Pois |
|---|---|---|---|---|---|---|---|---|---|
| `minecraft:zombie` | Unhallowed, Mindless | 0 | 0 | 0 | 0 | 0 | 50 | −50 | 0 |
| `minecraft:skeleton` | Brittle, Unhallowed, Mindless, Bloodless | 0 | 0 | 0 | 0 | −50 | 50 | −50 | 100 |
| `minecraft:stray` | the skeleton's, and Frostborn | 0 | 75 | 0 | 0 | −50 | 50 | −50 | 100 |
| `minecraft:drowned` | Conductor, Unhallowed, Mindless | 0 | 0 | −50 | 0 | 0 | 50 | −50 | 0 |
| `minecraft:creeper` | Tinder, Mindless | −50 | 0 | 0 | 0 | 0 | 50 | 0 | 0 |
| `creeperoverhaul:snowy_creeper` | Tinder, Mindless, Frostborn | −50 | 75 | 0 | 0 | 0 | 50 | 0 | 0 |
| `minecraft:spider` | Heat-hungry | 0 | −50 | 0 | 0 | 0 | 0 | 0 | 0 |
| `minecraft:iron_golem` | Conductor, Bound, Mindless, Bloodless | 0 | 0 | −50 | −50 | 0 | 50 | 0 | 100 |
| `minecraft:blaze` | Heat-hungry, Bound, Fireborn, Bloodless | 75 | −50 | 0 | −50 | 0 | 0 | 0 | 100 |
| `twilightforest:wraith` | Bound, Unhallowed, Bodiless, Bloodless | 0 | 0 | 0 | −50 | 50 | 0 | −50 | 100 |
| `minecraft:enderman` | Brittle, Veiled | 0 | 0 | 0 | 50 | −50 | 0 | 0 | 0 |
| `twilightforest:redcap` | Minded | 0 | 0 | 0 | 0 | 0 | −50 | 0 | 0 |
| `alexsmobs:grizzly_bear` | Guileless | 0 | 0 | 0 | 0 | 0 | 0 | 50 | 0 |
| `alexscaves:tremorsaurus` | Heat-hungry, Guileless | 0 | −50 | 0 | 0 | 0 | 0 | 50 | 0 |
| `mowziesmobs:grottol` | Brittle, Grounded, Bloodless | 0 | 0 | 50 | 0 | −50 | 0 | 0 | 100 |

**Poison opt-out** is the Bloodless tell alone, and it is kept narrow on purpose: bone, stone, metal, ice and spirit. Rotting flesh still carries poison, so a zombie can be poisoned and a skeleton cannot.

## How kinds combine

By union, under the engine's rule as it stands. Each tell sets a different cell, or the same cell from the same list, so tells never fight over a value. Priority only matters if a creature were given both the soft spot and the proof for one element, and the sorting rule forbids it: **never both tells of one element on one creature**. (If it happens by mistake, proofs carry the higher priority, so the error is on the safe side.)

Two more sorting rules keep the table fair:

- **Any creature with a proof has at least one soft spot.** Nothing is only harder.
- **At most four tells on an ordinary creature.** More than that is a champion.

## Balance reasoning

**Why −50.** It is the smallest weakness that every hit feels (3 becomes 5, 6 becomes 9, 10 becomes 15). It is also about what a well-built staff adds: the slice's one Fire trinket gives +25%, and a matching inscription would bring a specialist to roughly +50%. So reading a creature correctly is worth about as much as the gear, which is the point of the table: attention is a kind of equipment.

**Why proofs are 50, and the two "born" ones 75.** At 50 the wrong element costs double the charges, which with no fallback attack is a real price, yet it still works. Fire against a thing that lives in flame should be worse than that without being nothing, and at 75 a 3-damage pulse still ticks for 1.

**Why only Poison walls.** The author's rule asks for an opt-out, and an opt-out is a wall by nature. It is the one "you cannot" in the table, and the look that gives it (no flesh) is the easiest of all to read.

**Nothing here is fed, on purpose.** The author's later answer lets a resistance above 100 heal. This table does not use it: no tell is above 100, and a champion's own values stop at 75. A table whose promise is "the wrong spell is only slower" cannot also hold a creature the wrong spell heals. The rule still reaches it from outside in one way: tells never add to each other, but a status does, so anything that raises a resistance on a Bloodless creature (100) would make Poison feed it. If the author wants one fed creature in this table, it should be a boss with its own values, outside the tells.

**One element.** Works everywhere, short of a Poison build meeting the Bloodless. It finds its soft spot on a minority of creatures and its proof on another minority. The specialist's stacked bonuses multiply with the soft spot (about 2.25 times a plain hit where both apply) and cushion the proof (about 0.75).

**Two elements.** Finds a soft spot on most things with four tells, since those usually carry two.

**A generalist.** Finds a soft spot on nearly everything. This table is kindest to generalists of the three, and that is its known lean: here the generalist's +50% from reading is set against the specialist's +50% from gear, and they come out near even on plain creatures.

**What a place asks.** Less than the other tables. A place does not refuse builds; it prices them. A crypt of skeletons prices Physical and Holy cheaply and Dark dearly, and shuts Poison.

**Layers of difficulty come from the count of tells**, which is a number a designer can turn like a dial:

| Tier | Soft spots | Proofs | Reads as |
|---|---|---|---|
| Common | 1 to 2 | 0 to 1 | Most elements are plain or good |
| Hardened | 1 | 2 | Find the one opening |
| Champion | 1 | 3, with own values up to 75 | Half the staff is taxed |
| Boss | own values | own values | Outside the table |

A place gets harder by fielding bodies with fewer openings and more proofs, and by mixing bodies whose openings differ.

**One build beats everything?** It can *work* everywhere, and that is the design; it cannot be *best* everywhere, since each element's soft spot sits on a minority. **Every fight needs a different staff?** Never: nothing short of Poison is shut out.

## The nine decisions

| # | This table | Why |
|---|---|---|
| D1 | Slopes. One wall, Poison's. Nothing fed | The staff is locked, the audience is mixed, and the charge tax is punishment enough |
| D2 | Union of single cells | The cleanest answer the engine's rule allows: nothing overrides anything |
| D3 | Two facts per element: who fears it, who shrugs it | The chart is turned on its side. A player learns an element, not a bestiary |
| D4 | Weakness is the star; resistance is the smaller half | Most creatures carry more soft spots than proofs, to make up for 50 costing more than −50 pays |
| D5 | Every element is a fallback | Nothing is shut out, so the question mostly goes away |
| D6 | By eye, in the fight | The tells are looks: bone, leaf, metal, mist. No codex needed to guess right |
| D7 | Yes, everywhere but the Bloodless | A −25 status turns a 50 into a 25, which is nearly nothing |
| D8 | Layers by count of tells | The dial above |
| D9 | Sixteen words, each a plain look | More names than Table 1, but none needs remembering: each says what it does |

## Risks and questions

- **It may be too gentle to do the job the author set.** "Builds that work for one but not the other" is weakest here: the wrong build is slower, not stopped. The charge tax has to carry it. If charges turn out generous in play, this table does little.
- **The generalist may simply be right.** If element bonuses on gear come to less than about +50%, four elements beat one everywhere. The table is tuned against a number that is not designed yet.
- **Dark has the biggest proof population** (the dead, the made, oozes, plants are all Mindless). Dark is a hunter of thinking things here, as in Table 2. *Question:* is that the Dark the author has in mind?
- **Guileless makes Holy poor against every plain animal**, a large part of the roster. I like what it says; it does halve Holy in open country.
- **Tagging is the cost.** Sixteen tells across some 430 creatures. Each is a judgement by look, and each is an entity type tag, so the pack's data does it and the work can be shared out.
- *Question:* should the tells show in Jade and the codex as plain labels (as the author's "a qualia should be granted" suggests)? This table gains the most from it.

---

# The three compared

| | Bane and Wall | Stock and Mark | Tells |
|---|---|---|---|
| Sharpness | Sharp: double or nothing | Medium: 25 to 75 | Gentle: 50s, one wall |
| Uses healing above 100 | Yes: chosen creatures are fed by their host's wall (150) | Once: the Blight mark's Poison (150) | No, on purpose |
| Kinds | 8 hosts | 9 stocks and 7 marks | 16 tells |
| Cells filled | 16 | about 60 | 16 |
| A creature has | one host, sometimes two | one stock, plus marks | two to four tells |
| How it is learned | as lore, eight facts | from the codex | by eye |
| Kinds combine by | union (two cells each) | mark over stock | union (one cell each) |
| Engine as it stands? | yes | yes; one optional ask (marks add) | yes |
| Mono build | superb, with one shut door | workable, often taxed | workable everywhere |
| Generalist | safe, half-banes | safe, shallow | favoured |
| Best at | dungeons with a clear ask; memorable fights | sense, depth, and sorting this pack's many variants | fairness with a locked staff; new players; open country |
| Worst at | open country (most things have no host); surprise walls | being learnable | forcing a build |
| Biggest risk | a locked staff at the wrong door | nobody holds the chart in their head | too soft to matter |

**They are not as exclusive as they look.** Because the engine fills each element from the highest-priority kind that sets it, sparse kinds can sit on top of other kinds. That allows a mixed design nobody has to ask the engine for.

## A recommendation, for what it is worth

**Tells for the whole world, with Table 1's hosts kept for the places that should bite.**

- Tells is the only one of the three that is hard to make unfair, and unfairness is what a locked staff punishes most. It also covers open country, where the other two are either silent (Table 1) or heavy (Table 2).
- Its weakness is that it forces nothing. The author's dungeons want forcing. A dungeon's creatures can carry a host from Table 1 as a higher-priority kind: its wall and bane overwrite two cells, and the tells still fill the rest. The sharpness then lives exactly where a place has announced itself, and nowhere else. Fed creatures would then exist only in those places, as each one's great creature, which is where healing does the least harm to a player who did not know.
- Table 2 has the best ideas for this pack's roster, the marks above all. If the author wants the world to make *sense* more than he wants it to be learnable, it is the one, and its marks could also be borrowed on their own as a layer over either of the others.

If only one may be taken whole and unmixed: Table 2 for a pack played mostly by the author and his technical friends, Table 3 for one where the newest player must never be stuck.

---

# For the plan session

**Asks of the engine.** One, optional, in Table 2: kinds in a "mark" group add to the stock's value instead of replacing it. After the author's answer on healing I lean against it, since adding can heal by accident and replacing cannot. Tables 1 and 3 ask for nothing. Nothing asks for a ninth element or a resistance that changes with health.

**Which tables use healing above 100.** Table 1: yes, as its top two layers, through a creature's own value of 150 (no kind is above 100). Table 2: once, the Blight mark's Poison 150. Table 3: no, deliberately, with the reason given there. The first draft used values above 100 as "sealed" walls a status could not pry; that idea is gone, since such a value now heals.

**What the healing rule leaves open, for the contract and not for a table:**

- **Which way a heal rounds.** The formula is settled (150 heals half the hit); the rounding of odd numbers is not. It decides whether a 3-damage pulse heals 1 or 2 at 150, and whether it heals at all at 125. The number sense shows both.
- **Whether a hit that heals spends a ward, sets off triggers, counts as a kill assist or draws anger.** In the damage function resistance comes before wards, so I assume a healing hit never reaches the ward.
- **Players: settled.** The author capped a player at 100, so no element can heal a player. Still worth a line in the contract: where the cap is applied. If it is applied to the sum at each hit, a player at 125 from trinkets who takes a −25 status is still at 100, which makes stacking past the cap a hidden shield against such statuses. If the stored sum is cut to 100 first, the status brings the player to 75.
- **Free casts and chains** can heal a fed creature unaimed (Table 1's risks).
- **A status that lowers resistance, in `stack` mode,** has no floor to stop it. Every "pry" here assumes it counts once.

**Things the tables use that are not asks, but should be known:**

- A permanent status as a per-creature mark given by a place. Whether a place can put a status on its spawns is dungeon design, not the engine.
- Table 1's banes can pass the slice's "one hit, at most 20" test ceiling.

**What I could not confirm:**

- **What each creature is.** Creatures were sorted from what I know of these mods, not from their jars or models. The IDs are checked against the dump; the natures (that a `teletor` is a made thing, that a `shadow_walker` is not a spirit) are not. A few I was unsure of I left out.
- **Which creatures stay.** B-022 has not trimmed the roster. Twilight Forest examples outside decision 0011's shortlist (the yeti, the naga, the goblin knights and others) may go.
- **The author's "It can go over 100% (doubling)".** Read here, with the later answer on healing, as "no clamp at either end". No kind is set below −100, so none depends on the low end.
- **The author's later answers themselves.** I have them from the brief's added line and the plan session's two messages, the second quoting the author: "A player can't pass 100% resistance. Yeah that could be problematic for balance otherwise. And yes, the expected healing formula is right." Which way a heal rounds is the one part still assumed.
- **The size of element bonuses on gear.** Table 3's ±50 is argued against roughly +50% of stacked bonuses; only the slice's +25% trinket exists on paper.
- **Facts about other games** are from memory, not looked up for this file. They are well-known, but none was checked against a source today.
