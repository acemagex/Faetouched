# Faetouched Fixes

Targeted runtime compatibility and performance patches for the Faetouched NeoForge 1.21.1 modpack (`faetouched_fixes`, package `net.faetouched.fixes`, version `1.17.0`, [MIT](../LICENSE)).

Each fix arms **only** when every target mod it declares is loaded at a tested version, logs `Fix <id> armed` or `Fix <id> skipped (<reason>)` at startup, and can be toggled off via `config/faetouched_fixes.properties` or `-Dfaetouched.fixes.<id>=false`.

## Documentation (`fixes/docs/`)

- [Fixes Documentation Index](docs/index.md) — Status matrix of all 14 declared fixes (10 active, 1 dormant OpenCL, 3 parked) plus 2 retired in `1.17.0`
- [Architecture & Gate Rules](docs/architecture.md) — `FixGate`, `FixesConfig`, `-D` switches, verify mode, Mixin extensions, and upstream reporting policy
- [Runtime & UI Fixes](docs/runtime-and-ui.md) — Caelus, Registrate/Azimuth, EMI/EMI++, AttributeSetter, Citadel, Zombie Awareness, Common Network, and Mixin signature repair
- [Worldgen, Unium & C2ME Fixes](docs/worldgen-and-c2me.md) — Lithostitched parameter order, Unium Dynamic Trees previews, C2ME OpenCL translators, and 3 parked worldgen fixes
- [Development, Building & Testing](docs/development.md) — Adding fixes, shell-jar compilation, `node tools/fixes.js`, headless/Java 25 testing, and packwiz stamping

## Quick Build

```bash
./fixes/gradlew -p fixes build   # Compile + run JUnit tests (JDK 21, zero local Prism jars needed)
node tools/fixes.js check        # Build, test, verify jar metadata/mixins/stamp and Modrinth pins
node tools/fixes.js install      # Copy stamped jar into minecraft/mods/ on main and refresh modlist
```
