# Faetouched Fixes

Targeted runtime compatibility and performance patches for the Faetouched NeoForge 1.21.1 modpack (`faetouched_fixes`, package `net.faetouched.fixes`, version `1.44.0`, [MIT](../LICENSE); the Immersive Portals parts are adapted from Apache-2.0 code, see [the notice](src/main/resources/META-INF/licenses/immersive_portals.txt)).

Each fix arms **only** when every target mod it declares is loaded at a tested version, logs `Fix <id> armed` or `Fix <id> skipped (<reason>)` at startup, and can be toggled off via `config/faetouched_fixes.properties` or `-Dfaetouched.fixes.<id>=false`.

## Documentation (`fixes/docs/`)

- [Fixes Documentation Index](docs/index.md) — all pages, by what they are about
- [Status of Every Fix](docs/status.md) — all 72 declared fixes (61 active, 8 for Immersive Portals only, 1 dormant OpenCL, 2 parked)
- [Architecture & Gate Rules](docs/architecture.md) — `FixGate`, `FixesConfig`, `-D` switches, verify mode, Mixin extensions, and upstream reporting policy
- [Runtime & UI Fixes](docs/runtime-and-ui.md) — The lock and check for Create's items, Caelus, Registrate/Azimuth, EMI/EMI++, AttributeSetter, Citadel, Zombie Awareness, Common Network, and Mixin signature repair
- [Fixes for Lost Items](docs/item-losses.md) — Biomes O' Plenty's boats, packages sent to a Bulk Fermenter, and how to show a loss on a server
- [NeoForge's Cancelled Hits](docs/cancelled-hits.md) — hits that a mod cancels no longer stay in the creature's memory
- [Creative Tabs Built Faster](docs/item-groups.md) — NeoForge's two log lines for every mod that no log takes
- [Immersive Portals Fixes](docs/immersive-portals.md) — Immersive Portals 6.0.7 beside Sodium 0.8, Flywheel, Entity Culling, BadOptimizations, Unium and Photon
- [Flywheel's Helper Threads](docs/flywheel-helpers.md) — a higher priority for them against hitches, and `/flywheel_helpers` to compare
- [Small Players](docs/small-players.md) — Iris' shaders, Amendments' swimming, wall jumps, wings, gliders and jetpacks for players of a small size, and building tools that are not for them
- [How Fast One Flies](docs/flight-speed.md) — a slower pace and a limit for every glide, and what a server checks
- [Worldgen, Unium & C2ME Fixes](docs/worldgen-and-c2me.md) — Lithostitched parameter order, Unium Dynamic Trees previews, Structurify's height cache, C2ME OpenCL translators, and 2 parked worldgen fixes
- [World Preview](docs/world-preview.md) — its map shows the land that a seed gives, for every seed, and leaves a running world alone
- [Less Memory Asked For](docs/less-memory.md) — Lithostitched's biome lookup and juxtui's check for its full version, without asking Java for memory each time
- [Closed Worlds Leave Memory](docs/closed-worlds.md) — Rhino, Fabric's networking, Connectivity, What Are They Up To and Alex's Caves let go of a world the player has left; who else holds one
- [Development, Building & Testing](docs/development.md) — Adding fixes, shell-jar compilation, `node tools/fixes.js`, headless/Java 25 testing, and packwiz stamping

## Quick Build

```bash
./fixes/gradlew -p fixes build   # Compile + run JUnit tests (JDK 21, zero local Prism jars needed)
node tools/fixes.js check        # Build, test, verify jar metadata/mixins/stamp and Modrinth pins
node tools/fixes.js install      # Copy stamped jar into minecraft/mods/ on main and refresh modlist
```
