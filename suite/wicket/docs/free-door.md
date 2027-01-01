---
title: "Wicket: the Castle's Door in the Joined World"
summary: "The door that stands free where somebody came into a world: its stones, the hall or the mist in it, how it comes and goes, and the way back through it."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/FreeDoor.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Passing.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/FreeDoors.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/Frame.java
depends_on:
  - suite/wicket/docs/doorway.md
  - suite/wicket/docs/door.md
---

# The Castle's Door in the Joined World

Where somebody came out of their castle, its door stands free in the world for a while. It is only to be looked at: no block, nobody bumps into it, and nothing of it is saved. This page is about how it looks and how one walks back through it. Which doors stand where, and until when, the other half says (`Beyond.standing`).

## What Is Seen

| Who looks | In the opening |
|---|---|
| Whoever came by it, from before it | Their hall, alive (`Beyond.castle`) |
| The same, from behind, or once the castle was let go | Pale mist |
| Everybody else | Pale mist |

- **It fades in** within a second. Whoever looks back into the hall as they step through has all of it at once, or the hall would vanish before their eyes and come back.
- **It goes** by shrinking to a point about its middle, as the wheels beside the castle's door do. One that has begun to come always comes whole first: whoever runs on is two blocks away before it is half there. So the other half leaves a door in its list for three seconds after it said that it goes.
- **Its mist is as bright as the place:** by day as in the castle's door, at night or in a dark cave a faint bluish glow, beside a lamp bright again. It drifts on in every light.
- **While it shrinks** it keeps its last picture of the hall, if that is younger than half a second.

## How It Is Made

- **The opening is the castle's own** (`Doorway`), turned round: in the castle one looks into it, here one comes out of it. So `Sight` draws the hall just as it draws the world behind the castle's door, with the castle's sill as the place where one arrives.
- **The stones** (`Frame`) are the blocks round the opening in the castle that this game was in last, one to each side and above, and what fills its corners, if anything does. Whoever never was in a castle sees those of Wicket's own. The game's drawer of blocks gets a little land of its own that holds nothing else, so the stones shade each other as they do in the castle. All of them take their light from the place before the door.
- **Once all of it is there,** the stones are drawn among the game's moving blocks, so a shader pack lights them. The opening comes after the pack's last picture, as in the castle.
- **While it fades in,** stones and opening are drawn over the finished picture, in the game's plain light. Among the world's blocks a pack loses stones that one can see through, and they would appear all at once at the end. Each point is covered by only the nearest of the door, so no stone shows through another.
- **With a pack** the plain stones then give way to the ones in the pack's light, which already stand under them, within 0.4 seconds.

## The Way Back

`Passing` counts when the eye crosses the door's plane inside the opening, from the front.

- **One can walk round this door,** so its back never counts.
- **Whoever has just come out** stands right in the plane. They must have been a little before it first.
- **A leap of more than two blocks** between two pictures, such as a teleport, is no step.
- **With one of the game's screens open** it doesn't count, and neither while `Beyond.mayGoBack` says no.

`Crossing.back` puts them in the hall just where they were in the door, moved only as far as its stones and its floor want. The view makes up the rest within a quarter of a second. Who flies or rides fast is slowed to a run.

## Placeholders

The stones are those of the castle, which is the author's. The mist is the one of the castle's door (colours in `doorway.fsh`): `MIST` in full light, `GLOW` with none.
