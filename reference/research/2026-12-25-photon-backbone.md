# Photon as the effects backbone: the evidence (2026-12-25)

The author's choice of 2026-12-25: "More on photon. Photon should be our effects backbone", with its editor extended for our use. This page holds what was read, and what the proofs showed; the design that follows from it is [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md).

**Sure** means read in source. **Seen** means that code of ours did it in a small client with the installed jars, on 2026-12-25 (section 5). **Likely** and **unsure** are marked. Source read: Photon tag `v2.2.13` (1f92f04) and LDLib2 tag `v2.2.51` (668dca9). The classes in the installed jars are the same lists as in those tags.

# 1. What can be added without touching Photon's jar

LDLib2 scans every loaded mod for its registration annotation, so a class of ours that carries it is in the registry with no other step (sure, read).

| What | How | Mixin |
|---|---|---|
| A new kind of object in the hierarchy and its Add menu, with its own settings, saved with the project | A static `FXObjectType` in the registry `photon:fx_object`; its fields marked `@Configurable` | No, seen |
| A new kind of value, such as a colour that means "the gem's" | A `NumberFunction` in `photon:number_function` | No, seen |
| That value offered in the dropdown of Photon's own fields | Each field's annotation names the kinds it offers, but the row is built by whichever `ldlib2:configurator_accessor` comes first by priority. One of ours, ahead of Photon's, hands Photon's own row a longer list | No, seen |
| Materials, emitter shapes, mesh sources, timeline tracks, animated properties | The registries `photon:material`, `photon:shape`, `photon:model_source`, `photon:timeline_track`, `photon:animated_property` | No, read only |
| Panels, menus, keys, our own project type, a creature in the preview | A subclass of `FXEditor` under a window of its own | No, seen |
| Our file format | `ProjectType.saveProjectToFile` and `loadProjectFromFile` can be overridden | No, seen |
| Saving into the pack's folders | `AssetMounts.mount(namespace, folder, name)`, or the Java property `ldlib2.assets.<namespace>` | No, seen |
| A panel inside **Photon's own** window (`/photon_editor`) | Its constructor and `initMenus` would have to be changed | Yes |
| An input that the shader graph reads by name | Not looked into | Unsure |

Two calls the player needs are there (sure, read): `FXRuntime.setRate` speeds or slows the objects and the timeline together, which fits a wind-up to its cast time (above 1 it costs extra steps, and may step over a very short clip); and a light's range can be set while it plays, by its runtime value.

What cannot be done, or not well (sure):

- What is set on an effect at run time before it starts is lost without a word: `FXRuntime.emit` puts every object back to what its file says. A cap on particles, a light's range and the like are set right after it (seen: a cap of 20 set before gave 2,000 sprites, set after gave 20).
- An emission rate counts by the tick, not by the second as in Heddle's layers.
- An object cut out of its project without its parent plays, but LDLib2 logs "Parent transform ... not found" each time, and the parent's place and turn are gone. With Photon's own `empty` object in the parent's stead the warning ends (seen), and the place and turn should stay (not tried: the proof's moments have none).
- A project holding a kind that isn't registered loses it without a word when it is opened and saved. Whoever edits our files needs our editor mod.
- The few plain colours inside a material (`HDRColor`) are no value fields, so nothing of ours can stand there. The colour of a sprite, trail, beam or light can.
- Timeline tracks build their value rows by themselves, past the accessor, so a colour curve on the timeline does not offer our colour.
- A material slot's own blend mode is passed over in silence unless its `renderStateSource` is `CUSTOM`: by default the slot follows its material. This matters for effects made in code or by a script.
- A timeline can't be split by target alone. A control track's clips each name their own object, sound, post effect and signal tracks name none, and sections and markers belong to the whole timeline, which has one clock.
- An FX placed inside another is saved as its name and changes only; Photon reads the named `.fx` itself, so a kind of ours in it is never replaced and reads as 0 on a client without the editor.
- Trails and beams clamp their colour at full brightness, so a glow above it is lost; sprites and lights keep it. Scaling an object leaves a light's range and a beam's width as they are.
- `FX.deserializeNBT` doesn't bring an older file up to date; Photon's own readers do that first (`FXHelper.applyVersionFixes`).
- None of this is promised to stay. These are public classes, not a documented add-on interface, and any update may move them.

# 2. The licence, exactly

Three places say different things:

| Where | Says |
|---|---|
| The jar's metadata, from `mod_license` in the source's `gradle.properties` | GPL-3.0 |
| [`LICENSE` on the branch `1.21`](https://github.com/Low-Drag-MC/Photon/blob/1.21/LICENSE), which the installed version is built from | CC BY-NC-SA 4.0 with clauses of its own. It took GPL's place on 2025-07-20 and gained clauses on 2026-07-19 |
| Modrinth's "custom licence" link | [`LICENSE` on the branch `1.20.1`](https://github.com/Low-Drag-MC/Photon/blob/1.20.1/LICENSE): GPL-3.0 |

What each reading allows (a reading of the texts, not legal advice):

| | If GPL-3.0 | If CC BY-NC-SA 4.0 with its clauses |
|---|---|---|
| Photon in our free, public pack | Yes, with its source pointed to | Yes: packs are named, as long as they are given out non-commercially |
| Effects made in its editor | Ours | Ours: named as not covered |
| A mod of ours that calls it (Heddle today) | Allowed; a strict reading wants the whole to be under GPL terms when given out together. MIT code may be combined so | Allowed under any licence: a clause says that other mods and add-ons "are not required to adopt this license" |
| A mod of ours that extends its classes (the editor) | As above, with less room to argue: such a mod is best under GPL-3.0 or a licence that fits it | The same clause, unless Photon's own code or assets are reused |
| Mixins into it | As the row above | **Not named.** They reuse no code of Photon's, so the clause likely covers them |
| A fork | GPL-3.0, source open | CC BY-NC-SA 4.0, with credit and never sold. A port to a Minecraft version other than 1.21.x needs written consent first |

Uncertain: which text governs the jar as shipped; whether advertising money or donations around a pack count as commercial. LDLib2 is LGPL-3.0 and KilaGraph, inside Photon's jar, is MIT: neither is in the way.

**So the design holds under both readings:** nothing of Photon's is copied, nothing is forked, no mixin is needed, and the part that extends its classes is a jar of its own whose licence can be set by itself.

Draft of a question to Photon's author. **Not sent: the author said "Don't ask for now" (2026-12-25), so the stricter reading, GPL-3.0, is built under:**

> Hello! We make a free Minecraft 1.21.1 modpack and use Photon 2 for its spell effects. The jar's metadata says GPL-3.0, the `LICENSE` on the `1.21` branch says CC BY-NC-SA 4.0 with extra clauses, and Modrinth links the GPL text of the `1.20.1` branch. Which one applies to the 1.21.1 jars? And is an open-source add-on fine that registers its own FX objects and subclasses `FXEditor`, with none of your code or assets copied? Thank you for Photon.

# 3. The maintainer

One person wrote 438 commits; the next contributor has 6 (GitHub, 2026-12-25). Releases come often: 2.2.13 on 2026-12-15, 2.2.14 on 2026-12-20. That is good for repairs, and it means that an editor of ours that extends Photon's classes is checked again at every update.

2.2.14 matters to us: it mends precision far from the world's origin, ribbon sampling and constant vertex colours. It needs LDLib2 2.2.52 and KilaGraph 21.1.0.20. LDLib2 is also a required mod for Multiblocked2 and Cantrip, so that update is tested with the machines, not only with effects.

# 4. Shader packs: what others report

| Issue | State | Says |
|---|---|---|
| [73](https://github.com/Low-Drag-MC/Photon/issues/73) | Open since 2026-12-14 | A red screen while an effect shows, with the shader pack that is also named Photon (v1.4), and with Eclipse, Derivative and BSL. No cause named yet. **Complementary, our pack's, is not among them** |
| [36](https://github.com/Low-Drag-MC/Photon/issues/36) | Open since 2025-10-27 | With Complementary, a player is sometimes seen through fog while an effect shows |
| [45](https://github.com/Low-Drag-MC/Photon/issues/45) | Open | Fire is drawn wrong while an effect shows with shaders |
| [47](https://github.com/Low-Drag-MC/Photon/issues/47) | Open | Effects lie beneath clouds, and in Fabulous graphics beneath water |

Photon picks by itself how to hand its picture to a shader pack. `/photon_iris status` says what it picked, and `iris_composite_mode` in its config overrides it: into the pack's picture, over the finished one (no bloom or fog from the pack), or not at all.

# 5. What the proofs show

[`prototypes/photon-effects/`](../../prototypes/photon-effects/README.md), one hidden, muted client with Photon, LDLib2, Heddle, Sodium and Iris, run twice on 2026-12-25 (3.4 minutes each). In the first run 26 of 27 checks held; the one that failed was the cap set too early (section 1), and its clouds held four times the sprites meant, as rates count by the tick. In the second, mended run **all 30 held**.

| Scene | Seen |
|---|---|
| Our elements in Photon's own editor | The Spell moment stands in the hierarchy with its two settings. The dropdown of a colour field lists "Spell colour" under Photon's eight kinds; another kind picked there takes its place in the project, and ours picked again comes back. The editor's own Save writes both, and they read back the same |
| An editor of ours | Its panel, the preview of one moment alone, a pig to aim at, and a project saved as text into a folder outside `ldlib2/assets`. Read again it is the same, and saving again writes the same text |
| A cast from that text | All six moments draw, in a violet and in a green gem; the flight moves and its light has the gem's colour; a zone three times as wide has as many sprites of the same size, further apart; the cap of 20 holds. Nothing of ours is left in what Photon is given. The violet of the preview and of the game are alike |
| Complementary Reimagined on | The effects show in their colour, at night, with no red screen and no error in the log |

**Cost.** Milliseconds beside the same scene with nothing in it, on the maintainer's computer (RTX 3060, 1600 x 900, an empty flat world at night), each measured there and back over 80 ticks; the two agree within 0.03 a frame and 0.08 a tick. A frame is the middle one of all; a tick is the mean.

| One cloud, four emitters | A frame, no shaders | A frame, Complementary | A tick |
|---|---|---|---|
| 2,200 of Photon's sprites, drawn as it does by default | +0.32 | +0.29 | +0.25 |
| The same with its "GPU instance" switch | +0.26 | +0.29 | +0.25 |
| 2,000 of Heddle's, by its file | +0.07 | +0.31 | +0.1 |
| 8,000 of Photon's (first run) | +0.84 | +0.53 | not measured |
| The same with the switch (first run) | +0.55 | +0.50 | not measured |

So 3.6 times the sprites cost 2.6 times as much, and 1.8 times with shaders: by these two points a part of 0.1 to 0.2 ms is there however few there are, likely Photon's own glow pass, which is on by default, with a shader pack too (`enable_bloom`, `enable_bloom_with_iris_shader`). It also makes the two clouds unlike: Photon's is the brighter one, so this weighs two ways to draw a cloud and not one sprite against another. Whether the halo under Complementary is the pack's or Photon's was not looked into.

The text file of a spell with six emitters and a light is 127 KB in 5,861 lines, since Photon saves every setting of an emitter (about 800 lines). With Minecraft's usual four spaces for each step inwards it is 311 KB, so our file type uses one.

# 6. Who requires Photon, and what a server needs

Read in Heddle 0.27.0 and Cantrip 0.15.0, after the author made Photon a required part of the spell system:

- **Heddle** names Photon in one class, `compat/photon/client/PhotonEffects`, which it loads by name only where Photon is. Beside Cantrip only Stint calls its effects. Of the 28 effect and layer files in the repository one names a Photon effect, a test file of Heddle's, and it has particles to fall back on.
- **Cantrip** names no class of Photon's: a search of its jar finds none. So the dependency is one entry in its `neoforge.mods.toml`, and one allowance in `tools/suite.js` beside LDLib2's (rule 2 refuses an outside mod that isn't listed there; its planted fault uses Photon as the example, and needs another).
- **A dedicated server.** Photon's metadata asks for Minecraft and NeoForge on the client side only, which reads as a client mod. But it registers five messages to the client that aren't optional (`PhotonNetworking`), and NeoForge 21.1.265 refuses a client whose required messages the server lacks (`NetworkComponentNegotiator`, read 2026-12-08 for `tools/headless-test.json`). It registers two kinds of command argument as well. So the side is `BOTH`. On a server it asks for LDLib2, which Cantrip needs there already, and brings KilaGraph in its jar; its mixins are all for the client.
- **Test servers.** `tools/suite.js` and `tools/suite-server.js` give a small server each outside mod that `requiresOutside` lists: from the pack's `mods` folder here, and on GitHub from Modrinth by `photon_modrinth_coord` in `suite/gradle.properties`, which is there because Heddle compiles against it. Run on 2026-12-25 with `node tools/suite-rows.js cantrip --with photon` (Photon 2.2.13, LDLib2 2.2.51, Cantrip 0.15.0, Heddle 0.27.0): up after 13 s, no crash report, no client class asked for, a clean stop; all 134 of Cantrip's rows passed, and the one after a restart. No client joined it.
- **Licence.** A line that asks for another mod copies nothing. MIT may be combined with GPL-3.0 code, so Cantrip can stay MIT under either reading of section 2. Under CC BY-NC-SA a pack with Photon must be given out non-commercially, and so in effect one with Cantrip; a port to a Minecraft version other than 1.21.x needs Photon there first.
- **An error while an effect plays.** Photon's objects are particles of the game's own engine, whose tick turns any error into a crash report (read, not seen). Heddle can catch what goes wrong as a file is read and as an effect starts, not later.

# 7. Not checked

- Trails, beams, meshes, force fields, post effects and the timeline as part of a cast: the proof's scenes hold only particles and one light.
- What the design has and this proof does not: turning an effect, a line between two points, a wind-up's length, the plain mark and the refusals. Heddle's player has them, and its own scene tries them ([README](../../prototypes/photon-effects/README.md)). The proof drops objects under no moment and keeps the last of two alike without a word.
- Photon beside Immersive Portals, Distant Horizons and Vivecraft; more than one player; other shader packs than Complementary Reimagined r5.6.1.
- The whole pack: the proof's client holds only Photon, LDLib2, Heddle, Sodium and Iris, and an empty world.
- What a light, a trail or a beam costs, and many small emitters in place of four large ones. Photon's config grants the shadows of its lights up to 2 ms (`voxel_budget_ms`).
- Effects by day. The editor under a real hand: the test sent its presses straight to buttons, the dropdown and its rows. An object dragged onto a moment, a file picked in the Open window, copy and paste of our two elements, and the editor in a window of its own were only read in the code.
- Whether a post effect made in Photon's editor keeps all its settings when saved. As the editor opens, LDLib2 warns that the values of `PassSize` and `PassSource` in Photon's post-effect graph "will not persist" (seen with 2.2.13 and 2.2.14).
- With Photon 2.2.14: the costs of section 5 again, trails with its new sampling between ticks, and a spell file saved by 2.2.13 in its editor.

# 8. Photon 2.2.14 and LDLib2 2.2.52 (2026-12-25)

Read by comparing each jar's classes with the version before, and in Photon's source of 2.2.14 (commit 09fef42):

- **Nothing that we name is gone.** Photon lost one class and two methods, inside its trails and its particle emitter, and LDLib2 nothing. The form of a saved effect stays 10.
- **Each effect has an origin of its own** 4,096 blocks or more from the world's, in steps of 4,096, and is worked out around it. `updatePos` still takes a place as floats, 1/32 of a block apart at 300,000 blocks. Only `setWorldPosition` is exact, so Heddle 0.28.1 calls that one.
- **An object from another mod holds its whole effect at the world's origin,** as before, unless its class overrides `shiftFxSpace`. The spell editor's Spell moment must, or its preview and Photon's own commands are less exact far out. Heddle hands Photon none of ours.

**Seen** in the small client (NeoForge 21.1.268, Heddle 0.28.1; 103 checks, all held): the editor, the cast and the player as before; a flight 300,000 blocks out, off by nothing where a float would be off by 0.014; the gas vent of Multiblocked2 21.1.3 read from its file, turned by Create's shaft and drawn, its own screen, and its editor. With Photon's KilaGraph 21.1.0.20 beside Multiblocked2's 21.1.0.16 the game loads the newer. On GitHub, Cantrip's and Heddle's server rows passed with the same jars.

# 9. The editor as a mod of its own (Gobo 0.1.0, Heddle 0.29.0; 2026-12-26)

**Seen** in the small client (NeoForge 21.1.268, Photon 2.2.14, LDLib2 2.2.52; 133 checks, all held): the whole way from `/gobo new` to a changed file in the next cast, tabs, undo, the questions before a file is replaced, and the two kinds of file that it refuses to open. The player's scene held with it, up to the flight 300,000 blocks out.

- **LDLib2 ticks only what is in view.** In the run before, our panel was a tab behind the hierarchy, and stood still: six checks failed on it. It lies under the hierarchy since.
- **The editor of 2.2.14 opens and saves a spell file whole:** what it saves reads back the same, and saving again writes the same text.
- **A refusal costs nothing:** a name with no file, a file from a newer Photon and one with something unknown in it each gave the plain mark and a line in the chat, and the game went on.
