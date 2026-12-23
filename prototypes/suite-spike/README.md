# The systems suite spike: checklists

The in-game checks of [the spike plan](../../knowledge/archive/proposals/systems-suite-spike.md), written so the author can run them with the page open beside the game. This file holds tier A, the seven checks that need nothing written. Tier B (gated scripts) and tier C (a throwaway mod) are added here when they are built.

Nothing in this folder is loaded by the game.

**No longer a to-do list (the author's call, 2026-12-01).** The test world (`prototypes/test-world/README.md`) now places each setup and reads each result by script, and only cases that reading the code leaves unsure are run. This page is kept as the record of what each check asks. The results, and what is left of tier A, are in the spike plan under "Recording the results" and "How the checks are run from here".

## Before you start

- Use a creative test world you do not mind throwing away. Cheats on.
- Tier A changes nothing in the pack. It uses only commands and blocks that are already installed.
- Each check ends with a **Result** line. Tell the session what you saw, in a word or a sentence, and it records the result in the spike plan.
- "Marked" raw iron below is ordinary raw iron carrying a small piece of data, standing in for a quale. It looks the same as plain raw iron. The quick way to tell them apart: **marked iron will not stack with plain raw iron.** To see the data itself, hold the stack and run:

```
/data get entity @s SelectedItem
```

A marked stack shows a `minecraft:custom_data` entry; a plain one does not.

Commands that give marked iron, used by several checks:

```
/give @s minecraft:raw_iron[minecraft:custom_data={spike:1}] 64
```

```
/give @s minecraft:raw_iron[minecraft:custom_data={spike:2}] 64
```

The order below starts with A2, the one check in this tier that can change the architecture.

## A2. Does the mark survive being moved? (about 25 minutes)

**Setup.** Give yourself one stack marked `spike:1` and keep a few of them in your hotbar as a reference. Keep a stack of plain raw iron too.

**Do.** Send a few marked pieces through each thing below, one at a time, and collect them at the far end.

| Through | How |
|---|---|
| A Create belt | Onto a belt, off the other end |
| A funnel and a chute | Belt into a funnel into a chest; chest down a chute |
| A depot | Place on a depot, take off |
| An item vault | In through a funnel, out through another |
| A package | Pack it with a packager, unpack it again |
| Create: Mobile Packages | Send one package of it by that mod's delivery |
| Create: Better Belt | If it adds a belt of its own, use that belt; if it only changes Create's belt, the first row covered it: say which |
| A Sophisticated backpack | In and out |
| A backpack's compacting upgrade | First put nine plain pieces in, to see that it compacts them. Then put at least nine marked pieces in a backpack with an advanced compacting upgrade (`sophisticatedbackpacks:advanced_compacting_upgrade`; the basic one only does 2x2 recipes, and raw iron packs 3x3). Compacting is crafting, so a plain block of raw iron is expected: note what comes out |
| Supplementaries | In and out of a sack |
| Terrastorage | Use its sort or quick-stack on a chest holding marked and plain iron |
| Polymorph | Craft nine marked pieces into a block of raw iron and back (this also belongs to A3: note what comes out) |

**Look at.** After each, do the pieces still stack with your marked reference, and still refuse to stack with plain raw iron?

**Pass.** Yes after every row that only moves or stores. The two rows that craft (the compacting upgrade and Polymorph) are expected to give plain items.

**If not.** Wherever the mark is lost, that is a place the game or a mod makes a fresh stack. Name the row; the session writes it into "where qualia are lost".

**Result:**

## A3. Does an ordinary recipe take marked iron and give a plain result? (about 5 minutes)

**Do.** First, as a control, do each of these with plain raw iron, so you know all three work: smelt some in a furnace; craft nine into a block of raw iron; crush some in crushing wheels. (A millstone will not do: no milling recipe takes raw iron.) Then do the same three with marked raw iron.

**Look at.** Was the marked iron accepted wherever the plain iron was? Does each result stack with the plain version of the same item?

**Pass.** Accepted every time, and every result is plain.

**If not.** Say which machine refused it, or which result kept the mark.

**Result:**

## A4. Two marks into one slot: is anything lost? (about 5 minutes)

**Do.** Put 8 pieces marked `spike:1` and 8 marked `spike:2` in a chest. Under it a hopper, feeding the top of a furnace with fuel in it. Wait until the furnace stops.

**Look at.** Count what is left: ingots in the furnace's output, raw iron still in its input, in the hopper and in the chest.

**Pass.** The total is 16. One kind is smelted first and the other waits its turn; nothing disappears and nothing is doubled.

**If not.** Give the counts.

**Result:**

## A5. Create's stock keeper and gauge with ten marks (about 10 minutes)

**Setup.** Ten stacks of raw iron with ten different marks. Run this ten times, changing the number from 1 to 10:

```
/give @s minecraft:raw_iron[minecraft:custom_data={spike:1}] 64
```

**Do.** Put all ten stacks, and one stack of plain raw iron, in an item vault. Then, as Create 6 wants it (from its own Ponder text):

1. Attach a packager to the vault and put a stock link on the packager. That is what joins the vault to a stock network.
2. Right-click the stock link with a stock ticker in hand to bind it, then place the ticker.
3. Put a stock keeper in front of the ticker: a seated mob or a blaze burner. Right-click the keeper to open the stock list. (Right-clicking the ticker itself opens something else, its category editor.)
4. Right-click the stock link with a factory gauge in hand to tune the gauge to the network (an untuned gauge refuses to be placed). Then place it somewhere that is not on a packager, so that it watches the linked inventories, and set it to plain raw iron.

**Look at.** How does the stock list show the iron: one line, or eleven? Does the gauge count the marked stacks as raw iron, or only the plain one?

**Pass.** Nothing crashes. Beyond that there is no right answer: the question is whether what you see is something you can live with. That is your call.

**If not.** A crash is a bug in Create or an addon. If the listing is intolerable, a filter that reads a quale becomes an early job.

**Result:**

## A6. Two fluids of one kind with different data (about 10 minutes)

Create holds every potion as the same fluid with different data, so two potions stand in for one fluid at two quale values. (This is the reviewers' reading of Create's code; this check is the first time it is run.)

**Setup.** A few bottles each of two different potions:

```
/give @s minecraft:potion[minecraft:potion_contents={potion:"minecraft:swiftness"}] 8
```

```
/give @s minecraft:potion[minecraft:potion_contents={potion:"minecraft:night_vision"}] 8
```

**Do.** Empty the first potion through an item drain and pump it into a fluid tank. Then pump the second potion toward the same tank through the same pipe. Do the same into a basin.

**Look at.** Does the second potion go in? If it does, what is in the tank or the basin afterwards?

**Pass.** The pipe and the tank refuse the second potion. The basin may hold both side by side, since it has two fluid slots; that is fine. Nowhere are the two blended into one, and no fluid vanishes.

**If not.** Say what the container held afterwards.

**Result:**

## A7. Does a held chunk still get random ticks? (about 10 minutes, mostly waiting)

Random ticks are what grow crops. The question is whether a chunk kept loaded by a chunk loader still gets them when no player is near. The gas engine depends on the answer.

**Setup.** Wheat needs light to grow, so hold the world at morning for the test and let time run again afterwards:

```
/time set day
```

```
/gamerule doDaylightCycle false
```

Plant two small patches of freshly sown wheat on watered farmland under open sky, at least 300 blocks apart and both at least 300 blocks from the world's spawn point, whose chunks the game keeps running by itself. Note the coordinates of each. The second patch is the control and gets nothing else. At the first:

- Place a Create: Power Loader chunk loader (`create_power_loader:andesite_chunk_loader` or the brass one) and give it rotation, for example from a creative motor. It only holds a chunk while it is turning.
- Keep the whole patch inside the loader's own chunk (F3 + G shows chunk borders). The andesite loader holds one chunk.
- Pick a spot under open sky a few blocks away from the wheat, still in that chunk, where you will stand to release steam. Use steam and keep it off the crop: carbon dioxide beside a crop makes the gas engine tick that crop by itself, which would grow it with no help from the game and spoil the test.

**Do.** Standing on that spot, run these three commands one straight after the other. The first releases steam above you; in open air it rises about a block every third of a second and is gone within about two minutes, so it must be the last thing you do there. The second makes crops grow fast. The third takes you out of the overworld at once:

```
/gas 16
```

```
/gamerule randomTickSpeed 100
```

```
/execute in minecraft:the_nether run tp @s 0 100 0
```

Wait three minutes. Then teleport straight to the control patch and look at it at once, since it starts growing as soon as you arrive. Then teleport to the spot by the loader and look up first, before looking at the wheat.

**Look at.** Is any steam still in the air above the spot? How far has each patch grown?

**Pass.** Two things, each with its own meaning:

- The patch with the loader is fully grown or nearly so, and the control has barely started: the loader's chunk got random ticks with nobody near.
- No steam is left anywhere above the spot, however high you look: the gas kept moving while you were away. Steam still in the air, even thirty blocks up and now climbing again, means it stood still. It is pale and may have drifted sideways, so look well before deciding.

**If not.** Read the wheat and the steam together:

- **Neither patch grew, and the steam is gone:** first suspect the wheat, not the chunk. Wheat only grows in light, on farmland: check both, and repeat the run in daylight. If it happens again with the wheat able to grow, tell the session. It would mean the chunk ticked its blocks but got no random ticks, which is the negative result this check exists for, and which one reading of the game's code says this loader cannot produce; the session reads the code again before anything is concluded.
- **The control grew and the patch by the loader did not:** something is wrong at the loader's patch (light, farmland, or the patch is not where you think). Repeat the run.
- **Neither patch grew, and steam is still there:** the chunk was never held (the loader was not turning, or the patch was outside its chunk). The run tells us nothing: fix the setup and repeat it.
- **Both patches grew:** the control was not really unloaded. Say what else might have kept it loaded.
- **The wheat by the loader grew, but steam is still there:** by the engine's code this should not happen, since the gas moves wherever blocks are ticked. Something else went wrong, most likely an error in the gas script: tell the session, which reads the game's log.

**Afterwards.**

```
/gamerule randomTickSpeed 3
```

```
/gamerule doDaylightCycle true
```

**Result:**

## A1. Does the client follow a faster break speed? (about 5 minutes now, more later)

**Do.** Switch to survival first, since in creative every block breaks at once:

```
/gamemode survival
```

With an ordinary pickaxe, mine some stone to feel the normal speed. Then raise the attribute and mine stone again:

```
/attribute @s minecraft:player.block_break_speed base set 3
```

**Look at.** Does stone break about three times faster? Does any block reappear after breaking?

**Pass.** Faster, and no block comes back.

**Afterwards.**

```
/attribute @s minecraft:player.block_break_speed base set 1
```

**A limit of this run.** In a single-player world the game's two halves cannot disagree, so this only shows that the attribute works. The real question is whether it still feels right over a network, and that needs a dedicated server. The session sets that up with the tier C checks, which need a server too. (Since B-121 that server half has its own steps, on a server the author joins: [a1-server.md](a1-server.md).)

**Result:**
