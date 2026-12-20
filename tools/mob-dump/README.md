# Mob dump (B-042)

A one-off, client-only NeoForge mod that writes every mob's mesh, stats and baked idle and walk frames for the pack visualizer's Mobs tab. Spec: [prototypes/mobs/spec-mob-dump.md](../../prototypes/mobs/spec-mob-dump.md). It is a tool, not pack content: it goes into `minecraft/mods/` only for a dump run, so the modlist, `.index` and registry dumps never change.

## Run it

1. Build and install (Prism's bundled JDK, no Gradle):

   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\mob-dump\build.ps1 -Install
   ```

2. Start the game and open any world (creative, somewhere quiet).
3. Try one first: `/mobdump minecraft:pig`. Then everything: `/mobdump`. It does one entity type per tick (about 700 types, under a minute) and prints a summary; failures are listed per mob, never stop the run. A filter (`/mobdump twilightforest`, full IDs, or several of either separated by spaces) adds to the last full run instead of replacing it.
4. Quit, remove the jar:

   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\mob-dump\build.ps1 -Remove
   ```

5. Rebuild the visualizer data: `npm --prefix visualizer run data` (or the header's Rebuild button), then open the Mobs tab.

Run it again after adding or removing a mob mod.

## What it writes

`minecraft/local/visualizer/mobs/` (git-ignored):

- `index.json`: per entity type its name, category, hitbox, living and Mob flags, base attributes, renderer class, texture, GeckoLib model, texture and animation resources, and the captured mesh's layout (render-type groups, clips), or the error.
- `<ns>/<path>.bin` per living entity: format `MOB1` (little-endian): u32 vertex count, u32 frame count, UV0 (2 x f32 per vertex), colour (u32 ARGB), then each frame's positions (3 x f32 per vertex); idle frames, then walk. Vertices come in quads, in draw order, in blocks with the feet at y = 0, facing south.

## How it works

For each type it creates the entity in the client level (never added, never ticked), reads its facts, then calls the entity's own renderer into a recording buffer: once per frame for 40 idle frames (`tickCount` 0 to 39) and 40 walk frames (the walk animation advancing). So every model system is captured the same way, vanilla, Citadel (Alex's Mobs and Caves) and GeckoLib alike, with whatever the model's own animation code does with time and walking. GeckoLib mobs also get their authored clips from their own files, which the tab plays instead.

Not captured: animations the server triggers (attacks, sitting), dynamic textures (player skins on Easy NPC), and mobs whose renderer needs a live, ticked entity (they show "No model" with the reason).
