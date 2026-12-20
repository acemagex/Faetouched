# Knowledge Base — Agent Guide (`knowledge/`)

`knowledge/` is Faetouched's structured, public Open Knowledge Format (OKF 0.2) documentation and design history. It is designed to be equally scannable by human contributors, AI agents, and future timeline visualizations.

## Commands

```bash
node tools/check-docs.js --changed     # Strictly validate edited docs (frontmatter, budgets, links)
node tools/gen-docs-index.js --write   # Regenerate llms.txt, mod-catalog.md, and knowledge/timeline.json
node tools/doc-health.js               # Wiki lint report (oversized docs, stale links, decided proposals)
```

## Folder Roles & Lifecycles

| Folder | Role (One Job) | Lifecycle | Size Target |
|---|---|---|---|
| `design/` | Vision, pillars, progression, lore/world | Living (present tense) | 2–8 KB |
| `systems/` | How pack mechanics work **today** | Living (refactored in place) | ≤ 12 KB (split into folder if bigger) |
| `decisions/` | Architectural Decision Records (**why**) | **Immutable** (never append build logs; link `superseded_by:`) | 1–6 KB (cap 10 KB) |
| `mods/` | Curated notes for **pillar/customized mods only** | Living (pruned if mod removed) | 2–6 KB |
| `playbooks/` | Contributor how-to guides | Living | 3–10 KB |
| `proposals/` | **Active, undecided** RFCs & change deltas only | **Temporary** — fold adopted changes into live docs and move to `archive/proposals/` | 3–15 KB |
| `reference/` | Auto-generated catalogs (`mod-catalog.md`) | Generated (`gen-docs-index.js`) | Generated |
| `maintainer/` | Maintainer-local tooling & multi-agent ops | Maintainer-only | Separate from contributor docs |
| `archive/` | Cold storage: adopted proposals, historical logs, set-aside designs, old sketches | Append-only, **never auto-loaded**, preserved publicly for history & `timeline.json` | Unlimited |

## Rules Every Doc Must Follow

1. **Present tense only in live docs:** Never append `# Phase 3 built (2026-10-28)` build diaries to specs or ADRs. Refactor the canonical page in place; git history and `archive/` keep the past.
2. **Concise frontmatter:** Keep `summary` / `description` to **one sentence (≤ 160 chars)**. Put `date: YYYY-MM-DD` (and `supersedes` / `superseded_by` when applicable) on decisions and proposals so `knowledge/timeline.json` stays complete.
3. **No citation walls at the top:** Keep YAML frontmatter lean; link detailed jar/bytecode forensics in `reference/research/` or a footer section instead of 70-line `sources:` headers.
4. **One canonical home:** Suite mod specs belong in `suite/<mod>/docs/`, not duplicated in `knowledge/apis/` or `knowledge/mods/`.
5. **Tasks live on GitHub Issues, not `backlog.md`:** Use GitHub Issues and the Project board for active work tracking. `now.md` stays a ≤ 30-line executive focus snapshot.
