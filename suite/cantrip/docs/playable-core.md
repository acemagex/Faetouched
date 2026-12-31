---
title: "Cantrip Playable Core, Workstation & Client UX"
summary: "Staff/gem/spellbook items, casting prediction/buffering, held spells, targeting pieces, summons, LDLib2 workstation/codex, curios, and HUD."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/world/**
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/client/**
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Cantrip Playable Core & Client UX

The playable core (`0.4.0`–`0.5.0`) bridges the pure rules engine to Minecraft levels, items, input handling, client prediction, entities, HUD rendering, and LDLib2 workstation screens.

## Staff, Cut Gem & Attunement

Packs register their own item IDs using Cantrip's public item classes (`api.item.StaffItem`, `CutGemItem`, `SpellbookItem`):

- **One active staff:** A player may be attuned to only one staff UUID at a time (stored in `cantrip:caster` `PlayerData`). Unattuned staves are inert (`"Not attuned"` tooltip). Attunement switches **only at a workstation or an attuning stone** (or via operator command in testing).
- **Unique spells per staff:** A spell can occupy at most one of a staff's four faces (a workstation and a staff stand refuse duplicates; command-built duplicates cast only the first). The same glyph may occupy multiple faces.
- **Losing a staff:** Known cuts remain on the player; the lost staff's gems, glyphs, enchantment, and spent charge book are lost with it.
- **Melee stab:** `StaffItem` carries attack damage (compatible with melee-combat mods' one-handed wand presets; avoid `battlestaff` in pack item IDs so two-handed presets do not block the off hand).
- **Tooltips:** Cantrip registers a Heddle describer for `cantrip:staff` displaying frame, wood, enchantment, all four faces (dimming inactive glyphs), and nested gem stack descriptions via Heddle describers without naming Qualia.

## Casting Controls, Prediction & Stint Priority

- **Right-click (item use):** Casts the currently selected face (`0`–`3`) when held in the clicking hand. Vanilla block interaction runs first (opening chests); sneaking skips blocks and casts.
  - A cast refused for **no charges** or a **long cooldown** returns `PASS` so off-hand items (shield, food, torch) work normally.
  - A cast hitting **recovery** holds the click instead of passing so continuous casting does not flash an off-hand shield.
- **Keys & scrolling:** Four optional direct cast keys (cast faces 1–4 regardless of selection, ignoring blocks/off-hand; works with staff in either hand), a cycle key, and **sneak + scroll** while holding the attuned staff.
- **Input buffering (`cast_buffer`, default `10` ticks):** Presses arriving during recovery or the final ticks of a cooldown queue cleanly (one per face in press order) and re-validate when their turn arrives; putting the staff away clears buffered presses.
- **Client prediction:** On press, the client immediately plays the cast's sound and effect, hand swing, local line/burst visuals ([by the spell's look](looks-and-sounds.md)), and tentative charge deduction, reconciling against the server's `cantrip:cast_answer`. Hits are **never** decided on clients.
- **The caster's own bolts (`0.10.0`)** are drawn at the press as well, by the client alone. The server's bolt says which press it is of, and while the client's flies it is not drawn: the client's is drawn ahead of it by a gap that closes at half a bolt's speed, so it never leaps back. At what it meets on the client it only vanishes; the hit is shown when the server says so, and a bolt that missed on the server is seen again past that place. A press the server refuses or keeps for later takes its bolts away. `bolts_at_once = false` in `cantrip-client.toml` draws only the server's. Everyone else sees the server's bolts.
- **Zero charges:** Hard refusal—no fallback attack, no cooldown touched, quiet refusal sound, and one action-bar notice per press.
- **Creative mode:** Casts without spending charges when enabled in `cantrip-server.toml`. Fake players never cast.

### Stints Take Priority Over Spells

Player inputs aimed at a stint target go to the stint and never miscast a spell:

1. Heddle's picker consumes presses on hovered stint pick volumes first.
2. Staff item use queries `InputClaims.under(player, USE)` and passes when a higher-priority claim (band `> 10`) holds the target, letting Stint's unused-use mark proceed.
3. Direct cast keys query `InputClaims.atHit(player, hit, button)` and suppress casting with a quiet action-bar notice (`"<spell>: something else is being worked on there"`). Free trigger casts are unaffected.
4. **Channelled/held spells** run a Heddle activity in **band `10–19`** (claiming `Claims.USE`, below stints' `20–29`). Starting a stint ends an active channel; casting never interrupts a stint.

### Held Spells (`0.5.0`)

Any spell with `cast_time > 0` (base or via glyph) is a held spell driven independently of vanilla `useItem` so direct keys can hold casts while applying the same movement slowdown. Taking damage interrupts neither mode:

- **`windup` (default):** Held for `cast_time` ticks, then fires and spends its charge on completion (releasing early cancels for free). Its look may have a [`charge`](looks-and-sounds.md), seen by all nearby while it is held.
- **`stream`:** Spends one charge immediately, fires an ordinary hit on the first pulse, then repeats every `pulse` ticks as **periodic** hits until `cast_time` ends or released. Streams reject `zone`, `pool`, `summon`, `blink`, and `cast` at load.

## Targeting & Built-In Effect Pieces

All targeting resolves server-side from eye/look rays against block collision shapes (passing through grass, flowers, and gas clouds) and entity bounding boxes grown by a fixed `0.3` blocks (`Aim.ASSIST`; `0` for projectile bolts). Range is spherical; bursts check center-to-target collision LoS; pools, summons, and blinks ground-snap up to 4 blocks down; a zone does not. **A spell whose own piece has no valid landing point refuses before spending a charge**; what that piece lets go in turn finds its place only as it lands.

| Piece | Kind | Behaviour & Key Tuning |
|---|---|---|
| `cantrip:bolt` | Delivery | Non-saved projectile (`cantrip:spell_bolt`), `speed`, `range`, `num_projectiles`, `spread`, `pierce`, `gravity`, `on_hit`; one that leaves the simulation distance is over |
| `cantrip:line` | Delivery | Instant raycast stopped by collision shapes; hits every entity along `width` in distance order (`range`, `num_targets`) |
| `cantrip:burst` | Delivery | LoS-checked sphere (`radius`, `range`, `needs_surface`, `who`) |
| `cantrip:zone`, `cantrip:pool` | Delivery | [An area that stays](#zones-and-pools), pulsing `each_pulse` every `pulse` for `duration` (`radius`, `who`), shown by a non-saved entity (`cantrip:spell_zone`, `spell_pool`) |
| `cantrip:summon` | Delivery | Spawns data-named entity owned by caster within 8 blocks (`num_summons`, `minion_*`, `max_active`) |
| `cantrip:chain` | Delivery | Trigger/named-effect hop from initial target to nearest enemies within `range` (`targets`, default jump `5`) |
| `cantrip:blink` | Delivery | Ground-snapped teleport with space check (`range`), firing `cantrip:moved` |
| `cantrip:self` | Delivery | Runs child pieces on caster |
| `cantrip:damage` | Effect | Routes hit(s) through damage function (`damage`/`amount`, `element`, `knockback`, `from`) |
| `cantrip:status`, `remove_status` | Effect | Applies or clears statuses (never removes `blocks`/clarity statuses) |
| `cantrip:ward`, `heal` | Effect | Adds wards (optionally capped with `up_to`) or restores health up to missing HP |
| `cantrip:cast` | Effect | Free cast of a named spell (`nearest_enemy`, `away`, `random`, `at_target`) |
| `cantrip:restore_charges` | Effect | Restores spell charges honoring `triggers` recharge permission |
| `cantrip:outcome`, `modify_hit` | Effect | Runs any Heddle outcome (using Heddle player-action guards for blocks); `modify_hit` adjusts/cancels `hit_pre` |

### Zones and pools

Two pieces with the same settings, which lie in different places (the author, 2026-12-24: "A zone can be any area, touching the ground or not. A pool always lays on the ground.").

- **A zone** lies where it is laid, in the air or not, and stays there. A cast one lies where its caster looks, as a burst does: in the middle of the creature aimed at, at a block, or at the end of its `range`. One laid by another piece, a trigger or a curio lies where that struck: where a bolt or a line met the creature, the middle of a burst, where the event happened. A free cast's lies about whom it is aimed at. So a zone always has a place.
- **A pool** lies on the ground under that place. *Placeholder:* the ground is looked for at most 4 blocks down, as for a summon and a blink; with none so near a spell that is a pool is refused and costs nothing, and a pool that something else would lay is not laid. A pool stays where it lies if the ground under it is dug away.
- A zone reaches every creature within `radius` of its middle, above and below too.
- A pool reaches those of them who stand on the ground or are no higher above it than a plain jump goes (the author, 2026-12-25: "Only on the ground", and "a pool reaches as high as a jump, so hopping doesn't help"). There has to be a block at most 1.3 blocks under their feet (`AreaKind.JUMP`). Whoever flies or swims higher than that is not reached. A rider counts as what carries them.

### Whom spells reach

- **Friendly fire & `#cantrip:spared`:** Harmful areas (`who: "all"` default) hit every living entity in reach—including the caster's pets, summons, and other players—sparing only the caster (unless enabled), invulnerable/creative/spectator entities, and `#cantrip:spared`. The game refuses their damage to a player where PvP is off, or to a teammate without friendly fire; [a root or a silence holds them all the same](rules-engine.md#settled-by-the-author). Helpful pieces select `who: "allies"` (or `["self", "ally"]`). Spells changing blocks inside a held stint zone trigger Heddle's zone watch; hitting entities (e.g., garden pests) does not.
- **Summons:** Unified attachment and follow/attack goals; attacks route through Cantrip's damage function; drop no loot, and neither turn nor split into another creature; cap of `8` per player (`max_active` replaces oldest with reason `dismissed`); vanish when their owner dies, logs out or changes dimension, or when their chunk unloads.
- **From a tiny caster** see [below](#cast-while-tiny).
- **Per-dimension battles:** Each dimension maintains its own battle instance so coordinates never collide across levels.

### Cast While Tiny

The author, 2026-12-29: "Tiny spells don't work on large enemies, period." The same day they chose that a tiny player's spells do nothing to anyone full size, friend or foe, and that summons leave as their caster shrinks, or one could hide unnoticed while they fight. Who is tiny says [Heddle](../../heddle/docs/body-size.md#between-the-tiny-and-the-large): a quarter of the normal size or less.

- **On anybody who isn't tiny,** friend or foe, nothing of a tiny player's spell counts: no damage, push, status, ward, healing or outcome, no progress toward a break, and it triggers nothing. It still flies, lands and shows.
- **On a full-size player** a hit is felt as a snowball: its sound and a small push.
- **Among the tiny,** and on oneself, everything is as ever.
- **Summons:** a spell that holds `cantrip:summon` is refused while its caster is tiny, before anything is paid (`CastResult.TOO_SMALL`), with words over the hotbar. Those called before leave in the tick after they shrank, lost as dismissed.

## Workstation, Codex, Curios & HUD (`0.5.0`)

- **Workstation (`WorkstationBlock` on LDLib2):** Compact single-screen layout (`station-mockup.html`) with persistent inventory. Supports:
  - Attuning a staff and recharging attuned staves (alongside any `#cantrip:recharge_sites` block).
  - Stonecutter-style **gem cutting** from raw gems into spells the player has learned (`/cantrip learn|forget` in testing; in survival what the pack runs `cantrip:learn_spell` for).
  - Socketing and swapping cut gems (unreadable gems are never overwritten).
  - **Two-staff side-by-side live preview** computed server-side (`cantrip:preview` pushed on every change, excluding temporary caster statuses).
  - **Glyph compatibility list:** Shows every gem type a glyph supports, total matching cuts (`"3 of 5"`), full pair details for known cuts, and unnamed count placeholders for unlearned cuts.
  - **Non-blocking warnings:** Sleeping glyph on a face, frame/wood bonus reaching `0` faces, and unpaired worn curios.
- **Codex & Spellbook:** Lists learned cuts grouped by gem type with compatible glyphs and pair effects (auto-generated from pair files if no custom prose is provided). Opens from the workstation or reading-only `SpellbookItem`. The spellbook has a second page, **What you wear:** each effect that a worn curio belongs to, whether it is whole or which half is missing, and the pack's line for each curio (`Words.curio`). The client works it out from the parts it was sent (`CurioParts.worn`), so nothing is asked of the server.
- **Worn curios:** Read via `HeddleApi.worn()` and invalidated via `WornChangeEvent` (Curios slots only, never armour; no-op if Curios is absent). Tooltips name the curio's named effect and matching worn partner curios.
- **HUD:** Cantrip GUI layer beside the hotbar (position/scale in `cantrip-client.toml`) showing 4 faces, charges, cooldown sweeps, selected outline, dimmed inactive glyphs, recovery bar, and dropped-action flicker. Channel progress renders on Heddle's HUD row above the crosshair.
