---
type: Mod
title: Yukami's Sophisticated Backpack Tab
description: Client-side mod that adds the equipped Sophisticated Backpack as a tab on inventory screens.
resource: https://modrinth.com/mod/bibWUguy
tags: [storage-inventory, management, storage, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/yukamibackpacktab-1.21.1-2.1.1-neoforge.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yukamis-sophisticated-backpack-tab
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/bibWUguy
    title: Modrinth project page text (API body field), fetched 2026-10-10
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-10-08_11.35.23-client.txt
    title: Crash report crash-2026-10-08_11.35.23-client.txt (not in git)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
files: [../../../minecraft/config/yukamibackpacktab/screen_offsets.json, ../../../minecraft/config/yukamibackpacktab-client.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 2.1.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Lets players swap between any GUI and their equipped backpack, and move items between the tabs.[^page]
- Works with most blocks that have an interface; the tab position can be changed in the config or with an in-game editor key (F9 by default).[^page]
- Client-side; it needs Sophisticated Backpacks and Sophisticated Core.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md), [Sophisticated Core](/mods/sophisticatedcore.md).[^meta]

# Config

- [yukamibackpacktab/screen_offsets.json](../../../minecraft/config/yukamibackpacktab/screen_offsets.json) - Tab offsets per GUI, edited with the in-game editor.
- [yukamibackpacktab-client.toml](../../../minecraft/config/yukamibackpacktab-client.toml) - Client settings, including tab positions.

# Why it's disabled

Reason not recorded. No log entry, decision, note or commit message explains it; the jar is disabled in the mod list. It was already disabled when the project's history begins (the first commit, 2026-10-09).[^history] The client crash it caused the day before, on 2026-10-08 (see Open questions), is a likely cause, but nothing records that it was the reason.[^crash]

# Open questions

- Why is it disabled? Reason not recorded; was it the 2026-10-08 crash below? Confirm with the author.
- `NoSuchMethodError`: the tab's `TabManager.getEquippedBackpackTab` called Sophisticated Backpacks' `PlayerInventoryProvider.runOnBackpacks`, which the Sophisticated Backpacks of that time did not have. Not possible with the current mod list while the mod stays disabled.[^crash]

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^crash]: `minecraft/crash-reports/crash-2026-10-08_11.35.23-client.txt`, read 2026-11-03.
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
