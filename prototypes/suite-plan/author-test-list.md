# The author's test list

What is waiting for you in the game, and nothing else. Say only what is wrong: "A2 ok" closes A2, and a line you say nothing about worked. **A2.3** is step 3 of A2. "Choose" lines are the decisions only you can make. The rules this list is written by are in `knowledge/guides/testing/dev-loop-and-author-checks.md`, "Nine Rules for Writing Author Playtest Checks".

In your game: Heddle 0.39.0, Dwindle 0.13.0, Qualia 0.15.0, Knack 0.4.4, Stint 0.33.0, Lode 0.2.3, Trellis 0.7.1, Instinct 0.41.0, Haft and Helm 0.7.0, Anneal 0.4.0, Cantrip 0.27.0, Helve 0.8.0, Hand and Hearth 0.10.0, Pollard 0.8.0, Nock 0.7.3, Effluvia 0.1.0, Cotter 0.3.0, Tendon 0.3.2, Snag 0.1.1, Gobo 0.1.0, Wicket 0.13.0, Faetouched Fixes 1.44.0, Immersive Portals 6.0.7 and Unium 2.1, on the mod list you finalised on 2026-12-17 and Java 25.

---

## Ready now

Every test has a number, A for author test, and keeps it: a new one goes to the end and takes the next. Next free: **A58**.

**Play first:** A57 (the new castle), A51 (the door in it) and A49 (carving), then A46, A47, A52, A53 and A56 (the tiny house, tiny building, furniture, grades, light), A54 (patterns on the board; it takes in A48), A55 (sea silk), A42 (the tracing table), A41 (good metal and wood), A2 (armour) and A3 (moon silk).

### A2. Armour: the knee plate and the sheet of mail (Anneal 0.2.1, Stint 0.30.0)

Any world with commands allowed. Stand on flat, open ground and look level. Paste:

```
/anneal setup
```

It puts a small forge three blocks ahead of you, with the **anvil on the right**, gives you a hammer and switches you to survival. Then:

```
/loot give @s loot faetouched:armour_rings_kit
```

**The plate.** This gives you a flat sheet that is already hot, so go straight on. It stays hot enough for about 40 seconds:

```
/anneal piece faetouched:armour_knee 1140
```

1. **Hammer it.** Use the hot sheet on the anvil, take the hammer and hit the bright rings. Each blow takes one ring away and bends the sheet. The twelfth makes the knee plate.
2. **Turn it.** When the bright rings lie on the far side, hold use on the sheet and look to one side. It turns with your look, and your view stands still.

If it gets too cold, the rings disappear and a blow would crack it. Tap use to lift it off and paste the last command again for a new one.

**The mail.** Put a board on top of any block and use the loose rings on it.

3. **Link a row.** Hold use at the bright link and look along the amber path. The rings close behind your look, and the row ends with the sound of chain.
4. **Flick the next row.** It runs back the other way. One quick flick should take the whole row.
5. **Stop halfway.** Let go in the middle of a row, look away, then go on from there. Nothing should be lost.
6. **Move it.** Sneak and use it with an empty hand. Put the second board against the *side* of a block, lay the rings there and finish the sheet. It should be as far along as it was, and the last link turns it into a sheet of mail.

**Choose:** how big should a sheet be for real armour? This one has 12 by 12 rings and takes 11 drags. You wanted about five minutes for a whole chest.
- **a)** 8 by 8 rings, 7 drags (my pick)
- **b)** 6 by 6 rings, 5 drags
- **c)** 12 by 12 rings, 11 drags, as it is now

Known: every look and sound is a placeholder. If something can't be seen, look at it and run `/anneal look` for the plate or `/stint client` for the mail, and send what it prints.

### A3. Moon silk, from the moth to the cocoon: care decides (Hand and Hearth 0.9.0)

Any world with commands allowed, open and even ground, not in a birch or flower forest. Run `/function faetouched:try/moon_moths`: it turns you south, makes it night, and sets out two bare bamboo frames, two lilies of the valley and two moon moths. You get silver birch leaves and eight eggs.

1. Click one frame with a silver birch leaf, once: it becomes a lined one, with a rustle, and no block of leaves is placed.
2. Watch the moths: each flies to a lily, drinks, then flies to the lined frame and lays eggs on it. Eggs can lie there after half a minute or only after three, since they search by chance. None after five minutes is a fault. Once eggs lie there, run `/kill @e[type=faetouched:moon_moth]`, so that no more are laid, and take eggs off with an empty hand until two are left. Give this frame no more leaves.
3. Line the other frame too, lay three of your own eggs on it, and click it with leaves until it takes no more (15). Run `/tick sprint 6200`: silkworms lie in both frames. Try to pick one up: it stays.
4. Run `/tick sprint 12200`. In the full frame all three have spun themselves in: take one off, and the Moon Cocoon says "Grade: fine". In the other the two worms still lie there, starved. Give them six leaves and run `/tick sprint 12200` again: now they have spun too, and their cocoons say "Grade: poor".
5. In EMI, look up how moon silk is made, then open the pages of the leaf-lined frame: between them they say how to get from the moth to the cloth, and that a worm without leaves spins worse.

Known: shapes, pictures and movements are placeholders. Steam has no easy source yet, so take the cocoons off by hand; a hopper gets only those that steam has loosened.

### A4. The first factory (the Bone Works; Heddle 0.33.0)

In creative, on open ground of a test world with commands allowed.

1. Run `/faetouched_factory kit`. Hold the schematic, right-click the ground to set its outline, hold Alt and scroll to "Print", and right-click. The frame stands, with eight places left open.
2. Sneak and right-click the block with the grate (the controller) with an empty hand. Every open place shows a blue ghost, and all of them brighten and dim together. Put bricks into two of them: those ghosts go.
3. Walk more than 16 blocks away. The other ghosts shrink and fade, and a chime sounds.
4. Hold the mouse over the controller (the block with the grate) in your inventory and press R. EMI shows three short pages: what the factory makes, how to build it, and how it runs.

**Choose:** are the blue, the pulse and the chime right, or should they be stronger, weaker or slower? And is anything on the pages missing, too long or unclear?

Known: the blocks, goods, numbers and the chime are placeholders, and so are the words of the guide pages. To see it work: fill the last places, put the cogwheel behind the factory against the middle of its second layer, the motor under it facing up, and click the block on top with the bones. If step 1 says the command is unknown, the factory's switch is off (`minecraft/local/first-factory.json`).

### A5. The Sheerie, a light over the bog (Instinct 0.35.0 or later)

A world with real land, not a flat one, commands allowed, and **with sound on**. In creative, run `/time set midnight` and `/locate structure minecraft:swamp_hut`, and click the place in the chat to go there. Then change to survival: nobody in creative is led.

1. **One that came by itself.** One should drift about 30 blocks from the hut. Look round for its light; `/sheerie info` says how far off the nearest one is. Up to three others may drift there too.
2. **Led kindly.** Run `/sheerie kind`, go to within 16 blocks of it and follow, but don't step right up to it: then it goes out. It should lead you to the hut and brighten there.
3. **Led slyly.** Go about 30 blocks away from the hut, face open ground and run `/sheerie spawn`, then `/sheerie sly`. Give it half a minute to look round, and follow. It should lead you into deep mud and go out. If it only drifts, there is no deep mud near: leave this step out.

**Choose:**
- While one leads, a low hum is heard every three seconds. It is a placeholder, one of the game's own amethyst sounds, and nobody has heard it in the game yet. Is it **a)** the right kind of sound until yours comes, **b)** right but too loud, too soft or too often (say which), **c)** the wrong kind?
- The minimap marks a Sheerie while it shines, as it marks every creature, and leaves it out while it is dark. **a)** Keep that, **b)** never mark one. We would pick b: you should find it by its light, not on the map.
- Is anything too fast, too bright, or are there too many? Each is one number.

Known: the look, the sound and all numbers are placeholders. It never hurts anybody. If they get in the way, set `"appears": false` in `kubejs/data/faetouched/sheerie.json` and run `/reload`; `/sheerie remove` takes away those within 64 blocks.

### A6. The Sheerie in a jar (Instinct 0.40.0)

Commands allowed, in **survival**: in creative the full jar lands in another slot. Take a jar with `/give @s supplementaries:jar`, then run `/time set midnight`, stand on open ground away from lamps, and run `/sheerie spawn`.

1. **Catch it.** Crouch, creep right up to it and click it with the jar. It should hang still and let you. If you walk up to it, it should go out.
2. **Put the jar down.** Sneak and click the ground. The jar should light up in the Sheerie's colour, by day too (`/time set noon`).
3. **Let it out somewhere else.** Take the jar up again and click a block with it. It should drift there, and still be about there the next night.
4. **Carry it at night.** Hold the full jar and walk. The ground around you should be lit, and dark again once you put the jar away.

**Choose:**
- One that is leading you waits when you crouch near it, for up to 15 seconds, and then goes on. Is that **a)** right, **b)** too long, **c)** too short?
- Is the light of a jar on the ground **a)** right, **b)** too bright, **c)** too weak? It is 12; a torch is 14.

Known: every look is a placeholder.

### A7. Tuning a creature (Instinct 0.40.0)

In creative, on open ground of a test world. Run `/leshy spawn`, look at it and press F7. **F6** goes from the panel to the full screen to off, **F4** gives you the mouse for the panel and takes it back.

1. Press F6, then go into survival and let it hunt you. With F4, turn a number that bothers you. Does it act by it at once, and go on with what it was doing?
2. Drag `sneak_range` under "Whom it notices". Does the amber ring on the ground help you to judge the distance?
3. Press F6 for the full screen and choose "howl", then "Now": it howls. Under "grab" switch the green box off: it grabs you no more. "All back" undoes all of it.
4. While you play with the panel open, Choices is hidden, and it is back with the mouse. Which do you want: **a)** as it is, **b)** Choices always there?
5. Turn "gravity" under "leap", then run `/leshy course` and let it leap: more has it jump higher and come down harder, less keeps it flat.

Save only what you like better than before: it is written into the creature's file. Without Save it is gone when you leave the world.

Known: a pace other than the file's makes its feet slide, since its clips belong to the pace. The numbers have the names from the files; plain names come later.

### A8. The first golem (Stint 0.32.0, Nock 0.7.2)

Any world with a bit of flat open ground, in creative, your off hand empty. Golems ship switched off, so: `/stint golem on`, then stand still, look ahead and run `/stint golem setup`. A fletching table stands two blocks before you, a chest and a hearth beside the block between you and it, and all you need is in your bag. Then `/gamemode survival`.

1. **Teach it.** With the Remembering Charm in your off hand (F), click the table with a flint and tap the arrow true. Then right-click with a blank recording: it now holds your sheaf.
2. **Wake it.** Click the hearth with the coal, set the golem body on the ground between chest and hearth, and right-click the golem with the recording: it nods, and makes the same sheaf again into the chest, each tap the same short time after the last, however long you paused. No words stand beside its taps.
3. **Read its body.** Take the flint out of the chest and wait for the sheaf in hand to be done: from a few blocks off, can you tell what it lacks? Put the flint back.
4. **Put its fire out.** In the middle of a sheaf click the hearth with an empty hand: it slumps, its eyes dark. Click again: it goes on with the same sheaf.

Known: how fast it taps is a placeholder. Body, stances, hearth, items, sounds and names are placeholders, and nothing has a recipe. It works at one station and never walks. Crafts that need a tool in the hand, and carving, can't be handed to it yet. If its stance leaves you guessing, `/stint golem look` says the reason in words. When you're done: `/stint golem off`.

### A9. Flax and wool, by hand and by machine (Hand and Hearth 0.8.1)

Any world, open and even ground. Run `/function faetouched:try/textiles`: it turns you south and sets everything in front of you, from left to right two machines, the retting vat, the scutching board, the hackle, the wheel and a sheep. Everything is worked with the use key; no menu opens.

1. Click the flax into the vat four times, then the water: it begins to ret, and gas rises from it. No need to wait for the end.
2. Lay a retted flax on the board and hold on its blade, at the right, until it says "Bright". Lift it with an empty hand: its quality is fine.
3. Lay that on the left of the hackle and hold on the teeth, at the right, until it says "Sleek". Two clicks lift the long fibre, then the tow.
4. Lay a fibre on the right of the wheel and hold on the wheel, at the left. Stop at "Fine thread" and lift it; go on too long with the second one and it snaps.
5. Click the front of the nearer machine with an empty hand: it says which block is missing and where. Set the brick there and click the machine with the rest of the retted flax. Fibre and tow pile up behind the second machine.
6. Shear the sheep: its wool says "Grade: fine".
7. In EMI, look up how linen is made and go back step by step to the flax.

**Choose:**
- A linen lining dries a doublet three times as fast as others. Keep three, or another number?

Known: shapes and pictures are placeholders. Retting to the end takes half a day in the vat and a day in a pond. Lanolin, which washing wool gives now and then, has no use yet.

### A10. Thistledown, from the bed to the gas

Any world, open and even ground. Run `/function faetouched:try/thistledown`: it turns you south and sets out a bed of three thistles before a fan that stands still: a ripe one, a silvered one and a growing one. Above the first two, on your side of the bed, hangs a gas collector each.

1. Pull the lever: the ripe and the silvered thistle let their down go into the collectors and are young again.
2. Look at the two collectors with Jade's overlay on (it is off in the pack; numpad 1 turns it on, unless you changed the key): both hold thistledown, the silvered one's says "Grade: fine", and the other's has no grade line, since it is plain.
3. Give the growing thistle bone meal while the fan blows: it withers.
4. In EMI, look up how thistledown silk is made, then open the page of the thistle seeds: between them they say how to get from the grass to the cloth.

**Choose:**
- Fine down comes from leaving a ripe thistle to stand until it turns silver. Keep that, or should the grade come from somewhere else?

Known: shapes and pictures are placeholders. The silk softens a fall as a lining; the number is a placeholder too.

### A11. The morning's install (Faetouched Fixes 1.26.0, Snag, and our display by the crosshair)

Any world.

1. Break a block or two with Haft and Helm's pickaxe or work a vein: our mods' own display shows by the crosshair again. It was switched off (`hide_hud`), and you chose to show it.
2. Put a lead on a Biomes O' Plenty boat, tie it to a fence, leave the world and come back: the boat is still tied.
3. Play for 20 to 30 minutes, over new land and over land you know. Then type `/snag` and open the link it gives: the page says what stuttered and which mod it was. Say where it is wrong, or where you could not tell what it means.

Known, no need to try: the game now guards Create's items while it starts, and Create's drawing helpers run at the higher priority from every start.

### A12. Gases on their new engine (Effluvia)

Any world, creative, open ground. Run `/effluvia put faetouched:steam 24`: steam appears three blocks above you.

1. The cloud drifts and spreads as it did before the switch.
2. Fly into it: your view takes the gas's colour, stronger deeper in.
3. Place a gas collector and a gas vent, and right-click both: their screens open, and the collector fills beside a cloud.

Known, no need to report: gas that stood in collectors from before the switch is gone, and in steam with shaders the picture changes slightly at the cloud's edge.

### A13. Felling a tree by hand (Pollard)

Beside any tree with a trunk of about a block. Run `/function faetouched:try/felling`.

1. Trees stand leaning a little, each its own way, and the outline and the crosshair follow the wood you see. Hang the plumb line on a trunk with a right-click: it shows which way and how hard.
2. Sneak and right-click the trunk with the axe on the side it leans to. Cut the notch along the two lines, then hold on the far side and let go when the trunk creaks: it falls towards the notch.
3. Fell one against its lean: it asks for wedges first, and then falls your way too.
4. Sneak and right-click the log with the axe: hold on limbs to take them off, then hold on the stem to cut it in two.
5. With a wedge in your other hand, hold on a trimmed length: it splits into staves.

Known: no recipes yet, and all looks and sounds are placeholders.

### A14. Bows and arrows (Nock)

Open ground, survival. Each command sets its place two blocks ahead of you.

1. `/nock setup`: bend the bow on the stick and shave the stiff parts until both arms bend alike.
2. `/nock setup arrows`: put arrows together at the fletching table and shoot some.
3. `/nock setup unstrung`: shoot the longbow in your pack once. Its string gives way and the bow stays; string it again on the stick.

### A15. One staff, from a tree to a cast (Cantrip, Pollard)

Any world, beside an oak or birch with a trunk of about a block, your bag empty. Run `/function faetouched:try/tree_to_staff`: it gives just enough of everything but wood.

1. **Wood.** Fell the tree by hand, chop its log to pieces with the axe and pick the wood up. You need six logs.
2. **Everything made.** Make a crafting table and, with only the recipe viewer to go by, the carving tool, tracing table, study, cutting block, staff stand, attuning stone and raw gem. All can be made from what you carry.
3. **The staff.** Set down a log with two free blocks above it, strip it with the axe, use the carving tool on it and take chips with the left button until the staff is free (sneak and turn the wheel for larger chips).
4. **Glyph and spell.** Use the staff on the tracing table and follow the line with the right button held. Then use the study with an empty hand and follow its line.
5. **Gem and cast.** Lay the raw gem on the cutting block, hold on its mark, set the cut gem and the staff on the stand, take the staff up, hold it to the attuning stone, and cast.

Known: shapes, stations, recipes, glyph and spell are placeholders. A chip out of the stave itself breaks the staff: two logs are left over for another try.

### A16. A garden, from staking to harvest (Trellis)

On flat, open grass. Run `/function faetouched:try/garden`.

1. **Stake.** Right-click two opposite corners with the gardening tool, about 10 blocks apart: four pots and a tool hang in the air before you.
2. **Begin.** Click each pot with another seed in hand, then hold on the tool for a second. You have nine minutes.
3. **Plant.** Sneak and scroll to change the tool's mode. Till soil with the mattock, then click an empty tilled tile: the ring of seeds opens in the world, in front of everything, and stays steady as you move. Set a Dewcap and a Glimmerbean side by side. Two quick clicks plant the last kind again.
4. **Water and harvest.** Water what looks dry. Right-click full-grown plants with the fist: they give mana and grow again. Hold the button on a tile for a moment instead: the ring of what mana buys opens.
5. **Breed.** With 30 mana, and the Dewcap and the Glimmerbean both full grown, click one and then the other with the brush. In time you hold a Moonbell seed.
6. **Win.** Plant the Moonbell and water it. Once it is full grown the garden is won, and what stands there is yours to break for seeds.

Known: the plants, their looks and all numbers are placeholders.

### A17. Stations (Hand and Hearth)

Creative, open ground. Each command sets its station in front of you: turn a quarter before the next.

1. `/handandhearth trial`: lay hides on the empty rack. Each click makes it a step higher, and an empty hand takes the top one off.
2. `/handandhearth trial surface`: the words at each place on the table fit what lies there, and a ghost shows what in your hand would fit. The small arrow on the rack moves the bricks to the table.
3. `/handandhearth trial vessel`: the pot's lid lifts and shuts with a click.
4. `/handandhearth trial site`: hold on the wheel's crank. The wool is spun, and the wheel stops soon after you let go.

If something looks wrong, run `/handandhearth look` while looking at it and send its lines.

### A18. A stone vein worked by ear

Run `/vein ear tin`: a tin vein grows above your head. Tap it with the left button and listen for the one hidden flaw, then strike there with a right-click.

**Choose:** should every stone tin vein work like this from now on? A. Yes. B. Not yet, and say what is missing.

### A19. The Leshy hunts with its hounds (Instinct)

On open ground with a few trees or hills, in survival. Run `/leshy spawn`.

1. As it begins to hunt it stands up and howls, and a little over a second later three hounds come: from behind something near, running in from farther off, or, where nothing hides them, up out of the ground.
2. Get away over ledges and gaps: it climbs and leaps after you by itself.
3. When it grabs you, your view is turned to it. Then it throws you.
4. Get out of its reach until the hunt is over (about ten seconds without seeing you): the hounds run off.

Known: every look, sound and number is a placeholder. A hound's muzzle is dark for a moment as it comes out of the ground.

### A20. Tools and armour put together from pieces (Haft and Helm)

Run `/haftandhelm kit pieces`, `/haftandhelm kit armour` and `/haftandhelm kit cloth`, and place the mending bench.

1. Lay a pickaxe head, a handle and a wedge on the bench, in any order: they become a pickaxe. Flint takes it apart again.
2. Lay the doublet's cloth, a lining and string on it: they become a doublet. A plate or mail goes over it.
3. Take the lining out with a stick, and put a dyed one in: the doublet says in its tooltip what it gives now.
4. Wear a doublet through a few fights or falls: its parts wear one by one, and what is worn can be mended on the bench.

Known: no recipes yet, all looks are placeholders, and garments for legs and feet are not made yet.

### A21. The spell effects editor (Gobo)

Run `/gobo new mypack:sparks`.

1. The editor opens with a spell of six moments. Put an effect under one of them, and give it the colour "Gem or wood".
2. The panel "Spell" under the list says whether the game can play it, and plays one moment alone.
3. Save, close, and open it again with `/gobo open mypack:sparks`: it is as you left it.

Known: what isn't saved is lost if you close the game, or die, with the editor minimised.

### A22. What the Leshy thinks (Instinct's debug view)

On open ground, in creative. Run `/leshy spawn`.

1. Look at it and press F7: its state and the reason for it stand over its head, and a panel at the left edge shows what it is waiting for, green where a part holds and red where not.
2. Run `/instinct show senses`: rings on the ground show how far it senses you, and a green line the edge of its area.
3. Go into survival and let it hunt you: the blue line is the way it follows, a pink arc a leap or a climb.
4. Run `/instinct show pack` once its hounds are there: each one's part, its place, and whose turn it is.
5. When it has done something odd, press F8: the view stops. Left and Right go tick by tick, Up and Down from one change of state to the next, and a white outline shows where it stood then. F8 again goes on.
6. Press F7 on it again, or run `/instinct show off`: all of it is gone.

Known: `~` before a value means that the Leshy hasn't looked lately, and `?` after it that it hasn't looked since you watch. All commands: `suite/instinct/docs/debug-view.md`.

### A23. The Leshy keeps to its land (Instinct)

On open ground, in survival. Run `/leshy spawn`. With `/instinct show senses` (A22) a green line marks the edge of its land.

1. Let it hunt you and run more than 48 blocks from where it stood: it stops at the edge and never crosses it, though it sees you.
2. Build a roof high over a place in its land and stand under it: it still hunts you.
3. Go into a cave more than 15 blocks under open ground in its land: it leaves you be.
4. Out of its land run `/leshy come`, and once it is there `/leshy stay`: it comes, stands a while, then strolls home by itself.

Known: one that stood in your world before this version measures its land the first time it loads again.

### A24. The Leshy finds its own way (Instinct)

In creative, beside a house or a steep hill with open ground about it. Run `/leshy spawn`, then `/leshy alone`. Press F7 while you look at it to see its way as a blue line.

1. Walk about 30 blocks off, so that the house or hill lies between you, and run `/leshy come`: it jogs and sprints round the corner in one line. It doesn't slow to a walk at the bend, run into the wall or look to and fro.
2. Stand on a ledge three blocks high and run `/leshy come` again: it climbs up with its hands.
3. Run `/leshy course`, which puts you in survival, 30 blocks up: it leaps the gap to you. Go up the steps behind you: it leaps up the ledge after you. `/leshy course off` takes it away.

### A25. The hounds find their own way (Instinct)

In survival, on the bank of a pond or river at least three blocks deep. Run `/summon faetouched:hound`: it hunts you at once. Press F7 while you look at it to see its way as a blue line.

1. Swim out to where it is deep: it runs in after you, sinks, and comes along the bottom. Stay there for half a minute: it doesn't drown.
2. Get out and run round the corner of a house, a rock or a steep hill: it follows you round in one line. It doesn't run into the wall or stop at the bend.
3. Shut yourself in a room of 3 by 3 blocks with one, or stand at the bottom of a small pond with it: after some 8 seconds it stops before you, opens its jaws and bites from where it stands, then again every few seconds. Step aside as its jaws open: it misses.

`/leshy remove` takes it away. Known: hounds don't swim up to you, they stay on the bottom. They sink slowly: about ten seconds for five blocks. Where every bank is higher than the water, they can't get out again.

### A26. Less than a pixel tall (Dwindle)

In survival, beside a house, with a bow and some stone. Run `/give @s dwindle:draught 4` and drink one: you are 1/32 of yourself, and the chat says how to grow back.

1. Stand beside a block: you are as tall as nine tenths of one of its pixels. `/dwindle size @s 0.0625` and `/dwindle size @s 0.03125` switch between the old size and this one; pace and reach are the same at both.
2. With shaders on, look along a wall you touch, and at far hills: you see through no wall, and the hills look as they do when you are big.
3. Hold the left button on a block, place the stone, draw the bow: each time you read that you are too small, and hear a dull knock.
4. Stand in tall grass and point at a chest behind it: it opens.
5. Have a creature chase you, a Leshy too (`/leshy spawn`), and drink as it comes: it loses you, and doesn't grab you. Strike it: it doesn't care, and is unhurt.
6. Press **Home** anywhere, also in a covered hole: you are big, in no block.

Known: with shaders off, trees far away (about 160 blocks) show a few thin dark lines. The draught is a stand-in with one of the game's pictures and no recipe; what it is in the end is yours. Tools and spells in the hand are still drawn full size. If the places where you last had room have been walled up since, Home puts you where you would wake after a death: your bed, or the world's spawn.

### A27. Tiny on wings and up walls (Dwindle 0.5.0, Faetouched Fixes 1.36.0)

In survival, with Icarus' wings, a hang glider and `/give @s dwindle:draught 8`. All you do as a tiny player should feel like the same thing, only slower and smaller.

1. Drink, and jump off a roof with the wings on: you fly. Press **Home** in the middle of it: you are big, where you were, and fly on. The same with the hang glider.
2. Drink again. Walk into a tree's bark, a cobblestone wall and a curtain: you climb them. Sneak: you hold on. Let go of all keys: you slide down. Planks and a stripped log give no hold.
3. Beside a smooth wall: jump, cling with the wall jump's key and leap off. Then jump twice in the air.
4. In creative, fly about tiny.
5. Choose the speeds: `/dwindle try glide 0.35`, and the same with `fly`, `climb`, `jump`. `/dwindle try all back` is as shipped.
6. Look from behind (F5): sprint, land from a roof, eat, fly the jetpack. Dust, crumbs and smoke are as small as you are.
7. Walk under a wooden fence's rails and through a closed gate. Grow right beside the fence: you don't end up inside it. Macaw's, rope and mesh fences stay walls.
8. Walk through a berry bush and a cobweb: only what is drawn pricks and holds. Drop a stick: it comes to you only when you stand beside it.
9. Listen to your steps, bites and splashes. `/dwindle try loud 0.6`, `pitch 1.3` and `tempo 1` change them.

Known: the leap off a wall and the second jump go by `jump`, the hang glider and the jetpack by `gravity`.

### A28. The staff workshop (Cantrip 0.27.0, Helve 0.8.0)

Any world, open ground, your main hand empty. Run `/function faetouched:try/workshop`. Place the two staff stands with the cutting block between them, and the attuning stone and the reading stand beside them.

1. **Staff stand.** Set one staff on each stand with a click; the one with the empty face is yours. Walk past and look about: nothing has words. Click the foot of a stand, then look at the shaft, the head, the grip and each face: the words stand beside the part. Look away: they go after 3 seconds. Click a gem with an empty hand to take it off and click again to set it. Click the ring at the foot: the staff turns.
2. **Looking closer.** Look at a gem and press M: the view comes nearer, and a sheet stands left of the gem with everything the words leave out. Look at another face, then walk round: the sheet comes along. M again ends it.
3. **Cutting block.** Lay the first kind of raw gem on it. Its cuts hang over it in an arc, with a last mark for those you haven't found. Click one: now each tells its name as you look at it. Hold the button on a cut until it is done.
4. **Sending.** Look at the arrow beside the tray: it marks the empty face of your staff, with words if you have just worked there. Click it: the gem flies there. A left click points it at another place first.
5. **Attuning stone.** Take the other staff to the stone and hold the button: it is yours now. Cast with it, and click the stone: it is full again.
6. **Reading stand.** Look at the book and press M, click its halves to turn the page, and click a bookmark. Then put the curio on, use the spellbook from your bag and press "What you wear".
7. **An old station.** Only if one still stands in a world of yours. Go to it by day: a staff stand is in its place, with the staff on it. Is the stand as bright as the blocks around it, or dark? Then click what lies at its foot, if anything does: all of it goes into your bag.

Known: all shapes, sizes, sounds, texts and recipes are placeholders. The old station and its screen are gone: every old one is a staff stand now, in chests too.

### A30. Slower wings (Faetouched Fixes 1.37.0)

In your own world, in survival, with Icarus' wings on, high above open land. Everything is at half the speed you know. `/faetouched_flight` shows the numbers, and `/faetouched_flight speed 10` or any other changes them at once, while you fly, and for good; `/faetouched_flight back` undoes it.

1. Hold forward and keep your height for a while: as fast as a good horse, and gliding straight ahead 20. Is that the pace you want between places?
2. Look straight down for some seconds, then pull up: you should feel the speed carry you on and fade, never stop short.
3. Climb as steeply as you can.
4. The same with a plain elytra.

**Choose:** the speed, by trying: 7.5 is a boat, 10 an average horse, 12.6 is set now, 25.2 is flight as it was, held by the limits alone. Above 12.6 a glide gets no faster unless you raise `level` too, and beyond 20 new land may fall behind.

Known: the hang glider, the jetpack and creative flight are as they were. Wings never tire, and heavy armour doesn't slow them.

### A31. The ward block

In creative, on open ground of a test world. Run `/give @s faetouched:ward` and `/give @s faetouched:ward_token_undead`.

1. Place the ward and right-click it with the token: you read that undead are imprinted. Walk more than 64 blocks away and back: a line tells you each time.
2. Run `/time set midnight` and wait about 80 blocks from the ward. Around it spiders, creepers and endermen appear, but no zombies or skeletons. A zombie spawn egg still works there.
3. Right-click with the token again: the imprint is off. Break the ward: it drops itself.

Known: block and tokens are placeholders, and undead from outside can still walk in. The other tokens end in `_spiders`, `_creepers` and `_endermen`.

### A32. The land of a guardian (Instinct 0.31.0)

In creative, on open ground of a test world. Put a chest, a door and a lever down first. Then run `/leshy spawn` and `/instinct guard set @n[type=faetouched:leshy]`.

1. Try to break a block, place one, throw the lever and pour out a bucket of water: each is refused with a short sound, a spark and a few words above the hotbar. The chest and the door open.
2. Walk out, more than 48 blocks from where it stood, and in again: you read whose land it is as you come in, and that you leave it two blocks beyond the edge. Go to and fro along the edge: the words don't come again and again. All along the edge a few pale motes come and go in the air, near you only: no wall, and none in the ground.
3. Look at the edge by day and by night, with your shaders on: too few motes, too many, too bright, or right?
4. Out there, take a bow and shoot at it: it takes no harm, and the words say why.
5. Hurt it, then fly 500 blocks away and come back: there is one Leshy, where you left it, and it is whole again. The same after you leave the world and join it again. Its land was locked all the time.
6. Run `/kill @n[type=faetouched:leshy]` while you stand in its land: you read that the land is free, and you can dig there. Fly away and back once more: no Leshy.

Known: sound, spark, words and motes are placeholders. If you see no motes at all, run `/instinct guard edge` beside the edge and send its lines. Water and lava that flow in, fire, dispensers and Create's drills are not stopped, as you decided. `/instinct guard free` frees the land you stand in, and `/instinct guard list` says where each guardian is.

### A33. A place for a guardian (Instinct 0.32.0)

In creative. Leshies appear by themselves now, in large forests that nobody had explored before, about 2 km apart. This is how you see whether their places are good. Fly to a large forest, more than 1,000 blocks from where the world begins, where you have not been for longer than 5 minutes.

1. Stand on the ground in the middle of it and run `/instinct guard judge faetouched:leshy`. After some seconds you read what it found, and everything that is against this place, with one spot of each kind to go and look at. Try a few places: a flat wood, a steep one, one beside a village. Is it right each time? About one place in ten is good, so look for a wide, even wood.
2. Where it says "A good place", run `/instinct guard place faetouched:leshy`: a Leshy stands near you, and its land is locked.
3. Fight it there in survival. Does the land fit the fight: room enough, nowhere to stand out of its reach?

Known: the numbers are placeholders, not yet yours. A place may have 50 blocks of land where the Leshy can't reach you (of about 7,000), 100 in crevices too narrow for it and 50 in pits; and how many Leshies there are is one number in its file. Forests are those the game's own tag names, so some of the mods' woods may be missing. `/instinct guard free` frees the land you stand in.

### A34. The Magic tab in the visualizer (B-234)

Open the visualizer's **Magic** tab. Add an entry under Gems, and a field on it with a few lines of text. Duplicate the entry, and on another entry try "Add the same fields as …". Reload: everything is still there. Say only what is wrong or awkward; from then on it is yours to fill in.

### A38. A world that can hurt you (Wicket 0.8.0)

Only step 3 is left. Any world with commands allowed that you could bear to lose, entered through the castle's door, in survival. Paste this, then go on at once:

```
/effect give @s minecraft:poison 120
```

Escape, "Save and Quit to Title", and stay in the hall.

3. Choose the same world again. A few seconds after the world is there, the poison hurts you over there, and you are pulled through the door into it.

Known: leaving a server goes the old way.

### A41. Good metal and clear wood, side by side (Haft and Helm 0.7.0)

Any world with commands, on flat, open ground. Run `/function faetouched:try/grades`. It turns you south and switches you to survival. Two tillering sticks stand there, each with a bow, and stone to the left. You get a poor and a fine sword, a poor and a fine pickaxe, a drawknife and a clear bow stave.

1. **Read them.** Each says in plain words how it was made, for example "finely forged, stays keen much longer".
2. **Dig ten blocks of stone with each pickaxe,** the poor one first. Both start almost dull. The poor one turns dull after about five blocks and gets slower; the fine one is still only "worn" after ten.
3. **Draw the left bow, then the right one.** Hold until the wood creaks and let go at once. The left one is plain wood, and its string stops in the first notch. The right one is clear wood and reaches the second.

Known: the attack number in the tooltip doesn't change with the grade, only the blow does. Graded pickaxes come only from this command for now. If a bow does something else, stand at it and send what `/nock look` prints.

### A42. The tracing table (Stint 0.31.0)

Survival, any world with commands, your bag not full. This gives the table and a staff with the first frame, ready to trace:

```
/loot give @s loot {pools:[{rolls:1,entries:[{type:item,name:"stint:tracing_table"}]},{rolls:1,entries:[{type:item,name:"faetouched:cantrip_staff",functions:[{function:set_components,components:{"cantrip:staff":{frame:"faetouched:f1"}}}]}]}]}
```

1. **Trace.** Set the table down and use the staff on it: it lies flat and large on the top. Hold the right button and follow the lit line to its end.
2. **Roll it over.** Click a small arrow beside the staff, or press an arrow key: the staff rolls onto another side, and that side's line lights up.
3. **Closer.** Press M: you look down on the table. Trace a little there, and press M again to come back.
4. **Take it back.** Sneak and right-click with an empty hand: the staff is in your hand, with what you traced on it.

Known: the table's look and its sounds are placeholders. The old "Test Tracing Table (glyph L1)" is still in the game and still works; don't use it for this.

### A43. A good block stays good (Qualia 0.12.0)

Any world with commands allowed. Stand on open, even ground and run:

```
/function faetouched:try/textiles
```

It sets you to survival, turns you south and gives you shears. The white sheep on the far right has a fine fleece. The machines are not needed here.

1. Shear the sheep and pick up the wool. It says **Grade: fine**.
2. Place one of the wool blocks, break it again and pick it up. It still says **Grade: fine**.

Known: only the block itself gives its grade back. If breaking it drops something else, as ore does, the grade is lost. Stripped, waxed and weathered blocks keep theirs. Looking at a placed block doesn't show its grade yet. Sand, gravel and other falling blocks lose theirs, and so do blocks moved by a Create contraption.

### A45. The guide book (Faetouched Fixes 1.42.0)

In any world, in creative, with an empty inventory. Run `/faetouched_factory kit` once.

1. Open your inventory: a brown "Guide Book" lies among the factory's blocks. Hold it and right-click. Its first page says "The crafts of this world" and has a picture of the factory on the right.
2. Click that picture, then "Bone Works". The factory turns slowly on the left page, all its blocks drawn, and nothing covers the words below it.
3. Turn the page with the arrow at the bottom right. The right page says how to build it. Do what its first sentence says: an outline of the factory stands on the ground.

Known: the words, the look of the book and its cover are placeholders. A red "!" marks what you haven't read yet, and the book icon beside the factory is Patchouli's own index.

### A46. The tiny house as an item (Dwindle 0.10.0)

Flat, open ground in a world with commands allowed, in survival. Then:

```
/dwindle house
```

1. Right-click the chest at the back wall and put something in. Then press Home to grow back.
2. Stand before the door and break the house with your hand. One item falls: look at it on the ground, in your hand and in the bag.
3. Turn to another side and set it down. The door looks at you again.
4. Type `/dwindle`, walk in and open the chest: your things lie in it.

When done, grow back, and `/dwindle house away` clears the house.

### A47. Building by tiny hands (Dwindle 0.10.0)

Flat, open ground in a world with commands allowed, in survival. Paste:

```
/give @s stone 2
/give @s oak_fence 2
/give @s poppy 2
/give @s dwindle:pouch
/dwindle
```

1. Throw the pouch a few steps away first. Set a stone down at your feet: a tiny one stands there, and a heap with the other 4,095 lies in your bag.
2. Set a fence beside it, and a poppy on the grass. The fence joins the stone.
3. Hold the other button on the stone: after a quarter of a second it comes off and is counted to its heap.
4. Pick the pouch up: the heaps go into it. Hold it, sneak and turn the mouse wheel: name and number of what it sets down stand over the hotbar.
5. Press Home to grow back. Heaps and pouch stay as they are, and a large hand sets none of them down.

A real block with a grade or a name can be opened too: that is A53.

### A48. A pattern at the anvil (Anneal 0.3.0)

Any world with commands, on flat, open ground. Run `/function faetouched:try/patterns`. It places a small forge with the blade's pattern at the anvil, switches you to survival and gives you a hammer, blanks and two more patterns.

1. **Strike without one.** Sneak and right-click the anvil with an empty hand: the blade's pattern comes off. Lay an Iron Blank in the hearth, pull the bellows at its side until it is yellow, lay it on the anvil and strike. Nothing happens, and a line says to lay a pattern.
2. **Lay one, then another.** Right-click the anvil with the Pickaxe Head Pattern, then with the Axe Head Pattern. The axe's stands there now, and the pickaxe's is back in your hand.
3. **Strike.** If the blank has gone dull, heat it again first. The line says "Axe Head: 1 of 18", and the hot piece looks like an axe head.
4. **Swap too late.** Lay the Pickaxe Head Pattern and strike again: it still says Axe Head.

Known: the patterns' pictures, sounds and recipes are placeholders. The board for them is A54.

### A49. Carving (Dwindle 0.10.0)

In a world with commands allowed, in survival. Stand before a wall of stone and paste:

```
/give @s iron_pickaxe[enchantments={levels:{"minecraft:silk_touch":1}}]
/give @s iron_pickaxe
/give @s dwindle:pouch
/dwindle
```

1. With the plain pickaxe hold the button on the stone: pixels come off one after the other, and the pouch fills with tiny cobblestone. Carve a small room or a stair.
2. With the other pickaxe it is tiny stone. Set some of it back into a hole.
3. Hold the button on glass, leaves or an ore with the plain pickaxe: nothing comes off, and a line says why.
4. Press Home to grow back and look at the wall. Then break the carved block: it comes as one item, hole and all.

**Choose:** is a quarter of a second for each pixel the right speed?
- **a)** leave it so (my pick: as fast as tiny blocks are taken up)
- **b)** faster with a better tool
- **c)** faster for everybody

Known: sand and gravel don't fall once carved, until they are whole again.

### A50. Thistles and fine sheep in new land

Fly over land you have never been to, by day.

1. Wild thistles stand here and there. They alone give the first seeds; grass gives none.
2. Look at the sheep you pass: about one in twenty has thicker wool in a slightly fuller colour, whiter on a white sheep.

Silence means you found a thistle and could tell a finer sheep.

Known: the thistle's picture is a placeholder. Neither appears in land you have already visited.

### A51. The castle's next version (Wicket 0.13.0)

Any world of your own, entered through the castle's door.

1. Walk back through the door into the hall, wait a few seconds, and go in again. Open the map: where squares of the castle were painted before, your land is back once you walk there, and no new ones appear.
2. Quit to the hall and open the page for a new world. Turn the wheel while its map is being made: the picture goes on moving.
3. Choose a world and walk about the hall while it loads: the castle no longer stands still.

Known: the game still freezes for up to a second shortly after the first step into a world. Other players only see mist in your door, and a server can't be walked back out of yet.

### A52. Tiny furniture (Dwindle 0.11.0)

In a world with commands allowed, in survival, on open ground. Paste:

```
/give @s oak_door
/give @s torch
/give @s chest
/give @s stone
/give @s dwindle:pouch
/dwindle
```

1. Build a small wall of tiny stone with a gap of one block, and set two doors side by side into the gap. Click one: both open.
2. Hang a torch on the wall, set the chest down and lay something into it. Hold the button on the chest: what lay in it is in your bag.
3. Hold the button on the stone behind the torch: the torch comes along.

**Look at:** is small furniture easy enough to aim at, and is its size right beside you?
- **a)** leave it so (my pick)
- **b)** it is too small to hit: tell me which piece

### A53. Tiny blocks keep their grade (Dwindle 0.12.0, Qualia 0.15.0)

In a world with commands allowed, in survival. Paste:

```
/give @s white_wool[qualia:values={format:1,values:{"faetouched:textile_grade":3}}] 2
/give @s white_wool
/give @s dwindle:pouch
```

1. Set one of the two fine wool blocks down, run `/dwindle`, and hold the button on it until a few pixels are off. In the pouch they say **Grade: fine**.
2. With the plain wool in your hand, set one tiny wool down somewhere: the pouch now lists two kinds of white wool.
3. Put the fine pixels back into their holes. Press Home to grow back and break the block: it is one wool block, and says **Grade: fine**.

**Look at:** can you tell the fine ones from the plain ones well enough?
- **a)** leave it so (my pick): the grade stands beside the name, as on real blocks
- **b)** the picture of a graded heap should show it too, with a small mark

### A54. The pattern board (Hand and Hearth 0.10.0, Anneal 0.4.0)

On flat, open ground run `/function faetouched:try/patterns`. It places a small forge, switches you to survival and gives you a hammer, blanks, two patterns and a board.

1. **Set the board up** beside the anvil. The anvil is outlined for a moment.
2. **Hang up both patterns,** then click one with the hammer in hand. It comes forward, and a pale copy leans at the anvil's foot. The blade's pattern that stood there is back in your pack.
3. **Judge it from three blocks away:** can you tell which one is picked?
4. **Heat a blank and strike.** It becomes what you picked.

Known: the board's pictures, its sounds and its recipe are placeholders.

### A55. Sea silk

New land, in a boat or swimming over a warm or mild sea.

1. Look for a black patch with bubbles on the floor, and a clam on it.
2. Dive down and dig into the patch beside the clam: a hollow with rotting wrack lies under it, and its gas bubbles up and is gone.

Silence means you found one without searching long.

Known: all its pictures are placeholders. A clam grows its strand only after a good while with somebody near. No seep appears in land you have already visited.

### A56. Light on tiny blocks (Dwindle 0.13.0, Heddle 0.39.0, Faetouched Fixes 1.44.0)

Flat ground, at night, in a world with commands allowed.

1. Type `/dwindle house`, then `/dwindle`, and walk into the house. With shaders on, the lamps glow, and walls, floor and your body are as bright as in a real room.
2. Take a torch in the hand in a dark corner: the room lights up around you. Outside only the ground about you is lit, not the whole yard.
3. Switch the shaders off and look once more.

Known: with shaders the sun throws no sharp patch through a tiny window. Without them no round shadow lies under your feet on a tiny floor.

## Your own reminders

None now. (Java 25's smaller object headers are on in your instance, and on 2026-12-22 you chose to keep them.)

## Coming

Each arrives as one test.

- **The second castle, on an island of its own.** (Wicket)
- **Your door as other players see it, and a walk back from a server.** (Wicket)
- **No freeze after the step through the door.**
- **The workshop's two drawing faults, mended:** a gem on the cutting block that jumps as you move, and the glass drawn over the words. (Helve)
- **A cleaner cut of tin smelts sooner and crushes to more.** (Pull request 282)
- **Placing a workpiece and taking it back in survival.** (Stint 0.14.0)
- **The chiselled vein's last checks** change nothing you see. (B-206)

## Only if you switch far land on

Unium's far land is off in your game (`distantPreviews`), and on 2026-12-23 you chose to leave it off. A35 can show nothing until it is on.

### A35. Far trees drawn whole (B-230, third round; Faetouched Fixes 1.16.0)

Over forest in new land, flying.

1. Far crowns are whole: no flat cuts along chunk lines, no tree with a side missing.

Then run `/fttrees` once and send its line, whatever you saw: it says what the drawing cost in your game, which is not yet measured. Known, no need to report: where far land meets land already generated, a tree that would reach across is left out.

## Waiting for a multiplayer sitting

A second player watching a vein worked (flashes, spikes, answers), the carving scenes shown to both, Momentum's bar on a server.

### A57. The new castle (Wicket 0.14.0, the crescent)

The game starts in it by itself.

1. Start the game and watch the loading picture turn into the castle. You land in its hall, before the door.
2. Walk through the rooms and round the island. Note rooms that feel too dark, too narrow or too empty.
3. Jump off the edge: the clouds catch you, and the mist leads back to the hall.
4. Quit by the rowing boat on the spring under the gate.

Back to your own castle: in `config/wicket-client.toml`, write `which = ''` and start the game anew. Known: the spray at the left waterfall moves, and the rooms are still unfurnished for their later use.
