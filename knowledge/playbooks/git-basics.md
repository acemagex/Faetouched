---
type: Playbook
title: Git basics
description: What git does in this project, the few commands you might use, and how Claude commits beside another session's uncommitted work.
tags: [git, github]
status: stable
files: [../../tools/commit-lines.js, ../../tools/test-commit-lines.js, ../../tools/task.js, ../../.gitattributes]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-17T07:09:12Z }
---

# The idea

Git keeps a history of the project. Each **commit** is a saved snapshot with a message describing what changed, and you can compare or return to any of them. **Pushing** copies new commits to GitHub, which is your off-machine backup. This project's copy is private, at https://github.com/acemagex/Faetouched.

# What's tracked

Only what we author: `knowledge/`, `CLAUDE.md`, configs, KubeJS scripts, datapacks, Prism's mod metadata, `reference/modlist.csv` and `tools/`. Worlds, logs, caches and mod jars are ignored. The rules are in `.gitignore`.

# Day to day

Claude commits after each step you approve, and pushes when you say so. You can ask in plain words:

- "What changed since the last commit?"
- "Undo your last change to the Create config."
- "Push to GitHub."

If you'd rather click than type, GitHub Desktop can open this folder too.

# Commands, if you want them

Run these from the instance folder.

| Command | What it does |
|---|---|
| `git status` | Lists changed files |
| `git diff` | Shows changes line by line |
| `git log --oneline` | Lists commits, newest first |
| `git add -A`, then `git commit -m "message"` | Saves a snapshot of everything changed |
| `git push` | Uploads new commits to GitHub |
| `git restore <file>` | Throws away uncommitted changes to a file |

# Safety

- Commit before an experiment so you can get back to where you were.
- `git restore` and `git reset --hard` throw work away. If unsure, ask Claude first.
- Never put passwords or tokens in tracked files. Two config files with web-editor credentials are ignored for this reason: `minecraft/kubejs/config/web_server.json` and `minecraft/config/resourceful-config-web.json`.
- For Claude: check any new file over 10 MB by hand before committing: the secret scan exempts `reference/dumps/full/tags.txt` (about 16 MB) by path, and big files are easy to miss. (2026-10-09; moved here from [lessons](/lessons/index.md) on 2026-11-27)

# Working beside another session

For Claude: several sessions can work in this folder at once, each with uncommitted edits. Moved here from [lessons](/lessons/index.md) on 2026-11-19 (B-038).

- **A task in its own folder** (B-048): a task now works on its own branch in its own worktree (`node tools/task.js new B-NNN`), so its commits never touch the shared index. This section still applies to the small commits made on `main` and to the merge. See [task branches](/maintainer/task-branches.md).
- **Shared files** (`log.md`, `now.md`, `lessons.md`, the `index.md` files) often hold another session's lines. `git add` stages those too, which can leave links to files not in the commit, so check the staged diff of shared files for lines that aren't yours. (2026-11-04)
- **Files no session owns:** the game rewrites some configs on every launch (`iris.properties`, `jade/*.json`, `fabric/indigo-renderer.properties`, `zfastnoise.mixin.properties`, `sound_physics_remastered/`, `spark/activity.json`, `world_preview/`, and Biomes We've Gone's `biomeswevegone/world_generation.json`, which it reorders with every value the same), and model-router appends to `.claude/routing-log.md` on its own. Leave them out of commits unless a task changed them on purpose (2026-11-19, 2026-11-21).
- **"warning: could not open directory '<folder>/'"** with that folder's files listed as deleted can be a moment's lock, not a deletion (B-220, 2026-12-17, on a task folder; cause unproven, the files had kept their old times and the next `git status` was clean). Run `git status` again before restoring or staging anything.
- **"fatal: cannot lock ref 'HEAD': is at X but expected Y"** means another session committed on `main` between your staging and your commit (B-093's claim, 2026-12-01): nothing was committed and your blob stays staged. Check `git log -3` and `git diff --cached` again (the other commit may have changed the same file), then commit once more.
- **After a push,** read GitHub's own checks (`gh run list --branch main --limit 1`, then `gh run view <id> --log-failed`): they failed on three pushes (2026-12-13 to 2026-12-16, the last on two links to git-ignored files), and the second step, the secret scan, is skipped when the first fails. Name a git-ignored file in code marks, never as a link.
- **Before a push,** in either repository, run `git log origin/main..main` to see what will actually go out: other sessions' commits go with yours (2026-10-29).
- **To commit only your lines, use `node tools/commit-lines.js`** (B-081): `-m "<message>" insert:<path>=<block file>` commits a block you already wrote into a shared file (a log entry, a lesson) into HEAD's version at the same place, through a private index built at the last moment, and leaves the shared index and every other session's uncommitted lines as they were; `file:<path>` commits a whole file only you edited (check `git diff -- <path>` first); `--dry-run` prints the diff. It refuses, committing nothing, when another session has the path staged, when the block isn't a pure insertion, or when HEAD moves meanwhile. A claim is no insertion (it turns `[ ]` into `[~]` and adds the owner, changing a line), so the insert form refuses it, and `file:` has carried other sessions' lines twice: claim through the manual recipe below, changing only that line of HEAD's version (B-158, 2026-12-12). Its staged diff is then exactly one `-` and one `+` line, both the item's own line, and nothing else; the "no `-` lines" check below is for insertions. Scheduled runs commit their bookkeeping with `commit-lines.js` too.
  - **Manual private-index recipe (for cases `commit-lines.js` doesn't cover):** point `GIT_INDEX_FILE` at a scratch file, `git read-tree HEAD`, write a blob of HEAD's version plus your lines (`git hash-object -w --stdin`), stage it with `git update-index --cacheinfo 100644,<blob>,<path>`, check `git diff --cached` under that index, then run plain `git commit` (never `git commit -- <path>`, which takes the whole working file; a command check blocks it). Then line the shared index up with HEAD for those paths (`git reset -q -- <paths>`): it otherwise shows your new files as deleted, and a commit from it would undo them.
  - **Blob hygiene:** Build the blob by inserting your lines into HEAD's version, never as "the working copy minus other sessions' lines", and check the shared file's staged diff has no `-` lines: a blob built the second way kept every HEAD line but reordered seven of them, and a guard that only checked HEAD's lines were present passed it (a reviewer caught it, 2026-11-20). Put the same lines into the working copy too: a claim script that only committed the blob left the working `backlog.md` without the claim, so `git status` showed the reverse of the commit as an uncommitted change, and a later `git add` would have undone it (B-063, 2026-11-25). Read HEAD's version raw: a script that `.trim()`med `git show` output committed `now.md` without its final newline (B-048, fixed in d3c114a). (2026-11-05, 2026-11-20)
- **Build it at the last moment:** the shared index can change under you (another session lining it up with HEAD dropped staged `log.md` and `now.md` lines during a review), and a private index built before another session's commit would revert that commit (2026-11-18). The mirror case: a path another session has already staged in the shared index (`git status` shows `M ` or `MM`) must stay out of your commit, since its commit would put back its staged copy and revert your lines; edit such a file in the working copy only, and commit it after its commit lands (`now.md` and `log.md`, 2026-11-23).
  - **If HEAD moved since you built it:** rebuild it; it moves during reviews too (twice in one 2026-11-20 review), so rebuild after the review and check `git diff --cached HEAD --stat` right before committing. Never rebuild an index a reviewer is still reading: stop that review and start a fresh one on the new index (a rebuild under a running review mixed versions, 2026-11-21). HEAD moved during two reviews in a row on 2026-11-21, so save the reviewed index's blobs (`git ls-files -s` of your own files, and the `+`/`-` lines of the shared ones) and let the commit script rebuild from the current HEAD and compare with them: a match needs no new review. Name the allowed git commands in the reviewer's brief: one ran `git status` under the private index anyway.
  - **Timestamps & `git status`:** A shared file's `generated` line in the blob takes the time the blob is built, never one saved earlier: a staging script that pinned this session's stamp moved `now.md`'s back from another session's newer commit, and a review caught it (2026-11-22). `git status` under a private index writes refreshed timestamps into it unless `GIT_OPTIONAL_LOCKS=0` is set, and `git diff` against the working tree writes them even then (tested with controls, git 2.55, and again by a reviewer on 2026-12-01; a 2026-11-23 report of a rewrite despite optional locks is unconfirmed, and quoted the invalid form `git status --no-optional-locks`: the option goes before the subcommand). The `private-index-refresh` command check blocks `git status` and a working-tree `git diff` under `GIT_INDEX_FILE` either way, as a precaution (R-033). Reviewers use only `git diff --cached`, `git show :<path>` and `git ls-files`; compare a private index with the working tree through `git diff-files` or `git diff-index HEAD`, which don't write it (tested 2026-12-01), and run commit-to-commit diffs without `GIT_INDEX_FILE` set.
  - **Comparing & verifying before commit:** `git write-tree` writes too (it saves its cache-tree into the index it reads), so compare two private indexes by running it on copies: a brief of 2026-11-21 asked reviewers to run it on the originals, and one ran it on copies instead. A script that commits a private index checks, in the same run as the commit, that HEAD is still the commit it was built on, and compares the staged file list with the expected one: a count checked by eye missed a fifth file, and d62fd38 reverted part of c6efb05 (restored in 469cd45, 2026-11-20). (2026-11-05, 2026-11-18, 2026-11-20)
- **`tools/check-knowledge.ps1` reads the working copy, not the index,** so with another session's edits in shared files its pass doesn't cover the blobs you staged: check the staged shared files by hand (`git show :<path>`: links resolve to tracked concepts, `now.md` within its limits). (a reviewer, 2026-11-20)
- **Never stage your blobs into the shared index**, not even for a review: `git update-index` there replaces another session's staged entry for the same path, and a review of `git diff --cached` then sees their files too. Build the private index (`GIT_INDEX_FILE`) from the start and point the reviewer at it with the same variable (B-031 step 5 overwrote another session's staged `log.md` or `now.md` this way). (2026-11-21)
- **While another session's merge is staged and not yet committed** (`.git/MERGE_HEAD` exists; its files show as staged), commit nothing on `main`: edit the working copy only and commit after the merge lands. Any `git commit` in the checkout concludes that merge, and a private index does not help, because git decides "this is a merge" from `MERGE_HEAD`, not from the index: in a scratch repository (git 2.55) a private-index commit of one unrelated file came out with two parents, removed `MERGE_HEAD`, left the merged branch's file out of the tree and still counted that branch as merged, so its work would be silently dropped. Seen on 2026-11-30: the merge of `reserve/2026-11-30` held 25 files staged for a few minutes (`now.md` and `log.md` among them) while another session had four files to commit; that session's usual `git add <paths> && git diff --cached --stat && git commit` prints the staged list but does not stop on it. Test `[ -f .git/MERGE_HEAD ]` before a commit on `main` and stop if it is there. (2026-11-30)
- **Merging into a checkout that holds another session's uncommitted edits to files the merge touches:** `node tools/task.js merge` handles it (B-081): edits in shared bookkeeping files are carried along with their copy saved first, and anything else refuses untouched, so you wait for that session's commit ([task branches](/maintainer/task-branches.md), "Merge"). Never stash for it (the stash list is shared, and side sessions are told never to stash), never `git checkout --` another session's file by hand, and never `update-ref` a checked-out branch. Append-only logs merge with git's union driver (`.gitattributes`), so two sides each adding a `log.md` entry don't conflict. (2026-11-13, B-068, B-079, B-081)
