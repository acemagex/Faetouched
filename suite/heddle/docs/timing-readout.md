---
title: "Heddle Timing Readout & Calibration"
summary: "Client timing diagnostics, CSV logging, sound_on_frame clock alignment, and /heddle calibrate sound|sight workflow."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/TimedClient.java
depends_on:
  - suite/heddle/docs/timed-input.md
---
# The timing readout and the calibration (Heddle 0.9.1, B-138)

A debug readout for timed input (Stint's beat, `stint:beat`; the test input, `/heddle test timed`): for each press on a beat, how far it was from each moment the player times against, on the player's own client, and what the server made of it. Off in ordinary play. Settings to shift each moment let you tune by feel and report the numbers. And a calibration any player can run, `/heddle calibrate`, which sets the sound's and the cue's leads from their own taps.

## Turning it on

In `config/heddle-client.toml`, under `[timing]`, set `timing_readout = true`. The file is read again when it changes, so no restart is needed. Then strike on a beat as usual, in a `stint:beat` step or with `/heddle test timed`.

- **Each press** prints a grey chat line (a mistimed press prints a darker one).
- **Every 10 presses** a yellow line gives the running mean and spread of each moment.
- **`/heddle timing`** shows the same summary, whether the readout is on, and where the file is. `/heddle timing reset` starts the figures again; the file goes on.
- **The file:** every press is also a row in `heddle-timing/timing-<date>-<time>.csv` in the game folder (the Prism instance's `minecraft/` folder).

To switch it off again, set `timing_readout = false`.

## Reading a line

```
[timing] b37 HIT | beat +18 | frame +19 (yellow +118..-80) | sound -9 | sent +31 | server +33 accepted (srv +30) | break +81
```

All figures are milliseconds. **Before the press** (beat, frame, sound), `+` means the press came *after* that moment and `-` before it. **After the press** (sent, server, break), the figure is how long after the press it happened.

| Part | What it is | How exact |
|---|---|---|
| `b37 HIT` | The beat the client judged the press against, and its verdict: `HIT` (inside the window, sent to the server) or `MISS` (mistimed) | The client's own judgement |
| `beat +18` | The press against the beat on the client's beat clock, the same clock the judging uses. With `judge_centre_ms` at 0 this is the judged offset | The beat is exact. The press is the moment the game saw the key or button go down. The game reads input once per frame (at the end of each frame), so a press is placed to within one frame: about 7 ms at 144 fps, 17 ms at 60 fps. The OS's own time of the press is not available |
| `frame +19 (yellow +118..-80)` | The press against the middle of the cue's yellow (window) colour as actually drawn for that beat, then against its first and last drawn frame | To within a frame. This is when the frame was prepared, not when the screen showed it: the monitor and the driver add their own delay, which the game cannot see |
| `sound -9` | The press against the moment the client asked for that beat's sound | The request is exact. What is heard comes later by the sound engine's and the audio device's own delay (often 10 to 50 ms, more over Bluetooth or a remote desktop), which the game cannot measure. If you press on the sound you hear, expect this to read positive by that delay |
| `sent +31` | When the hit was sent to the server | The game acts on a press on its next tick, so up to 50 ms after the press |
| `server +33 accepted (srv +30)` | When the server received the hit, its verdict, and where the server's own beat clock stood at that moment (+: after the beat) | Shown only in single player, where client and server share one clock. On a dedicated server started with `-Dheddle.timing=true`, the server logs each hit as one line in its own log instead |
| `break +81` | When the client first saw the block gone | To within a frame. The block breaks on the server when it accepts the hit; the client sees it when the change comes back |

The strike does not swing the arm (Heddle turns the swing off while a strike suppresses ordinary mining), so there is no swing moment to time.

## What the code already says (read before building)

- **The yellow frame** is drawn every frame from the run's real-time clock, centred on the beat; the window is `window_ticks` either side, as the beat's owner sets it (2 ticks are 100 ms).
- **The judging** uses the press's own time against the same clock, so it agrees with the frame.
- **The beat's sound** was asked for on the first game tick after the beat, so it started 0 to 50 ms after the beat the frame and the judging keep. That lateness was roughly the same on every beat of one run, and different from run to run, since the beat (every 8 ticks) and the game's ticks keep the same spacing but not the same starting point. **Fixed in 0.9.1:** it is now asked for on the first frame after the beat, from the same clock (`sound_on_frame = true`, the default). Setting it to `false` brings back the old tick timing, so you can flip between them with the readout on and hear and see the difference: the `sound` figure moves by 0 to 50 ms.
- **The break** comes back from the server: about a tick plus a round trip after the press, more on a busy server.

## The settings

All in `config/heddle-client.toml`, under `[timing]`. They are the player's own: they change only this client, and take effect when the file is saved.

| Setting | Default | What it moves |
|---|---|---|
| `cue_lead_ms` | 0 | The cue's drawing, this many ms earlier (negative: later). The judging does not move |
| `sound_lead_ms` | 0 | The beat's sound, this many ms earlier (negative: later). The judging does not move |
| `sound_on_frame` | true | Ask for the sound on the first frame after the beat (true), or on the first game tick after it, 0 to 50 ms later, as before 0.9.1 (false) |
| `judge_centre_ms` | 0 | Centre the judged window this many ms after the beat (negative: before), so a press that late counts as on time. The cue and the sound do not move |

**What is not a client setting.** The beat's period and window are the knack's data: the pack's Tempo named `period_ticks` (8) and `window_ticks` (2) until Knack 0.4.0 archived it (`suite/archive/tempo/`). They change for everyone, after `/reload`. The server's limits on hits (`burst` and `slack` in Heddle's server settings) are the server's.

## Calibration (for every player, no switch needed)

The author's idea: "some calibration system where a player does their best to click along to the sound, then the flashes with no sound, and the game automatically adjusts delays accordingly". `/heddle calibrate` does that.

- **`/heddle calibrate sound`:** a beat you can only hear (a note-block hat every 12 ticks, 600 ms: slower than Tempo's 8 on purpose, since a tap is counted against the nearest beat and half a period must cover the leads' whole range of 250 ms). The first 3 beats are for finding it; then tap the attack key with each sound, 24 taps. Nothing is shown but a count.
- **`/heddle calibrate sight`:** the same beat as a square above the crosshair in the `/heddle cue` test's colours (blue fading in, gold in the window centred on the beat, as a block cue's), with no sound. Tap with each yellow flash, 24 taps.
- **The result:** each tap's offset from the nearest beat is counted. Slips (taps more than three robust deviations from the round's middle, at least 40 ms off) are dropped. A round with fewer than 12 taps left, or whose taps spread more than 60 ms, is **refused** ("try again") rather than trusted. Otherwise `sound_lead_ms` (sound round) or `cue_lead_ms` (sight round) is set to the taps' mean, saved in `config/heddle-client.toml`, and a chat line says what was set, the spread and how many taps were kept.
- **`/heddle calibrate`** alone shows the current leads; **`reset`** puts both back to 0; **`stop`** ends a round with nothing changed.
- **What moves:** only what you hear (the sound's lead) or see (the cue's lead), so that your tap lands on the judged beat. The judging stays where it is. The round measures against the true beat, so if `judge_centre_ms` is not 0 the two would add up: the result line says so, and `/heddle calibrate` shows all three. A round does not start while a timed input runs (end it first), and ends unchanged if one starts during it; while a round runs the attack key only taps: no mining, no hitting.
- **Its reach:** a tap is counted against the nearest beat, so a round measures offsets up to 300 ms either way; the leads go to 250.
- **Where it lives:** Heddle's timed input, so Stint's beat will use the same leads. Knack only uses them. It is reached by a command for now; a key or a settings screen is the author's call.

**Only a real client runs** the calibration's round: the sound and the square, the taps from the attack key, and the leads saved and used. A plain test covers the arithmetic (`CalibrationTest`: the mean, slips dropped, a short or uneven round refused, the range).

## What the game cannot see: the audio's own delay

The readout knows when the game *asked* for the sound, not when you heard it. Between the two are the sound engine's buffer, the operating system and the audio device: often 10 to 50 ms, much more over Bluetooth or a remote desktop. `/heddle calibrate sound` measures it for you (with your own habit of tapping a little early or late folded in). By hand, with the readout:

1. With everything at its defaults, play about 30 presses following the **sound**. Note the `sound` mean: if you press on what you hear, it reads about your audio delay (plus your own habit of pressing a little early or late).
2. Set `sound_lead_ms` to that mean and play again. The sound now plays that much earlier, so what you hear lines up with the beat the frame and the judging keep. The `beat` mean should move towards 0 while the `sound` mean stays where it was.
3. Repeat in small steps (10 ms) until the `beat` mean sits near 0 and it feels right. That value is your audio delay. Report it: it belongs to your setup, not to the pack.

## What to send back

Optional first: run `/heddle calibrate sound` and `/heddle calibrate sight`, and note the leads they set (`/heddle calibrate` shows them). Then play the rounds below once with those leads and once after `/heddle calibrate reset`.

1. A round at the defaults (`sound_on_frame = true`), about 30 presses, following the sound as you normally would.
2. A round with `sound_on_frame = false` (the old tick timing), to hear and measure the difference.
3. The `sound_lead_ms` you settle on (above), and `judge_centre_ms` if a press that feels on time still reads late.
4. The CSV files from `heddle-timing/` (each row carries the settings in force), and which round felt right.

The means of `beat` and `sound` say most: a `sound` mean near 0 with a `beat` mean well above 0 means you follow the sound and the sound is late; a `beat` mean that stays well above 0 with `sound_on_frame` on points to the audio's own delay, which `sound_lead_ms` makes up.

## Nothing happens at the press itself

The readout's `break` figure is how long after a press the block is seen gone: a tick plus a round trip, since the server breaks it. The strike turns off the arm's swing, so at the moment of the press nothing on the client moves or sounds. Whether the press should give something at once (the swing, a strike sound, a crack on the block) is a feel choice put to you in the B-138 report, not built here.

## Testing

`TimingReadoutTest` covers what a plain test reaches: a beat's real time on the client's clock (with a pause), the clock read a little before its last advance, a press's offsets from each moment and the line and CSV row it prints, the running figures, and where the server's clock stands at a hit. The frames, the sounds, the server's echo in a real game, and how the settings feel are the author's to see with the readout itself.
