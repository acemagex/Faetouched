# Trellis

The systems suite's gardening mod: a garden stint played on a staked plot of real blocks. Four seeds of different species begin it; the highest seed's tier (1 to 11) decides the board, its timer and how many crossbreeding rounds a win takes. One gardening tool does every act through its modes (mattock, watering can, scythe, pollination brush, the fist, a bought trowel), with charges shared by the party and each refilling on its own timer; mana from harvests buys seeds, raised caps, spare charges and the trowel; pests (entities only the tool's fist can hurt) and weeds press on the plants; a crossbreed bred in the session must be defended until it is grown. The canonical design & mechanics live in [docs/gameplay.md](docs/gameplay.md), [docs/tiers-and-balance.md](docs/tiers-and-balance.md), and [docs/architecture.md](docs/architecture.md) (pack notes: [Trellis in knowledge](../../knowledge/apis/suite-garden.md)).

| | |
|---|---|
| ID | `trellis` |
| Package | `dev.acemagex.trellis` |
| Requires | Heddle `[0.18.1,)`, Stint `[0.9,)` |
| Version | 0.2.0 (B-211, segment 9b: the wiring to Stint) |

**0.1.0 is the core,** built before Stint's live sessions exist (the author's "middle way", 2026-12-12): the garden's rules as plain Java (`core.rules`), its six data kinds and their load checks (`core.data`), and what needs the game (`core.world`): the tile blocks, the gardening tool, the seed item, the pest entities and a test host that plays a session with no Stint (`-Dtrellis.test=true`, `/trellis test ...`). It names nothing of Stint.

**0.2.0 plays the garden as a live session of Stint's** (`wiring`, the one package that names Stint): begun with four of a player's seeds on a staked plot, held by a party, its timer on the world's clock, kept through an unload and a restart, lost when its plot is disturbed, and its plot made ordinary at the end; a win unlocks what was bred for every gardener present. No player can begin one yet but by a test command: the begin screen, the other screens and the renderers are segment 10, the pack's real species segment 11. The test host stays, under the test switch, for the rows that watch pests and tiles.

- The signatures sketches, [0.1.0](docs/api-sketch-0.1.md) and [0.2.0](docs/api-sketch-0.2.md): the design records, each checked by an analyst before its build.
- [Gameplay rules](docs/gameplay.md): staking, board layers, tool modes, charges, mana, pollination, pests, weeds, and unlocks.
- [Tiers & balance](docs/tiers-and-balance.md): 11-tier progression, board generator, starting tables, and simulation checks.
- [Architecture & wiring](docs/architecture.md): core/wiring boundary, Stint `0.9.0` contract, rendering ownership, and roadmap.
- [Data formats](docs/data-formats.md): species, the pair table, pest and weed types, tiers, settings.
- [Testing](docs/testing.md): the plain tests, the mutants and what only a game shows.
