# Stock Demand prototype (F2)

A test for [the market proposal](../../knowledge/archive/proposals/stock-demand-market.md): an intake block that buys the day's goods at a capped rate, a ratchet that raises the cap and the price while the rate is held, and pay into a Numismatics bank account. Nothing here is loaded by the pack. It was written from the installed jars and has not run in game, so the first job of the test is to find the lines that need a different spelling. Every number and every good in it is a placeholder.

## Files

| File | Copy to | What it does |
|---|---|---|
| `startup_scripts/market_intake.js` | `minecraft/kubejs/startup_scripts/` | Registers the block `faetouched:market_intake` (27 slots, read once a second) |
| `server_scripts/market_core.js` | `minecraft/kubejs/server_scripts/` | The market's rules, with no game calls. The simulator runs this same file |
| `server_scripts/market.js` | `minecraft/kubejs/server_scripts/` | Rotation, reading the intake, paying, the `/market` command |

Use a test instance or a throwaway world, and delete the three copies afterwards. A startup script needs a full game restart, not `/reload`. The block has no texture, so it shows as the purple and black cube. Leaving the copies in place registers a block for good: a world saved with it will warn about a missing block once they are gone.

The test settings are at the top of `market.js`: four vanilla goods (bread, iron ingots, paper, glass), two asked for at a time, a new pair every 5 minutes, and a ratchet that steps up after 2 minutes at the cap, so a full climb takes a quarter of an hour.

## Part 1: does it load? (10 minutes)

1. Copy the three files, start the game and open `minecraft/logs/kubejs/startup.log`. **Expect** no errors. If `inventory(...)` refuses the list of sides, replace the list in `market_intake.js` with `Direction.ALL_SET` and restart; note which one worked.
2. Open a creative world and `minecraft/logs/kubejs/server.log`. **Expect** no errors.
3. Run `/market`. **Expect** a gold heading and two goods, each at step 1. The command is `/market`, the event's id, open to every player, with an optional free-text argument (read in the KubeJS 2101.7.2 jar's `KubeJSCommands`, not run in game); if it is unknown, note it.
4. `/give @p faetouched:market_intake`, place it and right-click it. **Expect** a 27-slot inventory to open.

## Part 2: selling by hand (10 minutes)

1. Put a stack of one of the two goods `/market` lists into the intake. **Expect** it to drain a few at a time, not all at once: 20 seconds' worth of the rate, then a pause until the next window.
2. Wait 5 seconds and open a Numismatics Bank Terminal, or run `/numismatics view <your name>`. **Expect** the balance to have risen by the items taken times the price. If nothing arrives, look for `numismatics pay` in `server.log`, and try the command by hand with tab-completion to see its real argument order.
3. Put in an item the market does not ask for. **Expect** it to stay.
4. Leave the world and come back. **Expect** `/market` to show the same goods and the same step: the state is saved with the world.

## Part 3: the ratchet (20 minutes)

1. Feed one good from a chest through a hopper (5 a second, more than any step of the test asks). **Expect** a green "rose to step 2" message after about 2 minutes, and `/market` to show the higher rate and price.
2. Let it climb to step 3 or 4, then break the hopper. **Expect** a red "fell to step 1" message within 40 seconds.
3. Feed it again, and at step 3 break the intake block itself, wait a minute and place it again. **Expect** step 1 after the first reading: the test settings reset on a gap (`gap: 'reset'`). Change it to `'pause'` to see the other rule.
4. Wait for the demand to change (5 minutes). **Expect** the old good to stop being taken. Note what you would want to happen to its step: the prototype leaves it as it was, and the gap rule then decides.

## Part 4: cost (when a spark profile is wanted)

Place 10 and then 50 intakes fed by hoppers and take a spark profile of each (scenario S5 of [the stack limits report](../../reference/research/2026-11-11-stack-limits.md)). Read it with `node tools/spark-report.js`: the frames to look for are `KubeBlockEntity.tick` and the script under it.

## What to write down

- Every line that needed a different spelling, with the error from the log.
- Whether the intake accepts items from a Create funnel and a belt as well as a hopper.
- Whether selling at a capped rate feels right by hand, or whether hand selling wants its own, simpler rule.
- How the falls felt: fair, or broken.

## Tuning without the game

`node tools/market-sim.js` runs `market_core.js` against ways of playing (an honest factory, a stockpile, saving up and dumping, jams, time away). See the README's "Tuning the market".
