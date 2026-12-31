# Stint

Shared NeoForge 1.21.1 library for in-world physical crafting and gathering sequences (**stints**) (`stint`, package `dev.acemagex.stint`, version `0.29.0`, network version `"7"`, MIT).

Stint powers data-only stints (tiered ore veins, carving, tracing) and provides the public library API (`dev.acemagex.stint.api`) that companion system mods (such as Trellis) depend on.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.21.0`
- **Optional:** KubeJS `>= 2101.7` (scripting plugin)

## What Stint Provides

- **Core library:** World-persisted records (`stint_records.dat`), watcher sync (`≤ 8 KiB` summaries), world-clock deadlines, builder's floor validation, held-zone failure rules, input draw/return, crafts with several named inputs and `results`, target files for certain workpieces, yields + failure `remains`, and party-based `stint:live_session` hosting.
- **Sheets:** `stint:link`, rings linked in a set order by looking along a lit path, on a link board that a pack registers; a half-done sheet keeps its links ([linking](docs/linking.md)).
- **Vein step mechanics:** `stint:set_props` (sphere layouts & accuracy), `stint:recall` (looping flashes; deprecated), `stint:chisel` (web chiselling with progressive spread & uneven rock darkening), `stint:hammer` (multi-strike manual driving), `stint:sound` (one flaw found by tapping, one blow), sequence clocks, lit-web block-by-block `finish`, plus shelved `stint:beat` / `stint:drive`.
- **Carving, tracing & patterns:** `stint:workpiece` (`16×16×16` and `16×32×16` exact voxel collision), `stint:carve` (cube/plane chipping, drag face-skip, x-ray guides, instant ruin on guide loss, short words beside the work), `stint:trace` (tracing that keeps over many strokes, or one timed stroke), and the operator `stint:pattern_editor` block.
- **Golems, switched off as shipped:** a charm that remembers finished pieces, recordings of them, a hearth, and golems that make a piece again at one station ([page](docs/golems.md)).
- **Pack tooling:** Embedded schemas (`META-INF/stint/schemas/`), KubeJS typings (`META-INF/stint/typings/stint.d.ts`), and `/stint` commands.

## Documentation (`docs/`)

Start at the **[Stint Documentation Index](docs/index.md)**:
- [Architecture & Public API](docs/architecture.md) · [Tiered Ore Veins](docs/veins.md) · [Carving & Tracing](docs/carving-and-tracing.md) · [Pattern Editor](docs/pattern-editor.md) · [Woodcutting & Roadmap](docs/woodcutting-and-roadmap.md)
- [Data Formats: Targets & Sequences](docs/data-formats-targets-and-sequences.md) · [Crafts](docs/data-formats-crafts.md) · [Core Vein Steps](docs/data-formats-veins-core.md) · [Vein Order & Chisel](docs/data-formats-veins-order.md) · [Carving & Patterns](docs/data-formats-carving-and-patterns.md)
- [Acts and Replay](docs/acts-and-replay.md) · [Golems and Their Switch](docs/golems.md)
- [Typings](docs/typings.md) · [Testing](docs/testing.md)
