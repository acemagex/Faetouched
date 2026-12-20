---
type: Playbook
title: Custom NPCs
description: How to build the pack's NPCs on Easy NPC: picking a body (built-in type, custom skin, or a Blockbench model through Easy Model Entities), the Blockbench rules for NPC models, and writing each NPC as a text preset in KubeJS's data folder, checked by tools/npc-check.js, instead of building it in game.
tags: [npc, story, art, models, blockbench, easy-npc]
mods: { easy_npc: "7.22.2", easy_npc_config_ui: "7.22.2", easynpc_ftbq_compat: "1.0.2", easy_model_entities: "2.7.0" }
status: draft
files: [../../tools/npc-check.js, ../../minecraft/kubejs/data/faetouched/easy_npc/preset/humanoid/example_greeter.npc.snbt, ../../minecraft/kubejs/assets/faetouched/lang/en_us.json]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
sources:
  - id: wiki
    resource: https://github.com/MarkusBordihn/BOs-Easy-NPC/wiki
    title: Easy NPC wiki, cloned at commit cc0b4003 (2026-11-18), read 2026-11-20
  - id: eme
    resource: https://github.com/MarkusBordihn/BOs-Easy-Model-Entities/wiki
    title: Easy Model Entities wiki, cloned at commit 445bb999 (2026-10-16), read 2026-11-20
  - id: jar
    resource: ../../minecraft/mods/easy_npc-neoforge-1.21.1-7.21.0.jar
    title: Installed Easy NPC Core jar (mods.toml, compat classes, preset loader, default presets), read 2026-11-20
  - id: emejar
    resource: ../../minecraft/mods/easy_model_entities-neoforge-1.21.1-2.6.0.jar
    title: Installed Easy Model Entities jar (AbstractBbModelParser, the render backend, example models), read with tools/jar.js 2026-11-21
  - id: notes
    resource: ../../reference/research/2026-11-20-easy-npc-wiki.md
    title: Research notes from both wikis and the jar, 2026-11-20
  - id: modrinth
    resource: https://modrinth.com/mod/easy-model-entities
    title: Modrinth API, project easy-model-entities and its NeoForge 1.21.1 versions, read 2026-11-20
---

# Which body an NPC gets

Easy NPC is installed with its Config UI and the FTB Quests compat ([Easy NPC: Core](/technical/mods/core-and-tooling/easy_npc.md)). Every NPC is an Easy NPC entity whatever it looks like: dialogs, trading, actions, equipment and attributes work on every type.[^wiki] Only the look changes:

| The NPC should look like | Use | Needs | Art the author makes |
|---|---|---|---|
| A person, an orc, a villager, a fairy | A built-in type with a **custom skin** | Nothing new | One skin PNG per NPC |
| An existing mob | The **Doppler** type (borrows another entity's model) | Nothing new | None |
| Its own shape (winged noble, fae creature, the Merchant as something odd) | The **Easy Model NPC** type, a Blockbench model | [Easy Model Entities](/archive/mods-legacy/easy_model_entities.md) (installed 2026-11-20) | The model's texture |

The built-in types include `easy_npc:fairy`, `humanoid`, `humanoid_slim`, `villager`, `wandering_trader`, `orc` and `orc_warrior`;[^notes] start there and reach for a Blockbench model only when no skin can carry the character. A Blockbench NPC costs a model, a texture and animations.

**Easy Model Entities 2.6.0 is installed** (the author's call, 2026-11-20, replacing the earlier "skins only for now"), and **works in game** (the author, 2026-11-21: the demo models spawn, and an Easy Model NPC, `easy_npc:easy_model_entities_npc` from its spawn egg in the creative tab, takes one as its body). Besides Easy NPC itself, none of its author's other projects builds on it (other mods can't be searched for); its companion is the Blockbench exporter plugin below. Easy NPC's Epic Fight addon has no 1.21.1 build.[^modrinth]

# Custom skins (no new mod)

- Skins are PNGs in `minecraft/config/easy_npc/skin/<type>/`, picked in the skin screen after "Reload Custom Textures". Every player needs the same files, so they ship with the pack.[^wiki]
- `minecraft/config/easy_npc/` is already in git, the skin folder's templates included, so a new skin is committed like any other file.
- The skin screen doesn't exist for Doppler and Easy Model NPCs; their look comes from the model.[^wiki]
- Avoid URL and player-name skins for pack NPCs: they depend on outside services and can change or vanish.[^wiki]

# Blockbench NPCs (through Easy Model Entities)

Easy NPC renders Blockbench models only through Easy Model Entities (EME); its custom model layers are otherwise a Java API.[^wiki] Easy NPC 7.18.0 accepts EME `[2.6.0,3.0.0)`,[^jar] and the pack has 2.6.0 (2026-10-16, MIT, needed on client and server, no dependencies).[^modrinth] With EME loaded, Easy NPC adds an Easy Model NPC type whose model screen lists EME's entity profiles.[^wiki][^jar]

This is a different pipeline from the [Blockbench playbook](/playbooks/blockbench.md)'s GeckoLib models for machines: EME reads the `.bbmodel` file itself, not GeckoLib geo JSON.[^eme]

## Setting up the project

- Install the **Easy Model Entities Exporter** plugin from Blockbench's plugin list (the reviewed release; a URL build of `master` exists but is unreviewed).[^eme]
- New project: File > New > **Easy Model Entity** (Modded Entity also works but uses only the first texture). Not GeckoLib, block or item formats.[^eme]
- Save the project as `art/blockbench/npcs/<npc>.bbmodel`, like every other editable model.

## Bones

EME and Easy NPC find parts by group name; EME ignores case,[^eme] Easy NPC's wiki doesn't say, so write the names in lowercase. Missing a required bone blocks the export.[^eme]

| Body | Preset | Required bones |
|---|---|---|
| Person | `humanoid_still` | `head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg` |
| Winged person (fae nobles) | `winged_humanoid_still` (WIP) | `body`, `head`, `left_arm`, `right_arm`, `left_wing`, `right_wing` |
| Four-legged | `quadruped_still` | `body`, `head`, `front_left_leg`, `front_right_leg`, `back_left_leg`, `back_right_leg` |
| A thing with no limbs (a wisp, a lantern spirit) | `floating_still` (WIP) or `static` | `body`, or none |

- EME lists the winged-humanoid and floating presets as work in progress; the export dialog offers them only after File > Preferences > Settings > "Show experimental presets (Easy Model Entities)" is turned on.[^eme]
- Easy NPC's pose editor can only move bones with these names (plus `tail`, `tail_fin`), so name a wing `left_wing`, never `wing_l`. Models with humanoid arms and legs also get the standing, sitting and other pose screens.[^wiki]
- `left_hand`, `right_hand` (or `left_item`, `right_item`) mark where held items are drawn.[^eme]
- **Sides:** with the face toward -Z, the character's left is at **-X** in Blockbench. EME's `AbstractBbModelParser` turns a pivot into (-x, 24-y, z), the same X flip as Blockbench's Bedrock codec, and EME's own examples disagree with each other on this. The Smith was first built with left at +X because the brief said so, and a reviewer caught it from the parser (2026-11-21).[^sides]
- Every cube goes in a named group; extra groups are fine and just don't animate on their own.[^eme]
- The body type sets Easy NPC's animation set: a winged humanoid animates like a pixie, a quadruped like a quadruped.[^wiki]
- Use the `_still` presets: an Easy Model NPC moves by Easy NPC's objectives, not EME's wander AI (inference). EME's flying movement is unfinished, which shouldn't matter here for the same reason (inference).[^eme]

## Animations

- Clips play by name: `idle`, `walk`, `swim`, `fly`, `attack`, `hurt`, `death`, `sit`. `idle_2`, `idle_3` are variants picked in turn. Any missing clip gets a procedural one.[^eme]
- Only rotation and position keyframes, with linear or step interpolation. Scale keyframes are ignored, smooth or bezier easing is read as linear, and a clip with a Molang expression is dropped entirely.[^eme]
- Other clip names (a bow, a wave) play by EME command or code.[^eme] Easy NPC's own `PLAY_ANIMATION` action (with `STOP_ANIMATION` and `RESTART_ANIMATION`) takes a clip name, and Easy NPC lists an EME profile's clips (read from the Core jar, 2026-11-25);[^actions] whether a custom clip plays that way on an Easy Model NPC is untested in game.

## Textures and limits

- Keep textures at 128 x 128 or less (larger warns, 2048 is the hard limit), one texture per cube.[^eme]
- Hidden elements (the eye icon) still render: turn off their export checkbox instead.[^eme]
- Glow and translucency are not read from the model: EME sets `emissive` and `translucent` per texture slot by command.[^eme] See-through fae need no EME command: the Easy Model NPC renderer passes Easy NPC's own opacity attribute to EME (`withOpacity`), and a `SET_OPACITY` action exists (read from the Core jar, 2026-11-25; untested in game).[^actions] Whether EME's emissive setting reaches an Easy Model NPC is untested, which matters for glowing fae.
- Hard limits: 2 MiB file, 128 bones, 512 cubes, 64 clips.[^eme]

## Exporting into the pack

- File > Export > Export Easy Model Entity, namespace `faetouched`, a lowercase profile ID, type Entity, export "Complete".[^eme] The plugin checks the model before writing anything and remembers its settings in the `.bbmodel`.[^eme]
- Unzip the two packs into KubeJS's folders instead of installing them as packs, so nothing has to be switched on in Options (untested, see the last point; EME's own guide says to install and enable the resource pack):[^eme]
  - `minecraft/kubejs/data/faetouched/easy_model_entities/profiles/entity/<id>.json`
  - `minecraft/kubejs/assets/faetouched/easy_model_entities/render_profiles/entity/<id>.json`
  - `minecraft/kubejs/assets/faetouched/easy_model_entities/models/<id>.bbmodel`
  - `minecraft/kubejs/assets/faetouched/textures/entity/<id>.png`
- Both profiles carry the same `version`; a mismatch shows the placeholder model. After any change that touches both sides, export "Complete" again.[^eme]
- Check with `/easy_model_entities validate_profiles` after `/reload`.[^eme] File names with capitals or spaces are dropped by Minecraft with only an "Invalid path in pack" line in the log.[^eme]
- Whether EME reads models from `kubejs/assets` is untested; it loads through the resource manager, which includes KubeJS's pack (inference).

# Writing NPCs as text (the default)

The author doesn't build NPCs in Easy NPC's editor (the author's call, 2026-11-21): Claude writes each NPC as a preset file from the author's description, and the author places it with one command. The editor stays for what is easier by eye (a pose, a position); exporting afterwards overwrites the file, and git shows what changed.

1. **The author describes the NPC** in plain words: who, which body (a skin variant, a custom skin, Doppler or an Easy Model Entities profile), what it says, what its buttons do, what it trades.
2. **Claude writes** `minecraft/kubejs/data/faetouched/easy_npc/preset/<type>/<name>.npc.snbt`, starting from the closest of Easy NPC's 67 bundled presets (read them with `node tools/jar.js list|read` on the Core jar: 25 under `data/easy_npc/default_preset/`, 42 under `data/easy_npc/api/preset/`):[^jar]
   - `one_wish_companion` (a once-per-player reward), `welcome_coin_trader` (daily coin), `griselda_grindstone` (per-offer trade actions), `threshold_warden` (gated buttons), `skywatch_scout` (time and weather).[^wiki]
   - The NPC's name, its dialog texts and its button names are keys `text.faetouched.npc.<name>.<part>`, filled in `minecraft/kubejs/assets/faetouched/lang/en_us.json`; `CustomName` is a JSON component, `'{"translate":"text.faetouched.npc.<name>.name"}'`. A dialog's own `Name` stays plain text: Easy NPC doesn't translate it (only dialog texts and button names go through `TextUtils.isTranslationKey`), and players never see it.[^translate]
   - Every dialog gets an explicit `Label` (the bundled presets often leave it out, and Easy NPC derives one from the name); buttons open dialogs by those labels.
   - `PresetMetadata.access:"RESTRICTED"` keeps a story NPC out of the players' preset browser while commands can still use it (`PUBLIC`, the default, lists it; `INTERNAL` also blocks commands run by a player, while the console, command blocks and scripts still pass).[^access]
   - `PresetUUID` is optional (45 of the 67 bundled presets have none); give fixed NPCs a fresh one, and replace or delete the one in a copied bundled preset (the checker only compares the pack's own presets).
   - Strings in SNBT take only `\\` and the quote character as escapes; `npc-check` rejects anything else, such as `\n`, which wouldn't load.
3. **Check it**: `node tools/npc-check.js` parses every preset and checks the entity type and items against the dumps, dialog links, labels, `PresetUUID`s and the pack's translation keys; `--selftest` proves each rule fires on a broken copy, `--ids` prints the import IDs.
4. **The author places it** in game, after `/reload` for a new or changed preset and a game restart for new or changed texts (the lang file is a client asset; F3+T would reload it, but it hangs this pack with a world open): `/easy_npc preset import_new data faetouched:easy_npc/preset/<type>/<name>.npc.snbt ~ ~ ~`. The preset argument is the file's full resource location, extension included.[^import]
5. **To change it**, Claude edits the file and the author runs `/reload` (restarts the game if texts changed), removes the old NPC and places it again.

The example is `humanoid/example_greeter.npc.snbt`: translated texts, a named dialog, a once-per-player button that tags the player, a close button.

What a text preset can't easily hold: a hand-made pose or a custom skin picked by eye. Do those in the editor, then export (below) and let git show the change.

# Behaviour reference

These hold whether the NPC is written as text or built in the editor (the wand or the Config UI).[^wiki]

**Dialogs**
- Label the opening dialog `default`; give follow-up dialogs priority Manual Only (-1) so they open only from buttons.[^wiki]
- Use translation keys for the NPC's name, dialog texts and button names (not dialog names): `text.faetouched.npc.<name>.<part>`, filled in `minecraft/kubejs/assets/faetouched/lang/en_us.json`.[^wiki] The text then lives in git, reviewable apart from the preset.
- `@initiator`, `@npc` and `@score(<objective>)` work in text; colour tags like `<gold>` too.[^wiki]
- Button conditions lock a button the player can't use yet (item counts, scores, advancements, tags, execution limits).[^wiki]

**Actions and the rest of the pack**
- Run commands as the NPC with `@initiator` as the target. "Execute as player" needs each command allowlisted in `security.cfg`, so avoid it.[^wiki]
- Hand state to KubeJS and quests through scoreboards and player tags: a Scoreboard action (`increase:<objective>:1`) or a `/tag @initiator add <tag>` command, read by KubeJS or by conditions. Execution limits cover "once per player" and "once a day" without a scoreboard.[^wiki]
- Easy NPC 7.18.0 has an action system: triggers (`ON_SPAWN`, intervals, distances, time, weather and state changes, among others), actions (`MOVE_TO_AND_WAIT`, `PLAY_ANIMATION`, `SET_POSE`, `NPC_STATE`, `COMMAND` and more) with conditions, run in order by a `PendingActionChain` (read from the Core jar, 2026-11-24; untried in game).[^actions]
- `/easy_npc navigation set home <npc> <position>` sets an NPC's home point (with `navigation set pos` and `navigation reset`), so a seat script can give each NPC its own (read from the Core jar, 2026-11-24).[^actions]
- FTB Quests links go through the [compat mod](/archive/mods-legacy/easynpc_ftbq_compat.md).
- Dialog conditions can't use OR: split the logic over several actions.[^wiki]

**Trading**: Basic (up to 12 offers, shared limits) or Advanced (up to 25, each with its own limits and an action after the trade). One player trades with an NPC at a time.[^wiki]

# Turning an editor-built NPC into a preset

A preset is the whole NPC as one text file (SNBT): dialogs, trades, actions, skin or model, equipment.[^jar] For an NPC built or adjusted in the editor:

1. Export it: `/easy_npc preset export custom <NPC> <name>` writes to `minecraft/config/easy_npc/preset/`.[^wiki]
2. Move the `.npc.snbt` to `minecraft/kubejs/data/faetouched/easy_npc/preset/<type>/<name>.npc.snbt`. Easy NPC lists `data` presets from every data pack's `easy_npc/preset` folder, no index file needed.[^jar]
3. Add a `PresetMetadata` block (name, category, description, author, version) so the preset browser shows a name instead of a file name.[^wiki]
4. Run `node tools/npc-check.js` (add `Label`s where the export has none, and swap texts for translation keys).
5. Spawn it with `/easy_npc preset import_new data <preset> <position>` from a command, a KubeJS script or a spawner block. `import_new` gives a fresh UUID; `import` restores the stored UUID and position, which suits one fixed NPC in a built structure.[^wiki]

Notes:
- Presets imported by server code without a player get command level `ADMINS`; imports by a player are clamped to that player's level.[^wiki]
- Export removes runtime state but keeps the UUID, position and rotation.[^wiki]
- A preset is full of item and entity IDs, so the ID guard checks it like any pack file.
- Change an NPC by importing its preset, editing in game and exporting again, then diff the SNBT before committing.

# Config and art

- Config lives in `minecraft/config/easy_npc/` (`security.cfg`, `dialog_options.cfg`, `npc_base.cfg` and others), read only at startup.[^wiki] The folder is already in git, so a changed setting shows up in `git status`.
- `dialog_options.cfg` sets defaults: `buttonConditionMode=LOCK` or `HIDE`, ESC close, close button, avatar. Turning off both ways to close forces an answer; always leave one closing button.[^wiki]
- The author can reskin the dialog screen with files at these paths under `minecraft/kubejs/assets/`:[^wiki]
  - `easy_npc/textures/gui/dialog/scene_small.png`, `scene_medium.png`, `scene_large.png`
  - `easy_npc/textures/gui/navigation_button.png`, `close_button.png`
  - `easy_npc/textures/gui/speech_bubble.png` (body 0,0-32,32 stretched with an 8 px border, tail 32,0-48,8, keep it light: the text is dark)
- Avatar scale and offset are per-dialog options: fix a cut-off avatar there, not in the model.[^wiki]

# Open questions

- Does Easy Model Entities load `.bbmodel` files from `kubejs/assets`?
- Does EME's `texture blend` (emissive, translucent) work on an Easy Model NPC, or only on EME's own entities? Opacity needs no EME command: Easy NPC's own opacity attribute and `SET_OPACITY` action reach Easy Model NPCs per the Core jar,[^actions] untested in game.
- Does a custom EME clip (a bow, a wave) play on an Easy Model NPC through Easy NPC's `PLAY_ANIMATION` action, which takes a clip name per the Core jar?[^actions] Still to test in game.
- What is a `RELATIVE` move target (`MoveTargetType`) relative to: the NPC's position, its home, or something else?
- Whether Easy NPC shows translated texts in every place the wiki names: the author's in-game test of `example_greeter` (2026-11-21) placed it with the command in "Writing NPCs as text": a Steve-skinned NPC holding a lantern, its dialogs working, the once-per-player token button locking after use; which of its texts showed translated wasn't recorded.
- How a preset names an Easy Model Entities body (export one Easy Model NPC from the editor to see the field).
- The wiki follows the current code; features it marks as recent may postdate 7.18.0. Check in game before relying on one.

[^wiki]: Easy NPC wiki at commit cc0b4003: Types, Skins, CustomModels, ModIntegration, Preset, Default Presets, Dialogs, Actions, Trading, Translations, Permissions, Configuration Files, Pose pages. Summary in the research notes.
[^sides]: `node tools/jar.js class` on the EME 2.6.0 jar: `AbstractBbModelParser.groupOffset` builds a root group's offset as (-origin[0], 24 - origin[1], origin[2]), and `convertCube` negates X the same way, so vanilla's left arm at model +X is Blockbench -X; the examples `little_explorer` (left at -X) and `skybound_wanderer` (left at +X) disagree (two reviews, 2026-11-21 and 2026-11-22).
[^eme]: Easy Model Entities wiki at commit 445bb999: Blockbench Plugin, Supported Blockbench Features, Profile Reference, Entity Guide, User Guide.
[^jar]: `node tools/jar.js` on `easy_npc-neoforge-1.21.1-7.18.0.jar`: the `easy_model_entities` optional dependency `[2.6.0,3.0.0)` in `META-INF/neoforge.mods.toml`; `EasyModelEntitiesEntityType` and the `compat/easymodelentities` classes; `DataPresetDataFiles` listing `easy_npc/preset` and `preset`; `default_preset/fairy/one_wish_companion.npc.snbt` for the SNBT shape.
[^access]: `node tools/jar.js class` on the Core jar's `data/preset/PresetAccess`: `PUBLIC`, `RESTRICTED`, `INTERNAL`; `isListedForPlayers` is true only for `PUBLIC`, `isUsableByCommand` for all but `INTERNAL`, and an unknown value falls back to `PUBLIC`. `PresetMetadata` reads it from the key `access`. `PresetHandler.isAccessAllowed` allows any preset when the command has no player (console, command blocks, scripts) and otherwise asks `isUsableByCommand` (reviewer, 2026-11-21).
[^import]: `node tools/jar.js class` on `server/commands/PresetImportCommand`: the `preset` argument is a `ResourceLocationArgument`; `io/DataPresetDataFiles` lists `easy_npc/preset` from any namespace (the `easy_npc`-only filter applies to the second folder, `preset/`) through the server's resource manager, so a file's ID is `<namespace>:easy_npc/preset/<path>`; `PresetSecurity.isAllowedDataPresetPath` allows paths starting `easy_npc/preset/` (reviewer, with `javap -v`, 2026-11-21).
[^translate]: The Core jar's `DialogTextData` and `DialogButtonEntry` call `TextUtils.isTranslationKey`; `DialogDataEntry` (the dialog's name) doesn't, and `DialogScreen` never shows it; the bundled `humanoid/translator.npc.snbt` uses plain dialog names with keyed texts and buttons (reviewer, 2026-11-21).
[^actions]: `node tools/jar.js class` and `grep` on the Core jar (2026-11-24 and 25, read again 2026-11-25): `data/action/ActionDataType` lists the actions (`COMMAND`, `NPC_STATE`, `SET_POSE`, `PLAY_ANIMATION`, `STOP_ANIMATION`, `RESTART_ANIMATION`, `MOVE_TO`, `MOVE_TO_AND_WAIT`, `SET_OPACITY` and others) and `ActionEventType` the triggers (`ON_SPAWN`, `ON_INTERVAL_*`, `ON_DISTANCE_*`, `ON_TIME_CHANGE`, `ON_WEATHER_CHANGE`, `ON_STATE_CHANGE` and others); `ModelAnimationActionData` holds the clip name, and `compat/easymodelentities/EasyModelEntitiesLoader` lists a profile's clips through `EasyModelEntitiesManager$AnimationProvider`; `client/renderer/entity/easymodelentities/AbstractEasyModelNPCRenderer` calls `withOpacity`; `server/commands/NavigationCommand` has `navigation set home|pos <npc_target> <position>` and `navigation reset`; `MoveTargetType` has `RELATIVE`. The Core jar holds no "emissive" string at all.
[^notes]: [Research notes](../../reference/research/2026-11-20-easy-npc-wiki.md), with the entity types from `reference/dumps/entity_type.txt`.
[^modrinth]: Modrinth `/v2/project/easy-model-entities` and its `/version` filtered to NeoForge 1.21.1: versions 1.7.0 to 2.6.0, 2.6.0 published 2026-10-16, no dependencies; Markus Bordihn's projects (2026-11-20): only the Easy NPC projects (Core, Config UI, the bundle) list EME, and Easy NPC - Epic Fight lists no 1.21.1 version.
