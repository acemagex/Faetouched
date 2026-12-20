---
title: "Heddle KubeJS TypeScript Typings"
summary: "Using META-INF/heddle/typings/heddle.d.ts for KubeJS editor autocomplete and automated Java signature verification."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/heddle/typings/**
depends_on:
  - suite/heddle/docs/scripts-rules.md
---
# Script typings

Heddle's source holds a standalone TypeScript declaration file for its KubeJS script objects in its `typings/` folder, so an editor such as VS Code can give completion, hover descriptions and parameter-count checks while you write KubeJS scripts. The jar also carries it, byte for byte, at `META-INF/heddle/typings/heddle.d.ts` (B-161): take it from the jar you run, or from the source.

| File | Covers |
|---|---|
| [`typings/heddle.d.ts`](../typings/heddle.d.ts) | `Heddle` (server scripts, since 0.4.0), `HeddleEvents` (`registerTypes`, `medium`), their event objects, and the Heddle API types scripts handle (`RuleContext`, `RuleContext.Builder`, `Outputs`, `Outputs.Builder`, `Subject`, `Condition`, `Quantity`, `Outcome`, `Verdict`); since 0.7.0 `Heddle.actions`, `Heddle.activities`, `Heddle.playerData` and what they answer (`BreakResult`'s and `Charge`'s cases, `ActivityView`, `ActivityAnchor`) |

## Using the typings in VS Code

Copy `heddle.d.ts` (and, if your pack also uses Qualia, `qualia.d.ts` from `suite/qualia/typings/`) into a folder beside your scripts, such as `kubejs/typings/`. Then place a `jsconfig.json` in `kubejs/` (beside `server_scripts/`, `startup_scripts/` and `client_scripts/`):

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

Both files stand alone and merge cleanly when included together in one `jsconfig.json`. If your pack uses Heddle without Qualia, drop `"typings/qualia.d.ts"` from `include`.

- **`"strict": false` is needed with TypeScript 7**, which turns strict mode on when a config does not say: without it every untyped callback parameter in a script is an error (`TS7006`; 624 of them over this pack's test-world scripts with TypeScript 7.0.2, B-120). `"strictNullChecks": true` keeps the one strict check that pays here: it flags a call that may give `null` used without a check (`Heddle.reason(...)`, `Qualia.quale(...)`).
- **Expect red underlines that are not Heddle's:** KubeJS's own globals (`ServerEvents`, `Item`, `Fluid`, `Platform`, `console`) are not declared, and the minimal vanilla shapes (below) declare only a few members, so `pos.getX()` or `level.getBlockState(...)` are flagged too. For completion and hover docs without them, set `"checkJs": false`, or add `// @ts-check` only at the top of the scripts you want checked.

You can run the same check outside the editor with a TypeScript compiler, `tsc -p kubejs/jsconfig.json`.

**With ProbeJS:** `heddle.d.ts` declares minimal opaque interfaces for the vanilla Minecraft, NeoForge, Gson and Java types its signatures mention (`Level`, `ItemStack`, `FluidStack`, `BlockPos`, `Entity`, `JavaOptional`, and so on) at the top of the file so it needs no other typings. If your pack uses ProbeJS (or another full typings generator), delete that top section from your copy so ProbeJS's own declarations take over.

## What they cover, and what they do not

- **Covered:** the `Heddle` and `HeddleEvents` globals (server scripts only), every script-visible method and overload on `ScriptRules`, `RegisterTypesKubeEvent`, `MediumKubeEvent`, `ScriptMedium.Builder`, `RuleContext`, `RuleContext.Builder`, `Outputs`, `Outputs.Builder`, `Subject`, `Condition`, `Quantity`, `Outcome` and `Verdict`; since 0.7.0 `Heddle.actions` (`ScriptActions`), `Heddle.activities` (`ScriptActivities`), `Heddle.playerData`, and what they answer (`BreakResult`'s and `Charge`'s cases, `ActivityView`, `ActivityAnchor`); callback signatures for `registerTypes` and `medium`, and hover documentation.
- **Not covered:**
  - `UnusedUseEvent`, reached through KubeJS's own `NativeEvents.onEvent` (its callback's argument is untyped here).
  - Vanilla Minecraft, NeoForge, KubeJS (`ServerEvents`, `Item`, `Fluid`, `Platform`) or other mods' full APIs beyond the minimal opaque shapes at the top of the file.
  - Which script folder a file sits in: `Heddle` and `HeddleEvents` exist only in `server_scripts/`, not in `startup_scripts/` or `client_scripts/`, even when one `jsconfig.json` includes all three folders. Guard with `if (typeof Heddle !== 'undefined')` if a script may run without Heddle.
  - Runtime checks: whether a rule JSON object is valid against Heddle's rule schemas (see [editor schemas](schemas.md)), whether a script type's ID obeys the namespace rule, or whether a server is running yet (`Heddle.isReady()`).
  - Rhino's overload choices. The conversions the typings rely on were read in KubeJS 2101.7 and Rhino 2101.2.8 and checked on a headless server (B-120): a position may be `[x, y, z]`, a block state text, a script function goes wherever Java takes a one-method interface, and `null` clears a setter. A value one of KubeJS's own converters refuses (a position, a block state, a stack) throws KubeJS's `KubeRuntimeException`, which a script's own `try`/`catch` does not catch (seen for a position given as text and a state string naming no block, in the same check; Rhino 2101.2.8 hands a script `catch` only its own errors); only `finally` blocks run. Rhino's own refusals ("Cannot convert ... to ...") are caught.
  - Wrong values passed where a minimal vanilla shape is expected: an empty shape such as `BlockState {}` accepts any value in TypeScript, and so does any type that includes one: `HeddleBlockStateInput` (`BlockState | string`) lets `.block(42)` through. Of Heddle's own input types, the position and stack inputs (`HeddleBlockPosInput`, `HeddleItemStackInput`, `HeddleFluidStackInput`) refuse wrong values, since their shapes have members; the block state input does not.

## For maintainers

`tools/suite-typings.js` lives in this pack's `tools/` folder for maintaining Heddle and Qualia, not for pack makers. From the repository root:

```text
node tools/suite-typings.js
```

Every non-opaque interface in `heddle.d.ts` carries a `// java: <fully.qualified.ClassName>` comment directly above it. The check reads each mapped Java class, compares every script-visible method, overload and field against the `.d.ts` (honouring `@HideFromJS` and `@RemapForJS`, refusing unreadable headers with exit 2), checks that every Java `boolean`, number and `String` parameter, return and bean property is declared as `boolean`, `number` or `string` there (after type aliases are expanded; other Java types are left to the compiler and the reader), checks every `Heddle.<name>(...)` and `HeddleEvents.<name>(...)` call in the test world's scripts by name and argument count (direct members only: a call through a field, `Heddle.actions.breakBlock(...)`, is left to the compile step's fixtures), and runs the negative fixtures in `tools/suite-typings-fixtures/`. Then it compiles both typings files with TypeScript (`--strict`) together with the scripts in `tools/suite-typings-tsc/`: one that uses the objects as the test world does must type-check, and each deliberately wrong one must be refused with the error code its first line names. The compiler is the pack visualizer's (`visualizer/node_modules`); `--no-tsc` skips that step, and says so.
