# Trellis

Stint-based live-session gardening mod for NeoForge 1.21.1 (`trellis`, package `dev.acemagex.trellis`, version `0.6.0`, MIT).

Players stake a real-block garden plot in survival, commit four distinct seed species, manage shared tool charges and mana across 11 tiers, crossbreed magical hybrids, defend against walking/flying/burrowing pests and weeds, and unlock bred species permanently.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.18.1`, Stint `>= 0.9.0`, Helve `>= 0.6.0`
- **Optional:** None

## What Trellis Provides

- **Pure rules core (`core.rules`):** Board generation, 11-tier progression, 6 gardening tool modes, independent charge refills, watering/wilting, pollination, crossbreeding, pest/weed simulation, and DFU checkpoints — isolated from Minecraft and Stint.
- **World layer (`core.world`):** Six tile blocks, gardening tool, seed item, three custom pest entities with fist-only damage filtering, and `-Dtrellis.test=true` standalone test host.
- **Stint `0.9.0` live-session wiring (`wiring/`):** `trellis:garden` live mechanic supporting party holders, world-clock deadlines, non-updating block placement, chunk-unload pause/resume, and `PlayerData` unlocks.
- **Pack tooling:** Six embedded JSON Schemas (`META-INF/trellis/schemas/`), rule mutants, and Rule 8 world-fault suites.

## Documentation (`docs/`)

Start at the **[Trellis Documentation Index](docs/index.md)**:
- [Architecture & Stint Wiring](docs/architecture.md)
- [Gameplay Rules](docs/gameplay.md)
- [Tiers & Balance Baselines](docs/tiers-and-balance.md)
- [Data Formats](docs/data-formats.md)
- [Art & Sound Files](docs/art-and-sound.md)
- [Testing & Verification](docs/testing.md)
