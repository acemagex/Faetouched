# Faetouched

**A Minecraft 1.21.1 NeoForge modpack and standalone custom-mod suite built around tactile crafting, magical craftsmanship, kinetic automation, and fae folklore.**

- **Docs Portal:** [acemagex.github.io/Faetouched](https://acemagex.github.io/Faetouched/) · **Decision Timeline:** [timeline.html](https://acemagex.github.io/Faetouched/timeline.html) · **AI Discovery Map:** [llms.txt](llms.txt)
- **Roadmap & Work Board:** [GitHub Project #1](https://github.com/users/acemagex/projects/1) · **Knowledge Index:** [knowledge/index.md](knowledge/index.md)
- **Commands Reference:** [COMMANDS.md](COMMANDS.md)
- **Full Mod Catalog:** [knowledge/generated/mod-catalog.md](knowledge/generated/mod-catalog.md) ([CSV](reference/modlist.csv))
- **Agent Instructions:** [AGENTS.md](AGENTS.md) · **Contributing:** [CONTRIBUTING.md](CONTRIBUTING.md)
- **Tester Pack (Prism Launcher + packwiz):** [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack)

---

## Repository Architecture

| Folder | What lives here | Licence |
|---|---|---|
| `suite/` | Eight standalone NeoForge 1.21.1 mods (**Heddle**, **Qualia**, **Knack**, **Stint**, **Cantrip**, **Lode**, **Trellis**, **Tendon**) — one multi-project Gradle build | [MIT](LICENSE) |
| `fixes/` | **Faetouched Fixes** — targeted runtime compatibility patches for installed mods | [MIT](LICENSE) |
| `minecraft/` | Pack configs, KubeJS 7 scripts, datapacks, global resource overrides, and Prism `.pw.toml` mod metadata (no mod `.jar` files are stored in git) | [MIT](LICENSE) (scripts/data) / [ARR](LICENSE-ASSETS) (custom art) |
| `knowledge/` | Open-book design docs, pack systems, architectural decisions (ADRs), contributor guides, and structured change history (`timeline.json`) | Open-book reference |
| `tools/` | Cross-platform Node verification scripts (`verify.js`, `check-docs.js`, `check-knowledge-v2.js`, `check-mods.js`, `id-check.js`, `suite.js`, `kubejs-lint.js`, `testpack.js`) | [MIT](LICENSE) |
| `art/` & `structures/` | Source Blockbench models, Cascadeur animations, and Structure Dev specs | [LICENSE-ASSETS](LICENSE-ASSETS) |
| `visualizer/` | Local Vite/React developer explorer for recipes, biomes, mobs, commands, and lore | [MIT](LICENSE) |

---

## Quick Starts

### 1. Build & Test the Custom NeoForge Mods (No Minecraft Install Needed)

Requires **JDK 21** and **Node.js 24+**. All optional mod dependencies (KubeJS, Rhino, Curios, GeckoLib, LDLib2, Photon, Jade, EMI) resolve automatically from Modrinth Maven:

```bash
./suite/gradlew -p suite build    # Compile all 8 suite mods + run JUnit tests
./fixes/gradlew -p fixes build    # Compile Faetouched Fixes + run JUnit tests
node tools/verify.js              # Run all fast repo checks (docs, IDs, schemas, typings, lint, secrets)
```

*(On Windows PowerShell, call `.\suite\gradlew.bat -p suite build` and `.\fixes\gradlew.bat -p fixes build`.)*

### 2. Contribute Pack Content (KubeJS, Datapacks, Configs, Worldgen)

1. Import the self-updating dev/tester Prism Launcher instance from [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack) (uses `packwiz-installer-bootstrap` to sync all mods cleanly from Modrinth/CurseForge).
2. Fork and clone this repository, create a feature branch, and edit under `minecraft/kubejs/`, `minecraft/config/`, or `minecraft/datapacks/`.
3. Validate before opening a Pull Request:
   ```bash
   node tools/verify.js --changed
   ```

### 3. Working With AI Coding Agents

Faetouched is designed from the ground up to work seamlessly with **any AI coding agent** (Claude Code, Antigravity, Cursor, Codex, GitHub Copilot, Aider):

- Start at [AGENTS.md](AGENTS.md) and [llms.txt](llms.txt) for progressive disclosure into subsystem guides (`suite/AGENTS.md`, `minecraft/kubejs/AGENTS.md`, `knowledge/AGENTS.md`).
- Pick issues labelled `agent-ready` or `good first issue` from the GitHub Project board.
- Run `node tools/verify.js` before opening a Pull Request — the exact same suite runs automatically in GitHub Actions CI.

---

## Open-Book Design & History

Faetouched keeps its design vision, settled architectural decisions (`knowledge/decisions/`), past proposals (`knowledge/archive/proposals/`), and narrative notes open to contributors. Every architectural decision and proposal is indexed into [knowledge/timeline.json](knowledge/timeline.json) so changes and reversals stay transparent without cluttering active specifications.

## Licences

- **Code, custom mods, KubeJS scripts, datapacks, configs, and tools:** [MIT License](LICENSE)
- **Original art, Blockbench models, animations, audio, and story/lore:** [All Rights Reserved — see LICENSE-ASSETS](LICENSE-ASSETS)
