---
title: "Trellis Gardening Gameplay Rules"
summary: "Plot staking, 2-layer board, edge rules, 6 gardening tool modes, charges/mana, pollination, crossbreeding, pests/weeds, and party unlocks."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/trellis/src/main/java/dev/acemagex/trellis/core/rules/**
depends_on:
  - suite/trellis/docs/architecture.md
---
# Trellis Gameplay Rules & Mechanics

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.7.0`) runs a real-time gardening stint on a staked plot of real blocks. Players plant four distinct seed species, manage shared tool charges and mana, crossbreed magical hybrids, defend them against pests and weeds, and unlock bred species upon winning.

## Staking, Board Layers & Edge Rules

- **Staking:** Right-clicking two opposite ground corners at the same Y height with `trellis:gardening_tool` stakes a rectangular `heddle:zone` (`trellis:plot`, `max_size: [26, 3, 26]`, survival mode only). A click on anything but `#trellis:plot_ground` is no corner, and leaves the one marked.
  - **Interior size:** `4×4` to `24×24` tiles, surrounded by a 1-tile **outermost edge** ring (max board `26×26`).
  - **Ground requirement:** Every layer-0 block must match `#trellis:plot_ground` (`#minecraft:dirt` or `trellis:soil` left by a prior garden) with air or something `#minecraft:replaceable` above (layers 1–2), never water or another fluid.
  - **No hard plot-size rule yet:** The tool that begins a garden says how many tiles the seeds want and how many there are; the generator reduces rocks/obstacles as needed (or omits them entirely on interiors smaller than the sum).
- **Two-layer board:** Layer 0 is `trellis:soil`; layer 1 holds rocks, grass, weeds, plants, obstacles, or air; layer 2 is cleared air headroom. Starting a stint replaces layer 0/1 permanently — plots do not revert afterward.
- **Outer edge rules:** Reserved for pest and weed spawning. Players **cannot till, plant, or trowel onto the edge**, but **may cut weeds and attack pests on the edge** normally.

## Beginning a Session & Shared Party

- **Four distinct seeds:** Beginning on a staked plot consumes **exactly 4 `trellis:seed` items of 4 different species** from the player who begins (never returned, win or fail).
- **Validation (`GardenBegins`):** Refuses players `> 8` blocks away, invalid plots, crossbreed species the player has not yet unlocked, missing inventory seeds, or seed sets that cannot reach the tier's required crossbreeding round through the pair table (without revealing pairs).
- **Tier & starting pool:** Session **tier (`1`–`11`) equals the highest-tier seed brought** (combined difficulty is passed into generation for future tuning but sets nothing today). The session starts with **2 seeds of each of the 4 species** in its shared seed hand and **10 mana**.
- **Shared party (`party` setting, default up to 4):** Survival-mode players join by using `trellis:gardening_tool` on a held plot (within 8 blocks). **Charges, mana, and the seed hand are shared by the whole plot**; each player keeps their own mode and their own rings of choices. When the last holder leaves, simulation pauses while the tier's world-clock deadline keeps running.

## Tile Blocks & States

All tiles are real blocks with a `held` boolean state (`true` during a stint, `false` after). While held, blocks do not random-tick, ignore bone meal/trampling, and cancel player punches (preventing accidental self-griefing). Pistons and explosions are not resisted — modifying a held block triggers Heddle's zone watch and fails the plot.

| Layer | Block | States | Collides |
|---|---|---|---|
| 0 | `trellis:soil` | `tilled`, `ring` (fairy ring), `edge`, `held` | Full block |
| 1 | `trellis:rock` | `size` (`1` small, `2` medium, `3` large), `held` | Yes (`1` and `2` = low boxes) |
| 1 | `trellis:grass` | `tall` (`false` short, `true` tall), `held` | No |
| 1 | `trellis:weed` | `health` (`1`–`4`), `held`; BE stores weed type | No |
| 1 | `trellis:plant` | `stage` (`0`–`3`), `dry`, `pollinating`, `enchanted`, `defended`, `magical`, `held`; BE stores species | No |
| 1 | `trellis:obstacle` | `variant` (`0`–`2`), `held` | Yes (decorative, unbreakable while held) |

## Beginning by Hand

As the second corner is staked, four pale pots and a gardening tool above them hang in the air, two blocks from the player towards the plot; nobody else sees them.

- **A click on a pot with a seed in the main hand marks it;** the seed stays in the inventory. A click on a marked one clears it. Two marks can't be of one species, nor one of a crossbreed the player hasn't won.
- **The tool says what would begin:** the tier, its timer and rounds, the seeds' difficulty and the tiles they want against those there are, and why it can't begin if it can't. **Held for a second it begins the garden,** and only then are the four seeds taken.
- **They go** as the garden begins, when another plot is staked, when the player is more than `8` blocks away, or after a minute without a click.

## Gardening Tool Modes, Charges & Rings

One item (`trellis:gardening_tool`) performs every action, in six modes. **Sneaking, the mouse wheel goes through them** in either direction and leaves the hotbar alone (since 0.7.0; the tool in the main hand); sneaking and using the tool in the air goes one mode on. For a gardener on their own plot:

- **Let go within `6` ticks,** a right-click works the tile. On an empty tilled one it opens the **ring of seeds**, in any mode but the trowel's: every kind in the shared hand (`9` at most), brought kinds first, and the kind that player planted last in the middle. A second click before the ring is seen plants that one, so two quick clicks plant it again. With nothing in the middle it does nothing. A crossbreed bred here never lies in the middle, and is held about half a second.
- **Held for `6` ticks,** it opens the **ring of what mana buys**, and the tile isn't worked; over an open ring it does nothing. Nobody pays more than they were shown: a price another gardener has just raised is said instead. What the tier doesn't sell isn't shown; what can't be bought now is grey and says why.
- A ring closes when the garden ends, its player is no gardener there any more, the tool leaves their hand, or the tile is taken.
- **Rings are for the main hand.** A tool in the other hand plants the first seed there is, bred ones first.
- **One press is one click** of the tool, in either hand and wherever it works: held down it doesn't stake a second corner, change the mode twice, or work the plant it has just set. A joining click may still be down as its ring comes: let go soon it leaves the ring open, and later it picks the choice looked at.

| Mode | Target | Effect | Cost |
|---|---|---|---|
| **Mattock** | Untilled soil / rock | Tills soil; breaks rock `large → medium → small → soil` | 1 charge |
| **Watering can** | Ordinary plant | Dry: clears dryness, refills water. Hydrated: refills water + advances growth by `water_boost` (`5s`) | 1 charge |
| **Watering can** | Magical crossbreed | Clears dryness & refills water only — **never accelerates growth** | 1 charge |
| **Scythe** | Grass / weed / plant | Grass `tall → short → soil`; weed `-1` health; removes plant (leaves tilled soil) | 1 charge |
| **Pollination brush** | Two adjacent stage-3 plants | Starts pollination if valid pair exists (refused otherwise) | `6 × child.difficulty` mana |
| **Fist** | Pest (left-click) / stage-3 plant (right-click) | Deals `1` damage (no cooldown); right-click harvests cardinally connected group | Free |
| **Trowel** | Plant → empty tilled interior tile | Moves plant preserving stage, timers, `enchanted`, and `magical` marks | 1 trowel use |

- **Independent charge refills:** Starting caps are Mattock `3`, Watering Can `4`, Scythe `3` (max `8`, refill `15s` simulation time). **Each spent charge refills on its own independent timer** (spending 2 charges returns both after `15s`). Each cap upgrade adds `+1` cap only.
- **What mana buys (session-only mana & caps):**
  - **Summon seed (Tier 1+, `8` mana):** Adds 1 random seed from the 4-species pool, weighted by `1 / difficulty`.
  - **Raise charge cap (Tier 1+, `10 × (raises + 1)` mana):** `+1` cap for one mode (up to `8`).
  - **Buy trowel (Tier 4+, `12` mana):** Grants `3` trowel uses.
  - **Spare charge (Tier 5+, `4` mana, only at `0` charges):** Grants `1` single-use charge that never refills.

## What a Gardener Is Shown

- **While staking:** the first corner picked is outlined, and the rectangle to the block aimed at: green where it may be staked, red where not, with its size and the reason above the hotbar. Over a running garden no rectangle is drawn, since a click there works the garden. The first tile picked with the brush or the trowel is outlined until the second. A first click is forgotten after `60` seconds, when its player leaves or changes dimension, and by a first click of the other kind.
- **While gardening,** two short lines by the crosshair. The first: the tier (with the rounds grown so far where it has more than one), mana, each charged mode's charges with the spares apart and the seconds until the next one is back, trowel uses, and a mark while a defence runs. The second: the seeds in hand, up to six kinds and a count of the rest, the one planted last first and by name, since two quick clicks plant it again. The mode in hand is underlined. Both are away while a ring is open, which stands in their place. The time left is Stint's clock, as for every stint.
- **On the plot:** a change of a tile makes a short burst with a sound of its own (tilled, cracked, cleared, a weed risen or hit, planted, harvested, a dry plant watered, withered, pollinating, enchanted, gone); growth is seen and not heard, and watering a plant that is not dry shows only as a spent charge. The board being laid and what is cleared away as the garden ends make none. Pests are coloured by type and sized by grade.

## Growth, Water, Harvest & Fairy Rings

- **Growth & water:** Three growth stages (`0 → 3`), each taking `growth` simulation seconds. Water timer runs down at `1/s` plus each cardinally adjacent weed's `damage/s`. At `0`, the plant becomes **dry**: growth, harvesting, and pollination stop. Staying dry for `wilt` seconds (`45s` tiers 1–2, `30s` tiers 3+) kills the plant, leaving tilled soil.
- **Group harvest (Fist right-click):** Harvests every cardinally connected stage-3, non-dry, non-pollinating plant of the same species at once, awarding `n × mana_value × min(3, 1 + 0.25 × (n - 1))` mana (each **fairy-ring enchanted** plant counts double its own share). Harvested plants reset to stage `0` with water timer untouched.
- **Fairy rings (Tier 2+):** Planting on a `ring` soil tile marks the plant `enchanted` permanently (survives harvests and trowel moves); the ring persists on the soil.

## Pollination, Magical Crossbreeds & Defence

- **Pollination:** Costs `6 × child.difficulty` mana on two cardinally adjacent stage-3 interior plants whose pair exists in the pair table (refused before spending mana if no child exists). Takes the average of both parents' `fertility` seconds (never sped by watering; pauses if either parent is dry). While pollinating, each parent's own water drain **doubles** (weed damage undoubled) and hardiness **halves**. Completing yields `1` child seed into the shared hand; losing a parent cancels pollination with mana spent.
- **Magical tag & defence:** Only crossbreed seeds **bred inside the current session** carry the tile-level `magical` mark (cannot be water-accelerated) and trigger a **defence** when planted (crossbreed species brought from inventory act as ordinary plants). While defended until stage `3`, pest/weed arrival rates multiply by `defence_multiplier` (`3×`, shared if multiple defences overlap; tiers 1–2 have no pests/weeds so dryness + timer are the full challenge).
- **Crossbreed rounds & winning:** Brought seeds are round `0`; each bred child is `max(parent_rounds) + 1`. Reaching stage `3` on a defended plant of the tier's required round (`1` at tiers 1–8, `2` at tiers 9–10, `3` at tier 11) **wins the stint**. Losing a defended plant ends that defence without failing the session.

## Pests & Weeds

- **Pests (`trellis:walking_pest`, `flying_pest`, `burrowing_pest`):** Spawn on edge tiles every `pest_interval` seconds up to `pest_cap`.
  - Patterns: plain walking, `flee` (avoids players within `3` blocks), `swarm` (stays within `2` blocks of group mean and targets plant nearest the swarm), and burrowing (untargetable underground until surfacing beside a plant: a click goes through it to the tile). Don't give one kind both `burrowing` and `flee`: it is above ground only to eat and then runs from the player, so it can hardly be hit.
  - A pest looks about once a second (20 game ticks), and only then finds a path. No lead holds it, and no boat or cart takes it up.
  - Eating destroys a plant after `8 × hardiness / strength` simulation seconds (hits do not reset progress).
  - **Damage filter:** Damaged **only by a plot holder's `trellis:gardening_tool` in Fist mode** (no vanilla attack cooldown; immune to swords, arrows, fire, lava, TNT, other mobs, and modded AoE; `/kill` and void still remove). Peaceful-safe (not `Monster`), no drops/XP, no chunk persistence (recreated from checkpoint on chunk load, frozen when unheld).
- **Weeds:** Spawn on any empty tile (edge included) every `weed_interval` seconds per `100` board tiles (capped at `196` tiles so giant boards stay playable), spread to random empty cardinal neighbours every `fertility` seconds, take `health` scythe hits, and drain `damage/s` extra water from cardinally adjacent plants.

## Ending, Failing, Aftermath & Species Unlocks

- **Two failure conditions only:** Tier world-clock timer expires, or the held zone is disturbed (C12: block changes against expected tiles, or caused changes in air above; mobs walking across do not fail it). Stints cannot be abandoned.
- **Plot aftermath (win or fail):** All weeds and pests vanish. Every Trellis block switches to `held = false`: rocks/obstacles become breakable decoration, plants (including bred crossbreeds) become ordinary farmable crops, and soil remains reusable (`#trellis:plot_ground`). A plant or grass whose ground is dug away falls as if broken by hand; one still `held` stays until its garden ends, and goes then if its ground is gone. A plant that was pollinating, and a weed's tile, get their soil back.
- **Harvest by hand:** an old garden's plant grows on by random ticks. Broken before stage `3` it gives one seed of its species; at stage `3`, two seeds and one of the item its species' `produce` names, if any. A plant that is still `held` gives nothing.
- **Unlocks (win only):** Every holder present at the win unlocks every species bred and defended during that session in Heddle `PlayerData` (persisted across death), allowing them to bring those seeds to future plots.
