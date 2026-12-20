---
type: Decision
title: 0014 A self-updating tester pack on packwiz
description: Friends test the pack through a Prism instance that syncs a packwiz release before every launch; the release is built from a commit by tools/testpack.js and published to the public acemagex/faetouched-testpack repository.
tags: [setup, distribution, testing, mods]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-23T20:40:04Z }
files: [../../tools/testpack.js, ../../tools/testpack.json, ../../tools/test-testpack.js]
sources:
  - id: research
    resource: https://github.com/packwiz/packwiz-installer/tree/v0.5.14/src/main/kotlin/link/infra/packwiz/installer
    title: packwiz-installer 0.5.14 source (side names, CurseForge resolution, preserve, deletion, no HTTP auth), read by a researcher 2026-11-23
  - id: issue77
    resource: https://github.com/packwiz/packwiz-installer/issues/77
    title: packwiz-installer issue 77, an empty url in a CurseForge metafile fails the install (open)
  - id: prism
    resource: https://github.com/PrismLauncher/PrismLauncher/blob/develop/launcher/minecraft/MinecraftInstance.cpp
    title: Prism Launcher source, the pre-launch command's working folder and variables (develop branch, 2026-11-23)
  - id: prism-1111
    resource: https://github.com/PrismLauncher/PrismLauncher/blob/11.1.1/launcher/launch/steps/PreLaunchCommand.cpp
    title: Prism Launcher 11.1.1, the pre-launch step ("Pre-Launch command failed with code %1."), checked by a reviewer 2026-11-23
---

# Context

The author's friends will help test the pack (the author's request, 2026-11-23). They need a copy that stays current without downloading the whole pack again for every change, ideally inside Prism Launcher, and that updates only when the author says so. They'll play on a server later; for now each plays single-player. [0004](/decisions/0004-mod-manifest-from-prism-index.md) put off packwiz "until the pack needs distribution builds".

# Decision

- **packwiz, synced by Prism.** Friends import a small instance zip once. Its pre-launch command runs packwiz-installer-bootstrap, which compares the published `index.toml` with what it installed and downloads only changed files; mods come straight from Modrinth, CurseForge and GitHub, so no mod jars are hosted (only the bootstrap jar, inside the zip). The installer runs with its window (no `-g`), so it can show progress and ask for a manual download; on an error the window lets the friend quit, which stops the launch (Prism aborts on a non-zero exit), or continue without updating, which plays the version they already have.[^prism][^research]
- **Built from a commit by `tools/testpack.js`**, never from the working copy, so each release (version `<date>-<commit>`) matches one commit. Mods come from Prism's own `.pw.toml` files in `minecraft/mods/.index/`, enabled ones only (`reference/modlist.csv`); pack files are the tracked folders in `tools/testpack.json`. Dev-only mods ship too (the author's call, 2026-11-23: it's a test pack).
- **The generator rewrites Prism's metafiles** rather than copying them, because two of Prism's habits fail the installer:[^research] `side = ''` (127 files; "Invalid side name") and `url = ''` in CurseForge metafiles ([issue 77](https://github.com/packwiz/packwiz-installer/issues/77)). Every mod is `side = "both"`: single-player clients run the server too, and Prism's CurseForge sides are wrong (FTB Quests and Twilight Forest say "server").
- **CurseForge only where needed.** Of 18 CurseForge-sourced mods, 7 are byte-identical on Modrinth (matched by sha1 at build time) and download from there; 11 stay on CurseForge's API (FTB Library, Quests, Teams and XMod Compat, Twilight Forest, AgriCraft, Configured, Connectivity, Create Heat JS, Cupboard, Explorer's Compass Enhance). All 11 downloaded through the API in the first test, so none blocks third-party downloads today.
- **Hosting: a public repository**, [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack) (the author's go-ahead, 2026-11-23), read from `raw.githubusercontent.com`. The installer sends no credentials, so a private host isn't possible without more machinery.[^research] The repository holds only configs, scripts and download links; the knowledge base, art, tools and credentials stay in the private repository.
- **Players' own settings survive.** Updates never touch unlisted files (`saves/`, `options.txt`, JourneyMap's own `journeymap/` folder); a short list of client-preference configs (shaders, Sodium, BetterF3, JEI's client folder, Jade, World Preview, Indigo, FTB Library's client file) is `preserve = true`: installed when missing, never overwritten.[^research]
- **Publishing is an explicit step**: the author says "update the test pack"; Claude builds and shows the changes, and commits and pushes in the release folder once the author approves that summary ([tester pack](/playbooks/tester-pack.md)).

# Consequences

- The test pack runs 266 mods and about 1,250 pack files; the first sync downloads about 500 MB, an unchanged pack checks in about 1.5 s.
- A preserved config never receives the author's later changes to it on a friend's machine: keep pack-relevant settings out of the preserve list.
- When the NeoForge or Minecraft version changes, the installer's window asks ("Updating MultiMC versions": Update, Continue anyways or Cancel) and on Update rewrites the friend's `mmc-pack.json` to match `pack.toml`.[^research] Prism has already loaded the instance's components by then, so that first launch most likely still runs the old loader with the new mods: after a loader change, friends click Update, close the game and launch again (a reviewer's reading of Prism 11.1.1's launch steps, untested).
- The configs and KubeJS scripts are public. Nothing secret lives in them (the two credential files are git-ignored and excluded again in `tools/testpack.json`).
- Each launch asks GitHub's API whether packwiz-installer has a new version (60 unauthenticated calls an hour per address, plenty for play).

# Revisit if

- The friends move to a shared server: the server needs real sides (client-only mods such as Iris and Sodium off), and the server itself can sync with the same release (`-s server`).
- A CurseForge author turns off third-party downloads: the installer then asks friends to download that file by hand (the window shows a link), or the mod gets a url-mode metafile on a host the author controls.
- Loader changes become frequent: Prism 12 adds a "Pre-Load" command that runs before the instance's components load, which would make a NeoForge change take effect on the same launch; it also runs before Prism installs Java automatically, so `$INST_JAVA` may be unset on a first launch (a reviewer, from Prism's 12.0.0-pre1 source).

[^prism]: Prism Launcher source: `MinecraftInstance.cpp` (working folder, launch steps) and, in 11.1.1, the release friends run, `PreLaunchCommand.cpp` ("Pre-Launch command failed with code N"; `LaunchCommand.cpp` on the develop branch), read by the researcher and the reviewer.
[^research]: packwiz-installer 0.5.14 source: `target/Side.kt`, `metadata/ModFile.kt`, `metadata/curseforge/CurseForgeSourcer.kt`, `UpdateManager.kt`, `DownloadTask.kt`, `HttpUrlPath.kt`, `LauncherUtils.kt`, `ui/gui/GUIHandler.kt` and `ExceptionListWindow.kt` (the window's quit and continue choices).
