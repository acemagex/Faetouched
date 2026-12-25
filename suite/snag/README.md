# Snag

Notices every hitch while you play, the long ones and the small steady stutter, and says afterwards, in plain words, what the game was doing and which mod it was, when the evidence shows it. Standalone, client only, NeoForge 1.21.1 (`snag`, package `dev.acemagex.snag`, version `0.1.0`, MIT).

> At 21:43:10 the game stood still for 0.3 seconds: Flywheel (part of Create) was waking its helper threads, which prepare models, and one of them held the door shut, while new land was being made.

**Status:** built, not in the game yet: the author decides (`notInstalled` in `tools/suite.js`).

## In the game

| Command | What it does |
|---|---|
| `/snag` | How many pictures came late, what held them up most, the last five standstills, and a link to the page with everything |
| `/snag costs [seconds] [name]` | Looks for 30 seconds (5 to 600) where the time goes, and adds a table to the page: what each mod costs in a frame and in a tick. A name, such as `/snag costs 30 my Create base`, stands above the table. The page keeps the last twelve, so two places can be compared |
| `/snag off`, `/snag on` | Stops looking until the next start, and starts again |

The page is `logs/snag/latest.html`, one file that any browser opens. Each start of the game leaves a page named after its time beside it; the newest 30 stay. A list with the same name (`.tsv`) holds every second and every late picture, for a closer look with a script; the newest 10 stay. While you play, the page is written every five minutes, when you leave a world and when you type `/snag`, so a crash loses the last five minutes of it at most. The list loses one second.

## Dependencies

- **Required:** Minecraft `1.21.1`, NeoForge `>= 21.1.265`. No other suite mod, Heddle included.
- **Optional:** None. It has no mixins, sends nothing over the network and writes only into `logs/snag/`.

## Documentation (`docs/`)

Start at the **[Snag Documentation Index](docs/index.md)**:
- [How Snag Sees Late Pictures](docs/late-pictures.md)
- [How Snag Finds and Judges a Hitch](docs/how-it-judges.md)
