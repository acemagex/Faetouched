# Heddle: a script type follows a reload (B-096)

Heddle 0.3.0's promise that a type registered from a server script follows each reload of the scripts, with nobody reading a data file again, checked headless. It is not a test world row because a reload in mid-run reloads the test world's runner too, which then marks the running test cut off (`minecraft/kubejs/server_scripts/test_world/runner.js`); the runner belongs to the test world's session and is not changed for this.

How it works: the test world's `h2_heddle_scripts.js` registers `faetouched:h3_stamp`, a quantity returning a number drawn once per load of the server scripts. `commands.json` reads it with `/heddle eval quantity`, runs `/kubejs reload server-scripts`, reads it again, runs `/reload`, reads it a third time. `check.js` reads the console log and passes when the three stamps differ and the loads between them were one and then two (`/reload` loads the server scripts twice; the last load wins).

From the main folder, with the game closed (`heddle-0.3.0.jar` built; while the pack's mods folder still holds an older Heddle, pass `--mods` a folder of hard links to the pack's jars without it, as in [Heddle's testing page](../../suite/heddle/docs/testing.md)):

    node tools/headless-test.js run --flat --tier test --commands prototypes/heddle-reload/commands.json --extra-mod suite/heddle/build/libs/heddle-0.3.0.jar --timeout 15
    node prototypes/heddle-reload/check.js <the run's console.log>

**Results.** 2026-12-02: passed (stamps 689670 -> 777580 -> 618341; one load, then two). A hand-made log whose stamp does not change fails the checker (control). Details on [Heddle's testing page](../../suite/heddle/docs/testing.md).
