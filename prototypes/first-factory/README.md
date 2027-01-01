# The first factory, tried out

What the runs of the Bone Works ([Factories](../../knowledge/gameplay/factories.md#the-first-factory-the-bone-works)) need beside the pack's own files. The factory is off in normal play, so every run gets its switch and machine files from an overlay:

```bash
node prototypes/first-factory/overlay.js <folder>                       # test FAC1
node prototypes/first-factory/overlay.js <folder> --fault late-inputs   # the same, and its row "broken" must fail
node prototypes/first-factory/overlay.js <folder> --cost                # adds FAC2, for a quiet computer
node prototypes/first-factory/overlay.js <folder> --look                # for the hidden client
```

- **Server:** `node tools/headless-test.js run --tier test --flat --test-world FAC1 --overlay <folder>`. Commit first: the run leaves uncommitted scripts out, says so in one line ("pinned to HEAD") and still passes. In a worktree add `--mods <main checkout>/minecraft/mods`. The tier `light` doesn't start with the pack's gas script, since it leaves Effluvia out.
- **Cost:** the same with `FAC2`, inside `node tools/headless-test.js whole`.
- **Hidden client:** `node prototypes/performance/run.js factory prototypes/first-factory/look.txt --overlay <folder> --option key_key.use=key.keyboard.f13 --option key_key.sneak=key.keyboard.f14`, after `run.js copy` and `build-probe.js`, inside a `whole` turn ([Hidden clients](../../knowledge/guides/testing/hidden-clients.md)). The pictures are in the run's `shots`. `look-book.txt` shows its chapter in the guide book, and needs a Faetouched Fixes that has the book (`--add <jar>`). `look-pages.txt` shows the factory's pages in EMI and what a click says of a block that is turned the wrong way. Two more scenes, both with `--option fov=-1.0` too: `look-fade.txt` (the ghosts' pulse, one block built, the fade as the player leaves) and `look-tints.txt` (the ghosts in several looks, by day and by night, with and without the shader pack, by the command `/factorylook` of `try_looks.js`, which only the overlay has; then Heddle's test ring and GeckoLib prop under a tint). A Heddle newer than the pack's comes in with `--add <jar>`.
