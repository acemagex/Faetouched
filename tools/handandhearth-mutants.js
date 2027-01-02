#!/usr/bin/env node
// Hand and Hearth's rule mutants: proves that the plain tests catch each rule of the core, the hands and the data readers
// that could break silently. One copy of suite/ in local/temp takes each mutant in turn: one replacement, which
// must occur exactly once, a run of the test class the mutant names, which must fail, and the file put back. The clean copy
// runs first, with every test of the mod, and must pass.
//
//   node tools/handandhearth-mutants.js [--only <name prefix>] [--part <n>/<of>] [--java <JDK folder>]
//
// About 15 s a mutant on this machine, after the first build of the copy. The tool keeps
// its build slot for a few minutes of them (headless-slots.js, KEEP_MS), then lets others have their turn.

const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot } = require('./headless-slots.js');
const { copySuite } = require('./suite.js');
const { ofPart } = require('./parts.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'handandhearth/src/main/java/dev/acemagex/handandhearth/';

const MUTANTS = [
  { name: 'drops: nobody asks whether anything could fall', file: JAVA + 'rules/Checks.java',
    from: 'if (stage.drops() && ', to: 'if (false && ', expect: 'DefinitionsTest' },
  { name: 'drops: nobody asks whether a machine could take anything', file: JAVA + 'rules/Checks.java',
    from: 'if (!stage.machines() && ', to: 'if (false && ', expect: 'DefinitionsTest' },
  { name: 'drops: a page is silent about it', file: JAVA + 'page/Page.java',
    from: 'stage.falls(), stage.drops(), ', to: 'stage.falls(), false, ', expect: 'PageTest' },
  { name: 'drops: a page names no stage for hands alone', file: JAVA + 'page/Page.java',
    from: 'stage.drops(), stage.machines());', to: 'stage.drops(), true);', expect: 'PageTest' },
  { name: 'a condition is judged after the tick', file: JAVA + 'rules/Engine.java',
    from: 'final long jump = Math.min(ticks - gone, nextEvent());', to: 'final long jump = Math.min(ticks - gone, Math.max(nextEvent(), nextEvent() + 1));', expect: 'EngineTest' },
  { name: 'the next change is sought only where the stage goes on', file: JAVA + 'rules/Engine.java',
    from: 's == watched || !s.stage', to: '!s.stage', expect: 'EngineTest' },
  { name: 'the next change is sought for ever', file: JAVA + 'rules/Engine.java',
    from: 'other.getAsBoolean() || run.looks >= looks', to: 'other.getAsBoolean()', expect: 'EngineTest' },
  { name: 'work begins under a thing', file: JAVA + 'rules/Engine.java',
    from: 'taken.test(k) || work.filter', to: 'work.filter', expect: 'EngineTest' },
  { name: 'a pool drains after it is eaten from', file: JAVA + 'rules/Engine.java',
    from: 'rest[i] = Math.max(0, value[pool(i)] - pools[i].drains());', to: 'rest[i] = value[pool(i)];', expect: 'EngineTest' },
  { name: 'a dose takes a bite that does not fit', file: JAVA + 'rules/Engine.java',
    from: 'Math.min(Math.max(0, sum(d, null)), stops(s, i) - s.amounts[i])', to: '(s.amounts[i] < stops(s, i) ? Math.max(0, sum(d, null)) : 0)', expect: 'EngineTest' },
  { name: 'a dose is fed what is left of a pool', file: JAVA + 'rules/Engine.java',
    from: 'final boolean fed = wants <= rest[d.eats()];', to: 'final boolean fed = rest[d.eats()] > 0;', expect: 'EngineTest' },
  { name: 'nobody goes short', file: JAVA + 'rules/Engine.java',
    from: 'shortOf[k][d.eats()] = true;', to: 'shortOf[k][d.eats()] = false;', expect: 'EngineTest' },
  { name: 'the last dose of the file eats first', file: JAVA + 'rules/Engine.java',
    from: 'for (int i = 0; s.on && i < s.amounts.length; i++) {\n                    final DosePlan d = s.stage.doses()[i];\n                    if (d.eats() == NONE) continue;', to: 'for (int i = s.on ? s.amounts.length - 1 : -1; i >= 0; i--) {\n                    final DosePlan d = s.stage.doses()[i];\n                    if (d.eats() == NONE) continue;', expect: 'EngineTest' },
  { name: 'short of one pool is short of them all', file: JAVA + 'rules/Engine.java',
    from: 'shortOf != null && shortOf[g.shortOf()]', to: 'shortOf != null && java.util.stream.IntStream.range(0, shortOf.length).anyMatch(j -> shortOf[j])', expect: 'EngineTest' },
  { name: 'a level jumps to its aim', file: JAVA + 'rules/Engine.java',
    from: 'aim > value[at] ? l.rises() :', to: 'aim > value[at] ? aim - value[at] :', expect: 'EngineTest' },
  { name: 'a level goes by the last line that holds', file: JAVA + 'rules/Engine.java',
    from: 'for (final AimPlan a : level.towards()) {\n                if (holds', to: 'for (final AimPlan a : java.util.Arrays.asList(level.towards()).reversed()) {\n                if (holds', expect: 'EngineTest' },
  { name: 'a stage already right waits for an edge', file: JAVA + 'rules/Engine.java',
    from: 'if (goes && s.due() != null) next = 1;', to: '', expect: 'EngineTest' },
  { name: 'a slot turns once a tick', file: JAVA + 'rules/Engine.java',
    from: 'while (s.on && s.due() != null) {', to: 'if (s.on && s.due() != null) {', expect: 'EngineTest' },
  { name: 'every dose carries', file: JAVA + 'rules/Engine.java',
    from: 'if (same || d.carries())', to: 'if (true)', expect: 'EngineTest' },
  { name: 'no dose carries', file: JAVA + 'rules/Engine.java',
    from: 'if (same || d.carries())', to: 'if (same)', expect: 'EngineTest' },
  { name: 'too little goes before too much', file: JAVA + 'rules/Stage.java',
    from: 'if (one == Fit.TOO_MUCH) return one;\n            if (one == Fit.TOO_LITTLE) all = one;', to: 'if (one == Fit.TOO_LITTLE) return one;\n            if (one == Fit.TOO_MUCH) all = one;', expect: 'EngineTest' },
  { name: 'the feeding is not looked at again as a pool runs low', file: JAVA + 'rules/Engine.java',
    from: 'if (takes > pools[i].drains()) next', to: 'if (false) next', expect: 'EngineTest' },
  { name: 'the draining is left out of what a pool loses', file: JAVA + 'rules/Engine.java',
    from: 'value[pool(i)] / takes)', to: 'value[pool(i)] / (takes - pools[i].drains()))', expect: 'EngineTest' },
  { name: 'an edge is met one tick late', file: JAVA + 'rules/Span.java',
    from: 'return value <= max && hi > max ? (max - value) / rate + 1 : Amount.NEVER;', to: 'return value <= max && hi > max ? (max - value) / rate + 2 : Amount.NEVER;', expect: 'EngineTest' },
  { name: 'a falling number crosses no edge', file: JAVA + 'rules/Span.java',
    from: 'return value >= min && lo < min ? (value - min) / -rate + 1 : Amount.NEVER;', to: 'return Amount.NEVER;', expect: 'EngineTest' },
  { name: 'the engine looks at every tick', file: JAVA + 'rules/Engine.java',
    from: 'return Math.max(1, next);', to: 'return 1;', expect: 'EngineTest' },
  { name: 'a clock of another name counts', file: JAVA + 'rules/Engine.java',
    from: 'clock.name().equals(state.clock()) ? clock.since(state.at()) : 0', to: 'clock.since(state.at())', expect: 'EngineTest' },
  { name: 'a look counts without end', file: JAVA + 'rules/Engine.java',
    from: 'run.go(Math.min(ticks, LONGEST), () -> false);', to: 'run.go(Math.min(ticks, 2 * LONGEST), () -> false);', expect: 'EngineTest' },
  { name: 'a station is alone after one look missed', file: JAVA + 'rules/Engine.java',
    from: 'game - state.looked() > 2 * LOOK', to: 'game - state.looked() > LOOK', expect: 'EngineTest' },
  { name: 'what was used up of the time alone is forgotten', file: JAVA + 'rules/Engine.java',
    from: 'alone ? from.alone() + gone : 0', to: 'alone ? gone : 0', expect: 'EngineTest' },
  { name: 'a visit gives no time alone back', file: JAVA + 'rules/Engine.java',
    from: 'alone ? from.alone() + gone : 0', to: 'from.alone() + (alone ? gone : 0)', expect: 'EngineTest' },
  { name: 'a client counts itself for nobody', file: JAVA + 'rules/Engine.java',
    from: 'return upTo(state, clock, state.looked(), false, k -> false);', to: 'return upTo(state, clock, state.looked(), clock.now() - state.looked() > 2 * LOOK, k -> false);', expect: 'EngineTest' },
  { name: 'work laid down inherits the time alone', file: JAVA + 'rules/State.java',
    from: 'return new State(clock, at, looked, 0, seen, levels, pools, next);', to: 'return new State(clock, at, looked, alone, seen, levels, pools, next);', expect: 'EngineTest' },
  { name: 'a reading alone is what was seen', file: JAVA + 'rules/Reading.java',
    from: 'return alone ? away.orElse(seen) : seen;', to: 'return seen;', expect: 'EngineTest' },
  { name: 'the night ends an hour early', file: JAVA + 'rules/Reading.java',
    from: 'hour < LIGHT ? LIGHT - hour : Reading.DAY - hour', to: 'hour < LIGHT ? LIGHT - hour : Reading.DAY + 1000 - hour', expect: 'EngineTest' },
  { name: 'work spoils while nobody is there', file: JAVA + 'rules/Dose.java',
    from: 'return kept && right.max() < most ?', to: 'return false ?', expect: 'ClientsTest' },
  { name: 'work left alone stops at the edge of its window', file: JAVA + 'rules/Span.java',
    from: 'return from + (max - from) / 2;', to: 'return max;', expect: 'ClientsTest' },
  { name: 'a name the file lost is dropped', file: JAVA + 'rules/Engine.java',
    from: 'final Map<String, Long> out = new HashMap<>(unknown);', to: 'final Map<String, Long> out = new HashMap<>();', expect: 'EngineTest' },
  { name: 'an empty slot starts nothing', file: JAVA + 'rules/Engine.java',
    from: '(taken.test(k) || work.filter(this::goesOn).isPresent() ? work : first)', to: 'work', expect: 'ClientsTest' },
  { name: 'a reading nobody could take is 0', file: JAVA + 'rules/State.java',
    from: 'final Map<String, Long> now = new HashMap<>(seen);', to: 'final Map<String, Long> now = new HashMap<>();', expect: 'HandsTest' },
  { name: 'a piece forgets its doses', file: JAVA + 'rules/Hands.java',
    from: 'case Lift.Piece<R> p -> new Lifted.Piece<>(empty, work);', to: 'case Lift.Piece<R> p -> new Lifted.Piece<>(empty, new Work(work.process(), work.stage(), Map.of()));', expect: 'ClientsTest' },
  { name: 'lifting leaves the work there as well', file: JAVA + 'rules/Hands.java',
    from: 'final State empty = state.with(slot, Optional.empty());', to: 'final State empty = state;', expect: 'HandsTest' },
  { name: 'a refused piece leaves its slot', file: JAVA + 'rules/Hands.java',
    from: 'new Lifted.Nothing<>(state, true)', to: 'new Lifted.Nothing<>(empty, true)', expect: 'HandsTest' },
  { name: 'work is laid on work', file: JAVA + 'rules/Hands.java',
    from: 'if (state.slots().get(slot).isPresent()) throw', to: 'if (false) throw', expect: 'HandsTest' },
  { name: 'a pool says it took what did not fit', file: JAVA + 'rules/Hands.java',
    from: 'Math.max(0, Math.min(amount, pool.holds() - had))', to: 'Math.max(0, amount)', expect: 'HandsTest' },
  { name: 'a line that is never reached is let through', file: JAVA + 'rules/Checks.java',
    from: 'if (i > 0 && l.towards().get(i - 1).when().isEmpty())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a level may go by a level', file: JAVA + 'rules/Checks.java',
    from: 'if (s.levels().containsKey(w.of())) return Optional.of(at + "when: \\"" + w.of() + "\\" is a level', to: 'if (false) return Optional.of(at + "when: \\"" + w.of() + "\\" is a level', expect: 'DefinitionsTest' },
  { name: 'work may go back by itself', file: JAVA + 'rules/Checks.java',
    from: 'if (names.indexOf(to) <= place)', to: 'if (!names.contains(to))', expect: 'DefinitionsTest' },
  { name: 'a day by the game clock is let through', file: JAVA + 'rules/Checks.java',
    from: '!= Reading.Only.ALWAYS && !byDay)', to: '!= Reading.Only.ALWAYS && false)', expect: 'DefinitionsTest' },
  { name: 'what is brought along cannot come right by losing', file: JAVA + 'rules/Checks.java',
    from: 'd.carries() && d.right().max() < d.most()', to: 'false', expect: 'DefinitionsTest' },
  { name: 'a dose may eat what its station lacks', file: JAVA + 'rules/Checks.java',
    from: 'if (d.eats().isPresent() && !s.pools().containsKey(d.eats().get()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'two stages may have one name', file: JAVA + 'rules/Checks.java',
    from: 'names.indexOf(stage.name()) < i ?', to: 'false ?', expect: 'DefinitionsTest' },
  { name: 'a list may be of any length', file: JAVA + 'data/Strict.java',
    from: ' || all.size() > most)', to: ')', expect: 'DefinitionsTest' },
  { name: 'there may be any number of names', file: JAVA + 'data/Strict.java',
    from: 'm.size() <= most ?', to: 'true ?', expect: 'DefinitionsTest' },
  { name: 'the first turn is looked for without an end', file: JAVA + 'rules/Engine.java',
    from: 'Math.min(within, LONGEST), () -> !run.turns', to: 'within, () -> !run.turns', expect: 'EngineTest' },
  { name: 'null passes for a key left out', file: JAVA + 'data/Strict.java',
    from: 'if (!none.isEmpty())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a fourth decimal is dropped without a word', file: JAVA + 'data/Strict.java',
    from: 'return Amount.fits(v) ?', to: 'return true ?', expect: 'DefinitionsTest' },
  { name: 'a file that is no JSON is not counted', file: JAVA + 'data/Definitions.java',
    from: 'files.unread().forEach(refuse);', to: 'files.unread().forEach(error);', expect: 'DefinitionsTest' },
  { name: 'a tag goes before an item', file: JAVA + 'data/Definitions.java',
    from: 'Boolean.compare(b.takes().orElseThrow().one(), a.takes().orElseThrow().one())', to: 'Boolean.compare(a.takes().orElseThrow().one(), b.takes().orElseThrow().one())', expect: 'DefinitionsTest' },
  { name: 'two processes take the same', file: JAVA + 'data/Definitions.java',
    from: 'if (file.takes().isPresent() && file.takes().equals(other.getValue().takes()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a client is sent what the server runs', file: JAVA + 'data/Strict.java',
    from: 'return optional(key, of).xmap(v -> v, v -> Optional.empty());', to: 'return optional(key, of);', expect: 'DefinitionsTest' },
  { name: 'a client is not told that work spoils alone', file: JAVA + 'data/ProcessFile.java',
    from: '.forGetter(p -> p.process().spoils())', to: '.forGetter(p -> false)', expect: 'DefinitionsTest' },
  { name: 'a batch is there any number of times', file: JAVA + 'rules/Batch.java',
    from: 'if (all == 0 || all % once != 0 || all / once > most) return 0;', to: 'if (all == 0 || all % once != 0) return 0;', expect: 'BatchTest' },
  { name: 'what does for two wants does for each', file: JAVA + 'rules/Batch.java',
    from: 'if ((l.does() & ~few) == 0) there += l.amount();', to: 'if (l.does() == 0) there += l.amount();', expect: 'BatchTest' },
  { name: 'each part of a batch counts alike', file: JAVA + 'rules/Batch.java',
    from: 'dose * p.of(), Long::sum', to: 'dose * all / parts.size(), Long::sum', expect: 'BatchTest' },
  { name: 'what is new in a batch thins nothing', file: JAVA + 'rules/Batch.java',
    from: 'final long all = parts.stream().mapToLong(Share::of).sum();', to: 'final long all = parts.stream().filter(p -> p.done().isPresent()).mapToLong(Share::of).sum();', expect: 'BatchTest' },
  { name: 'a batch that names a tag goes first', file: JAVA + 'data/Definitions.java',
    from: 'Comparator.<Mix<I>>comparingInt(Mix::tags)', to: 'Comparator.<Mix<I>>comparingInt(m -> -m.tags())', expect: 'DefinitionsTest' },
  { name: 'the smaller batch goes first', file: JAVA + 'data/Definitions.java',
    from: 'Comparator.<Mix<I>>comparingLong(Mix::size).reversed()', to: 'Comparator.<Mix<I>>comparingLong(Mix::size)', expect: 'DefinitionsTest' },
  { name: 'a batch has more stacks than a vessel', file: JAVA + 'data/Definitions.java',
    from: 'if (stacks > Mix.KINDS)', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a batch has more of a fluid than a vessel holds', file: JAVA + 'data/Definitions.java',
    from: 'poured.filter(p -> p > holds)', to: 'poured.filter(p -> false)', expect: 'DefinitionsTest' },
  { name: 'a batch takes a fluid there is not', file: JAVA + 'data/Definitions.java',
    from: '.filter(f -> !game.fluid(f)).map(f -> "takes: ', to: '.filter(f -> false).map(f -> "takes: ', expect: 'DefinitionsTest' },
  { name: 'a batch gives a fluid there is not', file: JAVA + 'data/Definitions.java',
    from: '.filter(f -> !game.fluid(f)).map(f -> "lift: ', to: '.filter(f -> false).map(f -> "lift: ', expect: 'DefinitionsTest' },
  { name: 'a vessel is given what is no batch', file: JAVA + 'data/Definitions.java',
    from: 'if (kind != null && kind.vessel() != file.mix().isPresent())', to: 'if (kind != null && !kind.vessel() && file.mix().isPresent())', expect: 'DefinitionsTest' },
  { name: 'two processes take the same batch', file: JAVA + 'data/Definitions.java',
    from: 'other.getValue().mix().filter(m -> m.same(file.mix().get())).isPresent()', to: 'false', expect: 'DefinitionsTest' },
  { name: 'a stage has no colour of its own', file: JAVA + 'data/Definitions.java',
    from: '.map(p -> p.colours().get(s.stage()))', to: '.map(p -> (Integer) null)', expect: 'DefinitionsTest' },
  { name: 'a batch starts over', file: JAVA + 'data/ProcessFile.java',
    from: 'if (p.mix().isPresent() && g.then().isPresent())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'what is no batch gives a fluid', file: JAVA + 'data/ProcessFile.java',
    from: 'if (p.mix().isEmpty() && g.thing().batch())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a batch names one thing twice', file: JAVA + 'data/Mix.java',
    from: 'm.items().stream().map(Some::what).distinct().count() == m.items().size()', to: 'true', expect: 'DefinitionsTest' },
  { name: 'a save forgets the time alone', file: JAVA + 'data/Saved.java',
    from: '.forGetter(State::alone)', to: '.forGetter(s -> 0L)', expect: 'SavedTest' },
  { name: 'a save forgets when it was last looked at', file: JAVA + 'data/Saved.java',
    from: '.forGetter(State::looked)', to: '.forGetter(s -> 0L)', expect: 'SavedTest' },
  { name: 'the list shows a raw key', file: 'handandhearth/src/main/resources/assets/handandhearth/lang/en_us.json',
    from: '"handandhearth.command.list.none"', to: '"handandhearth.command.list.nothing"', expect: 'LangTest' },
  { name: 'a save with too few slots stays short', file: JAVA + 'rules/State.java',
    from: 'while (next.size() < count) next.add(Optional.empty());', to: '', expect: 'SlotsTest' },
  { name: 'a spoilt stage is seen by its doses', file: JAVA + 'rules/Stage.java',
    from: 'return shows.orElse(fit);', to: 'return fit;', expect: 'SlotsTest' },
  { name: 'what a stage shows is not read', file: JAVA + 'data/ProcessFile.java',
    from: 'lift, s.shows(), s.falls(), s.drops(), s.machines());', to: 'lift);', expect: 'DefinitionsTest' },
  { name: 'a key that did something is down for ever', file: JAVA + 'host/Presses.java',
    from: ' || press.over(now, nowMs) ? null', to: ' ? null', expect: 'PressesTest' },
  { name: 'a held key is let go by going on', file: JAVA + 'host/Presses.java',
    from: 'last.put(player, new Press(act, now, nowMs));', to: '', expect: 'PressesTest' },
  { name: 'a held key does the other thing', file: JAVA + 'host/Presses.java',
    from: 'return before == null || before.act() == act;', to: 'return true;', expect: 'PressesTest' },
  { name: 'a held key goes on with what it was refused', file: JAVA + 'host/Presses.java',
    from: 'before == null ? act : before.act()', to: 'act', expect: 'PressesTest' },
  { name: 'a held key is known by the ticks alone', file: JAVA + 'host/Presses.java',
    from: ' && nowMs - ms >= HELD_MS', to: '', expect: 'PressesTest' },
  { name: 'a held key is known by real time alone', file: JAVA + 'host/Presses.java',
    from: '(now - at >= HELD || now < at) && ', to: '', expect: 'PressesTest' },
  { name: 'all players press one key', file: JAVA + 'host/Presses.java',
    from: 'last.get(player);', to: 'last.values().stream().findFirst().orElse(null);', expect: 'PressesTest' },
  { name: 'a rough time is rounded down', file: JAVA + 'rules/About.java',
    from: '(ticks + unit / 2) / unit', to: 'ticks / unit', expect: 'AboutTest' },
  { name: 'a day off is told as a time of day', file: JAVA + 'rules/About.java',
    from: 'ticks >= Reading.DAY * 3 / 4', to: 'ticks >= Reading.DAY', expect: 'AboutTest' },
  { name: 'the time of day is counted from now', file: JAVA + 'rules/About.java',
    from: 'Math.floorMod(now + ticks, Reading.DAY)', to: 'Math.floorMod(ticks, Reading.DAY)', expect: 'AboutTest' },
  { name: 'the first place is at the back', file: JAVA + 'surface/Grid.java',
    from: '0.5 - margin - (slot / across + 0.5) * back()', to: '-0.5 + margin + (slot / across + 0.5) * back()', expect: 'GridTest' },
  { name: 'a place does not turn to the west', file: JAVA + 'surface/Grid.java',
    from: 'case WEST -> new Vec3(-ahead, up, right);', to: 'case WEST -> new Vec3(ahead, up, -right);', expect: 'GridTest' },
  { name: 'a place is as wide from every side', file: JAVA + 'surface/Grid.java',
    from: 'sideways ? back : wide, high, sideways ? wide : back', to: 'wide, high, back', expect: 'GridTest' },
  { name: 'board: the first peg is at the bottom', file: JAVA + 'board/Pegs.java',
    from: 'peg < ACROSS ? TOP_ROW : LOW_ROW', to: 'peg < ACROSS ? LOW_ROW : TOP_ROW', expect: 'PegsTest' },
  { name: 'board: the pegs run from right to left', file: JAVA + 'board/Pegs.java',
    from: '(peg % ACROSS - 1) * WIDE', to: '(1 - peg % ACROSS) * WIDE', expect: 'PegsTest' },
  { name: 'board: the picked one leans back', file: JAVA + 'board/Pegs.java',
    from: 'picked ? TIPPED : 0', to: 'picked ? -TIPPED : 0', expect: 'PegsTest' },
  { name: 'board: one that hangs is in the middle of its block', file: JAVA + 'board/Pegs.java',
    from: 'standing ? THICK / 2 : THICK - 0.5', to: 'THICK / 2', expect: 'PegsTest' },
  { name: 'board: the right one of two is served', file: JAVA + 'board/Nearest.java',
    from: 'front.getClockWise()', to: 'front.getCounterClockWise()', expect: 'NearestTest' },
  { name: 'board: two straight ahead are served by chance', file: JAVA + 'board/Nearest.java',
    from: '.thenComparing(Comparator.naturalOrder())', to: '', expect: 'NearestTest' },
  { name: 'board: it reaches a block too far', file: JAVA + 'board/Nearest.java',
    from: '<= PatternStation.REACH', to: '<= PatternStation.REACH + 1', expect: 'NearestTest' },
  { name: 'a tag fills a pool before the thing itself', file: JAVA + 'data/Definitions.java',
    from: '        out.sort(Comparator.comparing(f -> !f.fill().item().one()));\n', to: '', expect: 'DefinitionsTest' },
  { name: 'one thing may fill two pools', file: JAVA + 'data/Definitions.java',
    from: 'if (before != null) return Optional.of("pools: "', to: 'if (false) return Optional.of("pools: "', expect: 'DefinitionsTest' },
  { name: 'a thing may hold more than its pool', file: JAVA + 'data/StationFile.java',
    from: 'filter(f -> f.gives() > s.pool().holds())', to: 'filter(f -> false)', expect: 'DefinitionsTest' },
  { name: 'a look that cannot be read is passed over', file: JAVA + 'data/Definitions.java',
    from: 'if (read.isError()) return Optional.of("stage " + e.getKey() + ": look: "', to: 'if (read.isError()) continue;\n            if (false) return Optional.of("stage " + e.getKey() + ": look: "', expect: 'DefinitionsTest' },
  { name: 'a handle of a pool nobody has', file: JAVA + 'data/Definitions.java',
    from: 'if (pool == null) return Optional.of("handles: "', to: 'if (pool == null) return true ? Optional.empty() : Optional.of("handles: "', expect: 'DefinitionsTest' },
  { name: 'a turn that never fits', file: JAVA + 'data/Definitions.java',
    from: 'if (e.getValue().gives() > pool.holds())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a handle the block does not have', file: JAVA + 'data/Definitions.java',
    from: 'if (kind.filter(k -> !k.handles().contains(e.getKey())).isPresent())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'nobody hears of a dead handle', file: JAVA + 'data/Definitions.java',
    from: '.filter(h -> !s.handles().containsKey(h)).sorted()', to: '.filter(h -> false).sorted()', expect: 'DefinitionsTest' },
  { name: 'something grows on a stack', file: JAVA + 'data/Definitions.java',
    from: 'if (kind != null && !kind.grows() && file.process().byItself())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'any tool works a handle', file: JAVA + 'data/StationFile.java',
    from: 'return with.isEmpty() || with.get().by(item, inTag);', to: 'return true;', expect: 'DefinitionsTest' },
  { name: 'a turn takes a second unless the file says', file: JAVA + 'data/StationFile.java',
    from: 'private static final long TURN = 10;', to: 'private static final long TURN = 20;', expect: 'DefinitionsTest' },
  { name: 'a handle is not sent to clients', file: JAVA + 'data/StationFile.java',
    from: 'Map.of()).forGetter(StationFile::handles)', to: 'Map.of()).forGetter(f -> Map.of())', expect: 'DefinitionsTest' },
  { name: 'a client is not told that a station is for hands alone', file: JAVA + 'data/StationFile.java',
    from: '.forGetter(StationFile::machines)', to: '.forGetter(f -> true)', expect: 'DefinitionsTest' },
  { name: 'a file that says nothing of machines keeps them out', file: JAVA + 'data/StationFile.java',
    from: 'Codec.BOOL, true)', to: 'Codec.BOOL, false)', expect: 'DefinitionsTest' },
  { name: 'a site has its left and right swapped', file: JAVA + 'site/Layout.java',
    from: 'return Grid.turned(right, up, ahead, front);', to: 'return Grid.turned(-right, up, ahead, front);', expect: 'LayoutTest' },
  { name: 'a part of a site may be anywhere', file: JAVA + 'site/Layout.java',
    from: 'if (!s.within(REACH, -REACH, REACH))', to: 'if (false)', expect: 'LayoutTest' },
  { name: 'a part may be inside the body', file: JAVA + 'site/Layout.java',
    from: 'if (s.inside(solid))', to: 'if (false)', expect: 'LayoutTest' },
  { name: 'a body may stand out of its block', file: JAVA + 'site/Layout.java',
    from: 'if (!body.within(0.5, 0, 1))', to: 'if (false)', expect: 'LayoutTest' },
  { name: 'a handle may be called anything', file: JAVA + 'site/Layout.java',
    from: '.filter(n -> !NAME.matcher(n).matches()).findFirst()', to: '.filter(n -> false).findFirst()', expect: 'LayoutTest' },
  { name: 'a thing at a site is as wide as its place is deep or wide', file: JAVA + 'site/Layout.java',
    from: 'return Math.min(places.get(slot).wide(), places.get(slot).deep());', to: 'return Math.max(places.get(slot).wide(), places.get(slot).deep());', expect: 'LayoutTest' },
  { name: 'a spot as thin as a hair', file: JAVA + 'site/Layout.java',
    from: 'if (!(wide >= LEAST && high >= LEAST && deep >= LEAST))', to: 'if (!(wide >= LEAST && high >= LEAST))', expect: 'LayoutTest' },
  { name: 'a site of no place at all', file: JAVA + 'site/Layout.java',
    from: 'if (places.isEmpty() || places.size() > Grid.MOST)', to: 'if (places.size() > Grid.MOST)', expect: 'LayoutTest' },
  { name: 'any number of handles', file: JAVA + 'site/Layout.java',
    from: 'if (handles.size() > StationFile.HANDLES)', to: 'if (false)', expect: 'LayoutTest' },
  { name: 'more parts than there is room for', file: JAVA + 'site/Layout.java',
    from: 'if (places.size() + handles.size() >= Surfaces.MAX_PARTS)', to: 'if (false)', expect: 'LayoutTest' },
  { name: 'what no file knows keeps its slot from what begins', file: JAVA + 'rules/Engine.java',
    from: 'return first.isEmpty() || stage(work).isPresent();', to: 'return true;', expect: 'EngineTest' },
  { name: 'what no file knows is forgotten where nothing begins', file: JAVA + 'rules/Engine.java',
    from: 'return first.isEmpty() || stage(work).isPresent();', to: 'return stage(work).isPresent();', expect: 'EngineTest' },
  { name: 'a thing no file knows goes on as what begins', file: JAVA + 'rules/Engine.java',
    from: 'k -> state.slots().get(k).isPresent()', to: 'k -> false', expect: 'EngineTest' },
  { name: 'a page tells a time by the smallest unit', file: JAVA + 'rules/Lasting.java',
    from: '.findFirst().orElse(units.getLast())', to: '.reduce((a, b) -> b).orElse(units.getLast())', expect: 'LastingTest' },
  { name: 'a page tells a time however far off', file: JAVA + 'rules/Lasting.java',
    from: '* 10 <= time.getAsLong();', to: '* 2 <= time.getAsLong();', expect: 'LastingTest' },
  { name: 'a page tells two ends alike', file: JAVA + 'rules/Lasting.java',
    from: ' && (least.equals(most) || !u.in(least).equals(u.in(most)))', to: '', expect: 'LastingTest' },
  { name: 'a page tells a moment as nothing', file: JAVA + 'rules/Lasting.java',
    from: 'OptionalLong.of(Math.max(1, nearest(time.getAsLong())))', to: 'OptionalLong.of(nearest(time.getAsLong()))', expect: 'LastingTest' },
  { name: 'a page tells days by the clock of the game', file: JAVA + 'rules/Lasting.java',
    from: 'days ? DAYS : GAME', to: 'GAME', expect: 'LastingTest' },
  { name: 'a page does not say that a station is for hands alone', file: JAVA + 'page/Page.java',
    from: 'stocks, file.machines(), ', to: 'stocks, true, ', expect: 'PageTest' },
  { name: 'a page tells the least time too short', file: JAVA + 'page/Page.java',
    from: '(right.min() - 1) / rate + 1', to: 'right.min() / rate', expect: 'PageTest' },
  { name: 'a page is silent about a long meal', file: JAVA + 'page/Page.java',
    from: 'ticks < MOMENTS ? eats : ', to: 'true ? eats : ', expect: 'PageTest' },
  { name: 'a page goes by the slowest line of a dose', file: JAVA + 'page/Page.java',
    from: 'return Math.max(without, fastest(', to: 'return Math.min(without == 0 ? Long.MAX_VALUE : without, fastest(', expect: 'PageTest' },
  { name: 'a page adds up what never holds together', file: JAVA + 'page/Page.java',
    from: ' || !held.stream().allMatch(h -> together(h, g, station))', to: '', expect: 'PageTest' },
  { name: 'a page forgets what is always lost', file: JAVA + 'page/Page.java',
    from: 'g.add() < 0 && follows(g, held, station)', to: 'false', expect: 'PageTest' },
  { name: 'a page takes off what need not be lost', file: JAVA + 'page/Page.java',
    from: 'g.add() < 0 && follows(g, held, station)', to: 'g.add() < 0', expect: 'PageTest' },
  { name: 'a page tells a time for what never gains', file: JAVA + 'page/Page.java',
    from: 'if (rate <= 0) return Optional.empty();', to: 'if (rate == 0) return Optional.of(new Want.Takes(Lasting.of(days, OptionalLong.of(right.min()), OptionalLong.empty()), when, true));', expect: 'PageTest' },
  { name: 'a page keeps quiet of what came along', file: JAVA + 'page/Page.java',
    from: 'return dose.carries() && ', to: 'return false && ', expect: 'PageTest' },
  { name: 'a page counts in what never came along', file: JAVA + 'page/Page.java',
    from: 's.goes().containsValue(stage.name()) && ', to: '', expect: 'PageTest' },
  { name: 'a page asks for what only hurries it', file: JAVA + 'page/Page.java',
    from: 'if (each.size() < up.size()) continue;', to: '', expect: 'PageTest' },
  { name: 'a page asks for the most that any line does', file: JAVA + 'page/Page.java',
    from: 'each.stream().mapToLong(Span::min).min()', to: 'each.stream().mapToLong(Span::min).max()', expect: 'PageTest' },
  { name: 'a page tells of a condition that always holds', file: JAVA + 'page/Page.java',
    from: 'if (!always) out.add(', to: 'out.add(', expect: 'PageTest' },
  { name: 'a page leaves out that a level is not under 0', file: JAVA + 'page/Page.java',
    from: '(each.contains(Span.NONE) || station.pools().containsKey(of))', to: 'true', expect: 'PageTest' },
  { name: 'a page adds up the day and the night', file: JAVA + 'page/Page.java',
    from: 'return a != b && a != Only.ALWAYS && b != Only.ALWAYS;', to: 'return false;', expect: 'PageTest' },
  { name: 'a page takes what is only by day for never by night nor in the rain', file: JAVA + 'page/Page.java',
    from: 'return a != b && a != Only.ALWAYS && b != Only.ALWAYS;', to: 'return a != b;', expect: 'PageTest' },
  { name: 'a page counts a line that never holds', file: JAVA + 'page/Page.java',
    from: '!together(g, g, station) || ', to: '', expect: 'PageTest' },
  { name: 'a page takes a condition from a line that never holds', file: JAVA + 'page/Page.java',
    from: 'g.add() > 0 && together(g, g, station)', to: 'g.add() > 0', expect: 'PageTest' },
  { name: 'a page does not know that by day the moon is gone', file: JAVA + 'page/Page.java',
    from: 'w.in().has(0) && !v.in().has(0) && apart(only(v, station), only(w, station))', to: 'false', expect: 'PageTest' },
  { name: 'a page takes off what is lost in hunger alone', file: JAVA + 'page/Page.java',
    from: '(g.shortOf().isEmpty() || held.stream().anyMatch(h -> h.shortOf().equals(g.shortOf())))', to: 'true', expect: 'PageTest' },
  { name: 'a page takes off what is lost up to some heat alone', file: JAVA + 'page/Page.java',
    from: ' && v.in().max() <= w.in().max()', to: '', expect: 'PageTest' },
  { name: 'a page does not tell when more is too much', file: JAVA + 'page/Page.java',
    from: 'most ? OptionalLong.of(right.max()) : OptionalLong.empty(), when)', to: 'OptionalLong.empty(), when)', expect: 'PageTest' },
  { name: 'a page promises a time that may be longer', file: JAVA + 'page/Page.java',
    from: 'dose.gains().size() > 1;', to: 'false;', expect: 'PageTest' },
  { name: 'a page warns of too much where there is none', file: JAVA + 'page/Page.java',
    from: 'right.max() < dose.most()', to: 'right.max() < Long.MAX_VALUE', expect: 'PageTest' },
  { name: 'a page tells of hunger by its first line alone', file: JAVA + 'page/Page.java',
    from: 'up.stream().allMatch(g -> g.shortOf().isPresent())', to: 'up.getFirst().shortOf().isPresent()', expect: 'PageTest' },
  { name: 'a page names one thing that is missing of several', file: JAVA + 'page/Page.java',
    from: 'g.shortOf().stream()).distinct()', to: 'g.shortOf().stream()).limit(1)', expect: 'PageTest' },
  { name: 'a page leaves out the fuel of its heat', file: JAVA + 'page/Page.java',
    from: 'if (level != null) level.towards()', to: 'if (false) level.towards()', expect: 'PageTest' },
  { name: 'a page shows a pool that nobody can fill', file: JAVA + 'page/Page.java',
    from: 'if (pool != null && !(fills.isEmpty() && handles.isEmpty()))', to: 'if (pool != null)', expect: 'PageTest' },
  { name: 'a page leaves out the last stages', file: JAVA + 'page/Page.java',
    from: '(steps.size() + STEPS - 1) / STEPS', to: 'Math.max(1, steps.size() / STEPS)', expect: 'PageTest' },
  { name: 'a page is made for stations it is not at', file: JAVA + 'page/Page.java',
    from: 'process.at().contains(station) && ', to: '', expect: 'PageTest' },
  { name: 'a page says at least for at most', file: JAVA + 'page/Words.java',
    from: 'if (in.max() == Long.MAX_VALUE) return', to: 'if (in.min() == Long.MIN_VALUE) return', expect: 'WordsTest' },
  { name: 'a page tells one amount as two', file: JAVA + 'page/Words.java',
    from: 'return least.equals(most) ? each.apply(most.getAsLong()) : ', to: 'return ', expect: 'WordsTest' },
  { name: 'EMI gets a new tab for each page', file: JAVA + 'compat/emi/client/HearthEmiPlugin.java',
    from: 'tabs.computeIfAbsent(page.station(), id -> tab(registry, id, block))', to: 'tab(registry, page.station(), block)', expect: 'EmiPluginFirstLoadTest' },
  { name: 'EMI is told of a station without an item', file: JAVA + 'compat/emi/client/HearthEmiPlugin.java',
    from: 'if (!item.isEmpty()) registry.addWorkstation(tab, item);', to: 'registry.addWorkstation(tab, item);', expect: 'EmiPluginFirstLoadTest' },
  { name: 'a page calls the worst the best', file: JAVA + 'page/Words.java',
    from: 'time.least().isEmpty() ? "handandhearth.page.worst" : ', to: '', expect: 'WordsTest' },
  { name: 'a page calls a stage right that has no measure', file: JAVA + 'page/Words.java',
    from: 'step.measured() && fit != Fit.TOO_LITTLE ? Telling.stands(process.toString(), step.name(), fit) : Telling.stage(process.toString(), step.name())', to: 'Telling.stands(process.toString(), step.name(), fit)', expect: 'WordsTest' },
  { name: 'a large amount is told as a computer writes it', file: JAVA + 'host/Telling.java',
    from: 'BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(Amount.ONE)).stripTrailingZeros().toPlainString()', to: 'String.valueOf(Amount.number(amount)).replaceAll("\\\\.0$", "")', expect: 'WordsTest' },
  { name: 'a page says that all is well when it is too much', file: JAVA + 'page/Words.java',
    from: 'fit == Fit.TOO_MUCH ? "handandhearth.page.past" : ', to: '', expect: 'WordsTest' },
];

const USAGE = `usage: node tools/handandhearth-mutants.js [--only <name prefix>] [--part <n>/<of>] [--java <JDK folder>] [--wait <min for a build slot, 60>]
With no option, all ${MUTANTS.length} mutants run, about 15 s each.`;

function args() {
  const a = process.argv.slice(2);
  if (a.includes('--help') || a.includes('-h')) return { help: true };
  const opts = {};
  for (let i = 0; i < a.length; i += 2) {
    if (!['--only', '--part', '--java', '--wait'].includes(a[i])) throw new Error(`handandhearth-mutants: unknown option ${a[i]}\n${USAGE}`);
    if (!a[i + 1] || a[i + 1].startsWith('--')) throw new Error(`handandhearth-mutants: ${a[i]} needs a value\n${USAGE}`);
    opts[a[i].slice(2)] = a[i + 1];
  }
  if (opts.wait !== undefined && !(Number(opts.wait) >= 0)) throw new Error(`handandhearth-mutants: --wait is a number of minutes\n${USAGE}`);
  return opts;
}

// Every test of the mod, or those of one class.
function modTests(jdk, dir, mark, only) {
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${jdk.home.split(path.sep).join('/')}`, '-PsourceTree=unstamped', ':handandhearth:test', ...(only ? ['--tests', `*.${only}`] : [])];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[path.join(dir, 'gradlew.bat'), ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 });
  return { status: r.status, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  if (opts.help) return console.log(USAGE);
  const named = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  if (!named.length) throw new Error(`handandhearth-mutants: no mutant's name starts with "${opts.only}"`);
  const chosen = ofPart(named, opts.part);
  const stale = MUTANTS.filter((m) => fs.readFileSync(path.join(ROOT, 'suite', m.file), 'utf8').split(m.from).length !== 2);
  if (stale.length) throw new Error(`handandhearth-mutants: the text to replace is not in its file exactly once:\n${stale.map((m) => `  ${m.name} (${m.file})`).join('\n')}`);
  const jdk = findJdk(opts.java);
  const base = tempDir('handandhearth-mutants-');
  const dir = path.join(base, 'suite');
  let missed = 0;
  try {
    copySuite(path.join(ROOT, 'suite'), dir);
    const clean = withBuildSlot('handandhearth mutants', (mark) => modTests(jdk, dir, mark), { wait: opts.wait, keep: true });
    if (clean.status !== 0) {
      console.log(clean.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error("handandhearth-mutants: the clean copy's tests fail; fix them first");
    }
    console.log('handandhearth-mutants: the clean copy passes');
    const one = (m, mark) => {
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = modTests(jdk, dir, mark, m.expect);
      fs.writeFileSync(file, text);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) missed++;
      const why = r.status === 0 ? '; every test passed' : /error: /.test(r.out) ? '; it did not compile' : '';
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${caught ? '' : why})`);
    };
    for (const m of chosen) withBuildSlot('handandhearth mutants', (mark) => one(m, mark), { wait: opts.wait, keep: true });
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (missed) {
    console.log(`handandhearth-mutants: ${missed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`handandhearth-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

module.exports = { planted: { in: 'suite', faults: MUTANTS } }; // for tools/check-faults.js
if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(e.message);
    process.exit(e.exit || 2);
  }
}
