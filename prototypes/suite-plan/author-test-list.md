# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "C ok" closes pass C, and a line you say nothing about worked. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.24.0, Qualia 0.11.0, Knack 0.4.1, Stint 0.13.1, Lode 0.2.3, Trellis 0.5.0, Instinct 0.2.0, Faetouched Fixes 1.20.0, Immersive Portals 6.0.7, Unium 2.1, Tendon 0.3.1 and Cantrip 0.6.0, on the mod list you finalised on 2026-12-17 and Java 25.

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

### The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one pass.

- **The workshop's two drawing faults, mended:** a gem on the cutting block that jumps as you move, and the glass drawn over the words. (Helve)
- **Three test tools that wear and are mended by hand.** (Haft and Helm 0.2.0, pull request 145)
- **Playing a garden, with its display:** waits for the in-world menus that begin one. (Trellis, Helve)
- **The Leshy's gore with a stun:** after the hunt. (Cantrip 0.6.0)
- **Vein mining by ear, on tin.** (Issue 51)
- **The first blade at the anvil,** worked by its colour. (Anneal, issue 53)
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
