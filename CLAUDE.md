@AGENTS.md

# Claude Code Notes

[AGENTS.md](AGENTS.md) holds the universal rules for every agent (Claude Code, Antigravity, and external contributors). Both Claude Code and Antigravity have **equal workflow authority** and follow the exact same GitHub Issue + Pull Request workflow:

- **Claiming issues & branching:** Run `node tools/task.js gh-new <issue#>` (creates `.tasks/gh-<N>` on `task/gh-<N>-<slug>`, adds `status:in-progress`, and updates Project #1). For un-issued maintenance, branch `feat/`, `fix/`, `docs/`, `chore/`, or `refactor/` from `main`. Work with absolute paths or `git -C` (never `cd` into a worktree). Never claim work in `knowledge/backlog.md` (compatibility stub only) and never commit directly to `main`.
- **Asking the author (their rule, 2026-12-22):** ask with `AskUserQuestion`: one entry per question, several in one call so they come one after the other, options to pick from, and the free "Other" it adds last. Where that isn't practical, number the questions and letter the options, so they can answer `1. A, 2. B, 3. A`: one running list, where a new question takes the next number while others are open, in a later message too (2027-01-02). Never leave a choice buried in prose.
- **Before asking the author to test something:** automate it first, test only what is uncertain, take the fewest steps, switch off what is done ([the four rules](knowledge/guides/testing/dev-loop-and-author-checks.md)).
- **Verification & opening PRs:** Run `node tools/verify.js --changed` (plus Gradle builds when editing `suite/` or `fixes/`), then open a PR via `node tools/task.js gh-pr <issue#>` (or `gh pr create`). After the PR merges, pull `main` and clean up with `node tools/task.js gh-remove <issue#> --yes`.
- **Reviews & merging on `main`:** GitHub Actions CI (`Verify docs, IDs, lint, schemas & hygiene` and `Build & test suite + fixes (JDK 21)`) is the required merge gate. `required_approving_review_count` is `0` so the solo maintainer can merge verified local/agent PRs without GitHub's self-approval block (external fork PRs still require maintainer merge). The local `reviewer` agent (`reviewer-deep` for risky changes) is an **optional pre-PR quality check** for large or risky changes, not a merge gate. A Claude session's commit on `main` is refused by `.githooks/prepare-commit-msg`.
- **`generated:` stamps (when used):** `by: claude-code/<model-id>`.
- **Lessons:** Never store project lessons in tool auto-memory; add portable rules to the relevant scoped `AGENTS.md` or the matching category file under `knowledge/lessons/` (see `knowledge/lessons/index.md`).
- **Agents:** `scout`, `researcher`, `builder`, `reviewer`, `reviewer-deep` and `analyst` are in `.claude/agents/`, each with a fixed model and effort. Before handing out work or starting a session, read [Agents, Models & Usage Meter](knowledge/maintainer/model-routing.md).
- **Maintainer-only local setup** (`okf-knowledge`, `model-router`, `game-watch`, `.board/`, reserve runs): documented in `knowledge/maintainer/` and, for reserve runs, `knowledge/reserve.md` (kept separate from contributor rules so external Claude Code users without local plugins work cleanly without errors).

@knowledge/lessons/shells-and-git.md
@knowledge/lessons/agent-tools.md
@knowledge/lessons/pack.md
