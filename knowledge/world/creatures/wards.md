---
title: Wards
summary: The ward block — tokens that imprint kinds of creature on it, which spawns it refuses, where it keeps what it knows, and what one spawn costs.
kind: spec
status: active
updated: 2026-12-30
relates_to:
  - knowledge/world/creatures/index.md
  - knowledge/world/creatures/guardians.md
  - knowledge/world/creatures/roster-and-spawns.md
  - knowledge/world/creatures/sheerie.md
---

# Wards

A ward (`faetouched:ward`) is a block that keeps chosen creatures from spawning around it. What it keeps away is imprinted on it with tokens.

> **Status ([issue 27](https://github.com/acemagex/Faetouched/issues/27)):** built, with four tokens. No recipe, and nothing gives a ward or a token yet: that waits for the quests.

## Invariants (Author Calls, 2026-11-24 and 2026-12-30)

- **Always active and free:** no fuel, no upkeep.
- **Natural spawns only.** Spawners, eggs, commands, raids and all else still work.
- **For everybody,** 64 blocks to every side ("a whole small village with a single ward"), in a round column from the bottom of the world to its top.
- **Any player with a token** can imprint it on any ward, or take the imprint off again. The token isn't used up.
- **A token stands for one creature or a group.** A ward takes any number of tokens.
- **Whoever comes in or goes out reads a line above the hotbar:** "Warded against: Undead, Spiders", and "You leave the ward's reach".
- **It counts only while it is loaded,** and never loads land.
- **No recipe:** wards and tokens are rewards of repeatable quests.

**The pack's own creatures** (author call, 2026-12-30): each decides by a line in its file whether it heeds wards. [Guardians](guardians.md) never do, and neither does a creature that isn't hostile: "non-hostile mobs definitely don't need to be warded". So the [Sheerie](sheerie.md) comes past every ward, and no token may name such a creature.

| How it appears | What keeps it away |
|---|---|
| At a place that Instinct chooses, by its [guardian file](../../../suite/instinct/docs/places.md#wards) | A ward with a token that names it, and only if the file says `"wards": true`. **No line means that it never heeds a ward.** No creature has the line yet: the Leshy's file is without it |
| By an ordinary spawn, as vanilla monsters do | A ward with a token that names it. No line is needed; to have it ignore wards, leave it out of every token. None of ours appears so yet |
| By a command, a test or another creature | Nothing |

## Using One

| Do | What happens |
|---|---|
| Right-click it with a token | The token's creatures are imprinted. The same token again takes them off |
| Right-click it with anything else | It says what it keeps away |
| Break it (a pickaxe is fastest) | It drops itself, without its imprints |

Two wards whose areas overlap both count. A held button imprints once, not on and off again.

## The Tokens

Vanilla groups for now. They go again when the vanilla monsters do.

| Token | Vanilla creatures | Others today |
|---|---|---|
| `undead` | the tag `#minecraft:undead`: zombie, zombie villager, husk, drowned, zombified piglin, zoglin, zombie horse, skeleton, stray, bogged, wither skeleton, skeleton horse, wither, phantom | what mods add to the tag: seven of the Twilight Forest's, Alex's Caves' brainiac, Regions Unexplored's ashen |
| `spiders` | spider, cave spider | none; the Twilight Forest's spiders are not in it |
| `creepers` | creeper | none |
| `endermen` | enderman | none |

Read in the game by test W1, which writes the full list into its results.

## Adding a Token

Tokens and the radius are in `minecraft/kubejs/data/faetouched/wards.json`. `kinds` lists creatures by ID, or by tag with a `#`:

```json
"spiders": { "name": "Spiders", "kinds": ["minecraft:spider", "minecraft:cave_spider"] }
```

1. Add the line. Its key names the item: `spiders` gives `faetouched:ward_token_spiders`, and its `name` stands in the item's own name.
2. Add the item and its texture to `reference/dumps/extra-ids-wards.txt`, and a texture (a placeholder comes from `tools/placeholder-art.json`).
3. Start the game anew: items are made at the start.

The kinds, the tags and the radius of tokens that exist already change with `/reload`. **For the pack's own creatures use a tag for each group,** so that a new creature joins its token by joining the tag. A token that leaves the file stays on its wards and stands for nothing.

## How It Works

Block and items: `minecraft/kubejs/startup_scripts/faetouched_wards.js`. All else: `minecraft/kubejs/server_scripts/faetouched_wards.js`.

- **When it is asked:** the game first rolls a place, looks at distance, light and room, and makes the creature. Only then KubeJS asks (`EntityEvents.checkSpawn`). So a ward is asked once for each creature that is about to appear, not for the thousands of places tried in vain.
- **What counts** is the block entity: the names of its tokens.
- **The list** of all imprinted wards is in the server's saved data, one text for each dimension, so that a spawn needs no block entity. A ward puts itself on it when it is imprinted, on its first tick after loading and every 5 seconds.
- **The squares:** the script sorts the list into squares of the map as wide as a ward's area, once after each change. So a ward lies in four squares at most, whatever its reach is, and a spawn looks at one, and asks the world only for a ward that would refuse it.
- **A ward that is gone** without a player breaking it (a drill, an explosion, a command) leaves the list when it would refuse a spawn, or when a player comes into its reach.
- **A rider** is asked about like any other creature: one natural spider in a hundred carries a skeleton. The game sets it on the spider even when it is refused, and the spider would then stand still for good, so the script takes it off again.
- **Instinct asks too,** through `InstinctApi.keepsAway`, right before it settles on a home for a creature whose file heeds wards.
- **Other scripts** ask `wardAgainst(level, kind, x, z)`: the ward that keeps this kind away from there, or `null`.

**It doesn't lower how many creatures there are.** The game goes on until its limit is reached, so what a ward refuses can appear outside its reach instead.

**On a server that shows little land** (a view distance under 12 chunks), a ward near the edge of the loaded land may not be loaded while creatures spawn within its reach. There it doesn't count.

## What It Costs

Measured by test W1 on a server with the pack, three runs on 2026-12-30 with a reach of 64 blocks, after warming up. 1,000 microseconds are one millisecond, and a tick has 50 of those.

| What | Microseconds |
|---|---|
| One spawn that isn't natural (what KubeJS costs by itself) | 10 to 13 |
| One natural spawn, no ward in the world | 21 to 22 |
| One ward in the world, out of reach | 21 to 24 |
| One ward, and it refuses | 43 to 55 |
| 200 wards far apart, and one refuses | 16 to 34 |
| 200 wards within a few blocks, and the last one refuses | 270 to 310 |
| A loaded ward's look at its own line, every 5 seconds | 9 to 10 |
| The look at where one player is, every second, 200 wards in the world | 11 to 13 |
| The squares of 200 wards made anew, after a change only | 1,000 to 1,400 |

In a client at night, with every new creature taken away again at once so that more kept coming, the game asked for 67 natural spawns a second at the most. If all of them were refused, that is about 0.2 milliseconds a tick.

**What counts is how many wards reach over one place, not how many there are.** The dearest moment is a click with a token in a world with very many wards.

## Tests

- **W1 in the test world** (`/testworld start W1`): what is refused and let through, the edge of its reach, the groups, a rider, land that isn't loaded, the imprint taken off, the block replaced and broken, the script starting from the saved data alone, and the cost.
- **A look in a hidden client,** with a real key, a night's own spawns and the world opened a second time: [prototypes/wards](../../../prototypes/wards/README.md).

## Art Needed (placeholders now)

- `minecraft/kubejs/assets/faetouched/textures/block/ward.png`
- `minecraft/kubejs/assets/faetouched/textures/item/ward_token_undead.png`, `ward_token_spiders.png`, `ward_token_creepers.png` and `ward_token_endermen.png` beside it
