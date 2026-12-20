---
type: Mod
title: FancyMenu
description: Customizes Minecraft's menus.
resource: https://modrinth.com/mod/Wq5SjeWM
tags: [pack-tooling, utility]
mods: { fancymenu: "3.11.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/fancymenu_neoforge_3.11.0_MC_1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/fancymenu
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://github.com/Keksuccino/FancyMenu/blob/master/changelog.txt
    title: FancyMenu changelog, 3.10.0 and 3.11.0 entries, read 2026-11-26
files: [../../../minecraft/config/fancymenu/]
---

# What it adds

- Customizes Minecraft's menus.[^modrinth]
- The config folder holds layout, panorama, slideshow and theme subfolders, so menu layouts are stored there.[^meta]

# Role in the pack

No pack-specific role decided yet. No custom menu layouts are in use (2026-11-25): `minecraft/config/fancymenu/customization/`, where layouts are saved, is empty, `custom_gui_screens.txt` overrides no screen, and `customizablemenus.txt` lists only Drippy's overlay, with no layout. Only FancyMenu's default UI themes apply.

# Dependencies

- **Requires:** [Konkrete](/mods/konkrete.md), [Melody](/mods/melody.md).[^jar]
- **Required by:** [Drippy Loading Screen](/mods/drippyloadingscreen.md).[^meta]
- **Optional / integrates with:** [Drippy Loading Screen](/mods/drippyloadingscreen.md).[^jar]
- Bundles nothing since 3.11.0: it decodes and plays APNG and GIF textures itself, so animated-gif-lib and japng (or WaterMedia) are no longer needed.[^meta][^cl] 3.10 and 3.11 also added a Scrollable Area element, reworked decoration overlays and Markdown (existing layouts keep their look), and list variables.[^cl]

# Config

- [fancymenu/](../../../minecraft/config/fancymenu/), a folder with options.txt, customization, layout_editor, panoramas, slideshows and ui_themes

# Integration points

- None found. The optional dependency on Drippy Loading Screen only sets a minimum version (3.0.0); Drippy is the addon, built on FancyMenu, and the jar has no compat code for it.[^jar]
- Its other optional dependencies (`findme`, `rinku`, `fancy_entity_renderer`, `watermedia`) name mods that are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- None open.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `fancymenu`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^cl]: FancyMenu's `changelog.txt` on GitHub, entries for 3.10.0 and 3.11.0, read 2026-11-26.
