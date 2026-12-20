---
type: Proposal
title: The market, defined and buildable
description: Every Stock Demand mechanic specified against the installed jars (F2), with a simulator and a prototype. A KubeJS intake block counts deliveries and pays into Numismatics accounts by command; the simulator shows that a rising price per item pays for hoarding, that a factory's own backlog makes it overshoot and fall, and that pausing on a gap is an exploit. Recommends a flat price with a rising cap, a one-step fall and a reset on gaps.
tags: [economy, market, currency, kubejs]
status: draft
mods: { kubejs: "2101.7.2-build.381", ftbquests: "2101.1.41", ftblibrary: "2101.1.41", ftbxmodcompat: "21.1.15", create: "6.0.10" }
files: [../../prototypes/stock-demand/README.md, ../../prototypes/stock-demand/server_scripts/market_core.js, ../../prototypes/stock-demand/server_scripts/market.js, ../../prototypes/stock-demand/startup_scripts/market_intake.js, ../../tools/market-sim.js, ../../tools/test-market-sim.js, ../../tools/market-params.example.json, ../../tools/market-pool.example.json]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
sources:
  - id: numis-jar
    resource: ../../minecraft/mods/CreateNumismatics-1.1.0+neoforge-mc1.21.1.jar
    title: Installed Numismatics jar (Coin, GlobalBankManager, BankAccount, NumismaticsCommands, PayCommand, DeductCommand, VendorBlockEntity, NumismaticsBlocks, the salepoint and depositor packages), read 2026-11-12
  - id: utils-jar
    resource: ../../minecraft/mods/numismaticsutils-2.3-1.21.1.jar
    title: Installed Numismatics Utils jar (class list), read 2026-11-12
  - id: kjs-jar
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: Installed KubeJS jar (BlockEntityInfo, BlockEntityAttachmentHandler, KubeBlockEntity, BlockEntityTickKubeEvent, InventoryAttachment, InventoryKJS, MinecraftServerKJS, ServerEvents, BlockEvents, BasicCommandKubeEvent, PlayerSelector, DirectionWrapper), read 2026-11-12 and 2026-11-13
  - id: ftbq-jar
    resource: ../../minecraft/mods/ftb-quests-neoforge-2101.1.39.jar
    title: Installed FTB Quests jar (CurrencyReward, CommandReward, ItemTask, TaskScreenBlockEntity, Quest), read 2026-11-12
  - id: xmod-jar
    resource: ../../minecraft/mods/ftb-xmod-compat-neoforge-21.1.14.jar
    title: Installed FTB XMod Compat jar (generic/currency, the FTB Quests KubeJS events), read 2026-11-12
  - id: mmr-jar
    resource: ../../minecraft/mods/modular_machinery_reborn-1.21.1-3.0.25.jar.disabled
    title: Installed Modular Machinery Reborn jar (MMRKubeJSPlugin, FunctionRequirementJS, FunctionKubeEvent, MachineControllerJS), read 2026-11-12
  - id: limits
    resource: ../../reference/research/2026-11-11-stack-limits.md
    title: Where our stack hits its limits (F8), section 2, counting items per second for a market intake
  - id: graph
    resource: ../../reference/research/2026-11-12-recipe-graph.md
    title: The recipe graph (F1), findings and loops
  - id: sim
    resource: ../../tools/market-sim.js
    title: The simulator, run on 2026-11-13 with its default placeholder numbers
  - id: pack-config
    resource: ../../minecraft/config/numismatics-server.toml
    title: The pack's Numismatics server config
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What this is

[Stock Demand](/systems/stock-demand.md) is the author's design: a rotating market that pays currency for goods, with a rate ratchet that rewards sustained production. This proposal turns each of its mechanics into something that can be built, checks each against the installed jars, and tunes the ratchet in a simulator before anything is built. It decides nothing. Where the design is open it gives options, what each costs, and a recommendation the author can overrule.

Three things come with it:

- **A simulator**, `tools/market-sim.js`, that plays the market's rules against ways of playing: an honest factory, a stockpile, saving up and dumping, jams, time away.
- **A prototype**, `prototypes/stock-demand/`: an intake block, the market script and a test plan. It is not loaded by the pack.
- **One file of rules shared by both**, `market_core.js`. The simulator loads the same file the game would run, so what is tuned is what is played.

Nothing here was run in game. Every number is a placeholder unless it says it was read from a jar.

# The short version

1. **It can all be built with what is installed.** A KubeJS block with an inventory is the intake, a script reads it once a second, and the script pays with Numismatics' own `/numismatics pay` command.[^kjs][^pay] No new mod is needed.
2. **Numismatics does not buy from factories.** Its Vendor trades with a player's hand only, and Numismatics Utils adds a balance meter and a portable terminal and nothing else.[^limits][^utils] Both questions in the concept are answered.
3. **A price that rises with the step pays for hoarding.** With the price up 25% a step, saving for two hours and dumping earns 158% of what delivering steadily earns. With a flat price and only the accepted rate rising, it earns nothing extra. This is the most important tuning choice.[^sim]
4. **A factory's own backlog makes it overshoot.** While the market accepts less than the factory makes, items pile up; the pile then feeds the next step past what the factory can hold, and it falls. With "fall to step 1" that repeats 41 times a day. With "fall one step" it happens once.[^sim]
5. **Pausing while the intake is away is an exploit.** A player who takes the intake away to refill keeps their step and earns 276% of steady delivery. Resetting on a gap removes that and costs an honest player almost nothing.[^sim]
6. **Almost no good is safe to sell today.** Item 9 found five wood chip loops that multiply items; 21,007 of the graph's nodes can be fed by them. Close those first (the Uncrafting Table is closed: disabled, 2026-11-17).[^graph][^goods]
7. **Currency has no source and no sink yet.** Coins come from nowhere and go nowhere in the pack today.[^graph][^pack-config]

# Each mechanic, and how it would run

| Mechanic | How it runs | Checked in |
|---|---|---|
| Demand pool | One list of goods in the market script: item, weight, price at step 1, rate at step 1, unlocking stage. A JSON file under `kubejs/` once KubeJS's file reading is confirmed; a list in the script until then | Format is the pack's own; see `tools/market-pool.example.json` |
| Rotation | `MarketCore.rotation(pool, seed, period, count)`: a weighted draw without repeats, from the world seed and the period number. Same answer for everyone, and a restart cannot reroll it because nothing is stored | The rules file; tested (shares follow weights over 4,000 periods)[^sim] |
| Hand-in by hand | Right-click the intake, which opens its 27 slots (`rightClickOpensInventory`), or sell to a Numismatics Vendor in buy mode | KubeJS and Numismatics jars[^kjs][^limits] |
| Hand-in by factory | Hoppers, funnels and belts fill the intake's inventory, which is a NeoForge item handler on every side | KubeJS jar[^kjs] |
| Counting | `BlockEvents.blockEntityTick` fires for the intake every 20 ticks; the script takes what the rules accept and leaves the rest, so a full inventory backs the belt up. That backing up is the rate cap | KubeJS jar[^kjs] and the stack limits report[^limits] |
| The ratchet | `MarketCore.sample(...)` once per reading: a budget per window, step up after full windows, fall under the baseline | The rules file; 16 tests[^sim] |
| Saturation | A multiplier on the price that falls with the volume sold this period, and starts again each period | The rules file; tested[^sim] |
| Pay | Owed spurs add up per owner (the block's `placerId`); every 5 seconds the script runs `numismatics pay <name> <spurs>` for owners who are online | Numismatics and KubeJS jars[^pay][^kjs] |
| Display | `/market` for now. A board in the world is a later step with options below | KubeJS jar[^kjs] |
| State | A plain object in the script, written as one text value to the server's persistent data every minute and on shutdown | KubeJS jar[^kjs] |

## Currency: what Numismatics gives

- **Coins**, read from the jar: spur 1, bevel 8, sprocket 16, cog 64, crown 512, sun 4,096 spurs. The items are `numismatics:spur`, `numismatics:bevel`, `numismatics:sprocket`, `numismatics:cog`, `numismatics:crown` and `numismatics:sun`, all in the item dump.[^coins]
- **Bank accounts** are per player and are created on first use. `/numismatics pay <player> <amount> [coin]` deposits into one; it needs permission level 2, which a script's command has. The player is named by game profile, so the command also accepts an offline player. With no coin named, the amount is in spurs.[^pay]
- **`/numismatics deduct`** is the same in reverse, for sinks run by a script.[^pay]
- **The Vendor** has a sell mode and a buy mode, and both trade with a player's hand. Pipes can stock it. Its price can be set from code (`setPrice` is public), which was not tried.[^limits][^vendor]
- **FTB Quests' Currency reward will not pay coins.** It pays through FTB Library's currency provider, and the only providers present are for FTB Economy and SG Economy, which are not installed. A quest pays coins as an item reward, or as a command reward that runs `numismatics pay`.[^ftbq]
- **Prices under one spur** are needed for bulk goods. The rules keep money in thousandths of a spur and carry the fraction to the next sale, so 10 items at a quarter spur pay 2, then 3.[^sim]

## MMR as the intake instead

A market multiblock is possible: an input bus, one recipe per good, and a script hooked to the recipe through MMR's function requirement (`MMREvents.recipeFunction`).[^mmr] The recipe time caps the rate with no script. But the ratchet has to change that rate per player, which means a script anyway, and each controller costs more tick time than a KubeJS block.[^limits] Recommendation: the KubeJS block, with the multiblock as a later skin if the market should look like a factory.

# The ratchet, specified

The author's rule, in the concept's words: the market accepts at most X items per second; when that rate is held for a set time, the acceptance rate and the payout rate both step up, and that becomes the new baseline; if deliveries fall below the baseline, the market resets to step 1.

To build it, six things must be pinned down. The rules file has a setting for each.

| Setting | What it decides | Values |
|---|---|---|
| `rate` | How the accepted rate grows per step | A factor (x2), a fixed addition, or a table |
| `price` | How the price per item grows per step | The same three; a factor of 1 is a flat price |
| `holdSeconds`, `holdGrowth` | How long a rate must be held, and whether later steps take longer | Seconds; a factor per step |
| `windowSeconds`, `tolerance` | Deliveries are judged a window at a time, and a window counts as full at 90% of the cap | Seconds; a share |
| `floor` | What "the baseline" is once past step 1 | The previous step's cap, the current cap, or a share of the current cap |
| `onMiss` | What a window under the baseline costs | `reset` to step 1 (the author's text) or `drop` one step |
| `gap` | What happens when the intake was not being read (chunk unloaded, block removed) | `pause`, `reset`, or `decay` (one step per so many seconds) |

**Windows, not seconds.** A belt delivers smoothly and a train delivers 600 items at once. Judging each second would fail the train; judging a window (30 seconds in the placeholders) lets the intake take a window's worth at once and treats both alike. A longer window is kinder to trains and slower to notice a fall.

**Two readings of "baseline".** If the baseline is the cap just earned (the previous step's), a factory that makes 3 a second settles at the step that accepts 4 and never falls: it is above the 2 it proved, and cannot fill the 4. If the baseline is the current cap, no step below the top is stable: a full window steps up, anything less falls. The second reading means every factory saws up and down for ever.

# What the simulator found

All runs: a factory making 3 items a second for 24 hours, rate x2 per step, price x1.25 per step, hold 10 minutes, window 30 seconds, 8 steps, and room to hold back 1,728 items (one intake's worth) before the factory stops. "Yardstick" is what the factory would earn sitting at the highest step it can hold. Run them again with `node tools/market-sim.js compare --rate 3`.[^sim]

## The ladder at these numbers

| Step | Items a second | Price | Stockpile burned to get here |
|---|---|---|---|
| 1 | 1 | x1 | 0 |
| 2 | 2 | x1.25 | 600 |
| 3 | 4 | x1.56 | 1,800 |
| 4 | 8 | x1.95 | 4,200 |
| 6 | 32 | x3.05 | 18,600 |
| 8 | 128 | x4.77 | 76,200 |

The author's reading holds: a stockpile only buys time. A pile of 76,200 items reaches step 8 and is back at step 1 an hour and a quarter later. But see the next finding for what it earns on the way.

## Finding 1: a rising price pays for hoarding

| Price per step | Save 10 min, dump | Save 40 min, dump | Save 2 h, dump |
|---|---|---|---|
| x1 (flat) | no gain | no gain | no gain |
| x1.1 | | | 121% |
| x1.25 | 109% | 126% | 158% |
| x1.5 | | | 233% |

Figures are income against delivering steadily from the same factory; the single figures are the best of the three saving times. The reason is simple: the items are the same, and a dump sells more of them at the high steps than steady delivery does. A pure stockpile shows it too: 76,200 items sold from a pile fetch 3.2 spurs each, against 1 at step 1. The limit of the gain is the top step's price over the honest step's price.

What reduces it:

- **A flat price.** "The payout rate steps up" then means coins per second, which rise because more items are accepted. Every item is worth the same whenever it is sold, so there is nothing to gain by timing. The reward for a bigger factory is being allowed to sell more.
- **Hold times that grow.** With each step taking twice as long to earn as the last, the two-hour dump falls from 158% to 107% at x1.25, and the factory stops overshooting. The cost: a 1-minute jam each hour then loses 14% of income instead of 1%, because a fall takes longer to climb back from.
- **Saturation.** With a quota of one period's honest output it cuts the dump to 103%, but it also takes a third of the honest factory's income, and it takes more the bigger the factory. It works against the ratchet: one raises the price with volume, the other lowers it.

## Finding 2: the backlog overshoot

| Fall rule | Storage | Falls in 24 h | Mean step | Income against the yardstick |
|---|---|---|---|---|
| Reset to 1 | 1,728 | 41 | 2.25 | 99% |
| Drop one | 1,728 | 1 | 2.98 | 100% |
| Either | 0 | 0 | 2.98 | 99% |

Income hardly moves at 3 a second, because the backlog is sold in the end. It moves a great deal for a bigger factory: at 6 a second, "reset" earns 60% of the yardstick and "drop" 99%, because the storage overflows during every climb. And without storage a 1-minute jam each hour costs 22% of income, so players will build storage. To a player, 41 resets a day from a factory that never stopped will look like a bug.

## Finding 3: gaps

| Gap rule | Taking the intake away to refill | Honest player away 1 hour in 4 |
|---|---|---|
| Pause | 276% of steady | 75% |
| Reset | 126% | 73% |

"Pause" lets anyone hold the top step with any factory: deliver from a pile, remove the intake, refill, put it back. "Reset" turns that into an ordinary save-and-dump, and the honest player loses two points. In single player the game stops when the player leaves, so there is no gap at all.

## Finding 4: what did not matter much

Window length (10 to 300 seconds) and tolerance (5% to 20%) moved income by a few points. Hold time matters through jams: at 30 minutes a hold, a 1-minute jam each hour costs 23%.

# Options for the open decisions

Each with a recommendation. None is decided.

| Decision | Options | Recommendation and why |
|---|---|---|
| What "payout rate" means | **A** flat price, rising cap. **B** price rises per step. **C** a small rise (x1.1) with growing hold times | **A**, or C if steps should feel richer. B at x1.25 or more pays for hoarding, which is the thing the ratchet exists to stop |
| The baseline | **A** the previous step's cap. **B** the current cap | **A**. B leaves no stable step below the top |
| A fall | **A** reset to step 1 (the author's text). **B** drop one step. **C** reset, with hold times that grow so the overshoot does not happen | **B**, or C to keep the drama of a full reset. A alone makes an honest factory with storage fall dozens of times a day |
| A gap | **A** pause. **B** reset. **C** decay | **B**. A is an exploit; C is B with more to explain |
| One ratchet per | **A** good and owner. **B** owner (all goods together). **C** the whole market | **A**: a factory is built for one good, and its step should not depend on another line |
| Who owns a ratchet | **A** the player who placed the intake. **B** their FTB team. **C** everyone | **A** to start (it is what the block records). B needs a team lookup and should follow whatever [exclusive choices](/proposals/exclusive-choices.md) settles for teams |
| Rotation against the ratchet | **A** only the day's goods are bought. **B** every unlocked good is always bought, and rotation moves a bonus. **C** long periods | **B**. Under A a factory built for one good idles and falls whenever its good rotates out, which fights "sustained production". The bonus keeps the reason to diversify |
| The period clock | **A** overworld game time. **B** the day counter. **C** the real clock | **A**: saved with the world, the same for everyone, and sleeping does not skip it. B lets a bed reroll the market; C runs while the server is off |
| Saturation | **A** none. **B** on hand sales only. **C** on everything | **B**: before automation it does its job (diversify); after, the cap already limits each good |
| Paying out | **A** into the bank account. **B** coin items in an output slot. **C** both, by a switch on the block | **A** to start: no items to lose, and it works offline once the player returns. B fits Create better (coins on belts) and is a small addition |
| The display | **A** `/market`. **B** signs or text displays the script writes. **C** an FTB Quests chapter | **A** then **B**. C cannot show a rotating demand without editing quests |
| Where the market stands | **A** anywhere the player places an intake. **B** only at a market place | Open: it sets how far goods travel, and so how much trains matter. An intake only counts while its chunk is loaded[^limits] |

# Candidate goods

`node tools/market-sim.js goods --data <the main folder>` ranks items by chain depth from item 9's graph and marks the loops.[^goods]

- 9,417 items outside the block-variant mods are made by a recipe. **1,103 have no loop mark.** The rest can be fed by one of the five wood chip loops (6 items are in a loop, among them `minecraft:stick`) or come back from the Uncrafting Table for more than they cost (991 items).[^graph]
- Of the 1,103, only 46 are machine-made with a chain of two steps or more, and 13 of those are Framed Blocks shapes.
- With the loops closed and uncrafting off, 9,413 are clean.
- Two limits of the loop mark: the recipe graph's loop search follows only recipes with one consumed input, so a loop that needs two several-input recipes is not found; and "unreachable" is a question, not a verdict, since the export holds no villager trades, structure blocks or drops decided in code ([the recipe graph report](../../reference/research/2026-11-12-recipe-graph.md), "What the tool cannot see").

So the ranking is a method today, not a pool. What it says so far:

| Good | Depth | Made by | Loops today |
|---|---|---|---|
| `faetouched:silver_sheet` | 12 | pressing | none |
| `create:sturdy_sheet` | 11 | sequenced assembly | fed by a loop |
| `create:brass_sheet` | 7 | pressing | fed by a loop |
| `faetouched:pewter_ingot` | 6 | mixing | none |
| `create:precision_mechanism` | 4 | sequenced assembly | fed by a loop |
| `create:sweet_roll` | 3 | filling | fed by a loop |
| `betternether:agave_medicine` | 2 | crafting | none |
| `betterend:end_fish_cooked` | 1 | smelting, campfire | none |
| `twilightforest:venison_jerky` | 0 | drying | none |

Two limits of the measure. Depth is the shortest way to a first one, so anything that also turns up in a chest or as a drop has depth 0 (bread, iron ingots, the jerky). And it is today's recipes: the pack means to replace nearly all of them, so the pool should be drawn after the chains exist. A good market good, from all this: made by a machine, three or more steps deep, renewable, no loop mark, and stackable.

Before any pool: close the wood chip loops and settle the Uncrafting Table (both from item 9, both the author's call). The table is settled: disabled entirely (the author's call, 2026-11-17).

# Currency sources and sinks

Today the six coins have no source in any recipe or loot table, and starter currency is 0.[^graph][^pack-config]

| Sources | How | Note |
|---|---|---|
| The market | The script's pay command | Unlimited by design; the caps are the only brake |
| The Merchant buying goods (stage 2) | A Vendor in buy mode, or an FTB Quests item task with a coin reward | By hand; flat prices |
| Nobles' requests (stage 3) | Quest rewards: coin items or a command | The [plotline](/proposals/branching-plotline.md) leaves what nobles pay as a placeholder |

| Sinks | How | Note |
|---|---|---|
| The Merchant selling human-world components | A Creative Vendor in sell mode (endless stock), or a Vendor he "restocks" by script | The vision's stage 2 trade; the natural main sink |
| Unlocks bought with coins | An FTB Quests item task that consumes coins, or `numismatics deduct` from a script | One-off; ties currency to progression |
| Running costs | A Brass Depositor (coins in, redstone pulse out) on a gate or a machine | Create-style; small and steady |
| Services | A Salepoint, which delivers items, fluids or energy into a block for payment | Not read in depth |
| Nobles' tribute or the war chest (stage 4) | A quest that takes coins | Gives late coins a use |

Options for the shape of the economy:

- **A, a closed loop:** coins buy only what the Merchant sells, and what he sells is needed to progress. Simple; the market then gates progression, which the concept says the builder track must not depend on.
- **B, coins as a convenience:** everything coins buy can also be made, slower. The market stays optional, as pillar 4 reads.
- **C, coins as score:** almost no sinks; a balance to watch grow. Cheapest, and hollow.

Recommendation: **B**, with the Merchant's components the main sink. Whether an account is per player or shared follows the team decision above; Numismatics has shared accounts through cards.[^utils]

A warning on scale: at the placeholder numbers one good at step 8 pays 2.2 million spurs an hour, 536 suns. Prices, steps and the Merchant's prices have to be set together, and the simulator's `ladder` shows the income at each step for any set of numbers.

# Tick cost of counting

From the stack limits report: one script call per intake per second and nothing between, since KubeJS skips the other ticks; an estimate of well under a millisecond a tick for dozens of intakes, to be measured as its scenario S5.[^limits] The prototype adds little to that: the rotation is worked out once per period and cached, the state is kept in memory and written once a minute, and a good nobody delivers costs one inventory count per reading. Pay commands run every 5 seconds per online owner, not per item. The report's limit stands: an intake counts only while its chunk is loaded, which is why the gap rule matters.

# Rough cost

| Step | Size | Depends on |
|---|---|---|
| Run the prototype's test plan and fix spellings | An hour in game | Nothing |
| Close the loops (wood chips, uncrafting) | Small, a few recipe removals or one config line | Uncrafting done (table disabled, 2026-11-17); wood chips are the author's call |
| The real intake block: texture, model, recipe | Small, plus the author's art | The test plan |
| Demand pool, prices and steps | Medium, and mostly thinking | The pack's chains existing; the Merchant's prices |
| The board in the world | Small to medium | The display decision |
| Team ownership, the bonus rotation | Small each | Their decisions |

# How it serves the pillars

1. **Two tracks:** the market is engineer-only by construction; with sinks as conveniences nothing on the builder track needs it.
2. **Scale without lag:** one cheap reading a second per intake; the ratchet rewards a bigger factory, not more intakes.
3. **One backbone:** goods arrive by Create's own belts, funnels and trains, and coins are a Create addon's.
4. **A living economy:** this is the pillar. The findings are about keeping it honest: pay for throughput, not for timing.
5. **Every recipe discoverable:** the market adds no recipes. Its demands are not in EMI, which is why the display matters.

# Questions for the author

1. Flat price with a rising cap, or a price that rises? If it rises, by how much, knowing what hoarding then earns?
2. Is a fall a full reset, as written, or one step? If a full reset, are growing hold times acceptable to stop the overshoot?
3. Does the market buy only the day's goods, or everything with a bonus on the day's?
4. Whose step is it: the player's, the team's, everyone's?
5. Does the market stand anywhere, or in one place?
6. What do coins buy, and is anything bought with coins required to progress?
7. Should hand selling use the ratchet at all, or a simpler flat rule with saturation?

# Open questions

Answered: `ServerEvents.basicPublicCommand('market', ...)` registers a top-level `/market` (the event's id) with no permission check, open to every player, plus `/market <input>` taking the rest of the line as text; `basicCommand` adds a requirement (read in the KubeJS 2101.7.2 jar's `KubeJSCommands`, 2026-11-25; the market prototype has never run).

Not confirmed, and for the test plan to settle:

- The script spellings marked UNCONFIRMED in `market.js`: the list of sides for `inventory(...)`, reading the inventory through `attachments`, reading text back from persistent data, `overworld()`.
- Whether Create funnels and belts insert into a KubeJS inventory as hoppers do.
- Whether KubeJS can read a JSON file from `kubejs/` for the pool, so the pool is data and not script.
- The Vendor's `setPrice` from a script, and the Salepoint, were read by name only.
- The simulator's factory is one buffer and one rate. A real factory has belts, trains and several lines; the findings are about the rules, not a forecast of play.
- Chain depth comes from today's recipes and counts loot as a source.

[^kjs]: KubeJS jar: `BlockEntityInfo` (`serverTicking`, `tickFrequency`, `rightClickOpensInventory`), `BlockEntityAttachmentHandler.inventory(id, sides, width, height)`, `KubeBlockEntity` (`data`, `attachments`, `placerId`), `BlockEntityTickKubeEvent`, `InventoryAttachment$Wrapped` (a NeoForge `ItemStackHandler`), `MinecraftServerKJS` (`runCommandSilent`, persistent data), `ServerEvents` (`tick`, `unloaded`, `basicPublicCommand`), `PlayerSelector.wrap` (accepts a UUID as text).
[^pay]: Numismatics jar: `NumismaticsCommands` (root `numismatics`), `PayCommand` (permission level 2; `pay <player> <amount> [coin]` with a `GameProfileArgument`, and `pay banker <pos> <amount> [coin]`; the form without a coin uses `Coin.SPUR`; it calls `GlobalBankManager.getOrCreateAccount` and `BankAccount.deposit`), `DeductCommand`.
[^coins]: Numismatics jar, `content/backend/Coin` static initialiser; `reference/dumps/item.txt`.
[^vendor]: Numismatics jar: `VendorBlockEntity` (`setPrice(Coin, int)`, the container methods, `VendorBlockEntity$Mode`), `neoforge/capability_ducks/VendorBlockEntity_Duck`, `NumismaticsBlocks` (`vendor`, `creative_vendor`, `salepoint`, `brass_depositor`, `andesite_depositor`, `bank_terminal`, `blaze_banker`).
[^utils]: Numismatics Utils jar: `BankMeterItem`, `PortableBankTerminalItem`, an overlay, one mixin on the bank terminal. See also [its concept](/archive/mods-legacy/numismaticsutils.md).
[^ftbq]: FTB Quests jar: `CurrencyReward` calls `CurrencyHelper.getProvider().giveCurrency`; FTB XMod Compat's `generic/currency` holds `FTBEconomyProvider` and `SGEconomyProvider` only, and a search of that jar for "numismatics" finds nothing. `CommandReward` has `command`, `elevate_perms` and `permission_level`; `ItemTask` has `consume_items` and `task_screen_only`.
[^mmr]: MMR jar: `MMRKubeJSPlugin` (strings `MMREvents`, `recipeFunction`, `machines`), `requirement/FunctionRequirementJS`, `events/FunctionKubeEvent`, `function/MachineControllerJS`.
[^limits]: Stack limits report, section 2 ("Counting items per second for a market intake") and risk R14.
[^graph]: Recipe graph report, findings 2 (wood chip loops), 3 (the Uncrafting Table) and 6 (coins have no source).
[^goods]: `node tools/market-sim.js goods`, run on the export of 2026-11-10; counts from its output and its `--json` file.
[^sim]: `tools/market-sim.js` (`ladder`, `compare`, `sweep`, `run stockpile:<n>`) on 2026-11-13, default numbers unless the text says otherwise; the tests are `tools/test-market-sim.js`.
[^pack-config]: `minecraft/config/numismatics-server.toml`: every `starter_*` value is 0.
