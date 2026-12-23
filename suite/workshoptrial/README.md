# Workshop Trial (throwaway)

Lets the author try the staff workshop by hand before anything real is built: two staff stands, a cutting block and an attuning stone, with real staves. **It is never merged and none of it is kept.** Every look, sound and number is a placeholder, and it uses Cantrip's own classes, which no real suite mod may do.

It answers three questions from the design (`knowledge/gameplay/diegetic-ui/library.md`):

- **T1:** can the sockets be hit from a normal distance?
- **T2:** are the words better beside the crosshair, or beside the part, with shaders on and off?
- **T6:** does carrying a staff between blocks feel like a workshop, or a chore?

Left out on purpose: turning the staff, looking closer, the page, more than one page of cuts, and nearby stands reading each other (the author has not decided that).

## Setting Up

Only in a world named "Faetouched Test". What lies on a block is **not saved**: it is gone when the world closes or you walk far away. The blocks vanish when the jar is taken out.

1. Stand on flat open ground and run `/workshoptrial`.
2. `/cantrip test station` gives gems and teaches the cuts. `/cantrip test staff 1` and `/cantrip test staff 2` give two ready staves.

## What to Try

1. **Set a staff down:** click a stand with it. Click the shaft with an empty hand to take it back.
2. **Sockets (T1):** stand where you naturally would and look at each gem. Click with an empty hand to take it, and with a cut gem to set it. If they are hard to hit, try `/workshopview size 1.3` (0.5 to 2; 1 is normal).
3. **Words (T2):** `/workshopview words part` puts them beside the part, `/workshopview words crosshair` puts them back. Try both with shaders on and off.
4. **Cut a gem:** click the cutting block with raw gems, then hold click on one of the gems floating above it. Look away halfway: it should stop.
5. **Compare:** hold one staff and look at the gems of the other.
6. **The round (T6):** cast until your staff is empty. Take it to the stone and click to recharge, set it on a stand, cut a gem, set the gem, take the staff back. Then hold click at the stone with the other staff to make it yours.

## Building

`sh ./suite/gradlew -p suite :workshoptrial:build`, then `suite/workshoptrial/build/libs/workshoptrial-0.0.1.jar`. `tools/suite.js check` refuses this branch, since the trial is not in its list.
