---
title: "Cantrip Documentation"
summary: "Canonical standalone technical documentation for Cantrip (0.27.0), the carved-staff real-time magic and enemy-break mod."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/cantrip/gradle.properties
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/api/**
---

# Cantrip (`0.27.0`)

Standalone NeoForge 1.21.1 magic mod (`cantrip`, `dev.acemagex.cantrip`, network v6, requires Heddle `>= 0.31.0`, Helve `>= 0.7.0`, LDLib2 `>= 2.2.49` and Photon `>= 2.2.13`, MIT). Provides a 6-part carved four-face staff engine, worn curios, enemy Kind/Type/Species resistances and break meters, a staff workshop worked by hand (staff stand, cutting block, attuning stone, reading stand), a spellbook with an LDLib2 screen, and held spells.

## Architecture & Systems

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Six-part staff & curio model, engine invariants, components/attachments, network v6, configs, public API |
| [rules-engine.md](rules-engine.md) | spec | 8 elements, unified tags, 19 stats, 9-step damage function, charges/recharge, events/budgets, curios, CC clarity |
| [enemies-and-break.md](enemies-and-break.md) | spec | Kind/Type/Species taxonomy, 5-step resistance order (99% Physical ceiling), break meters, weapon hits |
| [playable-core.md](playable-core.md) | spec | Staff/gem/spellbook items, casting prediction/buffering, held spells, 17 effect pieces, spellbook, HUD |
| [workshop.md](workshop.md) | spec | The workshop's blocks, worked by hand with no screen: the staff stand, the cutting block, the attuning stone and the reading stand, their parts and words, sending a gem from one to the other, and who may touch them |
| [slice-and-roadmap.md](slice-and-roadmap.md) | reference | `-Dcantrip.test=true` vertical slice, balance ceilings (`tools/suite.js staves`), Stint handoffs, segments 5–7 |

## Data Formats & Testing

| Doc | Kind | Scope |
|---|---|---|
| [data-formats-spells.md](data-formats-spells.md) | reference | Schema-validated JSON formats for elements, tags, gems, spells, effect piece calls, and glyphs |
| [looks-and-sounds.md](looks-and-sounds.md) | reference | The `look` key of a spell or an element: a sound and an effect for each moment or one effect for all, and whose word counts |
| [data-formats-staff-and-curios.md](data-formats-staff-and-curios.md) | reference | Schema-validated JSON formats for pairs, frames, woods, enchantments, curios, statuses, control groups, recharge, boons |
| [data-formats-making.md](data-formats-making.md) | reference | The five outcomes that make a staff, carve a glyph, enchant, cut a gem and teach a cut; two conditions that ask first; the broken staff |
| [data-formats-enemies.md](data-formats-enemies.md) | reference | Schema-validated JSON formats for Kinds, Types, Species, break and resistance displays; what Jade shows |
| [recipe-viewer.md](recipe-viewer.md) | reference | The pages EMI shows of cuts, frames, woods, enchantments and glyphs; the words a pack writes for them |
| [testing.md](testing.md) | guide | JUnit/oracle classes, `cantrip-mutants.js`, `tools/suite.js staves`, Rule 8 world faults, `-Dcantrip.test=true` |
