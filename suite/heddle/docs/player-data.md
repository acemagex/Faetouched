---
title: "Heddle Per-Player Data"
summary: "Persistent per-player data slots with death survival rules and private server-to-player synchronization."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/PlayerData.java
depends_on:
  - suite/heddle/docs/architecture.md
---
# State sent to one player: `PlayerData` (0.7.0)

For mod authors. A `PlayerData<T>` is a value kept on each player: saved with the player under a whole-number format with its migrations, optionally kept through death, sent to that player only, and replaced whole. It is a thin definition over NeoForge's data attachments, which already save a value, copy it on death when asked and send it to one player; `PlayerData` adds the format number and migrations, the rule that a value is replaced whole, and listeners on the client. Heddle's own running set of activities is one; Knack keeps its cooldowns and running state in one. The design record is `api-sketch-0.7.md`, section 9.

## Defining one

```java
public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "mymod");

public static final PlayerData<State> STATE = PlayerData.builder(State.CODEC, State.STREAM_CODEC, State::empty)
        .format(2)
        .migrate(1, old -> old.set("charge", old.createDouble(0)))   // format 1 had no charge
        .keepOnDeath()
        .register(ATTACHMENTS, "state");                             // mymod:state
```

- **`builder(saved, sent, empty)`:** a `Codec` for the saved form, a `StreamCodec` for what is sent to the client, and the value a player starts with.
- **`format(n)`:** the format values are saved in now (default 1). Raise it whenever the saved form changes.
- **`migrate(from, step)`:** lifts a value saved in format `from` to `from + 1`, working on its saved form as a `Dynamic`. A value several formats old goes through each step in turn.
- **`keepOnDeath()`:** keep the value when the player dies. It is always kept through a change of dimension and a return from the End (NeoForge's attachments do that).
- **`register(register, name)`:** registers the attachment type in your own `DeferredRegister`; its ID is your namespace and the name. Remember to register the `DeferredRegister` on your mod bus.

## Using it

```java
State s = STATE.get(player);                          // either side; on a client, the copy the server last sent
STATE.set(serverPlayer, s.withCharge(3));             // server: replace whole and send
STATE.update(serverPlayer, st -> st.withCharge(3));   // server: sent only if the new value differs (equals)
```

- **Replace whole, never change in place.** Records with `with...` methods suit it. A value changed in place is neither saved reliably nor sent.
- **Sent to the player only,** on every `set` (and `update` that changes it), and by NeoForge on login, respawn and a change of dimension.
- **Never write a value every tick.** Write times to count from: a cooldown is "ends at clock 13,100" on the player's own clock (`HeddleApi.activities().clock(player)`), and the client counts down from it.
- **Keep it small:** it travels whole on every change.

## On the client

```java
HeddleClientApi.playerData().onUpdate(STATE, s -> hud.refresh(s));   // each value the server sends, as it arrives
HeddleClientApi.playerData().onCleared(STATE, hud::reset);           // left the world, respawned or changed dimension
```

`onCleared` is told whenever the client's player is made anew (leaving the world, a respawn, a change of dimension), since the new player holds no values; after a respawn or travel the values the server kept arrive again through `onUpdate` a moment later, while a value not kept through death (no `keepOnDeath()`) starts empty. `onUpdate` is told with the value just read from the network, a moment before NeoForge stores it on the player, so read the value the listener is given rather than calling `get` inside it. Each listener runs in its own try: one that throws is logged and the rest still run.

## The saved form

`{ format: <n>, value: <the codec's form> }`, as NBT inside the player's data. Reading it:

| Saved format | What happens |
|---|---|
| The current one | Read |
| Older, with a migration for each step | Lifted step by step, read, and saved again in the current format |
| Older, with a step missing | Refused: logged, and the player starts with the empty value |
| Newer than this version knows (a world opened with an older mod) | Refused the same way |
| Not a saved value at all | Refused the same way |

A value its own codec cannot write (one the codec's checks refuse) is logged and left out: of that save, and of the copy a respawn makes, so the player still respawns and starts with the empty value.
