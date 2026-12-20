# Easy NPC wiki and Easy Model Entities (2026-11-20)

Read for "how best to build our custom NPCs, with Blockbench". Sources: the Easy NPC wiki (git clone of
`MarkusBordihn/BOs-Easy-NPC.wiki`, commit cc0b4003, 2026-11-18, all 38 pages listed, the model, skin,
type, preset, dialog, action, trading, permission, translation, pose, scaling, equipment and config pages
read in full), the Easy Model Entities wiki (clone of `MarkusBordihn/BOs-Easy-Model-Entities.wiki`,
commit 445bb999, 2026-10-16: Home, Supported Blockbench Features, Entity Guide, Blockbench Plugin,
Profile Reference, parts of the User Guide), the installed jar `easy_npc-neoforge-1.21.1-7.18.0.jar`
(`node tools/jar.js`), and Modrinth's API for Easy Model Entities. The wiki describes the current code,
which may run ahead of 7.18.0: anything marked (jar) was checked against the installed jar.

## Easy NPC 7.18.0: what's there

- Entity types (registry dump): 75 `easy_npc:` types, among them `fairy`, `humanoid`, `humanoid_slim`,
  `villager`, `wandering_trader`, `orc`, `orc_warrior`, `doppler`, plus `*_raw` variants. No Easy Model NPC
  type: the jar registers it only when Easy Model Entities is loaded (`EasyModelEntitiesEntityType`, jar).
- Optional dependency (jar, `neoforge.mods.toml`): `easy_model_entities`, versionRange `[2.6.0,3.0.0)`,
  side BOTH, ordering AFTER. Compat classes in `compat/easymodelentities/` and a renderer in
  `client/renderer/entity/easymodelentities/` (jar).
- Render types: DEFAULT, CUSTOM, CUSTOM_ENTITY (Doppler: another entity's model, allowed by
  `render_entity_type_support.cfg`), COBBLEMON_ENTITY, EASY_MODEL_ENTITY. Custom model *layers* are a Java
  API only (`CustomModelConfig`, `ModelLayerLocation`): no data-driven path except Easy Model Entities.
- Skins: default variants, player name, URL (5 MB cap, `URL_RESOURCE` feature), custom PNGs in
  `config/easy_npc/skin/<type>/` (every client needs the same files). Not used by Doppler, Cobblemon or
  Easy Model NPCs.
- Screens per type: Easy Model NPCs get the custom pose editor (and the default/basic/advanced pose screens
  if they have humanoid arms and legs), scaling, objectives; no skin screen. Dialogs, trading, actions,
  equipment and attributes work on every type.

## Presets (the shipping format)

- Formats `.npc.nbt` and `.npc.snbt` (text). Sources: `default` (mod), `data` (data packs), `custom`
  (`config/easy_npc/preset`), `world`, `local` (client only, not importable by the server).
- `data` presets (jar, `DataPresetDataFiles`): listed from the server resource manager under the paths
  `easy_npc/preset` and `preset`, so `data/<namespace>/easy_npc/preset/...npc.snbt`. No index file needed
  (the mod's own `default_preset/` has a generated `default_preset.index`, jar). Re-listed at most every
  5 s (cache, jar).
- Default presets in the jar sit in `default_preset/<type>/<name>.npc.snbt`, e.g.
  `fairy/one_wish_companion.npc.snbt` (jar). That one shows the SNBT shape: `PresetMetadata{name, author,
  category, description, entityTypeId, variantType, version, created, modified}` and `data{ActionData,
  Attributes, CustomName, DialogData{DialogDataSet[{Label, Name, Priority, Texts, Buttons[{Label, Name,
  Actions[{Type, Cmd}], Conditions[{Type, SubType, Value}]}]}]}, DisplayAttribute, EntityAttribute,
  HandItems, Invulnerable, ObjectiveData, SkinData, VariantType, PresetUUID, EasyNPCVersion:3, id}` (jar).
- Commands: `/easy_npc preset import|import_new|import_with_owner <source> <preset> [position] [uuid]`,
  batch `import_new <source> matching <pattern>` (limit 10, confirm over 5, 30 s cooldown for players),
  `/easy_npc preset export local|custom|world <NPC> [name]`, `/easy_npc preset_browser`.
- `import` keeps the stored UUID and position (restores the same NPC); `import_new`, `import_with_owner`,
  the preset item and the spawner blocks give a new UUID.
- Export strips runtime state (motion, hurt timers, timestamps, stored action authority), keeps UUID,
  position and rotation. Import is sanitized by `security.cfg`: owner, trading, objectives, movement,
  blocked actions and command levels can be stripped or clamped for the importing player.
- Command authority: server-side import without a player gets `ADMINS`; a normal player `ALL`; a creative
  non-admin `MODERATORS`. Effective level = min(action level, NPC level).

## Dialogs, actions, trading

- Dialog types Basic, Yes/No, Advanced. Placeholders `@npc`, `@initiator`, `@score(objective)`; color
  tags such as `<gold><bold>..</bold></gold>`. Labels `default`/`start`/`welcome` default to high priority,
  `main`/`help`/`question` to normal, `bye`/`idle`/`thanks` to low; priorities
  Critical 100, High 10, Normal 5, Low 1, Fallback 0, Manual Only -1 (opened only by action or command).
  Dialog conditions pick which dialog shows; button conditions lock (or hide, `buttonConditionMode`) buttons.
- Actions: Command (as NPC by default; "Execute as player" needs `executeAsUserCommandAllowList.<LEVEL>` in
  `security.cfg`), Close Dialog, Interact Block, Open Trading, Open Default Dialog, Open Dialog, Open Dialog
  (Conditional), Scoreboard (`increase:coins:5`), Message (chat, system message or speech bubble, up to six
  random texts, translation keys allowed). Events: interaction, hurt, death, kill, trade, dialog open/close,
  button click, four distance rings.
- Conditions: scoreboard, execution limit (per minute ... lifetime, per player), item in inventory or hand
  (with quantity), advancement, XP level, player/NPC/entity health %, player tag, relationship (owner,
  faction), team, game mode, time of day, weather, fallback. AND only; OR by splitting actions.
- Trading modes None, Basic (12 offers, shared limits), Advanced (25 offers, per-offer limits and actions),
  Custom (merchant NBT). Timed resets. One trader at a time per NPC.
- Translations: keys `text.<namespace>.<key>` in an `assets/<namespace>/lang/<locale>.json`, typed into
  the name, dialog and button fields.
- Reskinnable GUI: `assets/easy_npc/textures/gui/dialog/scene_small|medium|large.png`,
  `gui/navigation_button.png`, `gui/close_button.png`, `gui/speech_bubble.png` (body 0,0-32,32 with an
  8 px border, tail 32,0-48,8), `assets/easy_npc_config_ui/textures/gui/config_screen/background*.png`.
- Config files in `config/easy_npc/`: `security.cfg`, `spawner_type.cfg`, `dialog_options.cfg`,
  `render_entity_type_support.cfg`, `remote_texture.cfg`, `npc_base.cfg`, `dialog_client.cfg` (client).
  Read at startup only.

## Easy Model Entities (not installed)

- Modrinth `easy-model-entities` (id ngLoLP1P), MIT, client and server required. NeoForge 1.21.1 releases
  up to 2.6.0 (2026-10-16), no declared dependencies. 2.6.0 is the lowest version Easy NPC 7.18.0 accepts.
- Renders Blockbench `.bbmodel` files directly (its own renderer, not GeckoLib), formats "Easy Model
  Entity" (shipped by its Blockbench plugin) or "Modded Entity"; block and item formats unsupported.
- Blockbench plugin "Easy Model Entities Exporter": in Blockbench's plugin list, or loaded from
  `https://raw.githubusercontent.com/MarkusBordihn/BOs-Easy-Model-Entities-Blockbench-Plugin/refs/heads/master/plugins/easy_model_entities/easy_model_entities.js`
  (unreviewed master). File > Export > Export Easy Model Entity; complete (data + resource pack zips),
  update-only, or "Model only". Validates before writing; stores its settings in the `.bbmodel`.
- Files: `data/<ns>/easy_model_entities/profiles/entity/<id>.json` (server profile),
  `assets/<ns>/easy_model_entities/render_profiles/entity/<id>.json`,
  `assets/<ns>/easy_model_entities/models/<id>.bbmodel`, `assets/<ns>/textures/entity/<id>.png`. Profile ID
  `<ns>:entity/<id>`; render profile ID always mirrors it. `version` on both sides must match, else the
  placeholder model shows.
- Required bones by body type: biped (`head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg`),
  winged humanoid (`body`, `head`, `left_arm`, `right_arm`, `left_wing`, `right_wing`), quadruped, winged,
  arthropod, aquatic/amphibious/cuboid/floating (`body`), static (none). Case-insensitive; `root` optional.
  Hand bones `left_hand`, `right_hand`, `left_item`, `right_item` place held items. Tails by name pattern.
- Easy NPC side: pose editor matches bones `head`, `body`, `left_arm`, `right_arm`, `left_leg`,
  `right_leg`, four quadruped legs, `left_wing`, `right_wing`, `tail`, `tail_fin`. Body types animate as:
  HUMANOID humanoid, QUADRUPED/AMPHIBIOUS/AQUATIC quadruped, WINGED bird, WINGED_HUMANOID pixie,
  ARTHROPOD spider, STATIC/CUBOID/FLOATING slime. Only entity profiles (not block entity) are offered.
  Profiles load server-side; clients need the mod and the resource pack.
- Animation clips by name: `idle`, `walk`, `swim`, `fly`, `attack`, `hurt`, `death`, `sit`, `shoulder`;
  numbered variants `idle_2`; others only by command or API. Rotation and position channels only (scale
  keys ignored), linear and step interpolation (others treated as linear), no Molang (a clip with an
  expression is dropped), no effect keyframes, no state machines. Missing clips get procedural fallbacks.
- Limits (hard / soft): file 2 / 1 MiB, texture 2048 / 128 px, bones 128 / 96, cubes 512 / 384, nesting
  32 / 24, clips 64 / 32. One texture per cube; Modded Entity format uses only the first texture; visibility
  (eye icon) ignored, use the export checkbox; blend modes (cutout, translucent, emissive) not read from
  the model but set by command or API; emissive is always double-sided.
- Names: lowercase `a-z 0-9 _ - .` (and `/` in paths); Minecraft drops invalid file names with only an
  "Invalid path in pack" warning.
- Diagnostics: `/easy_model_entities validate_profiles`, `/easy_model_entities debug_profile <id>`.

## Open after this read

- Whether the `texture blend`, `display opacity` and `display light` commands (written for
  `entity <UUID>`) also work on an Easy Model NPC, or only on EME's own host entities.
- Whether EME reads `.bbmodel` files from KubeJS's `kubejs/assets` pack (it uses the resource manager,
  so probably; untested).
- The exact preset name the import command expects for a `data` preset (tab completion will show it).
- Whether winged-humanoid movement matters for an NPC: EME's flying movement is WIP, but an Easy Model NPC
  moves by Easy NPC's objectives, so probably not.
