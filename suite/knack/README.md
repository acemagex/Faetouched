# Knack

Data-driven tool abilities (**knacks**) for NeoForge 1.21.1 (`knack`, package `dev.acemagex.knack`, version `0.4.4`, MIT).

Knack supplies Java **behaviours** while packs declare **knacks**, tool types, slots, costs, and sounds as datapack JSON. Running state and cooldowns live on the player rather than the item stack, and each tool holds at most one active knack activated by Heddle's unused right-click.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`, Heddle `>= 0.21.0`
- **Optional:** KubeJS `>= 2101.7` (scripting plugin)

## What Knack Provides

- **Core engine:** `knack/knack/` and `knack/tool_type/` loaders with JSON Schemas, tool-type priority ordering, single-active-slot enforcement, non-breaking durability cost guards, 8 end reasons, and client-first break-speed drop guarding.
- **Built-in behaviours (`0.4.0`):**
  - `knack:ramp` — Break speed builds strictly while mining blocks, holds across a grace window, adds `block_bonus_ticks` per completed block, caps when worn, and renders a server-driven HUD bar.
  - `knack:burst` — Flat break-speed multiplier on activation (activation-only cost), followed by a player-bound cooldown.
  - *(Retired rhythm behaviour `knack:timed_strike` is archived in `suite/archive/tempo/`.)*
- **Rules, commands & tooling:** Six Heddle rule types, `/knack` commands (including `/knack end`), embedded schemas (`META-INF/knack/schemas/`), and KubeJS typings (`META-INF/knack/typings/knack.d.ts`).

## Documentation (`docs/`)

Start at the **[Knack Documentation Index](docs/index.md)**:
- [Behaviours & Java API](docs/behaviours.md) · [Knack & Tool Type Files](docs/knack-files.md)
- [Built-In: Ramp](docs/ramp.md) · [Built-In: Burst](docs/burst.md)
- [Heddle Rule Types](docs/rules.md) · [KubeJS Scripts](docs/scripts.md) · [Typings](docs/typings.md) · [Commands](docs/commands.md) · [Testing](docs/testing.md)
