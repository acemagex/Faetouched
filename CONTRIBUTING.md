# Contributing to Faetouched

Thanks for helping build Faetouched! Whether you're writing Java for the `suite/` mods, scripting KubeJS 7 mechanics, tuning worldgen/configs, improving documentation, or pairing with an AI coding agent, this guide explains how to jump in smoothly.

---

## 1. Finding Work

- Browse the [Faetouched Roadmap & Work Board](https://github.com/users/acemagex/projects/1) (views: **Roadmap**, **In Progress**, **Ready for Contributors**, **Agent-Ready**, **Needs Playtest**) and the **Issues** tab.
- Read the live [Docs Portal](https://acemagex.github.io/Faetouched/) and [Decision Timeline](https://acemagex.github.io/Faetouched/timeline.html).
- Good starting labels:
  - `good first issue` / `help wanted` — well-scoped tasks open for community contributors.
  - `agent-ready` — maintainer-verified tasks with clear specs and acceptance criteria suitable for AI-assisted implementation.
  - `area:suite`, `area:fixes`, `area:kubejs`, `area:worldgen`, `area:knowledge`, `area:tooling`, `area:visualizer`, `area:art` — filter by what you enjoy working on.
  - `status:needs-design` / `author-only` — waiting on a design decision or in-game playtest; discuss in **GitHub Discussions** or issue comments before writing code.
- Before starting an unassigned issue, leave a quick comment claiming it so nobody duplicates your effort.

---

## 2. Contribution Paths

### Path A: Custom NeoForge Mods (`suite/` & `fixes/`)
No Minecraft launcher or modpack install is required to build and test:
1. Install **JDK 21** and **Node.js 24+**.
2. Clone your fork, turn on the commit checks (a scan for passwords and tokens, and KubeJS warnings), then build and test:
   ```bash
   git config core.hooksPath .githooks
   sh ./suite/gradlew -p suite build
   sh ./fixes/gradlew -p fixes build
   node tools/verify.js
   ```
   On Windows PowerShell, build with `.\suite\gradlew.bat -p suite build` and `.\fixes\gradlew.bat -p fixes build`.
3. Read [suite/AGENTS.md](suite/AGENTS.md) and `suite/<mod>/README.md` for architecture boundaries (public `api` packages, zero `faetouched:` pack references, server safety, schemas & typings).

### Path B: Full Dev Instance — Pack Scripts, Recipes, Configs & Worldgen (`minecraft/`)
1. Clone your fork directly into your Prism Launcher `instances/` folder (e.g. `%APPDATA%\PrismLauncher\instances\Faetouched-dev` on Windows, `~/Library/Application Support/PrismLauncher/instances/Faetouched-dev` on macOS, or `~/.local/share/PrismLauncher/instances/Faetouched-dev` on Linux). If your Prism data lies elsewhere, set `PRISMLAUNCHER_DATA_DIR` to that folder: Prism and the tools both read it.
2. Run the one-step bootstrap from the repo root (requires **JDK 21** and **Node.js 24+**):
   ```bash
   node tools/dev-setup.js
   ```
   This turns on the commit checks (`.githooks`), downloads all enabled third-party mods from `minecraft/mods/.index/*.pw.toml` in **mods-only** mode (never touching your `kubejs/` or `config/` edits), compiles and installs `Faetouched Fixes` + the `suite/` jars into `minecraft/mods/`, writes a starter `instance.cfg` (with no auto-updater pre-launch command), and verifies every enabled jar is present.
   - Rebuilding only custom jars after Java edits: `node tools/dev-setup.js --skip-mods`
   - Previewing without writing: `node tools/dev-setup.js --dry-run`
   - Leave Prism's automatic Java choice on (Java 21). If you run the game on Java 23 or newer, add `-XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges` to the instance's Java arguments, in that order: they avoid a Java compiler bug that can give wrong values ([details](fixes/docs/runtime-and-ui.md)).
   - Just playtesting without editing files? Import `Faetouched-test.zip` from [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack) instead.
3. Read [minecraft/kubejs/AGENTS.md](minecraft/kubejs/AGENTS.md).
4. Remember:
   - KubeJS here is **KubeJS 7 (2101.7)** on NeoForge 1.21.1.
   - Every added or replaced recipe needs an explicit `.id('faetouched:...')`.
   - Every referenced registry ID must exist in `reference/dumps/` or in a file of ours. `node tools/id-check.js` checks scripts and data packs, not `config/`; a name it does not know goes into an `extra-ids` file there once seen in the jar, with `# held by nothing: <what it is>` behind it if no registry holds it (a model, a sound, a mod's own data file).
   - Preserve CRLF line endings on `minecraft/config/` files.

### Path C: Knowledge, Docs & Design Proposals (`knowledge/`)
- Read [knowledge/AGENTS.md](knowledge/AGENTS.md).
- Follow Knowledge v2 (`ADR 0018`): keep live docs **present-tense**, concise (leaves ≤ 12 KB target, 16 KB cap; ADRs ≤ 6.5 KB; routers ≤ 6 KB; max depth 3; `summary` ≤ 160 chars), and single-home.
- Run `node tools/gen-docs-index.js --write`, `node tools/gen-knowledge-v2-map.js --write`, and `node tools/verify.js` before committing.

### Path D: Art, Models & Structures (`art/`, `structures/`)
- Discuss style and direction on the linked Issue first; custom art assets are covered by [LICENSE-ASSETS](LICENSE-ASSETS).
- Never commit third-party mod textures, ripped assets, or unattributed work.

---

## 3. Using AI Coding Agents (Policy & Quality Bar)

AI-assisted PRs are **welcome**, provided they meet the same engineering bar as human PRs:

1. **Read the agent guides first:** Point your agent at [AGENTS.md](AGENTS.md), the relevant nested `AGENTS.md`, and the linked GitHub Issue.
2. **Disclose AI assistance:** Check the disclosure box in the PR template and name the tool/model used.
3. **Run verification locally:** Every PR must pass `node tools/verify.js` (and Gradle builds if touching `suite/` or `fixes/`) *before* requesting review.
4. **Keep PRs focused:** One issue, one logical change. Do not submit sweeping repo-wide reformatting, unsolicited rewrites of unrelated docs, or speculative abstractions.
5. **Nothing private is needed:** The repository's Claude Code settings only run the KubeJS lint after an edit. The maintainer's personal automation stays off in your clone ([ADR 0020](knowledge/decisions/0020-public-project-for-contributors.md)).
6. **You own what you open:** Review every line of your diff and be able to explain why it works. Low-effort, unverified drive-by AI PRs will be closed.

---

## 4. Pull Request Workflow

1. Create a focused branch from `main` (e.g., `fix/142-gas-collector-filter`, `feat/180-qualia-tooltip`, or `node tools/task.js gh-new <issue#>` for maintainers/local agents using `.tasks/gh-<N>` worktrees).
2. Commit with clear messages explaining *what* changed and *why*.
3. Run `node tools/verify.js` (and Gradle builds for Java changes).
4. Open a Pull Request linking `Closes #<issue>` (or `node tools/task.js gh-pr <issue#>`) and fill out the PR template checklist.
   A change to behaviour also updates a page that describes it: a mod's own `docs/` folder, or the page under `knowledge/` whose `covers:` list names the file. If no page needs it, put this line in the description: `Docs: none needed, because <reason>`. The **Docs follow the change** check names the pages it expects, and editing the description runs it again.
5. Wait for GitHub Actions CI (`verify` + `gradle`) to turn green and address review feedback cleanly.
