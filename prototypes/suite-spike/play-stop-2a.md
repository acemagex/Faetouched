# The 2a play stop: knacks on a pickaxe (B-127)

You are here to answer two questions, at the bottom: **is skill on a pick fun, and is choosing a knack a real choice?** Everything below is in aid of that. About 15 minutes alone, then 10 on the joinable server.

## What there is

| Knack | How it works | Number to feel |
|---|---|---|
| **Momentum** | Nothing to press: keep mining and you speed up | Up to 2.5x, reached after 6 seconds of mining |
| **Surge** | Right-click to start | 8x for 5 seconds, then 30 seconds of cooldown; costs 10 durability |
| **Tempo striking** | Right-click switches it on; click on the beat to break a block at once | A beat every 8 ticks (0.4 s) |

Any pickaxe can carry **one** of them at a time. The **Knack Swapper** (a new item; no recipe) moves the pickaxe on to the next. Its texture is a placeholder.

## Get set up

The game must have been started since the B-127 branch was merged (a new item needs a restart).

1. Make a new world: **Superflat**, **cheats on**, then `/gamemode survival` and `/difficulty peaceful`.
2. Two commands:
   - `/give @s minecraft:diamond_pickaxe`
   - `/give @s faetouched:knack_swapper`
3. EMI hides a new item until you run `/emiacc reload --force` once.

**Swapping knacks.** The swapper works from the **off hand**, with the pickaxe in the main hand. A new pickaxe has no knack; the first right-click gives it Momentum, then Surge, Tempo, Momentum again. The action bar names the one it now has.

**Take the swapper out of the off hand afterwards.** While it is there it uses your right-click, so Surge and Tempo cannot be started. The quick way: keep it in hotbar slot 2 and leave the off hand empty.

- On slot 2 press **F** (the swapper goes to the off hand), switch to the pickaxe, right-click until you have the knack you want.
- Switch back to the now empty slot 2 and press **F** again (the swapper comes back).

(By command instead: `/knack grant @s faetouched:momentum`, `/knack grant @s faetouched:surge` or `/knack grant @s faetouched:tempo`. `/knack held` says what the pickaxe carries.)

## Try each one

Build a block of stone to mine: `/fill ~2 ~ ~-8 ~17 ~2 ~7 minecraft:stone`. Run it again to refill.

### Momentum (a minute or two)

Mine along the wall without stopping, then pause, then carry on.

- [ ] How do the steps feel, and the time to the top?
- [ ] The grace window: can you move from block to block, or let go for a moment, without losing speed?
- [ ] The bar above the crosshair fills and turns gold at the top, with a chime.
- [ ] Above 2x, each block costs one extra durability. Do you notice, and is that fair?

### Surge (a minute or two)

Right-click, then mine. You can also right-click in the middle of a swing.

- [ ] The bar empties with the seconds beside it, then fills again for the cooldown.
- [ ] A sound at the end, and a bell when it is ready again (also while you hold something else).
- [ ] Right-click during the cooldown: the action bar names the time left.
- [ ] Switch to another item mid-burst and back: the speed leaves and returns.
- [ ] **No block pops back** when the burst ends.
- [ ] Right-click on a chest opens the chest; with a torch in the off hand, facing a wall, it places the torch.

### Tempo striking (two or three minutes)

Right-click to switch it on, then click on the beat while looking at stone. Right-click again to switch it off.

- [ ] The beat's sound, also while you hold something else. Is it loud enough, or annoying?
- [ ] The cue on the face you look at: fading in blue, gold in the window, red after a miss.
- [ ] A click on the beat breaks the block at once; a miss does nothing else.
- [ ] With it on, `/setblock ~2 ~ ~ minecraft:dirt` mines as normal, and so does `/setblock ~2 ~ ~ minecraft:obsidian`.
- [ ] Look at a block under water, and with your shader pack on: is the cue still there?

### Also look at

- [ ] One right-click with the swapper moves **one** step, not two or more.
- [ ] The pickaxe's tooltip names its knack.
- [ ] The bar above the crosshair is not in the way (`hud_offset`, `hud_scale`, `cue_opacity` and `hide_hud` in `minecraft/config/heddle-client.toml`).
- [ ] Log out mid-run and back in: is it still going? `/reload` ends a run but keeps the cooldown.

## Count blocks a minute

This is what makes the three comparable. Set up the count once:

```
/scoreboard objectives add mined minecraft.mined:minecraft.stone
/scoreboard objectives setdisplay sidebar mined
```

For each round: refill the stone, `/scoreboard players set @s mined 0`, start a 60 second timer on your phone, mine, and note the number.

| Round | Pickaxe | Blocks in 60 s |
|---|---|---|
| No knack | a fresh diamond pickaxe (the swapper cannot take a knack off) | |
| Momentum | swap or grant it | |
| Surge | use it twice: at the start and when it is ready again | |
| Tempo | switched on throughout | |

Use a fresh pickaxe, or the same one repaired, so wear does not change the rounds. Blocks broken by a Tempo strike are counted too. If Tempo's number looks far too low for what you broke, say so.

## Change a number

Each knack is one file in `minecraft/kubejs/data/faetouched/knack/knack/`. Save it, then `/reload`.

| File | Numbers |
|---|---|
| `momentum.json` | `max_multiplier` 2.5, `ramp_ticks` 120, `grace_ticks` 20, `step` 0.25, `worn_max_multiplier` 2; the cost (1 more per block above 2x) |
| `surge.json` | `multiplier` 8, `duration_ticks` 100, `cooldown_ticks` 600; the cost's `amount` 10 |
| `tempo.json` | `period_ticks` 8, `window_ticks` 2, `max_hardness` 5, `miss_flash_ticks` 4; the cost's `amount` 1; the beat's `volume` 0.5 |

20 ticks are one second. `suite/knack/docs/knack-files.md` explains the rest.

## On the joinable server

1. In PowerShell, in the pack folder: `node tools/headless-test.js hold`, and wait for the line starting `READY`.
2. In the game: **Multiplayer > Direct Connection**, `127.0.0.1:25565`. You are made an operator; run the same commands.
3. When done, disconnect and type `stop` in the PowerShell window.

What differs there:

- The server and your game are separate programs, as in real multiplayer, so this is where a **block popping back** would show: at Surge's end, when Momentum drops, when you switch tools mid-burst, and when you swap the knack. Both run on this computer, though, so there is next to no network delay: it is not the same as a friend's connection.
- A number you change in a file reaches the server only when you stop it and start it again.

## The two questions

1. **Is skill on a pick fun?** (Tempo above all: would you leave it on?)
2. **Is choosing a knack a real choice?** Look at your counts and how each felt: is there one you would always pick, or one you never would?

Tell Claude your answers, your counts and anything on the lists that was off.
