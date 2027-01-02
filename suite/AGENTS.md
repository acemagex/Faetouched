# Systems Suite — Agent Guide (`suite/`)

This directory is a single multi-project Gradle build (NeoForge 21.1.268, Java 21) producing standalone mods that work inside Faetouched *and* independently in other packs.

## Build & Verify

```bash
./gradlew build                   # Compile every mod + run plain JUnit tests (resolves optional deps from Modrinth Maven)
node ../tools/suite.js check      # Build + enforce all 8 architecture & bytecode rules on the jars
node ../tools/suite.js gradle :stint:test   # One Gradle task under a machine-wide build slot (use this over gradlew on the author's PC: gradlew waits neither for a slot nor for the author's game)
node ../tools/suite.js mutants    # Prove every rule check catches deliberate breaches (when a rule changes)
node ../tools/suite-schemas.js    # Validate JSON Schemas against pack data, doc examples, and negative fixtures
node ../tools/suite-typings.js    # Validate KubeJS .d.ts typings against Java sources and test scripts
```

A Gradle run alone doesn't apply the rules below: Gobo built and passed its tests twice while GitHub's build job refused its jar, for a library class that no entry in `SUITE_MODS` allows (2026-12-26). Run `check` before a push that names a new outside package.

## Non-Negotiable Architecture Rules (Enforced by `tools/suite.js check`)

1. **Public API boundary:** Public Java surface lives strictly under `dev.acemagex.<mod>.api`. Internal classes must never leak into `api` signatures.
2. **Mod isolation:** No suite mod may reference another suite mod's internals — only the `api` of a library it declares (`heddle`, or `stint` or `helve` where allowed), or of `qualia` or `instinct` as an optional mod (`SUITE_OPTIONAL`): from classes under `compat/<that mod>/` alone, listed under `optional` in its entry in `tools/suite.js`, declared `optional` in its `mods.toml` with a version range, compiled with `compileOnly project(':<that mod>')`. The mod must run without it, and it goes one way: no two mods list each other. `tendon` is standalone and names no suite mod.
3. **Zero pack coupling:** Never reference `faetouched:` or `faetouched_fixes` in any `suite/` class, resource, or data path. Pack content belongs in `minecraft/kubejs/data/faetouched/`.
4. **Server safety & optional compat:** Common code (packages without `.client.`) must never reference client-only classes. Code naming an optional mod (`kubejs`, `photon`, `geckolib`, `curios`, `jade`, `emi`) must live under `compat/<mod>/` and load only behind mod-presence hooks. Mixins are client-only; Cotter alone patches Create on the server, by [its rules](cotter/docs/grades.md#the-patches).
5. **Mixin targets & lang keys:** Every `@Mixin` target must exist in NeoForge's patched game classes (Cotter's: in Create's jar); every translation key referenced in code must exist in `en_us.json`.
6. **Bundled schemas & typings:** `schemas/**/*.schema.json` and `typings/<mod>.d.ts` are copied verbatim into `META-INF/<mod>/` at build time.
7. **Marked world behaviours (Rule 8):** Data keys and behaviours acted on in the world must be marked in `schemas/kinds.json` or `testing/behaviours.json`, and watched by a server test row. A planted fault is asked for only where the row guards items or saves ([How Much Is Tested](../knowledge/guides/testing/how-much-is-tested.md)).

## Rules No Check Enforces

The author's, 2026-12-30.

- **Every settings file gets a small test of its first start:** with no file there, the defaults are written, read back, and pass their own checks. A wrong default can stop the game at its very first start, with a crash report that blames another mod, and no server loads a client's settings. `WordsConfigTest` in Stint is the shortest example. Prove a new one once with a broken default.
- **No code from mods under a stricter licence than ours (MIT).** Their ideas may be learned from, where the licence allows reading. Code under MIT or Apache may be used with its notice. An exception, as [Gobo](gobo/README.md#licence) is, needs the author's yes.
- **A comment names a page by its path, `suite/<mod>/docs/<page>.md`,** and a page that is split or moved takes the comments with it: search the code for its old name. A comment that says only "the sketch" means the mod's design pages of before, in `knowledge/archive/suite-api-sketches/<mod>/`.

## Documentation Home

Each suite mod's **canonical technical documentation** lives inside `suite/<mod>/README.md` and `suite/<mod>/docs/` alongside its code and schemas. Do not duplicate API docs under `knowledge/technical/`; keep only thin pack-integration bridges in `knowledge/technical/suite-bridges/` and link to `suite/<mod>/docs/`.

## Testing Pitfall

Plain JUnit tests run without Minecraft bootstrap (`BuiltInRegistries` is uninitialized). Calling `DataComponentType.toString()`, loading `ServerLevel`, or parsing `ComponentSerialization.CODEC` with hover events poisons registries for the entire test JVM. Inject lookup helpers and use translation keys in unit tests.

## Codec Pitfall

`Codec.orElse(Consumer<String>, value)` falls back without ever running the consumer (nobody asks for the lazy message), so lost data leaves no log line. Decode with the strict codec, call `ifError` on the result yourself, then fall back: `GradeTable.CODEC` in Effluvia is the example, and its test checks that somebody was told.

## Saving Pitfall

- **What is saved with the world (`SavedData`) and what is saved with a chunk are written at different times:** creatures as their chunk unloads, `SavedData` only with the game's next save. After a crash the two disagree, so a thing that both know of is there twice or not at all. Write the `SavedData` at once where it matters (Instinct's `Guardians.now`), and say which of the two is right. (2026-12-30)
- **`EntityJoinLevelEvent` comes before the game asks whether that UUID is there already,** and another mod may still refuse the creature: whatever a mod noted for it as it joined must be taken back when `addFreshEntity` says false. (2026-12-30)
- **What a potion did to a creature's numbers is saved apart from the potion** (`attributes`): leave out `active_effects` alone, and it is slow for ever. (2026-12-30)
- **A kind of data file that the pack uses too names both folders in `"pack"` of `schemas/kinds.json`,** the mod's own and `minecraft/kubejs/data/faetouched/<mod>/<kind>`. `node tools/suite-schemas.js` reads only what is named there, and says OK to a broken file anywhere else: Anneal's list left out the pack's knee plate. Look at the count in its line: it has to rise with a new file. (2027-01-01)
