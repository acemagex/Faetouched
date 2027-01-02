---
title: "Wicket: the Castle's Door in the Joined World"
summary: "The door that stands free where somebody came into a world: its stones, the hall or the mist in it, how it comes and goes, the way back through it, and what other players see."
kind: spec
status: active
updated: 2027-01-02
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/FreeDoor.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/Passing.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/FreeDoors.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/Frame.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Theirs.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/others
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
| The same, from behind, once the castle was let go, or on a server | Pale mist |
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

## What Other Players See

Whoever joins a server by their castle's door, also a friend's world that is open to others, has their door where they arrive. **Everybody near who has Wicket sees it come with them,** and shrink to a point once they are two blocks away. For all but its owner it is air, and on a server it leads back for nobody: the castle ends before a server is joined.

- **Wicket must be on the server and in the game of whoever looks.** Without it on the server one joins as ever, and only the owner sees their own door. A player without it is told nothing and misses nothing but the sight. No block is placed.
- **Names stay readable before the mist.** The game leaves no distance behind for the dark plate of a name, so the mist covers it: it is laid on again, no farther than the opening reaches, and twice as dark as the game has it, as [before the castle's sky](castle.md) (`client.flight.Plates`).
- **A player whose castle is switched off sees nobody's door:** with the switch off Wicket does nothing but read it. They have none themselves either, and guests in a world of theirs don't see each other's.
- **A world of one's own that is opened to others** lets its player's door go at that moment, so its guests never see that one.

How the word goes round (`others`):

1. Before the server puts a player into its world it asks their game `wicket:by_door`, and the answer `wicket:came_by_door` is **yes or no and nothing else**: the place and the way they look the server takes from where it has them itself, so nobody can set a door down elsewhere. Asked any later, others would see them stand there for a moment without their door. Joining takes as much longer as one word there and back, and only for who has Wicket.
2. The server keeps one door for each player who said so (`Porch`), once for each time they join, and none for who is dead or only watches.
3. Each tick it looks who is near and sends `wicket:door_seen`: the door comes, stands there already, goes, or is out of sight. Players are told from 100 blocks on and it is taken back from 120 on, so nothing flickers at the edge. Whose door it is isn't said.
4. **When it goes the server decides alone:** its owner is two blocks away (`Doorway.away`, as in their own game), dead, a spectator, in another dimension or gone.

All three messages are optional to NeoForge, so neither side refuses the other for want of them. The castle's own server takes no part. Of mods that hide a player Wicket knows nothing: who joins hidden by one, and by the door, is given away by it.

## Placeholders

The stones are those of the castle, which is the author's. The mist is the one of the castle's door (colours in `doorway.fsh`): `MIST` in full light, `GLOW` with none.
