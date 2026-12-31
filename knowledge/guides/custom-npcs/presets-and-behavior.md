---
title: NPC Presets, Behavior & Config
summary: Text-first .npc.snbt preset workflow, validation tools, dialogs, translation keys, actions, trading, Merchant/EntityJS notes, and dialog UI reskinning.
kind: guide
status: active
updated: 2026-12-31
covers:
  - tools/npc-check.js
  - minecraft/kubejs/data/faetouched/easy_npc/preset/**
relates_to:
  - knowledge/guides/custom-npcs/bodies-and-eme.md
  - knowledge/technical/mods/core-and-tooling/easy_npc.md
  - knowledge/gameplay/story/merchant-and-delivery.md
---

# NPC Presets, Behavior & Config

The author doesn't build NPCs in Easy NPC's editor (the author's call, 2026-11-21): they describe the NPC in plain words, the agent writes it as a text preset (`.npc.snbt`) in git, and the author places it with one command. The editor stays for what is easier by eye (a pose, a skin); export afterwards and diff the SNBT before committing.

## Text-First Preset Workflow

1. **Author the preset** at `minecraft/kubejs/data/faetouched/easy_npc/preset/<type>/<name>.npc.snbt`.
   - Start from `humanoid/example_greeter.npc.snbt` or Easy NPC's 67 bundled presets inside the Core jar. Because three `easy_npc*` jars exist in `minecraft/mods/`, write `easy_npc-neoforge`, which fits only the Core jar:
     ```bash
     node tools/jar.js list easy_npc-neoforge preset
     ```
   - Useful bundled templates: `one_wish_companion` (once-per-player reward), `welcome_coin_trader` (daily coin), `griselda_grindstone` (per-offer trade actions), `threshold_warden` (gated buttons), `skywatch_scout` (time/weather).
   - **Translation keys:** Use `text.faetouched.npc.<name>.<part>` in `minecraft/kubejs/assets/faetouched/lang/en_us.json` for `CustomName` (`'{"translate":"text.faetouched.npc.<name>.name"}'`), dialog texts, and button labels. Keep each dialog's internal `Name` plain text (Easy NPC never translates or displays it) and give every dialog an explicit `Label` for button targets.
   - **Access level:** Set `PresetMetadata.access:"RESTRICTED"` on story NPCs so they stay hidden from players' preset browsers while remaining spawnable by commands (`PUBLIC` lists them; `INTERNAL` restricts to console, command blocks, and scripts).
   - **UUIDs & escapes:** Assign fixed NPCs a fresh `PresetUUID` (delete or replace any UUID copied from a bundled preset). SNBT strings accept only `\\` and quote escapes — avoid `\n` or other escapes.
2. **Validate both SNBT and registry IDs:**
   - `node tools/npc-check.js` checks SNBT syntax, entity/item IDs, dialog links, labels, duplicate `PresetUUID`s, and lang keys (`--selftest` verifies every rule; `--ids` prints import resource locations).
   - `node tools/id-check.js` (also run by `node tools/verify.js`) scans `.snbt` files alongside `.js`, `.json`, and `.mcfunction`.
3. **Place in game:** Run `/reload` for preset edits (restart the game for lang edits — `F3+T` hangs this pack with a world open), then spawn with the full resource location including extension:
   ```text
   /easy_npc preset import_new data faetouched:easy_npc/preset/<type>/<name>.npc.snbt ~ ~ ~
   ```
   Use `import_new` for a fresh UUID, or `import` to restore stored UUID and coordinates for a fixed structure NPC. Server-side imports without a player execute at `ADMINS` level; player imports clamp to the player's permission level.

4. **Change a placed NPC:** a placed NPC keeps the version it was placed with. Edit the file, `/reload` (restart for texts), remove the old NPC, then place it again.

### Exporting from the In-Game Editor

1. Run `/easy_npc preset export custom <NPC> <name>` (writes to `minecraft/config/easy_npc/preset/`).
2. Move the `.npc.snbt` to `minecraft/kubejs/data/faetouched/easy_npc/preset/<type>/<name>.npc.snbt` (Easy NPC auto-discovers `easy_npc/preset/` in every datapack).
3. Add `PresetMetadata`, explicit `Label`s, and `en_us.json` translation keys, then run `node tools/npc-check.js`.

## Behavior Reference

### Dialogs

- Label the opening dialog `default`; set follow-up dialogs to priority **Manual Only (`-1`)** so they open only via buttons.
- Text supports `@initiator`, `@npc`, `@score(<objective>)`, and color tags such as `<gold>`.
- Button conditions gate visibility/usability on item counts, scores, advancements, player tags, and execution limits. Conditions have no logical `OR` — split alternative branches across separate actions.

### A Choice That Gives an Item and Moves a Quest On

One entry of a dialog's `Buttons`. The whole preset around it is in `example_greeter.npc.snbt`:

```
{
  Actions:[
    {Cmd:"/give @initiator minecraft:bread 3",Type:"COMMAND"},
    {Cmd:"accepted",Type:"OPEN_NAMED_DIALOG"}
  ],
  Conditions:[{SubType:"LIFETIME",Type:"EXECUTION_LIMIT",Value:1}],
  Label:"accept",
  Name:"text.faetouched.npc.<name>.button.accept"
}
```

- **The item:** `give` is not among the `unsafeNpcCommands` that `security.cfg` blocks.
- **The quest:** no action starts one. What counts is that a dialog opens: a quest with the task `easynpc_ftbq_compat:easy_npc_task` has it done when the dialog in its `dialogId` (the dialog's `Label`, here `accepted`) opens, if the quest can be worked on by then. Quests that depend on it open after that. An empty `npcUuid` takes any NPC, so the fresh UUID of `import_new` does no harm.
- **The other way round,** a rule on the NPC picks its first dialog by a quest's state ([reference](../../gameplay/progression/stage-mechanics-reference.md)).
- **Untested:** the quest half is read from the compat mod's code (1.0.2), and the `give` button passes `npc-check.js` only. The pack has no quests yet.

### Actions, Navigation & Pack Hooks

- Run commands as the NPC targeting `@initiator`. Avoid **Execute as player** (requires allowlisting every command in `security.cfg`).
- Pass state to KubeJS and FTB Quests via scoreboard actions (`increase:<objective>:1`) or `/tag @initiator add <tag>`. Use built-in execution limits for once-per-player or daily gates without extra scoreboards.
- Action chains (`PendingActionChain`, Easy NPC 7.22.2) support triggers (`ON_SPAWN`, intervals, distance, time, weather, state changes) and actions (`COMMAND`, `NPC_STATE`, `SET_POSE`, `PLAY_ANIMATION`, `STOP_ANIMATION`, `RESTART_ANIMATION`, `MOVE_TO`, `MOVE_TO_AND_WAIT`, `SET_OPACITY`, `OPEN_INVENTORY_ACTION`; verify untried triggers in game before relying on them).
- Set home points via `/easy_npc navigation set home <npc> <position>` (plus `navigation set pos` and `navigation reset`).
- FTB Quests integration uses `easynpc_ftbq_compat` (`1.0.2`, [Mod Catalog](../../generated/mod-catalog.md)).

### Trading, Merchant & Pack Compatibility

- **Built-in trading:** Basic (up to 12 offers, shared limits) or Advanced (up to 25 offers, per-offer limits and post-trade actions). One player can trade with an Easy NPC at a time.
- **No Villager Trades immunity:** `novillagertrades` clears vanilla villager trade lists only; Easy NPC trading is unaffected.
- **The Merchant & shared stock:** [The Merchant](../../gameplay/story/merchant-and-delivery.md) both buys player goods and sells human-world items. If multiplayer shared stock or custom pricing outgrows Easy NPC's single-player trade lock, fall back to a KubeJS/EntityJS (`1.5.3`) custom menu or NPC entity.
- **Spell protection:** Tag protected story/town NPCs in `#cantrip:spared` so AoE spells never harm them.

## Config & Dialog UI Reskinning

- Startup configs live in git under `minecraft/config/easy_npc/` (`security.cfg`, `dialog_options.cfg`, `npc_base.cfg`, `custom_skin.cfg`, etc.).
- In `dialog_options.cfg`, configure `buttonConditionMode` (`LOCK` or `HIDE`), ESC close, close button, and avatar defaults. Never disable both ESC and close button without providing a dialog exit button.
- Adjust cut-off avatars via per-dialog avatar scale and offset — not by altering the 3D model.
- Reskin the dialog UI by placing author textures under `minecraft/kubejs/assets/`:
  - `easy_npc/textures/gui/dialog/scene_small.png`, `scene_medium.png`, `scene_large.png`
  - `easy_npc/textures/gui/navigation_button.png`, `close_button.png`
  - `easy_npc/textures/gui/speech_bubble.png` (body `0,0–32,32` with 8 px border, tail `32,0–48,8`; keep light for dark text)

## Open Questions

- Exact reference frame of `MoveTargetType.RELATIVE` (NPC position vs home point).
- In-game verification of translated text rendering across every dialog field on Easy NPC 7.22.2 (the `example_greeter` test confirmed spawn, dialog flow, and once-per-player locking, not every translation slot).

## Sources

- Archived v1 snapshot: [custom-npcs.md](../../archive/v1-snapshots/playbooks/custom-npcs.md).
