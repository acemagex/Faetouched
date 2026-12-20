# Spike check A1 on a dedicated server (B-121)

Check A1 of the systems suite's spike (`knowledge/proposals/systems-suite-spike.md`, the A1 row): **when the server raises a player's block-break-speed attribute, does the game on the player's side follow it, or do blocks flicker back?** Only a person playing can see it, so it is run on the pack's own dedicated server, joined from the game on this computer. The answer decides how Knack's Momentum and Surge are built: a plain attribute modifier, or NeoForge's break-speed event with a mirror on the client.

## What is already known (read, not run)

- The attribute is `minecraft:player.block_break_speed`: default 1.0, range 0 to 1024, and marked to be sent to the client (`Attributes`, read with javap from Minecraft 1.21.1's client jar under Prism's `libraries`).
- The game multiplies the mining speed by it (`Player.getDestroySpeed`, same jar), so a wooden pickaxe on stone, standing on the ground, takes 23 ticks (about 1.1 s) at 1 and 6 ticks (about 0.3 s) at 4.
- `/attribute <target> <attribute> base set <value>` and `base get` exist in 1.21.1, and the command needs operator level 2 (`AttributeCommand`, same jar). There is no `base reset` in this version: put the value back with `base set 1`.

What only a game can show: whether your side breaks the block at the new speed, and whether the server agrees with it (if the two disagree, the block breaks and then pops back).

## Before you start

- The game may be open or closed. Close other big programs if you can: the server takes up to 6 GB of memory and the game up to its 11.7 GB.
- While the held server runs, don't let other sessions start headless runs. With your game open they refuse anyway, and the tool's lock stops new ones; an older copy of the tool in another task folder doesn't know the lock and could delete the held server's world under it (this happened in B-121's own test, on purpose, with no harm done beyond that test world).

## 1. Start the held server

In a PowerShell window in the pack folder (`C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched`):

```powershell
node tools/headless-test.js hold
```

It takes **about a minute** (the server itself was up in 44 s in B-121's runs). Wait for the line that starts with **`READY`**. It gives the address and how to stop it. Leave this window open: it shows who logs in, and any refused connection.

## 2. Join

1. Start the game from Prism if it isn't running.
2. **Multiplayer > Direct Connection**, type **`127.0.0.1:25565`**, **Join Server**.
3. You spawn in survival mode in a flat world (peaceful, no spawn protection). The PowerShell window says `<your name> logged in; made an operator`. You need that for the commands below. If it doesn't say so, type `op <your name>` into the PowerShell window (lines typed there go to the server console).

Stay in **survival** mode: in creative every block breaks instantly, and the test shows nothing.

## 3. The test

Type these in chat (`T`), with the `/`:

1. Get the tools:
   - `/give @s minecraft:wooden_pickaxe`
   - `/give @s minecraft:stone 8`

   Place the 8 stone blocks on the ground in a row in front of you, and stand on the ground (mining in the air is 5 times slower).
2. **Normal speed (the control).** Hold the wooden pickaxe and mine 3 stone blocks. Each takes a little over a second.
3. **Raise the attribute:**
   - `/attribute @s minecraft:player.block_break_speed base set 4`
   - `/attribute @s minecraft:player.block_break_speed base get` should answer 4.
4. **Raised speed.** Mine 3 more stone blocks. Watch for two things:
   - Does each break in about a third of a second, clearly faster than in step 2?
   - Does any block **pop back** a moment after it breaks (it disappears, then reappears)?
5. **Put it back:** `/attribute @s minecraft:player.block_break_speed base set 1`, then mine the last 2 blocks: back to a little over a second each.

## 4. Stop

Leave the server (**Disconnect**), then type `stop` in the PowerShell window (or run `node tools/headless-test.js stop` in another window). Wait for `the server stopped (exit code 0)`. Saving takes under a minute. If you forget, it stops by itself after 3 hours.

## If it goes wrong

- **The game can't join** (a "Disconnected" or "Incompatible" screen): the PowerShell window prints a `REFUSED` line with the server's own line, and `[game]` lines from the game's log. Tell Claude what the screen said. The server's whole output is in `runs\<time>-hold\console.log` in `C:\Users\Ace\faetouched-headless` while it runs, and a summary (`report.md`) is written there once it stops. B-121 could not test a real join: the server answered the game's server-list ping (as "modded", Minecraft 1.21.1, protocol 767), and a scripted login dropped halfway showed up in the window as `REFUSED` with the server's line, but NeoForge's mod check only happens when a real, signed-in game joins. The one mod known to matter, Photon (its network channels must be on both sides), is put back on the server.
- **`hold` refuses to start:** it says why (another server running, the port taken, too little free memory, a held server already up) and what to do.
- **No `made an operator` line:** type `op <your name>` in the PowerShell window.

## The question

**With the attribute at 4, did stone break clearly faster than in the control, with no block popping back?**

- **Yes, faster, and nothing popped back:** the game follows the server's attribute. Momentum and Surge can be plain attribute modifiers.
- **Faster, but blocks popped back,** or **not faster:** the game does not follow it cleanly. They need NeoForge's break-speed event with a mirror on the client.

## Result (2026-12-09)

**Passed.** The author joined the held server (its first real, signed-in join: one login, made an operator, no refused connection; "Done" after 69 s, 6 minutes in all, exit code 0) and reported: "Headless test passed; changing block break speed to 4 increased break speed as expected." Momentum and Surge can be plain attribute modifiers. Asked about the pop-back, the author answered the same day: "No blocks popped back at break speed 4." With the server on the same computer there is no network delay, so the moment a speed falls under real latency is left to the 2a play stop.
