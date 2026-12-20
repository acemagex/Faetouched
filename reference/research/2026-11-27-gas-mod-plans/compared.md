# The three gas mod plans compared (2026-11-27)

Archived here on 2026-11-27, when the author parked the gas mod ([proposal](../../../knowledge/proposals/gas-mod.md)). The files were written in a shared notes folder under other names: `gas-mod-plan.md` is `plan-fable.md` here, `gas-mod-plan-opus.md` is `plan-opus.md`, `gas-mod-plan-gemini.md` is `plan-gemini.md`, `gases-agricraft-fluidlogging.md` is `agricraft-fluidlogging-notes.md`; `blocklogging-mod-plan.md` keeps its name. Paths inside the plans still point at that notes folder.

Plans, all in this folder: `gas-mod-plan.md` (Fable 5.2 xhigh), `gas-mod-plan-opus.md` (Opus 5.5 max), `gas-mod-plan-gemini.md` (Gemini 4 Neon XHigh, a read-only agy run of 693 s that couldn't use `jar.js class` or `gh`). Same brief and context; the Opus and Gemini briefs added only "don't read the other plans".

## Agreed by all three
- Hybrid storage: open gas stays layered cloud blocks (`faetouched:<gas>_cloud[layers]`, same IDs, Java `GasCloudBlock`); gas inside hosts goes in a sparse NeoForge chunk attachment. One accessor (Fable `GasAccess`, Opus `GasGrid`, Gemini `GasCellAccessor`) hides which store a cell is in.
- Why not an all-attachment layer: losing native Sodium/Iris meshing, glimmermist's block light, explosions, `entityInside` and visibility to other mods (AgriCraft `block_conditions`).
- No mixins in `PalettedContainer`, `LevelChunkSection`, `ChunkSerializer`, packets, `FlowingFluid`, light engines, Sodium, Iris or Create. Logged gas renders through `AddSectionGeometryEvent`. `LevelChunk.getFluidState` exposure is optional, off by default (Lithium overwrites it; ordinary AgriCraft crops in an exposed gas go LETHAL).
- Host modes `pass` (today's permeable) and `hold`; data-driven host rules.
- Startup declarations for registry facts, reloadable datapack JSON with codecs for the rest; KubeJS plugin.
- Keep `faetouched:` IDs; aliases where needed; one switch commit; port the stub cases to JUnit plus GameTests.
- M0 spike first: Sodium + Iris rendering, chunk attachments under C2ME, registering into `faetouched:`.
- Logged glimmermist gives no light (a light-engine hook is refused).

## Where they differ
| Point | Fable | Opus | Gemini |
|---|---|---|---|
| Mixins | 0 planned; `setBlockState` hook as a fallback | 0 in M1-M2; `setBlockState` as an M2 fallback | 1 required: `LevelChunk.setBlockState` at RETURN |
| Host-change detection | events + validation on read + sweep (stale gas is harmless) | events + lazy check + sweep | the mixin |
| Vent | keep MBD2 (shim); native in M3 | native Create kinetic block in M1 | native Create kinetic block in M1 |
| Migration | build apart, one switch commit | 2 steps: Java registration first with KubeJS sim still running, then both engines behind a switch for A/B runs | build apart, one switch commit |
| AgriCraft gas requirement | compat condition via the registry's public `add` (unverified) | says no mod can add a condition (private constructor); host reaction instead | `gas_condition` compat, to check in M0 |
| M1 size | ~10k lines, 8-12 sessions | 9-11k lines, 10-15 sessions | 4-5.5k lines, 5-8 sessions |
| Total | M1 + M2 ~11.5-13k lines, 12-18 sessions | M1 + M2 ~12-15k lines | 6.5-9k lines, 11-18 sessions |
| Distribution of the jar | raised (question 3) | raised as a risk and a question | not raised |
| Extra calls | create soft-dep not raised | collector/filter NBT conversion; mask as real helmet | Create required or optional?; vent screen still wanted? |

## Checked by the comparing session (AgriCraft 4.0.30 source)
`CropBlockEntity.getFertilityResponse` (lines 286-300) streams every condition in `AgriGrowthConditionRegistry.getInstance()`, and `AgriRegistry.add` is public. So another mod can register an extra condition (it carries its own plant-to-gas table; plant JSON needn't name it), and the magnifying-glass tooltip lists unmet conditions through its describer. Opus's "no mod can add a condition type" is wrong: the constructor is private, but `getInstance().add(...)` is open. EMI/JEI requirement pages are unverified.
