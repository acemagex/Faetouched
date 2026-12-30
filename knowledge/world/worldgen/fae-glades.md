---
title: Fae Glades & Wandering Side Quests
summary: Draft design for custom fae_glade biome patches injected at priority 1100 inside explicit host biomes, with glade structures and seated side-quest NPCs.
kind: proposal
status: draft
updated: 2026-12-24
depends_on:
  - knowledge/world/worldgen/biomes-and-injectors.md
relates_to:
  - knowledge/guides/custom-npcs/index.md
  - knowledge/world/structures/tools-and-rules.md
---

# Fae Glades & Wandering Side Quests

> **Status: On hold (draft RFC).** Building custom biomes waits until the author settles the broader custom biome, structure, and NPC plan (author call, 2026-11-24). Nothing below is built.

## What the Author Asked For

A few discreet characters in the glades, not the main quest givers, each with one line of quests and a reward nobody needs to progress. It has to work with any number of characters and many glades, and chance must never make players feel locked out.

## Settled Constraints

- **Explicit host lists per custom biome:** Do not use a shared tag like `#is_forest`; each custom biome names its own explicit list of base host biomes (author call, 2026-11-24).
- **Optional rewards only:** Never required for main progression. Which kinds is question 4 below.
- **No new mod required:** Uses data-driven biomes, Lithostitched `replace_partially`, Structure Dev (YUNG's jigsaw), Easy NPC presets, FTB Quests, and KubeJS.

## Architecture Overview

### 1. Custom Biome (`faetouched:fae_glade`)
- Defined at `minecraft/kubejs/data/faetouched/worldgen/biome/fae_glade.json` with dense flower features, custom `sky_color`/`fog_color` (BCLib's fog mixins adjust distance `0.3` without overwriting biome colours), ambient particles, custom sounds (author-owned), and dedicated spawners.
- Must join `#minecraft:is_overworld` (for pack ore modifiers), `faetouched:has_structure/fae_glade`, and `reference/dumps/extra-ids.txt`.

### 2. Host-Bound Injection (`replace_partially`, Priority `1100`)
- Uses `lithostitched:replace_partially` with a dedicated cellular noise field (`faetouched:glade/dist`, `faetouched:glade/pick`) — separate from `prototypes/biome-pools/build.js` so pool shares stay untouched.
- **Base-biome rule:** Targets must be **base** biomes (vanilla, Terralith, BOP, BWG) that are NOT `replace_fully` targets; injector-only biomes (like RU placements or pools) cannot host.
- **Why `priority: 1100`:** Runs after pack `replace_partially` patches (`900`) and Regions Unexplored placements (`1000`), ensuring glades appear only where the host biome is actually visible to the player.
- **Surface depth guard:** Add `continentalness >= 0.03` and a depth `min_inclusive` near `-0.2` if glades should stay above cave zones (`cave_depth.json` bypasses `depth <= 0.15`).
- **Overlap note:** `force_placement` pools (~3.1% of land) and cave zones run before `replace_partially`, so pools can clip glades unless excluded via noise.

### 3. Glade Structure
- Built via Structure Dev (`yungsapi:yung_jigsaw`) targeting `#faetouched:has_structure/fae_glade`.
- With a ~85-block glade radius (~89 chunks), `random_spread` spacing 8 yields ~1.4 starts/glade and spacing 12 yields ~0.6; some glades will spawn without a structure, which the seat system handles gracefully.
- Explorer's Compass Enhance automatically indexes the biome and structure once a structure set exists (`hideStructuresThatCannotGenerate = true`).

### 4. Wandering Side-Quest NPCs ("Character, Not Entity" + Seats)
- **One character = one Easy NPC `.npc.snbt` preset + one short FTB Quests line (2–5 quests, per team).**
- **UUID-less dialog matching:** `EasyNPCTask` in EasyNPC x FTB Quests Compat 1.0.2 matches by `dialogId` label alone when `npcUuid` is omitted, so meeting any copy of a wandering character advances the same questline.
- **Per-entity quest rules & turn-ins:** `easynpc_ftbq_rules` selects dialog by team quest state; turn-in buttons pair `HAS_ITEM_IN_INVENTORY` with `/clear @initiator` and `/ftbquests change_progress @initiator complete <hex>`.
- **Seat placement script (KubeJS):** Checks player biome once/second; on first visit to an unfilled glade cell (tracked in `server.persistentData`), fills 2–4 seats (structure markers or open ground) prioritizing characters the player's team has not completed, using `easy_npc preset import_new data <preset> x y z`.
- **Anti-lockout guarantees:** Unfinished characters are prioritized in any glade found; Explorer's Compass and merchant maps locate glades; finished NPCs can refer/bias the next glade's seats; FTB Quests hides unmet characters with hints.

## Recommended Rollout (4 Slices)

1. **Biome & injector (S):** `fae_glade.json`, tags, noise, priority-1100 injector on 2–3 hosts (tests T1, T2, T7 + `/biome share`).
2. **First character (S):** One preset + 3-quest line placed manually (tests T3, T4, T6, T8).
3. **Seat script (M):** Roster of 3 characters with team-progress prioritization across multiple glades/teams.
4. **Glade structure (M):** Structure Dev pieces + seat markers (test T5).

## In-Game Verification Matrix (Untested)

| ID | Checks |
|---|---|
| T1 | New biome ID loads from `kubejs/data` and places via `/locate biome faetouched:fae_glade`; Dynamic Trees compatibility |
| T2 | Priority `1100` keeps glades out of `balance_*` and RU replacement patches (vs. `800`) |
| T3 | `easy_npc preset import_new` preserves `easynpc_ftbq_rules`, `Invulnerable:1b`, `PersistenceRequired:1b` |
| T4 | `change_progress` permission level (default 2 vs `PermLevel:3`) and auto-claim reward behavior |
| T5 | Structure starts, Structurify overlap handling, and Explorer's Compass lookup |
| T6 | UUID-less dialog task fires on both default dialog and button-opened dialog |
| T7 | Sky and fog tint at noon/dusk under BCLib custom fog (`fog_density = 0.3`) |
| T8 | FTB Quests hidden-with-hint display keys (`hide_details_until_startable`, etc.) |

## Questions for the Author

1. Exact explicit host biome lists, glade size, and frequency?
2. Soft sky/fog tint (built-in) or custom skybox (requires a client mod)?
3. Should seated glade folk stay permanently or reshuffle periodically?
4. Preferred reward categories (decoration, cosmetics, lore, utility tools)?
5. Safe sanctuaries (no hostile spawns) or fae-dangerous at night?
6. Accept occasional pool clipping or exclude pools from glade noise?

## Sources

- Archived v1 snapshot: [fae-glades.md](../../archive/pilot-v1-world/fae-glades.md) (jar checks on Lithostitched 1.8.1, BCLib 21.0.28, Easy NPC 7.18.0, EasyNPC x FTBQ Compat 1.0.2, FTB Quests 2101.1.38, FTB XMod Compat 21.1.14, RU 0.6.3).
