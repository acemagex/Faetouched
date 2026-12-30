# Knowledge Base — Agent Guide (`knowledge/`)

`knowledge/` is Faetouched's structured, public Open Knowledge Format (OKF 0.2) documentation and design history. It is designed to be equally scannable by human contributors, AI agents, and future timeline visualizations.

## Commands

```bash
node tools/check-docs.js --changed     # Strictly validate edited docs (frontmatter, budgets, links)
node tools/check-knowledge-v2.js       # Strictly validate Knowledge v2 domains (0 grandfathered)
node tools/gen-knowledge-v2-map.js --write # Regenerate v2 routing map & covers-drift index
node tools/gen-docs-index.js --write   # Regenerate llms.txt, mod-catalog.md, and knowledge/timeline.json
node tools/doc-health.js               # Wiki lint report (oversized docs, stale links)
```

## Folder Roles & Lifecycles

| Folder | Role (One Job) | Lifecycle | Size Target |
|---|---|---|---|
| `vision/` | Pack pitch, pillars, audience, decorative guidelines | Living v2 (`router` ≤ 6 KB; leaves ≤ 16 KB) | 2–8 KB |
| `gameplay/` | Progression, story, materials, processing, factories, gases, textiles, professions, magic, economy, suite roadmap | Living v2 (`active` specs & `draft` proposals; max depth 3) | ≤ 12 KB (cap 16 KB) |
| `world/` | Worldgen, dimensions, structures, creatures, boss guardians, folklore | Living v2 (`covers:` drift-bound) | ≤ 12 KB (cap 16 KB) |
| `decisions/` | Active Architectural Decision Records (**why**) | **Kept:** may be shortened (rule 6), never turned into another decision; superseded ADRs move to `archive/decisions/` | 1–5 KB (cap 6.5 KB) |
| `lessons/` | Categorized core & path-scoped agent traps (source of `.agents/rules/` + `.claude/rules/`) | Living v2 (`tools/agents-rules.js`) | ≤ 12 KB (cap 16 KB) |
| `technical/` | Scripting APIs (`scripting/`), Multiblocked2 (`mbd2/`), suite pack bridges (`suite-bridges/`), and curated third-party mods (`mods/<group>/`) | Living v2 (`router` ≤ 6 KB; leaves ≤ 16 KB; max depth 3) | 2–12 KB |
| `generated/` | Auto-generated manifests (`mod-catalog.md`, `testpack-drop-lists.md`) written by `gen-docs-index.js` / `testpack-list.ps1` | Generated (`kind: generated`) | Generated |
| `guides/` | Contributor & workflow how-to guides (git/PRs, testing, Blockbench, Cascadeur, NPCs, Structure Dev, Visualizer, refreshes, jars) | Living v2 (`router` ≤ 6 KB; leaves ≤ 16 KB; max depth 3) | 3–12 KB |
| `maintainer/` | Maintainer-local multi-agent tooling, agents and models, delegation, job board, mod scout (portable, excluded from Pages) | Living v2 (`router` ≤ 6 KB; leaves ≤ 16 KB) | 3–12 KB |
| `archive/` | Cold storage: archived proposals, set-aside designs, historical logs, v1 snapshots | Append-only, **never auto-loaded**, preserved publicly for history & `timeline.json` | Unlimited |

## Rules Every Doc Must Follow

1. **Present tense only in live docs:** Never append `# Phase 3 built (2026-10-28)` build diaries to specs or ADRs. Refactor the canonical page in place; git history and `archive/` keep the past.
2. **Concise frontmatter:** Keep `summary` / `description` to **one sentence (≤ 160 chars)**. Put `date: YYYY-MM-DD` (and `supersedes` / `superseded_by` when applicable) on decisions and proposals so `knowledge/timeline.json` stays complete.
3. **No citation walls at the top:** Keep YAML frontmatter lean; link detailed jar/bytecode forensics in `reference/research/` or a footer section instead of 70-line `sources:` headers.
4. **One canonical home:** Suite mod specs belong in `suite/<mod>/docs/`, linked via thin bridges in `knowledge/technical/suite-bridges/`; do not duplicate them into curated mod notes.
5. **Tasks live on GitHub Issues, not `backlog.md`:** Use GitHub Issues and the Project board for active work tracking. `now.md` stays a ≤ 30-line executive focus snapshot.
6. **Shortening keeps the warnings** (the author's call, 2026-12-30). This holds for decisions too.
   - **A warning stays as one short line beside the thing it is about.** It goes once a check catches the mistake by itself, or once its cause is gone.
   - **Split a page to keep it small.** Never make room by dropping what protects people.
   - "Untested", "probably" and "read at version X" stay with their claim, or the claim goes too.
   - The author's calls keep their date and their own words, and an open question stays open.
   - Move text in one change and reword it in another.
   - When a page loses more than a third, somebody who didn't write it compares old and new, and the pull request lists what was dropped on purpose.
