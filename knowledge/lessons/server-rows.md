---
title: "Lessons: Writing Server Rows & Planted Faults"
summary: "Traps in writing a suite mod's own server rows, their stand-in players and the faults planted against them."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/*/testing/**
  - suite/*/src/main/java/**/test/**
  - suite/*/src/test/java/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
---

# Lessons: Writing Server Rows & Planted Faults

Loaded automatically when working on a suite mod's rows, faults or unit tests. How a run behaves is in [Suite & Headless Testing](suite-and-testing.md).

- **A row that takes its points from the code under test cannot catch that code:** Pollard's rows asked its own path source where the notch lies and then traced there, so a notch on the wrong side passed. Work the point out in the row, or let the row check what came of it. (2026-12-24)
- **A row that touches before it looks can end what it checks:** a touch on a target whose tree was gone made Stint look, and end the record, so "the work is over" passed with the code that ends it taken out. Look first, touch after. (2026-12-24)
- **A stand-in's blow is a weak one:** a `FakePlayer` never ticks, so its attack strength stays near 0. Set the base of `Attributes.ATTACK_SPEED` to 1024 for the blow, and back to 4. (2026-12-24)
- **Stint's hammer with nothing to strike ends a tick later, not at once:** it ends through a choreography of 0 ticks. A row that looks in the same tick sees the step still open. (2026-12-24)
- **A unit test that reads Stint's hammer settings needs the game's registries:** without them it fails with "Not bootstrapped", on GitHub first when nothing is built here. Call `SharedConstants.tryDetectVersion()` and `Bootstrap.bootStrap()` in `@BeforeAll`, with an empty `LoadingModList` before them (Pollard's `ShippedTest`). (2026-12-24)
