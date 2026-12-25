# Making spell visuals: what exists and which way to go (2026-12-24)

The question (the author's point 17): an effect authoring system that builds spell visuals conveniently and flexibly for our setup. What can the pack already draw and edit, how do other effect editors let an artist work, and what should we build on?

**Sure** means read in source, a licence file or official documentation. **Likely** and **unsure** are marked. Nothing was run in the game for this page.

> **The choice on this page is replaced.** On 2026-12-25 the author chose way B: "Photon should be our effects backbone", with its editor extended for our use. The design is [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md), its evidence [the page of 2026-12-25](2026-12-25-photon-backbone.md). The design proposes an answer, not yet run in a game, to three things held against B here: files that are text, named colours, and the moments of a cast. The rest of this page still holds.

# What matters

1. **The way chosen on 2026-12-24: Heddle's own layered effect files, with Photon as one kind of layer.** Built in Heddle 0.26.0: [Making effects](../../suite/heddle/docs/effect-files.md). It binds us to nobody, is text in git, takes gem and wood colours, follows the moments of a cast, and is drawn by the game's own particle shader, which shader packs support.
2. **Photon is the richest editor we have, and already installed.** It can do what our layers can't: trails, beams, meshes, materials, force fields. It suits show pieces. Making it the *main* tool is the author's choice (below), since its files are binary, only Photon reads them, and it knows nothing of a cast.
3. **No installed mod gives colour from the gem, timing by the cast and a budget together.** Photon has run-time colour for a whole effect; the other two had to be ours either way.
4. **An outside library is a third way with one good candidate**, Particle Storm (Bedrock particle files, edited in Snowstorm). It would be one more mod to depend on for the same gaps.

# What the pack can draw today

| | Heddle before 0.26 | Photon 2.2.13 with LDLib2 2.2.51 | GeckoLib 4.9.6 | Cantrip |
|---|---|---|---|---|
| Draws | Up to 8 bursts of vanilla particles, or one Photon effect | Particle, trail and beam emitters, lights, fog, force fields, colliders | Animated models; a particle keyframe only [calls a handler](https://github.com/bernie-g/geckolib/wiki/Keyframe-Triggers-%28Geckolib4%29) | Heddle effects for its line and burst, and a ring, a flash and portal particles of its own; on `feat/cantrip-behaviours` (not merged) a `look` names a Heddle effect per moment |
| Edited | Text file, F3+T | In the game, `/photon_editor`, single player only | Blockbench | Text file |
| Seen after | A resource reload | Its editor shows it live; a running effect in the world is not swapped | A reload | `/reload` |
| Licence | Ours, MIT | Unclear, see below | MIT | Ours, MIT |

## Photon in detail (sure: source read, unless marked)

- **Editor:** curves, gradients, materials, prefabs and a timeline with live preview ([documentation](https://low-drag-mc.github.io/LowDragMC-Doc/en/photon2/editor-and-projects.html)). Projects are exported as `.fx`: compressed NBT, so git shows no differences between two versions.
- **Reload:** an export clears its cache. A file changed from outside needs `/photon_client clear_client_fx_cache` or F3+T.
- **From code:** an effect can be placed, moved, scaled, coloured as a whole, let go gently or killed. There are no named inputs, so "bigger as the charge grows" has to be done in Java.
- **Cost:** simulated on the client tick; its own threads and GPU instancing are off by default; 2,000 particles an emitter unless the file says more; no cap over all effects; its editor shows a count and CPU time, the world nothing.
- **Shaders:** its own bridge for Iris draws into the pack's picture, or over it afterwards, or not at all, by setting. An [open issue](https://github.com/Low-Drag-MC/Photon/issues/73) reports a red screen with several shader packs.
- **Licence:** the jar's metadata says GPL-3.0; the repository's licence file and README say CC BY-NC-SA 4.0; Modrinth links a [third file, on the 1.20.1 branch](https://raw.githubusercontent.com/Low-Drag-MC/Photon/refs/heads/1.20.1/LICENSE), which is GPL-3.0 (corrected 2026-12-25; it was given here as the CC licence). By the stricter reading, effects we make are ours and a non-commercial pack may include it; its code can't go into ours. LDLib2 is LGPL-3.0.
- **Upkeep:** very active, one main author. [2.2.14](https://modrinth.com/mod/photon-editor) (2026-12-20) needs a newer LDLib2 and KilaGraph than installed.

# How other editors let an artist work

| Idea | Who does it | In ours |
|---|---|---|
| An effect is named layers, each with its own start and length | [Unity's particle systems](https://docs.unity.com/en-us/engine/6000.0/manual/visual-effects/particle-systems/particle-system-modules), [Niagara](https://dev.epicgames.com/documentation/en-us/unreal-engine/overview-of-niagara-effects-for-unreal-engine) | Yes |
| Every number may be constant, a range or a curve | [Unity](https://docs.unity.com/en-us/engine/6000.0/manual/visual-effects/particle-systems/varying-particle-system-properties-over-time), [Godot](https://docs.godotengine.org/en/stable/tutorials/3d/particles/process_material_properties.html) | Where it matters most: size, opacity and rate curve; life, speed and spin range |
| Game values fed in: power, colour | [Effekseer's four inputs](https://effekseer.github.io/Help_Tool/en/ToolReference/dynamicParameter.html) | Colour and size; charge only as time |
| Grey pictures tinted, a bright main shape and dimmer rest, one main colour | [Riot artists on spells](https://80.lv/articles/constructing-vfx-worthy-of-league-of-legends), [tips](https://www.vfxapprentice.com/blog/10-league-of-legends-vfx-design-tips) | Colours by role: `gem`, `wood`, either moved towards another |
| Cast, projectile and hit built apart; the hit within about a tenth of a second; glow goes first, sparks last | The same article | Moments, and each layer's own life |
| Edits sent to the running game | [Effekseer over the network](https://effekseer.github.io/Help_Tool/en/ToolReference/network.html) | Yes: the folder is watched |
| The cost shown while editing, and a cap in the game | [Unity's VFX Graph panel](https://docs.unity3d.com/Packages/com.unity.visualeffectgraph@17.0/manual/performance-debug-panel.html), [Niagara's effect types](https://dev.epicgames.com/documentation/en-us/unreal-engine/performance-budgeting-using-effect-types-in-niagara-for-unreal-engine) | Yes: a line above the hotbar; a cap, thinned by distance |
| One effect starts another when a particle dies | [Godot's sub-emitters](https://docs.godotengine.org/en/stable/tutorials/3d/particles/subemitters.html) | No |

# Shader packs

- With a pack on, Iris puts the pack's own shader in place of the game's particle shader, so what is drawn through it works (sure). A mod's own shader drawn in the world has its [colour and depth writes switched off](https://github.com/IrisShaders/Iris/blob/1.21.1/common/src/main/java/net/irisshaders/iris/mixin/MixinShaderInstance.java) unless the player allows unknown shaders (sure). Iris's maintainers say that mod and pack shaders [can't be combined](https://github.com/IrisShaders/Iris/issues/2157).
- So our layers use no shader of their own. Whether a given pack keeps additive glow as we ask for it is **unsure**, and has to be seen.

# The three ways

| | **A. Our layers, Photon as one kind (chosen)** | B. Photon as the main tool | C. An outside library |
|---|---|---|---|
| Editing | Text, live in the world; a form page can be drawn from the schema | The best editor, in the game | Snowstorm in a browser, for Particle Storm |
| Colour from gem and wood | Per layer, at any point of its life | One colour over the whole effect | By variables; ours to feed in |
| Timing by the cast | Built in | A file per moment, joined by our code | The same |
| Budget | Counted, capped, shown (sprites; not vanilla or Photon layers) | Its editor only | Particle Storm: the game's own limit |
| Can't do | Trails as ribbons, beams, meshes, own shaders (use a Photon layer) | Differences in git; named inputs | Its own gaps |
| If the other mod stops | Photon layers fall silent, the rest stays | Every effect is lost | Every effect is lost |

**Outside libraries for C:**

- **[Particle Storm](https://github.com/westernat/ParticleStorm) 1.7.2** (2026-12-18, LGPL-3.0): plays [Bedrock particle files](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/particlesreference/particlesintroduction) in the game's own particle engine; [Snowstorm](https://github.com/JannisX11/snowstorm) is the editor. The best one to try.
- **[Veil](https://modrinth.com/mod/veil) 4.6.1** (LGPL-3.0): [Quasar particles](https://github.com/FoundryMC/Veil/wiki/Quasar) with an editor in the game, but a whole rendering framework, with open Iris and VR issues.
- **[AAA Particles](https://github.com/ChloePrime/AAAParticles) 2.2.3** (MIT): Effekseer's excellent editor, through native binaries.
- **[Lodestone](https://modrinth.com/mod/lodestonelib) 1.8.2** (LGPL-3.0): effects are written in Java, so not for an artist. **[Cascade](https://github.com/ChocoBooyy/cascade) 1.0.0** (MIT): upkeep on 1.21.1 doubtful.
- **[Iron's Spellbooks](https://github.com/iron431/irons-spells-n-spellbooks)** draws its spells in hand-written Java and reserves all rights: nothing to reuse.

# For the author to choose (answered on 2026-12-25: B)

**How far do we lean on Photon?**

- **A. Our layers for all spells, Photon for a few show pieces (recommended).** Every spell keeps gem colour, budget and live editing.
- **B. Photon for every spell.** The richest editor and look; binds each spell's visuals to Photon, gives up colour by layer, and first needs a word from its author on the licence.
- **C. No Photon in spells.** Simplest to keep; no ribbons, beams or meshes until we make them.

# What could come next, in order

| | Gain | Risk | Effort |
|---|---|---|---|
| 1. An effect page in the visualizer, writing to `kubejs/assets`, on the shared editor pieces of pull request 215 (built the same night: pull request 236) | High: sliders and colour fields in place of text, shown in the game as it saves | Low: the schemas and the live reading are there | Small to medium |
| 2. Cantrip names a whole effect by one ID, plays `charge`, and passes the wood's colour (agreed with its session for Cantrip 0.12.0; not built) | High: a spell needs one line | Low: agreed names; a gem's colour already goes through | Small |
| 3. A ribbon trail as a kind of layer | Medium: bolts read better at speed | Medium: how shader packs light it | Medium |
| 4. The charge's strength as an input for size and rate | Medium | Low | Small |
| 5. A trial of Particle Storm in the test pack | Low while A holds | Low | Small |

# Not checked

- Photon in the game: how it looks, its real cost, whether a new colour reaches particles already there, its CurseForge licence field.
- Any shader pack's treatment of glowing sprites; Sodium 0.8's own particle changes; both eyes in Vivecraft.
- Two documentation pages that answered 404 (a VFX Graph page and a Bedrock one), and Riot's original style guide.
