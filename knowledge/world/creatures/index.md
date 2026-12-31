---
title: Creatures
summary: Pack mob roster, territorial boss Guardians, EntityJS custom mob engineering, The Leshy spec & Tendon IK rig, and folklore creature candidates.
kind: router
status: active
updated: 2026-12-30
depends_on:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
  - suite/tendon/docs/index.md
relates_to:
  - knowledge/world/index.md
  - knowledge/world/folklore/index.md
  - knowledge/guides/cascadeur/index.md
  - knowledge/guides/blockbench/index.md
---

# Creatures

Covers all living mobs in Faetouched: curated third-party mob mods, territorial boss Guardians, how custom mobs are built on EntityJS + GeckoLib + Tendon, and the pack's flagship custom creature (`faetouched:leshy`).

## Invariants

- **Every custom mob is mechanically engaging, never a new model on zombie behaviour** (the author's rule). The [6-point checklist](custom-mob-engineering.md#the-6-point-engagement-checklist) is our own test for it: a guide, not the author's wording.
- **EntityJS + Scripts backed by custom `suite/` mods (author call, 2026-12-19):** Each custom mob is built with EntityJS 1.5.x + KubeJS scripts (borrowed mod goals, flagged `CustomGoal`s or an Instinct tree, fight logic) while utilizing the pack's custom standalone Java mods (such as [Tendon](../../../suite/tendon/docs/index.md) for IK and [Instinct](../../../suite/instinct/docs/index.md) for what a creature decides and does).
- **New movement kinds come in order:** packs and swarms, then walls and ceilings, then segmented bodies (author call, 2026-12-17). Block-burrowing movers stay out of scope (author call, 2026-11-23).
- **Folklore names & open global traditions:** Custom creatures keep recognizable folklore names and may draw from any global tradition (author call, 2026-12-16).
- **Bosses are territorial Area Guardians:** Boss/miniboss mobs lock block editing in their territory until defeated ([Guardians](guardians.md)).

- **The author's own cast comes first:** the notes of 2026-12-14 ([word for word](../../../reference/research/2026-12-14-author-cast-and-places.md)) win where a list here differs.

## Topic Leaves

| File | Kind | Read when you need... |
|---|---|---|
| [Roster & Spawns](roster-and-spawns.md) | spec | 272-mob breakdown by mod, Twilight curation boundaries, which mob mods have left, and B-022 spawn tasks |
| [Territorial Guardians](guardians.md) | spec | Boss/miniboss territory protection, depth caps, tree-felling, chunk persistence, and regen rules (B-227) |
| [Wards](wards.md) | spec | The block that keeps chosen creatures from spawning around it: tokens, what it refuses, how it works, what it costs |
| [Custom Mob Engineering](custom-mob-engineering.md) | reference | EntityJS 1.5.x API, flagged script goals, borrowable mod goals/navigators/projectiles, `createCustom` bases, and the 21-archetype mechanics menu |
| [The Leshy: Design & Locomotion](leshy-design.md) | spec | `faetouched:leshy` gaits, speeds, pace transitions, pose-adaptive hitbox, leap plan, fight moves, sensing, and export pipeline |
| [The Leshy: Rig, IK & Tests](leshy-rig-and-ik.md) | reference | Exact skeleton bone pivots, palm/sole gait windows, glowmask blending, Tendon IK contract, and `M1`–`M3` test suite |
| [Hunting Together](hunting-together.md) | spec | Packs: who strikes and when, what the others do, howls and disorder, and the placeholder hound |
| [The Sheerie](sheerie.md) | proposal | The second creature on Instinct, a floating bog light that leads travellers: what the author decided, what it does, what is built, tests and art |
| [The Sheerie in a Jar](sheerie-jar.md) | proposal | Catching one in the glass jar of Supplementaries: what the jar does, what the pack adds, what the author decided, its test |
| [Creature Candidates](candidates.md) | proposal | Priority shortlist by pack role, plotline cast folklore models, implementation costs, and open creature questions |
