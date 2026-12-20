# Cantrip 0.4.0: the signatures sketch (the first playable staff)

The design record for B-212, written before its code: segment 3 of [Cantrip's contract](../../../knowledge/apis/suite-cantrip.md), section 7. It builds the contract's 3.1 to 3.7, 3.10 and 3.11 on the engine of 0.3.0 (B-210, on `main`). Numbers in brackets, **[C 2.4]**, are the contract's sections. **[read]** is a fact read for this page in NeoForge 21.1.265's patched game source (`suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`) or in the named mod's source; everything else is this page's design. Nothing here has run.

**What he will do with it** [C 7]: take a ready staff from a command, cast four spells at four kinds of enemy, swap a gem by command, take a second staff with other glyphs, break an enemy with a spell and with a sword, root one and see it refuse the next root. His question: does casting four spells feel quick in real time, and does a glyph change how a spell is played?

## 1. The delay, which decides the shape

What passes between a press and what the player sees, worked out from the code:

| Step | Right-click | A direct key | Why **[read]** |
|---|---|---|---|
| Press to the game's handling | 0 to 50 ms, 25 on average | 0 to 1 frame | The use button is read once a client tick (`Minecraft.handleKeybinds`); a key's event fires as the window is polled, once a frame (`KeyboardHandler.keyPress`, last line) |
| **The client's own showing** (section 5) | next frame | next frame | Drawn from the client's own ray, before any answer |
| To the server's thread | under 1 ms in single player between ticks, up to the rest of a tick if one is running; half the ping on a server | the same | `MinecraftServer.waitUntilNextTick` runs tasks as they arrive |
| The server's decision and hits | in the message's own handling, no tick waited for | the same | `Battle.cast` runs the delivery at once: a line and a burst land inside the call |
| The answer to the client | at once; a message sent inside a tick waits for that tick's end | the same | Connections flush at once outside `tickChildren`, which holds them back (`suspendFlushing`) |
| The hurt flash | the next frame after it arrives | the same | `broadcastDamageEvent`, handled as it arrives |

| At 60 frames a second | To the sound and the HUD | To the effect's particles | To the hit (a line, a burst) |
|---|---|---|---|
| Single player, key | 10 to 35 ms | 10 to 85 ms | 15 to 60 ms |
| Single player, right-click | 10 to 85 ms | 10 to 135 ms | 20 to 110 ms |
| A friend's server at 60 ms ping, key | 10 to 35 ms | 10 to 85 ms | 75 to 130 ms |

Particles wait for the client's next tick (`ParticleEngine.tick` takes them from a queue), and the swing moves by ticks too, so it is seen 50 to 100 ms after a key **[read]**. The sound and the HUD are what can be immediate.

So three things are designed for it:

1. **The client shows the cast without waiting for the server,** whatever the ping: its sound, the charge gone and the recovery bar on the next frame; the swing and the line or the burst on the next tick (section 5).
2. **A direct key sends from the key's event, not from the tick.** That saves 25 ms on average, the largest part of the wait in single player.
3. **A press during the recovery is kept, not lost** (section 4): four keys pressed in a row cast one after another, half a second apart.

**What the staff's own numbers add on top, and no code can remove:** the recovery of 10 ticks, a bolt's flight (1.5 blocks a tick: 10 blocks in a third of a second) and a zone's first pulse, 20 ticks after the cast [C 5.5]. If "quick" fails, these are the first things to change, all data.

**Measured, not only worked out:** `/cantrip timing` (client) prints, over the last 50 casts, the least, middle and most time from press to the first frame of the HUD's answer, to the first effect drawn, to the server's answer, and to the first hurt it caused; `/cantrip last` prints the server's half. Headless rows hold the server's part to "the hit lands in the same server tick as the message". Only his client can give the first columns, so his pass ends with that one command.

## 2. What the engine must gain

The engine stays pure. Each of these is small, has plain tests and a mutant, and none changes a figure of the contract's section 5.

| # | What | Why | Lines |
|---|---|---|---|
| N1 | **A `Battle` for each level,** held by the core | `Arena.near` takes a point and no level, so one battle for the server would let two fights at the same coordinates in two dimensions hear each other (B-210's note). One per level needs no change to `Arena`, `Event` or a test. What a player keeps between levels (charges, tempo, loadout) is outside the battle already; statuses move with the entity (N2). **Each battle's `Loadouts` answers only for bearers in its own level,** or a zone whose caster has gone elsewhere would look for their context and throw. What is lost on the way: a curio's and an enchantment's cooldown, and a chain's count | 0 |
| N2 | `Optional<Kept> keep(UUID)` and `void takeUp(Combatant, Kept)`: one combatant's stacks, next pulses, wards and meter, every time as **ticks left**. Restored records get new cast and root IDs, the same new root for stacks that shared one | The saved form [C 4], across an unload, a restart and a change of level. IDs start at 1 in each battle, so an old root's ID would otherwise charge a new chain's budget | 110 |
| N3 | `void present(UUID)`, and `gone` forgets the caster too | `recharge` runs only for casters that have cast since the server started (`knownCasters`, filled by `cast` alone): a player who logs in with charges spent would recharge nothing until their first cast. And the set never shrinks | 8 |
| N4 | `onStatus(StatusChange(who, status, stacks, ticksLeft))`, clarity included, 0 stacks for an end | **Nothing applies a status's `mob_effects` or its `root` control today:** the engine reads both and leaves them to the core, and clarity fires no event to hear | 20 |
| N5 | `onZone(ZoneMade(record, point, radius, duration, pulse, spell))` | The zone lives in the engine's list; nothing tells the world to show it | 12 |
| N6 | `knockback` on a damage piece and its place (`impact`, `caster`), carried by `Hit` and reported | The stat exists and nothing reads it, so a spell that writes it does nothing and no one is told [C 2.12, point 4]. The core pushes after the hit | 35 |
| N7 | `cast(caster, slot, boolean spends)` | Creative casts without spending a charge: the setting is read and used by nothing. Cooldown and recovery still run | 6 |
| N8 | `cantrip:break_step`, a Heddle quantity type over the engine's own meter | The engine hands the break display's outcome a named number (`RuleHost.of(c, number, value)`), and a Heddle context holds no named numbers of the asker's: section 10 has the form | 15 |
| N9 | **A hit the creature refuses fills nothing** ("158 - A", the author, 2026-12-16): `Taken` says whether the game took the hit. What the hit does to the meter is worked out before it is dealt, as now, and written down straight after, before `hit`, `kill` and `died` fire. A one-shot still breaks and fires its effect, and the breaking hit's amount is untouched | His 120 C: the meter builds by "damage dealt", and a refused hit deals none. Weapon hits work so already: they are judged after the game has let them through | 25 |
| N10 | One counter for every status version | `Statuses.forget` sets a bearer's version back to 0, so after a death or a reload a number can come round again with other statuses, and the pipeline answers with the spells it remembered for it | 4 |
| N11 | `inFlight` goes back to the hit it was, not to none | A hit set off inside another hit's `hurt` clears the outer one's mark, and the outer death is then told twice | 3 |

## 3. Items and components

**Two item classes in the api,** which the pack registers under its own IDs [C 3.1]: `dev.acemagex.cantrip.api.item.StaffItem` and `CutGemItem`. The api may name nothing internal (rule 1), so each hands its calls to `ItemHooks`, an interface in the api that Cantrip's core fills at start, as `HeddleApi` is.

```java
public class StaffItem extends Item {
    public StaffItem(Properties p);                 // stacks to 1
    InteractionResultHolder<ItemStack> use(...);    // client: ItemHooks.use; server: always pass (section 4)
    boolean shouldCauseReequipAnimation(old, now, slotChanged);  // only another slot or another staff's id
    boolean shouldCauseBlockBreakReset(old, now);                // only another staff's id
}
public class CutGemItem extends Item { }            // its name and tooltip from cantrip:cut_gem
```

- **A charge may be written on the held staff at any time.** The two overrides close what the contract's section 4 and `suite/README.md`'s rule 4 warn of: the game resets a block being mined, and plays the pull-up animation, only if the item says so (`MultiPlayerGameMode.sameDestroyTarget`, `ItemInHandRenderer.tick`) **[read]**. Better Combat's and the game's attack cooldown restart only for another item, never for a changed component (`Player.tick`) **[read]**. So the charges stay on the staff, with no second count on the player to write back.
- **`cantrip:staff`**, `StaffData`, format 1, as [C 3.1] has it: `id` (absent until the staff is first attuned, so a `/give` with a component needs none), `frame`, `wood`, `enchantment`, `faces` (always four), `charges` (per spell: `spent`, `next`, `ready`; with `clock` and `bearer`, below). Unknown fields are kept in a `rest` map and written back. A newer `format` is kept whole as it was read, casts nothing, and is logged once.
- **`cantrip:cut_gem`**, `CutGem(int format, ResourceLocation spell)`.
- **Equality is the one trap.** `ItemStack` has no `equals`, so a record holding one is equal only to itself. A copied stack shares its component's value and still matches, but a value that was read back, sent or rebuilt does not, though it says the same: two such staves count as different wherever the game or we compare stacks (`ItemStack.matches`), and writing the staff anew would resend it with nothing changed. A face's gem is a `GemStack` whose `equals` and `hashCode` are `ItemStack.matches` and `ItemStack.hashItemAndComponents`, and which gives out copies only. A plain test holds both, over a staff written and read back.
- **Attack damage and speed** come from the pack's item properties (choice 8.14 (b)): damage 2, **speed left at the game's 4.** Better Combat cancels a right-click while a swing winds up **and** until the attack cooldown has passed 1 less the weapon's upswing (`MinecraftClientInject.pre_doItemUse`) **[read]**, three quarters of it here. At a sword's 1.6 a right-click would be dead for 9 ticks after every stab, and after taking the staff in hand; at 4 it is under 4 ticks. The four keys never pass through it.
- **Tooltip** through a Heddle describer for `cantrip:staff` [C 3.1], which needs the client to know which pairs have a design, and the colours: `cantrip:parts`, one sync channel with the spells' gem types, the gems' and elements' colours, and the pairs as ID pairs. The contract's six channels split out of it when the codex needs their words (segment 4).

**What the player holds,** `cantrip:caster`, a `PlayerData`, format 1, kept on death: known spells (empty in this segment), the attuned staff's ID, the selected face, the recovery's end and `combat_until`. It is sent on every change, so the tempo, which can change on every hit, is copied in only on a cast and at logout (`PlayerLoggedOutEvent` comes before the save in `PlayerList.remove` **[read]**); the HUD reads the messages of section 4 instead.

**`Staves`,** the server's finder, once a tick for each player and before each cast:

- **The attuned staff counts wherever it is in the player's own inventory,** and casts only from a hand. So a zone still pulsing while the player has swapped to a sword keeps its staff's break effect [C 2.13, "a slot of the player's attuned staff at that moment"], and charges come back in the bag. In a chest it is nobody's. The last slot it was in is looked at first.
- **`Loadout`:** a new one, with a higher version, when the frame, wood, enchantment or faces differ from the last. **The version comes from one counter for the whole server:** the pipeline remembers resolved spells by bearer and version, so a count that began again at each login would hand back the spells of an earlier staff. Curios are empty until segment 4. Each level's battle is told only of bearers in that level (section 2, N1).
- **`ChargeBook`:** one live book for each staff found, read from the component, written back after a tick or a cast that changed it. A component changed by something else (a command, another player's hand) is read again.
- **A staff that changes hands:** the component keeps the last bearer and that bearer's clock at the last write. Another bearer takes it up with `handOver(clock, now)`. The contract asks for the clock when the staff left them, which cannot be known for a staff put in a chest by a closing screen. With the last write's, a new bearer may wait longer than was left, never more than the whole wait.

## 4. The casting path

**One message, one server method.** Right-click and the four keys both send `cantrip:cast`; `StaffItem.use` on the server does nothing. The game's own use packet still goes (its answer, pass, changes nothing), and the client decides alone whether the off hand is tried, as it always does (`Minecraft.startUseItem`) **[read]**. The contract's `cantrip:refused` is an answer like any other here (`CastAnswer`, with the reason). One message means one numbering of presses, which is what lets an answer be matched to what the client has already shown.

```java
record CastRequest(int press, int slot, InteractionHand hand, boolean use, float yaw, float pitch)      // to the server
record SelectRequest(int slot)                                                                          // to the server
record CastAnswer(int press, Battle.CastResult result, OptionalInt waits, int serverMicros)             // to the client
record Charges(List<Face> faces, int recovery)   // per face: current, max, ready in, next in (ticks from now)
record LoadoutView(int version, List<FaceView> faces, boolean attuned)
        // per face: spell, glyph, design state, colour, kind, range, radius, width, speed, count, spread, cooldown, recovery
record Dropped()                                                                                        // at most one a second
```

`Casting.request(ServerPlayer, CastRequest)`, on the server's thread, in this order:

1. Refused without a word: a fake player, a spectator, a dead or sleeping player, more than 8 requests in a tick, a slot outside 0 to 3, a yaw or pitch that is not a finite number.
2. The player turns to the message's yaw and pitch, as the game does for its own use packet (`handleUseItem`) **[read]**. A key's press would otherwise be aimed by a look up to a tick old. The position stays the server's.
3. The attuned staff is in the hand named, or, for a key, in either hand. Else `NOT_ALLOWED`.
4. **A stint first** [C 3.3]: `use` asks `inputClaims().under(player, USE)`, a key asks `atHit(player, the aim ray's first hit, USE)`; `outranks(SPELL_BAND)` refuses. `CLAIMED` joins the results.
5. **Somewhere to land:** a zone, a summon and a blink ask `Aim.place` first, and a spell with no ground to stand on is refused as `NO_PLACE` before its charge is spent. (The engine spends, then asks the arena.)
6. `battle.cast(...)`. A recovery or a cooldown with few ticks left is kept instead (below).
7. The answer, at once; `Charges` when a count or a wait changed; the effects for everyone but the caster.

**Kept presses.** A press that meets the recovery, or a cooldown of at most `cast_buffer` ticks (setting, default 10), is kept. **One for each face, in the order pressed,** so 1-2-3-4 in a quick roll casts all four, one each half second; pressing a face again moves it to the end. Each is asked everything again when its turn comes (the hand, the claim, the place, the charge) and is aimed by the look of that moment. Putting the staff away drops them all.

**Held buttons.** A held right-click repeats every 4 ticks (`rightClickDelay`) **[read]**, and a held key repeats at the keyboard's rate and counts a click each time **[read]**. Only a fresh press is kept. The client sends a right-click's repeat when at most 4 ticks are left, so nothing is cast after the button is let go; a key's repeats are dropped. A refusal is told once for each fresh press.

**What right-click answers on the client:**

| The client believes | `use` answers | So |
|---|---|---|
| It will cast, or be kept | consume | The off hand is not tried |
| Recovering, a repeat | consume, nothing sent | **Holding the button never raises the off-hand shield between two casts.** The contract's "a refused cast answers pass" names no charge and a cooldown [C 3.3]; a recovery is neither |
| No charge, or a cooldown too long to keep | pass, a line on the action bar, a quiet sound | The off hand is tried |
| A place claimed above the spells' band, not attuned, no spell | pass | The stint's click goes on (for a claim, silently) |

A key says the same on the action bar, and one line more for a claimed place.

**Selecting:** the cycle key, and sneak with the wheel (`InputEvent.MouseScrollingEvent`, cancelled) only while the attuned staff is held. The client changes at once; the server keeps it.

**The keys** are five key mappings. Cycle starts on the key left of 1 (`` ` ``), which nothing in his own key file uses; the four casts start unbound [C 3.3]. They are read in `InputEvent.Key` (a press, not a repeat) and `InputEvent.MouseButton.Post`, which come after the mapping has counted its click **[read]**; those clicks are then used up.

**A key can outrun the hotbar.** The client tells the server of a new slot only on its next tick, or on a use or an attack **[read: `MultiPlayerGameMode.ensureHasSentCarriedItem`]**, so "scroll to the staff, press 1" would be refused: the server still sees the last item. The client sends the slot itself just before the cast (the game's own packet; sending it twice does no harm). If the staff is not in hand yet, because a number key waits for its tick, the press waits for that tick too.

## 5. What the client shows before the answer

`CastPreview`, client only. On a press it believes in, at once:

| Shown | How | If the server refuses |
|---|---|---|
| The staff swings (from the next tick) | `player.swing(hand)`, which also tells the others | nothing to undo |
| The cast's sound | one of the game's own for each delivery, at the player | nothing to undo |
| The charge, the sweep, the recovery bar | the HUD's own count of presses not yet answered | put back by the answer |
| A line, a burst | the client's own ray (`Aim`, the same class the server uses) and the effect between or at its ends | the effect is already fading |
| A zone's ring | on the ground the client found, for 10 ticks, then the real zone's | it fades |
| A bolt | its sound and a flash at the hand; the bolt is the server's | nothing to undo |
| A blink | a puff where the player stands; the move itself is the server's | nothing to undo |

- **The server's own effect goes to everyone but the caster** (`Effects.play(level, run, except)`), and Heddle's client plays the caster's (`HeddleClientApi.effects().play`): both built in Heddle 0.11.0 for exactly this.
- **No bolt of the client's own in this release.** One that flies ahead of the server's word would gain 5 to 25 ms in single player and most of the ping on a friend's server, at the price of two bolts to keep in step. It is built if `/cantrip timing`, or he, says the bolt is late; the cast's press number is sent with the real bolt already, so the two could be matched, and the preview would take a negative entity ID (the client's level removes whatever has the same one **[read]**).
- **The pull-down.** After any used item the game drops the hand (`ItemInHandRenderer.itemUsed`) **[read]**, so a staff cast by right-click would sink and climb back at every cast. The staff's `IClientItemExtensions.applyForgeHandTransform` draws it without that drop for 10 ticks after a cast.
- **No rule is worked out on the client** [C 3.7]: it counts down what it was told. Its idea of a wait is late by half the ping, which the kept press covers.

## 6. Aim, and the arena over a real level

`Aim` is common code, used by both sides: the eye, a look, a range, an assist.

- **The ray** [C 3.4]: blocks by collision shape (`ClipContext.Block.COLLIDER`), entities by their boxes grown by 0.3, the nearer wins; a part of a creature (`PartEntity`) counts as its parent.
- **What is a target:** a living, `attackable()` entity (so never an armour stand **[read]**), not a spectator.
- **`WorldArena implements Arena`,** one for each level:
  - `near`: by the distance to the creature's box, not to its feet, so a large creature is in a burst that touches it; then UUID.
  - **Line:** from the eye to the first collision shape; every box, grown by `width` [C 3.5], that the segment crosses, by distance.
  - **Burst:** at the creature hit (its middle), the face hit (a tenth of a block off it) or the ray's end; each creature in the radius needs a clear ray from the centre to its middle.
  - **Bolts:** `count` of them in a level fan, `spread` degrees apart about the look; instance = index.
  - **A chain's and a free cast's next target** needs a clear ray too, so neither goes through a wall.
  - `aimPoint`: the aimed point, then down at most 4 blocks to something to stand on.
  - `move`: the same, and the body must fit; the caster leaves any vehicle, and its fall ends.
- **`LivingCombatant`** wraps a `LivingEntity`. `spared`: invulnerable, a creative or spectator player, not `attackable()`, or in the entity type tag `cantrip:spared`. `tamedBy`: `OwnableEntity`. `hunts`: `Mob.getTarget`.
- **`HeddleRules implements RuleHost`:** contexts with the level, the entity, and an event's parties as `caster`, `target`, `staff` and `gem`.

**Entities** [C 3.5], registered by Cantrip, neither saved:

- **`cantrip:spell_bolt`,** a `Projectile`: straight or falling, one step a tick, **its first step in the tick it is made**; the game's own impact event, so a dodge works; ends after its range. Drawn as the spell's gem item, always lit, by a renderer of ours: the game's hides a thrown item for its first two ticks near the camera (`ThrownItemRenderer`) **[read]**, a tenth of a second of nothing. It is drawn from beside the hand and drifts onto the true path over the first four blocks, since a bolt from the eye is a dot in the crosshair.
- **`cantrip:spell_zone`:** no body and no renderer: each client throws the ring's and the floor's dust from its radius and colour, and it ends with the engine's zone. The engine pulses; the entity only shows.

## 7. The game's half of a hit

`LivingCombatant.receive` calls `hurt` with a `DamageSource` of the element's type, the caster as the causing entity, no direct entity [C 2.4 step 7], and as position **where the hit came from** (the caster's eye, or an area's centre), not the impact point the contract names: a shield compares that position with the way its bearer faces, and an impact on the body itself is on no side. What was dealt is read from `LivingDamageEvent.Post` for that same source: the new damage and what absorption took, so a hit on golden hearts still counts as one.

| Event, priority | What Cantrip does |
|---|---|
| `LivingIncomingDamageEvent`, LOWEST | Its own hit: the window is set to 0 (2.12). **A summon's own blow** (its melee, no Cantrip type): cancelled, and `battle.minionHit` in its place |
| `LivingDamageEvent.Pre`, LOWEST | **A player's weapon hit** (2.12, point 7): the causing entity a real player, the direct entity that player or a projectile of theirs, not a Cantrip type, not in `cantrip:not_weapon_hits`. `battle.weaponHit`, and the new amount set. A machine's stand-in player is not one |
| `LivingDamageEvent.Post` | Our own: what `receive` answers. Another's: `battle.hurt`; and the combat clock of both sides |
| `LivingHealEvent`, LOWEST | Not our own heal: `battle.healed` with what will really be restored |
| `LivingDeathEvent`, LOWEST | `battle.died`; a player's charges follow their profile's `respawn` here, while the staff is still on them; a player's summons go |
| `LivingChangeTargetEvent`; once a second | The combat clock: a mob that takes a player as its target, or has one within 16 blocks (2.7) |
| `PlayerWakeUpEvent` | `rest`, only for a whole night (neither flag set: `ServerLevel.wakeUpAllPlayers`) **[read]** |

**What the pack's other mods do to these hits** (read in the source clones; Alex's Caves, Alex's Mobs, Supplementaries and Twilight Forest differ from the installed build by a minor version, Mowzie's Mobs read in its jar):

| Mod | What it does | What it means here |
|---|---|---|
| Apothic Attributes | Multiplies a hit whose direct entity is a projectile; dodges a hit whose direct entity is a player or a mob; crits anything with a living cause unless its type is in `cannot_critically_strike` | Nothing to a spell: no direct entity, and the eight types are in that tag. A bolt is still dodged at its impact, by its own event |
| The same, from a melee hit | Up to three more hits of its own types (current health, fire, cold), the player both cause and direct entity | **Each would pass for another sword swing.** Named in `cantrip:not_weapon_hits` |
| The same, on heals | Scales or cancels a heal (HIGH) | Cantrip listens at LOWEST, and measures its own heals by the health before and after |
| Twilight Forest | Cancels a player's hit on an enemy in an area they have not reached; a fortification shield cancels a hit that does not bypass armour | Kept: a spell does not pass its progression. Only Physical meets the shield |
| Alex's Caves | Cancels heals while irradiated; zeroes damage on a possessed creature | Kept |
| Artifacts | Adds invulnerable ticks for a wearer, after the hit | Kept: only a player wearing one, and spells pass the window |
| Better Combat | Calls the game's own `Player.attack` for each creature in the swing | Each is a weapon hit, as wanted |
| KubeJS, In Control, the pack's fixes | No handler on damage (In Control's event file is empty) | |

- **`cantrip:not_weapon_hits`**, written by the pack: `minecraft:thorns` (the enchantment's, Artifacts' and Alex's Mobs' all name the wearer as both), `minecraft:indirect_magic` (a thrown harming potion is a projectile its thrower owns), and Apothic's `current_hp_damage`, `fire_damage`, `cold_damage` and `bleeding`. TNT needs no entry: it is no projectile.
- **Creatures of several parts.** The Hydra's body refuses every hit and its heads pass theirs on; Alex's Caves' parts refuse on the server and the body takes the hit. So the arena remembers the part a ray or a burst met, and `receive` tries the creature first and that part if it was refused.
- **A creature that refuses a hit** (a Wroughtnaut struck on its armour, a Lich behind its shield, a Twilight area not yet reached): **it should fill nothing,** N9 in section 2 ("158 - A", the author, 2026-12-16).
- **Nobody else.** Every installed jar was searched, nested ones too (306 jars, 2026-12-16), for the damage, shield and heal events, for mixins naming `hurt` or the steps inside it, and for listeners through Architectury, Balm, Puzzles Lib and the Fabric API. Enabled mods not in the table: Supplementaries, Farmer's Delight, Create, Mowzie's Mobs and Alex's Mobs (side effects only, but Mowzie's: Fragility raises a hit, Sunblock holds its bearer up), Waystones (a hit resets its warp timer, through Balm). What such a search cannot see is a creature's own `hurt` or `isInvulnerableTo`.

**Knockback** (N6) is pushed after the hit, by `LivingEntity.knockback`, so a creature's resistance to it counts.

## 8. What is kept on creatures

`cantrip:statuses`, an attachment on living entities [C 4], players too.

- **The creature leaves the level before it is saved.** When a chunk is let go, the game stops tracking its creatures at once, which is when `EntityLeaveLevelEvent` comes, and stores them a moment later; an autosave has no event at all; and at a server's stop every creature is saved once more after its level has closed **[read: `PersistentEntitySectionManager.updateChunkStatus`, `processUnloads`, `close`]**. So one rule: **the attachment writes the state it holds, if it holds one, and otherwise asks its level's battle.** It holds one from the moment its entity leaves (`keep`, then `gone`) until a battle has taken it up. With nothing to keep it writes nothing. The game writes an attachment only once something has asked for it, so a battle that looks a creature up makes it there and then (B-220): a creature that came while time was frozen was saved without its statuses, because a frozen level takes nobody up by itself.
- **Battles are dropped only when the server has stopped** (`ServerStoppedEvent`), never when a level unloads.
- **Taking up:** `EntityJoinLevelEvent` comes before the entity can be found **[read]**, and a chunk shown again after being hidden brings its creatures back with no join event at all **[read]**. So each level keeps a list of entities whose attachment holds a state, tried at the start of every tick until the entity is found or removed, and any lookup of one takes it up first. The first time in a creature's life (a flag) `battle.joined` gives it the statuses its Types and Species start it with.
- **Times are saved as ticks left,** so a broken creature in an unloaded chunk is still broken for what was left of its window [C 2.13]. **The pause after a break is saved too:** the contract's list of what is kept leaves it out, and reloading the chunk would skip it.
- Mirrored effects (N4) are ordinary effects of the game, with the status's length and no particles. `root` is three attribute modifiers of minus 100% (movement, flying and jump strength), not saved, put back on loading.

**Summons** [C 3.5]: `cantrip:summon` (the owner) on the entity. Cantrip adds three goals (follow the owner, take the owner's target, melee) and clears the creature's own. It goes when its owner dies, logs out or changes level. When its chunk unloads the battle counts it as dismissed and nothing touches the entity there (removing one while the game walks that chunk's list could stop the server); whatever comes back from a save, or from being hidden, without a battle that knows it is removed. The contract's table has its record saved; nothing is left to read it for.

## 9. The HUD

`cantrip:staff`, a GUI layer of Cantrip's own above the hotbar's [C 3.7], shown while the attuned staff is in either hand: four faces left of the off hand's slot, each 20 pixels: the spell's icon, its charges, a sweep for its cooldown, the glyph's small mark (dim where the pair has no design), an outline on the selected one and a thin one on a kept press, the recovery as a 1-pixel bar under all four, and a mark that flickers when an action was dropped. Client settings: side, offset, scale, hidden. Icons are textures by name, `<namespace>:textures/cantrip/spell/<path>.png` and `.../glyph/<path>.png`; one that is missing is drawn as a square of its colour with the spell's first letter.

It sets blending itself and puts it back, pushes one pose and pops it, and a failure is logged once and turns the layer off, as Heddle's row does.

## 10. The pack's side

All under `faetouched`, plain placeholder names ("Test Staff", "Gem J1").

**Items:** `minecraft/kubejs/startup_scripts/faetouched_cantrip.js`, with KubeJS's `createCustom(id, () => new Class(new Properties()...))`: it runs the supplier inside the game's item registration, makes a name and no model **[read: `RegistryEventHandler`, `BuilderBase`]**. `faetouched:cantrip_staff` and `faetouched:cantrip_gem_j1` to `_j5`. The raw gems stay vanilla stand-ins in the gem files, as in the slice: nothing cuts them yet.

**The slice's data:** `minecraft/kubejs/data/faetouched/cantrip/`, written from Cantrip's own test slice by `prototypes/magic/pack-slice.js`, so the two cannot drift: the namespace changed, the entities and items swapped for the pack's, the curios left out, the displays added; `--check` compares. Cantrip's jar names nothing of the pack (rule 3).

**Creatures:** EntityJS `createCustom` copies of a vanilla class, with that class's own renderer (`setRendererFromType`), not saved, no egg **[read: `CustomEntityBuilder`]**. No model, texture or animation is needed.

| ID | Copy of | Scale | Why this one |
|---|---|---|---|
| `faetouched:cantrip_e1` | wolf | 1 | Quick; strikes back |
| `faetouched:cantrip_e2` | iron golem | 1 | Heavy; strikes back. The game's own walks only about every 12 seconds, so the pens script gives it a stroll of its own (`RandomStrollGoal`, every second or so, at the golem's own 0.6, so it is still in the ring at the first pulse): a root then shows |
| `faetouched:cantrip_e3` | pig, six of them | 0.5 | Small; run about when hurt, so an area has to be aimed. An animal runs only from what is in `minecraft:panic_causes`: see below |
| `faetouched:cantrip_e4` | polar bear | 2 | Large; strikes back |
| `faetouched:cantrip_minion` | iron golem | 0.5 | Cantrip clears its goals and adds its own |

- **None is a `Monster`.** The test world is Peaceful, and there the game removes every one of that class on its first tick, whatever its category **[read: `Mob.checkDespawn`]**. An iron golem also hunts anything hostile through walls, which would be the other pens. So the pens need no change of difficulty; in Peaceful nothing strikes him, and on any other difficulty three of the four strike back once hit.
- **Animals run from spells:** Cantrip gains a tag of its own, `cantrip:panic_causes` with all eight types, added into `minecraft:panic_causes` as its other policies are. Without it a cow struck by fire stands where it is. A change to the contract's table in 2.1.
- **Category `creature`:** Zombies Break Build lets everything of the `monster` category dig (`affectedEntityIdList = ["@monster"]` in `minecraft/config/zombies-break-build.toml`).
- **An EntityJS copy inherits neither its class's attributes nor its size** **[read]**: health, armour, damage (2 for every one), speed, knockback resistance and `sized(...)` are written out, the box by hand, since the default is one block by one. An attribute the class asks for and lacks would throw. A row spawns each, waits five seconds, and lets it fight.
- Their Kinds, Types and the one Species are the slice's placeholders, on these five types only. **No vanilla or modded creature gets a Kind, a Type or a resistance from this release.** What does reach every creature is the break meter [C 2.13]: a sword now fills it on a cow. Nothing follows from that but the mark below.

**What shows on a creature,** through Qualia's own outcomes, so Cantrip names nothing of it:

- A labels quale, `faetouched:cantrip_status` (chill, burning, rooted, clear, broken), and a number quale, `faetouched:cantrip_break` (0 to 4). Jade shows both as lines already **[read: `suite/qualia/docs/display.md`]**.
- A look file **for the five test creatures only:** broken, a gold outline and the word over its head; rooted and clear, the word; chill and burning, the game's snowflake and flame. Outline, particles and name reach every renderer **[read: `look.md`]**. Any mob of 20 health breaks on one sword swing, so a mark on everything would put gold outlines all over his world; how a break shows on real enemies is segment 5's and his.
- The statuses' `show` outcomes are `qualia:set_quale` with `add` and `remove`; the break display's `on_fill` is `qualia:set_quale_from_number` with `{ "type": "cantrip:break_step" }` (N8), and its `on_end` sets the number back to 0, since a break's end empties the meter without crossing a step. All of them stand inside an `if` on an entity type tag of the five. Heddle's `target_number` reads only a target's numbers and its names take no colon **[read: `Builtins`]**, so the type is Cantrip's own.
- `cantrip:clear_of_holds` is overridden by the pack to show itself, as the contract allows.

**`cantrip:spared`:** `keeper_wisps`' entities and every `easy_npc` one, each ID from `reference/dumps/entity_type.txt` as the tag is written, `"required": false`.

**Pens and ready staves:** `minecraft/kubejs/server_scripts/test_world/cantrip_pens.js` adds `/cantrip test pens` and `/cantrip test staff` to Cantrip's root, in the way the showcase builds its stations: force the chunks, fill, spawn with a tag, teleport. Four pens in a row, 9 by 9, solid walls 3 high and a block of space between two; along them **a lane at the height of the wall tops,** with steps down and a gate to each pen. He casts down into them, so nothing stands in a spell's way (iron bars would: they collide, and a spell's ray stops at what collides). While he is there: a pen that has been emptied fills again after 5 seconds, and the attuned staff is filled every 10. He is put in survival, and what he was in comes back with `clear`. Refused outside the test world.

| Staff | Faces | Frame, wood, enchantment |
|---|---|---|
| 1 | S1 + L1, S2 + L4, S3 + L2, S4 + L6 | F1, W1, N1 |
| 2 | S1 + L5, S2 + L3, S3 + L1, S5 + L1 | F2, W2, N1 |

Staff 1 has the root (S4 + L6) and the bolt that became three; on staff 2 the same bolt burns, the line answers a kill, and the fourth face is the summon. A gem swapped by command: `/cantrip set gem 4 faetouched:s6`.

**Placeholder art,** 16 by 16, by `tools/placeholder-cantrip.js` from recoloured shapes, each his to replace, under `minecraft/kubejs/assets/faetouched/textures/`:

- `item/cantrip_staff.png`, `item/cantrip_gem_j1.png` to `_j5.png`
- `cantrip/spell/s1.png` to `s6.png`
- `cantrip/glyph/l1.png` to `l6.png` (8 by 8)

Models are JSON (`item/handheld`, `item/generated`). Sounds are the game's, named in Java by its own constants.

## 11. Commands

One root, `/cantrip`, every line in `visualizer/commands.json` with its slice.

| Command | Level | What |
|---|---|---|
| `/cantrip staff [<player>]` | 0 (2 with a player) | The attuned or held staff, face by face: spell, glyph and whether it does anything, every stat, charges, waits |
| `/cantrip target` | 0 | The creature looked at, as the server has it: Kind, Types, Species, each resistance, the meter, broken and for how long, statuses with ticks left, wards |
| `/cantrip last` | 0 | Your last ten presses: the result and why, what each hit, the server's time |
| `/cantrip budget [reset]` | 2 | What each guard dropped, in this level |
| `/cantrip attune` | 2 | The held staff becomes yours (and gets its ID) |
| `/cantrip set frame\|wood\|enchantment <id>\|none` | 2 | On the held staff |
| `/cantrip set glyph <face> <id>\|none`, `/cantrip set gem <face> <spell>\|none` | 2 | The same; `gem` puts in that spell's cut gem. A spell twice on one staff is refused |
| `/cantrip charges full\|empty` | 2 | The attuned staff's |
| `/cantrip gem <spell>` | 2 | A cut gem in the hand |
| `/cantrip timing [reset]` | client | Section 1 |
| `/cantrip test staff 1\|2` | 2 | The pack's: a ready staff, attuned, full |
| `/cantrip test pens [again\|clear]` | 2 | The pack's: the four pens, and the player in front of them |
| `/cantrip test row <name>` | 2 | Headless rows, only under `-Dcantrip.test=true` |

The contract's `/cantrip break` (5.7) is part of `target`. `target`, `last` and `timing` are there so that a miss is not silent (the testing loop's ninth rule and after).

## 12. How each part is tested without a player

**Plain tests** (no game): N2 to N11; the component's and the messages' forms, unknown fields and a newer format kept; `GemStack` equality; kept presses and repeats, over the pure half of `Casting` (a clock, a result, what to do next); the attachment's rule (hold, ask, take up) over a stand-in battle, in every order the game can call it; `Aim`'s geometry over stand-in shapes; the client's count of unanswered presses, as a pure class. A mutant for each rule.

**Rows on a bare server** (Heddle and Cantrip, `-Dcantrip.test=true`): `suite/cantrip/testing/world.json`, run as `/cantrip test row <name>`. **The stand-in is a real `ServerPlayer` on an empty connection, put in with `PlayerList.placeNewPlayer`,** as the game's own test helper does (`GameTestHelper.makeMockServerPlayerInLevel`), but in survival. The other suites' `FakePlayer` joins no level, so the battle would not find it, and joining, leaving, dying, crossing and logging out would never be run. One row uses a `FakePlayer` to see it refused. The staff and gems come from test items Cantrip registers only under the switch.

| Rows | What each holds |
|---|---|
| `cast-*`, one a spell | The message to the hit, in one server tick for the line and the burst; amounts on each Kind as 5.5 has them |
| `cast-key`, `cast-roll` (four faces in four ticks, all cast), `cast-repeat`, `cast-claimed`, `cast-no-place`, `cast-empty`, `cast-slot` (the slot packet just before) | The path of section 4, through the handler the network calls, with messages encoded and read back |
| `line-wall`, `burst-wall`, `bolt-wall`, `chain-wall` | Nothing passes a wall, and the same shot does pass with the wall gone |
| `bolt-three`, `zone-pulses`, `blink-fits`, `summon-fights`, `summon-cap`, `summon-owner-gone` | |
| `weapon-hit`, `weapon-arrow`, `weapon-not` | A sword on Physical 50 and 99; an arrow; thorns and a harming potion do nothing here (the test slice ships `cantrip:not_weapon_hits` with both, since the mod's own is empty) |
| `sword-after-spell` | A sword on the tick after a spell lands whole (2.12) |
| `break-spell`, `break-sword`, `break-effect-once` | Section 5.7's "What to see in the game" |
| `root`, `root-clarity` | **Over ticks:** a creature with a target stays where it is for 40, walks again, and a second root is refused for 100 |
| `heal-game`, `death-fall`, `rest` | |
| `kept-unload`, `kept-hidden`, `kept-autosave` | Broken, chilled, warded and in the pause: its chunk let go and back; hidden and shown without being saved; an autosave between joining and being taken up: the same state each time |
| `kept-frozen` (B-220) | Come and chilled while time is frozen: a save of it has the chill |
| `kept-restart` | The same over a real stop and a second start on the same world. `headless-test.js` makes a new world each run, so it gains a second start (`--then <rows>`) |
| `gem-back` | A gem taken out and the same spell set again: its charges still spent |
| `budget-swarm` | L3 in the swarm after a burst has hurt it: what the guards dropped |
| `bearer-away`, `quantity` | A zone left behind by a caster who has changed level, with a pair whose number is a Heddle quantity: the tick goes on |
| `two-levels` | Two fights at the same coordinates in two dimensions hear nothing of each other |

**Marks and faults** (the build's rule 8): the data keys the world acts on (a spell's `cast` settings, a status's `mob_effects` and `controls`, a summon's `entity`, a profile's `time` and `rest`) and the behaviours with no key (a wall stops a line, a unloaded creature keeps its state, a held swing is not a spell), each with its row and a fault that row must catch.

**The pack's half:** a test world module `C`: C1 builds the pens by the command, waits five seconds, finds every creature there, and hits each from the lane with each delivery, then breaks and kills it and sees the pen fill again; C2 makes both ready staves by the commands and casts all eight faces; C3 reads the quales after a chill, a break and a root, and that a cow broken by a sword has none. Then one full-pack run, alone, whose log must show Cantrip's files with none refused.

**Only his client shows:** the delay, the keys and the wheel, the swing, the HUD, the bolt and the ring, the off hand. For these an independent reader checks draw state (blend, pose, shader colour put back; nothing cached across a resource reload; a missing texture) and input (one press, one message; nothing while a screen is open; the wheel left alone without the staff) before the pack half is built.

**His pass,** one setup, as it would be handed to him:

> Bind four keys under Controls, Cantrip (M, comma, full stop and one more are free in your key file). Then `/cantrip test pens` and `/cantrip test staff 1`. Say only what is wrong.
> 1. From the lane, cast all four faces, with right-click and with the keys. Roll the four keys quickly once.
> 2. Break the golem with the sword, then with a spell. A gold outline means broken.
> 3. The golem strolls. Cast face 4 at it: a second later it stands still, marked "rooted". Cast face 4 again as soon as it is ready: the golem walks on for about four seconds, marked "clear", before anything holds it again.
> 4. `/cantrip set gem 4 faetouched:s6`, and cast it.
> 5. `/cantrip test staff 2`, and cast its four faces.
> 6. `/cantrip timing`, and send the line it prints.

**Step 3, checked against the numbers:** the golem is immune to Poison and still takes the root, since a status never asks a resistance (`Battle.applyStatus`). The zone's first pulse comes at 20 ticks and holds to 60; clarity runs to 160. Its cooldown is 60, so the second zone is laid at 60 to 80 and pulses from 80 to 100, inside the clarity. The first zone's own last pulse, at 160, holds the golem again for two seconds [C 5.5]. That is the "about four seconds" of the step. C1 runs the same casts at the same times on a golem held still by its own goals being off: one that strolls may have left the ring by 160.

## 13. The slices

Each is committed and reviewed by itself; each leaves the build green.

| Slice | Holds | Seen by |
|---|---|---|
| **1. What the engine gains** | N2 to N11, plain tests, mutants, the contract's and the schemas' lines | Plain tests |
| **2. The staff as an item** | Items, components, `GemStack`, `cantrip:caster`, `Staves`, `cantrip:parts`, the describer; `/cantrip staff`, `attune`, `set`, `gem`, `charges` | Plain tests of the forms; rows |
| **3. The engine in the world** | `Battles`, `WorldArena` but for bolts, `LivingCombatant`, `HeddleRules`, the events of section 7, statuses' game half, `cantrip:restore_charges`, the tag `cantrip:panic_causes`; `/cantrip target`, `budget` | Rows: hits, heals, deaths, weapon hits, roots |
| **4. Saving** | The attachment and its rule, taking up, leaving, the second start in `headless-test.js` | The `kept-*` rows, a real restart among them |
| **5. Things that fly, stay and fight** | The bolt, the zone, summons, the blink | Rows |
| **6. Casting** | The messages, `Casting`, kept presses, claims, selecting; `/cantrip last` | Rows that send the real messages |
| **7. The client** | Keys, right-click, what is shown at once, HUD, the bolt's renderer, settings, `/cantrip timing` | Reading only: an independent read of draw state and of input, before the pack half is built on it |
| **8. The pack** | Items, the slice's data under `faetouched`, creatures, displays, pens, ready staves, placeholder art, the tags | The test world's module C; one full-pack run |
| **9. Closing** | Marks and world faults (rule 8), all mutants again, pages, the contract, his pass | |

## 14. Defaults taken, his to overrule

1. A press during the recovery is kept, one for each face, and they cast in the order pressed. Holding right-click casts at the recovery's pace.
2. A right-click during the recovery never reaches the off hand. With no charge, or a long cooldown, it does.
3. The staff counts for its zones, charges and break effect while it is anywhere in the player's own inventory; it casts only from a hand.
4. Charges and cooldowns run on while the staff lies in a chest, for the player who last bore it.
5. Summons go when their owner changes dimension, and when they are left so far behind that their chunk unloads; not only on death or logging out (8.16).
6. A chain and a free cast need a clear line to their next target.
7. A zone, a summon or a blink with nowhere to land is refused and costs nothing.
8. A creature counts as hit by an area when any part of its box is inside.
9. The attack of a machine's stand-in player (a Create deployer's) meets no Cantrip resistance and fills no meter.
10. Armour stands are never hit by a spell.
11. Only a whole night's sleep is a rest. Recharging at a site comes with the workstation.
12. The staff hits for 2, at the bare hand's speed, so right-click is free again at once after a stab.
13. Crossing a dimension resets a curio's and an enchantment's cooldown.
14. Animals run from a spell that hurts them, as from a sword.
15. The test creatures' marks are only theirs: nothing shows on an ordinary mob that a sword breaks.

## 15. Left out, and where it goes

- Curios worn, channelled spells, the codex, and every recharge site (`cantrip:recharge_sites` too, though the tag would work without a workstation): segment 4.
- A KubeJS binding: none is needed yet; data files and commands do all of this segment.
- Death messages that name the caster [C 2.4 step 7]: the plain text stands.
- Jade lines, behaviours, and a creature's resistances shown as a quale [C 2.11: the display file is read and nothing uses it yet]: segment 5. `/cantrip target` prints them.
- A bolt of the client's own (section 5): only if the delay asks for it.

## 16. What the analyst changed

An analyst read this page against the engine, Heddle and the game's source before anything was built (2026-12-16). Its findings are worked in above: pens that Peaceful would have emptied and bars that stop spells; a pass whose third step had no charge left; saving, whose first text had the order of an unload backwards; versions that could repeat and bring back an old staff's spells (N10); kept presses that lost the second and third of four; a key that outran the hotbar; particles that wait for a tick; summons removed while the game walks their chunk; a caster in another level (N1); a nested hit that cleared the outer one's mark (N11); a stand-in that never joins; and the split of slice 3.
