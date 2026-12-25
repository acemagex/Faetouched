---
title: "Heddle Sync Channels"
summary: "Registering server-to-client definition sync channels with reload broadcasts and disconnect clear hooks."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/sync/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Sync: data loaded on the server, sent to clients

The one way a suite mod sends data it loaded on the server (definitions from a datapack, say) to clients, in single-player and on a dedicated server alike.

```java
static SyncChannel<MyDefinitions> DEFINITIONS;

modBus.addListener(RegisterHeddleEvent.class, e ->
        DEFINITIONS = e.syncChannel(ResourceLocation.fromNamespaceAndPath("mymod", "definitions"),
                MyDefinitions.STREAM_CODEC,                 // StreamCodec<? super RegistryFriendlyByteBuf, MyDefinitions>
                server -> MyDefinitions.of(server)));       // made at send time, from the running server

// on the client (a tooltip):
DEFINITIONS.clientValue().ifPresent(defs -> ...);
DEFINITIONS.onClientUpdate(defs -> ...);                   // runs on the client's main thread
DEFINITIONS.onClientCleared(() -> ...);                    // runs on the client on logout and at login (a proxy's switch of server says no logout), after every channel is empty
```

## When it is sent

- To a player **when they join**, and to every player **after `/reload`**, both after the reload listeners have run (Heddle listens to NeoForge's `OnDatapackSyncEvent`).
- Again to everyone when the owner calls `push(server)` outside a reload.
- The value is made by the owner's function at send time, so nothing stale is sent and no static copy outlives an integrated server.

On the client, `clientValue()` holds the last value received; it is empty before the first and after leaving a server (Heddle empties every channel on logout, then tells every channel's `onClientCleared` listeners, so each listener sees every channel already empty). "Cleared" is also the state before the first value arrives, so a subscriber builds nothing until `onClientUpdate`. A cleared listener may not be null; if one throws, Heddle logs it once and still runs the rest. On a dedicated server `clientValue()` is always empty.

## On the wire

- One payload type, `heddle:sync` (versioned "2" since 0.7.0, with all of Heddle's payloads; "1" before), one payload per channel: the channel's ID, then its value encoded by its own codec, **prefixed by its length**.
- A client that does not know a channel (the two sides have different mod sets) skips its bytes and logs once per channel. A value its codec cannot read whole is dropped with one log line, and the old value stays.
- **Keep a channel's value under 64 KiB.** Heddle refuses to send one whose encoding passes 1,000,000 bytes (one error line; the client keeps its old value). The game's own limit for the body of a clientbound custom payload is 1,048,576 bytes (`ClientboundCustomPayloadPacket.MAX_PAYLOAD_SIZE` in Minecraft 1.21.1).
- Each mod needs no network registration of its own; register channels in `RegisterHeddleEvent` (they are fixed after it).

## Heddle's own channel

`heddle:manifest` holds the IDs of the server's channels and a round number, raised at each send round; it is sent last in each round. Its only use is to show that sync reaches a client: on joining, and after each `/reload`, the client's log gets

    Heddle sync: received <n> channels, round <r>

`/heddle sync` on the server lists the channels and the last round.
