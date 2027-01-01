---
title: Git, Branches & Pull Requests
summary: Unified worktree branch-and-PR workflow for contributors, Claude Code, and Antigravity, plus verification, KubeJS linting, secrets hygiene, and git safety.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/task.js
  - tools/merge-train.js
  - tools/check-docs-follow.js
  - .github/workflows/docs-follow.yml
  - tools/gen-knowledge-v2-map.js
  - tools/verify.js
  - tools/kubejs-lint.js
  - .githooks/pre-commit
  - .githooks/prepare-commit-msg
  - .gitattributes
relates_to:
  - knowledge/decisions/0019-equal-agent-parity.md
  - knowledge/guides/testing/index.md
---

# Git, Branches & Pull Requests

Faetouched is a public repository at [github.com/acemagex/Faetouched](https://github.com/acemagex/Faetouched). Human contributors, Claude Code, and Antigravity all follow the exact same branch-and-PR workflow ([ADR 0019](../decisions/0019-equal-agent-parity.md)). Direct commits and local merges onto `main` are retired; GitHub Branch Protection and GitHub Actions CI enforce the merge gate uniformly.

## What Is Tracked

Git tracks authored project files only: `knowledge/`, `suite/`, `fixes/`, `mbd2/`, `prototypes/`, `minecraft/kubejs/`, `minecraft/config/`, `minecraft/ldlib2/assets/mbd2/`, `minecraft/trees/`, `minecraft/mods/.index/*.pw.toml`, `reference/research/`, `reference/modlist.csv`, `reference/dumps/`, `reference/sources.json`, `reference/testpack-tiers.json`, `structures/`, `art/`, `tools/`, and `visualizer/` source. Saves, logs, caches, third-party mod jars, `reference/source/`, and `node_modules/` are ignored (`.gitignore`).

## Task & Pull Request Workflow

1. **Claim an issue and create an isolated worktree:**
   ```bash
   node tools/task.js gh-new <issue#>
   ```
   Fetches `origin/main`, creates `.tasks/gh-<N>` on branch `task/gh-<N>-<slug>`, makes `status:in-progress` the issue's only `status:` label (it warns if it can't), and syncs Project #1. For standalone maintenance without an issue, create a worktree on `feat/`, `fix/`, `docs/`, `chore/`, or `refactor/<slug>` branched from `main`.
2. **Work inside the worktree without `cd`:**
   Use absolute paths or `git -C "<worktree>"` so your shell never holds an open directory handle on `.tasks/gh-<N>` (which blocks later cleanup) and never leaks edits into the live Prism instance (`main`).
   In a fresh clone (a cloud session's too), run `git config core.hooksPath .githooks` first, or `node tools/dev-setup.js`, which does it: until then no hook scans commits for secrets or guards `main`.
3. **Run verification before pushing:**
   ```bash
   node tools/verify.js --changed
   ```
   Its checks run side by side, so a new one may only read files.
   When modifying `suite/` or `fixes/`, also build and test with JDK 21:
   ```bash
   sh ./suite/gradlew -p suite build
   sh ./fixes/gradlew -p fixes build
   ```
   On the author's PC use `node tools/suite.js check` and `node tools/fixes.js check` instead: they wait for a build slot and for the author's game, and a `gradlew` started by hand does neither ([While the Author Plays](testing/while-the-author-plays.md)).
4. **Push and open a Pull Request:**
   ```bash
   node tools/task.js gh-pr <issue#>
   ```
   Checks for a clean working tree, runs `tools/verify.js --changed`, pushes the branch, and opens a PR containing `Closes #<issue#>`. (For non-issue branches, push with `git -C "<worktree>" push -u origin <branch>` and open a PR with `gh pr create`.)
5. **CI & merge:**
   - GitHub Actions runs both required status checks on every PR: **Verify docs, IDs, lint, schemas & hygiene** (`verify.js --ci`) and **Build & test suite + fixes (JDK 21)**, which also checks the built suite jars against the jar rules (`suite.js check --no-build`). A job that hangs fails by itself, after 10 and 30 minutes. A build far slower than its usual 3 to 4 minutes is most likely a slow GitHub runner: cancel it and run it again.
   - GitHub's cache holds only Gradle and the libraries (key: the build files), saved by `main` alone. Minecraft's own files may not be given out and pull requests can read the cache, so each run fetches the game from Mojang, and a step fails if a game file is among the cached ones.
   - `main` uses `required_approving_review_count: 0` so the solo maintainer can merge verified agent PRs without self-approval deadlock; external fork PRs still require maintainer merge.
   - Always check CI results after pushing (`gh pr checks <pr#>` or `gh run list --limit 3`, `gh run view <id> --log-failed`).
   - The generated files (`llms.txt`, `knowledge/timeline.json`, `knowledge/world/map.json`, `knowledge/world/llms-pilot.txt`) say of each page only what stands in it, with no totals or backlinks, so two PRs conflict there only where both change the same entry or add neighbouring ones. CI doesn't start on a conflicting PR. Merge `origin/main` into the branch, then rebuild them instead of resolving by hand: `node tools/gen-docs-index.js --write` and `node tools/gen-knowledge-v2-map.js --write`.
   - **No need to do that just for the merge train:** a PR that GitHub calls conflicting only because of these four files can go on its list as it is; the train merges `main` in, rebuilds them and waits for the checks. Do it by hand if another file conflicts too, or if you need CI's answer sooner.
   - **`knowledge/ideas.md` and `knowledge/log.md`** carry `merge=union` in `.gitattributes`, which only a merge on a computer obeys: GitHub calls two changes of one entry a conflict, and the merge here ends without one but keeps both versions. After such a merge, search the page for the entry and take the older version out (pull request 463, 2026-12-28).
6. **Sync `main` and remove the worktree after merge:**
   Fast-forward `main` in the live Prism instance (`git pull --ff-only`), then remove the merged worktree:
   ```bash
   node tools/task.js gh-remove <issue#> --yes
   ```
   "Permission denied" at the cleanup means that a session which started in that folder still holds it open: it goes once that session has ended.
   Check active worktrees, open PRs, and `agent-ready` / `status:in-progress` issues anytime with `node tools/task.js gh-status`.

## Docs Follow the Change

A pull request that changes behaviour also updates a page that describes it. `tools/check-docs-follow.js` checks this on every pull request (**Docs follow the change**), and `verify.js --changed` warns about it locally.

- **A mod** (`suite/<mod>/`, `fixes/`): a page in that mod's own `docs/`. Each changed mod needs one.
- **Anything else:** one of the pages whose `covers:` list matches a changed file. A file that no page covers needs nothing, so a page's `covers:` list decides whether it is kept up.
- **A raised version:** a pull request that changes `mod_version` in a mod's `gradle.properties` names that version on a page in the mod's `docs/` that it changes ("since 0.31.0", beside what is new).
- **Never counted:** lesson files, patterns as wide as `tools/**`, and a page where only the `updated:` date changed. **Never asked about:** tests, generated files, art, and edits to white space or comments only.
- **No page needs it?** Put this line in the pull request's description; editing it runs the check again: `Docs: none needed, because <reason>`

**A pull request on top of another one:** locally the check compares with `main`, on GitHub with the branch below, so it can pass here and fail there (acemagex/Faetouched#259). Ask it as GitHub does: `node tools/check-docs-follow.js --base <the branch below>`.

The check is not required by branch protection, but the merge tool below honours it. Test: `node tools/test-check-docs-follow.js`.

## Merging Several Pull Requests

Traps met so far: [Merging](../lessons/merging.md).

A branch must hold the newest `main` before it merges, so each merge puts every other pull request out of date. `tools/merge-train.js` (maintainer only; one person or session runs it) takes them in the order given:

```bash
node tools/merge-train.js --dry-run 93 95 94   # what would happen; changes nothing
node tools/merge-train.js 93 95 94             # merge them, in this order
```

- **For each one** it merges `main` into the branch in a temporary worktree (in the main folder's `local/temp`), rebuilds the four generated files named above, pushes normally, waits for the required checks on that exact commit, merges with the commit pinned, then fast-forwards the main folder and compares its uncommitted files before and after. Allow about 4 to 5 minutes each, so run it in the background. `--wait-minutes <n>` changes the longest wait for checks (30).
- **Set aside, and the rest go on:** a fork, another author, a draft, a base other than `main`; failed, cancelled or missing checks; a conflict or generator change in any other file (`knowledge/generated/mod-catalog.md` included); a branch whose local worktree has uncommitted changes, an unfinished merge or rebase, or unpushed commits; a branch that contains another open pull request; a change to a file with an uncommitted, untracked or ignored copy in the main folder.
- **Stops the train:** the main folder leaves `main`, cannot be fast-forwarded, or its uncommitted files change meanwhile; anything goes wrong between a merge and that check; or something else reaches `main` in the same moment.
- **Refuses to start:** no list, an unknown option (there is no force or admin), a second copy running, a main folder not on `main` or ahead of GitHub.
- It never touches a session's worktree or local branch. The report names each session that must run `git pull --ff-only` before more work on its branch. It knows a session's branch by its name or its upstream; a worktree at the same commit under another name is only pointed out.
- **Start a branch on top of an open pull request's branch with `--no-track`** (`git worktree add --no-track -b <new> <folder> origin/<its branch>`). Without it git gives the new branch that upstream, its work counts as unpushed work on the pull request below, and that one is set aside. `git branch --unset-upstream <new>` mends it.
- **Give a session its next job once its pull request is merged,** or tell it to leave that branch alone until then. One that went straight on had its pull request set aside twice: for uncommitted edits, then for a follow-up branch that still followed it. (2026-12-30)
- **Reasons are whole:** a refused commit shows everything the hook said, and each line starts with `Set aside: <number>`, so a filter on that keeps them all.
- If the account's GitHub requests for the hour are used up, it says so, waits until the reset (up to an hour) and goes on; that time doesn't count as waiting for checks. It keeps its lock, and another run is told why ([the limit](testing/where-jobs-run.md)).
- Exit code: 0 all merged, 1 some were not, 2 refused to start. Fix the cause of a set-aside pull request and give its number again. Test: `node tools/test-merge-train.js`.

## KubeJS Linter

`tools/kubejs-lint.js` catches vanilla Java methods renamed or hidden by KubeJS 7 using `reference/kubejs-remaps.json` (rebuild via `node tools/kubejs-lint.js --build-table` after a KubeJS update).

- Runs automatically in `.githooks/pre-commit` on staged scripts and inside `node tools/verify.js`.
- A function *declared* inside an `if`, a loop, a `try` or a bare block is an error, and `verify.js` fails: KubeJS never defines it. Write `var name = function () {...}` there. Everything else it finds is a warning.
- Silence a false warning inline with `// kubejs-lint-ignore <name>: <reason>`.

## Editor Tests

`tools/test-editors.js`, a check of `node tools/verify.js`, runs every `*.test.ts` under `visualizer/src/`, mostly those of the data editors ([shared pieces](../../visualizer/src/components/editor/README.md)) against the suite's schemas and samples. A changed schema that an editor can't follow fails it, on GitHub too.

`verify.js --changed` runs them only if the branch changed something in that file's `COVERS`. A run fails if the tests open or import a file that isn't listed there: add it.

## Safety, Hygiene & Worktree Gotchas

- **Never commit secrets or machine paths:** Credential files (`minecraft/kubejs/config/web_server.json`, `minecraft/config/resourceful-config-web.json`, `.claude/settings.local.json`, `.env*`) must never be read into prompts or committed. `.githooks/pre-commit` runs `tools/secret-scan.ps1` automatically, and GitHub applies the same rules in `tools/check-repo-hygiene.js`: change both together (`node tools/test-secret-scan-parity.js` compares them). It also stops a harmless `token = ...` in a script: give the variable another name rather than an entry in `.secret-scan-ignore`. Never bypass hooks (`--no-verify`, `commit -n`). Inspect any new file over `10 MB` manually before committing.
- **Never link to git-ignored files in markdown:** Reference git-ignored files (logs, local visualizer data, `reference/source/`) in inline backticks, never markdown links, or CI link checks fail.
- **Files the game rewrites on launch:** Do not stage runtime-dirtied configs unless intentionally modified (`iris.properties`, `jade/*.json`, `fabric/indigo-renderer.properties`, `zfastnoise.mixin.properties`, `sound_physics_remastered/`, `spark/activity.json`, `world_preview/`, `biomeswevegone/world_generation.json`, `.claude/routing-log.md`).
- **Never stash.** Every checkout and every session shares one stash list, so `git stash`, `pop` and `--autostash` can take or hide another session's work. Commit on your own branch instead. Never `git checkout --` a file that another session edited.
- **A branch with unmerged work is deleted only with the author's word** (their call, 2026-12-30), here and on GitHub, whoever made it. `git branch -d` refuses such a branch; never reach for `-D` to get past that.
- **A commit message gives only results already run,** never the count you expect from a run still going.
- **Search with `git grep` from the main folder:** a plain search there also walks every checkout under `.tasks/` and `.claude/worktrees/`.
- **Stage explicit paths:** Never run `git add -A` or `git add .` in a shared working copy. Always inspect `git diff --cached --stat` before committing.
- **Transient Windows `git status` hiccups:** If `git status` briefly prints `"warning: could not open directory"` and marks untouched files deleted, rerun `git status` before restoring or staging anything.
- **Compile every branch of a stack by itself:** A mend tried only on the top branch and committed on a lower one can lean on something a branch in between brings. Cantrip's bolt lacked an import that way (2026-12-24): the whole stack built, its fifth branch alone did not. Build the lower branch right after the commit.
- **Ignored runtime files in worktrees:** Mod jars (`minecraft/mods/`), `reference/source/`, and `node_modules/` live only in the main instance checkout. `tools/jar.js` falls back to the main checkout's `minecraft/mods/` automatically; Gradle resolves dependencies from Modrinth Maven with zero local jars required. Run `<worktree>/tools/verify.js` by absolute path so you execute the branch's tools rather than `main`'s.
- **Claude's commits on `main` are refused:** `.githooks/prepare-commit-msg` (and `pre-applypatch`, for `git am`) stops a commit, amend, merge commit, cherry-pick or revert made on `main` where `CLAUDECODE=1`, which Claude Code sets in its shells. A person's own commits and `git pull --ff-only` pass. Git runs neither hook for a local fast-forward merge or a rebase, and `git am --no-verify` skips its hook, so never use those to move `main`; branch protection stops the push. The hooks run only in a clone that set `git config core.hooksPath .githooks`. Test: `node tools/test-main-guard.js`.

## Sources

- Archived pre-PR workflow snapshots: [git-basics-v1.md](../archive/v1-snapshots/playbooks/git-basics-v1.md), [task-branches-legacy.md](../archive/playbooks/task-branches-legacy.md).
