---
title: "Lessons: Merging"
summary: "Path-scoped traps when merging: the merge train, stacked pull requests, version numbers and joined Java conflicts."
kind: reference
status: active
updated: 2027-01-01
covers:
  - "tools/merge-train.js"
  - "knowledge/guides/git-and-prs.md"
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/git-and-prs.md
---

# Lessons: Merging

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). A shell command doesn't load it, so read it yourself first. Remove a lesson only with the author's approval.

- `node tools/verify.js` passes with merge conflict markers in a Knowledge page: a script that merges must stop on `git diff --name-only --diff-filter=U`. (2026-12-22)
- `merge-train.js` sets aside a pull request whose files also lie uncommitted in the main folder, as after the author updates mods. Compare each copy with the branch, back it up, set it back right before the merge, and put all of them back if the merge fails. (2026-12-25)
- A killed merge run leaves `.git/merge-train.lock.json`, and every later one waits for it: check that its process is gone, then remove the file. (2026-12-24)
- A pull request that holds every commit of another open one can't be merged by the merge queue: close the older one with a note. For a whole stack point its top one at `main` (`gh pr edit <n> --base main`), close the lower ones, and merge the top: one round of checks carries all (ten pull requests in four merges, 2026-12-30). Two that both change neighbouring rows of `suite/README.md`'s version table conflict: don't merge the second right before the first is ready. Before taking a version number, look at the open pull requests, not only at `main`: two took Stint 0.16.1. (2026-12-24, -25)
- After joining a merge conflict in Java imports by keeping both sides, check that every import still exists: where one side moved a class, both spellings stay and only a compile finds it (Hand and Hearth's stacked branches, two imports carried up through three branches). A merge without a conflict can break a file too: `tools/test-suite.js` came out with one constant declared twice, and `verify.js --changed` passed. Run `node --check` on every script that both sides changed. (2026-12-24, -25)
- A language file (JSON) is the worst case of that: Wicket's two branches both added the same four words in different places, Git joined them without a word, and a JSON reader takes the last of two in silence, so an old text would have come back. Count the lines against the words after such a merge (`WicketConfigTest` does it for Wicket). (2026-12-30)
- A pull request into another branch counts as merged as soon as that branch holds its commits, whoever pushed them there. It is closed then, and later pushes to its branch start no checks: `gh pr checks` goes on showing the old commit's green ones. After a push compare `gh pr view <n> --json state,headRefOid` with the commit pushed, and open a new one for the rest. (pull request 592, 2026-12-30)
- `git pull` refuses a commit that adds a file which already lies untracked in the main folder, even with the same content ("Please move or remove them before you merge"; tried side by side): compare the two, `git add` the untracked one there, and the pull goes through without touching it. (2026-12-31)
- In a thin worktree (`git worktree add --no-checkout`, then `git sparse-checkout set tools suite/<mod>`) a merge takes seconds, but the commit hook says "kubejs-lint: no table at reference/kubejs-remaps.json" and goes on without checking scripts. That is all right when the merge brings no change under `minecraft/kubejs`; otherwise add `reference` and `minecraft/kubejs` to the folders. (2026-12-31)
- A file whose conflict was joined wrongly, before the merge is committed: `git checkout --merge -- <file>` puts its conflict back as it was, and the rest of the merge stays. Let a script that joins conflicts count them first, and write nothing until every file is right. (2026-12-31)
- **Cut a branch from another open branch with `--no-track`:** `git worktree add -b mine <folder> origin/theirs` makes `origin/theirs` its upstream, so `tools/merge-train.js` takes the open files there for theirs and sets their pull request aside, and a bare push could land on their branch. `git branch --unset-upstream mine` mends it. (pull request 704, 2027-01-01)
- **A pull request opened on another branch never switches to `main` by itself here:** GitHub does that only when the base branch is deleted, and this repository keeps branches after a merge. Merged as it stands, its work lands in the old branch. After the lower one is merged, and before the upper one is: `gh pr edit <n> --base main`. (2027-01-01)
