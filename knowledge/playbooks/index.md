# Playbooks & Contributor Guides

Actionable how-to guides for pack development, testing, modelling, and releases. Maintainer-only agent ops live in [maintainer/](../maintainer/).

* [Blockbench](blockbench.md) - Co-authoring models in Blockbench with Claude through the Blockbench MCP plugin: setup, how the editor is shared, which plugins to use, the Java...
* [Cascadeur](cascadeur.md) - Co-authoring Minecraft GeckoLib mob animations in Cascadeur 2026.3+ via glTF and cascadeur-mcp-plus: setup, the settled AutoPosing + AutoPhysics +...
* [Custom NPCs](custom-npcs.md) - How to build the pack's NPCs on Easy NPC: picking a body (built-in type, custom skin, or a Blockbench model through Easy Model Entities), the...
* [Faetouched Fixes](faetouched-fixes.md) - How to add a fix to the pack's own NeoForge mod, build and check it, test it headless and in game, install it, re-test after a target mod updates, and...
* [Git basics](git-basics.md) - What git does in this project, the few commands you might use, and how Claude commits beside another session's uncommitted work.
* [Mod concepts](mod-concepts.md) - The template and rules for a Mod concept, and how to add one when a mod is installed.
* [Mod scout](mod-scout.md) - The daily mod scout (tools/mod-scout.js): how it finds Modrinth mods new to 1.21.1 NeoForge and scores them without AI, the author's rules for Claude's...
* [Pack visualizer guide](pack-visualizer.md) - How to build data, run, and maintain the local React/Vite pack visualizer in visualizer/.
* [Refresh reference data](refresh-reference.md) - Regenerate the mod list, registry dumps and mod source clones after mod changes.
* [Structure Dev](structure-dev.md) - Workflow for building jigsaw structures in a Structure Dev world using tools/structure-dev.js specs, /structuredev save, and pool wiring.
* [Test packs](test-pack.md) - The tier rules for the lighter "test" and "light" test instances, and the generated lists of mods each one disables.
* [Tester pack](tester-pack.md) - How to publish an update to the friends' self-updating test pack, how friends install it, and what to check when a sync fails.
* [Testing loop](testing-loop.md) - How a change goes from script to tested in game, and how to keep headless server runs cheap.
