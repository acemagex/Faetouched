---
type: Decision
title: 0003 Factories use Modular Machinery Reborn
description: MMR and MMR Create over Custom Machinery, for EMI support and kinetic power (superseded by 0013, 2026-11-20).
tags: [factories, emi, create]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:09Z }
sources:
  - id: mmr-changelog
    resource: https://modrinth.com/mod/modular-machinery-reborn/version/1.21.1-3.0.18
    title: MMR 1.21.1-3.0.18 changelog
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

> **Superseded on 2026-11-20 by [decision 0013](/decisions/0013-factories-use-mbd2.md):** factories use Multiblocked2, and MMR and MMR Create are disabled. MMR can't animate machines or give them more than a static model per status. The text below is kept as the record of the earlier choice.

# Context

[Factories](/systems/factories.md) need multiblocks with item, fluid and kinetic ports. Custom Machinery, with Custom Machinery Create, can do this but doesn't work with EMI. Its workaround, Too Many Recipe Viewers, would force several mod downgrades. Writing a Create addon in Java was the other option.

# Decision

Use [Modular Machinery Reborn](/archive/mods-legacy/modular-machinery-reborn.md) with the MMR Create addon. Custom Machinery, Custom Machinery Create and Too Many Recipe Viewers stay installed but disabled. (2026-10-28: all three have since been removed from the instance.)

# Consequences

- MMR's changelog includes EMI fixes, among them structure previews,[^mmr-changelog] so factory layouts can be shown in EMI.
- Factory tutorials can use PonderJS instead of a Java addon.
- MMR Create is at 0.1.1, so it's the least proven piece.

# Revisit if

- The first factory prototype needs something MMR can't express.
- MMR Create breaks on a Create update.

[^mmr-changelog]: Changelog entries for 1.21.1-3.0.18.
