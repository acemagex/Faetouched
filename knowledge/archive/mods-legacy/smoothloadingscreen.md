---
type: Mod
title: Smooth Loading Screen
description: Captures a panorama of a world on leaving it and shows it while that world loads, for a smooth hand-over into the game.
resource: https://modrinth.com/mod/LkxC6kKT
tags: [visuals-audio, decoration]
mods: { smoothloadingscreen: "1.1.3+1.21.1" }
integrates: [fancymenu, iris, sodium]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/smoothloadingscreen-1.1.0+1.21.1-neoforge.jar
    title: Installed jar and the JuxtUI Core jar nested in it, mods files, mixin configs, access transformer, language file, class list and plugin string constants, read 2026-11-28
  - id: modrinth
    resource: https://modrinth.com/mod/smooth-loading-screen
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/LkxC6kKT
    title: Modrinth project page body, read 2026-11-28
  - id: log
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-28 00:58 (not in git)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

By TechyTechster; client only; "No License" in the jar and All Rights Reserved on Modrinth.[^jar][^modrinth] By its mod page it captures a panorama of your world when you leave it, so joining again goes smoothly from the loading screen into the world; the author develops it alongside a larger interface mod, JuxtUI, and it receives that mod's changes.[^modrinth-page] No items, blocks or entities.

What the jar holds (nothing below has been seen on screen):[^jar]

- **The outer jar has no code:** three shaders, a language file, widget textures and an icon. The mod itself is a nested jar, **JuxtUI Core 1.4.0** ("JuxtUI Shared Implementation"), which carries **two more mod IDs: `juxtui_core` and `fasterscreenshots`** (Faster Screenshots 0.1.0). The log names all three IDs (its mod list shows `smoothloadingscreen` and `juxtui_core`); the pack's mod list has only the outer mod, since it lists files.[^log]
- **Settings,** by the language file: loading bar and progress text on or off, the bar's colour, how long the world preview holds, the title screen's background (the last world's panorama or the default one) and its rotation speed, and a startup intro with a mask shape (diamond, circle, square, wipe). The settings code names `smoothloadingscreen.json` and `last-panorama.txt`.
- **Faster Screenshots** comes along unasked: three client mixins (`screenshotlab`) that take over how screenshots are captured and saved.
- **Mixins:** five hooks of its own (the connect screen, server and world list entries, the title screen, the screen panorama) plus the loading-screen part of JuxtUI's interface mixins. JuxtUI Core's mixin file lists about 180 client mixins on vanilla screens (inventory, recipe book, options, HUD, title screen) and 12 on container menus; mixin plugins choose which apply, by game version and installed mods. The plugin for this mod names about 30 itself (the level-loading bar, text and chunk mask, the panorama camera and capture, the pause screen's exit, widget skins) and draws on a second rule list of about 100 more (99, of which 47 are in range for 1.21.1), with Iris and Sodium ones among them. Which ones applied here was not traced.
- An access transformer with nine entries: seven vanilla client classes and fields, and two methods of the item display entity.

# Role in the pack

One of the author's picks from the November mod-scout dry run ([Now](/now.md), "Daily mod scout"), installed by the author on 2026-11-28. No pack-specific role beyond its look.

# Dependencies

- **Requires:** nothing installed separately: JuxtUI Core 1.4.0 is bundled, and MixinExtras 0.5.4 inside that.[^jar]

# Config

- No config file exists yet: the first launch wrote none under `minecraft/config/`.[^log] Where `smoothloadingscreen.json` lands once a setting is changed was not read; when it appears, decide whether it is pack content to commit.

# Integration points

- [Iris](/mods/iris.md): seven mixins named for Iris in JuxtUI Core (panorama frame, uniforms, previous matrix and camera history, the hand pass, a GUI utility); what they change was not read.[^jar]
- [Sodium](/mods/sodium.md): two panorama mixins named for Sodium (`SodiumPanoramaBuildMixin`, `PanoramaSkyOnlySodiumWorldMixin`), both in range for 1.21.1 by the rule list, and loading-fog code that checks for Sodium and reaches into its world renderer. JuxtUI's own Sodium settings screen is in the jar too; whether it shows with only this mod was not traced.[^jar]
- [FancyMenu](/mods/fancymenu.md): JuxtUI Core has FancyMenu-aware code (its custom title screen reads a FancyMenu variable by reflection; an intro-title mixin and a videos class name it too). Whether any of it is active with only this mod installed was not traced.[^jar]
- **The same screens as FancyMenu and [Drippy Loading Screen](/mods/drippyloadingscreen.md):** both installed, both customising the title and loading screens that this mod draws on. Nothing in the jar names Drippy, and no error from either is in the log; how the three look together is untested.[^jar][^log]
- Also has code for mods not in the pack (Mod Menu, ReplayMod, Axiom, Inventory Profiles Next, Trinkets, borderless-window mods, a motion-blur mod).[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (client-side look only).

# Open questions

- Seen in game: it loads ("Smooth Loading Screen loaded."), with no mixin failure in the log (2026-11-28).[^log] The game was closed before a world was opened, so the panorama capture and the loading transition have not run.
- How it looks with FancyMenu's title screen and Drippy's loading screen, and with shaders on (Iris).
- Whether Faster Screenshots changes the screenshots other tools rely on (Icon Exporter's exports, the biome shots commands, World Preview): untested.
- Whether the rest of JuxtUI's interface mixins stay off when only this mod is installed: by the plugin's list they should; not confirmed in game.
- The mod is new and tied to JuxtUI's development (its page says so), All Rights Reserved, with no source link.

[^jar]: Installed jar `smoothloadingscreen-1.1.0+1.21.1-neoforge.jar` (neoforge.mods.toml: `lowcodefml`, author, licence, requires `juxtui_core` 1.4.0; three shaders; `en_us.json`) and its nested `META-INF/jarjar/juxtui-core-neoforge-1.4.0+1.21.1.jar`: neoforge.mods.toml (mod IDs `juxtui_core` and `fasterscreenshots`), eight mixin configs, accesstransformer.cfg, the class list (`juxtui/`, `smoothloadingscreen/`, `screenshotlab/`), and the string constants of `SmoothLoadingScreenMixinPlugin`, `RenderScaleMixinPlugin`, `NativeMixinPlugin`, `LoadingScreenSettings` and `FastScreenshot`.
[^modrinth]: Modrinth project summary for smooth-loading-screen, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for smooth-loading-screen, read 2026-11-28.
[^log]: `minecraft/logs/latest.log` of 2026-11-28 00:58: JuxtUI Shared Implementation and Smooth Loading Screen in the mod list, "Smooth Loading Screen loaded.", no error naming either, the datapack load, then "Stopping!" with no world opened.
[^meta]: reference/mod-meta.json: dependencies, bundled jars, configs and registry counts (none).
