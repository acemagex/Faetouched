@AGENTS.md

# Claude Code Notes

[AGENTS.md](AGENTS.md) holds the universal rules for every agent (Claude Code, Antigravity, and external contributors). Both Claude Code and Antigravity follow the exact same branch-and-PR workflow — neither merges directly into protected `main` without passing CI (`node tools/verify.js`) and review.

- **`generated:` stamps (when used):** `by: claude-code/<model-id>`.
- **Lessons:** Never store project lessons in tool auto-memory; add portable rules to the relevant scoped `AGENTS.md` or `knowledge/lessons.md`.
- **Maintainer-only local setup** (`okf-knowledge`, `model-router`, `game-watch`, `.board/`, reserve runs): documented in `knowledge/maintainer/` (kept separate from contributor rules so external Claude Code users without local plugins work cleanly without errors).

@knowledge/lessons.md
