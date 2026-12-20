---
title: "0003 Factories Use Modular Machinery Reborn"
summary: "Superseded 2026-11-20 by ADR 0013: originally picked Modular Machinery Reborn + MMR Create over Custom Machinery for EMI and kinetic ports."
kind: decision
status: superseded
superseded_by: knowledge/decisions/0013-factories-use-mbd2.md
updated: 2026-12-20
---

# 0003 Factories Use Modular Machinery Reborn

> **Superseded on 2026-11-20 by [ADR 0013](../../decisions/0013-factories-use-mbd2.md):** Factories now use Multiblocked2 (with interactive/unloaded blocks in planned Hand and Hearth), and MMR / MMR Create are disabled because MMR cannot animate machines beyond static status models. Kept in `knowledge/archive/decisions/` as historical record.

## Context

Factory multiblocks needed item, fluid, and Create kinetic ports with EMI recipe visibility. Custom Machinery lacked EMI support (and Too Many Recipe Viewers required mod downgrades).

## Decision

Adopt Modular Machinery Reborn with MMR Create (settled 2026-10-09), removing Custom Machinery, Custom Machinery Create, and Too Many Recipe Viewers, and using PonderJS for tutorials.

## Consequences

- Provided initial EMI structure previews, but static-only controller rendering proved insufficient once animated state-driven factory frames were designed (triggering [ADR 0013](../../decisions/0013-factories-use-mbd2.md)).

## Sources

- Original v1 snapshot: [archive/decisions-v1/0003-factories-use-mmr.md](../decisions-v1/0003-factories-use-mmr.md).
