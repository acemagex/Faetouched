# Lode

Data-driven sealed ore vein generator and attuned dowsing rod mod for NeoForge 1.21.1 (`lode`, package `dev.acemagex.lode`, version `0.2.3`, network format `3`, MIT).

Lode defines no ores, blocks, or recipes of its own; packs declare `lode:vein` datapack registries and `lode:rod` attunement files.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.10.0`
- **Optional:** None

## What Lode Provides

- **Chunk-complete sealed vein placement:** Places whole face-connected veins (`8`–`64` blocks) into solid host rock when a new chunk finishes generating, guaranteeing configurable cover and cross-chunk vein spacing.
- **Chunk record & public API:** Saves placed veins in chunk attachment `lode:veins`, readable via `dev.acemagex.lode.api.LodeApi` (`veinsIn`, `pending`, `stats`).
- **Attuned dowsing rod (`0.2.0`–`0.2.3`):** `lode:dowsing_rod` attuned by component `lode:attunement` to a `lode:rod` file, sensing loaded chunks horizontally, dropping mined-out veins, smoothly blending between the two nearest veins (`blend`), and gradually closing to crossed over a vein (`close`).
- **Commands & tooling:** `/lode stats`, `/lode here`, `/lode rod`, embedded JSON Schemas (`META-INF/lode/schemas/`), and `-Dlode.test=true`.

## Documentation (`docs/`)

Start at the **[Lode Documentation Index](docs/index.md)**:
- [Architecture, Vein Generation & Dowsing Rod](docs/architecture.md)
- [Data Formats: Veins & Rods](docs/data-formats.md)
- [Testing & Verification](docs/testing.md)
