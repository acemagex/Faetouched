#!/usr/bin/env node
// Trellis's rule mutants (B-163; suite/trellis/docs/api-sketch-0.1.md, section 10): proves that the plain tests catch each
// rule of the garden that could break silently: the edge, charges and spares, magic, the harvest's group, wilting,
// pollination, defences and the win, reachability, the tiers' mechanics, the weeds' tile cap, the architecture rule, the
// checkpoint, the readers' refusals. The runner is tools/stint-mutants.js' (each mutant a copy of suite/ of its own, one
// replacement that must occur exactly once, a run of Trellis's tests alone without the scripted sessions, which must fail
// in the test class the mutant names; the clean copy runs first and must pass).
//
//   node tools/trellis-mutants.js [--only <name prefix>] [--java <JDK folder>]
//
// About 30 s a mutant on this machine (Gradle without its daemon).

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { mainFolder } = require('./game-guard.js');
const { SUITE_MODS } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const R = 'trellis/src/main/java/dev/acemagex/trellis/core/rules/';
const D = 'trellis/src/main/java/dev/acemagex/trellis/core/data/';
const S = R + 'GardenSession.java';
const W = 'trellis/src/main/java/dev/acemagex/trellis/wiring/';
const C = 'trellis/src/main/java/dev/acemagex/trellis/';
const A = 'trellis/src/main/resources/assets/trellis/';

const MUTANTS = [
  { name: 'the mattock tills the edge', file: S,
    from: 'if (c.edge) return GardenAct.Outcome.no("trellis.refuse.edge");\n                if (!(c.top instanceof Top.None) || c.plant != null || c.tilled)',
    to: 'if (!(c.top instanceof Top.None) || c.plant != null || c.tilled)', expect: 'ActsTest' },
  { name: 'a spare refills like a charge', file: S,
    from: '            c.spares--;\n            return true;', to: '            c.spares--;\n            c.cap++;\n            c.due.add(tick + secs(settings.refill()));\n            return true;', expect: 'ActsTest' },
  { name: 'watering speeds a magical plant', file: S,
    from: '} else if (!pl.magical && pl.poll == null', to: '} else if (pl.poll == null', expect: 'ActsTest' },
  { name: 'a harvest takes plants that are not ready', file: S,
    from: '!cells[n].plant.species.equals(species) || !harvestable(n)) continue;', to: '!cells[n].plant.species.equals(species)) continue;', expect: 'ActsTest' },
  { name: 'a dry plant wilts a second late', file: S,
    from: 'if (pl.dryTicks >= secs(sp(pl.species).wilt())) {', to: 'if (pl.dryTicks >= secs(sp(pl.species).wilt()) + 20) {', expect: 'TickTest' },
  { name: 'a pollination runs on while a parent is dry', file: S,
    from: 'if (!a.dry && !b.dry) p.left--;', to: 'p.left--;', expect: 'TickTest' },
  { name: 'a brought crossbreed starts a defence', file: S,
    from: 'pl.defended = bred;', to: 'pl.defended = bred || data.pairs().isCrossbreed(species);', expect: 'TickTest' },
  { name: 'any defended plant grown wins', file: S,
    from: 'if (pl.round >= tierDef.rounds() && !over) {', to: 'if (!over) {', expect: 'TickTest' },
  { name: 'an unreachable round is let begin', file: R + 'BeginCheck.java',
    from: 'if (bestRound(species, data) < def.rounds()) return Result.no("trellis.refuse.begin.unreachable");', to: '', expect: 'BeginTest' },
  { name: 'a tier gets the next tier\'s mechanics', file: R + 'GardenData.java',
    from: 'tiers.headMap(tier + 1)', to: 'tiers.headMap(tier + 2)', expect: 'GeneratorTest' },
  { name: 'weed arrivals count every tile', file: S,
    from: 'Math.min(cells.length, settings.weedTilesCap())', to: 'cells.length', expect: 'TickTest' },
  { name: 'a rules class names Stint', file: R + 'Rng.java',
    from: 'public final class Rng {\n', to: 'public final class Rng {\n\n    static final String STINT = "dev.acemagex.stint.api.Stints";\n', expect: 'ArchitectureTest' },
  { name: 'the checkpoint loses the random state', file: S,
    from: 'four, rng.state(), tick, over, bestRound', to: 'four, 1L, tick, over, bestRound', expect: 'CheckpointTest' },
  { name: 'two acts on one tile in a tick both apply', file: S,
    from: '            if (touched.contains(t)) return GardenAct.Outcome.no("trellis.refuse.busy");\n', to: '', expect: 'ActsTest' },
  { name: 'a raise adds two charges', file: R + 'Purchases.java',
    from: '                c.cap++;\n', to: '                c.cap += 2;\n', expect: 'ActsTest' },
  { name: 'pollinating halves no hardiness', file: S,
    from: 'final double hard = sp(pl.species).hardiness() * (pl.poll != null ? 0.5 : 1);', to: 'final double hard = sp(pl.species).hardiness();', expect: 'TickTest' },
  { name: 'spares before tier 5', file: R + 'Purchases.java',
    from: 's.data.mechanicsAt(s.tier).contains(Mechanic.SPARES)', to: 'true', expect: 'ActsTest' },
  { name: 'the end leaves parents pollinating', file: S,
    from: '        for (final Poll p : polls) {\n            for (final Tile t : List.of(p.a, p.b)) {', to: '        for (final Poll p : List.<Poll>of()) {\n            for (final Tile t : List.of(p.a, p.b)) {', expect: 'TickTest' },
  { name: 'a malformed pairs file stops the load', file: D + 'TrellisReaders.java',
    from: '            } catch (final RuntimeException ex) {\n                refused.add("pairs "', to: '            } catch (final Refused ex) {\n                refused.add("pairs "', expect: 'ReadersTest' },
  { name: 'a refused pairs file keeps the pairs before its fault', file: D + 'TrellisReaders.java',
    from: '                    mine.add(new PairTable.Pair(a, b, c));\n', to: '                    pairs.add(new PairTable.Pair(a, b, c));\n', expect: 'ReadersTest' },
  { name: 'the void is named by a damage type 1.21.1 lacks', file: R + 'DamageRule.java',
    from: 'public static final String VOID = "minecraft:out_of_world";', to: 'public static final String VOID = "minecraft:fell_out_of_world";', expect: 'WorldRulesTest' },
  { name: 'a bred plant is not marked magical', file: S,
    from: '        pl.magical = bred;\n', to: '        pl.magical = false;\n', expect: 'ActsTest' },
  { name: 'a board is staked a block above its ground', file: R + 'Staking.java',
    from: '        if (columns[0].groundY() != cornerY) return "trellis.stake.corner";\n', to: '', expect: 'WorldRulesTest' },
  { name: 'a board is staked between corners at two heights', file: R + 'Staking.java',
    from: '        if (cornerY != otherCornerY) return "trellis.stake.level";\n', to: '', expect: 'WorldRulesTest' },
  { name: 'a slope is staked', file: R + 'Staking.java',
    from: '            if (c.groundY() != cornerY) return "trellis.stake.uneven";\n', to: '', expect: 'WorldRulesTest' },
  { name: 'a stranger\'s fist hits a pest', file: R + 'DamageRule.java',
    from: '&& byPlayer && toolInFistMode && holder)', to: '&& byPlayer && toolInFistMode)', expect: 'WorldRulesTest' },
  { name: 'the round is asked of all species together', file: D + 'TrellisReaders.java',
    from: 'if (hasOwn && BeginCheck.bestRound(four, data) >= t.rounds()) return null;', to: 'if (BeginCheck.bestRound(pool, data) >= t.rounds()) return null;', expect: 'ReadersTest' },
  { name: 'a tier with no pests in its mix stops meals', file: R + 'GardenSession.java',
    from: '        spawnPests(mult);\n        eat();\n', to: '        spawnPests(mult);\n        if (!tierDef.pests().isEmpty()) eat();\n', expect: 'TickTest' },
  { name: 'a burrower stays up after its meal', file: R + 'GardenSession.java',
    from: 'return p.eating(null, 0).under(pt != null && pt.movement() == Kinds.Movement.BURROWING);', to: 'return p.eating(null, 0);', expect: 'TickTest' },
  // 0.2.0 (B-211): the wiring to Stint
  { name: 'wiring: a world-side class names Stint', file: 'trellis/src/main/java/dev/acemagex/trellis/core/world/Boards.java',
    from: 'public final class Boards {\n', to: 'public final class Boards {\n\n    static final String STINT = "dev.acemagex.stint.api.Stints";\n', expect: 'ArchitectureTest' },
  { name: 'wiring: a locked crossbreed is let in', file: R + 'BeginCheck.java',
    from: 'data.pairs().isCrossbreed(s) && !unlocked.contains(s)', to: 'false', expect: 'BeginTest' },
  { name: 'wiring: any unlock lets every crossbreed in', file: R + 'BeginCheck.java',
    from: 'data.pairs().isCrossbreed(s) && !unlocked.contains(s)', to: 'data.pairs().isCrossbreed(s) && unlocked.isEmpty()', expect: 'BeginTest' },
  { name: 'wiring: a player speaks for a pest', file: S,
    from: 'case GardenAct.PestReport p -> GardenAct.Outcome.no("trellis.refuse.mode");', to: 'case GardenAct.PestReport p -> GardenAct.Outcome.OK;', expect: 'ActsTest' },
  { name: 'wiring: a garden resumes with a weed type gone', file: S,
    from: 'if (r.kind() == 4 && !data.weeds().containsKey(r.type()))', to: 'if (false)', expect: 'CheckpointTest' },
  { name: 'wiring: a garden resumes with a pest type gone', file: S,
    from: 'if (!data.pests().containsKey(r.type()))', to: 'if (false)', expect: 'CheckpointTest' },
  { name: 'wiring: a garden resumes with a seed in hand gone', file: S,
    from: 'for (final GardenState.SeedRec r : st.economy().hand()) species.add(r.species());\n', to: '', expect: 'CheckpointTest' },
  { name: 'wiring: a garden resumes with a child to come gone', file: S,
    from: 'for (final GardenState.PollRec r : st.polls()) species.add(r.child());\n', to: '', expect: 'CheckpointTest' },
  { name: 'wiring: a running garden is saved as it was read', file: W + 'GardenRun.java',
    from: 'return session == null ? saved : Optional.of(session.checkpoint());', to: 'return saved.isPresent() || session == null ? saved : Optional.of(session.checkpoint());', expect: 'WiringTest' },
  { name: 'wiring: a session is made anew on each call', file: W + 'GardenRun.java',
    from: '        if (session == null) {\n            session = GardenSession.resume(', to: '        if (saved.isPresent()) {\n            session = GardenSession.resume(', expect: 'WiringTest' },
  { name: 'wiring: the host keeps a call that is over', file: W + 'StintHost.java',
    from: '            ctx = outer;\n', to: '            ctx = call;\n', expect: 'WiringTest' },
  { name: 'wiring: a purchase loses its mode on the wire', file: W + 'GardenCodecs.java',
    from: 'mode == 0 ? null : pick(Mode.values(), mode - 1)', to: 'null', expect: 'WiringTest' },
  // 0.3.0: what a garden leaves, and what a seed says
  { name: 'leaves: produce that is no item is kept', file: D + 'TrellisReaders.java',
    from: 'leaves ? s : s.withoutProduce()', to: 's', expect: 'ReadersTest' },
  { name: 'leaves: produce is read and forgotten', file: D + 'TrellisReaders.java',
    from: 'o.has("produce") ? itemId(o, "produce") : ""', to: '""', expect: 'ReadersTest' },
  { name: 'leaves: the seed book loses the crossbreed mark on the wire', file: 'trellis/src/main/java/dev/acemagex/trellis/core/world/SeedBook.java',
    from: 'b.writeBoolean(e.crossbreed());', to: 'b.writeBoolean(false);', expect: 'SeedTest' },
  { name: 'leaves: a seed gives one growth step as the whole', file: 'trellis/src/main/java/dev/acemagex/trellis/core/world/SeedLines.java',
    from: 'number(3 * s.growth())', to: 'number(s.growth())', expect: 'SeedTest' },
  { name: 'leaves: a locked crossbreed does not say so', file: 'trellis/src/main/java/dev/acemagex/trellis/core/world/SeedLines.java',
    from: '        if (locked) out.add(', to: '        if (false) out.add(', expect: 'SeedTest' },
  { name: 'leaves: every crossbreed is called locked', file: 'trellis/src/main/java/dev/acemagex/trellis/core/world/SeedLines.java',
    from: ' && !unlocked.get().contains(entry.get().species().id())', to: '', expect: 'SeedTest' },
  { name: 'wiring: a view loses its spares on the wire', file: W + 'GardenCodecs.java',
    from: 'ByteBufCodecs.VAR_INT, GardenView.Charges::spares,', to: 'ByteBufCodecs.VAR_INT, c -> 0,', expect: 'WiringTest' },
  // 0.4.0: tiles that look different
  { name: "looks: a species' own model is never used", file: C + 'client/Looks.java', from: 'if (own != null && has.test(own)) {', to: 'if (false) {', expect: 'LooksTest' },
  { name: "looks: a dry plant's own model is never used", file: C + 'client/Looks.java', from: 'dry ? file("plant", id, model, "_dry") : null', to: 'null', expect: 'LooksTest' },
  { name: 'looks: two species of one shape nearly one colour', file: C + 'client/Looks.java', from: 'place / HEADS.size() * 0.375 + place / (8 * HEADS.size()) / 16.0 + place % HEADS.size() * 0.13', to: 'place * GOLDEN', expect: 'LooksTest' },
  { name: 'looks: a magical plant shows no mark', file: C + 'client/Looks.java', from: 'if (p.magical()) out.add(mark("magical"));', to: '', expect: 'LooksTest' },
  { name: 'looks: a rock of one size has no model', file: A + 'blockstates/rock.json', from: 'trellis:block/rock_3', to: 'trellis:block/rock_4', expect: 'LooksTest' },
  { name: "looks: the weeds' models are lost on the wire", file: C + 'core/world/SeedBook.java', from: 'book -> new TreeMap<>(book.weeds())', to: 'book -> new TreeMap<>()', expect: 'SeedTest' },
  { name: "looks: a file that names no model is not looked for by its ID", file: C + 'client/Looks.java', from: 'model.isEmpty() ? id : model', to: 'model', expect: 'LooksTest' },
  { name: 'looks: weeds are coloured as if they had four shapes', file: C + 'client/Looks.java', from: '0x5F6B2E, alone(place)', to: '0x5F6B2E, head(place)', expect: 'LooksTest' },
  { name: "looks: a model's parent is no file", file: A + 'models/block/soil_edge.json', from: 'minecraft:block/cube_bottom_top', to: 'minecraft:block/cube_botom_top', expect: 'LooksTest' },
  // 0.5.0: the row by the crosshair, and short effects
  { name: "row: spares are counted among the tool's own charges", file: C + 'client/HudRow.java', from: 'c.available() - spares, c.cap()', to: 'c.available(), c.cap()', expect: 'HudRowTest' },
  { name: 'row: the next charge stands still between views', file: C + 'client/HudRow.java', from: 'next - gone', to: 'next', expect: 'HudRowTest' },
  { name: 'row: a bred seed is named as the one planted again', file: C + 'client/HudRow.java', from: 'return !s.bred() && s.species()', to: 'return s.species()', expect: 'HudRowTest' },
  { name: 'row: seeds past the sixth are not counted', file: C + 'client/HudRow.java', from: 'if (more > 0) seeds.add(', to: 'if (false) seeds.add(', expect: 'HudRowTest' },
  { name: 'effects: a plant that dries looks watered', file: C + 'core/world/TileEffect.java', from: 'q.dry() ? WITHERED : WATERED', to: 'q.dry() ? WATERED : WITHERED', expect: 'TileEffectTest' },
  { name: 'row: a kind bred in two rounds is counted by one of them', file: C + 'client/HudRow.java', from: 'a.count() + b.count()', to: 'a.count()', expect: 'HudRowTest' },
  { name: 'row: a wait is told once and never again', file: C + 'core/rules/GardenSession.java', from: 'if (tellWaits && !c.due.isEmpty()) return false;', to: '', expect: 'TickTest' },
  { name: 'effects: a whole board bursts as it is cleared away', file: C + 'core/rules/GardenSession.java', from: 'was != null && !over', to: 'was != null', expect: 'TickTest' },
  { name: 'effects: a harvested field is heard plant by plant', file: C + 'core/world/TileEffect.java', from: 'return heard++ < HEARD_AT_ONCE;', to: 'return true;', expect: 'TileEffectTest' },
  { name: 'effects: a tile that did not change makes a burst', file: C + 'core/world/TileEffect.java', from: 'return Optional.empty();', to: 'return Optional.of(TILLED);', expect: 'TileEffectTest' },
  // the bug hunt of 2026-12-23: what one tick wins, what a file may say, and what shown mana buys
  { name: "hunt: a win is told before the tick's other plants are counted", file: S,
    from: '                won = true;', to: '                host.win(Collections.unmodifiableSet(new TreeSet<>(grown)));\n                end(EndKind.WON);\n                return;', expect: 'TickTest' },
  { name: 'hunt: a time under a tick is read', file: D + 'TrellisReaders.java', from: 'if (v < TICK) throw', to: 'if (false) throw', expect: 'ReadersTest' },
  { name: 'hunt: a number past what a tick count holds is read', file: D + 'TrellisReaders.java', from: 'if (v > MOST) throw', to: 'if (Double.isInfinite(v)) throw', expect: 'ReadersTest' },
  { name: 'hunt: a rush of any size is read', file: D + 'TrellisReaders.java', from: 'if (mult > MOST_DEFENCE) throw', to: 'if (false) throw', expect: 'ReadersTest' },
  { name: 'hunt: weights whose sum turns around are read', file: D + 'TrellisReaders.java', from: 'type, 1, MOST)', to: 'type, 1, Integer.MAX_VALUE)', expect: 'ReadersTest' },
  { name: 'hunt: a fraction is cut off a whole number', file: D + 'TrellisReaders.java', from: 'if (v != Math.rint(v)) throw', to: 'if (false) throw', expect: 'ReadersTest' },
  { name: 'hunt: a format of 1.7 is read as 1', file: D + 'TrellisReaders.java', from: 'f.getAsDouble() != 1', to: 'f.getAsInt() != 1', expect: 'ReadersTest' },
  { name: 'hunt: a format that is a word is read', file: D + 'TrellisReaders.java', from: ' || !f.getAsJsonPrimitive().isNumber()', to: '', expect: 'ReadersTest' },
  { name: 'hunt: an interval without its weeds is passed over', file: D + 'TrellisReaders.java', from: 'final double weedEvery = o.has("weed_interval")', to: 'final double weedEvery = !wmix.isEmpty()', expect: 'ReadersTest' },
  { name: 'hunt: an interval without its pests is passed over', file: D + 'TrellisReaders.java', from: 'final double pestEvery = o.has("pest_interval")', to: 'final double pestEvery = !pmix.isEmpty()', expect: 'ReadersTest' },
  { name: 'hunt: a pest cap without its pests is passed over', file: D + 'TrellisReaders.java', from: 'final int pestCap = o.has("pest_cap")', to: 'final int pestCap = !pmix.isEmpty()', expect: 'ReadersTest' },
  { name: 'hunt: mana that is shown does not pay', file: S, from: 'return mana + MANA_HAIR >= price;', to: 'return mana >= price;', expect: 'ActsTest' },
  { name: 'hunt: a price leaves less mana than none', file: S, from: 'mana = Math.max(0, mana - price);', to: 'mana -= price;', expect: 'ActsTest' },
  { name: 'hunt: the summon keeps a rule of its own for mana', file: R + 'Purchases.java', from: 's.canPay(price(s, what, mode))', to: '(s.mana >= price(s, what, mode))', expect: 'ActsTest' },
  // the sockets a garden is begun at
  { name: 'marks: one species in two sockets', file: R + 'SeedMarks.java', from: 'k != socket && species.equals(marked[k])', to: 'false', expect: 'SeedMarksTest' },
  { name: 'marks: a crossbreed not won yet is marked', file: R + 'SeedMarks.java', from: 'return BeginCheck.locked(List.of(species), unlocked, data) ? "trellis.refuse.begin.locked" : null;', to: 'return null;', expect: 'SeedMarksTest' },
  { name: 'marks: a seed put away still counts', file: R + 'SeedMarks.java', from: 'carried.containsAll(all())', to: 'true', expect: 'SeedMarksTest' },
  { name: 'marks: the sockets lie along the way they are looked at', file: C + 'wiring/SeedSockets.java', from: 'new Vec3(-ahead.z, 0, ahead.x)', to: 'ahead', expect: 'WiringTest' },
  // the rings of choices, and the press that opens them
  { name: 'ring: a bred seed lies in the middle', file: R + 'Rings.java', from: '!k.bred() && k.species().equals(last)', to: 'k.species().equals(last)', expect: 'RingsTest' },
  { name: 'ring: a kind that ran out goes from an open ring', file: R + 'Rings.java', from: ', c.middle())).toList();', to: ', c.middle())).filter(c -> c.left() > 0).toList();', expect: 'RingsTest' },
  { name: 'ring: names cut short are alike', file: R + 'Rings.java', from: ' + "_" + Integer.toHexString(species.hashCode())', to: '', expect: 'RingsTest' },
  { name: 'ring: the mana is said before the highest cap', file: R + 'Purchases.java', from: 'if (what == Purchase.RAISE && s.charges', to: 'if (!s.canPay(price(s, what, mode))) return "trellis.refuse.mana";\n        if (what == Purchase.RAISE && s.charges', expect: 'RingsTest' },
  { name: 'ring: a raise is shown at its first price', file: R + 'Purchases.java', from: '.raises + 1)', to: '.raises * 0 + 1)', expect: 'RingsTest' },
  { name: 'ring: a kind too many for it is never shown', file: R + 'Rings.java', from: 'MOST = 9', to: 'MOST = 8', expect: 'PackDataTest' },
  { name: 'press: a hold is told as a tap too', file: C + 'client/Press.java', from: 'if (!spent) out.add(new Done<>(at, false));', to: 'out.add(new Done<>(at, false));', expect: 'PressTest' },
  { name: 'press: a long hold is told again and again', file: C + 'client/Press.java', from: '            spent = true;\n', to: '', expect: 'PressTest' },
  { name: "press: the game's own repeat is a new press", file: C + 'client/Press.java', from: 'at == null || sinceClick < Repeats.EVERY', to: 'true', expect: 'PressTest' },
  { name: 'press: held down, the tool clicks again and again', file: C + 'client/Repeats.java', from: '!down || sinceClick < EVERY', to: 'true', expect: 'RepeatsTest' },
  { name: 'press: a button let go stays down', file: C + 'client/Repeats.java', from: 'if (!stillDown) down = false;', to: '', expect: 'RepeatsTest' },
  { name: 'press: a second quick click is a repeat', file: C + 'client/Repeats.java', from: '!down || sinceClick < EVERY', to: '!down', expect: 'RepeatsTest' },
  { name: 'press: held down in the air, the mode moves on and on', file: C + 'client/Repeats.java', from: 'onBlock : sneaking', to: 'onBlock : false', expect: 'RepeatsTest' },
  // what is looked at only when it may have changed
  { name: 'cost: the end of a row lies beside the start of the next', file: S, from: 'if (x < width - 1) out[n++] = i + 1;', to: 'if (i + 1 < width * depth) out[n++] = i + 1;', expect: 'TickTest' },
  { name: 'cost: a plant that runs dry is not shown', file: C + 'core/rules/GardenSession.java', from: '                    shows = true;', to: '', expect: 'TickTest' },
  { name: 'cost: a step of growth is not shown', file: C + 'core/rules/GardenSession.java', from: 'shows |= pl.prog / step != was / step;', to: '', expect: 'TickTest' },
  { name: 'cost: changed mana is not told', file: C + 'core/rules/GardenSession.java', from: 'v.mana() != shownMana() || ', to: '', expect: 'TickTest' },
  { name: 'cost: a seed more in hand is not told', file: C + 'core/rules/GardenSession.java', from: 'x.count() != e.getValue() || ', to: '', expect: 'TickTest' },
  { name: 'cost: a defence that ends is not told', file: C + 'core/rules/GardenSession.java', from: 'return v.defence() == defenceRuns();', to: 'return true;', expect: 'TickTest' },
  { name: 'cost: a spent charge is not told', file: C + 'core/rules/GardenSession.java', from: ' || x.returning().size() != c.due.size()', to: '', expect: 'TickTest' },
  { name: 'cost: a use of the trowel is not told', file: C + 'core/rules/GardenSession.java', from: ' || v.trowelUses() != trowelUses', to: '', expect: 'TickTest' },
  { name: 'cost: a better round is not told', file: C + 'core/rules/GardenSession.java', from: ' || v.bestRound() != bestRound', to: '', expect: 'TickTest' },
  { name: 'cost: a raised cap is not told', file: C + 'core/rules/GardenSession.java', from: 'x.cap() != c.cap || ', to: '', expect: 'TickTest' },
  { name: 'cost: the round of a seed is not told', file: C + 'core/rules/GardenSession.java', from: ' || x.round() != s.round()', to: '', expect: 'TickTest' },
  { name: 'cost: a bred seed for a brought one is not told', file: C + 'core/rules/GardenSession.java', from: ' || x.bred() != s.bred()', to: '', expect: 'TickTest' },
  { name: 'cost: another species in hand is not told', file: C + 'core/rules/GardenSession.java', from: ' || !x.species().equals(s.species())', to: '', expect: 'TickTest' },
];

function args() {
  const a = process.argv.slice(2);
  const opt = (n) => { const i = a.indexOf(n); return i >= 0 ? a[i + 1] : undefined; };
  return { only: opt('--only'), java: opt('--java') };
}

// -P<id>Jar for every optional mod a suite mod compiles against, as tools/stint-mutants.js does.
function compileJarArgs() {
  const main = mainFolder();
  const csv = fs.readFileSync(path.join(main, 'reference', 'modlist.csv'), 'utf8').split(/\r?\n/);
  const header = csv[0].split(',').map((h) => h.replace(/"/g, ''));
  const col = (n) => header.indexOf(n);
  const ids = [...new Set(SUITE_MODS.flatMap((m) => m.compileAgainst || []))];
  return ids.map((id) => {
    const row = csv.slice(1).map((l) => (l.match(/"([^"]*)"/g) || []).map((x) => x.slice(1, -1)))
      .find((f) => (f[col('mod_ids')] || '').split(/[;, ]+/).includes(id) && f[col('enabled')] === 'True');
    if (!row) throw new Error(`trellis-mutants: ${id} is not an enabled mod in the main folder's modlist.csv`);
    return `-P${id}Jar=${path.join(main, 'minecraft', 'mods', row[col('file')]).split(path.sep).join('/')}`;
  });
}

function copySuite(dir, suite = path.join(ROOT, 'suite')) {
  const spike = path.join(suite, 'spike');
  const skip = new Set(['build', '.gradle', 'run']);
  const outputAt = (src) => skip.has(path.basename(src)) && path.relative(suite, src).split(path.sep).length <= 2;
  fs.cpSync(suite, dir, { recursive: true, filter: (src) => path.resolve(src) !== spike && !outputAt(src) });
}

function trellisTests(jdk, dir, jars) {
  const wrapper = path.join(dir, 'gradlew.bat');
  const home = jdk.home.split(path.sep).join('/');
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${home}`, '-PsourceTree=unstamped', '-PtrellisQuick', ...jars, ':trellis:test'];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = withBuildSlot('trellis mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[wrapper, ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 }), { keep: true, minutes: PIECE_MINUTES });
  return { status: r.status, timedOut: r.timedOut, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  const jdk = findJdk(opts.java);
  const jars = compileJarArgs();
  const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'trellis-mutants-'));
  let failed = 0;
  try {
    const clean = path.join(base, 'clean');
    copySuite(clean);
    const c = trellisTests(jdk, clean, jars);
    if (c.status !== 0) {
      console.log(c.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error('trellis-mutants: the clean copy\'s tests fail; fix them first');
    }
    console.log('trellis-mutants: the clean copy passes');
    chosen.forEach((m, i) => {
      const dir = path.join(base, `m${i}`);
      copySuite(dir, clean); // not the folder again: a merge into it meanwhile would test code the clean run never saw
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      if (text.split(m.from).length !== 2) throw new Error(`trellis-mutants: "${m.name}": the text to replace is not in ${m.file} exactly once`);
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = trellisTests(jdk, dir, jars);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) failed++;
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${r.timedOut ? '; it ran past its time limit' : r.status === 0 ? '; every test passed' : ''})`);
      if (!caught && r.status !== 0) console.log(r.out.split(/\r?\n/).filter((l) => /FAILED|error:/.test(l)).slice(0, 8).join('\n'));
      fs.rmSync(dir, { recursive: true, force: true });
    });
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (failed) {
    console.log(`trellis-mutants: ${failed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`trellis-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

try {
  main();
} catch (e) {
  console.error(e.message);
  process.exit(e.exit || 2);
}
