# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "C ok" closes pass C, and a line you say nothing about worked. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.24.0, Qualia 0.11.0, Knack 0.4.1, Stint 0.13.1, Lode 0.2.3, Trellis 0.5.0, Instinct 0.2.0, Haft and Helm 0.2.0, Anneal 0.1.0, Faetouched Fixes 1.20.0, Immersive Portals 6.0.7, Unium 2.1, Tendon 0.3.1 and Cantrip 0.6.0, on the mod list you finalised on 2026-12-17 and Java 25.

---

## Ready now

### DD. The Leshy hunting by itself (Instinct 0.2.0)

In a new creative world of the type "Faetouched Test", on flat open ground, run `/leshy spawn`. Fly 25 blocks back, then go to survival.

1. It turns to you, then walks, jogs and drops to all fours. Each pace runs into the next with no snap or jump.
2. Run in curves: its feet keep up with the ground, and its body swings round with no jerk.
3. Let it reach you: it rears up from all fours and stands over you, facing you.
4. In creative, get onto a pillar of four blocks beside it, then go to survival: it stands below facing you, looks about once, turns its back and strolls off.

If something is wrong, run `/leshy info` right then and send its line. Known, no need to report: it does not hurt you yet, and it goes nowhere special in deep water.

### EE. Staking a garden (Trellis 0.5.0)

On flat, open grass, run `/give @s trellis:gardening_tool` and hold it.

1. Right-click a grass block: it gets a pale outline.
2. Look at a block at least 5 away on both sides: a green rectangle shows on the ground, with its size above the hotbar.
3. Move your aim until the rectangle covers a flower pot, a stone block or a step in the ground: it turns red, and the words say why.

Known, no need to report: a garden can't be begun by hand yet, so a second click only says that the plot can be staked. The tool's look is a placeholder.

### FF. Tools with parts (Haft and Helm 0.2.0)

Make a new world of the **normal** type, in survival with cheats on (not "Faetouched Test": a head that flies off could fall into the void there). Run `/haftandhelm kit` and place the mending bench.

1. The tooltip of each tool names its parts and how each is. There is no durability bar.
2. Mine stone with the second pickaxe, some 30 blocks. Its edge goes dull and shows it, its head begins to rattle, and at last the head flies off and the pickaxe is only its haft.
3. Walk into the head: it is back on the pickaxe.
4. Whetstone in the other hand, hold use: a grinding is heard, and the dull look goes.
5. Lay the pickaxe on the bench: it is seen lying there. Click it with a gold nugget until the crack is filled, then take it back with an empty hand: the haft has a gold seam.
6. Lay a tool on the bench and break the bench: the tool is back in your pack.

**Choose:** whether real tools go this way (parts that wear one by one, faults that show, mending by hand), or it stops at these three.

### GG. The first blade at the anvil (Anneal 0.1.0)

On open ground, run `/anneal setup`.

1. Lay a blank in the hearth and pull the bellows by right-clicking its side. The piece glows through its colours, a note sounds at each change, and it sparks when white.
2. Right-click the hearth's top with the hammer in hand. The piece comes to your other hand, still glowing, and its tooltip names the colour.
3. Lay it on the anvil and strike with the hammer. Good blows ring, and the line above the hotbar counts them.
4. Strike it once it is dull. It clacks, and the line says it cracked. Then sneak and right-click the anvil's side with an empty hand: the piece comes off as it is.
5. Take a piece past white and keep pulling. Red warnings and smoke come first, and at least three seconds later a pull destroys it.
6. Finish a blade with 18 good blows. It lies on the anvil under its new name.

If something looks wrong, run `/anneal look` and `/annealc look` while looking at the station, and send both lines. Known, no need to report: every look and sound is a placeholder.

### The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one pass.

- **The workshop's two drawing faults, mended:** a gem on the cutting block that jumps as you move, and the glass drawn over the words. (Helve)
- **Playing a garden, with its display:** waits for the in-world menus that begin one. (Trellis, Helve)
- **The Leshy's gore with a stun:** after the hunt. (Cantrip 0.6.0)
- **Vein mining by ear, on tin.** (Issue 51)
- **Placing a workpiece and taking it back in survival.** (Stint 0.14.0)
- **The Leshy's ledge climb:** its clips are made and wait for Instinct, which gives it the way up. (B-224)
- **The chiselled vein's last checks** change nothing you see. (B-206)

The garden is wired to its new groundwork (B-211, Trellis 0.2.0, installed 2026-12-18); there is nothing to see until its look is built, which needs your decisions and art first (the list is with the plan session).

## Only if you switch far land on

Unium's far land is off in your game (`distantPreviews`), and on 2026-12-23 you chose to leave it off. Pass Z can show nothing until it is on.

### Z. Far trees drawn whole (B-230, third round; Faetouched Fixes 1.16.0)

Over forest in new land, flying.

1. Far crowns are whole: no flat cuts along chunk lines, no tree with a side missing.

Then run `/fttrees` once and send its line, whatever you saw: it says what the drawing cost in your game, which is not yet measured. Known, no need to report: where far land meets land already generated, a tree that would reach across is left out.

## Waiting for a multiplayer sitting

A second player watching a vein worked (flashes, spikes, answers), the carving scenes shown to both, Momentum's bar on a server.
