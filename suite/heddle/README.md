# Heddle

Shared foundation library for the NeoForge 1.21.1 systems suite (`heddle`, package `dev.acemagex.heddle`, version `0.39.0`, network version `"13"`, MIT).

Heddle defines cross-mod registries, hooks, and shared services so feature mods interoperate without depending on each other's internals and without embedding pack-specific content.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`
- **Optional:** KubeJS `>= 2101.7` (scripting plugin), Curios `>= 9.6` (worn equipment common hook), Photon `>= 2.2.14`, GeckoLib `>= 4.9`, Sodium `>= 0.8` & Iris `>= 1.8.14` (client hooks)

## What Heddle Provides

- **Rule registries & vanilla bridge:** Conditions, quantities, outcomes, named subjects, deterministic random seeds, vanilla predicates/loot functions, `DataFormat` checks.
- **Cross-mod hooks:** Multi-portion `DataComponentType` mergers with rational remainders, `MadeEvent`, `Describers`, `Medium` cell interface, server-to-client `SyncChannel`s.
- **World & player services:** `PlayerActions`, `TouchGuard`, `ZoneWatches`, `ChunkHolds`, `Worn`, `Activities` & logout-paused player clock, `PlayerData`, `Targets`, `InputClaims`, `UnusedUseEvent`, `TimedInputs` + calibration/readout.
- **Scenes, carving & client rendering:** Scenes (props, decals/ribbons/darken-grain, weaves, picking, `EffectRun`), `CellGrid` carving/planing & exact voxel collision, block & face-set outlines (`NEAR`/`FACING`/`ALL`), block cues, shared HUD row, block faces with a light and a material of their own.
- **Pack tooling:** Embedded JSON Schemas (`META-INF/heddle/schemas/`) and KubeJS TypeScript typings (`META-INF/heddle/typings/heddle.d.ts`).

## Documentation (`docs/`)

Start at the **[Heddle Documentation Index](docs/index.md)**:
- [Architecture & Settled Invariants](docs/architecture.md)
- [Rules](docs/rules-context.md) · [Writing Rules](docs/rules-writing.md) · [Vanilla Bridge](docs/rules-vanilla-bridge.md)
- [World Actions](docs/actions-and-guards.md) · [Zone Watches & Input](docs/zone-watches-and-input.md) · [Chunk Holds](docs/chunk-holds.md) · [Activities](docs/activities.md) · [Claims](docs/claims.md)
- [Scenes & Drawings](docs/scenes-props-and-drawings.md) · [Weaves](docs/scenes-weaves.md) · [Picking & Effects](docs/scenes-picking-and-effects.md) · [Spell Files](docs/spell-files.md) · [Client Cues & HUD](docs/client-cues-and-hud.md) · [Outlines](docs/client-outlines.md)
- [KubeJS Scripts](docs/scripts-rules.md) · [Commands](docs/commands.md) · [Schemas](docs/schemas.md) · [Typings](docs/typings.md) · [Testing](docs/testing.md)
