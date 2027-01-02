---
title: Moving Prism's Data to Another Drive
summary: "How tools/move-prism.js moves Prism Launcher's data folder, instances and git worktrees included, to another place on a Windows PC: steps, stops, way back."
kind: guide
status: active
updated: 2026-12-29
covers:
  - tools/move-prism.js
  - tools/test-move-prism.js
relates_to:
  - knowledge/decisions/0001-instance-folder-is-project-root.md
  - knowledge/guides/reading-mod-jars.md
---

# Moving Prism's Data to Another Drive

The repository lies inside Prism Launcher's data folder ([ADR 0001](../decisions/0001-instance-folder-is-project-root.md)), so when a drive runs full, both move together. `tools/move-prism.js` does this on Windows. It never deletes the old folder, which stays beside its place as `PrismLauncher.old` until its owner removes it.

## The Move

1. End every Claude session, then close Claude, Prism, the game and Gradle's daemons. The script lists what is still open and changes nothing until it is closed.
2. Open an ordinary PowerShell window, not one inside Claude: a folder that Claude makes directly in `%APPDATA%` is seen only by Claude. Stand outside the folder that moves (`cd \`).
3. Run it from the repository, first without `--go`, which only looks:

   ```powershell
   node "$env:APPDATA\PrismLauncher\instances\<instance>\tools\move-prism.js" --to <new folder>
   ```

4. The same line with `--go` does the move. Its steps:
   - make the new folder with the old one's rights and nothing of its drive's, since Prism's folder holds the Minecraft sign-in;
   - copy, then compare names, sizes, times and attributes, and then every byte;
   - rename the old folder, and look once more for anything that was saved during the comparison;
   - write the new place into git's worktree records and settings, those of each worktree included (`core.hooksPath` holds a full path there);
   - put a link at the old place, so that old paths go on working;
   - correct `JavaPath` in Prism's settings and set the user variable `PRISMLAUNCHER_DATA_DIR`, which Prism and the pack's tools read ([Reading Mod Jars](../guides/reading-mod-jars.md)).
5. Work in neither folder until it says "Moved". Signing out isn't needed: programs started afterwards see the variable, and the link leads any that were open meanwhile to the new place.

**Checks afterwards:** Prism's log names the system environment as the source of its data path, and the account is still signed in; the pack loads a world; `git worktree list` shows only new paths, apart from worktrees whose folder was gone before (`prunable`); `node tools/verify.js` passes.

**Trust the new folder in Claude's desktop app.** Until its owner has done so, the app starts no new session with a worktree of its own ("Claude needs you to trust this repository before it can work here", in its `main.log` as `worktree_backlink_broken`). Sessions that had a worktree before go on as ever. Met on 2026-12-30.

## If It Stops

The screen shows the reason and the full line to go on with. It runs a copy of the script in `PrismLauncher.move-tool`, because the original may lie in the folder that has just been renamed. How far it got stands in `PrismLauncher.move.json`, and everything it said in `PrismLauncher.move.log`, both beside the old folder.

- **"Can't be renamed (EPERM)"** means that some program has the folder, or one below it, open. The script finds only programs whose name or command line gives them away. Windows Explorer keeps a folder that stands in its Quick access open without any window (it held `instances` in the move of 2026-12-29). Close it for the run, in the same window, with the taskbar gone meanwhile:

  ```powershell
  taskkill /f /im explorer.exe; <the line to go on with>; start explorer.exe
  ```

- **It copies only while that record says "copying".** Once the old folder has been renamed, a real folder at the old place means that some program made it anew, and the script refuses rather than copy it over newer work. Give that folder another name and start again.
- **Files deleted from the old folder since an unfinished copy** are counted and listed, all of them in the log. The copy may be the last one of them; `--purge` takes them out of it.
- **After a crash at the rename** both sides are compared again. If they differ, nothing is changed, and the message says what to do.
- **"LOOK AT" lines** name a worktree or setting that still points to the old place, and what it should say. The link keeps it working meanwhile, and every start names it again until it is right.

## The Way Back

The same line with `--undo` takes the link away, gives the old folder its name back, clears the variable and repairs git. Work done since the move is then only in the new folder, which stays as it is.

By hand, if the script can't run, with the same programs closed:

1. `cmd /c rmdir "%APPDATA%\PrismLauncher"` takes away the link alone (it refuses a real folder that holds anything).
2. Rename `PrismLauncher.old` to `PrismLauncher`.
3. Remove the user variable `PRISMLAUNCHER_DATA_DIR` in Windows' settings.
4. For worktrees that lie outside Prism's folder, run `git worktree repair <worktree folder>` in the repository.
5. Give `PrismLauncher.move.json` another name, then sign out and in: a program that still has the variable would look in the new folder.

## Why It Works This Way

- **Git before the link.** `git worktree repair` follows links before it compares paths: with the link in place it finds nothing wrong and leaves the old path in every record.
- **Every byte.** After a power cut a file can have the right size and time and hold only zeros.
- **By name, not by package.** Windows' package query answers "ordinary program" even for a shell inside Claude, so the script goes by whether any `claude.exe` runs.
- **The link costs memory while Claude's desktop app from the Store runs.** Each time the app, or a program it started, opens a file through a link under `AppData`, Windows keeps 144 bytes until it is restarted; a busy day came to about 0.9 GB (seen on 2027-01-02 as the pool tag `NtFC`). Start sessions in the new folder, so that little goes through the link, and never add another link there.
- **Links inside the folder stop it,** because `robocopy` would copy what they lead to.

`node tools/test-move-prism.js` tries all of this on small folders of its own in about half a minute: a stop after each step, interrupted undos, programs that hold a folder or a file. No GitHub workflow runs it, so run it after each change to the script.
