# Cantrip

A magic mod of the systems suite (`cantrip`, package `dev.acemagex.cantrip`, version 0.5.0): a carved staff with four faces, each holding a gem that is a spell and a glyph that changes it, with per-spell charges, statuses, crowd control that always ends, enemies that can be broken, and worn curios that combine through named effects, in chains that are bounded.

**What it holds** at 0.5.0: a staff to cast with, a workstation to build it at (frames, woods, glyphs and enchantments still come from commands), and curios that work together.

| What | Docs |
|---|---|
| Architecture, 6-part staff & curio model, engine invariants & authoring bounds, stored components/attachments, sync channels, network v2 payloads, configs & public API | [Architecture](docs/architecture.md) |
| Rules engine: 8 elements & policy tags, unified tags, 19 stats & additive pipeline, 9-step damage function, charges spent & hybrid recharge, 18 events/budgets, curio pairing, statuses & CC clarity | [Rules Engine](docs/rules-engine.md) |
| Enemies & break: Kind/Type/Species taxonomy, 5-step resistance order & 99% Physical ceiling, break meter/window/lockout, enchantment break effects, player weapon hits, relations, creature bearers & State Alchemy | [Enemies & Break](docs/enemies-and-break.md) |
| Playable core: `StaffItem`/`CutGemItem`/`SpellbookItem`, attunement, casting/buffering/prediction, stint input priority, windup/stream held spells, targeting & 17 pieces, summons, LDLib2 workstation/codex (`WorkstationBlock`), worn curios & HUD | [Playable Core](docs/playable-core.md) |
| Built-in test vertical slice (`-Dcantrip.test=true`), `RandomLoadoutTest` & `tools/suite.js staves` limits, Stint `carve`/`trace` Heddle outcomes, build roadmap & open questions | [Slice & Roadmap](docs/slice-and-roadmap.md) |
| Loaders and JSON Schemas for every data file (`data/<ns>/cantrip/`) and shipped damage types/tags | [Data files](docs/data-formats.md) |
| Workstation compact UI layout mockup | [Station mockup](docs/station-mockup.html) |
| `/cantrip`: a staff set up and looked at, the creature under the crosshair, the last press, the timings, the cuts you know | [COMMANDS.md](../../COMMANDS.md) |
| Historical release design sketches (`0.1`, `0.4`, `0.5`) | `docs/api-sketch-*.md` |

**Releases**

- **0.5.0** (B-220): building a staff (the contract's 3.13). The workstation, its screen on LDLib2 and the codex; curios worn; `channel` on a spell with a `cast_time`; `/cantrip learn` and `forget`; the tag `cantrip:recharge_sites`; the channels `cantrip:pairs` and `cantrip:curios`. Network version 2. A gem the game cannot read is never overwritten by another. Needs LDLib2 2.2.49.
- **0.4.0** (B-212): the first playable staff (the contract's 3.12). The item classes; casting by click, key and wheel with presses kept; the client's half with its HUD and `cantrip-client.toml`; the arena over real levels with the bolt, the zone's ring and summons; statuses, wards and the break saved on creatures (`cantrip:statuses`); weapon hits; the commands. For packs: `cantrip:restore_charges` (an outcome) and `cantrip:break_step` (a quantity) in Heddle's rules, the tags `cantrip:panic_causes`, `cantrip:not_weapon_hits` and `cantrip:spared`, the setting `cast_buffer`, `knockback` and `from` on a damage piece. A hit a creature refuses fills no break meter (the author, 2026-12-16). Needs Heddle 0.11.0.
- **0.3.0** (B-210): the author's enemies of 2026-12-14 (the contract's 2.14, E1 to E14). One Kind, any number of Types and a Species for each creature, in place of `creature_kind/` and `creature/`; a break meter that what lands fills, a window in which resistances are halved and weaknesses doubled, and a pause; the enchantment's break effect, once a break for each player; a player's weapon hits, which meet Physical and fill the meter; creatures that react, on a budget of their own; the events `break`, `break_ended`, `died` and `warded`; `relation`, `broken` and `same_species` in a match; the `remove_status` piece; statuses given on joining; a Species' own break and clarity; the break display; the deepest weakness told at each load. In the api, `PieceRun.removeStatus`.
- **0.2.0** (B-208): the author's staff of 2026-12-15 and 16 (the contract's 2.14, P1 to P14). A gem is the spell and a glyph changes it; frames and woods; every staff has four faces; curios that meet through named effects, one source's chain able to set off another's and never its own; one rounding a hit; the hit limit counted for each player; clarity after crowd control; whom a piece reaches (`who`); the `chain` piece; `up_to` on wards and `max_active` on summons; `once_per_cast`, `include_minions`, `target_status`, `has_stat` and `reason` on triggers; the loader's reports. The folders `gem_effect/`, `trinket/` and `inscription/` are gone. In the api, `EffectPiece.openToGems` and `childrenOpenToGems` are `openSettings` and `openChildren`, and `PieceRun.ward` takes a number to fill up to.
- **0.1.0** (B-154): the rules engine, on the staff's older design.

**Tests.** Plain tests with every build, mutants, server rows with a real stand-in player, world faults: [Testing Cantrip](docs/testing.md). **`node tools/suite.js staves --data <folder>`** runs the random staves over a folder of real data files and lists those past the limits given, worst first.

**Public surface:** `dev.acemagex.cantrip.api` (a mod may add effect pieces in `RegisterCantripEvent`; a pack registers the classes of `api.item` and `api.block`); everything else is internal.

**Depends on:** Heddle 0.11.0 or later (required, loaded first), NeoForge and Minecraft. Of Heddle it names only `dev.acemagex.heddle.api`. **LDLib2 2.2.49 or later** from 0.5.0 (required, the suite's first outside mod, allowed by the author for its screens). No optional mod: which curios are worn comes through Heddle.
