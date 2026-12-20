# Antigravity conversation: Woodcutting Game Mechanics Direction (2026-12-10)

This is a brainstorm between the author and Gemini in Google Antigravity. Its Antigravity title is "Woodcutting Game Mechanics Direction" and its id is `7967fd56-c399-48d9-b70a-fae73b145cf8`. It was extracted on 2026-12-10 from Antigravity's local database as a noisy text extract (`.claude/handoffs/antigravity-woodcutting-conversation-talk.txt`, git-ignored) and cleaned by an agent. Text may be missing or wrongly joined. Nothing in this note is a decision unless the author's own words say so. Everything under "What Gemini proposed" is Gemini's proposal, and its readings of mod code were not checked here.

The conversation holds 2 author messages (steps 0 and 38) and 13 Gemini replies. Eleven of those replies (steps 1, 5, 12, 19, 25, 30, 34, 39, 45, 52, 57) are only working notes: which knowledge files and Dynamic Trees classes Gemini was reading. Two replies (steps 37 and 62) hold the proposals.

## What the author said

### Step 0

> I've got ideas for how to use the systems being built to make interesting smithing, mining, ore excavation, exploration, combat, magic, alchemy, textile fabrication, metallurgy, and farming. I am not sure what direction I should take for woodcutting.

### Step 38

> How hard would it be to modify Dynamic Trees' behavior so that a felled tree that has been stripped of branches turns into an entity that the player collides with, and can drag around, to be processed like a log would in reality?

## What Gemini proposed

### Steps 1, 5, 12, 19, 25, 30, 34 (working notes)

Gemini read the pack's knowledge index and status, the systems suite plan and contracts (Heddle, Qualia, Knack, Stint, the first vein Stint), the Dynamic Trees concept, the textiles proposal, `ideas.md`, and two earlier research notes from 2026-11-30 on the systems suite. No proposals here.

### Step 37 (reply to step 0)

Gemini's framing: woodcutting is a hard fit because Dynamic Trees already turns a whole tree into one break action. Mining has many blocks in a row for Knack abilities to chain across, and ore veins suit a Stint. The earlier carpenter ideas in the pack mostly covered work after harvest (seasoning, steam bending, riving, charcoal), not the felling itself. Gemini says the lever for a distinct feel is that a tree is tall, directional, living, branching geometry in open terrain. It offered four directions, "to take or combine":

- **Direction 1: Directional Felling and Landing Physics (spatial or trajectory game).**
  - Builder's floor: plain chopping still fells a tree into ordinary logs.
  - A Felling Stint for mature or timber-grade trees, in three steps: a notch (open, required: strike the face the tree should fall toward), a wedge or limb step (open, optional: steer the fall, prevent pinching, or lop branches first), and a back cut (timed or directional, required: release the hinge cleanly so the trunk does not split vertically, called "barber-chair").
  - Where the tree lands sets part of its quality. Cliffs, stone or a thick trunk bruise or split the timber. Open grass, snow or water land it unbroken.
  - Domino clearing: aim a heavy tree into smaller trees to knock them down, trading timber grade for bulk firewood and charcoal.
  - Gemini's reading of Dynamic Trees (not checked here): it already makes a felled tree a physical `FallingTreeEntity` that tips in a direction.
- **Direction 2: Tree-Anatomy Dissection and Bucking (Gemini's comparison: "Hardspace: Shipbreaker for Trees").**
  - Base chop gives bulk logs. Surgical Stints give shaped timber: a Long Bole (mill shafts, beams), Natural Crook (curved hafts, scythes, wheel rims), Fork (dowsing rods, yokes), Root Burl (mallets, figured panels).
  - Optional relief cuts (an undercut before a top cut) stop a falling limb tearing bark, raising the yield's quality.
  - Because Stints can be resumed and are not locked to one player, one player can limb high branches while another preps the base.
  - Optional ground-bucking bridge: a felled prized tree drops a physical log or bole you debark (bark for alchemy or tanning) and rive along the grain by driving wedge props.
  - It builds on the "compass timber" idea from the two 2026-11-30 research notes.
- **Direction 3: Living Forestry, Pre-Fell Craft and Fae Rules (ecological and folkloric).**
  - Coppicing versus uprooting: a clean coppice cut leaves a managed stool that regrows faster and gives straighter polewood over repeated harvests. Gemini says Dynamic Trees already leaves a tree alive if cut above the base (Gemini's reading).
  - Standing seasoning by girdling: strip a ring of bark so the tree dies standing, return later (settled by Heddle's clocks while unloaded) and fell it for pre-seasoned timber.
  - Cold iron versus fae wood: felling a fae, twilight or ancient tree with a bog iron or steel axe is fast and silences woodland hazards but strips its `fae_resonant` quale (Gemini's proposed label). A bronze, silver or flint axe keeps the magical quality.
  - Gas-bearing woods tied to Effluvia: bog willows bleed bog miasma, pitch pines leak flammable vapour, fae trees breathe glimmermist (so logging at night or in shade). The gas names are Gemini's.
- **Direction 4: Forest-Flow Axe Knacks and "Working the Grain" (kinesthetic).**
  - Alternating-Face Kerf: Heddle lights alternating faces around a thick trunk, so you circle it as you chop and manage bind and pinch.
  - Axe Knack candidates: Woodsman's Cadence (speed builds per tree felled, with a window of about 6 to 8 seconds), Brush Sweep (one wide arc clears leaves, vines, thin branches up to radius 2), Gravity or Plunge Cleave (falling speed multiplies bite), Riving Strike (toggle that spends extra durability to split or debark wood in the field), Domino Blow (a falling tree chain-fells the one it hits).
  - Gemini notes Better Combat touches axes, so this is where Heddle's Better Combat stand-down switch would matter.
- **Wood qualities (Qualia), proposed as different from ore's Richness and Cut:**
  - Ring Density or Grain: `levels` from supple to tight, no good or bad bands, from the tree (biome, elevation, trunk radius). A pure trade-off: supple for hafts and bows, tight for frames and hotter charcoal.
  - Integrity or Split: `levels` (splintered, sound, true), from the woodcutting Stint score. Plain chopping defaults to splintered or plain.
  - Traits: `labels` (`heartwood`, `crook`, `burl`, `fae_resonant`, `spalted`, `standing_seasoned`), from tree anatomy, axe material and prep. These carry into carpentry, charcoal, casks and builder wood. All label names are Gemini's.
- **Natural hybrid offered as a starting point:** everyday trees and bulk charcoal or building wood use axe Knacks (Cadence, Brush Sweep, Domino, Riving Strike). Mature, special or fae trees use Directional Felling plus an Anatomy Stint, optionally girdled or felled with a non-iron axe.

Question Gemini put to the author: which part of woodcutting feels most under-explored compared with the other professions, and should it be (a) a spatial or physics puzzle (directional felling and landing), (b) a precision dissection of Dynamic Trees shapes, (c) an ecological or fae craft (coppicing, girdling, cold iron versus fae wood), or (d) mostly kinesthetic forest-clearing flow through Knacks?

### Steps 39, 45, 52, 57 (working notes)

Gemini listed Dynamic Trees classes in the installed jar and read their bytecode and the pack's Dynamic Trees configs. Classes it named: `FallingTreeEntity`, `FalloverAnimationHandler`, `AnimationHandler`, `AnimationHandlers`, `BranchDestructionData`, `FallingTreeRenderer`, `FallingTreeEntityModel`, `BranchBlock`. In its thinking text Gemini also mentions a "critical flaw in data persistence logic" in how `FallingTreeEntity` saves its payload (the outer tag passed into item stack serialization). This is only in its thinking text, is not in its final reply, and was not checked here.

### Step 62 (reply to step 38)

Short answer from Gemini: doable, moderate difficulty overall, with one tricky piece (solid collision on a long rotated entity) and a clean way to avoid a physics-engine rabbit hole. Gemini says it checked the installed Dynamic Trees 1.7.2 jar and the pack's server config. It proposes this as part of the planned Dynamic Trees compatibility mod from the systems suite gameplan.

Difficulty by piece (all of it Gemini's reading and estimate, not checked here):

1. **Detecting a branchless tree and hooking the fall: Easy.**
   - `BranchDestructionData` records each destroyed branch's relative position, radius, connections, `trunkHeight`, `cutPos`, `toolDir`, `species`, `woodVolume` and `destroyedLeaves`.
   - "Stripped of branches" could be a check on that data (no leaves, no side offshoots above a threshold).
   - Gemini says `enableBranchClimbing = true` is already on, so limbing a standing tree already works in the world.
   - Handoff point: a small Mixin on `FallingTreeEntity` near `shouldDie()` and `dropPayLoad()`. Dynamic Trees finishes its fall animation, then the mixin spawns the mod's own `FelledLogEntity` at the landed position, length, taper and orientation, instead of dropping log items. Using a new entity avoids Dynamic Trees' animation and persistence quirks.
2. **Rendering across the 8 Dynamic Trees addons: Easy to Moderate.** A `FelledLogEntity` renderer could take bark and end-grain textures from each tree's `Species` and `Family`, so no per-wood art is needed. Gemini names these addon packs: Biomes O' Plenty, BWG, Regions Unexplored, Terralith, Twilight Forest, BetterEnd, BetterNether. The mesh would be segmented and tapered along the log's spine.
3. **Solid collision with the player: Moderate to Hard (the main crux).**
   - Vanilla collision only knows axis-aligned boxes, so one box around a log at 45 degrees would be a big invisible wall.
   - Recommended: a segmented spine of roughly 1-block boxes using `PartEntity` (like the Ender Dragon's parts), plus a small collision mixin so the parts count in entity collision. This gives per-segment aiming (middle to buck, butt end to hitch a rope, strip bark section by section) and lets players walk along the top (Gemini mentions `Steppy`). Rated Moderate.
   - Trap to avoid: true rotated-box or rigid-body physics (rolling, stacking, torque), rated Very Hard, in Valkyrien Skies territory, bad for multiplayer sync and performance. Fake rolling visually instead.
4. **Dragging and hauling: Moderate.**
   - A two-point trailer hitch (front point and tail point, fixed length), "about 50 lines" of math. Walking pulls the front point and the tail follows, so the log swings around corners.
   - Movement slows with `woodVolume`, so a thin birch pole is easy and a massive oak bole forces bucking shorter or using a horse, water or Create.
   - Both ends sample terrain height (about 1-block step-up, cliff blocking) for automatic pitch.
   - Water checks at the ends give buoyancy and river floating "almost for free", so logs could float down Streams Reflowing or Climate Rivers to a mill.
   - The same hitch could later attach to a horse, a Create contraption or cart, or a rope pulley or winch.
5. **Processing the log like reality: a clean fit with the systems suite (Qualia, Stint, Hand and Hearth).**
   - Field bucking: sawing or chopping a middle segment splits one log entity into two shorter ones, or chops a short section into log items that carry the tree's Qualia.
   - Debarking per section with an axe or drawknife, dropping bark for alchemy or tanning.
   - Riving Stints: the log entity is a Stint target, with wedge props placed along it and struck in sequence for hafts or staves.
   - Sawmill intake: dragging or floating a log onto a Create or Multiblocked2 sawmill carriage clamps it so the saw runs down its length and outputs graded lumber.

Design boundary Gemini proposed: gate the log entity behind "stripped of branches". An un-limbed tree felled at the base falls normally and pops ordinary logs at once (the builder's floor). A limbed tree, or a branchy tree limbed first, becomes the persistent `FelledLogEntity` carrying its length, taper and Qualia.

Three edge cases Gemini said to decide early:

1. Snagging versus realism: check terrain collision mainly at the two endpoints, ignoring leaves, foliage and grass, so long logs do not wedge between trees.
2. Persistence and clutter: never despawn a log the player has touched, and always allow chopping any log entity into plain item stacks as an escape hatch.
3. Limbing before or after felling: limbing before rewards climbing and pruning standing trees (and pruning Knacks). Limbing on the ground is more forgiving on tall trees whose top branches are 15 blocks up. Gemini suggests possibly supporting both, with tall trees dropping a tangled trunk you limb on the ground before it can be dragged.

Question Gemini put to the author: would you want limbing to happen on the standing tree, on the ground after felling, or either?

## Left unanswered

The conversation ends on Gemini's step 62. The author sent no third message.

- Step 37: which of the four directions (spatial puzzle, precision dissection, ecological or fae craft, kinesthetic Knack flow), or a combination. The author did not pick. Step 38 asks a different question about log entities and does not say it is a choice among the four.
- Step 37: the "natural hybrid" starting point (Knacks for everyday trees, Felling plus Anatomy Stints for special trees) was offered and not answered.
- Step 62: limbing on the standing tree, on the ground, or either.
- Step 62: the three edge cases (snagging versus realism, persistence and clutter, limbing before or after).
- Step 62: whether the log-entity direction should go ahead at all ("if this direction clicks").

## Ideas worth carrying forward

Only the author's own wishes, from their two messages.

- Step 0: find a direction for woodcutting that makes interesting use of the systems being built, as is planned for smithing, mining, ore excavation, exploration, combat, magic, alchemy, textile fabrication, metallurgy and farming. The author says they are not sure what that direction is.
- Step 38: a felled tree that has been stripped of branches should become an entity the player collides with, can drag around, and processes "like a log would in reality". The author asks how hard that would be, and does not yet say they want it built.
