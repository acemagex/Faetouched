---
title: "Qualia KubeJS TypeScript Typings"
summary: "Using META-INF/qualia/typings/qualia.d.ts for KubeJS editor autocomplete and automated signature verification."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/qualia/typings/**
depends_on:
  - suite/qualia/docs/scripts.md
---
# Script typings

Qualia's source holds a standalone TypeScript declaration file for its KubeJS script objects in its `typings/` folder, so an editor such as VS Code can give completion, hover descriptions and parameter-count checks while you write KubeJS scripts. The jar also carries it, byte for byte, at `META-INF/qualia/typings/qualia.d.ts` (B-161): take it from the jar you run, or from the source.

| File | Covers |
|---|---|
| [`typings/qualia.d.ts`](../typings/qualia.d.ts) | `Qualia` (both the full server-script `QualiaServerBinding` and the smaller startup/client `QualiaReadBinding` added in 0.6.0), `QualiaEvents` (`entityChanged`), `QualiaEntityChangedEvent`, and the Qualia API types returned by `Qualia.quale(id)` (`Quale`, `Shape`, `Carrier`, `Band`, `BandRange`, `Combining`, `DeathRule`, `Portion`) |

## Using the typings in VS Code

Copy `qualia.d.ts` (and, if your pack also calls Heddle from scripts, `heddle.d.ts` from `suite/heddle/typings/`) into a folder beside your scripts, such as `kubejs/typings/`. Then place a `jsconfig.json` in `kubejs/` (beside `server_scripts/`, `startup_scripts/` and `client_scripts/`):

<!-- schema: none: a jsconfig.json for VS Code -->
```json
{
  "compilerOptions": {
    "target": "ES2020",
    "lib": ["ES2020"],
    "checkJs": true,
    "allowJs": true,
    "noEmit": true,
    "strict": false,
    "strictNullChecks": true
  },
  "include": [
    "typings/heddle.d.ts",
    "typings/qualia.d.ts",
    "server_scripts/**/*.js",
    "startup_scripts/**/*.js",
    "client_scripts/**/*.js"
  ]
}
```

Both files stand alone and merge cleanly when included together in one `jsconfig.json`. If your pack uses Qualia without Heddle, drop `"typings/heddle.d.ts"` from `include`.

- **`"strict": false` is needed with TypeScript 7**, which turns strict mode on when a config does not say: without it every untyped callback parameter in a script is an error (`TS7006`; 624 of them over this pack's test-world scripts with TypeScript 7.0.2, B-120). `"strictNullChecks": true` keeps the one strict check that pays here: it flags a call that may give `null` used without a check (`Qualia.quale(...)`, `Heddle.reason(...)`).
- **Expect red underlines that are not Qualia's:** KubeJS's own globals (`ServerEvents`, `StartupEvents`, `Item`, `Fluid`, `Platform`, `console`) are not declared, and the minimal vanilla shapes (below) declare only a few members, so `pos.getX()` or `entity.getEntityType()` are flagged too. For completion and hover docs without them, set `"checkJs": false`, or add `// @ts-check` only at the top of the scripts you want checked.

You can run the same check outside the editor with a TypeScript compiler, `tsc -p kubejs/jsconfig.json`.

**Server vs. startup/client `Qualia`:** in KubeJS, `server_scripts/` gets the full `QualiaServerBinding` (all reads, writes, `carry`, `breed`, `spawned`, `refreshEffects`, `lines` and recipe ingredients, with no `recoloured`), whereas `startup_scripts/` and `client_scripts/` get the smaller read-only `QualiaReadBinding` (`read`, `written`, `isStored`, `test` and `recoloured`). `qualia.d.ts` declares both interfaces separately and types the global `Qualia` as `QualiaServerBinding & QualiaReadBinding` so a single `jsconfig.json` covering all three folders works without false errors; each member's hover doc says which script type provides it.

**With ProbeJS:** `qualia.d.ts` declares minimal opaque interfaces for the vanilla Minecraft, NeoForge, Gson, Mojang and Java types its signatures mention (`ItemStack`, `FluidStack`, `Entity`, `Player`, `Level`, `Ingredient`, `FluidIngredient`, `SizedFluidIngredient`, `JavaOptional`, and so on) at the top of the file so it needs no other typings. If your pack uses ProbeJS (or another full typings generator), delete that top section from your copy so ProbeJS's own declarations take over.

## What they cover, and what they do not

- **Covered:** `Qualia` (server and startup/client bindings), `QualiaEvents.entityChanged` and its Rhino bean properties (`event.entity`, `event.quale`, `event.oldValue`, `event.newValue`, `event.wasStored`, `event.isStored`) plus Java getters, options shapes for `breed`, `spawned` and recipe ingredient requirements, every script-visible method on `Quale`, `Shape`, `Carrier`, `Band`, `BandRange`, `Combining`, `DeathRule` and `Portion`, and hover documentation.
- **Not covered:**
  - Vanilla Minecraft, NeoForge, KubeJS (`ServerEvents`, `ClientEvents`, `StartupEvents`, `Item`, `Fluid`, `Platform`) or other mods' full APIs beyond the minimal opaque shapes at the top of the file.
  - Enforcing the split between `server_scripts/` and `startup_scripts/`/`client_scripts/` inside a single shared `jsconfig.json` (for example, calling `Qualia.set` in a client script or `Qualia.recoloured` in a server script is noted on hover rather than blocked when one `jsconfig.json` spans all folders). Guard with `if (typeof Qualia !== 'undefined')` if a script may run without Qualia.
  - Runtime checks: whether a quale ID is declared, whether a quale lists that carrier kind, whether a written value or test name fits the quale's shape, or whether a carry rule exists for a target (see [editor schemas](schemas.md) for data files).
  - Rhino's overload choices. The conversions `QualiaShape` relies on were read in KubeJS 2101.7 and Rhino 2101.2.8, and run on a headless server (B-120): `parse` took `70`, `'fair'` and `['a', 'b']`, `test` and `write` took numbers (`'at_least', 50`; `'replace', 30`), and `combine` took a script array of objects (`[{ value: 80, amount: 1 }]`) and an object for its combine rule (`{ rule: 'weighted', minShare: 0 }`). A script object as JSON was read in `JsonUtils.of`, not run. A value KubeJS's JSON converter refuses (given to `parse`, `test` or `write`) throws KubeJS's `KubeRuntimeException`, which a script's own `try`/`catch` does not catch (seen for a level object given to `parse`, in the same check); only `finally` blocks run. Rhino's own refusals are caught: a bad portion list given to `combine` threw "Cannot convert ... to Portion", and the script caught it.
  - Wrong values passed where a minimal vanilla shape is expected: an empty shape such as `JsonElement {}` accepts any value in TypeScript, and so does any type that includes one: `QualiaJsonInput`, which `parse`, `test` and `write` take, lets an entity or a function through, though KubeJS refuses them when the script runs.

## For maintainers

`tools/suite-typings.js` lives in this pack's `tools/` folder for maintaining Heddle and Qualia, not for pack makers. From the repository root:

```text
node tools/suite-typings.js
```

Every non-opaque interface in `qualia.d.ts` carries a `// java: <fully.qualified.ClassName>` comment directly above it. The check reads each mapped Java class, compares every script-visible method, overload, bean property and field against the `.d.ts` (honouring `@HideFromJS` and `@RemapForJS`, refusing unreadable headers with exit 2), checks every `Qualia.<name>(...)` and `QualiaEvents.<name>(...)` call in the pack's test-world, startup and client scripts against the matching binding (`QualiaServerBinding` on the server, `QualiaReadBinding` in startup and client scripts) by name and argument count, checks that every Java `boolean`, number and `String` parameter, return and bean property is declared as `boolean`, `number` or `string` (after type aliases are expanded; other Java types are left to the compiler and the reader), and runs the negative fixtures in `tools/suite-typings-fixtures/`. Then it compiles both typings files with TypeScript (`--strict`) together with the scripts in `tools/suite-typings-tsc/`: one that uses the objects as the test world does must type-check, and each deliberately wrong one must be refused with the error code its first line names. The compiler is the pack visualizer's (`visualizer/node_modules`); `--no-tsc` skips that step, and says so.
