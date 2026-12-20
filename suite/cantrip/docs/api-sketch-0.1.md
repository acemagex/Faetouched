# Cantrip 0.1.0: the signatures sketch (M2a, the rules engine), second version

**A record of 0.1.0, kept as it was.** 0.2.0 (B-208) exchanged gem and glyph, replaced trinkets and inscriptions, rounds a hit once and more: [the contract](../../../knowledge/apis/suite-cantrip.md), 2.14, lists it, and [the data files page](data-formats.md) describes the files as they are.

The design record for Cantrip's first release, written before its code (B-154). It builds the row "M2a. Cantrip 0.1.0: the rules engine" of [Cantrip's contract](../../../knowledge/apis/suite-cantrip.md), section 7, and nothing of M2b's: no staff item, no casting by a player, no entity of Cantrip's, no screen, no network message. Section numbers in brackets, **[C 2.4]**, are the contract's; **[A1]** and the like are findings of [the analyst's check of the first version](../../../reference/research/2026-12-12-cantrip-01-sketch-check.md), all taken (section 14 lists where).

What 0.1.0 is: the eight elements, damage types and tags as data the mod ships; loaders and schemas for every data kind of **[C 4]**; and the engine of **[C 2]** as plain Java behind small interfaces (combatants, an arena, clocks, the casters' stores, loadouts, a host for Heddle's rules), so that every rule runs in plain tests with no game, and M2b implements the interfaces with real entities and players. A bare server loads Cantrip and its shipped data; under `-Dcantrip.test=true` it also loads the vertical slice of **[C 5]**.

## 1. What it rests on

**Heddle 0.10.0, as built** (read in `suite/heddle/src/main/java/dev/acemagex/heddle/api/` and Knack's tests): `RuleReader` reads conditions, quantities and outcomes from JSON as `DataResult`s; `Quantity.value`, `Condition.test` (a `Verdict`), `Outcome.apply(ctx, Outputs)`; `RuleContext.of(Level)` with named subjects and a seed; `DataFormat.builder(id, current).check(json, file)`. Tests read rules through Heddle's internal `Reader` over `Builtins` and an allocated empty `Level`, as Knack's `TestEnv` does (test code only; the jar names only Heddle's api), and give every context a seed so no rule reaches the level's random source **[C3]**. **Nothing new of Heddle** (the contract's section 6: M2a asks nothing). 0.1.0 registers no Heddle rule type: `cantrip:restore_charges` and the quantities of a combatant's resistance and charges need the player's state, which is M2b's (a change from **[C 2.7]**, which names the outcome; M2a tests the same avenues through `ChargeBook.restore` **[E17]**).

**The build's rules** (`suite/README.md`): requires Heddle only, `[0.10,)`; no `requiresOutside` (LDLib2 waits for M3); one ID in `suite/settings.gradle`, one `SUITE_MODS` line in `tools/suite.js` with Cantrip out of `PLANNED_IDS`; Cantrip's mutant rows in `tools/suite.js` beside Knack's; `schemas/kinds.json`. No KubeJS plugin and so no typings until M2b. **The bare run with the slice** is not `suite.js server --bare`, which passes no system property **[C2]**: it is one documented command, `node tools/headless-test.js run --bare --jvm-prop cantrip.test=true --extra-mod <heddle jar> --extra-mod <cantrip jar>`, whose log must show Cantrip's load line with the slice's counts and none refused. Changing `tools/suite.js` to pass a property is tooling for its own item, not this branch.

## 2. The shape in one paragraph

Data files are read by one reload listener into an immutable `Definitions`, through a pure function from (kind, file ID, JSON) to definitions and a `ReadLog` that the tests call directly **[C3]**. The engine is one `Battle` per server **[Q3]**: it owns the event bus with its queues and budgets, the statuses of every combatant, the hit ledger, the roots, and the cast path; it is handed `Clocks` (each player's Heddle clock, game time for everything else), a `CasterStore` (each caster's `ChargeBook`, which in M2b lives in the player's `PlayerData` and so travels with them), `Loadouts` (whose staff and trinkets a bearer has), an `Arena` (the world, across levels), a `RuleHost` (Heddle's rules), a `RandomSource` and a `Settings` record. A cast resolves through the `Pipeline` into a `ResolvedSpell`, runs its pieces, asks the `Arena` what a delivery reaches, and sends every point of damage through the one `DamageFunction`.

## 3. Packages

| Package | Holds | Names |
|---|---|---|
| `dev.acemagex.cantrip` | `Cantrip` (the `@Mod` entry), `CantripConfig` (the server config spec, refreshed into a `Settings` on load and reload) | everything internal; Heddle's api |
| `dev.acemagex.cantrip.api` | `package-info`; `EffectPiece<S>`, `PieceKind`, `PieceReadEnv`, `PieceRun`, `AimRule`, `ChargeSelector`, `RegisterCantripEvent` with its `Registrar` | Heddle's api, Minecraft, NeoForge, Gson, DFU, the JDK |
| `dev.acemagex.cantrip.data` | the definition records, one reader a kind, `Definitions`, `DataReader` (the pure two-pass reader), `DefinitionsLoader` (the reload listener), `ReadLog` | api, engine's value types |
| `dev.acemagex.cantrip.engine` | `Battle`, the interfaces of section 5, `Settings`, `CastRecord`, `Hit`, `DamageFunction`, `Resistances`, `HitLedger`, `Statuses`, `ChargeBook`, `Pipeline`, `Loadout`, `ResolvedSpell`, `StatResolver`, `StatDef`, `Amount`, `Bonus`, `Boon`, `Trigger`, `Match`, `Event`, `EventKind`, `Roots`, `Instruments`, the policy seams of section 9 | api, Heddle's api |
| `dev.acemagex.cantrip.piece` | the built-in pieces of **[C 3.5]** | engine, api |
| `dev.acemagex.cantrip.test` | `SlicePack`: the slice's built-in datapack, added only under `-Dcantrip.test=true` | NeoForge's pack finder |

The engine names nothing of `dev.acemagex.cantrip` (the config) **[C6]**; the api names nothing internal (rule 1).

## 4. The public types (`dev.acemagex.cantrip.api`)

```java
/** One kind of effect piece: Java, registered at startup, tuned by data [C 3.5]. Implemented by mods: may only gain default methods. */
public interface EffectPiece<S> {
    PieceKind kind();
    default Set<String> openToGems() { return Set.of(); }        // setting keys a design may change [C 2.6]
    default Set<String> children() { return Set.of(); }          // child lists it runs ("on_hit", "each_pulse", "on_end")
    default Set<String> childrenOpenToGems() { return Set.of(); } // child lists a design may add to (add_children) [E1]
    DataResult<S> read(JsonObject settings, PieceReadEnv env);   // at load, once
    void run(S settings, PieceRun run);                          // on the server, inside the engine
}

public enum PieceKind { DELIVERY, EFFECT }          // may gain values: a switch needs a default branch

/** Implemented by Cantrip only; may gain methods in any release. */
public interface PieceReadEnv {
    boolean isStat(ResourceLocation id); boolean isElement(ResourceLocation id);
    boolean isStatus(ResourceLocation id); boolean isSpell(ResourceLocation id);
    RuleReader rules();
}

/** The one context a piece runs with [C 3.5]. Implemented by Cantrip only; may gain methods in any release [Q1]. */
public interface PieceRun {
    OptionalDouble stat(ResourceLocation stat);        // empty where the spell has no such stat [E16]
    Set<ResourceLocation> tags(); List<ResourceLocation> damageTypes();
    long castId(); long rootId(); int depth(); boolean paid(); boolean periodic();
    UUID caster();
    Optional<UUID> target(); Optional<Vec3> point();
    /** One hit through the damage function. The engine keys it [B7]: this piece's place in the tree, the current
     *  instance, the element, the target. hitsCaster: [C 2.4] step 1's "unless the piece says so" [E8]. */
    void hit(UUID target, ResourceLocation element, int amount, boolean hitsCaster);
    /** A delivery that splits (N bolts) runs each part under its own instance index [B7]. */
    void instance(int index, Runnable part);
    void applyStatus(UUID target, ResourceLocation status, int extraDuration);
    void ward(UUID target, int wards);
    void heal(UUID target, double amount);
    void freeCast(ResourceLocation spell, Vec3 from, Set<UUID> exclude, AimRule aim, double range);   // [A5]
    void restoreCharges(ChargeSelector which, OptionalInt amount);   // empty: all [Q1]
    void outcome(Outcome outcome, UUID subject);
    void children(String list, Collection<UUID> targets, Optional<Vec3> point);
    void modifyHit(int percent); void cancelHit();     // only inside cantrip:hit_pre
}

public enum AimRule { NEAREST_ENEMY, AWAY, RANDOM, AT_TARGET }     // may gain values
public record ChargeSelector(Optional<ResourceLocation> spell, Optional<ResourceLocation> tag) { }  // both empty: all

/** Posted once on the mod bus during common setup, before any data loads; registrations are fixed after it [C4]. */
public final class RegisterCantripEvent extends Event implements IModBusEvent {
    public interface Registrar { void piece(ResourceLocation id, EffectPiece<?> piece); }
    public RegisterCantripEvent(Registrar registrar);
    /** A second under one ID throws; a DELIVERY from a namespace other than cantrip is refused in 0.1.x [C4]. */
    public void piece(ResourceLocation id, EffectPiece<?> piece);
}
```

## 5. The engine's interfaces (`dev.acemagex.cantrip.engine`, internal)

```java
public interface Combatant {
    UUID id(); boolean alive(); boolean isPlayer();
    boolean spared();                                // invulnerable, creative, the spared tag (the engine spares the caster itself unless the hit says so)
    double health(); double absorption();
    Set<ResourceLocation> kinds();                   // empty for a player [E13]
    Optional<ResourceLocation> entityType();         // the engine finds its creature file by it
    void heal(double amount);
    Vec3 position();
    Taken receive(ResourceLocation element, int amount, CastRecord record, Vec3 impact);   // [C 2.4] step 7
    Optional<SummonRecord> summon();
    record Taken(double dealt, boolean died) { }
    record SummonRecord(UUID owner, CastRecord record, long endsAt) { }
}

public interface Arena {                             // the world, across levels [Q3]
    Optional<Combatant> get(UUID id);
    List<Combatant> near(Vec3 at, double radius);    // by distance, then UUID [D1]
    void deliver(DeliveryRequest request, Consumer<Landing> landed);
    void summon(SummonRequest request);
    void unsummon(UUID summon);                      // a summon past its end
    Optional<Combatant> aim(Vec3 from, Set<UUID> exclude, AimRule rule, double range, RandomSource random);
}

@FunctionalInterface public interface Clock { long now(); }
public interface Clocks { Clock of(UUID who); Clock game(); }    // a player's Heddle clock; game time otherwise [C5]
public interface CasterStore { ChargeBook of(UUID caster); }     // M2b: PlayerData; tests: a map [C5]
public interface Loadouts { Optional<Loadout> of(UUID bearer); } // the attuned staff and the worn trinkets [A5]

public interface RuleHost {
    double quantity(Quantity q, RuleContext ctx);
    boolean condition(Condition c, RuleContext ctx);
    void outcome(Outcome o, RuleContext ctx);
    RuleContext of(Combatant c);                     // the combatant as the context's entity
    RuleContext event(Event e, UUID bearer);         // caster, target, staff, gem as named subjects [A5]
}
```

**`CastRecord`**: `castId`, `rootId`, `depth`, `paid`, `periodic`, `reactive`, `caster`, `spell` (optional), `tags` (the spell's tags after the gem stage; empty for a trinket's or status's action) **[A5]**, `slot`.

**`Battle`** (one per server):

```java
public Battle(Definitions defs, Supplier<Settings> settings, Clocks clocks, CasterStore casters, Loadouts loadouts,
              Arena arena, RuleHost rules, RandomSource random, Policies policies);
public CastResult cast(Combatant caster, int slot);                    // a player's paid cast, from its loadout
public void minionHit(UUID summon, UUID target);                       // a minion's attack [A4]
public void hurt(Combatant bearer, Optional<UUID> causingEntity, boolean causedByLiving, double amount, Optional<CastRecord> cantrip);  // M2b's hurt events
public void summonLost(UUID summon, SummonLoss reason, Optional<CastRecord> killer);
public void tick();                                                    // once, at the end of the server tick: statuses, zones' pulses, summons past their end, recharge, the queues
public Statuses statuses(); public Instruments instruments();
public void definitions(Definitions next);                             // after a reload: a new generation [D3]
```

**Summons [A4]:** `minionHit(summon, target)` is a Cantrip hit through 6.2 with the summon's record, the element its summoning piece names (`cantrip:physical` by default) and its `minion_damage`, keyed on the summon's ID and an attack counter (so two minions never share a key); the tests' stand-in minion calls it every 20 ticks, M2b's goal kit on each attack. `tick()` ends every summon past its `endsAt` through `Arena.unsummon` and fires `SUMMON_LOST` with the summon's own record (reason `EXPIRED`).

**Orders and randomness [D1]:** `Definitions` holds sorted maps; `Statuses.tick` visits combatants by UUID and each combatant's statuses by status ID; `Arena.near` returns by distance then UUID; every rule context the engine asks the host for carries the `Battle`'s `RandomSource` (seeded in tests), and so does `Arena.aim`.

**What a loadout holds [C3]:** gem and trinket IDs and the staff's frame and inscription IDs, never `ItemStack`s; a gem's grade read through a quantity is evaluated in a context the host makes for that gem (`Loadout` carries one `Supplier<RuleContext>` per gem slot, which M2b fills from the stack and the tests leave empty).

`CastResult`: `CAST`, or a refusal with its reason (`NO_CHARGE`, `COOLDOWN`, `RECOVERY`, `SILENCED`, `NOT_ALLOWED`, `NO_SPELL`, `DEAD`).

## 6. The rules, as the code holds them

### 6.1 Stats and bonuses [C 2.3]

- **Exact arithmetic [D2].** Every input (a base, a percent, a flat, a quantity's value) is rounded to 0.01 when read, and the resolver works in `BigDecimal`: value = base × (100 + Σ percent) / 100 + Σ flat, then `CEILING` to a whole number for whole stats, `HALF_UP` to 0.01 for `speed` and `knockback`, then the floor. No floating-point guard is needed, and the oracle in the tests is a separate implementation in `long` hundredths.
- **Stats:** the 19 of **[C 2.3]**; `range`, `duration`, `pulse` and `cast_time` floor at 1; `knockback` has **no floor** (a negative strength pulls, **[C 2.12]**) and is not whole **[E6]**; the rest floor at 0 and are whole but `speed`.
- **A stat the spell lacks** does not exist on it: bonuses from any source on it are ignored, except a design's flat, which becomes its base, after which every collected percent applies to it (the contract's reading, **[E4]**).
- **A setting written in a piece call is used as written; a piece reads the stat only where its setting is absent** (`speed`, `radius` in a trigger's burst) **[E15]**.
- **A non-finite value** (a quantity) is counted in `Instruments` and logged once, then read as 0; the random-loadout test fails on the count **[D2]**.
- **Scopes by source,** refused at load otherwise **[E5]**: a design's bonuses are spell scope only; a frame's global or on a `school` tag; an inscription's global or on a `theme` or `element` tag; trinkets' and statuses' any.
- **A stacking status's boon counts once,** whatever its stacks **[D3]**.

### 6.2 The damage function [C 2.4]

`DamageFunction.hit(Hit)`; each step a method with a test of its own.

1. **Spared** (`hitsCaster` lets the caster be hit) → drop, nothing fires.
2. **The ledger:** a key of (cast ID, the piece's place in the tree, the instance index, the element, the target) lands at most once per the piece's `pulse` window (no pulse: once) **[A1, B7]**; at most `hits_per_target_tick` Cantrip hits a target a tick, the rest dropped and counted. A minion's attack keys on the summon's ID and an attack counter.
3. **Redirects:** a boon's `redirect` passes the hit to the applier of one of the target's statuses; the redirected hit **restarts at step 1** with its new target and keeps its visited set **[B8]**.
4. **Resistance:** `Resistances.of(target, element)`, clamped to [`weakness_floor`, 100]; amount = ceilDiv(amount × (100 − r), 100) in `long`; 0 → `resisted`, stop. *(As built, after the author's answers of 2026-12-12: no clamp by default, the ends being the settings `resistance_floor` and `resistance_ceiling`; past 100 a creature is healed (`healed`, stop); a player and a player's summon are held at 100, only the total capped (the author's answer B, 2026-12-12). Steps 4 and 5 round up as written here, by one `Rounding` rule the server setting `rounding` names (`UP` by default, the author's choice of the reference game's rule the same day; `TOWARD_ZERO` optional); a heal by resistance rounds toward zero (the pack's own); a 0 at step 5 fires `resisted` with the reason `hit_pre`, and a cancel with the reason `cancelled`. Contract 2.4 step 4 and 2.11.)*
5. **`hit_pre`:** inline triggers in the fixed order of **[C 2.4]** (target's statuses, target's worn boons, caster's statuses, caster's worn and staff boons, the spell's design), each honouring `match`, `when`, `include_free`, `include_periodic` and `cooldown`, each allowed only `cantrip:modify_hit` and its cancel (any other piece refused at load) **[E10]**; percents summed, applied once, ceilDiv, floored at 0. **0 stops here:** no ward is spent and no hurt of 0 is handed to the game **[E9]**. M2b's script listeners follow the data triggers.
6. **Wards** (`WardPolicy`): one spent per hit of at least 1; `ward_lost`; stop. Then a `floor` control caps the amount at health + absorption − floor **[E7]**.
7. `target.receive(...)`. The `Battle` keeps the hit in flight while it runs, so a death or a hurt the game reports inside it is matched to this hit and not reported twice **[E22]**.
8. **`hit`**, with raw, resisted and dealt; the combat clocks of both sides pushed.
9. **Death:** `kill`; assists, ordered by first touch then UUID, for players whose Cantrip hit or status touched the victim within `assist_window` **[D1]**; a summon killed here gets its `summon_lost` from here only.

**Two elements, two hits** through `MultiTypePolicy` (`PER_TYPE` built); each is its own ledger key (step 2).

### 6.3 The pipeline [C 2.8]

`Pipeline.resolve(bearer, Loadout, slot)`: base; the design for (spell, gem) if any (tags and damage types added, settings and `add_children` merged into a copy of the cast tree, spell-scope bonuses and new bases, triggers bound to the spell with its resolved tags); frame and inscription; capstone (none yet); worn trinkets (each trinket file counted once, whatever is worn twice **[A7]**); the bearer's statuses' boons (each status once); stats resolved. Only the design changes tags. A staff holding one spell in two slots resolves the first only **[A7]**. **Cached on (loadout version, the bearer's status-set version, the definitions' generation)** **[D3]**.

**A free cast's spell** resolves through the bearer's loadout when the spell sits in it (its gem, frame, trinkets, statuses), else as the base spell with the bearer's trinkets and statuses **[A5]**; the oracle uses the same rule.

### 6.4 Charges, cooldowns, recovery, combat [C 2.7]

`ChargeBook` per caster, timed on the caster's clock (`Clocks.of`) **[C5]**:

- **Charges kept as charges spent [B2]:** current = clamp(max − spent, 0, max). A raised maximum adds as **[C 2.3]** says; a lowered one keeps the debt, so a trinket taken off and put back at 0 charges nets nothing. A recharge pays the debt first; `respawn: all` sets spent to 0, `empty` to the maximum. **This changes the contract's rule taken from the reference game (charges moving with the maximum, floored at 0) and is the author's to accept: built as the default because the floored rule makes charges from nothing.**
- **Time recharge [B3]:** while current equals the maximum there is no `nextRecharge`; the first spend below it sets `nextRecharge = now + every` (with `in_combat: false`, counted from the end of combat, and restarted when combat starts); each recharge pays `amount` of debt, never below 0.
- `check`, `spend` (one charge, the cooldown, the recovery), `restore(avenue, selector, amount)` honouring each spell's profile, `respawn`, `pushCombat(now)`. A free cast touches none of it.

### 6.5 Events, triggers, depth, budgets, the queue [C 2.9]

- **Kinds:** `CAST`, `HIT_PRE`, `HIT`, `RESISTED`, `KILL`, `STATUS_APPLIED`, `STATUS_ENDED`, `SUMMON_MADE`, `SUMMON_LOST`, `WARD_LOST`, `HURT`, `MOVED`, `CHARGES`. An `Event` carries kind, record, caster, target, position and fields; `SUMMON_LOST` carries **two records**: the killing hit's (depth, root, free, periodic) and the summon's own (its owner and spell) **[A6]**; `MOVED`'s position is `from` **[E21]**.
- **Bearers and their boons:** `as` is `CASTER`, `TARGET`, `OWNER` (a summon's owner, for `SUMMON_LOST` and a minion's events **[A6]**) or `NEAR` (combatants within `range` of the event's position, by distance then UUID). A bearer's boons: its `Loadouts` entry (worn trinkets; the attuned staff's frame and inscription; the designs of its slots) and its statuses, in the order of 2.4 step 5, triggers in file order **[A5, D1]**. A design's triggers see only events of their own spell unless `"any_spell": true` (this sketch's proposal beside **[C 2.6]** **[E20]**).
- **A trigger fires** when `match` passes, then `when` (through `RuleHost.event`), then its flags (a free or reactive event needs `include_free`; a periodic one `include_periodic`; an assist `include_assists`) and its cooldown on the bearer's clock.
- **The record of a trigger's action:** a new cast ID; the event's root; depth + 1; not paid; periodic inherited; the bearer as caster; a design's trigger carries the design's spell and its resolved tags, a trinket's or status's none **[A5]**. A `HURT` from a non-Cantrip source starts a root at depth 0, `reactive`, **unless** its causing entity was hit by the bearer's chain within `hurt_link_window` ticks (default 20), when it carries that chain's record one deeper **[B6]**; a `HURT` from a Cantrip hit carries that hit's record.
- **Depth binds everything that carries a record [B1]:** a queued action, a status application, a zone, a summon, a free cast and a pulse's pieces deeper than `max_depth` (4) are refused and counted, whatever made them.
- **Budgets, checked in this order, each counting an action only once admitted [B4]:** depth; the root's count against `root_budget` (48); the bearer's count this tick against `player_tick_budget` (24; it binds a mob bearer too); the queue of the root's caster (the bearer for a reactive root) against `queue_cap` (64). Over any, the action is dropped and the drop counted by kind. Pulses and minion attacks are not triggered actions and spend no budget **[C 2.9]**, which **is why their pieces are limited at load [B1]:** `cast`, `zone`, `summon` and `blink` are refused inside a status's `pulse.do` and a zone's `each_pulse`.
- **Roots [B5]:** a root's count lives while anything holds its record (a queued action, a status stack, a zone, a bolt, a summon), and `root_expiry` (600 ticks) runs from when the last of them is gone.
- **The queue:** `tick()` drains each caster's queue once, in order of first enqueue; actions enqueued while draining wait for the next tick.

### 6.6 Resistances [C 2.11]

Base: the creature file's value (a number, or a quantity through `RuleHost.of(combatant)`, rounded **toward zero** to a whole percentage **[E18]**); else the highest-`priority` kind that sets the element (equal priorities: by kind ID); else the element's `default_resistance`. Plus every live contribution: statuses' boons (each status once), and for a player its worn trinkets. A player has no kinds **[E13]**. Every element and every creature kind must have a tag of its kind under the same ID, or it is refused at load **[E14]**.

### 6.7 Statuses [C 2.10]

Per combatant, statuses ordered by status ID, stacks by application time **[D1]**. Modes `REFRESH` (keeps the longer time; takes the newer record only when it sets the time), `EXTEND`, `STACK` (the oldest replaced at the cap), `REPLACE`; a permanent one is never overwritten by a timed one. **`fresh` means the status was absent before** (a second stack, an extend, a replace or a refresh is not fresh) **[E12]**. A pulse every `every` ticks from the first stack, at the record of the **oldest live stack**, depth + 1, periodic; `per_stack` makes one hit of N **[E11]**. `show` outcomes at start, at a change of stack count, and at the end only. Controls: `silence`, `root`, `floor` (N). Mob effects read and kept for M2b.

## 7. The file formats

Every file has `"format": 1`, a schema in `suite/cantrip/schemas/`, and its page in `suite/cantrip/docs/data-formats.md`. Folders under `data/<ns>/cantrip/`:

| Kind | Folder | Fields (beyond `format`) |
|---|---|---|
| element | `element/` | `damage_type`, `colour`, `default_resistance` |
| tag | `tag/` | `kind`: `element`, `school`, `theme`, `delivery`, `creature`, `other` |
| spell | `spell/` | `tags`, `damage_types`, `level`, `stats`, `recharge`, `cast` |
| gem | `gem/` | `items` or `tag` |
| gem effect | `gem_effect/` | `spell`, `gem`, `stats` (stat → `{percent, flat}`), `settings`, `add_children` (list → piece calls) **[E1]**, `add_tags`, `add_damage_types`, `triggers` |
| status | `status/` | `stacking`, `max_stacks`, `duration`, `boon`, `pulse`, `mob_effects`, `controls` (`silence`, `root`, `{ "floor": N }`), `show` |
| recharge | `recharge/` | `time`, `rest`, `site`, `items`, `triggers`, `respawn` |
| trinket | `trinket/` | `items` or `tag`, `boon` |
| frame | `frame/` | `pattern`, `sockets`, `bonuses` |
| inscription | `inscription/` | `paths`, `bonuses` |
| creature kind | `creature_kind/` | `entities`, `priority`, `resistances` |
| creature | `creature/` | `entity`, `kinds`, `resistances` |
| resistance display | `resistance_display/` | `element`, `show` |

**A piece call:** `{ "piece": "<id>", ...settings, "<child>": [piece calls] }`; the `status` piece has the setting `extra_duration`, open to gems (G6 on S3) **[E2]**. **A boon:** `bonuses`, `resistances`, `triggers`, `redirect`, `controls`. **A trigger:** `on`, `as`, `range`, `match`, `when`, `include_free`, `include_periodic`, `include_assists`, `cooldown`, `any_spell`, `do`. **`match`:** `spell`, `tag`, `element`, `status`, `fresh`, `by_bearer`, `source_living` (M2b sets it on a hurt from the damage source; T4) **[E3]**. A `when` naming a type nobody registered is logged at load **[Q2]**.

**Reading [C7, D1, C3]:** a pure `DataReader` in two passes. First every file's ID by kind; then every body, with all IDs known; then refusal to a fixed point (a refused file refuses every file that names it, round after round, each saying why). A second file for one key is refused, naming both, the lower file ID kept: two designs for one pair, two creature files for one entity type, two gem kinds matching one item; a stack counts every trinket file it matches, each once. A spell's damage types must be among its tags, again after a design. Item, entity and mob-effect IDs stay `ResourceLocation`s and `TagKey`s, checked by an injected predicate, never through `BuiltInRegistries` **[C3]**. The loader reads no setting **[C6]**.

**Shipped by the mod:** the eight elements and their element tags, the seven delivery tags, the eight damage types (`message_id` `cantrip.<element>`, `scaling` `never`, `exhaustion` 0.1), the six policy tags of **[C 2.1]** and the tags that add them into `minecraft:bypasses_cooldown`, `minecraft:no_knockback`, `minecraft:bypasses_armor`, `neoforge:is_magic`, `neoforge:is_physical` and `apothic_attributes:cannot_critically_strike` (`"required": false` entries); death messages in the language file.

**IDs this writes that no dump holds** (the dumps hold no damage type tags at all **[C]**), for the ID guard's `extra-ids.txt`: the damage types `cantrip:fire`, `cantrip:ice`, `cantrip:lightning`, `cantrip:arcane`, `cantrip:physical`, `cantrip:dark`, `cantrip:holy`, `cantrip:poison`; Cantrip's damage type tags `cantrip:bypasses_cooldown`, `cantrip:no_knockback`, `cantrip:cannot_crit`, `cantrip:bypasses_armor`, `cantrip:is_magic`, `cantrip:is_physical`; and the outside damage type tags `minecraft:bypasses_cooldown` (in code, no vanilla file), `minecraft:no_knockback`, `minecraft:bypasses_armor`, `neoforge:is_magic`, `neoforge:is_physical` (NeoForge 21.1.265's jar) and `apothic_attributes:cannot_critically_strike` (the damage-path note).

## 8. The slice, as test data

The slice of **[C 5]** with its plain labels, namespace `cantrip_test`: spells `s1` to `s6`, gems `g1` to `g6`, the 16 designs, trinkets `t1` to `t4`, statuses `chill` and `burning`, profiles `workhorse` and `heavy`, the schools `sorcery`, `ritualism`, `summoning`, kinds `k1` to `k3`. One copy, `src/main/resources/cantrip_slice/`, with a `pack.mcmeta` (`pack_format` 48) **[C1]** and **`data/cantrip/cantrip/element/poison.json`** (`default_resistance` 100), overriding the mod's own because the pack sits on top **[A3]**. In the game `SlicePack` adds it (server data only, `Pack.Position.TOP`, always active) under `-Dcantrip.test=true` alone; it ships in every jar, inert without the property, as Knack's test behaviours do. The plain tests are given the folder's path by `build.gradle` (`systemProperty 'cantrip.slice', ...`) and read the mod's `data/` first and the slice second, a later file of the same ID replacing the earlier, as the game's pack order does **[Q4]**. `schemas/kinds.json` points each kind at the slice's folder, so the schema tool checks the files the loader reads, except the element kind, which points at the mod's own eight (a kind has one pack folder; the slice's one element file, the Poison override, has the same shape and is read by the same reader in the tests).

Gems and trinkets name vanilla items as stand-ins (diamond, emerald, amethyst shard, lapis lazuli, quartz, prismarine crystals; iron nugget, gold nugget, copper ingot, flint). The enemies are stand-ins in the tests (E1: 20 health, armour 2 against Physical, kind `k1`; E2: 60, `k2`; E3: six of 12, `k3`).

**How the slice's gems are written:** G5 on S4 uses `add_children` on the zone's `each_pulse` (a `status` piece) **[E1]**; G6 on S3 uses the `status` piece's `extra_duration` **[E2]**; G3 on S2 a `cast` piece from the victim's position, excluding it, range 12; T4 a `hurt` trigger with `match.source_living` and a cooldown of 200.

## 9. The author's open choices: defaults, and their seams

| Choice | Default built | Where it lives | The other answer costs |
|---|---|---|---|
| 8.1 who an area hits | the caster spared unless a hit says so; the rest is M2b's | `Combatant.spared` | data in M2b |
| 8.2 armour and the game's tags | Physical through armour; no vanilla elemental tags | the shipped damage type tags | a pack's tag file |
| 8.3 a gem that adds a type | once per type | **code:** `MultiTypePolicy`, `PER_TYPE` | `SPLIT` (the damage shared, the remainder to the first types: 7 into two is 4 + 3 **[E19]**): one class and a setting value; `CONVERT`: a class and a `convert_to` field |
| 8.4 spells and the hurt window | closed | M2b, setting `spell_window` | `keep`: an access transformer in M2b |
| 8.5 wards | one ward stops one hit | **code:** `WardPolicy`, `HIT_COUNT` | `POOL`: one class, a setting, and wards stored as points |
| 8.6 charges at death | `keep` | each profile's `respawn` | data |
| 8.7 where a design lives | one file per pair | **code:** the loader | designs inside spell files: a second reader |
| 8.8 tempo and combat | `recovery` 10, `combat_linger` 100 | spell data; setting | data |
| 8.9 weakness and Poison | floor −100; Poison's default 0 (the slice 100) | setting; the element file | data |
| 8.10 stacking | four modes | **code:** the `Stacking` enum | one case |
| 8.12 kill credit | assists within 60 ticks, ignored unless asked | setting; trigger flag | data |
| **new: charges spent [B2]** | charges kept as charges spent | **code:** `ChargeBook` | the contract's floored rule: a few lines, and a trinket swap makes charges |

8.11, 8.13, 8.14 and 8.16 are M2b's; 8.15 is decided (stints first, M2b).

## 10. The settings

`Settings` (an engine record; tests build it directly) from `CantripConfig` (`config/cantrip-server.toml`, NeoForge's server config, null-safe validators, a plain test of them with `null` as Heddle does), read by the `Battle` at each use and refreshed on the config's load and reload events, so a change needs no restart **[C6]**: `max_depth` 4, `root_budget` 48, `player_tick_budget` 24, `hits_per_target_tick` 8, `queue_cap` 64, `root_expiry` 600, `combat_linger` 100, `assist_window` 60, `hurt_link_window` 20, `weakness_floor` −100, `summon_cap` 8, `creative_free` true, `spell_window` `"close"`.

## 11. Tests

Plain JUnit with a `TestEnv` like Knack's (Heddle's real reader, an allocated level, seeded contexts), `Stand` combatants, a `PenArena` (pens for E1, E2, the swarm, and an unkillable dummy pen), maps for `Clocks`, `CasterStore` and `Loadouts`, and the slice read through `DataReader` from the folder `build.gradle` names.

- **One test per rule:** each step of 6.2, the ledger with two elements landing two hits **[A1]**, a redirect re-checked at its new target **[B8]**, 0 after `hit_pre` spending no ward; rounding and clamps; the three scopes, percent before flat, a design's new base, ignored bonuses on absent stats; charges spent, a T3 swap ten times at 0 still 0 **[B2]**, a spend at full after 1,000 idle ticks coming back `every` ticks later **[B3]**, every recharge avenue and `in_combat`; each stacking mode, `fresh`, the permanent rule, pulses, `per_stack` as one hit, `show` at start, change and end only; depth through a free burst and a minion's loss, `SUMMON_LOST` with two records and `as: owner` **[A6]**, hurt roots and the link window **[B6]**; **periodic inheritance** (T2 never fires on G5-on-S4's chill), **budget exemptions** (pulses and minion attacks spend none), **the queue drained once a tick**, a free cast skipping checks, per-caster queues **[B4]**, roots kept while a carrier lives **[B5]**; trinkets counted once and one spell per staff once **[A7]**; each loader refusal and the fixed point; S4 dealing 0 to K2 and K3 stand-ins **[A3]**.
- **The slice's figures:** every number of **[C 5.5]**.
- **The random-loadout test:** at least 2,000 seeded loadouts, slots' spells and trinkets **drawn with replacement** **[A7]**, a fifth with a test-only caster status of +50% damage; each against each pen for 600 ticks with every trigger live; a scripted caster casting slots in turn whenever allowed, minions attacking every 20 ticks through `minionHit`. **Every run** is checked against the oracle (every stat and every hit) and the ceilings that do not scale with damage: max charges 18 and at most twice the base, current within [0, max]; free actions per root 12 and free casts 6; minion hits at most one per 20 ticks and 20 a life; no budget or queue drop; the queue empty within 5 ticks; no non-finite count. **The damage ceilings** (one hit 20; one paid cast on one target on its tick with what it sets off 36, measured in the dummy pen; over its life without minions 48; minion hits' damage 200 a cast; one cast on all targets 100) **apply only to runs without a test status** **[A2]**.
- **Negative controls, each a test that must see its guard act:** a looping fixture stops at depth 4, and with `max_depth` 1,000 the free-actions ceiling check must fail; two players' hurt-triggered boons answering each other through Cantrip's hits stop at the cap, and through a non-Cantrip bounce within the link window too **[B6]**; a chain of minion deaths with `include_free` grows one deeper a death and stops; a contagious status (a fixture whose pulse would apply itself near) is refused at load, and one applied by triggers among twenty stand-ins stops at the depth cap **[B1]**; the oracle comparison fails on a resolver that multiplies percents and on a damage function that rounds down *(as built, also on an engine set to round toward zero)*.

`tools/suite.js` gains Cantrip's mutant rows beside Knack's (each adding new files, never rewriting a resource a test reads).

## 12. What M2b adds on this

The staff item and component; the staff's charge book in its component (charges spent and its times, rebased by `ChargeBook.handOver` when the staff changes hands); the player's `PlayerData` (known spells, attunement, the tempo), the real `Clocks`, `CasterStore` and `Loadouts`; the `Combatant` over `LivingEntity` and the `Arena` over levels; Heddle rule types; the game's hurt, death and combat events into `hurt`, `summonLost` and the combat clocks; the HUD, keys, sync, the stint priority. Nothing in 0.1.0's formats changes for it.

## 13. The first version's open questions, answered by the check

1. `PieceRun` is Cantrip's to implement and may grow; `arena(Class)` is dropped; `EffectPiece` is typed now **[Q1]**.
2. `match` sits beside `when`, evaluated first **[Q2]**.
3. One `Battle` per server; only the `Arena` spans levels **[Q3]**.
4. One copy of the slice, with a `pack.mcmeta`, a path from the build, pack order in the test reader, and the bare run's property **[Q4]**.

## 14. Where each finding of the check went

A1, B7: 4 (`hit`, `instance`), 6.2 step 2. A2: 11. A3: 8. A4: 5 ("Summons"). C3's loadout and D1's orders: 5 ("What a loadout holds", "Orders and randomness"). A5: 4 (`freeCast`), 5 (`Loadouts`, `RuleHost.event`, `CastRecord.tags`), 6.3, 6.5. A6: 6.5. A7: 6.3, 11. B1, B4, B5, B6: 6.5, 11. B2: 6.4, 9. B3: 6.4. B8: 6.2 step 3. C1, C2: 1, 8. C3: 1, 7. C4: 4. C5: 5, 6.4. C6: 3, 10. C7: 7. D1: 5, 6.5, 6.7, 7. D2: 6.1. D3: 6.1, 6.3. E1 to E22: in the sections their brackets name. **What the contract should take back (the check's section G)** goes to the plan session, which keeps `knowledge/`: the M2a row's ceilings under the test status (A2), charges spent (B2, the author's), pulses and depth, the hurt link and the root's life (B1, B6, B5), and `knockback`'s floor (E6).
