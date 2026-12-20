---
type: Playbook
title: Tester pack
description: How to publish an update to the friends' self-updating test pack, how friends install it, and what to check when a sync fails.
tags: [distribution, testing, git]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T06:42:34Z }
files: [../../tools/testpack.js, ../../tools/testpack.json, ../../tools/test-testpack.js]
---

# What it is

Friends play a Prism instance that syncs a packwiz release before every launch ([decision 0014](/decisions/0014-tester-pack-on-packwiz.md)). The release lives in the public repository [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack), cloned at `C:\Users\Ace\faetouched-testpack` (`releaseDir` in `tools/testpack.json`). Its `README.md` holds the friends' install steps.

# Publishing an update

When the author says "update the test pack":

1. Commit the pack changes first: the release is built from `HEAD`, never from the working copy (the build says how many pack files differ from it).
2. Preview: `node tools/testpack.js build --dry-run` prints the release version (`<date>-<commit>`), mods swapped from CurseForge to Modrinth, the mods left on CurseForge, and every file added, changed or removed since the release already in the folder. Show the author the summary and wait for their approval before step 3, so a rejected release never leaves a commit to undo.
3. Build: `node tools/testpack.js build` writes into the release folder. Files the last release listed and this one doesn't go to the Recycle Bin (`tools/recycle.ps1`).
4. If `mmc-pack.json` or the memory setting changed, rebuild the zip too: `node tools/testpack.js instance`. Friends who already imported get a loader change through the installer instead: its window asks "Updating MultiMC versions"; tell them to click Update, close the game and launch again, since that first launch most likely still runs the old loader ([decision 0014](/decisions/0014-tester-pack-on-packwiz.md), "Consequences").
5. In the release folder, review and commit: `git -C C:\Users\Ace\faetouched-testpack status`, then commit everything with a message naming the release version and the main changes.
6. Push (`git -C C:\Users\Ace\faetouched-testpack push`), covered by the author's approval of the step 2 summary (CLAUDE.md: ask before pushing). Friends get it on their next launch; GitHub's raw file cache can take up to about 5 minutes.

The release repository's `.gitattributes` (`* -text`) keeps git from rewriting line endings: `index.toml` holds every file's sha256, and git on this machine has `core.autocrlf=true`, which would otherwise change the bytes and fail every friend's sync.

# Testing a release locally

Without pushing, a scratch folder can sync from the local release with the installer's `file:` URL: an instance folder with `mmc-pack.json` beside a `minecraft/` folder holding `packwiz-installer-bootstrap.jar`, then, from `minecraft/`:

    <Prism's java.exe> -jar packwiz-installer-bootstrap.jar -g file:///C:/Users/Ace/faetouched-testpack/pack.toml

Copying the author's jars into `minecraft/mods/` first saves the download: the installer adopts files whose hash matches. `-g` runs without the window and exits 1 on any error. The first test (2026-11-23) synced all 1,519 entries, downloaded the 18 jars left out, and a second run reported "Modpack is already up to date!" in 1.4 s. After the first push, the same folder synced again from the live `https://raw.githubusercontent.com/...` URL with its `packwiz.json` removed, so every metafile was fetched over HTTPS: paths holding `&`, `+` and parentheses (iChunUtil's themes, Mending + Infinity) worked. Run that HTTPS sync once after any release that adds unusual file names. The same day the author imported the zip from its raw URL in Prism (Add Instance > Import) and the game launched after the sync, so the import, the Qt-quoted pre-launch command and the launch work end to end.

# What to change where

- Which folders ship, which files never ship, and which configs are kept on the friends' side once installed: `include`, `exclude` and `preserve` in `tools/testpack.json`. A preserved file never gets later changes, so only players' own tastes belong there.
- The pack URL, release folder, instance name and memory: the same file.
- The generator's tests: `node tools/test-testpack.js`.
- The pack's own [Faetouched Fixes](../../fixes/docs/index.md) jar has no Prism metadata: the build ships it as a plain file, and only if it was built from the release commit's `fixes/` (its source stamp); otherwise it stops. Build and install it at that commit first ([the playbook](../../fixes/docs/development.md), B-079).

# When a friend's sync fails

- An error in the packwiz window offers to quit or to continue without updating; continuing plays the version already installed, so a friend may be a release behind.
- "Pre-Launch command failed with code 1" in Prism (the friend chose to quit): the packwiz window or the instance log says which file. Common causes: no internet, a release pushed while GitHub's cache still served the old `index.toml` (wait 5 minutes), or a hash mismatch from a file edited by hand in the release folder (rebuild instead).
- A window asking for a manual download: a CurseForge author has turned off third-party downloads for that mod. The friend can follow its link and click Continue; for good, move the mod to Modrinth if it's there, or give it a url-mode metafile (decision 0014, "Revisit if").
- "Invalid side name" or a url error in a metafile: the generator's rewrite of Prism's metafiles missed a case; fix `metafile()` in `tools/testpack.js` and add a test.

# Open questions

- A loader change on a friend's machine: whether the first launch after "Update" really runs the old loader (a reviewer's reading of Prism 11.1.1), and Prism 12's "Pre-Load" command as the fix (0014, "Revisit if").
- When the friends move to a server: real client and server sides, and a server synced with `-s server`.
