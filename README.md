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
| `suite/` | Our own standalone NeoForge 1.21.1 mods (**Heddle**, **Qualia**, **Knack**, **Stint**, **Cantrip**, **Lode**, **Trellis**, **Tendon**, **Instinct**, **Haft and Helm**, **Anneal**, and more [being built](suite/README.md)) — one multi-project Gradle build | [MIT](LICENSE) |
| `fixes/` | **Faetouched Fixes** — targeted runtime compatibility patches for installed mods | [MIT](LICENSE) |
| `minecraft/` | Pack configs, KubeJS 7 scripts, datapacks, global resource overrides, and Prism `.pw.toml` mod metadata (no mod `.jar` files are stored in git) | [MIT](LICENSE) (scripts/data) / [ARR](LICENSE-ASSETS) (custom art) |
| `knowledge/` | Open-book design docs, pack systems, architectural decisions (ADRs), contributor guides, and structured change history (`timeline.json`) | Open-book reference |
| `tools/` | Cross-platform Node verification and setup scripts (`dev-setup.js`, `verify.js`, `check-docs.js`, `check-knowledge-v2.js`, `check-mods.js`, `id-check.js`, `suite.js`, `kubejs-lint.js`, `testpack.js`) | [MIT](LICENSE) |
| `art/` & `structures/` | Source Blockbench models, Cascadeur animations, and Structure Dev specs | [LICENSE-ASSETS](LICENSE-ASSETS) |
| `visualizer/` | Local Vite/React developer explorer for recipes, biomes, mobs, commands, and lore | [MIT](LICENSE) |

---

## Quick Starts

### 1. Build & Test the Custom NeoForge Mods (No Minecraft Install Needed)

Requires **JDK 21** and **Node.js 24+**. All optional mod dependencies (KubeJS, Rhino, Curios, GeckoLib, LDLib2, Photon, Jade, EMI) resolve automatically from Modrinth Maven:

```bash
sh ./suite/gradlew -p suite build    # Compile every suite mod + run JUnit tests
sh ./fixes/gradlew -p fixes build    # Compile Faetouched Fixes + run JUnit tests
node tools/verify.js              # Run all fast repo checks (docs, IDs, schemas, typings, lint, secrets)
```

*(On Windows PowerShell, call `.\suite\gradlew.bat -p suite build` and `.\fixes\gradlew.bat -p fixes build`.)*

### 2. Full Dev Instance (Play + Contribute Pack Scripts, Configs, or Custom Mods)

Requires **Prism Launcher**, **JDK 21**, and **Node.js 24+**. One command turns a clean clone of this repository into a complete, launchable Prism instance with every enabled mod (all third-party jars + locally built `Faetouched Fixes` and the `suite/` jars) — with **no** auto-updater overwriting your local `kubejs/` or `config/` edits:

1. Clone this repository directly into your Prism Launcher `instances/` directory:
   - **Windows:** `git clone -c core.longpaths=true https://github.com/acemagex/Faetouched.git "%APPDATA%\PrismLauncher\instances\Faetouched-dev"`
   - **macOS:** `git clone https://github.com/acemagex/Faetouched.git "$HOME/Library/Application Support/PrismLauncher/instances/Faetouched-dev"`
   - **Linux:** `git clone https://github.com/acemagex/Faetouched.git "$HOME/.local/share/PrismLauncher/instances/Faetouched-dev"`
2. From inside that cloned folder, run the bootstrap script:
   ```bash
   node tools/dev-setup.js
   ```
   *(Downloads all enabled third-party mods in mods-only mode via `packwiz-installer-bootstrap`, builds and installs `Faetouched Fixes` + the `suite/` jars, writes a starter `instance.cfg`, and verifies every enabled mod is installed. After editing Java mods, run `node tools/dev-setup.js --skip-mods` to rebuild & reinstall just the custom jars; after `git pull`, re-run `node tools/dev-setup.js` to sync any mod updates.)*
3. Restart Prism Launcher and launch **Faetouched (dev)**.
4. Validate changes before opening a Pull Request:
   ```bash
   node tools/verify.js --changed
   ```

> **Just want to playtest without git or Node?** Import `https://raw.githubusercontent.com/acemagex/faetouched-testpack/main/Faetouched-test.zip` in Prism Launcher (**Add Instance → Import**) from [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack). That release channel auto-updates on launch (including bundled `suite/` and Fixes jars) and is intended for playtesting rather than editing pack files.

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
- **One mod, the spell editor in `suite/gobo/`:** [GPL-3.0](suite/gobo/LICENSE), since it extends classes of Photon
- **Original art, Blockbench models, animations, audio, and story/lore:** [All Rights Reserved — see LICENSE-ASSETS](LICENSE-ASSETS)
