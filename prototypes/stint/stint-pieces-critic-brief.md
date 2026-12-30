# Stint as a kit of pieces: a second opinion on what the kit needs

## What this is

The author of Faetouched asked for your view before the plan for a mod called Stint is reworked. Below are the author's message, word for word, and the answer Claude (the session that holds the plan) gave. The author's request to you, in their words:

> can you pass my message, your response and all the context, to a Gemini Neon xhigh session, and see what it agrees or disagrees with, what it thinks will matter to implement, and what gameplay systems and structural decisions we might not have accounted for as well as we could have?

So there are three things to answer, and they are the whole job:

1. **What you agree and disagree with,** in the author's five pieces and in Claude's list of what is missing and what is not Stint's. Say where Claude is wrong, has lumped two things into one, or has put something on the wrong side of a line.
2. **What will matter to implement:** which pieces are cheap, which are hard, which carry the most risk in Minecraft 1.21.1 on NeoForge with shader packs in use, and which decisions get expensive if made late.
3. **What has not been accounted for as well as it could be:** gameplay systems and structural decisions neither the author nor Claude named. Think as a designer of the three example stints below, and of stints nobody has named yet, and as someone who has to build them.

Your reply has fixed sections. Use them like this: **Verdict** (does the "kit of pieces" framing hold, in a few lines), **Strengths** (what is right, the author's list and Claude's), **Problems** (disagreements, and what will be hard or risky to implement), **Alternatives** (other ways to cut the kit, other structures, pieces to add, merge or drop), **Questions for the author** (the choices only they can make, each with why it matters now), **Summary**.

You are judging design and structure, where no test can say who is right. Where you state a fact about Minecraft, NeoForge, Iris, Create or Dynamic Trees internals, say whether you read it in this repository (name the file) or are relying on memory; an unverified fact is welcome if marked as one. The direction is yours: if you think the kit should be cut along different lines, or that the examples are the wrong tests, say so plainly.

## The context, in short

Faetouched is a Minecraft 1.21.1 NeoForge modpack. Its author is building a "systems suite" of the pack's own mods:

- **Heddle** (the library, version 0.8.0, built): rules read from data (conditions, quantities, outcomes), timed input (a beat judged on the client, kept by the server), a cue drawn on a block face (`BeatCue`), an arbiter of what a player is doing, per-player data, sync, a HUD row, the unused right-click, acting on the world as a player. Every suite mod requires Heddle and no other suite mod.
- **Qualia** (0.9.0, built): items, fluids and entities carry named values ("qualia", such as an ore's Richness and Cut) declared as data.
- **Knack** (0.2.3, built and played): abilities on tools. Three exist on a pickaxe: a speed that builds while mining, a burst, and striking on a beat.
- **Stint** (not built; phase 2b is its plan): what this brief is about.
- Later: **Hand and Hearth** (stations where time passes unattended), **Effluvia** (the pack's gases), and a compatibility mod for Dynamic Trees.

Files to read, in this order of use to you:

- `knowledge/archive/apis/suite-stint-legacy.md`: Stint's contract as merged today. Its head now carries the author's refinement; the rest was written before it and treats a stint as an ordered list of steps, props as "later", and the first vein stint as one beat step. Read "The contract", "What Heddle gains first", "Phase 2b in segments" and "The author's choices".
- `knowledge/apis/suite-first-vein-stint.md`: the first stint written as data.
- `knowledge/proposals/systems-suite-gameplan.md`: the whole plan; "Stints", "Stints are resumable", "The lines between the mods".
- `knowledge/apis/suite-heddle.md` and `suite/heddle/docs/` (client.md, timed-input.md, activities.md, actions.md): what Heddle can already do.
- `knowledge/apis/suite-knack.md` and `knowledge/mods/knack.md`: the model of a contract that was built, and what went wrong in play.
- `knowledge/design/vision.md` and what `knowledge/design/index.md` points to.
- `knowledge/ideas.md`: the line beginning "Fae gardening as a stint".

Facts from the last few days that bear on this:

- **The test server has no client.** Anything only a real client runs is untested until the author plays. Knack shipped with every activation silently dropped for that reason, found at the first play session. Drawing, picking and input are all client work.
- **Shader packs are in use** (Iris; the author plays with Complementary Reimagined). Iris holds every entity and block entity back to one flush just before the translucent terrain, with shaders on or off. Heddle's cue has two draw paths because of it, and one shader setting can make a cue vanish under water.
- **The author makes all final art and every sound.** Agents make placeholders only. Models come from Blockbench.
- **The author plays in first person,** often over a remote link.
- **Installed:** Create 6.0.10, Dynamic Trees 1.7.2 and Dynamic Trees Plus, Jade, KubeJS, Multiblocked2. **No physics mod is installed.**
- **Decided by the author and not open:** a stint replaces the ordinary action on its target; progress lives on the target and not with the player; leaving resumes a stint and never lets it be redone; anyone may resume; a record never expires; one player at a time works a target; on ore a stint can always be finished with no skill for the full count ("the builder's floor"); nothing happens in a stint while nobody is there.

## The three example stints

**The ore vein.** As the contract has it: touch a vein to mark it, strike on a steady beat, the whole vein is harvested at once, the score sets the ore's Cut. As the author now pictures it: see their message below (spikes placed around the vein and driven in, strike lines with notches wrapped around the blob, a web along the faces joining the spikes, cracks, a wash of effect when a step completes).

**The fae garden** (the author's idea of 2026-12-08, held, nothing decided). Fae plants are not grown the standard way. A tool marks a flat rectangular plot as the stint's space. Right-clicking it with up to four seed types consumes them and starts a stint inspired by the gardening game Plantasia (plant, water, weed, harvest blooms for a mana-like resource, pests, a clock), with cross-breeding through Qualia, so the species the player aims for decides which plants to bring. When it ends the plot is finalised, success gives a seedling of the new species, and the area reverts to its original state. Claude's proposals so far, none answered by the author: stakes and twine as the marking tool; plants drawn as props over untouched ground so nothing needs restoring; the plants' needs as the pressure, not a countdown; generations as the steps (four seed types make two hybrids, then one target); crossing by hand, bloom to bloom; a species as a window in trait space plus a family tree; an off-target seedling on failure.

**Woodcutting** (the author's words, today): "a woodcutting system where a player has to strip the branches and leaves off of a tree, fell it properly, and then transport a rigid body log to machinery".

## The author's message, word for word

> So, let's refine my intent some: A sequence of physical actions you take on a target in the world to obtain a resource is correct. A minigame is a definition that may indeed apply to what that winds up playing like. In fact, most of the time, I would bet it could qualify as a minigame.
>
> Whether any step that sequence includes or affects qualia is secondary (although, of course, will wind up being accounted for in implementation).
>
> What I think Stint needs to accomplish is the actual functional pieces that can be defined and arranged to compose a Stint. For an ore vein, that would include things like:
>
> -Detecting a contiguous blob of blocks that are unmodified and not placed by the player
> -Designating a zone by type, either shape, or contiguous blocks, as the 'play area' for the Stint
> -Rendering interactable objects attached to a face, or more granularly, to a pixel, or to a line, such as placing spikes in spots around the vein that are later driven in and animated to spit the vein all at once
> -Rendering things like meters, lines, and overlays/textures along either a zone or a block or a face, dynamically. For example, a 'strike line' along an entire axis of a blob of ore, wrapped around the entirety, with notches that the player must interact with in order to strike the ore layer by layer, rendering cracks at the strike points. An interesting concept would be that the strike lines render as a web attaching all the spikes, where the web wraps along the faces of the ore.
> -Playing animated effects such as overlays or particles, along either a zone, block, or face, such as to wash over an ore when a step is complete for eye candy when a step is complete
>
> Does this make sense? Am I missing concepts that would be necessary to implement the farming minigame (see session "Fae plant Stint gardening design"), or a woodcutting system where a player has to strip the branches and leaves off of a tree, fell it properly, and then transport a rigid body log to machinery? I know not EVERY facet of these belongs specifically to Stint. I know a lot of it will fall to Heddle. I just want to ensure this system is as robust as reasonable for implementing Stints in the future.

## Claude's answer, word for word

> Yes, it makes sense, and it changes what the plan should be. You are describing Stint as a kit of pieces that get arranged into a stint. The plan merged today describes one finished stint (a vein struck on a beat) and treats placed objects as "later". That no longer fits, so I've recorded your words at the head of the contract as overriding it.
>
> **Your five pieces, as I understand them**
>
> 1. **Find a target:** a connected blob of natural blocks.
> 2. **Declare a play area:** a zone, by shape or by connected blocks.
> 3. **Attach things the player can interact with** to a face, a point or a line.
> 4. **Draw meters, lines and textures** along a zone, block or face, changing as play goes.
> 5. **Play effects** along a zone, block or face.
>
> **What I think is missing**
>
> Testing those five against the vein, the fae garden and woodcutting, these are the concepts each would need that aren't on your list.
>
> | # | Missing piece | Why it's needed |
> |---|---|---|
> | 1 | **Parts of a zone, and addresses on its surface** | "Layer by layer", "this branch", "this plot cell", and "a line wrapped around the blob" all need the zone's outer faces and sub-regions as things you can name |
> | 2 | **Picking and input verbs** | The game's crosshair only picks blocks and entities. A spike or notch needs its own way to be clicked, and you need a vocabulary: strike, hold, timed press, aim a direction, place an item, carry |
> | 3 | **Each object's state, and who sees it** | A half-driven spike must survive leaving and returning, and other players should see it. Late arrivals need it redrawn |
> | 4 | **Time and any-order work inside a step** | The garden runs many plants at once, each on its own clock. Branches can be stripped in any order. A strict sequence of single actions doesn't cover either |
> | 5 | **Changing the target mid-stint, and undoing it** | Stripping branches removes parts of the target as you go. The garden draws plants over ground and must revert. Both need the stint to own its changes and restore them if abandoned |
> | 6 | **Items and meters inside a stint** | Seeds are consumed at the start; the garden has its own mana-like meter; tools wear |
> | 7 | **Sound and choreography** | "Spikes drive in, then the vein splits all at once" is a timed sequence of effects with sound. Sound is feedback, and you make all sounds, so each piece needs a named slot for one |
> | 8 | **Moving actors in the zone** | Pests in the garden move. Your list covers attached objects, not ones that travel |
> | 9 | **Natural versus placed** | "Not placed by the player" needs a source of truth. The plan's answer is vein blocks of their own that players can never obtain; trees and garden ground need a different answer |
> | 10 | **How you author one** | If pieces are to be arranged, someone decides how: data files, scripts or code. You'd also want a preview command to see an overlay without playing the stint |
>
> **What is not Stint's**
>
> **The rigid-body log.** A felled tree becoming a physical object you haul to machinery is its own system: an object that carries a grade, can be moved, and that a machine accepts. Qualia can already put a grade on an entity. But no physics mod is installed, and real rigid bodies are a large, risky thing in this game. I'd treat it as separate research, with Stint only handing over "the tree is felled, in this direction, at this grade".
>
> **Insight**
>
> - Pieces 3 to 5 on your list are almost entirely drawing on the client, which is where today's bug lived. No test server can check them, and shader packs are the main risk, as the cue's draw path already showed. They need your eyes early and often.
> - The base game has two entity kinds made for this: one that only displays a model, one that is only a clickable box. The contract already planned props as that pair, which is a good fit for spikes. Lines and textures wrapped across faces are the genuinely new work.
> - The garden design already found that plants should be drawn objects over untouched ground, not real blocks. That is your piece 3 reused, which is a good sign the pieces are the right ones.
>
> **What I'd do with this**
>
> Not answer A1 to A7 yet. Have the planning session rework the contract around the pieces, split between Heddle and Stint, and prove it on paper against three designs: your richer vein (spikes, strike lines, the web), the fae garden, and woodcutting up to the felled tree. Each paper design shows what the kit can't yet express. Most of A1 to A7 will likely survive, since they are about where data lives, but the segments will change.
>
> One thing I need to know for that: is the spikes-and-strike-lines vein now the first vein stint, replacing the plain beat? I've assumed your examples were illustrations until you say.

## What would help most

- A list of pieces you would put in the kit, with a line each on what it is and whether it belongs in Heddle (shared by every suite mod), in Stint, or in neither.
- For each of the three example stints, the thing most likely to make it bad to play or impossible to build as described, and what you would do about it.
- The decisions that must be right from the start because changing them later breaks saved worlds, every stint already written, or the author's art.
- What you would build first to find out early whether the whole idea holds.

Length is yours; a full answer is wanted over a short one.
