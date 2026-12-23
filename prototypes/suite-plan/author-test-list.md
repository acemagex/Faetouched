# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "C ok" closes pass C, and a line you say nothing about worked. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.20.0, Qualia 0.9.1, Knack 0.4.0, Stint 0.13.0, Lode 0.2.3, Trellis 0.2.0, Faetouched Fixes 1.18.0, Immersive Portals 6.0.7 (on trial), Unium 2.1, Tendon 0.3.1 and Cantrip 0.5.0, on the mod list you finalised on 2026-12-17 and Java 25.

---

## Ready now

### AA. A portal you build yourself (Immersive Portals 6.0.7, Faetouched Fixes 1.18.0)

A new creative test world, not one you care about. Build and light a nether portal, and put a chest, a mob and a turning Create cogwheel on the far side.

1. Look through from several angles: the land, the chest, the mob and the cogwheel all show, and nothing on your own side disappears.
2. The far side's light and colour are right.
3. Walk through and back.

If something is wrong, take a screenshot and leave `latest.log` as it is. Known, no need to report: Unium's far land is off in every world while Immersive Portals is in, and "Chunk loading failure" lines in the log.

### The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one pass.

- **The Leshy hunting by itself:** noticing you, the change from walk to sprint, looking for you when it can't reach you. Waits for its server tests. (Issue 45, pull request 127)
- **The Leshy's gore with a stun:** after the hunt. (Cantrip 0.6.0)
- **The staff workshop's throwaway test:** aiming at sockets, the words beside the crosshair, and sending a gem to a stand with one click. (Helve)
- **Vein mining by ear, on tin.** (Issue 51)
- **The first blade at the anvil,** worked by its colour. (Anneal, issue 53)
- **Placing a workpiece and taking it back in survival.** (Stint 0.14.0)
- **The Leshy's ledge climb:** its clips are made and wait for Instinct, which gives it the way up. (B-224)
- **The chiselled vein's last checks** change nothing you see. (B-206)

The garden is wired to its new groundwork (B-211, Trellis 0.2.0, installed 2026-12-18); there is nothing to see until its look is built, which needs your decisions and art first (the list is with the plan session).

## Waiting for far land to be back

Immersive Portals switches off Unium's far land. On 2026-12-22 you chose to try portals while a way to have both is looked for.

### Z. Far trees drawn whole (B-230, third round; Faetouched Fixes 1.16.0)

Over forest in new land, flying.

1. Far crowns are whole: no flat cuts along chunk lines, no tree with a side missing.

Then run `/fttrees` once and send its line, whatever you saw: it says what the drawing cost in your game, which is not yet measured. Known, no need to report: where far land meets land already generated, a tree that would reach across is left out.

## Waiting for a multiplayer sitting

A second player watching a vein worked (flashes, spikes, answers), the carving scenes shown to both, Momentum's bar on a server.
