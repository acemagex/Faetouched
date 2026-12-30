---
title: "Cantrip Data Formats: Looks & Sounds"
summary: "The look key of a Cantrip spell or element: a sound and an effect for each moment or one effect for all, whose word counts, and how to have none."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/cantrip/schemas/common.schema.json
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/data/Look.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/world/Shows.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/world/WindUp.java
depends_on:
  - suite/cantrip/docs/data-formats-spells.md
---
# How a spell looks and sounds

A spell file and an element file may each hold a `look` (0.9.0): a sound and an effect for each moment of a cast. Every part may be left out, and a pack with no `look` anywhere shows what Cantrip shows by itself.

<!-- schema: cantrip_spell -->
```json
{
  "format": 1,
  "gem": "cantrip_test:j1",
  "tags": ["cantrip_test:sorcery", "cantrip:projectile", "cantrip:fire"],
  "damage_types": ["cantrip:fire"],
  "stats": { "damage": 6, "range": 24, "max_charges": 12 },
  "recharge": "cantrip_test:workhorse",
  "cast": { "piece": "cantrip:bolt", "on_hit": [ { "piece": "cantrip:damage" } ] },
  "look": {
    "cast": { "sound": { "id": "minecraft:item.firecharge.use", "volume": 0.6, "pitch": 1.2 } },
    "travel": { "effect": "cantrip_test:flame", "item": "minecraft:blaze_powder" },
    "hit": { "sound": "minecraft:entity.generic.extinguish_fire", "effect": "cantrip_test:burn" }
  }
}
```

<!-- schema: cantrip_element -->
```json
{
  "format": 1, "damage_type": "cantrip:fire", "colour": "#E8743A", "default_resistance": 0,
  "look": { "cast": { "sound": "minecraft:entity.ghast.shoot" }, "break": { "effect": "cantrip_test:shatter" } }
}
```

## One effect for the whole spell

One file holds all of a spell's moments: a [spell file](../../heddle/docs/spell-files.md), made in Photon (for which Cantrip requires that mod since 0.17.0), or a [layered effect file](../../heddle/docs/effect-files.md). Where both are there under one name, the spell file plays. `"effect"` in the look itself names it (0.14.0), and nothing else need be written:

<!-- schema: none: a part of a spell file, not a file -->
```json
"look": { "effect": "x:firebolt", "cast": { "sound": "minecraft:item.firecharge.use" } }
```

| Moment here | Plays | The file's moment |
|---|---|---|
| `charge` | `x:firebolt/charge` | `charge` |
| `cast` | `x:firebolt/release` | `release` |
| `travel` | `x:firebolt/flight` | `flight` |
| `hit` | `x:firebolt/impact` | `impact`, and `fade` by itself after it |
| `zone`, `pool` | `x:firebolt/linger` | `linger`, and `fade` by itself after it |

- A moment that names an `effect` of its own plays that one.
- It is the whole show: a moment the file lacks shows nothing, not the element's effect or Cantrip's own.
- A layered file must be one with `moments`: one with only `layers` shows nothing at any of them, and no log says so.
- It covers no sounds, and no `break`: that is written out by itself.
- `"effect": "cantrip:none"` is none at every moment but `break`.

## The moments

| Key | When and where | With nothing said anywhere |
|---|---|---|
| `charge` | A spell that is wound up (`"channel": "windup"` with a `cast_time`): at the caster's hand while it is held, until it is cast, let go or broken off (0.14.0). | Nothing; the caster has the bar. |
| `cast` | A player's own cast, at the hand; for a stream, each pulse. A trigger's free cast has none. | A sound by delivery, and the caster's own small flash. |
| `travel` | A bolt: from its start until it is gone, on the bolt. A line: along it, from the hand to where it ends; its `sound` is not used. | A trail of dust; the effect `cantrip:line`. |
| `hit` | A bolt or a line: on each creature it acts on, else where it ended. A burst: at its middle, the effect scaled by its radius. A chain: on each further creature. A summon or a blink: where it arrives. A burst that a bolt or a line sets off shows its own besides theirs. | Nothing; for a burst the effect `cantrip:burst`. |
| `zone` | While a zone lies, at its middle, the effect scaled by its radius. | A ball of dust. |
| `pool` | While a pool lies, on the ground, the effect scaled by its radius (0.15.0). | A ring of dust. |
| `break` | On a creature whose break meter the hit has just filled, a weapon's hit too. | Nothing. |

- A caster smaller than normal ([Heddle's body size](../../heddle/docs/body-size.md)) has a hand as much nearer. `charge` and `cast` are played as much smaller, down to a twentieth, the least an effect has, and a bolt's gem is drawn so. `travel` begins at the small hand and keeps its size, as do `hit`, `zone` and `pool`: they show how far a spell reaches, and that is the same for everybody. So a very small caster looks along their own line and sees next to nothing of it, while anyone beside them sees it whole.
- `sound`: a sound's ID (the game's, a mod's or a resource pack's), or `{ "id", "volume", "pitch" }`: `volume` 0 to 4, `pitch` 0.5 to 2, each 1 when left out. A sound at several places at once, as of a line through three creatures, is heard at the first; each further creature of a chain and each one summoned sounds for itself.
- `effect`: a [Heddle effect](../../heddle/docs/scenes-picking-and-effects.md), a client's file at `assets/<namespace>/heddle_effects/<path>.json`, or `.spellfx` for a spell file. It is played in the spell's colour, for whatever in it takes a tint, and with the [colour of the staff's wood](data-formats-staff-and-curios.md) for layers that ask for `"wood"`. That is the staff the caster bears at that moment; a weapon's break has none. A bolt's, a zone's and a pool's effect are held for as long as it is there, so give those a `repeat` or a `rate`. A `charge` lasts the spell's `cast_time` with all the staff does to it, so what grows over the effect's length is full as the spell is cast.
- `item`, in `travel` only: the item a bolt is drawn as, in place of its spell's cut gem.

## Whose word counts

Each sound, each effect and the item are looked for by themselves:

1. in the spell's own `look`;
2. in the `look` of the first element in its `damage_types`, which also gives it its colour;
3. in what Cantrip shows by itself, the table's last column.

So an element's file is enough to make all of its spells look alike, and a spell's file says only where it differs. A `break` asks the spell, then the element **of the hit that broke the creature**, which need not be the spell's first; a weapon's hit has no spell and asks the element alone.

**None at all.** `"cantrip:none"` as a `sound`, an `effect` or an `item` means there is none, and the search ends there: a silent spell of a loud element.

## Who shows it

The caster's client plays its own press at once and is sent nothing of it again; the server sends the press to everyone else. What only the server can know, which is what was hit, what broke and what a spell lets go where it lands, goes to everyone. A bolt, a zone, a pool and a wind-up are shown by each client from an entity, the caster's own bolts and wind-up from the press on. Effect and sound of these end with the entity. None of it changes what a spell does.

## When something is wrong

- A moment there is not, a moment that says nothing, an `item` outside `travel` or one the game lacks, a volume or a pitch out of range, a `charge` written on a stream, whose pulses each play `cast`: the file is refused, and the server's log says why. A `charge` on a spell with no `cast_time` is never shown and not refused, for a glyph may give it one.
- A sound or an effect that does not exist **is not refused**: both are a client's own files, which a server does not have. Each is named once in the client's log, the effect by Heddle and the sound by the game. A spell file that is there and can't be played shows [Heddle's plain mark](../../heddle/docs/spell-files.md#when-it-cant-be-played).
