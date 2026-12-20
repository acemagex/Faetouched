---
title: "Knack KubeJS TypeScript Typings"
summary: "Using META-INF/knack/typings/knack.d.ts for editor autocomplete and automated signature checks."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/knack/typings/**
depends_on:
  - suite/knack/docs/scripts.md
---
# Script typings

`suite/knack/typings/knack.d.ts` declares `Knack` and `KnackEvents` for an editor's type checking of KubeJS server scripts. It is a standalone file (no ProbeJS), also in the jar, byte for byte, at `META-INF/knack/typings/knack.d.ts` (B-161): add it to your pack's `jsconfig.json` beside Heddle's and Qualia's, for example `"include": ["server_scripts/**/*.js", "../../suite/heddle/typings/heddle.d.ts", "../../suite/knack/typings/knack.d.ts"]`. Its top section declares minimal shapes of a few game and Java types (`Entity`, `Player`, `ItemStack`, `Component`, `JavaList`); a pack that uses ProbeJS may delete that section.

`node tools/suite-typings.js` checks it against the Java classes behind it (`compat/kubejs/`: names, argument counts, and simple types), against the test world's scripts (from module K on), and compiles it with TypeScript together with `tools/suite-typings-tsc/knack-uses.js` (which must type-check) and `bad-knack-cancel.js` (which must be refused: the activation event has no `cancel`).
