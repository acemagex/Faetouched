# Cantrip 0.1.0's signatures sketch: an analyst's check (B-154)

Written by an analyst subagent (claude-code/claude-opus-5-5) for B-154 on 2026-12-12. Read-only; nothing in the sketch, the contract or the code was changed.

**What was checked:** `suite/cantrip/docs/api-sketch-0.1.md` (the sketch, cited as **S**) against `knowledge/apis/suite-cantrip.md` (the contract, **C**) sections 2, 4, 5, 7 and 8; Heddle 0.10.0's `api` package as built (`RuleReader`, `RuleContext`, `Quantity`, `Condition`, `Outcome`, `Outputs`, `Verdict`, `Subject`, `DataFormat`, `RegisterHeddleEvent`, `PlayerData`, `HeddleApi`, `ConditionType`, `OutcomeType`); Knack's `TestEnv.java`; `suite/README.md`; and, to confirm claims, `tools/suite.js` (`SUITE_MODS`, `server`, `runServer`), `tools/headless-test.js` (`--jvm-prop`), Heddle's `ServerConfig.java` and `CueDrawSettingTest.java`, the numbers check (`reference/research/2026-12-12-cantrip-numbers-check.md`, section 6), the damage-path note (lines 80 and 104), NeoForge 21.1.265's universal jar (`AddPackFindersEvent`, the damage type tags) and vanilla 1.21.1's `Pack` class (javap). All paths are in the task folder `.tasks/B-154/` unless they say otherwise.

**Note:** the builder has already started beside the sketch (uncommitted on `task/B-154`: `Cantrip.java`, `engine/StatResolver`, `CastRecord`, `Combatant`, `RuleHost`, `Amount`, `Bonus`, `StatDef`; Cantrip's `SUITE_MODS` line is in). Where that code already follows a reading this note questions, the finding says so.

## Conclusion

The sketch's shape is right: a pure engine behind `Combatant`, `Arena`, `RuleHost` and `Clock`, the slice as data, an oracle and negative controls, nothing of Heddle 0.11.0. It can be built on Heddle 0.10.0 under the build's rules with two small additions (a `pack.mcmeta`, a way to pass `-Dcantrip.test=true` to the bare server). But as written it **would fail its own slice tests in at least three places**, leaves **four guards that can be bypassed**, and has **no engine entry for several things the contract's M2a row tests** (a minion's attack, a summon's expiry, a non-casting bearer's boons, a free cast's origin). None needs Heddle; all are cheapest to fix in the sketch, before the engine's tests are written around them.

Ranked findings, most consequential first (each with its fix below):

1. **A1** The hit ledger keys a hit by piece only, not by element, so a two-element spell's second hit is dropped (S 6.2 step 2, against C 2.4 step 2). Breaks four 5.5 figures.
2. **A2** The random-loadout test fails by construction: the +50% test status pushes slice hits past the 5.5 ceilings (S2 on E2: 23 > 20).
3. **A3** The slice's Poison override (default 100) has to live outside `cantrip_test`, and the plain tests must apply pack order; as sketched, S4 hurts E2 and E3.
4. **B1** Pulses (statuses' and zones') pass every guard: a pulse that applies a pulsing status, casts, or makes a zone or summon spreads with no bound.
5. **B2** Charges can be made from nothing: take off T3 at 0 charges, put it back, +2, again and again (C 2.3's own rule, S 6.1).
6. **A4** No engine entry for a minion's attack or a summon's expiry, so S5's figures, the minion ceilings and the minion-death control cannot be run.
7. **A5** Triggers cannot be wired as sketched: no way to find a non-casting bearer's boons, a trigger action's record has no spell or tags, a free cast has no origin or range (G3 on S2), `when` has no context with the event's parties.
8. **A6** `summon_lost` carrying the killer's record also makes the killer the event's caster, so G3 on S5 fires for the wrong player.
9. **B3** The time recharge is undefined at full charges; read literally, a spend at full refunds itself on the next tick.
10. **B4** The queue cap is one queue for the level (S) where C says 64 per player: one player's chain drops another's actions.
11. **C5 / Q3** One `Clock` and the charge books inside a per-level `Battle`, where C needs the player's own clock and charges that follow the player across dimensions.
12. The rest (B5 to B8, C1 to C7, D1 to D3, and section E's 22 smaller gaps) in their sections; section G lists what the contract itself should take back.

The four questions of S 13, in short: (1) `PieceRun` can grow without breaking if it is declared Cantrip's to implement; drop `arena(Class)`; fix `EffectPiece`'s shape now. (2) `match` beside `when`, evaluated first, with a `source_living` field added for T4. (3) One `Battle` per server, not per level. (4) One copy is sound with a `pack.mcmeta`, a directory the tests are told about, pack order in the test loader, and the bare run's JVM property. Details in section F.

## A. Faults that would fail M2a's own tests, or drop a contract rule they test

### A1. The ledger drops the second element's hit (high)

- **C 2.4 step 2:** "each damage type of a hit is its own hit, so three bolts land three hits and a two-element spell two. (The analyst found the first draft's 'same piece' would have dropped both.)"
- **S 6.2 step 2:** "the same `pieceKey` on the same target at most once per the piece's `pulse` window"; **S 5** `Hit.pieceKey` is "the cast's ID with the piece's path in the spell and, for many bolts, the bolt's index". The element is not in the key, so `MultiTypePolicy` (S 6.2, "Two elements, two hits") makes two hits with one key and the ledger drops the second. This is the first draft's fault again.
- **What it breaks in the slice (C 5.5):** S1+G2+T1 "6 Fire and 6 Ice, 12" becomes 6; S3+G2 "11 a cast to E2 (3 Ice and 8 Lightning)" becomes 3; S3+G2+T2 "14 to each ... 84 on six ... the only loadout that clears the swarm (12 each) in one cast" becomes 9 each and clears nothing; the "one paid cast on all targets 100" row loses its maximum.
- **Fix:** the ledger key is (cast ID, the piece's path in the tree, the instance index, **element**, target). Write it in S 6.2 step 2 and in `Hit`, and add a unit test: one damage piece, a spell with two damage types, one target, two hits land.
- **And the piece must not choose the key** (`PieceRun.hit(..., String pieceKey)`, S 4): see B7.

### A2. The random-loadout test cannot pass with the +50% status (high)

- **S 11** (and **C 7**'s M2a row in the same words): "in a fifth of them a test-only caster status of +50% damage ... fails on ... any ceiling of [C 5.5]". The 5.5 ceilings were set for the slice ("set so the slice passes", C 5.5; numbers check section 6, whose table has no row for the test statuses). With +50% (the numbers check's X1, global damage +50%), ordinary slice loadouts cross them:
  - one hit: S2 alone on E2, damage ⌈10 × 150/100⌉ = 15, then ⌈15 × 150/100⌉ = ⌈22.5⌉ = **23 > 20**;
  - one paid cast on one target: S1+G1+T1 on E3's resistances, ⌈6 × 175/100⌉ = 11 a bolt, ⌈11 × 125/100⌉ = 14, three bolts **42 > 36**;
  - over a cast's life: S4+G4 on E1, ⌈3 × 1.5⌉ = 5 a pulse, 11 pulses, **55 > 48**;
  - one cast on all targets: S3+G2+T2 on six E3, ⌈7 × 1.5 − 2⌉ = 9 Ice and 9 Lightning plus T2's 4, 22 each, **132 > 100**.
  Across 2,000 seeds with a fifth carrying the status, these loadouts are certain to come up.
- **Fix:** split the checks. Every run checks the oracle (every stat, every hit) and the ceilings that do not scale with damage (charges, free actions and free casts per root, budget drops, the queue). The damage ceilings (one hit, one cast on one target, over its life, on all targets, minion hits' amounts) apply only to runs with no test-only status. Write the same in C 7's M2a row, which has the same wording.

### A3. The slice's Poison rule lives outside its namespace (high)

- **C 5.4:** "In the slice's pack data Poison's `default_resistance` is 100, so only K1 is hurt by S4"; K2 and K3 set no Poison resistance; 5.5's table gives S4 "0" on E2 and E3 and "immune".
- **S 8:** the slice is "in the namespace `cantrip_test`", files under `cantrip_slice/data/cantrip_test/cantrip/...`; the mod ships `cantrip:poison` with 0 (S 7, "Shipped by the mod"). As sketched nothing raises Poison to 100, so S4 hurts E2 and E3 and the "immune" figures fail.
- **Fix:** the slice pack also holds `cantrip_slice/data/cantrip/cantrip/element/poison.json` (default 100), overriding the mod's file because the pack sits on top (S 8 already says "required and on top"). Then the plain tests' loader must apply the same order: read the mod's `data/` first and the slice's second, a later file with the same ID replacing the earlier. Say both in S 8, and add a test that S4 deals 0 to a K2 and a K3 stand-in.

### A4. No engine entry for a minion's attack or a summon's end (high)

- **C 3.5:** "A minion's attack is a Cantrip hit through 2.4 ... carrying the summon's record, with `minion_damage` as its amount"; "A summon ends at its end time". **S 11** tests C 5.5's "S5's sliver on E1" and minion ceilings ("one per 20 ticks, 20 a life, 200 a cast"), and, per C 7, "a chain of minion deaths whose depth must grow by one a death"; the 600-tick fight exists because minions expire at 400 (numbers check, section 6).
- **S 5** `Battle` has `cast`, `freeCast`, `fire`, `tick` and no way to make a hit that is not a piece's, and `tick()` lists "statuses, pulses, recharge, the queue", not summons. `Arena.summon` "makes a minion", and nothing says who makes it attack or end.
- **Fix:** add `Battle.minionHit(UUID summon, UUID target)` (the hit through 2.4 with the summon's record, the element its spell names, Physical by default, and a ledger key of the summon's ID and an attack counter, so two minions of G1 never share a key), and make `tick()` end summons past `endsAt` through the `Arena` and fire `summon_lost` with the summon's own record. In tests the pen's stand-in minion calls `minionHit` every 20 ticks; in M2b the goal kit does.

### A5. Triggers cannot be wired as sketched (high)

Four gaps, each enough to stop a slice trigger:

- **Whose boons?** S 6.5: "On `fire(e)`: gather the boons of the bearers `as` names". But a loadout reaches the `Battle` only as an argument of `cast(caster, loadout, slot)` (S 5). T4's bearer is hurt without casting; T2's bearer is the chill's applier, whose cast may be long over when the status lands (a bolt still in flight, a zone placed earlier); a bearer may be any combatant. **Fix:** a `Loadouts` source injected into the `Battle` (`Optional<Loadout> of(UUID)`; M2b: the attuned staff and Curios; tests: the pen's map), or `Combatant.loadout()`.
- **A trigger action's record has no spell and no tags.** S 6.5's record is `{castId, rootId, depth + 1, paid: false, periodic, caster: bearer}`; S 5's `CastRecord` has `spell (ID or none)` and no tags (the built `CastRecord` agrees: no tags field; `triggered(newId, bearer, spell)` takes a spell). C 2.4 says a hit carries "the spell's tags after the gem stage", and C 2.10 that every stack keeps "the applier's cast record (caster, spell, tags, depth)". Without tags, `match.tag` on a stored status answers from whatever the caster holds now. Without a rule for the spell, the minion-death control fails for the wrong reason: G3 on S5's burst would carry no spell, a minion it kills is lost in an event of no spell, and S 6.5's "a design's triggers see only events of their own spell" stops the chain before depth does. **Fix:** `CastRecord` carries `tags` (an immutable set); a design's trigger action carries the design's spell and that spell's resolved tags; a trinket's or status's carries none. Add both to S 6.5.
- **A free cast has no origin or range.** C 3.5: `cantrip:cast` is "a free cast of a named spell **from a point or entity of the event**, aimed by a rule"; C 5.2's G3 on S2: "a free S2 **from the victim** at the nearest other living thing **within 12**". S 4's `PieceRun.freeCast(spell, AimRule)`, S 5's `Battle.freeCast(CastRecord, UUID caster, spell, AimRule)` and `Arena.aim(UUID from, AimRule, double range)` take neither a point nor (in the first two) a range, and the victim is dead by then, so an aim "from" its UUID has nothing to stand on. **Fix:** `freeCast(spell, Origin origin, AimRule aim, double range)` with `Origin` a point and an optional entity to leave out, and `Arena.aim(Vec3 from, Set<UUID> exclude, AimRule, double range)`. Also say how a free cast resolves its spell (S 6.3 resolves a loadout's slot, but G3's free S2 is not cast from a slot): recommended, through the bearer's current loadout when the spell sits in it (its gem, frame, trinkets, statuses), else the base spell with the bearer's trinkets and statuses; the oracle uses the same rule.
- **`when` has no context with the event's parties.** C 2.9: "`when` is a Heddle condition with the event's parties as named subjects (`caster`, `target`, `staff`, `gem`)". Heddle's `Subject.entity` and `Subject.item` need a real `Entity` and `ItemStack`, which the engine never holds; `RuleHost` (S 5) takes a finished `RuleContext`, and `Combatant.ruleContext()` gives one combatant's. **Fix:** `RuleHost.eventContext(Event e, UUID bearer)`: M2b builds the named subjects, the tests return the allocated-level context.

### A6. `summon_lost` makes the killer the event's caster (medium-high)

C 2.9: "A summon's loss carries the record of the hit that killed it when a Cantrip hit did, and the summon's own record otherwise"; S 6.5 says the same. The record also names the caster, so when player A's spell or minion kills player B's minion, the loss event's caster is A: B's G3 on S5 (`as: caster`) does not fire for B's own minion, and A's G3 on S5 fires if A's killing record is of spell S5 (A's minion did it). **Fix:** the event carries both records: the killing one for depth, root, free and periodic (as C says), the summon's own for its owner and spell; add `as: owner` (and let a design's spell filter read the summon's spell for this event). Then the minion-death control tests what C means.

### A7. Two of the analyst's closed doors are never tested (medium-high)

C 3.1 closes "one spell in two slots, and four copies of one trinket"; S 6.3 states both rules. But S 11's one-test-per-rule list names neither, and its random generator draws "one to four **distinct** spells ... zero to four **distinct** trinkets", so neither door is ever opened in a test. The numbers check expected duplicates ("36 (54 if duplicate trinkets stay legal)", "duplicate T3 (24)"). **Fix:** a unit test each, and draw slots' spells and the worn trinkets with replacement, so the oracle and the ceilings see count-once and first-slot-only.

The same list also lacks tests for rules the slice's loops rest on (C 5.5, "Loops"): **periodic inheritance** (a status a pulse applies is periodic, so T2 ignores G5-on-S4's chill), **what counts against budgets** (pulses and minion attacks spend no root or tick budget, C 2.9), the **queue drained once a tick** (an action enqueued during the drain waits a tick), and **`fresh`** (a refresh is not fresh). Add one each.

## B. Guards and budgets that can be bypassed

### B1. Pulses pass every guard (high: the loop the guards miss)

C 2.9: "What counts against budgets: triggered actions only. A pulse of a zone or status, and a minion's attack, are not triggered actions; they count against the per-target cap (2.4 step 2) alone." S 6.5 checks depth and budgets only at enqueue, and S 6.7 runs a pulse "at depth + 1" with no check. A pulse's `do` (and a zone's `each_pulse`) is a list of piece calls with no restriction in S 7, so data can write:

- a status whose pulse bursts and applies the same status to everything near: each new bearer pulses in turn, one hop deeper each time, and nothing drops a pulse or an application at any depth, so it spreads through every loaded creature;
- a zone whose `each_pulse` holds a `zone` or `summon` delivery, or a `cast`: zones that make zones, growing every pulse, none of it budgeted.

The per-target cap does not slow a spread, and the slice has none of this (burning's pulse is a damage piece; G5 on S4 applies a status with no pulse), so the random test never sees it. **Fix, both parts:** (1) depth binds everything that carries a record: a status application, a zone, a summon or a free cast deeper than `max_depth` is refused and counted, whatever made it; (2) at load, refuse `cast`, `zone` and `summon` (and any delivery that leaves something behind) inside a status's `pulse.do` and a zone's `each_pulse`, or count each such piece as a triggered action. Add a negative control: a contagious status among twenty stand-ins must stop spreading at the depth cap.

### B2. Charges made from nothing by a maximum that moves (high)

C 2.3 [RW]: "When the maximum changes, a spell's current charges move by the same amount, floored at 0 and capped at the new maximum"; S 6.1 the same. The floor at 0 forgets what was lost, so the move is not symmetrical. T3 (global max charges +2) on S5 (3 charges, the heavy profile, no time recharge): at 0 charges take T3 off (max 3, 0 − 2 floored to 0), put it back on (max 5, 0 + 2 = 2): two charges, every swap, from a Curios slot in a second. A caster status with a `max_charges` bonus does the same each time it ends and starts again (and a trigger that applies one is then a charge avenue that ignores the profile's `triggers: false`). The author's words, "a player with no charges just doesn't get to use spells til they get more charges" (C 3.11), fall to a trinket swap. **Fix (the author's call, since it changes an [RW] rule):** keep **charges spent** per spell, not the count: current = clamp(max − spent, 0, max); a raised maximum adds as before; a lowered one keeps the debt, so taking T3 off and on nets nothing; a recharge pays the debt first; `respawn: all` sets spent to 0. Decide it now: C 4's saved caster form ("charges per spell (count, next recharge time)") is M2b's first saved form and would change with it. Add a test: swap T3 off and on ten times at 0 charges, still 0.

### B3. The time recharge at full charges is undefined (medium-high)

S 6.4: "while `now ≥ nextRecharge` and below max, add `amount`". Nothing says what `nextRecharge` is while the count is at its maximum. Left as it was, it falls behind the clock; the first spend at full is then refilled on the next tick (`now ≥ nextRecharge` already holds), so a workhorse spell kept at full casts for free. **Fix:** at the maximum `nextRecharge` is cleared; the first spend below the maximum sets it to `now + every` (with `in_combat: false`, from the end of combat); `amount` adds up to the maximum and no further. One test: spend at full after 1,000 idle ticks; the charge comes back `every` ticks later, not at once.

### B4. One queue for everyone (medium-high)

C 2.9: "at most 64 queued **per player**", and the per-tick budget is "per player". S 6.5 checks "the bearer's per-tick count" and "the queue over `queue_cap` (64)": one queue, one cap. On a server one player's chain then fills the cap and another's actions drop (and S 11's "drops by any budget 0" holds only because the test has one caster). **Fix:** count the queue cap per player: the root's caster for an action under a paid root, the bearer for a reactive root; keep the per-tick budget per bearer as S has it (it also bounds a mob bearer), and say in S 6.5 that "per player" in C 2.9 is read so. Check the budgets in a fixed order and count an action only once it is admitted.

### B5. A root's budget resets while its carriers live (medium)

C 2.9: "per root: at most `root_budget` triggered actions ... **however long it lasts**; a root's count is kept until 30 s after its last action". S 6.5: kept until `root_expiry` (600) after the root's last action. A permanent or long status, a long zone or a 400-tick minion keeps the root's record but runs no action while it only pulses or attacks; 600 quiet ticks later the count is dropped, and the next action under that root starts a fresh 48. **Fix:** keep a root's count while anything holds its record (a status stack, a zone, a bolt, a summon, a queued action), and let `root_expiry` run from when the last such carrier is gone.

### B6. A hurt the game causes resets depth to 0 (medium)

C 2.9 and S 6.5: "`cantrip:hurt` from a source that is not Cantrip's starts a fresh root at depth 0, marked `reactive`". That assumes a non-Cantrip hurt is outside the chain, but a Cantrip hit can cause one: Thorns on a struck player (if it answers a hit with no direct entity; not read), another mod's retaliation, a KubeJS outcome run by `cantrip:outcome`. (Apothic Attributes' extra fire, cold and current-health hits do not follow a Cantrip hit: they need a living direct entity, the damage-path note, line 111, and Cantrip's hits have none.) Each such hurt starts a new root at depth 0, so two hurt-triggered boons whose bounce passes through the game never deepen; only trigger cooldowns and the per-tick budget hold them, at up to 24 actions a tick for as long as both live. The sketch's negative control (two players' boons answering each other) bounces through Cantrip's own hits only, so it passes while this stays open. **Fix:** a non-Cantrip hurt whose causing entity was hit by the bearer's chain within a short window (say 20 ticks, a setting) carries that chain's record one deeper instead of starting a root; M2b supplies the pairing (it already must find the hit in flight for C 2.9's "a hurt from a Cantrip hit carries that hit's record"). Say it in S 6.5 now, since the rule is the engine's.

### B7. The piece chooses its own cadence key (medium)

S 4: `PieceRun.hit(UUID target, ResourceLocation element, int amount, String pieceKey)`. A piece (built in, or another mod's) that passes a fresh string each time defeats C 2.4 step 2 entirely. **Fix:** the engine makes the key from the running piece's place in the tree and the instance index a delivery assigns (a `PieceRun.instance(int)` for a delivery that splits, such as a bolt's N projectiles); `hit` takes no key.

### B8. A redirect skips the target's own guards (low-medium)

C 2.4 step 3 sends a hit to another entity and stops loops by a visited list; S 6.2 step 3 the same. Neither says whether the redirected hit goes through steps 1 and 2 again for its new target. If it does not, a redirect lands on a spared entity (the caster, a creative player) and gathers any number of hits onto one target past `hits_per_target_tick`. **Fix:** a redirected hit restarts at step 1 with its new target, keeping its visited list; no redirect is in the slice, so one unit test.

## C. Can it be built as written on Heddle 0.10.0 and under the build's rules?

Mostly yes. What was confirmed, then what needs changing.

**Confirmed buildable:**

- **Heddle's rule api** is as S 1 says: `RuleReader.condition/quantity/outcome(JsonElement)` return `DataResult`; `Quantity.value(RuleContext)`, `Condition.test(RuleContext)` giving a `Verdict`, `Outcome.apply(RuleContext, Outputs)`; `RuleContext.of(Level)` with named subjects; `DataFormat.builder(id, current)` and `check(json, file)`; `RegisterHeddleEvent` registers rule types (and is posted once, during common setup). Nothing in S needs Heddle 0.11.0.
- **The test precedent:** Knack's `TestEnv` reads rules through Heddle's internal `Reader` over `Builtins` and an allocated empty `Level`; test code is not in the jar, so rule 2 (checked on jars) is not touched.
- **The damage type tag IDs** S 7 names: `neoforge:is_magic`, `neoforge:is_physical` (and `neoforge:no_flinch`) are in NeoForge 21.1.265's universal jar as `data/neoforge/tags/damage_type/*.json`; `apothic_attributes:cannot_critically_strike` is read in the damage-path note (line 104). `reference/dumps/` holds no damage type tags at all (only block, item and fluid tags), so the ID guard has nothing to check them against: they go to `extra-ids.txt` with these sources.
- **The config path:** `config/cantrip-server.toml` is right for a SERVER config on NeoForge 21.1 (Heddle's `ServerConfig` comment: read from the instance's `config` folder, a world's `serverconfig` copy overriding it, corrected in Heddle 0.7.1). Heddle's pattern (volatile fields holding the defaults until the file loads, refreshed on load and reload; a plain test of the spec's validators with `null`) is the one to copy.
- **The test switch:** `-Dcantrip.test=true` follows Heddle's `heddle.test` and Knack's `knack.test` (Knack ships its test behaviours in main under `dev.acemagex.knack.test` and registers them only under the property); the built `Cantrip.java` already reads `Boolean.getBoolean("cantrip.test")`.
- **The api's names:** everything S 4 lists is Heddle api, Minecraft, NeoForge, Gson, DFU or the JDK, so rule 1's check passes; nothing in S names a client class (rule 4) or `faetouched` (rule 3: the slice is `cantrip_test`, plus `cantrip` for A3's override).

### C1. The built-in pack needs a `pack.mcmeta`, or the server crashes (medium, verified)

`AddPackFindersEvent.addPackFinders(ResourceLocation, PackType, Component, PackSource, boolean alwaysActive, Pack.Position)` (NeoForge 21.1.265, javap) finds the folder through the mod file's `findResource(path)` and calls vanilla's `Pack.readMetaAndCreate`, which returns **null** when the folder has no `pack.mcmeta` (vanilla 1.21.1, javap); NeoForge's repository source then hands that null to the pack repository with no check. **Fix:** S 8 names `src/main/resources/cantrip_slice/pack.mcmeta` (`pack_format` 48 for 1.21.1's data, a description), and `SlicePack` listens only when `getPackType() == SERVER_DATA` and the property is set.

### C2. The bare server does not pass the property (medium, verified)

C 7's M2a row ends "a bare server loads Cantrip and the slice's data". `tools/suite.js server --bare` (`runServer`) passes `--bare`, `--extra-mod` and `--java` to `headless-test.js` and no `--jvm-prop`, though `headless-test.js` accepts `--jvm-prop <name=value>`. So the slice is never loaded by `server --bare` as it stands, and the run checks only the "Cantrip 0.1.0 loaded" line and a clean report, not that the slice loaded. **Fix:** either a field on Cantrip's `SUITE_MODS` entry (for example `bareJvmProps: ['cantrip.test=true']`, passed in that mod's own bare round) or one documented `headless-test.js run --bare --jvm-prop cantrip.test=true ...` command in M2a's steps; and in both cases Cantrip logs one line at load (the counts of each kind loaded and refused), which the run requires to show the slice's counts and 0 refused. This touches `tools/suite.js` beyond "Adding a mod"'s two lines, so say so in S 1.

### C3. Plain tests and the game's registries (medium)

The README's pitfall (B-095, B-098): one call that reaches `BuiltInRegistries` poisons every later test in the run. What in S could reach it, and how to keep it out:

- **Gem and trinket items, creature kinds' entity types and tags, statuses' mob effects:** keep them as `ResourceLocation`s and `TagKey`s in `Definitions`; never `BuiltInRegistries.ITEM.get(...)`, `EntityType` or `MobEffects` (whose static fields register holders). Check existence through an injected predicate, as Knack's `ReadEnv` takes `id -> namespace is minecraft` for sounds; in the game, against the registries the reload listener is handed (`HeddleApi.rules(HolderLookup.Provider)` and the provider itself).
- **The `Loadout` holds gem and trinket IDs, never `ItemStack`s.** `ItemStack`'s static codecs reach the item registry. A gem's grade read "through a Heddle quantity with the gem as subject" (C 2.6) then needs a context the host makes (`Amount.value(host, Supplier<RuleContext>)` as built is the right shape; the `Loadout` supplies one supplier per source).
- **Element `damage_type` IDs:** a `ResourceKey<DamageType>` is safe (`Registries` holds only keys); a `DamageSource` or a `Holder` is not, and is M2b's.
- **The allocated level:** `RuleContext.toString()` reads `level.dimension()` and `RuleContext.random()` falls back to `level.getRandom()`, both null on an allocated level. Never log a context in engine code, and give every test context a seed (`Builder.seed`), so a random rule cannot reach the level.
- **The loader:** keep its core a pure function from (kind, file ID, JSON) to `Definitions` and a `ReadLog`, called by the reload listener and by the tests alike; the tests never build a `ResourceManager`.

### C4. The api: one hole, and two shapes to fix before anyone implements them (medium)

- **`<T> T arena(Class<T> kind)` on `PieceRun`** passes rule 1's check (no internal class is named) but makes the internal `Arena` part of the api's promise: another mod's delivery piece cannot be written without naming `dev.acemagex.cantrip.engine.Arena`, which rule 1 says is not public and rule 2 forbids a suite mod to name. **Fix:** drop it; in 0.1.x pieces registered from outside are `EFFECT` only (`RegisterCantripEvent.piece` refuses a `DELIVERY` from another namespace), and the built-in deliveries, which are internal, reach the engine directly. When an outside delivery is wanted, add an api interface for reach then (additive).
- **`EffectPiece` is implemented by other mods**, so it may only gain default methods once published. Its `DataResult<Object> read(...)` and `void run(Object settings, PieceRun run)` would have to break to become typed. **Fix now:** `EffectPiece<S>` with `DataResult<S> read(JsonObject, PieceReadEnv)` and `void run(S settings, PieceRun run)`.
- **`RegisterCantripEvent`:** follow `RegisterHeddleEvent`: a public constructor taking a nested api `Registrar` interface Cantrip implements internally, so the event names no internal class; say when it is posted (once, during common setup, to each mod with its container active, before any data loads) and that registrations are fixed after it.
- **Say who implements what,** as Heddle's `RuleReader` does: `PieceRun` and `PieceReadEnv` "implemented by Cantrip only; may gain methods in any release"; `PieceKind`, `AimRule` and `ChargeSelector` "may gain values: a switch needs a default branch".

### C5. One clock and the charge books in a per-level `Battle` (medium-high; also Q3)

S 5: `new Battle(..., Clock clock, ...)`, "one per server level in the game", owning "each caster's charge book". But C 2.7 keeps charges, cooldowns, recovery and `combat_until` on the **player's** Heddle clock, "which stands still while the player is logged out", and C 2.9 a trigger's cooldown "on the bearer's clock", while statuses run on game time (C 2.10). One `Clock` cannot be all of these. And a charge book inside a per-level `Battle` is left behind when its player changes dimension. **Fix:** a `Clocks` source (`Clock of(UUID)`: the player's Heddle clock for a player, game time otherwise; tests: a map of counters) and a `CasterStore` (`ChargeBook of(UUID)`; M2b over the caster's `PlayerData`, which travels with the player; tests: a map) injected into one `Battle` per server (Q3).

### C6. The config record and when it is read (low-medium)

- S 3 puts `CantripSettings` in the root package as "the server config" and S 5's engine takes "a plain `CantripSettings` record". Make them two types: the spec (`ModConfigSpec`, root package) and a plain `engine.Settings` record, so the engine names nothing above it (S 3's own table says the engine names "data, api") and the tests build the record directly.
- A datapack's reload listener runs when a world loads, which may be before the server config file is read (Heddle's fields hold the defaults until then). So the loader must not read any setting; the `Battle` reads the record at each use (refreshed on `ModConfigEvent.Loading` and `Reloading`, as Heddle does), so a changed `max_depth` takes effect without a restart.

### C7. The load order cannot resolve a status that names a spell (medium)

S 7: "elements and tags first ...; then statuses and recharge profiles; then spells". A status's `pulse.do` and a boon's triggers are piece calls, and `cantrip:cast` names a spell (`PieceReadEnv.isSpell`), while spells name statuses: a cycle that no order resolves. **Fix:** two passes. First list every file's ID by kind (and parse each file's JSON); then read every body with all IDs known; then refuse to a fixed point (a refused file refuses every file that names it, round after round, and each says why). This also gives every refusal its cause in one place for the tests.

## D. Determinism

The random-loadout test is seeded, so any order the engine does not fix shows up as a flaky test, and in the game as a different result after a `/reload` or a restart. S fixes one order (equal-priority kinds, S 6.6) and leaves these open:

### D1. Orders, duplicates and randomness (medium)

- **Orders to fix:** the bearers `as` gathers (by distance, then UUID; `Arena.near` returns that order); the boons of one bearer (C 2.4 step 5's order, which S 6.2 already uses for `hit_pre`, for every event); statuses on a combatant (by status ID, stacks by application time; never a `HashMap` of `UUID`s or `ResourceLocation`s); triggers within a boon (file order); the order `Statuses.tick` visits combatants (pulses decide which hits meet the per-target cap and who dies first); assist events after a kill (by first touch, then UUID); `Definitions` maps (sorted by ID). Whichever order is chosen decides which actions a cap drops, so it is part of the rules: write it in S 6.5.
- **Two files for one key:** two designs for one (spell, gem) pair under different file IDs, two creature files for one entity type, one item matching two gem kinds, one stack matching two trinket files. Which one counts would follow the order resources happen to load in. **Fix:** a second file for one key is refused, naming both (the lower file ID kept), except trinkets, where a stack counts every trinket file it matches, each once.
- **Randomness:** `AimRule.RANDOM` (C 3.5's `random`), a bolt's spread in the pens, and any Heddle rule that draws: one `RandomSource` given to the `Battle` (seeded in tests), and every rule context the engine asks the host for carries it (`Builder.random`).

### D2. The arithmetic of 2.3 in doubles (medium)

S 6.1 gives the resolver as `base × (100 + Σ percent) / 100 + Σ flat`, "rounded up"; S 6.2 step 4 asks for exact integers. The built `StatResolver` computes in doubles and guards the ceiling ("a value within 1e-9 of a whole number counts as that number", the example 6 × 1.15 = 6.8999999999999995), and on a non-finite value returns the floor; the built `Amount.Rule` turns a non-finite quantity into 0.

- The guard works for the slice, but the oracle must use the same rule, or the two disagree exactly on the knife edges C 5.5 warns of. Simpler and safer: exact arithmetic where the inputs allow it. With whole bases, whole percents and whole flats, ⌈base × (100 + P) / 100 + F⌉ = ceilDiv(base × (100 + P), 100) + F in `long`; `speed` and any non-whole input go through `BigDecimal`. Say in S 6.1 that a quantity's percent or flat is rounded to 0.01 when read, so a Heddle quantity cannot bring binary noise in.
- Masking a non-finite value defeats S 11's "fails on ... a number that is not finite": the test never sees one. Count it in `Instruments` (and log it once) instead of hiding it, and let the test fail on the count.

### D3. The resolved-spell cache's key (medium)

S 6.3: "A `Loadout` carries a version, and `ResolvedSpell`s are cached against it." But stage 6 is the caster's statuses, which live in `Battle.statuses()` (S 5), not in the `Loadout`, and a `/reload` replaces `Definitions`. Keyed on the loadout's version alone, a caster status's start or end (the +50% test status, which exists to catch hidden multiplication) leaves a stale result, and a `/reload` keeps old numbers. **Fix:** the key is (loadout version, the caster's status-set version, the definitions' generation). Also say whether a stacking status's boon counts once or once a stack (C 2.10 is silent; the oracle needs the answer): recommended once, whatever the stacks, so a stack count changes `per_stack` pulses and nothing else.

## E. Smaller gaps: contract rules dropped, changed or left open

Each one or two lines; the fix is in the line.

1. **G5 on S4 ("each pulse applies chill", C 5.2) has no encoding.** A design's `settings` change keys (S 4 `openToGems`), not child lists. Written as a trigger on `hit`, it never chills E2 or E3 (Poison-immune, so `resisted`, not `hit`), and it spends a budgeted action per target per pulse (on six targets Poison hurts, 8 pulses × 6 = 48, the whole root budget; none such is in the slice's pens, so the test would not show it); written as a child appended to `each_pulse`, neither. Add `add_children: { "<list>": [...] }` to the design format for lists the piece declares open, and say G5 on S4 uses it.
2. **G6 on S3 ("chill lasts +60") has no encoding** that gives 160: S3 has no `duration` stat, so a design flat of 60 on `duration` becomes its base (C 2.6) and chill lasts 60. Give the `status` piece an open setting (`extra_duration`) and use it.
3. **T4 ("on `cantrip:hurt` by a living entity", C 5.3) cannot be written with `match`** (S 7 lists `spell`, `tag`, `element`, `status`, `fresh`, `by_bearer`); a `when` on the causing entity needs a level. Add `source_living` to `match`, set by M2b from the damage source, so T4 stays a plain test.
4. **A design's flat on a stat the spell lacks:** C 2.6 "the flat amount becomes its base", so every collected percent then applies to it; S 6.1 adds "(with no percent applied to it)". Keep C's reading (or take the change to the author), and say that bonuses from any other source on a stat the spell lacks are ignored (C 2.3: "A stat a spell does not define does not exist on it").
5. **Which scope each source may use (C 2.5's table)** is not enforced: refuse at load a frame bonus that is not global or on a `school` tag, an inscription's that is not global or on a `theme` tag (or an element, which "may double as a theme", C 2.2), and anything but spell scope in a design.
6. **`knockback` floors at 0** (S 6.1 "the rest at 0"; the built `StatDef` agrees), which removes C 2.12's "a negative strength to pull". C contradicts itself (2.3's floors against 2.12 point 4): give `knockback` no floor, or make the pull a `from` value. M2b's, but the stat table is M2a's.
7. **The floor status** of C 2.4 step 6 ("cannot drop below N") has no field in any format (S 7's status and boon). Add it as a control (`{ "floor": N }`).
8. **`Combatant.spared(UUID caster)`** cannot express C 2.4 step 1's "unless the piece says so" (the built interface the same). Add a `hitsCaster` flag to the hit.
9. **An amount of 0 after `hit_pre`** (step 5 floors at 0): say it stops there, with no ward spent and no hurt of 0 handed to the game.
10. **`hit_pre`'s inline triggers:** refuse at load any piece but `modify_hit` and its cancel in a `hit_pre` trigger; say they still honour `include_free`, `include_periodic`, `match`, `when` and `cooldown`; and leave the slot C names after them ("then scripts") as an internal listener list for M2b's KubeJS plugin.
11. **A pulse over stacks from several appliers** (`per_stack`, one hit of N): say whose record the hit carries (recommended: the oldest live stack's, whose application started the pulse timer), which also decides kill credit and depth.
12. **`fresh` and refresh:** say `fresh` means the status was absent before (so a second stack in `stack` mode, an `extend` or a `replace` is not fresh), and that a `refresh` keeps the longer time and takes the newer record only when it sets the time. T2 depends on the first.
13. **A player has no kinds** (C 2.11): say `Combatant.kinds()` is empty for a player whatever its entity type's tags hold.
14. **Elements and creature kinds are also tags** (C 2.2, 2.11) but are separate files in S 7: check at load that every element and every creature kind has a tag of the matching kind under the same ID (or let the element and kind files make the tag).
15. **A key that is both a stat and a setting** (`speed` in C 2.3's bolt example and in its stat list; `radius` in G3 on S5's burst, which has no spell stat): a setting written in the piece call is used as written, else the stat; say so in S 6.1.
16. **`PieceRun.stat` returns 0 for a stat the spell lacks**, where C says the stat does not exist: return `OptionalDouble`.
17. **`cantrip:restore_charges`** is a Heddle outcome Cantrip registers (C 2.7); S 1 moves it to M2b. Fine, but say it in S as a change from C, and test the `items` and `triggers` avenues through `ChargeBook.restore` in M2a.
18. **The resistance a creature file gives as a quantity** must be "a whole percentage" (C 2.4 step 4): say how it is rounded (recommended toward zero, so a quantity never gives more than it says).
19. **`SPLIT` (S 9, 8.3's other answer)** "rounded up per hit" deals more than the spell's damage (7 into two is 4 + 4); share the remainder instead (4 + 3).
20. **A design's triggers see only events of their own spell unless `any_spell`** (S 6.5) is not in C: a sensible default, but mark it as the sketch's proposal for C 2.6.
21. **`moved`'s position** (G6: "where the caster left"): say an action's point for `moved` is `from`.
22. **`summon_lost` twice:** the engine fires it when a Cantrip hit kills a summon; M2b's death hook must not fire it again for a death inside `receive` (the `Battle` exposes the hit in flight, which C 2.9's "a hurt from a Cantrip hit carries that hit's record" needs anyway).

## F. The sketch's four open questions (S 13)

### Q1. Is `PieceRun` enough for M2b's pieces without a breaking change?

**Recommendation: yes for `PieceRun`, on one condition; fix `EffectPiece` now.** A method added to an interface only Cantrip implements breaks no caller, so `PieceRun` can grow, provided S declares it "implemented by Cantrip only; may gain methods" (otherwise another mod's test double implementing it would break). What M2b's built-in pieces will want that it lacks, all additive: the level (C 3.5's context names "the level"); the caster's eye and look for `line`, `bolt` and `blink`; an impact point and knockback (strength and `from`) on `hit`; the `hitsCaster` flag (E8); stat presence (E16); the record's tags (A5); an instance index for split deliveries (B7); an `OptionalInt` for "all" in `restoreCharges` rather than a sentinel `int`. The parts that would break later if left: `arena(Class<T>)` (drop it, C4) and `EffectPiece`'s `Object` settings (make it `EffectPiece<S>` now, C4), because other mods implement `EffectPiece`.

### Q2. Should `match` replace or sit beside Heddle's `when`?

**Recommendation: beside, as sketched, with `match` evaluated first and `when` optional.** Heddle 0.10.0's `RuleContext` has no field for an event's own data (its fields are Heddle's to add), so without `match` every slice trigger would need condition types of Cantrip's reading a side channel, and none could run without a level. `match` is cheap, deterministic and plain-testable; `when` stays for what only the world knows. Three additions: `source_living` (E3, for T4); the context for `when` comes from the host (`RuleHost.eventContext`, A5); and a `when` naming a type nobody registered reads as a stand-in that answers no (`RuleReader`'s documented behaviour), so log a trigger whose `when` uses an unregistered type at load, or a typo silently disables it.

### Q3. Is a `Battle` per level right for M2b?

**Recommendation: no; one `Battle` per server.** Game time is shared by every level (derived levels read the overworld's; from memory, not re-read, see H), so statuses need nothing per level. What is per player, and follows the player across a portal, would split across per-level `Battle`s: charge books and the player's clock (C5), the per-tick budget and the queue cap (B4), roots and their budgets (a chain whose minion or status sits in another level would count twice). A blink does not cross dimensions, but entities do. Keep the `Arena` the only per-level part: `Combatant` carries its level, a `DeliveryRequest` names its level, and `Arena.get(UUID)` looks across levels. `tick()` then runs once, at the end of the server tick.

### Q4. One copy of the slice for the plain tests (classpath) and the game (pack finder)?

**Recommendation: sound, with five conditions.**

1. `cantrip_slice/pack.mcmeta` (`pack_format` 48), or the server crashes on a null pack (C1, verified).
2. The tests find the folder by a path the build gives them (`test { systemProperty 'cantrip.slice', file('src/main/resources/cantrip_slice').absolutePath }` in Cantrip's `build.gradle`) and walk it as files, rather than listing a classpath directory (which works only while `build/resources/main` is a folder, and differs between Gradle, an IDE and a jar). The mutants' copy keeps the same relative path, and no mutant rewrites these files (the README's B-141 warning: Cantrip's mutant rows should add new resource files, as Knack's do).
3. The test loader applies pack order: the mod's `data/` first, the slice on top, a later file of the same ID replacing the earlier, exactly as the game's `Pack.Position.TOP` does; A3's Poison override needs it.
4. The bare run passes `-Dcantrip.test=true` and checks Cantrip's load line for the slice's counts and 0 refused (C2).
5. Accept that the slice ships in every release jar, inert without the property (Knack's test behaviours are the precedent); or, if the author wants release jars clean, exclude `cantrip_slice/**` from the release build's jar task once M2b's pack data replaces it.

Also point `schemas/kinds.json` (or the schema tool's fixtures) at the slice's files, so `node tools/suite-schemas.js` checks the same JSON the loader reads; every kind is `packLater` until the pack writes Cantrip data in M2b.

## G. What the contract itself should take back

Four findings are the contract's as much as the sketch's; C should change with S, or the next reader re-derives the fault:

- **C 7's M2a row** applies the 5.5 ceilings to runs with the +50% test status (A2).
- **C 2.3** moves charges with the maximum and floors at 0 (B2): the author's call on spent-based charges.
- **C 2.9** exempts pulses from every budget and depth (B1), lets a non-Cantrip hurt always start a root (B6), and keeps a root's count only 30 s past its last action (B5).
- **C 2.3 and 2.12** disagree on `knockback`'s floor (E6).

## H. Risks and unknowns

- **Not read for this note:** whether vanilla 1.21.1's Thorns (an enchantment's post-attack effect) answers a hit with no direct entity (B6 names it only as an example; the KubeJS outcome case stands without it); when exactly NeoForge 21.1 loads a server config relative to a world's first datapack load (C6 hedges with "may be"); vanilla's shared game time across levels is from memory of `DerivedLevelData`, not re-read (Q3).
- **Read and confirmed:** the pack finder's null path (javap of NeoForge 21.1.265's `AddPackFindersEvent` and vanilla's `Pack.readMetaAndCreate`); data pack format 48 (vanilla 1.21.1's `version.json`); the damage type tags in NeoForge's jar; `suite.js server --bare` passing no JVM property (its `runServer`) while `headless-test.js` accepts `--jvm-prop`; Heddle's server config path and pattern.
- **The numbers in A2** are worked by hand from C 2.3 and 2.4 with the numbers check's X1 (global damage +50%); the test-only status the build uses may differ (S 11 says "+50% damage"), which changes the figures but not the conclusion: S2 on E2 alone crosses 20 under any global +50%.
- **B2's fix changes an [RW] rule** and the saved caster form; it is the author's to accept. Without it, the heavy profile's "no time recharge" is only as strong as the slowest trinket swap.
- **The built code already follows some readings this note questions** (no tags on `CastRecord`, `spared(UUID)` without the piece's flag, `knockback` floored at 0, non-finite stats hidden): cheap to change now, dearer once the tests are written around them.

## I. What to verify in game (for M2a, on a bare server)

M2a draws nothing, so the game checks are the bare server's:

1. `node tools/headless-test.js run --bare --jvm-prop cantrip.test=true ...` with Heddle and Cantrip only: the log shows Cantrip's load line with the slice's counts (6 spells, 6 gems, 16 designs, 4 trinkets, 2 statuses, 2 profiles, 3 kinds, the 8 elements, the tags) and 0 refused; `/datapack list` shows the slice pack as built-in and enabled, on top; `cantrip:poison`'s default reads 100 (a debug line or a command).
2. The same without the property: no `cantrip_test` data loaded, the slice pack absent, the 8 shipped elements and their tags present.
3. `config/cantrip-server.toml` is written on first start with every default of S 10, and a hand-edited bad value (a word for `max_depth`) is corrected, not a crash.
4. The damage type tags merged (vanilla has no command that lists a tag, so a Cantrip debug line or a KubeJS check at load) for `minecraft:bypasses_cooldown`, `minecraft:no_knockback`, `minecraft:bypasses_armor`, `neoforge:is_magic`, `neoforge:is_physical` holding Cantrip's types, and `apothic_attributes:cannot_critically_strike` loading harmlessly on the bare server where Apothic Attributes is absent.
5. `/reload` twice: the same counts, the same refusals, in the same order (D1).

Hits, hurt windows, knockback and death messages wait for M2b's rows.

## J. Issues met during this check

- A `cd` into the task folder was blocked by the command check `cd-task-folder` (my mistake; the brief said to use absolute paths). Nothing was run there; every later command used absolute paths. Already covered by that check, so nothing new to log.
- The builder was writing `suite/cantrip/` while this check ran (an early listing showed only `docs/`, a later one the engine classes). Findings cite the sketch; the code is mentioned only where it already follows a questioned reading.
- `reference/dumps/` holds no damage type tags, so those IDs were confirmed in NeoForge's jar and the damage-path note instead (C, "Confirmed buildable").
- Writing a small correction script with a Bash `cat` heredoc was blocked by the command check `heredoc-script`; the script (no backslashes in it) was written with `tools/out-file.js` into the scratchpad instead and run from there. Already covered by that check; nothing new to log.
