# Testing Cantrip

Four layers, cheapest first. Nothing here needs a person; what only a client shows is the play stop's.

## Plain tests

Run by every build (`node tools/suite.js check`): the engine's rules, the slice's figures, 2,000 random staves against an oracle, the data reader; and for the playable staff what a creature keeps (`KeepingTest`), presses that wait their turn (`KeptPressesTest`), what the client counts before the server's word and `/cantrip timing` (`HandCountTest`), and the forms that hold no item stack (`FormsTest`). They start no game: a class that touches an item stack or a registry is tested by a server row instead.

`node tools/cantrip-mutants.js [--only <prefix>]` breaks one rule at a time and requires its test to fail. The prefixes: `P` and `E` the staff's and the enemies' rules, `N` what the engine gained for the playable staff, `K` keeping, `W` what the commands ask, `C` presses and the client's count, `F` the forms, `H` held spells, `S` what the workstation and the codex say.

## Server rows

`testing/world.json`, each `/cantrip test row <name>` under `-Dcantrip.test=true`, on a floor of its own, with **a real player on a connection that goes nowhere** (`test/StandIn`): it logs in, is saved, dies, changes level and leaves as any does. NeoForge's `FakePlayer` joins no level, so it would test none of that; one row sees it refused.

```
node tools/headless-test.js run --bare --jvm-prop cantrip.test=true --extra-mod <heddle jar> --extra-mod <ldlib2 jar> --extra-mod <cantrip jar> --commands suite/cantrip/testing/world.json --then suite/cantrip/testing/world-again.json
```

`--then` starts the server a second time on the same world: `kept-restart-before` leaves a broken, held, warded creature behind, and `kept-restart-after` finds it so.

| Rows | What they hold |
|---|---|
| `staff-*`, `gem-back` | The component's forms, unknown and later ones kept, whose staff it is, charges in a bag, in other hands, through a login |
| `hit-kinds`, `line-*`, `burst-wall`, `bolt*`, `zone-pulses`, `blink-fits` | Each delivery over a real level, and what stops it |
| `weapon-*`, `sword-after-spell`, `break-*`, `refused`, `heal-game`, `death-game` | The game's own hits, heals and deaths, told to the battle once |
| `chill`, `root`, `recharge`, `rest` | Over ticks: what a status does to a body, charges coming back |
| `kept-*` | A creature's state through an unloading, a hiding with no event, a save before any battle knew it, a player's leaving and death, a restart |
| `summon-*`, `bearer-away`, `two-levels` | Whose a summon is and when it goes; a zone without its caster; two fights at the same coordinates |
| `channel-*` | Held spells (S7, S8): what is spent and when, what lands, what the caster is sent, and each way one ends; a stint's session both ways round, by a stand-in kind of its band |
| `station-*`, `site-recharge` | The workstation through the real menu: each way the game has of taking a stack out of a slot, the faces, two players at one, what lies in it through a save; the view's numbers against the cast's |
| `worn-none` | With no Curios nothing is worn, and armour never counts |
| `cast-*` | From the message, through its wire form, to the answer: hands, a roll over four keys, claims, places, nonsense, creative, what the client is told |

**With Curios** the same line with Curios' jar as one more `--extra-mod` and `--commands suite/cantrip/testing/world-curios.json` runs `worn-on-off`, `worn-no-staff` and `worn-login`: put on by Curios' own command, since Cantrip names nothing of it. They are a run of their own: the fault tool starts a server with only what Cantrip requires, so a curio file's `items` carries no mark of rule 8, and these rows and C2 are what watches it.

**World faults** (rule 8 of [the build's rules](../../README.md)): `testing/behaviours.json` and the `world` lists in `schemas/kinds.json` mark what the world acts on, and `node tools/suite.js world-faults --mod cantrip` breaks each and requires its row to fail.

## The pack

The pack's parts are written from the mod's own test slice: `node prototypes/magic/pack-slice.js --check` says whether they still match. The test world's `C1` works the play stop with a stand-in, through the commands a player types: the pens, both ready staves, all eight faces, the quales the look file reads, a refilled pen. It needs `-Dcantrip.standin=true`, which lets a pack's script use the stand-in without loading the mod's own test slice beside the pack's parts (`-Dcantrip.test=true` would, and the two would claim the same gems).

`C2` (0.5.0) does the same at the workstation `/cantrip test station` sets up: a gem cut and set, a spell held and ended by a stint's own session, curios in the pack's own slots. It waits until C1 has left the pens. It runs its command as a typed one runs, whose own commands come only after it: called directly, the command worked where a player's did not.

## What only a client shows

The workstation's screen and the codex, drawn and clicked; that single player makes both sides' trees in one program; the tooltips of curios; the bar of a held spell, letting go as it fills, and a stream swept over a door.

The delay between key and effect, the keys and the wheel, the swing, the HUD, the bolt and the ring, the off hand. `/cantrip timing` gives the delay in numbers; `/cantrip last` the server's half; `/cantrip target` what the server makes of the creature looked at.
