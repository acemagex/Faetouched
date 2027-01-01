---
title: "Cantrip Test Slice, Stint Handoffs & Roadmap"
summary: "Built-in -Dcantrip.test=true placeholder slice, automated RandomLoadoutTest ceilings, Stint handoffs, and segments 5-7."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/cantrip/src/main/resources/cantrip_slice/**
  - suite/cantrip/src/main/resources/cantrip_rows/**
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Vertical Slice, Stint Handoffs & Roadmap

Cantrip ships an isolated test datapack (`-Dcantrip.test=true`) containing structural placeholder content to verify engine math, multiplayer rules, and balance limits before final pack authoring. **None of the slice's parts, names, or numbers carry over by default**—final content is authored from the ground up per pack.

A second datapack, `cantrip_rows/`, loads with it and holds what only the server's rows need (a summon that would turn, one that would split, a stream that needs a surface, a bolt and a line that lay a pool, a file that names a tag). It stands apart because the slice's files are counted by the tests and copied into the pack.

## Built-In Test Vertical Slice (`-Dcantrip.test=true`)

- **Spells (`S1`–`S9` in gem types `J1`–`J5`):**
  - `S1` (`J1`, Fire bolt `6`, `12` charges, workhorse), `S2` (`J2`, Lightning line `10`, `6` charges, `30t` cd, workhorse), `S3` (`J3`, Ice burst `7` + chill, `5` charges, `40t` cd, workhorse), `S4` (`J4`, Poison pool `3/pulse` x 8, `4` charges, `60t` cd, heavy), `S5` (`J5`, Summon `1` Physical minion `4` dmg / `20` HP / `400t`, `3` charges, heavy), `S6` (`J5`, Arcane blink `12` range, `5` charges, `60t` cd, workhorse).
  - Held spells (`0.5.0`): `S7` (`J1`, `30t` windup burst), `S8` (`J3`, `60t` stream line every `10t`).
  - A zone, which may hang in the air (`0.15.0`): `S9` (`J2`, Lightning `2/pulse` x 5, `4` charges, `60t` cd, heavy).
- **Glyphs (`L1`–`L6`):** 17 designed pairs out of 54 (`L1` multi-bolt `-2` / radius `+1` / `+1` minion; `L2` second element `-2`; `L3` kill chain / minion death burst; `L4` charges/cooldown/duration; `L5` burning/chill on hit; `L6` chill extend / root pulse / blink departure burst); 37 pairs intentionally empty (`S7` to `S9` have none) to test sleeping glyphs.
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
- **Pack runner:** `node tools/suite.js staves --data <dir>` runs random staves over real pack data and ranks outliers worst-first without failing builds. Its caster casts what is ready the tick it may, and holds a held spell to its end.

## Stint Integration (`stint:carve` & `stint:trace`)

Cantrip never depends on Stint in Java. Stint supplies general `stint:carve` and `stint:trace` mechanics; Cantrip supplies datapack files, the broken staff item (`remains` on carving ruin), and the five Heddle outcomes of [Making Staves & Gems](data-formats-making.md), which a pack's sequences run.

Stint names the log a workpiece was placed from (`placed_from`, since its `0.19.0`), and the `log` of `cantrip:make_staff` reads it. In the pack the whole way works in survival, from a tree to a cast, [with placeholders](../../../knowledge/technical/suite-bridges/cantrip-log-to-cast.md).

**One handoff remains (Segment 6):** showing Cantrip's glyph compatibility describer and its permanent and sleeping warnings at Stint's [tracing table](../../stint/docs/tracing-table.md) without coupling the mods.

## Build Roadmap & Open Questions

**Shipped:**
- `0.1.0`–`0.3.0`: Complete pure rules engine, 4-face staff/curio/clarity rules, Kind/Type/Species + break meter + weapon hits + creature bearers, schemas, and oracle tests.
- `0.4.0`: Playable staff items, casting/buffering/prediction, stint input priority, bolt/zone/summon entities, entity attachments, weapon hits, HUD, `/cantrip` commands.
- `0.5.0`: LDLib2 workstation & codex screens, gem cutting, two-staff preview, worn curios via Heddle, held spells (`windup` / `stream`), `#cantrip:recharge_sites`, network v2.
- `0.7.0`: The outcomes `cantrip:make_staff`, `carve_glyph`, `enchant_staff`, `cut_gem` and `learn_spell`, and the broken staff item.
- `0.8.0`: Resistance displays run, with `cantrip:resistance`; a creature's Kind, resistances and break meter in Jade.
- `0.9.0`: A spell's and an element's own `look`: a sound and an effect for each moment; network v3.
- `0.10.0`: The caster's own bolts are drawn at the press and handed over to the server's; network v4.
- `0.11.0`: A Species' behaviours answer spells and blows: `cantrip:turn_aside`, `cantrip:blink_away`, and other mods' own.
- `0.11.1`: Tests of held spells, known answers for the two held test spells, a message's wording, a free cast's `from` and `at_target`, and a ward's `amount` as a whole number.
- `0.12.0`: [Pages in EMI](recipe-viewer.md) for cuts, frames, woods, enchantments and glyphs.
- `0.13.0`: The conditions `cantrip:staff_takes` and `cantrip:knows_spell`, which [ask before the work](data-formats-making.md).
- `0.14.0`: [One effect for a whole spell](looks-and-sounds.md), a look for a spell being wound up, and a wood's colour; network v5, Heddle `0.26`.
- `0.15.0`: [Zones and pools](playable-core.md#zones-and-pools) are two things: a zone may hang in the air, a pool lies on the ground; a line strikes each creature where it meets them, and pushes them from there; network v6.
- `0.16.0`: A [pool](playable-core.md#zones-and-pools) reaches those on the ground and up to a jump above it, and nobody higher.
- `0.17.0`: Photon is required, on servers too, and Heddle `0.28`: a spell's effects can be [made in Photon](looks-and-sounds.md#one-effect-for-the-whole-spell).
- `0.18.0`: [Cast while tiny](playable-core.md#cast-while-tiny), a spell does nothing to who is larger, no summon comes, and those there leave; Heddle `0.31`.
- `0.19.0` to `0.24.0`: The [staff workshop](workshop.md), worked by hand through Helve: the staff stand (`0.19.0`), the cutting block (`0.20.0`), the attuning stone (`0.21.0`), sending a cut gem to a stand (`0.22.0`), the stand's page (`0.23.0`, Helve `0.7`) and the reading stand (`0.24.0`).
- `0.25.0`: A pack can turn its [old workstations](workshop.md#an-old-workstation) into staff stands.
- `0.27.0`: The workstation and its screen are gone. The spellbook keeps its own.

**Remaining segments:**
- **Segment 5 (Real Enemies & Polish):** Real pack Kinds/Types/Species balanced against full staves.
- **Segment 6 (Survival Acquisition):** Gem veins, dungeon cut unlocks, glyph & enchantment acquisition systems, and the pack's real shapes, stations and recipes in place of the placeholders for carving and tracing.
- **Segment 7 (Final Pack Roster):** Authoring final spells, glyphs, frames, woods, enchantments, and curios from scratch, audited via `tools/suite.js staves`.

**Open technical items:**
- Final Kind immunity profiles (pack data, Segment 5).
- What a better gem grade gives: decided, in the one way each spell file names; no key for it yet.
- Non-staff weapon typed-damage & effect-source schema (awaits smithing/engraving design; whether multi-element weapon hits make separate judged hits).
- Whether protection enchantments (`bypasses_enchantments`) should apply to player spell damage.
- Client feel checks: real-network held-spell responsiveness, high-ping aim-assist accuracy, and break audio/flash feedback when not looking at the target.
- Heddle `H-C7` (placing/replacing blocks as a player) for future block-placing spells.
