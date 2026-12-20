# Knowledge Log

New entries go at the top. Full October–December 2026 history is preserved in [archive/log-2026-q4.md](archive/log-2026-q4.md).

## 2026-12-19

- **Knowledge & GitHub Contributor Restructure (Waves 1–2 + Tooling):**
  - Added cross-platform verification suite (`tools/verify.js`, `check-docs.js`, `gen-docs-index.js`, `id-check.js`, `check-repo-hygiene.js`, `doc-health.js`) and generated `llms.txt`, `knowledge/reference/mod-catalog.md`, and `knowledge/timeline.json`.
  - Ported all 8 `suite/` Gradle subprojects to Modrinth Maven coordinates (MIT licence) and upgraded `.github/workflows/checks.yml` to run Linux CI (`verify` + `gradle`).
  - Split `AGENTS.md` into lean root + nested subsystem guides; equalized Claude/Antigravity branch-and-PR rules; added `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CODEOWNERS`, and GitHub Issue/PR templates.
  - Losslessly moved 11 adopted proposals, 2 set-aside Profession tables (458 KB), 5 maintainer-only playbooks, 258 boilerplate/deprecated mod files, and rotated `log.md`/`now.md` snapshots into `knowledge/archive/` and `knowledge/maintainer/`.
  - Pilot ADR refactor: distilled `decisions/0010-pack-visualizer.md` from 62 KB to a concise immutable ADR and extracted the operational guide to `playbooks/pack-visualizer.md` (original build log preserved in `archive/decisions/0010-pack-visualizer-build-log.md`).
