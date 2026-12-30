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
---

# Wards

A ward (`faetouched:ward`) is a block that keeps chosen creatures from spawning around it. What it keeps away is imprinted on it with tokens.

> **Status ([issue 27](https://github.com/acemagex/Faetouched/issues/27)):** built, with one token for testing, zombies. The radius and the first real tokens wait for the author. No recipe, and nothing gives a ward yet.

## Invariants (Author Calls, 2026-11-24)

- **Always active and free:** no fuel, no upkeep.
- **Natural spawns only.** Spawners, eggs, commands, raids and all else still work.
- **For everybody,** in a column of full height, from the bottom of the world to its top.
- **Any player with a token** can imprint it on any ward, or take the imprint off again. The token isn't used up.
- **A token stands for one creature or a group.** A ward takes any number of tokens.
- **Whoever comes in or goes out reads a line above the hotbar:** "Warded against: Zombie", and "You leave the ward's reach".
- **It counts only while it is loaded,** and never loads land.
- **No recipe:** wards and tokens are rewards of repeatable quests.

A ward stops ordinary spawns only, so it doesn't keep a [guardian](guardians.md) away (author call, 2026-12-30).

## Using One

| Do | What happens |
|---|---|
| Right-click it with a token | The token's creatures are imprinted. The same token again takes them off |
| Right-click it with anything else | It says what it keeps away |
| Break it (a pickaxe is fastest) | It drops itself, without its imprints |

Two wards whose areas overlap both count. A held button imprints once, not on and off again.

## Adding a Token

Tokens and the radius are in `minecraft/kubejs/data/faetouched/wards.json`. `kinds` lists creatures by ID, or by tag with a `#`:

```json
"zombie": { "name": "Zombie", "kinds": ["minecraft:zombie"] }
```

1. Add the line. Its key names the item: `zombie` gives `faetouched:ward_token_zombie`.
2. Add the item and its texture to `reference/dumps/extra-ids-wards.txt`, and a texture (a placeholder comes from `tools/placeholder-art.json`).
3. Start the game anew: items are made at the start.

The kinds, the tags and the radius of tokens that exist already change with `/reload`. **For the pack's own creatures use a tag for each group,** so that a new creature joins its token by joining the tag. A token that leaves the file stays on its wards and stands for nothing.

## How It Works

Block and items: `minecraft/kubejs/startup_scripts/faetouched_wards.js`. All else: `minecraft/kubejs/server_scripts/faetouched_wards.js`.

- **When it is asked:** the game first rolls a place, looks at distance, light and room, and makes the creature. Only then KubeJS asks (`EntityEvents.checkSpawn`). So a ward is asked once for each creature that is about to appear, not for the thousands of places tried in vain.
- **What counts** is the block entity: the names of its tokens.
- **The list** of all imprinted wards is in the server's saved data, one text for each dimension, so that a spawn needs no block entity. A ward puts itself on it when it is imprinted, on its first tick after loading and every 5 seconds.
- **The squares:** the script sorts the list into squares of the map as wide as a ward's area, once after each change. A spawn looks at one square, and asks the world only for a ward that would refuse it.
- **A ward that is gone** without a player breaking it (a drill, an explosion, a command) leaves the list when it would refuse a spawn, or when a player comes into its reach.
- **Other scripts** ask `wardAgainst(level, kind, x, z)`: the ward that keeps this kind away from there, or `null`.

**It doesn't lower how many creatures there are.** The game goes on until its limit is reached, so what a ward refuses can appear outside its reach instead.

## What It Costs

Measured by test W1 on a server with the pack, two runs on 2026-12-30, after warming up. 1,000 microseconds are one millisecond, and a tick has 50 of those.

| What | Microseconds |
|---|---|
| One spawn that isn't natural (what KubeJS costs by itself) | 13 to 19 |
| One natural spawn, no ward in the world | 19 to 26 |
| One ward in the world, out of reach | 20 to 30 |
| One ward, and it refuses | 49 to 73 |
| 200 wards far apart, and one refuses | 44 to 50 |
| 200 wards within a few blocks, and the last one refuses | 330 to 370 |
| A loaded ward's look at its own line, every 5 seconds | 11 |
| The look at where one player is, every second, 200 wards in the world | 11 to 12 |
| The squares of 200 wards made anew, after a change only | 1,400 to 1,700 |

In a client at night, with every new creature taken away again at once so that more kept coming, the game asked for 67 natural spawns a second at the most. If all of them were refused, that is about 0.2 milliseconds a tick.

**What counts is how many wards reach over one place, not how many there are.** The dearest moment is a click with a token in a world with very many wards.

## Tests

- **W1 in the test world** (`/testworld run W1`): what is refused and let through, tags, land that isn't loaded, the imprint taken off, the block replaced and broken, the script starting from the saved data alone, and the cost.
- **A look in a hidden client,** with a real key, a night's own spawns and the world opened a second time: [prototypes/wards](../../../prototypes/wards/README.md).

## Art Needed (placeholders now)

- `minecraft/kubejs/assets/faetouched/textures/block/ward.png`
- `minecraft/kubejs/assets/faetouched/textures/item/ward_token_zombie.png`, and one for each token to come
