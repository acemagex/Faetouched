---
type: Mod
title: Qualia
description: The pack's own mod that lets items, fluids and entities carry named values (qualia) declared by a pack as data; at 0.9.0: recipe ingredients that demand a grade (items and fluids, in any recipe type) with EMI marks and info pages saying what a recipe needs and keeps; how a value looks on each client (look files with tints in three modes, overlays, a glow, particles and name tags on mobs, item models by value), effect files that turn a value into attribute modifiers, mob effects and particles on entities and items, values on entities and players with breeding and spawn rules, quale files, four shapes (levels, percentage, number, labels), combine rules with a minimum share, values in one data component, reading, testing, setting and merging through Heddle, carry rules that keep values through the pack's own recipes, and coloured lines in the item tooltip and Jade.
tags: [game-mechanics, pack-own, systems-suite]
mods: { qualia: "0.9.1", heddle: "0.20.0" }
integrates: [heddle, kubejs, jade, emi]
testpack: light
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:36:50Z }
sources:
  - id: src
    resource: ../../suite/qualia/
    title: The mod's source in this repository
  - id: suite
    resource: ../../suite/README.md
    title: The suite's build, its rules and how to add a mod
files: [../../suite/qualia/, ../../tools/suite.js]
---

# What it adds

No block, item or recipe. It is the first feature mod of [the systems suite](/proposals/systems-suite-gameplan.md); what it is to do is written in [Qualia, the contract on paper](/apis/suite-qualia.md), whose section "As built in 0.2.0" says what stands.

Version 0.2.0 (B-097, 2026-12-02) is its core.[^src] A pack declares each quale in a data file (its shape, default, carriers, combine rule, name, colour and bands), checked when it loads. Four shapes come with it: levels, a percentage, a number, and a set of labels, with a lookup for a mod to add more. Item and fluid stacks carry values in one data component, where a default is never stored, so a stack at every default is a plain stack. Combine rules say how two amounts with different values become one, and all but the weighted average can ignore a side under a set share of the total. Through [Heddle](/mods/heddle.md) it registers a quantity, a condition, two outcomes, a merger and a sync channel, so another mod reads, tests, sets and blends qualia without naming Qualia. A `Qualia` object does the same for KubeJS server scripts, and `/qualia` commands for tests. The mod's own pages are in `suite/qualia/docs/`.

Version 0.3.0 (B-098, 2026-12-02) adds two things.[^src] A carry rule is a data file that makes one recipe or process keep or set qualia: it names which inputs it reads, how several become one reading, and which outputs receive the value. It runs from a KubeJS crafting callback, from a Multiblocked2 machine's script, or from Heddle's "made" notice. And the display: one formatter draws a line per quale, its name in the quale's optional colour and its value red, yellow or green by its band with a triangle beside good and bad. The item tooltip shows the lines under the item's name, and Jade shows them for a dropped item and under a block's tank bars.

Version 0.4.0 (B-101, 2026-12-02) makes entities a carrier.[^src] A quale may sit on a mob, an animal or a player, saved with it and sent to the clients that see it. What a player's death does to a value is set per quale, cleared by default. Breeding rules give a child its parents' values, each trait from one parent or the other, with mutation written as a chance; spawn rules set values when a mob first spawns, scaled by the nearest player. A new outcome sets a quale from any formula's number, and a carry rule's entry can be computed from several named inputs. Jade shows an entity's qualia, and a script can hear an entity's value change.

Version 0.5.0 (B-102, segment 8a, 2026-12-02) makes a value do something.[^src] An effect file names one quale and what it does to the entities or items carrying it: attribute modifiers whose amount follows the value through a curve or a formula over the carrier's qualia (a zombie's health and damage by its toughness, a blade's damage by its edge), mob effects that hold while the value passes a test (glowing among them; milk does not clear them unless the file says so), and particles sent to nearby players. Qualia keeps them true when a value changes, when an entity loads or spawns, and when the rules reload; a tough mob keeps its real health across a chunk reload, and a change of maximum health keeps the share of health. Its page is `suite/qualia/docs/effects.md`.

Version 0.6.0 (B-102, segment 8b, 2026-12-03) adds how a value looks, all on the client.[^src] A look file in a resource pack says, for one quale on the mobs it names, how they are drawn: a tint of the base model in one of three modes (a multiply by a colour, with a translucent wash as its fallback; or a colourised or hue-shifted copy of the mob's texture, made and cached on the client), overlay textures, a coloured outline beside the server's glowing effect, particles and a name tag. Items look by value through one item property per item quale and per label, which their models' overrides read. A client also shows an item file's formula bonus in the tooltip and skips Qualia's zero bonuses from it. KubeJS startup and client scripts get a read-only `Qualia`, and an EntityJS creature can recolour its own texture through it. Its pages are `suite/qualia/docs/look.md` (the pack makers' page, with which tint mode to choose) and `docs/api-sketch-0.6.md` (the design record).

Version 0.7.0 (B-102, 2026-12-03) replaces 0.6.0's wash with a multiplied copy of the texture, on the author's call after the play stop.[^src] Qualia picks the tint's route itself: the texture first (a copy of the mob's texture multiplied by the tint, made and cached like a `colourise`), and the colour passed to the model only where no copy is made, never both. It reaches the models that ignore their colour and Alex's Mobs' tiger, and has no film to z-fight. The tint key `by` is gone (a file with it is refused, with a hint) and `tint` is a boolean. Lost against 0.6 (section 6 of `docs/api-sketch-0.7.md`): a model that ignores its colour gets no tint whenever its texture cannot be recoloured, and under a shader pack with a PBR resource pack every mob tinted by its texture is drawn flat.

Version 0.8.0 (B-108, segment 9, 2026-12-03) puts qualia in recipes.[^src] Two new ingredient types, `qualia:quale` for items and `qualia:fluid_quale` for fluids, take the items or fluids they name and require a grade of each (the shape's own tests, plus `stored` and, on labels, `lacks`), so a recipe in any recipe type the pack uses (vanilla, KubeJS, Create, Multiblocked2) can demand "an ingot of purity 90 or more"; it still gives its ordinary result unless a carry rule keeps a value. A plain twin with the opposite test keeps two such recipes from both matching. Example stacks in a recipe viewer carry a temporary marker, never saved, so their tooltip says "Purity: 90 or more". With EMI, a mark on each recipe that demands or keeps a value lists both, and each graded item has an info page (a quale's name, its new optional `description`, its values and bands, the recipes that keep it); carry rules now reach clients for it. Scripts get `Qualia.ingredient`, `fluidIngredient` and `sizedFluid`. Its pages are `suite/qualia/docs/recipes.md` and `docs/api-sketch-0.8.md`.

Version 0.8.1 (B-108, 2026-12-03) fixes 0.8.0 after the author's play stop.[^src] EMI's mark now finds item demands in every recipe type. On a client, a recipe built on a shaped pattern cannot be put back into its saved form, so 0.8.0 had marked no shaped recipe; 0.8.1 reads the recipe's ingredients instead. The mark is placed where no slot is. `/qualia recipe index` and `/qualia recipe demands` show the index on a server, and `/qualia look recipe <id>` shows where a recipe stands on the client and in EMI. The second look in game is still to come.

Not yet: a JEI plugin (left for publishing), a tint by value for items, a look on GeckoLib mobs beyond glow, particles and names (a compatibility mod, the author's call), and gas values, which wait for Effluvia.

**0.8.2 and 0.9.0 (the review round's fixes, installed 2026-12-04).** 0.8.2 fixed what the round found without changing a signature: a format number on the two saved entity forms, "stored" meaning other than the default, recipe demands checked against the ingredient's carrier, an effect that came back after a potion, EMI info pages for rules written with `"*"`, a slot or a tag, and the client's views dropped on leaving a world. 0.9.0 is the signature changes: the merger rounds once and keeps a holder's exact figure, so a fed tank reaches the true mean (no holder exists yet); an item's tooltip shows a formula's bonus only when every rule type in it can answer on a client; a shape lists and sums up its own values; `breed` and `spawned` take a finished context; the network version is 5, so a 0.8 client cannot join. Needs Heddle 0.6.0. [The contract](/apis/suite-qualia.md), "As built in 0.8.2 and 0.9.0".

# Role in the pack

One of the pack's own mods, built from `suite/` in this repository, not downloaded.[^suite] It defines no quale, block or item itself: those belong to a pack.

# Dependencies

[Heddle](/mods/heddle.md), required, and through it NeoForge and Minecraft. With Heddle it loads on a dedicated server with nothing else installed (0.3.0, the building session's run of 2026-12-02).[^suite] KubeJS and Jade are optional: every class that names one sits in a package only that mod loads, which the build's check enforces. It compiles against the KubeJS, Rhino and Jade jars installed in this pack, as Heddle does for KubeJS: a limit to lift before publishing. Since 0.6.0 its client code sits in one package reached only through a client-only entry class, with three small client mixins (MixinExtras wraps, every injector optional), which the build's check keeps out of common code; on a dedicated server the mixin plugin applies nothing. Since 0.8.0 EMI is an optional, client-side dependency the same way: its plugin sits under `compat/emi/client/`, found by EMI's own scan, and is never loaded without EMI.

# Config

`config/qualia-client.toml` (since 0.6.0), on each player's machine: a switch per look mechanism (`look`, `tint` (`true` or `false` since 0.7.0; a 0.6 string is corrected to `true` at the first load), `recolour`, `glow`, `particles`, `overlays`, `names`), `particle_distance`, `mixins = false`, the hard switch read before the mixins apply, and since 0.8.0 `recipe_viewer` (the EMI marks and info pages, read at EMI's reload). A saved edit applies within a second, except `mixins` (the next start).[^src]

# Integration points

- [Heddle](/mods/heddle.md): it may refer only to Heddle's `api` package, which `node tools/suite.js check` enforces on the built jar.[^suite] Its rule types, merger and sync channels are registered there.
- KubeJS: the `Qualia` object in server scripts; a script declares a quale by writing its data file through KubeJS's data generation.[^src]
- Jade: a plugin that shows a tank's qualia under its bar; a dropped item needs none.[^src]
- Multiblocked2 and crafting recipes: a pack's script hands a run's inputs and outputs to `Qualia.carry`; Qualia names neither mod.[^src]
- Recipe types (0.8.0): its two ingredient types are read by vanilla's, KubeJS's, Create's and Multiblocked2's recipes through NeoForge's custom ingredients; Qualia names none of those mods. The test world's H12 checks each on a headless server: all its rows pass on 0.8.0 and on 0.8.1, which adds four rows reading the index on network copies of the recipes, as a client gets them. The author's play stop on 0.8.0 (2026-12-03) found the mark's faults that 0.8.1 fixes, and its test machine (a KubeJS fixture) is now worked by right-clicks; the second look waits.[^src]
- EMI (0.8.0): a recipe decorator and info pages, under `compat/emi/client/`; EMI's `show-recipe-decorators` setting must be on for the marks (this pack ships it on).[^src]
- Its public Java surface is the package `dev.acemagex.qualia.api`.[^src]

# Test pack

`light`: it adds no content of its own.

**In the jar since B-161 (merged and installed 2026-12-12):** Qualia's jar carries its JSON Schemas at `META-INF/qualia/schemas/` (the same paths as `schemas/` in its source) and its script typings at `META-INF/qualia/typings/qualia.d.ts`, byte for byte the files in `suite/qualia/`, which stay the source; `node tools/suite.js check` fails a jar whose copy is missing, differs or has no source.

# Open questions

- **The tin's qualities in the author's game (2026-12-13, Qualia 0.9.0 with Stint 0.4.0):** "All the qualia is right on t1 and t2 tin." Richness and Recall on both tiers, and Cut on tier 2, read as intended.
- The licence is a placeholder ("All Rights Reserved") until the author chooses one.
- 0.6.0's first build crashed the author's first launch with it (2026-12-03, 11:30): `config/qualia-client.toml` failed to load, because `tint` was defined with `List.of`, whose `contains(null)` throws when `ModConfigSpec.correct` builds the defaults for a missing file, and every client config after it was skipped (Photon then crashed reading its own). Fixed on `task/B-102` (`e10b7506` and its review fix): a null-safe list, `refresh()` and every client listener guarded so a failure never breaks the mod state, and `ClientConfigTest`, which loads the spec as FML does (the headless server never registers a client config, so nothing had). The fixed build (220 plain Java tests) launched in the author's game the same day and ran the play stop (next point). 0.6.1 (221 tests) carries the play stop's smaller fixes (an overt H11 tint, one fact per line in `/qualia look status`, a note on half-saved config files); installed on 2026-12-03 and passing a full headless server run, not launched in the game before 0.7.0 replaced it. 0.7.0 (219 tests) installed on 2026-12-03, loading on a bare dedicated server; not yet launched in the game.
- The author ran the play stop H11 on 0.6.0 on 2026-12-03 ([Qualia's contract](/apis/suite-qualia.md), "As built in 0.6.0"): the three tint modes, the two switches tried, the ingot's model, milk and the respawn at full health pass; `tint = "wash"` is faulty (the author saw z-fighting on cows 1 and 10, the bison's overlay and the wash interfering, and the bison and the kangaroo seeming to lose their tint); the building session's diagnosis went to the plan's session, and the author chose to replace the wash with a multiplied texture (0.7.0, above; H11's rows and steps brought to it). An item's tooltip bonus line, particles, night and shader packs are not yet reported.
- 0.4.0 loaded in the author's game on 2026-12-02 (`Qualia 0.4.0 (qualia)` in the mod list, the "loaded" line, `Heddle sync: received 2 channels, round 1`, no error naming it in `latest.log`). It is tested by 123 plain Java tests and the test world's H8 on a headless server.
- The author ran the play stop for entities on 2026-12-02 (the test world's H9): Jade's lines on the mobs, and a death and respawn. "Everything worked in game with the tests." The log shows the respawn line as expected: vigour 60 kept, coat cleared.
- 0.1.0 loaded in the author's game with the full pack (launch of 2026-12-01). 0.3.0 loaded there on 2026-12-02 (`Qualia 0.3.0 (qualia)` in the mod list, the "loaded" line, `Heddle sync: received 2 channels, round 1` on joining, no error naming it in `latest.log`). It is tested by 104 plain Java tests and the test world's H3 and H4 on a headless server, and loads on a bare dedicated server.
- The author judged the look of the lines at the play stop on 2026-12-02, in the test world's H5: "Looks great" (the tooltip under Tooltip Overhaul, Jade on dropped items and on a tank).
- Module H has not been run whole in the author's game, so H3's row for the client side of the sync has not itself been run with a client. The log line above and the names and band colours the client drew in H5, which come only from synced definitions, show the definitions arrived.
- Test files to take out before a release are listed in [Qualia's contract](/apis/suite-qualia.md), "As built in 0.2.0" and "As built in 0.3.0". The test machine and its recipes register only when the git-ignored `minecraft/local/suite-test.json` exists.
- Left by the last review, cosmetic: the pages do not say that a quale's `name` written with its own colour keeps it when `colour` is left out, and no test covers that.

[^src]: `suite/qualia/` in this repository.
[^suite]: `suite/README.md` and `tools/suite.js`.
