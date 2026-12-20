# Tendon

Standalone client-side procedural inverse-kinematics (IK) mod for NeoForge 1.21.1 (`tendon`, package `dev.acemagex.tendon`, version `0.3.1`, MIT).

Tendon fits animated creatures' feet (and front hands during quadruped sprints) to slabs, stairs, slopes, and ledges **after** animation playback without altering hitboxes, damage, or pathfinding.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265` (standalone — requires **no** other suite mod, Heddle included)
- **Optional:** GeckoLib `>= 4.9, < 5.0` (client hook; supports EntityJS GeckoLib creatures)

## What Tendon Provides

- **Pure Java IK solver & walker (`core/`):** Pelvic sink, two-bone leg/hand solving, planted-foot locking, step-up easing, arm folding around terrain obstacles, and slope lean with frame-memoized shader-pass safety.
- **Client runtime (`client/` & `compat/geckolib/client/`):** Data-driven creature configs (`assets/<ns>/tendon/<name>.json`), block-shape ground probing, `config/tendon-client.toml`, and client debug commands (`/tendon on|off`, `/tendon show on|off`, `/tendon record start|stop`, `/tendon cost`).
- **Pack tooling:** Embedded JSON Schema (`META-INF/tendon/schemas/creature.schema.json`) and plain JUnit gait/walk/run tests.

## Documentation (`docs/`)

Start at the **[Tendon Documentation Index](docs/index.md)**:
- [Architecture, IK Solver & Client Runtime](docs/architecture.md)
- [Data Formats: Creature Configs](docs/data-formats.md)
