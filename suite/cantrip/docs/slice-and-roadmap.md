---
title: "Cantrip Test Slice, Stint Handoffs & Roadmap"
summary: "Built-in -Dcantrip.test=true placeholder slice, automated RandomLoadoutTest ceilings, Stint carving/tracing Heddle outcomes, and segments 5-7."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/cantrip/src/main/resources/cantrip_slice/**
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Vertical Slice, Stint Handoffs & Roadmap

Cantrip ships an isolated test datapack (`-Dcantrip.test=true`) containing structural placeholder content to verify engine math, multiplayer rules, and balance limits before final pack authoring. **None of the slice's parts, names, or numbers carry over by default**—final content is authored from the ground up per pack.

## Built-In Test Vertical Slice (`-Dcantrip.test=true`)

- **Spells (`S1`–`S8` in gem types `J1`–`J5`):**
  - `S1` (`J1`, Fire bolt `6`, `12` charges, workhorse), `S2` (`J2`, Lightning line `10`, `6` charges, `30t` cd, workhorse), `S3` (`J3`, Ice burst `7` + chill, `5` charges, `40t` cd, workhorse), `S4` (`J4`, Poison zone `3/pulse` x 8, `4` charges, `60t` cd, heavy), `S5` (`J5`, Summon `1` Physical minion `4` dmg / `20` HP / `400t`, `3` charges, heavy), `S6` (`J5`, Arcane blink `12` range, `5` charges, `60t` cd, workhorse).
  - Held spells (`0.5.0`): `S7` (`J1`, `30t` windup burst), `S8` (`J3`, `60t` stream line every `10t`).
- **Glyphs (`L1`–`L6`):** 17 designed pairs out of 48 (`L1` multi-bolt `-2` / radius `+1` / `+1` minion; `L2` second element `-2`; `L3` kill chain / minion death burst; `L4` charges/cooldown/duration; `L5` burning/chill on hit; `L6` chill extend / root pulse / blink departure burst); 31 pairs intentionally empty (the held spells have none) to test sleeping glyphs.
- **Frames, woods & enchantments:** `F1` (Sorcery `+50%` dmg, `+25%` range), `F2` (Summoning `+1` minion, `+50%` HP, `-1` dmg); `W1` (Fire `+25%` dmg, Ice `+1` radius), `W2` (Lightning `+2` charges, Poison `+40t` duration); `N1` (`6` Arcane on break), `N2` (`1` ward `up_to 2`, `100t` cd), `N3` (negative-control burst fixture).
- **Curios (2 named effects, 3 sources, 4 results):** `chain` (3 targets, 5-block jump: `O1` hit chilled, `O2` on break, both `include_free: true`; `R1` `3` Lightning, `R2` Lightning `-25`) and `linger` (radius `2`, 4 pulses: `O3` hit with radius; `R3` `3` Fire/pulse, `R4` Fire `-25`).
- **Test enemies (`E1`–`E4`):** `E1` quick (`20` HP, `2` armour, `K1` living), `E2` heavy (`60` HP, `K2` construct Poison-immune, `Y1` Phys/Fire/Ice `50` / Lightning `-50`, Species `C1` Holy `+10`), `E3` swarm (`6 x 12` HP, `K3` undead Poison-immune, `Y2`/`Y3` Dark `75` / Holy `-50` / Arcane `50` / Fire `-25`), `E4` large (`300` HP, `K1`, `Y4` Lightning `-50`).

## Balance Baselines & Automated Guardrails

Simulation and engine verification (`SliceFiguresTest`, `RandomLoadoutTest`, and `node tools/suite.js staves --data <folder>`) enforce deterministic oracle agreement and runaway ceilings across 2,000+ seeded staves:

- **Power scaling baseline (`E4`, 10s mean):** Bare 4-gem staff `194` → +glyphs `279` (`+44%`) → +frame `F1` `442` (`+58%`) → +wood `W1` `494` (`+12%`) → +enchantment `N1` `500` → +all 7 curios `725` (`+45%` over no curios). Because a full staff deals ~2.5x–3.7x a bare staff, enemies must be balanced against full staves, and curio count/slots are the primary power lever.
- **Ghost baseline (`99%` Physical ceiling):** Plain iron sword fills `1`/swing until broken (`49%` broken, `4`/swing). Small ghosts (`20` HP) break in `2.5s` and die in `5s`; large bosses (`300` HP) require Species-specific `break_share` tuning (e.g., `10%` instead of `25%`).
- **Standard slice ceilings (excluding self-minion sacrifice):**
  - Single hit `<= 45` (slice max `38`); single cast 1-target `<= 75` (`80` w/ break); whole-life cast `<= 85`; AoE cast `<= 180` (`215` w/ break); minion cast lifetime `<= 220`; max charges `<= 18` and `<= 2x` base; non-break free actions `<= 10` (free casts `<= 6`); break effects `<= 1` per player/creature/break; budget drops `0`; queue drains `<= 5` ticks; CC uptime `<= 50%` (slice max `29%`); deepest broken weakness `>= -150`.
- **Self-minion sacrifice ceilings:** Killing one's own minions with AoE/lines counts as a legitimate kill (`relation` filters allies when unwanted) and carries dedicated limits: 1-target `<= 300` (`280`), AoE `<= 1,050` (`1,011`), non-break free actions `<= 24` (`18`), free casts `<= 16` (`14`).
- **Negative controls:** Depth-loop termination, mutual hurt-boon termination, free minion-death chain cap, `N3` no-break-chaining, one-shot break kill ordering, 30-mob crowd trigger isolation, mutual curio source non-recursion, duplicate-element result paths, 2-player 9-hit per-player cap, and continuous root-vs-clarity (`29%`).
- **Pack runner:** `node tools/suite.js staves --data <dir>` runs random staves over real pack data and ranks outliers worst-first without failing builds (held spells are currently evaluated manually until hold duration is modelled).

## Stint Integration (`stint:carve` & `stint:trace`)

Cantrip never depends on Stint in Java. Stint supplies general `stint:carve` and `stint:trace` mechanics; Cantrip supplies datapack files, the broken staff item (`remains` on carving ruin), and Heddle outcomes invoked by pack Stint sequences:

| Heddle Outcome | Action |
|---|---|
| `cantrip:make_staff` | Attaches `cantrip:staff` component with frame and wood to the yield item |
| `cantrip:carve_glyph` | Permanently writes a glyph onto one of the 4 long faces (refused if occupied) |
| `cantrip:enchant_staff` | Sets the staff's permanent enchantment (refused if already enchanted, except operator command) |
| `cantrip:cut_gem` | Converts a raw gem into a cut gem of a valid spell (future gemcutting stint) |
| `cantrip:learn_spell` | Unlocks a spell cut in the player's `cantrip:caster` `PlayerData` (once-per-player dungeon finds) |

**Two handoffs remaining for survival integration (Segment 6):**
1. Passing the carved workpiece's source log type to `cantrip:make_staff` (either per-wood sequence data or workpiece metadata).
2. Displaying Cantrip's glyph compatibility describer and permanent/sleeping warnings at Stint's dedicated tracing station without coupling the mods.

## Build Roadmap & Open Questions

**Shipped (`0.1.0`–`0.5.0`):**
- `0.1.0`–`0.3.0`: Complete pure rules engine, 4-face staff/curio/clarity rules, Kind/Type/Species + break meter + weapon hits + creature bearers, schemas, and oracle tests.
- `0.4.0`: Playable staff items, casting/buffering/prediction, stint input priority, bolt/zone/summon entities, entity attachments, weapon hits, HUD, `/cantrip` commands.
- `0.5.0`: LDLib2 workstation & codex screens, gem cutting, two-staff preview, worn curios via Heddle, held spells (`windup` / `stream`), `#cantrip:recharge_sites`, network v2.

**Remaining segments:**
- **Segment 5 (Real Enemies & Polish):** Registered Species Java behaviours, real pack Kinds/Types/Species balanced against full staves, Jade resistance/break describer lines, custom per-spell audio/VFX, client-predicted bolt visuals.
- **Segment 6 (Survival Acquisition):** Gem veins, dungeon cut unlocks, Stint stave carving & dedicated tracing station sequences, `cantrip:make_staff`/`carve_glyph`/`enchant_staff`/`cut_gem`/`learn_spell` outcomes, glyph & enchantment acquisition systems, broken staff item, EMI pages.
- **Segment 7 (Final Pack Roster):** Authoring final spells, glyphs, frames, woods, enchantments, and curios from scratch, audited via `tools/suite.js staves`.

**Open technical items:**
- Final Kind immunity profiles (pack data, Segment 5).
- Non-staff weapon typed-damage & effect-source schema (awaits smithing/engraving design; whether multi-element weapon hits make separate judged hits).
- Exact damage type IDs for `#cantrip:not_weapon_hits` and whether protection enchantments (`bypasses_enchantments`) should apply to player spell damage.
- Client feel checks: real-network held-spell responsiveness, high-ping aim-assist accuracy, and break audio/flash feedback when not looking at the target.
- Heddle `H-C7` (placing/replacing blocks as a player) for future block-placing spells.
