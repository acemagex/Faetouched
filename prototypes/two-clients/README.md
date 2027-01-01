# Two test clients at once

How little memory does a test client need, and can two of them play at the same time? These scripts play trials that exist already, alone and two at a time, and lay what each took side by side.

| File | What it does |
|---|---|
| `run.js` | Plays the steps it is given (`door`, `door+flight`), with a meter on the computer's free memory, its processors and the graphics card. Keeps the logs, and says of each run its exit code, its verdict, its time and what Java's memory log tells |
| `figures.js` | For pack runs of [`../performance/run.js`](../performance/README.md): start, world, saving, frames and memory stops as one table, how far equal runs lie apart, and how each heap compares with another |

## The switch

Both runners refuse to start beside another client, and `performance/run.js` ends its run when a big program opens. `--beside <folder>` lets one neighbour past: the client whose `--work` is that folder, with all that its runner started ([`neighbour.js`](../performance/neighbour.js)). `run.js` here gives it to both halves of a pair.

- **The author's game stops both, as before.** It is a `javaw.exe`, and that is asked for apart from the neighbour.
- **So no castle of Wicket's own in a pair:** it is a `javaw.exe` too. `--press-accept` and `--beside` refuse each other.
- **A stranger is refused,** and so is a client that names the wrong folder.
- **It is for this trial only,** inside one whole turn. Everywhere else two clients run as two [client's turns](../../knowledge/guides/testing/whole-computer.md#a-clients-turn-headless-testjs-client), and the PC's line names the neighbour. A run that measures speed has none.

## What two share

| | |
|---|---|
| Work folder | Each needs its own, or the second refuses |
| A lent castle's server | Each takes a server slot of the turn they run in, with that slot's folder and port |
| KubeJS' web server | It tries ten ports in a row, so the second game takes the next one. A small client has none |
| Hidden desktop | Each has its own |

## A turn

```
node tools/headless-test.js whole --what "two small clients" --minutes 20 -- node prototypes/two-clients/run.js <results> <trials.json> door flight door+flight
node prototypes/two-clients/run.js table <results>
```

The head of `run.js` says how `trials.json` looks. The time of a pair goes from the start of both to the end of the last one, with copying, compiling and the end of the servers: that is what a turn costs.
