# The Systems Suite

A multi-project Gradle build (NeoForge `21.1.268`, Minecraft `1.21.1`, Gradle `9.2.1`, Java `21`, **MIT Licence**, but for [Gobo](gobo/README.md), which extends Photon's classes and is under GPL-3.0) producing standalone custom NeoForge mods; a mod that is still an empty shell says so below. Every mod is written to stand on its own without pack-specific content; all optional compile dependencies (KubeJS, Rhino, Photon, GeckoLib, LDLib2, Curios, Jade, EMI) resolve automatically from Modrinth Maven on any clean clone or CI runner.

## Mods in the Suite

| Mod | ID | Version | Depends On | Canonical Docs | Summary |
|---|---|---|---|---|---|
| [Heddle](heddle/README.md) | `heddle` | `0.39.0` | NeoForge (opt: KubeJS, Curios, Photon, GeckoLib, Multiblocked2, Sodium, Iris) | [heddle/docs/](heddle/docs/index.md) | Shared library: rule registries, mergers, `MadeEvent`, sync, medium, world actions, activities, claims, scenes, carving, outlines, layered effects, spell files played in Photon |
| [Qualia](qualia/README.md) | `qualia` | `0.15.0` | Heddle (opt: KubeJS, Jade, EMI) | [qualia/docs/](qualia/docs/index.md) | Data-driven named values on items, fluids, gases, and entities; carry rules, recipes, effects, client looks, unified display |
| [Knack](knack/README.md) | `knack` | `0.4.4` | Heddle (opt: KubeJS) | [knack/docs/](knack/docs/index.md) | Data-driven tool abilities (`knack:ramp`, `knack:burst`) with unused-right-click activation and player-bound runs/cooldowns |
| [Stint](stint/README.md) | `stint` | `0.33.0` | Heddle (opt: KubeJS) | [stint/docs/](stint/docs/index.md) | Shared library for physical world stints: records, sync, world clock, tiered ore veins, carving, tracing, linking sheets of rings, pattern editor, live sessions; golems, switched off as shipped |
| [Cantrip](cantrip/README.md) | `cantrip` | `0.27.0` | Heddle, Helve, LDLib2, Photon (opt: Jade, EMI, Instinct) | [cantrip/docs/](cantrip/docs/index.md) | Carved four-faced staff magic engine, enemy Kind/Type/Species resistances & break meters, held spells, a spellbook, a staff stand, a cutting block, an attuning stone and a reading stand worked by hand |
| [Lode](lode/README.md) | `lode` | `0.2.3` | Heddle | [lode/docs/](lode/docs/index.md) | Chunk-complete sealed ore vein generator, `LodeApi` chunk records, and data-attuned dowsing rods |
| [Trellis](trellis/README.md) | `trellis` | `0.7.1` | Heddle, Stint, Helve | [trellis/docs/](trellis/docs/index.md) | Stint-based live-session gardening on staked real-block plots: 11 tiers, crossbreeding, pests, weeds, party unlocks |
| [Tendon](tendon/README.md) | `tendon` | `0.3.2` | Standalone (opt: GeckoLib client) | [tendon/docs/](tendon/docs/index.md) | Client-side procedural foot/hand IK fitting animated creatures to slopes, stairs, slabs, and ledges |
| [Effluvia](effluvia/README.md) | `effluvia` | `0.1.0` | Heddle | [effluvia/docs/](effluvia/docs/index.md) | Being built: cloud blocks, saving, data files, and an engine with its reactions, which runs the gases whose clouds it made. A gas engine: clouds that drift, settle and react, block by block, with every gas and reaction read from data files. |
| [Instinct](instinct/README.md) | `instinct` | `0.41.0` | Heddle | [instinct/docs/](instinct/docs/index.md) | Minds for creatures: one checked file of states says what a creature senses, decides and does, with a reason in words for every change. The mind also runs without a game (`tools/instinct.js`) |
| [Hand and Hearth](handandhearth/README.md) | `handandhearth` | `0.10.0` | Heddle, Helve | [handandhearth/docs/](handandhearth/docs/index.md) | Being built: the core, its four kinds of block, scripts and viewers, with placeholder blocks. Blocks worked by hand and left to go on alone: stacks, slotted surfaces, vessels and process sites that keep going while nobody is near. |
| [Haft and Helm](haftandhelm/README.md) | `haftandhelm` | `0.7.0` | Heddle, Stint, Helve | [haftandhelm/docs/](haftandhelm/docs/index.md) | Tools and armour put together from pieces: item classes nothing uses up, whose parts wear through named states from data, show it, and are mended by hand or at a bench. |
| [Helve](helve/README.md) | `helve` | `0.8.0` | Heddle | [helve/docs/](helve/docs/index.md) | A library, used by Cantrip, Hand and Hearth and Trellis. Working things by hand: sockets, captions, controls and pages that live in the world, with no menu. |
| [Anneal](anneal/README.md) | `anneal` | `0.4.0` | Heddle, Stint (opt: Qualia) | [anneal/docs/](anneal/docs/index.md) | Smithing by colour: a hot piece that keeps its own heat, smelted at the bloomery and worked by hand at the forge hearth, the smith's anvil and the quench trough. One test blade |
| [Pollard](pollard/README.md) | `pollard` | `0.8.0` | Heddle, Stint, Dynamic Trees (opt: Qualia, Jade) | [pollard/docs/](pollard/docs/index.md) | Felling Dynamic Trees by hand: each tree leans and is drawn so, and a notch, a back cut and wedges put it down one of four ways, breaking the branches it falls on. The log it leaves is limbed, cut into lengths, carried or dragged away and split into staves, and its wood is better the better it was felled. Ordinary chopping stays. |
| [Nock](nock/README.md) | `nock` | `0.7.3` | Heddle, Stint | [nock/docs/](nock/docs/index.md) | Being built. Bow and arrow making by hand: a stave carved to a rough bow, which is drawn on a tillering stick, its bend read by eye and evened with a knife, then strung; how heavy and how even it is decides how it shoots. Arrows are put together from three parts and tapped true as they turn |
| [Cotter](cotter/README.md) | `cotter` | `0.3.0` | Heddle, Create (opt: Qualia) | [cotter/docs/](cotter/docs/index.md) | Being built: compatibility between the suite and Create. Grades through Create's machines, placed blocks' values on its contraptions, and gas from open pipe ends to Heddle's medium. Fans and nozzles are not built. |
| [Snag](snag/README.md) | `snag` | `0.1.1` | Standalone | [snag/docs/](snag/docs/index.md) | Client-side hitch recorder: says afterwards in plain words what stuttered and which mod caused it, and makes a table of what each mod costs |
| [Gobo](gobo/README.md) | `gobo` | `0.1.0` | Heddle, Photon, LDLib2 | [gobo/docs/](gobo/docs/index.md) | The spell editor, client only, **GPL-3.0**: Photon's own editor with a cast's moments, its gem and wood colours, and files as text that Heddle plays |
| [Dwindle](dwindle/README.md) | `dwindle` | `0.13.0` | Heddle (opt: Qualia, LambDynamicLights) | [dwindle/docs/](dwindle/docs/index.md) | Makes a player truly small, down to 1/32, anywhere: how a body walks, jumps, glides, climbs, reaches and sees follows its size, and every number can be tried while playing. In by a drink, back by a key from wherever one is; what a tiny body can't do is refused, creatures don't notice it, and it harms nobody larger. Tiny hands build with blocks of 1/16, furnish what they build and carve real blocks pixel by pixel, and a large one carries the house off as an item. |
| [Wicket](wicket/README.md) | `wicket` | `0.15.0` | Standalone | [wicket/docs/](wicket/docs/index.md) | Being built, off as shipped: the game starts in a castle to walk in instead of the title menu, on a server of its own that starts and ends with the game. A world chosen there shows live in its door and is walked into. The castle stands on a lake and is changed in the game |

*(Retired `knack:timed_strike` / Tempo code lives in `suite/archive/tempo/`.)*

## Building & Verification Commands

Run from the repository root (JDK 21 + Node.js 24+):

```bash
./suite/gradlew -p suite build        # Compile every mod + run all JUnit tests (clean clone / CI)
node tools/suite.js build             # Same via tools/suite.js, finding JDK 21 and stamping Suite-Source-Tree
node tools/suite.js check             # Build + enforce all 8 bytecode/architecture/schema rules below
node tools/suite.js check --no-build  # The same rules on the jars already built; refuses missing or stale ones (GitHub runs this)
node tools/suite.js mutants           # Prove every build rule bites against deliberate single-rule breaches
node tools/suite.js server --bare     # Load every mod on a bare dedicated server with only required deps
node tools/suite.js server            # Load beside pack mods on the headless test server
node tools/suite.js world-faults [--mod <id>] [--only <prefix>]   # Before a release, or --only a new row's fault: rows catch planted faults
node tools/suite-rows.js <mod> [--with <mod>] [--list <file>]     # All of one mod's server rows on a bare server, and those after a restart
node tools/suite.js staves [--data <dir>]                         # Run Cantrip's random-loadout balance audit
node tools/suite.js install           # Install stamped jars to main minecraft/mods/ and refresh modlist/mod-meta
node tools/suite.js remove            # Recycle suite jars from main minecraft/mods/
node tools/suite.js status            # Compare built jar stamps against the current source; of the installed jars it lists only the file names
node tools/suite-schemas.js           # Audit every JSON Schema, pack files, doc JSON examples, and negative fixtures
node tools/suite-typings.js           # Verify KubeJS .d.ts typings against Java classes and tsc compilation
```

*Is the installed jar the new one?* A rebuild keeps the jar's name, so compare the file itself with the built one.

*Note on JUnit tests:* Tests run in `build/test-run` without bootstrapping Minecraft registries. Avoid touching `BuiltInRegistries` or rich hover-event JSON codecs in plain tests (use injected registry callbacks and translation keys).

## The Eight Automated Build Rules (`tools/suite.js check`)

`check` inspects compiled jar constant pools and resources so reflection strings and descriptors cannot hide. When a rule has to change, change `suite.js` and say why; never work around a failing check.

1. **Public API surface:** Every class sits under `dev/acemagex/<mod>/`, `dev/acemagex/<mod>/api/package-info.class` exists, and `api` never references internal classes.
2. **Strict inter-mod isolation:** Standalone mods (`standalone: true`, e.g. Tendon) depend on zero suite mods. Other mods may depend only on `SUITE_LIBRARIES` (`heddle`, plus `stint` and `helve` where declared in `SUITE_MODS`; Heddle, Qualia and Knack never on `stint`, nor they or Stint on `helve`) and may reference **only** those libraries' `api` packages (`api.client` from client packages only). The one exception is `SUITE_OPTIONAL` (`qualia`, `instinct`): a mod that lists one under `optional` in `SUITE_MODS` may name its `api` from classes under its own `compat/<that mod>/`, declares it `optional` in `neoforge.mods.toml`, and runs without it. It goes one way: no two mods list each other. The check only shows that the workspace's version lies in a dependency's range: raise the low end by hand when a mod starts using a newer call. Version ranges must be satisfied by the workspace's versions.
3. **Zero pack namespace coupling:** No class, path, or resource may contain `faetouched:` or `faetouched_fixes`, and individual mod docs under `suite/<mod>/**` must stay pack-agnostic.
4. **Server safety & declared dependencies:** Common code never references client-only classes (Minecraft/NeoForge client, `api.client`, or the mod's own `client/` packages except `@Mod` entry dist-checks). Optional mod code stays strictly inside `compat/<opt>/` (reached via optional mod entrypoints or `META-INF/<mod>/{hooks,common-hooks}.properties`). Mixins stay strictly client-only, but for one mod that patches another on the server: Cotter, by [rules of its own](cotter/docs/grades.md#the-patches).
5. **Verified mixin targets:** `@Mixin` classes, method selectors, and `@At` targets are verified against NeoForge's patched game classes, and a called method also against its event bus (`tools/mixin-targets.js`), and Cotter's against Create's own jar (`tools/suite-patches.js`).
6. **Complete translation keys:** Every full literal `<mod>.<key>...` referenced in bytecode exists in `assets/<mod>/lang/en_us.json`. It can't see keys built at run time from a prefix: keep those in the language file by hand. `Component.translatable` takes only components, strings, numbers and booleans: development runs refuse anything else, and a released game breaks only when the text is sent or saved.
7. **Embedded schemas & typings:** Every jar ships byte-identical copies of `suite/<mod>/schemas/**/*.schema.json` under `META-INF/<mod>/schemas/` and `typings/<mod>.d.ts` under `META-INF/<mod>/typings/`.
8. **World rows:** Every world-acted data key (`schemas/kinds.json` `"world"`) and non-data behaviour (`testing/behaviours.json`) has a server row that watches it. `testing/world-faults.json` names the mod's rows file (`"commands"`), which GitHub's rows job runs, and its planted faults: a list that may be empty, since [only rows that guard items or saves need one](../knowledge/guides/testing/how-much-is-tested.md). `suite.js check` says what is missing only after a queued build; `worldProblems` (`tools/suite-world.js`) and `tableProblems` (`tools/suite.js`) say it at once, and each fault's and mutant's `from` text must stand once in its file.

Jars also embed `Suite-Source-Tree` (the git tree hash of `suite/`); `tools/testpack.js` refuses to release any jar whose stamp differs from the release commit.

## Gameplay Rules Shared Across Suite Mods

1. **Client-side right-click consumption:** Any mod consuming a right-click must return a consuming result on both client and server so Heddle does not fire `UnusedUseEvent`.
2. **Unused right-click priority:** Stint marks listen at `EventPriority.HIGH`, Knack at `NORMAL`.
3. **Activity priority bands:** `0–9` non-claiming activities, `10–19` Knack modes, `20–29` Stint sessions.
4. **Never mutate held stacks while mining** (except damage) — Minecraft resets block breaking on any other stack component change; keep running state in Heddle `PlayerData`.

## Adding a Mod or Command

- **New mod:** Run `node tools/suite-new.js <id> "<Name>" "<one-line description>"`. It writes a loading, empty mod that requires Heddle, and adds it to `suite/settings.gradle`, `SUITE_MODS` in `tools/suite.js` and the table above. Then run `node tools/gen-docs-index.js --write` and `node tools/suite.js check`. The entry is marked `notInstalled`, so the mod stays out of the game and the test pack until that mark is removed: once the mod has run in the full pack on a test server, and in a change of its own (the author's rule). Add other requirements to three places: the mod's `build.gradle`, its `neoforge.mods.toml` and its `SUITE_MODS` entry.
- **A build that reads something outside `suite/`:** Add its path to `BESIDE_SUITE` in `tools/suite.js`, because `world-faults` and `mutants` build copies of `suite/` in `local/temp`. Declare it with `inputs.files`, not `inputs.dir`, and have the test that reads it say when it is missing. `node tools/test-suite.js` fails while a path is not listed.
- **A mod's own lists:** put each new entry in the mod's own file, so branches of different mods never edit the same list. A file is made when it is first needed, and a pack system may have one too:
  - confirmed IDs: `reference/dumps/extra-ids-<mod>.txt`, with `# held by nothing: <what it is>` behind a name no registry holds
  - names the mod itself defines for data files (`modNames`): `tools/headless-test.d/<mod>.json`
  - refused schema examples: `tools/suite-schema-fixtures/manifest-<mod>.json`
  - a new test-world module: `TEST_WORLD_MODULES['<letters>'] = {...}` at the top of the mod's first test file, as `modules.js` writes them
- **New command:** Register every command root and literal in `visualizer/commands.json`, regenerate `COMMANDS.md` via `node tools/commands.js`, and verify with `node tools/commands.js --check`.
- **Schema doc examples:** Any fenced `json` block added under `suite/<mod>/docs/*.md` requires a `<!-- schema: <kind> -->` or `<!-- schema: none: <why> -->` comment directly above it (`tools/suite-schemas.js`).
