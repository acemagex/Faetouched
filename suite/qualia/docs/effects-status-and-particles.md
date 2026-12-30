---
title: "Qualia Effects: Mob Effects, Particles & Reconciliation"
summary: "Qualia-driven mob effects, server particles, entity reconciliation lifecycle, commands/scripts, and worked JSON examples."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/qualia/schemas/effect.schema.json
  - suite/qualia/src/main/java/dev/acemagex/qualia/effect/**
depends_on:
  - suite/qualia/docs/effects-attributes.md
---
# Qualia Effects: Mob Effects, Particles & Reconciliation

## Mob effects

| Key | Meaning |
|---|---|
| `effect` | A mob effect's ID (`minecraft:regeneration`, `minecraft:glowing`, any mod's) |
| `amplifier` | Optional, default 0: a whole number, `{ "through": ... }` over the reading, or `{ "number": <quantity> }`; rounded down and held at 0 to 255 |
| `when` | Optional, [the same test](effects-attributes.md#when-the-test) |
| `particles`, `icon` | Optional, default `true`: the effect's own swirl, and its icon in a player's inventory |
| `cures` | Optional, default none: which cures remove it, from NeoForge's `milk`, `honey` and `protected_by_totem` |

- **The effect is infinite while the entry applies,** and taken off when it stops applying. Qualia records which effects it applied, in a server-only attachment saved with the entity (`qualia:effects`, never copied on death), so it does not take off an effect it did not give, with one exception: if the entity already holds an infinite instance of that effect at the same amplifier (from `/effect ... infinite`, or another mod), Qualia cannot tell it from its own, adopts it, and takes it off when the entry stops applying.
- **Milk, honey and a totem do not remove it** unless `cures` lists them: a trait is not a potion. With `"cures": ["milk"]` milk removes it, and it comes back at the entity's next reconcile (a change of a value, a load, a reload).
- **A stronger potion drunk over it takes over,** and Qualia's effect comes back when the potion ends (vanilla keeps the weaker, longer effect hidden under the stronger one). If the value stopped passing its test meanwhile, Qualia looks again when the potion ends and takes its effect off then (since 0.8.2; before, the resurfaced effect lasted until the entity's next reconcile). And a strong timed potion drunk over Qualia's effect inherits Qualia's empty cure set, so milk does not remove that potion while it lasts: that is how the game merges effects.
- **A weaker potion already on the entity** is merged into by the game, which keeps the potion's cures; Qualia resets them to the entry's, so milk still leaves the effect on. One case it cannot reach: a weaker potion hidden under a stronger one when the value starts to apply; once the stronger one ends, milk can remove the quale's effect until the entity's next reconcile.
- **`/effect clear` and anything else that removes effects win:** the effect comes back at the next reconcile.
- **Glowing** through `minecraft:glowing` with `particles` and `icon` false draws the server's outline around the mob for every player, in its scoreboard team's colour (white with none).
- **What removing Qualia leaves:** mob effects are saved by the game itself, so an entity loaded without Qualia keeps its infinite effects.

## Particles

| Key | Meaning |
|---|---|
| `particle` | A particle as the game writes one in data: an object with a `type` and the type's options (`{"type": "minecraft:dust", "color": [r, g, b], "scale": s}`), or a bare ID (`"minecraft:flame"`) for a particle type that takes no options |
| `when` | Optional, [the same test](effects-attributes.md#when-the-test) |
| `every` | Ticks between bursts while it applies, 1 or more (20 is once a second) |
| `count` | Optional: particles per burst (1) |
| `spread` | Optional: `[x, y, z]`, the box they scatter in around the mob's middle, as fractions of its width and height (`[0.3, 0.5, 0.3]`) |
| `speed` | Optional (0) |
| `on_gain` | Optional, default `false`: also one burst at the moment a write makes the entry start to apply (a mutation at birth, a level gained); never at a load or a reload |

Sent from the server to every player within 32 blocks, one packet per burst per nearby player, so keep `every` high on common mobs. Bursts of different mobs are spread over ticks. A player's own Particles setting may drop some: use particles for flavour, never as the only sign of something.

## When Qualia brings an entity up to date

Qualia **reconciles** a living entity (works out every modifier, effect and particle entry its files want, and puts on, takes off or changes what differs) at these moments:

| Moment | What it covers |
|---|---|
| A value on the entity is written | Every write: commands, scripts, rules, breeding and spawn rules, a conversion's copy, a respawn's kept values. The whole entity is reconciled when any of its files is driven by the quale that changed or has a `number` entry |
| The entity joins a level | Spawned or loaded: the transient modifiers come back, then the kept health |
| The rules reload | Every loaded living entity, once, after the reload (and every worn and held [item](effects-attributes.md#attributes-on-an-item)) |
| By hand | `Qualia.refreshEffects(entity)` in a script, `/qualia effects refresh <targets>`, `QualiaApi.refreshEffects(entity)` in Java |

A conversion (a villager struck by lightning becoming a witch) needs nothing more: Qualia copies the values onto the new mob, and the copy is a write.

## Commands and scripts

- `/qualia effect list`, `/qualia effect refused`, `/qualia effect check <name> <json>`: the loaded files, the refused ones, and the checks on a file given as text (nothing applied); `/qualia effects <target> [modifiers|effects|particles]`: what Qualia holds on an entity; `/qualia effects refresh <targets>`: reconcile by hand; `/qualia effects reload`: the reload pass by hand, over every loaded living entity, with no data reloaded ([commands](commands.md)).
- Attribute values are read with vanilla's `/attribute <target> <attribute> get`.
- `Qualia.refreshEffects(entity)` and `Qualia.hasEffects(quale)` in server scripts ([scripts](scripts.md)); `QualiaApi.refreshEffects(Entity)` and `QualiaApi.hasEffects(ResourceLocation)` in Java.

## Worked examples

**A zombie whose health and damage follow its toughness:** [the example effect file](effects-attributes.md#the-file) (without the glow and the particles), with a spawn rule that sets toughness ([breeding and spawning](spawning.md#spawn-files)). With toughness 100: maximum health 20 + 20 x 1.0 = 40, standing at 40 of 40; attack damage 3 + 4 = 7 (3 is the zombie's base, before the game's difficulty scaling). With toughness 50: 30 of 30 and 5. Hurt to 33 of 40 and unloaded with its chunk, it comes back at 33 of 40.

**A blade whose damage follows its edge:** [the example item file](effects-attributes.md#attributes-on-an-item). A diamond sword with edge 100 shows "13 Attack Damage" in the main hand (7 + 6), held by a player or a zombie; with edge 0 it stores nothing and shows the plain 7. A carry rule puts the edge on the sword when it is made.

**A strong cow:** regeneration that milk does not clear, a glow at the very top, and a shimmer.

<!-- schema: effect -->
```json
{ "format": 1, "quale": "mypack:vigour", "on": { "entities": ["minecraft:cow"] },
  "effects": [ { "effect": "minecraft:regeneration", "when": { "at_least": 80 }, "particles": false },
               { "effect": "minecraft:glowing", "when": { "at_least": 95 }, "particles": false, "icon": false } ],
  "particles": [ { "particle": "minecraft:happy_villager", "when": { "at_least": 80 }, "every": 40, "count": 2, "on_gain": true } ] }
```

A calf born with vigour 85 gets one burst at birth, then regeneration and a burst every two seconds; one born at 95 or more also glows.
