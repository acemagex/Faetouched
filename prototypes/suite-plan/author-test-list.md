# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "C ok" closes pass C, and a line you say nothing about worked. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.27.0, Qualia 0.11.2, Knack 0.4.4, Stint 0.23.0, Lode 0.2.3, Trellis 0.6.0, Instinct 0.2.0, Haft and Helm 0.2.0, Anneal 0.1.0, Cantrip 0.15.0, Helve 0.6.0, Hand and Hearth 0.7.1, Pollard 0.5.0, Nock 0.6.0, Effluvia 0.0.1, Cotter 0.2.1, Tendon 0.3.1, Snag 0.1.1, Faetouched Fixes 1.27.0, Immersive Portals 6.0.7 and Unium 2.1, on the mod list you finalised on 2026-12-17 and Java 25.

---

## Ready now

### II. The morning's install (Faetouched Fixes 1.26.0, Snag, and our display by the crosshair)

Any world.

1. Break a block or two with Haft and Helm's pickaxe or work a vein: our mods' own display shows by the crosshair again. It was switched off (`hide_hud`), and you chose to show it.
2. Put a lead on a Biomes O' Plenty boat, tie it to a fence, leave the world and come back: the boat is still tied.
3. Play for 20 to 30 minutes, over new land and over land you know. Then type `/snag` and open the link it gives: the page says what stuttered and which mod it was. Say where it is wrong, or where you could not tell what it means.

Known, no need to try: the game now guards Create's items while it starts, and Create's drawing helpers run at the higher priority from every start.

### JJ. Gases on their new engine (Effluvia)

Any world, creative, open ground. Run `/effluvia put faetouched:steam 24`: steam appears three blocks above you.

1. The cloud drifts and spreads as it did before the switch.
2. Fly into it: your view takes the gas's colour, stronger deeper in.
3. Place a gas collector and a gas vent, and right-click both: their screens open, and the collector fills beside a cloud.

Known, no need to report: gas that stood in collectors from before the switch is gone, and in steam with shaders the picture changes slightly at the cloud's edge.

### KK. Felling a tree by hand (Pollard)

Beside any tree with a trunk of about a block. Run `/function faetouched:try/felling`.

1. Trees stand leaning a little, each its own way. Hang the plumb line on a trunk with a right-click: it shows which way and how hard.
2. Sneak and right-click the trunk with the axe on the side it leans to. Cut the notch along the two lines, then hold on the far side and let go when the trunk creaks: it falls towards the notch.
3. Fell one against its lean: it asks for wedges first, and then falls your way too.
4. Sneak and right-click the log with the axe: hold on limbs to take them off, then hold on the stem to cut it in two.
5. With a wedge in your other hand, hold on a trimmed length: it splits into staves.

Known: no recipes yet, and all looks and sounds are placeholders.

### LL. Bows and arrows (Nock)

Open ground, survival. Each command sets its place two blocks ahead of you.

1. `/nock setup`: bend the bow on the stick and shave the stiff parts until both arms bend alike.
2. `/nock setup arrows`: put arrows together at the fletching table and shoot some.
3. `/nock setup unstrung`: shoot the longbow in your pack once. Its string gives way and the bow stays; string it again on the stick.

### MM. One staff, from a log to a cast (Cantrip)

Run `/function faetouched:try/staff` and place what it gives you.

1. Place a stripped log with two free blocks above it and use the carving tool on it. Take chips with the left button until the staff is free (sneak and turn the wheel for larger chips).
2. Use the staff on the tracing table, then follow the line with the right button held: the glyph is on the staff.
3. Follow the line on the study: you learn a spell.
4. At the workstation, cut the raw gem, set it and attune the staff. Then cast.

Known: shapes, recipes and the spell are placeholders. Carving still goes on with an empty hand; the next Stint needs the tool for every chip.

### NN. A garden, from staking to harvest (Trellis)

On flat, open grass. Run `/function faetouched:try/garden`.

1. Right-click two opposite corners with the gardening tool, about 10 blocks apart: four pots and a tool hang in the air before you.
2. Click each pot with another seed in hand, then hold on the tool for a second: the garden begins.
3. Click an empty tilled tile: the ring of seeds opens in the world, in front of everything, and stays steady as you move. Two quick clicks plant the last kind again.
4. Hold the button for a moment instead: the ring of what mana buys opens.

### OO. Stations (Hand and Hearth)

Creative, open ground. Each command sets its station in front of you: turn a quarter before the next.

1. `/handandhearth trial`: lay hides on the empty rack. Each click makes it a step higher, and an empty hand takes the top one off.
2. `/handandhearth trial surface`: the words at each place on the table fit what lies there, and a ghost shows what in your hand would fit. The small arrow on the rack moves the bricks to the table.
3. `/handandhearth trial vessel`: the pot's lid lifts and shuts with a click.
4. `/handandhearth trial site`: hold on the wheel's crank. The wool is spun, and the wheel stops soon after you let go.

If something looks wrong, run `/handandhearth look` while looking at it and send its lines.

### PP. A stone vein worked by ear

Run `/vein ear tin`: a tin vein grows above your head. Tap it with the left button and listen for the one hidden flaw, then strike there with a right-click.

**Choose:** should every stone tin vein work like this from now on? A. Yes. B. Not yet, and say what is missing.

### The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one pass.

- **The workshop's two drawing faults, mended:** a gem on the cutting block that jumps as you move, and the glass drawn over the words. (Helve)
- **A cleaner cut of tin smelts sooner and crushes to more.** (Pull request 282)
- **Mending with gold, once more:** the seam lies on the haft without flickering. (Haft and Helm)
- **The Leshy's gore with a stun:** after the hunt. (Cantrip 0.6.0)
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
