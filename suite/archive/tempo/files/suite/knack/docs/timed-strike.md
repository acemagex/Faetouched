# The timed strike (`knack:timed_strike`)

A strike on the beat: activation (Knack's right-click, [behaviours](behaviours.md)) switches a mode on and off. While it is on a steady beat runs, and a fresh press of the mining button inside a beat's window breaks the block looked at at once; a press outside it flashes the block red and nothing else happens. A pack declares it as a knack file ([knack files](knack-files.md)); the pack's own is Tempo striking.

<!-- schema: knack -->
```json
{
  "format": 1,
  "behaviour": "knack:timed_strike",
  "settings": { "period_ticks": 8, "window_ticks": 2, "max_hardness": 5, "miss_flash_ticks": 4 },
  "cost": { "when": "strike", "amount": 1 },
  "sounds": { "beat": "minecraft:block.note_block.hat", "on": "minecraft:block.beacon.activate", "off": "minecraft:block.beacon.deactivate" },
  "cues": { "fade_to": "#2050FF", "window": "#FFC000", "miss": "#FF2020" }
}
```

## Settings

| Key | Type | Default | Range | Meaning |
|---|---|---|---|---|
| `period_ticks` | number | 8 | 2 to 200 | Ticks from one beat to the next (20 ticks are a second; 8 is 150 to the minute). Fractions are allowed: the beat keeps real time |
| `window_ticks` | number | 2, or a quarter of `period_ticks` when that is less | 0 to below half of `period_ticks` | Ticks either side of each beat in which a press counts |
| `max_hardness` | number | 5 | 0 to 1000 | The hardest block a strike breaks (stone 1.5, deepslate 3, a block of iron 5, obsidian 50). Anything harder is mined plainly |
| `miss_flash_ticks` | number | 4 | 0 to 40 | How long a miss shows the cue colour `miss` |
| `tool_gone_seconds` | whole number | 0 | 0 to 600 | How long the mode outlives every stack the player keeps that carries it, then ends; 0 (the default, so a file without it means what it did before) never ends it. The pack's Tempo names 10, the author's answer (since 0.3.2) |

Any other key is refused, naming the known ones. It may be costed only `"strike"` (Tempo striking's 1, on top of the game's own point).

## What it does

- **On and off.** Activation starts a mode (a Knack `knack:mode` activity, which claims Heddle's attack and beat) and its beat (Heddle's timed input `knack:timed_strike`); activating again ends both. Switching on another mode ends this one (Knack's R1); an outcome that takes the knack off the tool, such as the swap item, ends it (R2); a death and a `/reload` end it. A stint's session pauses it and its beat, and gives them back.
- **The beat** belongs to the player and keeps its time from block to block, so a player can sweep along a wall on the beat. Its first beat falls one period after the mode is switched on. It stays on while another item is held: the beat keeps sounding, clicks with the other item do what they always do, and the cue comes back with the tool.
- **A strike** is a fresh press of the mining button at a block the strike may break: the held stack is the right tool for it (`isCorrectToolForDrops`, so dirt under a pickaxe is not), and its hardness is from 0 to `max_hardness` (never an unbreakable block). The press is judged on the client from its own moment, not from whole ticks (Heddle). Inside a window the block breaks at once, through Heddle's acting as the player: the real tool, the events other mods expect, reach and protection checked, sound and particles. **A miss** spends the beat it was aimed at, flashes the cue red, and costs nothing; the mode stays on. A press at open air, at an entity or at a block the strike may not break is not a strike and spends nothing.
- **Ordinary mining is suppressed** only on blocks the strike may break, and only while the tool is held; on anything else the tool mines as it always does.
- **The cost** is the file's `"strike"` cost, taken after the block breaks. Before it breaks anything, the strike checks that the tool can pay its own cost, every per-block cost the tool's other knacks take and the game's own point; if not, nothing breaks, nothing is taken, and the action bar says "This would break your tool".
- **The server's bound:** a hit counts only on the server's own checks (the input running, the tool held, the block allowed and in reach, the beat not already played and not ahead of the server's count), and the hits that land in a burst after a stall are limited by Heddle's `timed_input.burst` and `slack` in `heddle-server.toml` (loose by default).
- **`knack:charge`** answers 1 while the mode runs unpaused, else 0. The strike sets no break speed.

## What the player sees and hears

- **The cue:** on the face looked at (not the whole block), while the tool is held and the strike may break that block, in reach: it fades in from transparent to `fade_to` between two windows, reaching it just as the next window opens, shows `window` inside the window, and `miss` for `miss_flash_ticks` after a miss. On a block that is not a full cube it does not follow the shape. Heddle's `cue_opacity` (in `heddle-client.toml`) scales it. The colours are those of the file when the mode began (Heddle keeps them with the beat, so a beat restarted at login keeps them); the hardness limit is read from the file as the client holds it now.
- **The beat's sound:** `beat` on every beat while the mode runs, whatever is held (the author, 2026-12-09: "The beat should SOUND, even when another tool is held, so the player still has clear feedback that the state is active"). `on` and `off` when it is switched.
- **The press's sound** (since 0.3.2, B-157, the author's answer of 2026-12-12): `strike` for a press the client judged inside the window, `miss` for one outside it, played on the client at the press, not on the server's answer. Only a press judged a hit sounds as one. The server may still refuse that hit (out of its reach, faster than the beat allows, a run it has paused); then the strike sounds but no block breaks, since the server sends no verdict back.
- **When its tool is gone** (since 0.3.2): the mode outlives the tool, as any running knack does, but once nothing the player keeps carries the knack for `tool_gone_seconds` (the pack's Tempo: 10; 0, the default, never), it ends (`STOPPED`, the `off` sound, a line on the action bar). "Keeps" is the inventory's main slots and hotbar, the armour slots, the off hand and the stack on the cursor in an open menu; a chest or a dropped item is not. A stack that turns up again inside the time forgets the count; the next loss starts it afresh. It is checked once a second on the player's own clock. A logout forgets the count: after logging in it starts afresh, from the first look that finds nothing.
- **A right-click from another tool** (since 0.3.2): a tool of a type whose active slot may carry the running mode, but which carries no active knack or one never activated (a fresh pickaxe, one on Momentum), does not join the mode; its right-click ends it, as a right-click on its own tool would (`ACTIVATED_AGAIN`, the `off` sound). A tool carrying an activated knack (Surge) takes the click for its own knack instead.
- No HUD element: the cue and the sound are its feedback.

## Cues and sounds a file may name

| Key | Kind | Default |
|---|---|---|
| `beat`, `on`, `off`, `strike`, `miss` | sound | none (`strike` and `miss` since 0.3.2) |
| `fade_to`, `window`, `miss` | colour | `#FF2050FF` (opaque blue), `#FFFFC000` (gold), `#FFFF2020` (red) |
