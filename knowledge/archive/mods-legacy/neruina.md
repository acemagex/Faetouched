---
type: Mod
title: Neruina
description: Catches crashes in ticking entities, block entities and items so they don't stop a world from loading.
resource: https://modrinth.com/mod/1s5x833P
tags: [performance, utility]
mods: { neruina: "3.3.5" }
integrates: []
testpack: full
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:00:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/neruina-3.3.5+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml, neruina.mixins.json, its data files and the file list, read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/neruina.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By Bawnorton, MIT; the jar describes it as preventing ticking entity and ticking block entity crashes from bricking worlds.[^jar]
- Mixins that catch errors where the server ticks entities, block entities, block states, item stacks in inventories and players (`catchers.*`, `errorable.*`), plus the crash report, commands and the player list; no blocks, items or entities.[^jar]
- **It can file a GitHub issue about a caught error, and only when a player asks it to.** It bundles a GitHub API client (`github-api-2.0-rc.6`), and its data holds an auto-report template naming the repository `Bawnorton/NeruinaAutoReports`.[^jar] Read from the classes:[^report]
  - `AutoReportHandler.createReports` is reached two ways, both commands: `/neruina report <id>` (`NeruinaCommandHandler.executeReport`), and a test command (`executeTestReport`, through `AutoReportHandler.testReporting`) that runs only for one player UUID written into the code, so for nobody playing this pack. No code was found that sends a report by itself.
  - `/neruina report` is what the "Report Issue" button runs, in the chat message Neruina sends about a caught ticking error.
  - It first opens a GitHub sign-in (`https://github.com/login/oauth/authorize`, scope `public_repo gist`) in a browser **on the machine that runs the server**, and listens there on port 25595 at `/github/callback` for the answer: the player's own machine in single player or for a LAN host, the server's machine on a dedicated server. The game says "Authenticating with GitHub. Please check your browser, this will expire in 5 minutes."
  - After the sign-in it files the issue in `Bawnorton/NeruinaAutoReports`, and in the repository of any mod that ships its own `neruina/auto_report.json`.
  - The whole `/neruina` command asks for the permission level in `minPermissionLevelForCommands` (2 as shipped, an operator or a single-player world with cheats), so a player below it cannot run the report.
  - **A player below that level never sees the button:** the message itself goes to permission level 0, but each button in it is built by `MessageHandler.generateCommandAction`, which gives an empty text unless the player has `minPermissionLevelForCommands`.
  - **No setting turns reporting off.** The config class has only the ten fields the shipped `neruina.json5` holds, and none is about reporting; the one way to hide the button is to raise `min_permission_level_for_commands`, which hides every command button.

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** [Configurable](/mods/configurable.md) 3.5.1 or later.[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written):[^cfg]

- `neruina.json5`: which ticking things it handles (entities, block entities, block states, item stacks and players, all true), `auto_kill_ticking_entities` (false), `kill_players_instead` (false), `ticking_exception_threshold` (10), and the permission levels for its commands (2) and messages (0).

# Integration points

- None found among pack mods. It has compat mixins for Does Potato Tick, It Shall Not Tick and No See No Tick, none in the pack.[^jar]

# Test pack

`full`: a crash guard with no blocks, items, fluids, entities or worldgen.

# Open questions

- Answered (2026-12-17, from the classes, "What it adds"): it reports to GitHub only when a player with the commands' permission level runs `/neruina report` or clicks "Report Issue" and then signs in to GitHub. Players below that level never see the button, and no setting switches reporting off. Still open, and it matters because nothing is to be reported to a mod's developer before the pack is published ([0017](/decisions/0017-faetouched-fixes.md)): what testers who are operators, or who play alone with cheats on, are told (not to click "Report Issue"), and whether the pack raises `min_permission_level_for_commands` for them, which would hide Neruina's other command buttons too. Both are the author's to decide.
- How a caught error shows to the player, and what `ticking_exception_threshold` counts, were not read.
- Its catch could hide a pack script's or the pack's own mods' ticking errors from a crash report; whether those errors still reach the log as game-watch expects is untested.

[^jar]: Installed jar `neruina-3.3.5+1.21.1-neoforge.jar`: neoforge.mods.toml (authors, licence, description, `configurable` required), neruina.mixins.json, `META-INF/jarjar/github-api-2.0-rc.6.jar` and `data/neruina/neruina/auto_report.json`.
[^report]: The same jar, read 2026-12-17 with `node tools/jar.js`: `com/bawnorton/neruina/command/NeruinaCommandHandler` (the root command's `requires` reads `Config.minPermissionLevelForCommands`; `executeReport` calls `createReports`, and `executeTestReport` reaches it through `AutoReportHandler.testReporting` after comparing the player's UUID with one in the code; `jar.js grep` finds `createReports` in no other class), `report/GithubAuthManager` (`getAuthorisationCode`: `Util.getPlatform().openUri`, a `com.sun` `HttpServer` on port 25595, both in the server's JVM) and `report/AutoReportHandler` (their strings), `handler/MessageHandler` (`generateReportAction` and `generateCommandAction`: the button, the command it runs and the permission test), `config/Config` (ten fields, the same ten keys as `neruina.json5`), and `assets/neruina/lang/en_us.json` (`commands.neruina.report.*`, `neruina.report.tooltip`).
[^cfg]: `minecraft/config/neruina.json5` as the launch of 2026-12-17 wrote it.
