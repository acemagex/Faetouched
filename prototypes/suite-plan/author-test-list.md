# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "C ok" closes pass C, and a line you say nothing about worked. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.24.0, Qualia 0.11.0, Knack 0.4.1, Stint 0.13.1, Lode 0.2.3, Trellis 0.5.0, Instinct 0.2.0, Haft and Helm 0.2.0, Anneal 0.1.0, Faetouched Fixes 1.22.0, Immersive Portals 6.0.7, Unium 2.1, Tendon 0.3.1 and Cantrip 0.6.0, on the mod list you finalised on 2026-12-17 and Java 25.

---

## Ready now

### HH. Flying without the hitches (Faetouched Fixes 1.22.0)

Any world, shaders off (with a shader pack on, Create's drawing library switches itself off and there is nothing to compare). Fly into land that isn't made yet. Each command lasts until you close the game.

1. Fly for a minute or two before any command: this is how the game runs today.
2. Run `/flywheel_helpers higher` and fly on into new land.
3. Run `/flywheel_helpers none` and fly on.
4. Look at a running Create machine under both: it turns and looks as always.

**Choose:** what the game uses from now on.

- **A. `higher`** (recommended): on a busy PC the test flights fell from 293 hitches a minute to 1.6.
- **B. `none`:** 293 to 11, and on a quiet PC 23 to none. A frame at a big Create base takes about 6% longer.
- **C. As it is today.**

### The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one pass.

- **The workshop's two drawing faults, mended:** a gem on the cutting block that jumps as you move, and the glass drawn over the words. (Helve)
- **Mending with gold, once more:** the seam lies on the haft without flickering. (Haft and Helm)
- **Playing a garden, with its display:** waits for the in-world menus that begin one. (Trellis, Helve)
- **The Leshy's gore with a stun:** after the hunt. (Cantrip 0.6.0)
- **Vein mining by ear, on tin.** (Issue 51)
- **Placing a workpiece and taking it back in survival.** (Stint 0.14.0)
- **The Leshy's ledge climb:** its clips are made and wait for Instinct, which gives it the way up. (B-224)
- **The chiselled vein's last checks** change nothing you see. (B-206)

## Only if you switch far land on

Unium's far land is off in your game (`distantPreviews`), and on 2026-12-23 you chose to leave it off. Pass Z can show nothing until it is on.

### Z. Far trees drawn whole (B-230, third round; Faetouched Fixes 1.16.0)

Over forest in new land, flying.

1. Far crowns are whole: no flat cuts along chunk lines, no tree with a side missing.

Then run `/fttrees` once and send its line, whatever you saw: it says what the drawing cost in your game, which is not yet measured. Known, no need to report: where far land meets land already generated, a tree that would reach across is left out.

## Waiting for a multiplayer sitting

A second player watching a vein worked (flashes, spikes, answers), the carving scenes shown to both, Momentum's bar on a server.
