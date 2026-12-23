# Workshop Trial (throwaway)

Lets the author try the staff workshop by hand before anything real is built: two staff stands, a cutting block and an attuning stone, with real staves. **It is never merged and none of it is kept.** Every look, sound and number is a placeholder, and it uses Cantrip's own classes, which no real suite mod may do.

It answers four questions from the design (`knowledge/gameplay/diegetic-ui/library.md`):

- **T1:** can the sockets be hit from a normal distance?
- **T2:** are the words better beside the crosshair, or beside the part, with shaders on and off?
- **T8:** one click sends a cut gem from the cutting block to a stand nearby.
- **T6:** does carrying a staff between blocks feel like a workshop, or a chore?

Left out on purpose: turning the staff, looking closer, the page, more than one page of cuts, and a flat page of a stand's neighbours.

## Setting Up

Only in a world named "Faetouched Test". What lies on a block is **not saved**: it is gone when the world closes or you walk far away. The blocks vanish when the jar is taken out.

Stand on flat open ground and run `/workshoptrial`. It places the row, puts the pack's two test staves on the stands (yours with the face towards you empty), fills the cutting block with raw gems, gives you another kind of raw gem and teaches you every cut. Run it again from the same spot to start over.

## What to Try

1. **Sockets (T1):** from where you would naturally stand, look at each gem on a staff. With an empty hand a click takes it; with a cut gem in hand a pale copy shows where it goes, and a click sets it.
2. **Cut:** hold click on a gem floating above the cutting block. Look away halfway and it stops. The cut gem lies on the tray.
3. **Send (T8):** look at the arrow beside the tray. The socket it would fill shows a pale copy, and the words name the face. Right click to send. Left click points it at another place, a full one included.
4. **Staves (T6):** click a stand's shaft with an empty hand to take the staff, and again to set it down. Click the stone to recharge; hold on it to make the staff yours.
5. **Words (T2):** `/workshopview words part` puts them beside the part, `/workshopview words crosshair` puts them back.

`/workshopview size 1.3` makes the parts bigger (0.5 to 2). `/workshopview state` prints what your game believes, for a miss nobody can explain.

## Building

`sh ./suite/gradlew -p suite :workshoptrial:build`, then `suite/workshoptrial/build/libs/workshoptrial-0.0.1.jar`. `tools/suite.js check` refuses this branch, since the trial is not in its list.
