# Wards, looked at in a hidden client

One look at the ward block ([Wards](../../knowledge/world/creatures/wards.md)) in the real game: the block and its token, a click with a real key, the lines above the hotbar, a minute of night, and the same world opened again. What a ward refuses and what it costs is asked by the server test W1 instead.

- `look.txt`: the scene, for the client driver of [prototypes/performance](../performance/README.md).
- `count/ward_count.js`: counts the night's natural spawns inside the ward and inside an equal circle without one. It never belongs in the pack.

To run it, put the branch's ward files and the counting script into one folder, and give it as an overlay:

```bash
node prototypes/wards/overlay.js <folder>
node prototypes/performance/run.js copy --work <work>
node prototypes/performance/build-probe.js --work <work> --jars <jars>
node prototypes/performance/run.js ward prototypes/wards/look.txt --work <work> --jars <jars> --overlay <folder> --option key_key.use=key.keyboard.f13 --minutes 12
```

The pictures are in the run's `shots`; the counts are the lines `[wardcount]` in its `latest.log` (KubeJS's own server log begins anew with each world).

## What It Showed (2026-12-30)

Played with the first version of the ward: a reach of 32 blocks and a token for zombies alone, the ward 60 blocks from the player. The scene has been set to today's 64 blocks and the undead token since, and not played again.

One minute of night on flat land, in two circles of the same size. In the run without a ward the driver was too old to press a key, which makes it the control.

| | Zombies that came | Stayed | Other creatures that came | Stayed |
|---|---|---|---|---|
| The ward's circle, no ward there | 53 | 53 | 181 | 181 |
| The ward's circle, imprinted with zombies | 41 | **0** | 192 | 192 |
| The same after the world was opened again (40 s) | 10 | **0** | 56 | 56 |
| The circle without a ward, in the ward's run | 51 | 51 | 180 | 180 |

The block was placed and imprinted with the key, a key held for a second and a half imprinted once, and the lines for asking, leaving, coming in and taking off all showed.
