---
title: "Stint KubeJS TypeScript Typings"
summary: "Using META-INF/stint/typings/stint.d.ts for KubeJS Stint/StintEvents autocomplete and automated signature verification."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/stint/typings/**
depends_on:
  - suite/stint/docs/architecture.md
---
# Stint's script typings (0.3.0: unchanged from 0.1.0)

`suite/stint/typings/stint.d.ts` declares what Stint's KubeJS plugin gives **server scripts**: the read-only global `Stint` (`recordAt(level, pos)`, `recordOf(entity)`, `byKey(level, identityKey)`, `count(level)`, each answering a `StintRecord` or null) and the event group `StintEvents` (`begun`, `stepResolved`, `completed`, `failed`, `ended`, each handed a `StintEvent`). It is a standalone file (no ProbeJS), also in the jar, byte for byte, at `META-INF/stint/typings/stint.d.ts` (B-161): reference it from the pack's `jsconfig.json` beside Heddle's, Qualia's and Knack's.

Scripts read records and never change them: a record changes only through a step type, a live mechanic, Stint's clean-up or a command.

`node tools/suite-typings.js` checks each declared interface against the Java class its `// java:` comment names (names, argument counts, and `boolean`, `number` and `string` types), then type-checks `tools/suite-typings-tsc/stint-uses.js`, a script using every member the way these pages describe.

0.2.0 adds nothing a script reads: the vein's step types are data, and the record a script reads (`StintRecord`) is unchanged, so the typings are 0.1.0's (checked by `node tools/suite-typings.js` against the 0.2.0 classes). 0.3.0 adds nothing a script reads either: the memory step and set_props' new settings are data (checked against the 0.3.0 classes).
