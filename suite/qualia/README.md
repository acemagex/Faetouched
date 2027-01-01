# Qualia

Data-driven named properties (**qualia**; singular **quale**) on items, fluids, gases, and entities for NeoForge 1.21.1 (`qualia`, package `dev.acemagex.qualia`, version `0.13.0`, network version `"5"`, MIT).

Qualia defines no pack content of its own; packs declare qualia, carry rules, breeding/spawn rules, effects, and client looks in datapacks and resource packs.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.21.0`
- **Optional:** KubeJS `>= 2101.7` (scripting bindings), Jade `>= 15.10` (tank/item/entity display), EMI `>= 1.1` (client recipe decorators and info pages)

## What Qualia Provides

- **Shapes & storage:** Built-in `levels`, `percentage`, `number`, and `labels` (with strength groups) plus `RegisterShapesEvent`; default values never store so plain stacks stay stackable; multi-portion blends preserve rational remainders on holders.
- **Gases:** `QualiaApi.gas()` mixes, saves and shows the qualities of gas cell by cell for a mod that simulates it (`GasGrade`).
- **Placed blocks:** a block keeps the qualia of its item and drops with them again; stored in the chunk, nothing for a plain block.
- **Carry & recipes:** Data-driven carry rules (`qualia/carry/`) with aggregates and formulas; `qualia:quale` and `qualia:fluid_quale` custom recipe ingredients usable in any NeoForge recipe type, with optional EMI marks and info pages.
- **Entities, effects & looks:** `Carrier.ENTITY` with `on_death` policies, breeding/spawning rules, attribute/mob-effect/particle effect files, and client-side texture tinting (`multiply`, `colourise`, `hue_shift`), overlays, a sheep's fleece, glow colours, and item model properties (`config/qualia-client.toml`).
- **Unified display & commands:** Single `QualiaApi.lines` formatter with colourblind band triangles; `/qualia` commands (including client `/qualia look` and `/qualia probe` since `0.9.1`).
- **Pack tooling:** Embedded JSON Schemas (`META-INF/qualia/schemas/`) and KubeJS typings (`META-INF/qualia/typings/qualia.d.ts`).

## Documentation (`docs/`)

Start at the **[Qualia Documentation Index](docs/index.md)**:
- [Architecture & Settled Invariants](docs/architecture.md) · [Quale Files](docs/qualia-files.md) · [Shapes](docs/shapes.md) · [Heddle Rule Types](docs/rules.md)
- [Carry Rules](docs/carry-rules.md) · [Carry Formulas & Hooks](docs/carry-formulas-and-hooks.md) · [Recipes & EMI](docs/recipes.md) · [Display & Jade](docs/display.md)
- [Gases](docs/gases.md) · [Placed Blocks](docs/placed-blocks.md)
- [Entities](docs/entities.md) · [Breeding](docs/breeding.md) · [Spawning](docs/spawning.md) · [Effects](docs/effects-attributes.md) · [Client Looks](docs/look-tints.md)
- [KubeJS Scripts](docs/scripts.md) · [Commands](docs/commands.md) · [Schemas](docs/schemas.md) · [Typings](docs/typings.md) · [Testing](docs/testing.md)
