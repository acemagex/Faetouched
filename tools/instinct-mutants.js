#!/usr/bin/env node
// Instinct's mutants (#45; suite/instinct/README.md, "Tests"): proves that the plain tests catch each rule of the mind,
// the checker and the log that could break silently. One replacement each, which must occur exactly once, and the test
// class the mutant names must then fail. The clean code runs first and must pass.
//
//   node tools/instinct-mutants.js [--only <name prefix>] [--java <JDK folder>] [--jobs <n>]
//   node tools/instinct-mutants.js --clean     the clean run alone: the mind's plain tests in seconds, without Gradle
//
// The mind and its tests name no game class (ArchitectureTest), so nothing here needs Gradle or Minecraft: javac and
// JUnit's launcher from Gradle's own cache do it, a few mutants at a time in small Java processes. That takes a minute
// where a Gradle run for each took a quarter of an hour. Tests of the world layer (`world`, `wiring`) are Gradle's alone.

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const { findJdk } = require('./fixes.js');

const ROOT = path.resolve(__dirname, '..');

const C = 'dev/acemagex/instinct/core/';
const T = 'dev/acemagex/instinct/tool/';
const MIND = C + 'Mind.java';
const CHECK = C + 'Checker.java';
const WAY = 'dev/acemagex/instinct/way/';
const LINE = WAY + 'Line.java';
const SHARE = WAY + 'Share.java';
const BUDGET = WAY + 'Budget.java';
const FLIGHT = WAY + 'Flight.java';
const GROUP = C + 'group/Group.java';
const TURNS = C + 'group/Turns.java';
const PACK = C + 'group/Pack.java';
const LOOKS = C + 'group/Looks.java';

const MUTANTS = [
  // ---- the mind ----
  { name: 'a door is asked beyond a state that commits', file: MIND,
    from: 'if (tree.states.get(w.get(i)).commits) return w.subList(0, i + 1);', to: 'if (false) return w.subList(0, i + 1);', expect: 'MindTest' },
  { name: 'what lies around a move is not paused', file: MIND,
    from: 'final boolean p = !free.contains(k.state);', to: 'final boolean p = false;', expect: 'MindTest' },
  { name: 'a failed task leads nowhere', file: MIND,
    from: 'if (type == null) continue;', to: 'if (true) continue;', expect: 'AgreementTest' },
  { name: 'two changes in a tick', file: MIND,
    from: '            if (d != null) change(d);\n', to: '            if (d != null) {\n                change(d);\n                final Took again = door();\n                if (again != null) change(again);\n            }\n', expect: 'MindTest' },
  { name: 'facts are not rounded', file: MIND,
    from: 'if (v instanceof Number n) return Math.round(n.doubleValue() * 100) / 100.0;', to: 'if (v instanceof Number n) return n.doubleValue();', expect: 'MindTest' },
  { name: 'a refusal is logged every tick', file: MIND,
    from: 'if (!said.isEmpty() && !which.equals(refused))', to: 'if (!said.isEmpty())', expect: 'MindTest' },
  { name: 'the dice are not mulberry32', file: MIND,
    from: 'a = (a ^ (a >>> 15)) * (a | 1);', to: 'a = (a ^ (a >>> 16)) * (a | 1);', expect: 'MindTest' },
  { name: 'ticks since a state are not 0 within it', file: MIND,
    from: '            if (line().contains(s)) return 0.0;\n', to: '', expect: 'MindTest' },
  { name: 'one that comes back fresh keeps its memory', file: MIND,
    from: '        if (tree.fresh) return new Saved(null, Map.of(), Map.of(), Map.of(), seed, draws);\n', to: '', expect: 'TroubleTest' },
  { name: 'a reload forgets the rests', file: MIND,
    from: '        rests.keySet().retainAll(next.states.keySet());\n', to: '        rests.clear();\n', expect: 'MindTest' },
  { name: 'a reload before the first tick keeps a state that is gone', file: MIND,
    from: '            if (wanted != null) wanted = to;\n', to: '', expect: 'MindTest' },
  { name: 'a reload before the first tick changes the tree alone', file: MIND,
    from: '        final boolean running = at != null;\n', to: '        if (at == null) {\n            tree = next;\n            return;\n        }\n        final boolean running = at != null;\n', expect: 'MindTest' },
  { name: 'a memory of another kind is taken up', file: MIND,
    from: 'if (fits) memory.put(name, value);', to: 'memory.put(name, value);', expect: 'MindTest' },
  { name: 'a fact whose meaning changed keeps its value over a reload', file: MIND,
    from: 'if (facts.containsKey(k) && next.facts.get(k).equals(before.facts.get(k)) && sameKind(before, next, k)) facts.put(k, v);', to: 'if (facts.containsKey(k)) facts.put(k, v);', expect: 'MindTest' },
  { name: 'saved again before its first tick it forgets its state', file: MIND,
    from: 'ended ? null : at != null ? at : wanted;', to: 'at;', expect: 'MindTest' },
  { name: 'one that ended begins again', file: MIND,
    from: '        if (ended) return null;\n', to: '', expect: 'MindTest' },
  // ---- a host that throws or calls in, and files that change ----
  { name: 'what cannot fail and fails leaves it nowhere', file: MIND,
    from: 'tree.states.get(n).otherwiseAt == null ? anew(said) : ', to: '', expect: 'TroubleTest' },
  { name: 'an end from inside a change does not wait', file: MIND,
    from: '        if (busy) {\n            ending = true;\n            later.addFirst(() -> over(why));\n        } else whole(() -> over(why));\n', to: '        over(why);\n', expect: 'TroubleTest' },
  { name: 'tasks begin after the end', file: MIND,
    from: 'if (ending) break;', to: 'if (false) break;', expect: 'TroubleTest' },
  { name: 'a reload from inside a change does not wait', file: MIND,
    from: '        if (busy) later.add(() -> renew(next, why));\n        else whole(() -> renew(next, why));\n', to: '        renew(next, why);\n', expect: 'TroubleTest' },
  { name: 'what a host throws breaks the change off', file: MIND,
    from: '            if (thrown == null) thrown = ex;\n', to: '            if (true) throw ex;\n            if (thrown == null) thrown = ex;\n', expect: 'TroubleTest' },
  { name: 'what a host throws is swallowed', file: MIND,
    from: '            if (was != null) throw (RuntimeException) was;\n', to: '', expect: 'TroubleTest' },
  { name: 'a mind may be ticked from inside', file: MIND,
    from: 'if (busy) throw new IllegalStateException(', to: 'if (false) throw new IllegalStateException(', expect: 'TroubleTest' },
  { name: 'where it was loaded is remembered for ever', file: MIND,
    from: '            wanted = null;\n            change(first);\n', to: '            change(first);\n', expect: 'TroubleTest' },
  { name: 'a memory of another kind of thing is taken up', file: MIND,
    from: 'if (sameKind(before, next, k)) recall(k, v);', to: 'recall(k, v);', expect: 'TroubleTest' },
  { name: 'a fact declared anew keeps its value', file: MIND,
    from: '&& next.facts.get(k).equals(before.facts.get(k)) && sameKind(before, next, k))', to: '&& next.facts.get(k).equals(before.facts.get(k)))', expect: 'TroubleTest' },
  { name: 'one that comes back fresh is loaded as it was', file: MIND,
    from: '        if (tree.fresh) return e;\n', to: '', expect: 'TroubleTest' },
  { name: 'the clock is set twice over', file: MIND,
    from: '        final int by = tick - t;\n', to: '        final int by = tick;\n', expect: 'TroubleTest' },
  { name: 'states lie ten deep at most', file: MIND,
    from: 'i < tree.states.size(); i++', to: 'i < 9; i++', expect: 'TroubleTest' },
  // ---- facts read as they are asked for ----
  { name: 'a fact is read again for every door', file: MIND,
    from: 'readNow.add(name)) {', to: '(readNow.add(name) || true)) {', expect: 'SourceTest' },
  { name: 'a fact read is not rounded', file: MIND,
    from: 'facts.put(name, round(source.read(name)));', to: 'facts.put(name, source.read(name));', expect: 'SourceTest' },
  { name: 'a fact is read once in a life', file: MIND,
    from: '        t += ticks;\n        readNow.clear();\n', to: '        t += ticks;\n', expect: 'SourceTest' },
  { name: 'ticks left out do not count', file: MIND,
    from: '        t += ticks;\n', to: '        t++;\n', expect: 'SourceTest' },
  { name: 'a log begun mid-life plays as a new life', file: T + 'Stories.java',
    from: 'rows.size() > 1 && rows.get(1).startsWith(FROM) ?', to: 'rows.isEmpty() ?', expect: 'SourceTest' },
  { name: 'ask shows a fact never read as known', file: T + 'Stories.java',
    from: 'filter(n -> !known.containsKey(n) && ', to: 'filter(n -> known.isEmpty() && ', expect: 'SourceTest' },
  // ---- the checker ----
  { name: 'a memory may begin as another kind', file: CHECK,
    from: 'if (kinds.contains(is) && !fits)', to: 'if (false)', expect: 'TroubleTest' },
  { name: 'no answer to no_way is asked for', file: CHECK,
    from: 'a.contains("\'no_way\'"))) {', to: 'a.contains("\'no_way\'")) && false) {', expect: 'CheckerTest' },
  { name: 'no answer to a leap is asked for', file: CHECK,
    from: 'if (asked.stream().noneMatch(a -> a.contains(crossing + " == \'" + w + "\'")))', to: 'if (false)', expect: 'CheckerTest' },
  { name: 'a door never taken is let pass', file: CHECK,
    from: 'if (beaten) err(d.at,', to: 'if (false) err(d.at,', expect: 'CheckerTest' },
  { name: 'a state that could last for ever is let pass', file: CHECK,
    from: 'if (leaf && !c.stays && !ends && most == null) err(n,', to: 'if (false) err(n,', expect: 'CheckerTest' },
  { name: 'a state never left is let pass', file: CHECK,
    from: '&& !anytimeTakes(n)) {', to: '&& false) {', expect: 'CheckerTest' },
  { name: 'a clip with no length is let pass', file: CHECK,
    from: 'if (!whole) err(b0, "clips."', to: 'if (false) err(b0, "clips."', expect: 'CheckerTest' },
  { name: 'steep ground half said is let pass', file: CHECK,
    from: 'if (!whole) err(b0, "steep', to: 'if (false) err(b0, "steep', expect: 'CheckerTest' },
  { name: 'units are not compared', file: C + 'Expr.java',
    from: 'if (a.unit() != null && b.unit() != null && !a.unit().equals(b.unit())) {', to: 'if (false) {', expect: 'ExprTest' },
  { name: 'a key written twice is let pass', file: C + 'json/Json.java',
    from: 'if (o.containsKey(k)) twice.add(', to: 'if (false) twice.add(', expect: 'CheckerTest' },
  // ---- the log, the random run, the rule of the packages ----
  { name: 'a player named none is read back as nobody', file: T + 'Stories.java',
    from: '        if (s.length() >= 2 && s.startsWith("\'") && s.endsWith("\'")) return s.substring(1, s.length() - 1);\n', to: '', expect: 'StoriesTest' },
  { name: 'the random run bends no facts toward a door', file: T + 'Wild.java',
    from: 'if (e.at() != null && dice.draw() < 0.02) {', to: 'if (e.at() != null && dice.draw() < 0.0) {', expect: 'AgreementTest' },
  { name: 'the mind names a game class', file: MIND,
    from: 'public final class Mind {\n', to: 'public final class Mind {\n    static final String GAME = "net.minecraft.world.entity.Mob";\n', expect: 'ArchitectureTest' },
  // ---- a straight way ----
  { name: 'a straight way goes through walls', file: LINE,
    from: ' || !land.room(nx, ground, nz)) break;', to: ') break;', expect: 'LineTest' },
  { name: 'it is lifted by a step into a roof', file: LINE,
    from: 'if (ground > at + 0.01 && !land.room(nx - dx * go, ground, nz - dz * go)) break;', to: '', expect: 'LineTest' },
  { name: 'it forgets how high it is', file: LINE,
    from: '            at = ground;\n', to: '', expect: 'LineTest' },
  { name: 'stairs are steep only once it is on them', file: LINE,
    from: 'first = back[0];', to: 'first = far;', expect: 'LineTest' },
  { name: 'a short flight is steep too', file: LINE,
    from: 'if (Math.abs(at - back[1]) >= steep.rise())', to: 'if (Math.abs(at - back[1]) >= 2)', expect: 'LineTest' },
  { name: 'the climb before it is not told', file: LINE,
    from: 'if (b[0] <= steep.within() + 0.01) begins = b[1];', to: 'if (b[0] < 0) begins = b[1];', expect: 'LineTest' },
  { name: 'budget: a crowd takes more than the sum of a tick', file: BUDGET,
    from: 'if (spent >= most) return spent;', to: 'if (spent >= 2 * most) return spent;', expect: 'BudgetTest' },
  { name: 'budget: one look has all the time there is', file: BUDGET,
    from: 'Math.min((long) (turn * p.who.weight() * every), most - spent)', to: 'most - spent', expect: 'BudgetTest' },
  { name: 'budget: all weigh the same', file: BUDGET,
    from: 'turn * p.who.weight() * every', to: 'turn * every', expect: 'BudgetTest' },
  { name: 'budget: whoever is far off is not made to wait for the others', file: BUDGET,
    from: 'if ((far ? tick - p.had < every : every > 1) ||', to: 'if (tick - p.had < every && every > 1 ||', expect: 'BudgetTest' },
  { name: 'budget: whoever is far off has short turns', file: BUDGET,
    from: 'turn * p.who.weight() * every', to: 'turn * p.who.weight()', expect: 'BudgetTest' },
  { name: 'budget: whoever left still has turns', file: BUDGET,
    from: 'line.removeIf(p -> which.test(p.who));', to: 'line.removeIf(p -> false);', expect: 'BudgetTest' },
  { name: 'a crowd looks for its ways at once', file: SHARE,
    from: ' || left <= first.size()) {', to: ') {', expect: 'ShareTest' },
  { name: 'whoever asks first looks first, however long another waits', file: SHARE,
    from: 'while (first.size() < most && next.hasNext()) first.add(next.next());', to: '', expect: 'ShareTest' },
  { name: 'whoever asks no more is waited for', file: SHARE,
    from: '        waits.values().removeIf(asked -> asked < tick);\n', to: '', expect: 'ShareTest' },
  { name: 'a group takes the look of one that waits', file: SHARE,
    from: 'if (left <= first.size()) return false;', to: 'if (left <= 0) return false;', expect: 'ShareTest' },
  { name: 'thrown: whose game learns of it late is let off', file: FLIGHT,
    from: '(!flew || ++silent < 2)', to: '(++silent < 2)', expect: 'FlightTest' },
  { name: 'thrown: who slides is at rest', file: FLIGHT,
    from: 'grounded && gone < FAST && last < FAST ?', to: 'grounded ?', expect: 'FlightTest' },
  { name: 'thrown: a tick without word is a stop', file: FLIGHT,
    from: '(!flew || ++silent < 2)', to: '(!flew)', expect: 'FlightTest' },
  { name: 'thrown: a stop in the open is a blow', file: FLIGHT,
    from: 'stopsX && walls.before(true)', to: 'stopsX', expect: 'FlightTest' },
  { name: 'thrown: whoever slows is struck', file: FLIGHT,
    from: 'gone < went * LEFT', to: 'gone < went', expect: 'FlightTest' },
  { name: 'thrown: what is left along a wall hides the blow', file: FLIGHT,
    from: 'x.stops(alongX)', to: 'x.stops(gone)', expect: 'FlightTest' },
  { name: 'thrown: the step after a silent tick is one of a tick', file: FLIGHT,
    from: 'word ? silent + 1 : 1', to: '1', expect: 'FlightTest' },
  { name: 'thrown: a step of their own is a stop', file: FLIGHT,
    from: '(flew ? 0.01 : OWN)', to: '0.01', expect: 'FlightTest' },
  { name: 'thrown: the first word is one tick', file: FLIGHT,
    from: 'Math.min(gone, most)', to: 'gone', expect: 'FlightTest' },
  { name: 'thrown: a wall right before them does not hurt', file: FLIGHT,
    from: 'went = most;', to: 'went = 0;', expect: 'FlightTest' },
  { name: 'thrown: only a wall along x hurts', file: FLIGHT,
    from: ' || stopsZ && walls.before(false)', to: '', expect: 'FlightTest' },
  { name: 'thrown: whoever is put elsewhere is struck there', file: FLIGHT,
    from: '        if (all > TORN) return Now.RESTS;\n', to: '', expect: 'FlightTest' },
  { name: 'thrown: a wall that cuts a step short does not hurt', file: FLIGHT,
    from: ' || before > FAST && gone < before * LEFT_OF_TWO', to: '', expect: 'FlightTest' },
  { name: 'thrown: whoever slides to rest before a wall is struck', file: FLIGHT,
    from: 'before * LEFT_OF_TWO', to: 'before * LEFT', expect: 'FlightTest' },
  { name: 'thrown: one who stops in a step is watched no more', file: FLIGHT,
    from: ' && last < FAST ?', to: ' ?', expect: 'FlightTest' },
  { name: 'thrown: a crawl into a wall is a blow', file: FLIGHT,
    from: 'return went > FAST && ', to: 'return ', expect: 'FlightTest' },
  { name: 'thrown: being set down is a blow', file: FLIGHT,
    from: '        if (age <= SET_DOWN) return Now.FLIES;\n', to: '', expect: 'FlightTest' },
  { name: 'thrown: one is watched for ever', file: FLIGHT,
    from: '        if (++age > LASTS) return Now.RESTS;\n', to: '        age++;\n', expect: 'FlightTest' },
  // ---- creatures that hunt together ----
  { name: 'group: a begun turn may be taken', file: TURNS,
    from: 'if (x.blow < 0) waiting = x;', to: 'waiting = x;', expect: 'GroupTest' },
  { name: 'group: the nearer does not go first', file: TURNS,
    from: '.thenComparingDouble(Wish::gap)', to: '', expect: 'GroupTest' },
  { name: 'group: a worse wish goes before a best one that is too early', file: TURNS,
    from: 'if (count == 0 && now + w.attack().blowAt() < quietUntil) break;', to: '', expect: 'GroupTest' },
  { name: 'group: whoever fills the room goes again and again', file: TURNS,
    from: ' || who.equals(filledLast)', to: '', expect: 'GroupTest' },
  { name: 'group: others join while a hold goes on', file: TURNS,
    from: ' && !turns.containsKey(filled)', to: '', expect: 'GroupTest' },
  { name: 'group: a long hold earns no pause', file: TURNS,
    from: '(filled != null && now > lastBlow + lastGroup.pause.least() - lastGroup.between ? now : lastBlow)', to: 'lastBlow', expect: 'GroupTest' },
  { name: 'group: a hold as long as its pause earns none', file: TURNS,
    from: 'lastBlow + lastGroup.pause.least() - lastGroup.between ?', to: 'lastBlow + pause ?', expect: 'GroupTest' },
  { name: 'group: every attack that fills the room lengthens the pause', file: TURNS,
    from: 'filled != null && now > lastBlow + lastGroup.pause.least() - lastGroup.between ?', to: 'filled != null ?', expect: 'GroupTest' },
  { name: 'group: whoever lets a turn lapse has it again', file: TURNS,
    from: 'lapsed.containsKey(who) || ', to: '', expect: 'GroupTest' },
  { name: 'group: a turn that waits keeps its old score', file: TURNS,
    from: 'if (held != null && held.blow < 0 && fits(w)) held.wish = w;', to: '', expect: 'GroupTest' },
  { name: 'group: an attack broken off lets others join', file: TURNS,
    from: '            broken = true;\n', to: '', expect: 'GroupTest' },
  { name: 'group: a turn that waits outlives a break', file: TURNS,
    from: '            turns.values().removeIf(x -> x.blow < 0);\n', to: '', expect: 'GroupTest' },
  { name: 'group: an attack broken off earns no pause', file: TURNS,
    from: '        fell(t, Math.min(t.blow, now));', to: '', expect: 'GroupTest' },
  { name: 'group: an attack broken off counts when it would have hit', file: TURNS,
    from: 'Math.min(t.blow, now)', to: 't.blow', expect: 'GroupTest' },
  { name: 'group: a round may be joined after its end', file: TURNS,
    from: '            turns.values().removeIf(x -> x.blow < 0); // too late for this round\n', to: '', expect: 'GroupTest' },
  { name: 'group: one taken back still wishes', file: TURNS,
    from: '        wishes.remove(who);\n', to: '', expect: 'GroupTest' },
  { name: 'group: no attack begins in the pause', file: TURNS,
    from: 'if (blow < quietUntil) return false;', to: 'if (now < quietUntil) return false;', expect: 'GroupTest' },
  { name: 'group: blows on their way are not counted', file: TURNS,
    from: '        for (final Turn x : turns.values()) last = Math.max(last, x.blow);\n', to: '', expect: 'GroupTest' },
  { name: 'group: the last of two wishes counts', file: TURNS,
    from: '(a, b) -> BEST.compare(a, b) <= 0 ? a : b', to: '(a, b) -> b', expect: 'GroupTest' },
  { name: 'group: another prey keeps the old turns', file: PACK,
    from: '        turns = its;\n        cleared = null;', to: '        cleared = null;', expect: 'GroupTest' },
  { name: 'group: another prey leaves the old turns waiting', file: PACK,
    from: '        over();\n        turns = its;', to: '        turns = its;', expect: 'GroupTest' },
  { name: 'group: one with a prey of its own waits with the pack', file: PACK,
    from: '        m.own = its;', to: '', expect: 'GroupTest' },
  { name: 'group: one with a prey of its own keeps the pack waiting', file: PACK,
    from: '        turns(who).takeBack(who);\n        m.own', to: '        m.own', expect: 'GroupTest' },
  { name: 'group: a turn for one attack is one for all', file: PACK,
    from: 'return a != null && turns(who).given(who) == a;', to: 'return a != null && turns(who).mine(who);', expect: 'GroupTest' },
  { name: 'group: the first to join leads', file: PACK,
    from: 'if (leader == null || kind.equals(group.leads()) && !group.leads().equals(members.get(leader).kind)) leader = who;', to: 'if (leader == null) leader = who;', expect: 'GroupTest' },
  { name: 'group: any follows a leader that left', file: PACK,
    from: 'if (leader == null || m.kind.equals(group.leads()) && !members.get(leader).kind.equals(group.leads())) leader = m.id;', to: 'if (leader == null) leader = m.id;', expect: 'GroupTest' },
  { name: 'group: one that left strikes on', file: PACK,
    from: '        its.end(who);\n', to: '', expect: 'GroupTest' },
  { name: 'group: one that left wishes on', file: PACK,
    from: '        its.takeBack(who);\n        its.end', to: '        its.end', expect: 'GroupTest' },
  { name: 'group: one that left calls on', file: PACK,
    from: '        due.removeIf(d -> d.call().who().equals(who));\n', to: '', expect: 'GroupTest' },
  { name: 'group: a dead leader is answered', file: PACK,
    from: '        due.clear();\n        for (final Member m : members.values()) {\n            turns(m.id).takeBack(m.id);\n            partless(m);\n            call', to: '        for (final Member m : members.values()) {\n            turns(m.id).takeBack(m.id);\n            partless(m);\n            call', expect: 'GroupTest' },
  { name: 'group: the next leader is as angry', file: PACK,
    from: '            leaderHealth = 1;\n', to: '', expect: 'GroupTest' },
  { name: 'group: an attack has no points of its own', file: PACK,
    from: ' + a.points()', to: '', expect: 'GroupTest' },
  { name: 'group: a turn begins any attack', file: PACK,
    from: '!may(who, attack) || ', to: '', expect: 'GroupTest' },
  { name: 'group: an attack is silent', file: PACK,
    from: 'if (a.sound() != null) due.add', to: 'if (false) due.add', expect: 'GroupTest' },
  { name: 'group: whoever scatters strikes', file: PACK,
    from: 'if (a == null || scattering()) return;', to: 'if (a == null) return;', expect: 'GroupTest' },
  { name: 'group: the way is cleared late', file: PACK,
    from: '        return !Objects.equals(cleared, turns.alone());', to: '        return false;', expect: 'GroupTest' },
  { name: 'group: one steps aside on one side only', file: PACK,
    from: 'new double[] {side, -side}', to: 'new double[] {side}', expect: 'GroupTest' },
  { name: 'group: the way has no end', file: PACK,
    from: 'a >= 0 && a <= far + BEYOND && ', to: 'a >= 0 && ', expect: 'GroupTest' },
  { name: 'group: the way begins behind the leader', file: PACK,
    from: 'a >= 0 && a <= far', to: 'a <= far', expect: 'GroupTest' },
  { name: 'group: some are sent into the way', file: PACK,
    from: ' || lane != null && lane.has(stand(name, place))', to: '', expect: 'GroupTest' },
  { name: 'group: one cuts off in the way', file: PACK,
    from: 'lane != null && lane.has(at) || ', to: '', expect: 'GroupTest' },
  { name: 'group: the leader\'s side is one place wide', file: PACK,
    from: 'gap && side <= GAP', to: 'gap && side < GAP', expect: 'GroupTest' },
  { name: 'group: no part is kept', file: PACK,
    from: 'if (m.part == null || now - m.part.since() >= group.keepPart) return false;', to: 'if (true) return false;', expect: 'GroupTest' },
  { name: 'group: a part is kept for ever', file: PACK,
    from: 'if (m.part == null || now - m.part.since() >= group.keepPart) return false;', to: 'if (m.part == null) return false;', expect: 'GroupTest' },
  { name: 'group: a place that is shut is kept', file: PACK,
    from: '|| !mayTake(m, name, m.place)) return false;', to: '|| taken.containsKey(m.place)) return false;', expect: 'GroupTest' },
  { name: 'group: whoever circles stands still', file: PACK,
    from: 'if (mayTake(m, "circle", next)) p = next;', to: '', expect: 'GroupTest' },
  { name: 'group: whoever circles does not turn back', file: PACK,
    from: ') m.round = -m.round;', to: ') m.round = m.round;', expect: 'GroupTest' },
  { name: 'group: those further off stay there', file: PACK,
    from: '                if (p < 0) p = place(m, "circle", 0, RING);\n', to: '                if (p < 0 && m.place < RING) p = place(m, "circle", 0, RING);\n', expect: 'GroupTest' },
  { name: 'group: behind is any place', file: PACK,
    from: 'p -> l.before(p) < -0.1', to: 'p -> true', expect: 'GroupTest' },
  { name: 'group: behind is the lowest number', file: PACK,
    from: 'Comparator.comparingDouble((Integer p) -> l.before(p))', to: 'Comparator.comparingInt((Integer p) -> p)', expect: 'GroupTest' },
  { name: 'group: a striker keeps its part', file: PACK,
    from: ' || turns(m.id).striking(m.id)) partless(m);', to: ') partless(m);', expect: 'GroupTest' },
  { name: 'group: a striker scatters', file: PACK,
    from: 'scattering() && !turns(m.id).striking(m.id) ?', to: 'scattering() ?', expect: 'GroupTest' },
  { name: 'group: anyone cuts it off', file: PACK,
    from: '            near.sort(Comparator.comparingDouble((Member m) -> m.at.to(at)));\n', to: '', expect: 'GroupTest' },
  { name: 'group: the way to the leader is cut off', file: PACK,
    from: '> OPEN_SIDE) return null;', to: '> 2) return null;', expect: 'GroupTest' },
  { name: 'group: each cut-off is called over and over', file: PACK,
    from: 'if (!was) call', to: 'call', expect: 'GroupTest' },
  { name: 'group: the same one feints', file: PACK,
    from: '            order.sort(Comparator.comparingInt(m -> m.feinted));\n', to: '', expect: 'GroupTest' },
  { name: 'group: a feint springs into a wall', file: PACK,
    from: 'springs[place] = land.stands(stand(name, place));', to: 'springs[place] = true;', expect: 'GroupTest' },
  { name: 'group: a hunt is called twice', file: PACK,
    from: 'disorder || hunting || ', to: 'disorder || ', expect: 'GroupTest' },
  { name: 'group: a calm one keeps a place', file: PACK,
    from: ' || !m.hunts || ', to: ' || ', expect: 'GroupTest' },
  { name: 'group: one alone is sent to a place', file: PACK,
    from: 'members.size() < 2 || turns', to: 'turns', expect: 'GroupTest' },
  { name: 'group: one left alone keeps its part', file: PACK,
    from: 'if (members.size() == 1 && !disorder) partless', to: 'if (false) partless', expect: 'GroupTest' },
  { name: 'group: one steps aside as high as the prey', file: PACK,
    from: 'to == null && land.stands(m.id, s)', to: 'to == null && land.stands(s)', expect: 'GroupTest' },
  { name: 'group: one runs off as high as the prey', file: PACK,
    from: 'if (land.stands(m.id, s) && land.reaches(m.id, s)) return s;', to: 'if (land.stands(s) && land.reaches(m.id, s)) return s;', expect: 'GroupTest' },
  { name: 'group: a pack falls apart over and over', file: PACK,
    from: 'if (disorder) return; // it does not scatter anew', to: '', expect: 'GroupTest' },
  { name: 'group: a scattered pack looks for ever', file: PACK,
    from: '!scattering() && members.values()', to: 'members.isEmpty() && members.values()', expect: 'GroupTest' },
  { name: 'group: a scattered pack keeps its parts', file: PACK,
    from: '!scattering() && members.values().stream().allMatch(m -> m.part == null)', to: '!scattering()', expect: 'GroupTest' },
  { name: 'group: a hurried group waits like any', file: LOOKS,
    from: 'Comparator.comparing((Due<T> d) -> !d.hurried()).thenComparingInt(Due::last)', to: 'Comparator.comparingInt((Due<T> d) -> d.last())', expect: 'GroupTest' },
  { name: 'group: whoever looked last looks first', file: LOOKS,
    from: '.thenComparingInt(Due::last)', to: '.thenComparingInt(d -> -d.last())', expect: 'GroupTest' },
  { name: 'group: whoever calls the hunt itself is heard twice', file: PACK,
    from: 'if (!who.equals(caller) || now - called > HEARD) call(', to: 'call(', expect: 'GroupTest' },
  { name: 'group: whoever once called the hunt itself is not heard again', file: PACK,
    from: '!who.equals(caller) || now - called > HEARD', to: '!who.equals(caller)', expect: 'GroupTest' },
  { name: 'group: anyone\'s call stands for the leader\'s', file: PACK,
    from: '!who.equals(caller) || now - called > HEARD', to: 'now - called > HEARD', expect: 'GroupTest' },
  { name: 'group: any call stands for the hunt\'s', file: PACK,
    from: '        if (!name.equals("hunt")) return;\n', to: '', expect: 'GroupTest' },
  { name: 'group: another prey silences whoever has just called', file: PACK,
    from: 'due.removeIf(d -> !(called == now && d.call().who().equals(caller) && d.call().name().equals("hunt")));', to: 'due.clear();', expect: 'GroupTest' },
  { name: 'group: every group looks', file: LOOKS,
    from: '.limit(most)', to: '', expect: 'GroupTest' },
  { name: 'group: a blow falls a tick late', file: GROUP,
    from: 'blow = d.intValue();', to: 'blow = d.intValue() + 1;', expect: 'GroupTest' },
  { name: 'group: a mark beyond its clip', file: GROUP,
    from: ' && d <= ticks && d <= 1200', to: '', expect: 'GroupTest' },
  // ---- way-finding ----
  { name: 'way: a floor of what harms', file: WAY + 'Floors.java',
    from: 'if (c.roof == c.top || c.harm) continue;', to: 'if (c.roof == c.top) continue;', expect: 'FloorsTest' },
  { name: 'way: a thin post fills its block', file: WAY + 'Floors.java',
    from: 'if (box != null && !under(c.foot[i], x * BLOCK, z * BLOCK, box)) continue;', to: '', expect: 'SearchTest' },
  { name: 'way: land that is not loaded is a gap like any other', file: WAY + 'Floors.java',
    from: '                out.gone = true;\n', to: '', expect: 'SearchTest' },
  { name: 'way: a cube nobody gave is taken for air', file: WAY + 'Floors.java',
    from: '                out.wants = index;\n                return false;\n', to: '                continue;\n', expect: 'SearchTest' },
  { name: 'way: it names the mind', file: WAY + 'Floors.java',
    from: 'public final class Floors {\n', to: 'public final class Floors {\n    static final String MIND = "dev.acemagex.instinct.core.Mind";\n', expect: 'ArchitectureTest' },
  { name: 'way: a line is looked at only at its end', file: WAY + 'Sweep.java',
    from: 'if (!comes()) return Double.NaN;', to: 'if (!comes() && at > gap - 0.2) return Double.NaN;', expect: 'SearchTest' },
  { name: 'way: who hangs in the air may set out', file: WAY + 'Sweep.java',
    from: 'if (!under(ax, az, from + going.step, 2 * going.step,', to: 'if (!under(ax, az, from + going.step, 99 * going.step,', expect: 'SearchTest' },
  { name: 'way: a step up as high as it likes', file: WAY + 'Going.java',
    from: 'step = units(body.step);', to: 'step = units(body.step + 1);', expect: 'SearchTest' },
  { name: 'way: it wades twice as deep', file: WAY + 'Going.java',
    from: 'depth = units(water.deep);', to: 'depth = 2 * units(water.deep);', expect: 'SearchTest' },
  { name: 'way: it wades at its full pace', file: WAY + 'Going.java',
    from: 'return wet ? best * wadeShare : best;', to: 'return best;', expect: 'SearchTest' },
  { name: 'way: it runs up a steep slope', file: WAY + 'Going.java',
    from: '        if (isSteep) best = Math.min(best, steep);\n', to: '', expect: 'SearchTest' },
  { name: 'way: it runs under a low roof', file: WAY + 'Going.java',
    from: 'if (highs[i] <= room) best = speeds[i];', to: 'best = speeds[i];', expect: 'SearchTest' },
  { name: 'way: it steps off any edge', file: WAY + 'Ways.java',
    from: 'super("drop", false, false);\n            this.most = Going.units(most);', to: 'super("drop", false, false);\n            this.most = 4 * Going.units(most);', expect: 'SearchTest' },
  { name: 'way: it climbs through a ceiling', file: WAY + 'Ways.java',
    from: ' || !here.open(ground + here.going.low)', to: '', expect: 'SearchTest' },
  { name: 'way: it lets itself down through a wall', file: WAY + 'Ways.java',
    from: ' || !here.clear(px, pz, here.y, here.going.low)', to: '', expect: 'SearchTest' },
  { name: 'way: it leaps from a standstill', file: WAY + 'Ways.java',
    from: 'runs = here.runUp(dx[i] / gap[i], dz[i] / gap[i], run) ? 1 : -1;', to: 'runs = 1;', expect: 'SearchTest' },
  { name: 'way: it leaps through a roof', file: WAY + 'Ways.java',
    from: 'if (!here.free(mx, mz, height, high) || ', to: 'if (', expect: 'SearchTest' },
  { name: 'way: it treads on what harms', file: WAY + 'Here.java',
    from: ' || !harmed && (bad > high - 8 || hurts[d])', to: '', expect: 'SearchTest' },
  { name: 'way: leaps are looked for everywhere', file: WAY + 'Search.java',
    from: 'far = body.always;', to: 'far = true;', expect: 'SearchTest' },
  { name: 'way: no limb needs a foothold', file: WAY + 'Search.java',
    from: 'if (!holds(i, prev[i])) {', to: 'if (false) {', expect: 'SearchTest' },
  { name: 'way: a turn costs nothing', file: WAY + 'Search.java',
    from: 'return 90 * (1 - straight) / going.body.turn * going.body.turns;', to: 'return 0;', expect: 'SearchTest' },
  { name: 'way: too high is walled in', file: WAY + 'Search.java',
    from: 'return Math.hypot(ask.x1() - px, ask.z1() - pz) <= near + 1 && ', to: 'return false && ', expect: 'SearchTest' },
  { name: 'way: without a way it stays where it is', file: WAY + 'Search.java',
    from: '                best = i;\n', to: '', expect: 'SearchTest' },
  { name: 'way: what a place costs to look at is not counted', file: WAY + 'Search.java',
    from: 'left -= Math.max(1, (int) ((sweep.looks - before + READ - 1) / READ));', to: 'left--;', expect: 'SearchTest' },
  { name: 'way: it pulls all of the way so far straight at once', file: WAY + 'Search.java',
    from: 'SO_FAR = 12;', to: 'SO_FAR = 48;', expect: 'SearchTest' },
  { name: 'way: straight is better even if it is slower', file: WAY + 'Straight.java',
    from: ' && t <= until[tries] - until[from] + SLOWER', to: '', expect: 'SearchTest' },
  { name: 'way: a climb takes what its blocks take', file: WAY + 'Straight.java',
    from: ' : took[i]);', to: ' : far(i) / g.speed);', expect: 'SearchTest' },
  { name: 'way: it circles its mark', file: WAY + 'Follower.java',
    from: '            pace = Math.min(pace, gap * rad / (2 * Math.max(0.01, Math.sin(angle))));\n', to: '', expect: 'FollowerTest' },
  { name: 'way: it strays wide in a bend', file: WAY + 'Follower.java',
    from: '            pace = Math.min(pace, STRAYS * rad / Math.max(1e-4, 1 - Math.cos(angle)));\n', to: '', expect: 'FollowerTest' },
  { name: 'way: it sets out before it has turned', file: WAY + 'Follower.java',
    from: 'else if (Math.abs(want) <= TURNS) {', to: 'else if (Math.abs(want) <= 180) {', expect: 'FollowerTest' },
  { name: 'way: it leaves a corner too early', file: WAY + 'Follower.java',
    from: 'return straight(x, y, z, next.x(along + AHEAD), next.z(along + AHEAD), true) && level(next, along + AHEAD);', to: 'return true;', expect: 'FollowerTest' },
  { name: 'way: it turns off an edge', file: WAY + 'Follower.java',
    from: 'can = can && (shuffles || Math.abs(want) <= body.turn || goesOn(x, z, toX, toZ));', to: 'can = true;', expect: 'FollowerTest' },
  { name: 'way: held fast it pushes on', file: WAY + 'Follower.java',
    from: 'final boolean on = was - remains >= told * SHARE;', to: 'final boolean on = true;', expect: 'FollowerTest' },
  { name: 'way: it sees no wall in its way', file: WAY + 'Follower.java',
    from: 'if (wants < 0) cut = Math.max', to: 'if (false) cut = Math.max', expect: 'FollowerTest' },
  { name: 'way: it leaps where nothing is left to land on', file: WAY + 'Follower.java',
    from: '            if (!lands(leg)) return wants >= 0 ? waits() : asks(Why.CHANGED);\n', to: '', expect: 'FollowerTest' },
  { name: 'way: it learns only at the edge that it cannot land', file: WAY + 'Follower.java',
    from: 'if (!lands(l) && wants < 0) cut = l.far() + rest[i];', to: '', expect: 'FollowerTest' },
  { name: 'way: one floor is as good as another', file: WAY + 'Follower.java',
    from: ' && Math.abs(y - leg.ground(along)) <= going.step;', to: ';', expect: 'FollowerTest' },
  { name: 'way: it stoops for going slowly', file: WAY + 'Follower.java',
    from: ' || p.high() > fits.high()) fits = p;', to: ') fits = p;', expect: 'FollowerTest' },
  { name: 'way: it stands up before it has landed', file: WAY + 'Follower.java',
    from: '- Math.max(y, sweep.top / 16.0);', to: '- sweep.top / 16.0;', expect: 'FollowerTest' },
  { name: 'way: where nothing fits it stands up', file: WAY + 'Follower.java',
    from: 'if (p.high() < low.high()) low = p;', to: '', expect: 'FollowerTest' },
  { name: 'way: pushed aside it moves from where it is', file: WAY + 'Follower.java',
    from: 'if (aside <= THERE && Math.abs(', to: 'if (aside <= EARLY && Math.abs(', expect: 'FollowerTest' },
  { name: 'way: nobody looks where a thing begins in its block', file: WAY + 'Floors.java',
    from: '                    out.linesX |= 1 << (c.foot[i] & 255) | 1 << (c.foot[i] >> 16 & 255);\n', to: '', expect: 'FollowerTest' },
  { name: 'way: a floor deeper than was asked for counts', file: WAY + 'Floors.java',
    from: 'if (out.top < limit - down) {', to: 'if (false) {', expect: 'SearchTest' },
  { name: 'way: a floor that stands out of its cube is missed', file: WAY + 'Floors.java',
    from: '(limit - down - OVER - 1 >> 8)', to: '(limit - down - OVER >> 8)', expect: 'SearchTest' },
  { name: 'way: nobody gets out of what harms', file: WAY + 'Here.java',
    from: '|| !harmed && (', to: '|| (', expect: 'SearchTest' },
  { name: 'way: a wet end makes all of a line slow', file: WAY + 'Sweep.java',
    from: 'if (b - a + 1 >= SHORT) continue;', to: 'if (b - a + 1 >= 99 * SHORT) continue;', expect: 'SearchTest' },
  { name: 'way: it takes two steps up in one move', file: WAY + 'Sweep.java',
    from: 'if (y > reach) reaches = ', to: 'if (false) reaches = ', expect: 'FollowerTest' },
  { name: 'way: under a low roof nothing is pulled straight', file: WAY + 'Straight.java',
    from: 'Math.max(took[i], far(i) / g.speed(Floors.SKY, slow[i], ways[i] == g.wades))', to: 'far(i) / g.speed(Floors.SKY, slow[i], ways[i] == g.wades)', expect: 'SearchTest' },
  { name: 'way: a line may be as long as the land is', file: WAY + 'Straight.java',
    from: 'LONGEST = 64;', to: 'LONGEST = 6400;', expect: 'SearchTest' },
  { name: 'way: a place without footholds one way has none at all', file: WAY + 'Search.java',
    from: '                        cost[i] = Float.MAX_VALUE;\n', to: '', expect: 'SearchTest' },
  { name: 'way: a dear way hears what cuts short another place', file: WAY + 'Search.java',
    from: 'for (final Way w : going.near) here.ask(w); // also', to: 'if (!seen) for (final Way w : going.near) here.ask(w); // also', expect: 'SearchTest' },
  { name: 'way: it may be asked to come nearer than any place is', file: WAY + 'Search.java',
    from: 'near = Math.max(ask.near(), Math.hypot(', to: 'near = Math.min(ask.near(), Math.hypot(', expect: 'SearchTest' },
  { name: 'way: any end of a route is where it leads', file: WAY + 'Follower.java',
    from: 'return leads ? ends(x, feet, z) ? Now.THERE : asks(Why.LOST) : asks(Why.SHORT);', to: 'return leads ? Now.THERE : asks(Why.SHORT);', expect: 'FollowerTest' },
  { name: 'way: close to its end it is there, however high', file: WAY + 'Follower.java',
    from: 'ends(x, feet, z) ? THERE : HAIR)', to: 'true ? THERE : HAIR)', expect: 'FollowerTest' },
  { name: 'way: who turns is stuck', file: WAY + 'Follower.java',
    from: 'if (pace > 0 || turned < 1e-6) idle++;', to: 'idle++;', expect: 'FollowerTest' },
  { name: 'way: it waits for ever to face its move', file: WAY + 'Follower.java',
    from: '        if (nowhere()) return asks(Why.STUCK);\n        final double want', to: '        final double want', expect: 'FollowerTest' },
  { name: 'way: nowhere is as good as anywhere', file: WAY + 'Follower.java',
    from: '        if (!Double.isFinite(x + y + z + looks)) return asks(Why.LOST);\n', to: '', expect: 'FollowerTest' },
  { name: 'way: its turn takes it where it cannot go on', file: WAY + 'Follower.java',
    from: ' || goesOn(x, z, toX, toZ));', to: ' || true);', expect: 'FollowerTest' },
  { name: 'way: a missing cube is the end of its route', file: WAY + 'Follower.java',
    from: '        return idle > NOWHERE ? asks(Why.STUCK) : Now.GOES;', to: '        return asks(Why.STUCK);', expect: 'FollowerTest' },
  { name: 'journey: it waits for the answer however long that takes', file: WAY + 'Journey.java',
    from: 'ticks - begun >= SOON', to: 'ticks - begun >= 4000', expect: 'JourneyTest' },
  { name: 'journey: on a guess it goes down an edge', file: WAY + 'Journey.java',
    from: '            if (!l.way().foot) break;\n', to: '', expect: 'JourneyTest' },
  { name: 'journey: its trail is noted without its bends', file: WAY + 'Journey.java',
    from: '< BENDS * far)', to: '< 99 * far)', expect: 'JourneyTest' },
  { name: 'journey: it takes up the answer as if it still stood where it asked', file: WAY + 'Journey.java',
    from: 'z - asked.z0()) > Follower.THERE', to: 'z - asked.z0()) > 99', expect: 'JourneyTest' },
  { name: 'journey: with no way there it looks on and on', file: WAY + 'Journey.java',
    from: '        again = ticks + wait;\n', to: '        again = ticks;\n', expect: 'JourneyTest' },
  { name: 'journey: a goal elsewhere does not end the wait', file: WAY + 'Journey.java',
    from: 'since >= VAIN && moved(goal, asked) >= ELSEWHERE || ', to: '', expect: 'JourneyTest' },
  { name: 'journey: a goal that goes on is looked for in every tick', file: WAY + 'Journey.java',
    from: 'last ? LAST : Math.max(LAST, EVERY * 2 * (1 - body.eager)))) return false;', to: '1)) return false;', expect: 'JourneyTest' },
  { name: 'journey: held fast it tries for ever', file: WAY + 'Journey.java',
    from: 'if (fails < FAILS)', to: 'if (fails > 0)', expect: 'JourneyTest' },
  { name: 'journey: what slows it makes it stuck', file: WAY + 'Journey.java',
    from: 'follower.tick(x, y, z, looks, able)', to: 'follower.tick(x, y, z, looks)', expect: 'JourneyTest' },
  { name: 'journey: it stands while it looks anew', file: WAY + 'Journey.java',
    from: '        look = looker.look(asked, x, y, z);\n', to: '        look = looker.look(asked, x, y, z);\n        follower = null;\n', expect: 'JourneyTest' },
  { name: 'journey: it goes over to its way through what is between', file: WAY + 'Joins.java',
    from: 'return !Double.isNaN(t);', to: 'return true;', expect: 'JourneyTest' },
  { name: 'journey: it finds back only straight', file: WAY + 'Joins.java',
    from: 'if (to < 0) return null;', to: 'if (true) return null;', expect: 'JourneyTest' },
  { name: 'journey: a corner ahead is not told', file: WAY + 'Follower.java',
    from: 'if (i > at && gone <= far && bends(', to: 'if (i > at && gone < 0 && bends(', expect: 'JourneyTest' },
  { name: 'journey: a goal on the move keeps it behind what no map knows', file: WAY + 'Journey.java',
    from: 'since < HELD', to: 'since < 0', expect: 'JourneyTest' },
  { name: 'journey: who falls off where it was there stays below', file: WAY + 'Journey.java',
    from: ' && Math.abs(y - thereY) < STAYS', to: '', expect: 'JourneyTest' },
  { name: 'journey: held fast it looks as often as ever', file: WAY + 'Journey.java',
    from: 'if (end == Route.Why.NONE && Math.hypot(x - to.x0(), z - to.z0()) > SAME) wait = 0;', to: 'wait = 0;', expect: 'JourneyTest' },
  { name: 'journey: a goal that moved is looked for anew', file: WAY + 'Journey.java',
    from: 'if (stands && able > 0) keepsUp(', to: 'if (stands && able > 99) keepsUp(', expect: 'JourneyTest' },
  { name: 'journey: the end of its way is looked for from where it is', file: WAY + 'Journey.java',
    from: 'tailAsk = ask(last.x1(), last.y1(), last.z1(), goal, Math.min(SHORT, body.search));', to: 'tailAsk = ask(x, y, z, goal, Math.min(SHORT, body.search));', expect: 'JourneyTest' },
  { name: 'journey: after a short look it does not know the land it is on', file: WAY + 'Journey.java',
    from: '        knows(l, over.land());\n', to: '', expect: 'JourneyTest' },
  { name: 'journey: led about it keeps to the long way', file: WAY + 'Journey.java',
    from: ' || longer(x, z, goal);', to: ';', expect: 'JourneyTest' },
  { name: 'journey: it goes to and fro between two ways', file: WAY + 'Journey.java',
    from: 'if (leads && legs.stream()', to: 'if (false && legs.stream()', expect: 'JourneyTest' },
  { name: 'journey: how eager it is changes nothing', file: WAY + 'Journey.java',
    from: 'MOVES_FAR * 2 * (1 - body.eager) * left', to: 'MOVES_FAR * left', expect: 'JourneyTest' },
  { name: 'journey: it looks as far as any other', file: WAY + 'Journey.java',
    from: 'asked = ask(x, y, z, goal, body.search);', to: 'asked = ask(x, y, z, goal, 20000);', expect: 'JourneyTest' },
  { name: 'journey: its way is taken along through what is between', file: WAY + 'Mends.java',
    from: 'if (Double.isNaN(t) || ', to: 'if (', expect: 'JourneyTest' },
  { name: 'journey: it leaves its way at its end only', file: WAY + 'Mends.java',
    from: 'while (best - shut > 1 && ', to: 'while (false && ', expect: 'JourneyTest' },
  { name: 'journey: a goal that comes nearer hides that it is stuck', file: WAY + 'Follower.java',
    from: '        was += more;\n', to: '', expect: 'JourneyTest' },
  { name: 'way: a straight way is looked for place by place', file: WAY + 'Search.java',
    from: 'if (straight()) return;', to: '', expect: 'SearchTest' },
  { name: 'way: precision changes nothing', file: WAY + 'Search.java',
    from: '(float) (1 + HASTE * (1 - ask.precision()))', to: '1', expect: 'SearchTest' },
  { name: 'way: places are looked at again and again', file: WAY + 'Search.java',
    from: '        if ((mark[n] & (SEEN | FIRM)) == (SEEN | FIRM)) return;\n', to: '', expect: 'SearchTest' },
  { name: 'journey: a short look that finds nothing is the last word', file: WAY + 'Journey.java',
    from: 'if (small && ', to: 'if (false && ', expect: 'JourneyTest' },
  { name: 'journey: it goes on looking for the end of a way that is cut', file: WAY + 'Journey.java',
    from: 'if (tail && follower != null && follower.cut()) drops();', to: '', expect: 'JourneyTest' },
  { name: 'journey: with all precision a hair is too long', file: WAY + 'Mends.java',
    from: ' + 1e-6) return false;', to: ') return false;', expect: 'JourneyTest' },
  { name: 'journey: its way is taken along however long that takes', file: WAY + 'Mends.java',
    from: ' || t > slower * far / sweep.going.speed + 1e-6', to: '', expect: 'JourneyTest' },
  { name: 'journey: turned at every step it forgets what it came on', file: WAY + 'Follower.java',
    from: '        if (leg() != null) remains = Math.hypot(leg().x1() - x, leg().z1() - z) + rest[at];\n', to: '', expect: 'JourneyTest' },
  { name: 'journey: one who keeps ahead makes it stuck', file: WAY + 'Follower.java',
    from: '        nearest += more; // the first of all is beyond all sums\n', to: '', expect: 'JourneyTest' },
  { name: 'journey: it steps aside once for a goal that goes on', file: WAY + 'Follower.java',
    from: ' // the first of all is beyond all sums\n        helped += more;\n', to: '\n', expect: 'JourneyTest' },
  { name: 'way: straight there however long that takes', file: WAY + 'Search.java',
    from: ' || t > slower(ask.precision()) * far / going.speed + 1e-6', to: '', expect: 'SearchTest' },
  { name: 'way: a step may lead out of its area', file: WAY + 'Search.java',
    from: '(says & NEAR) == 0 && (sweep.inside', to: 'false && (sweep.inside', expect: 'SearchTest' },
  { name: 'way: beside the edge it is shut in', file: WAY + 'Search.java',
    from: '(says & NEAR) == 0 && (sweep.inside', to: '(says & WELL) == 0 && (sweep.inside', expect: 'SearchTest' },
  { name: 'way: beside the edge it goes as anywhere', file: WAY + 'Search.java',
    from: 'BESIDE = 8;', to: 'BESIDE = 1;', expect: 'SearchTest' },
  { name: 'way: it keeps to its area right up to the edge', file: WAY + 'Going.java',
    from: 'INSIDE = 2;', to: 'INSIDE = 0;', expect: 'SearchTest' },
  { name: 'way: one who comes in is held outside', file: WAY + 'Search.java',
    from: ' : (mark[from] & NEAR) != 0);', to: ' : true);', expect: 'SearchTest' },
  { name: 'way: for a goal outside its area it looks all over it', file: WAY + 'Search.java',
    from: 'if (in && none && ', to: 'if (false && ', expect: 'SearchTest' },
  { name: 'way: it gives up at the edge though one place more would do', file: WAY + 'Search.java',
    from: 'if (in && none && ', to: 'if (in && ', expect: 'SearchTest' },
  { name: 'way: kept in, it says, before it is near the edge', file: WAY + 'Search.java',
    from: 'final boolean kept = most < ask.most();', to: 'final boolean kept = none;', expect: 'SearchTest' },
  { name: 'way: a line leads over a hill that rises out of its area', file: WAY + 'Sweep.java',
    from: 'else if (in && strays(', to: 'else if (false && strays(', expect: 'SearchTest' },
  { name: 'way: a step toward home that lifts it over the edge is none', file: WAY + 'Area.java',
    from: '(left < -most || Math.hypot(px - x, pz - z) > Math.hypot(fromX - x, fromZ - z));', to: 'most > 0;', expect: 'SearchTest' },
  { name: 'way: toward home it goes over any hill', file: WAY + 'Area.java',
    from: 'left < -most || ', to: '', expect: 'SearchTest' },
  { name: 'way: level first and then up, it goes over the edge', file: WAY + 'Here.java',
    from: 'final double least = Math.min(y, to[d]) / 16.0;', to: 'final double least = to[d] / 16.0;', expect: 'SearchTest' },
  { name: 'way: straight there it goes beyond its area', file: WAY + 'Search.java',
    from: '        if (area != null && !area.holds(toX, sweep.y / 16.0, toZ)) return false;\n', to: '', expect: 'SearchTest' },
  { name: 'way: from outside it goes to a goal outside', file: WAY + 'Search.java',
    from: 'final boolean in = area == null || (mark[i] & WELL) != 0;', to: 'final boolean in = true;', expect: 'SearchTest' },
  { name: 'way: a step lifts it over the edge', file: WAY + 'Here.java',
    from: 'if ((beside || low) && strays(d)) return;', to: 'if ((beside || low) && !asked.foot && strays(d)) return;', expect: 'SearchTest' },
  { name: 'way: a step across a corner leads over the edge', file: WAY + 'Here.java',
    from: 'if ((beside || low) && strays(d)) return;', to: 'if ((beside || low) && (d & 1) == 0 && strays(d)) return;', expect: 'SearchTest' },
  { name: 'way: beside the edge every step that might leave it does', file: WAY + 'Here.java',
    from: 'return Double.isNaN(sweep.go(mx, mz, y, px, pz, false));', to: 'return true;', expect: 'SearchTest' },
  { name: 'way: from just outside it goes in and out again at one step', file: WAY + 'Here.java',
    from: 'beside = Math.abs(left) <', to: 'beside = in && left <', expect: 'SearchTest' },
  { name: 'way: where a step lifted it over the edge it goes anywhere', file: WAY + 'Search.java',
    from: 'sweep.inside = edge != null && ', to: 'sweep.inside = false && ', expect: 'SearchTest' },
  { name: 'way: a step toward home that ends a hand outside is none', file: WAY + 'Search.java',
    from: 'sweep.inside ? sweep.strays(', to: 'sweep.inside ? true || sweep.strays(', expect: 'SearchTest' },
  { name: 'way: from where it was lifted a step leads out', file: WAY + 'Sweep.java',
    from: 'boolean in = inside || edge', to: 'boolean in = edge', expect: 'SearchTest' },
  { name: 'way: from where it was lifted it falls out', file: WAY + 'Here.java',
    from: 'in = sweep.inside || left >= 0;', to: 'in = left >= 0;', expect: 'SearchTest' },
  { name: 'way: with no way there it goes out by one step', file: WAY + 'Search.java',
    from: 'if (sweep.inside && (mark[best] & NEAR) == 0)', to: 'if (false && (mark[best] & NEAR) == 0)', expect: 'SearchTest' },
  { name: 'way: it falls off a ledge over the edge', file: WAY + 'Here.java',
    from: 'if (!asked.foot) return leaves(mx, mz, px, over[d], pz);', to: 'if (!asked.foot) return false;', expect: 'SearchTest' },
  { name: 'way: it lets itself down over the edge', file: WAY + 'Ways.java',
    from: ' || here.leaves(here.middle(here.x), here.middle(here.z), here.middle(px), here.y, here.middle(pz))) continue;', to: ') continue;', expect: 'SearchTest' },
  { name: 'way: a leap goes over the edge', file: WAY + 'Ways.java',
    from: ' || here.leaves(wasX, wasZ, mx, height, mz)) return false;', to: ') return false;', expect: 'SearchTest' },
  { name: 'way: a line that came in leads out again', file: WAY + 'Sweep.java',
    from: 'if (edge.near(px, y / 16.0, pz)) in = true;', to: 'if (edge.near(px, y / 16.0, pz)) came = here;', expect: 'SearchTest' },
  { name: 'journey: it swings out over the edge', file: WAY + 'Follower.java',
    from: 'ask.pace(), ask.area()); // it leaves its way by a little', to: 'ask.pace()); // it leaves its way by a little', expect: 'JourneyTest' },
  // ---- the floor of an area ----
  { name: 'floor: a step may lead under it', file: WAY + 'Search.java',
    from: '(says & ABOVE) == 0 && (mark[from] & ABOVE) != 0 && (sweep.inside || (mark[from] & NEAR) != 0);', to: 'false;', expect: 'AreaFloorTest' },
  { name: 'floor: a line leads through it', file: WAY + 'Sweep.java',
    from: 'else if (above) {', to: 'else if (false) {', expect: 'AreaFloorTest' },
  { name: 'floor: it goes right down to it', file: WAY + 'Search.java',
    from: 'if (answer == (NEAR | ABOVE) && area.holds(', to: 'if (answer == (NEAR | ABOVE) && edge.holds(', expect: 'AreaFloorTest' },
  { name: 'floor: for a goal under it it looks all over its land', file: WAY + 'Search.java',
    from: ' && area.lets(px + off, ask.y1(), pz + off, LEVEL, sweep.hint)', to: '', expect: 'AreaFloorTest' },
  { name: 'floor: into a cliff it goes till the open ground counts no more', file: WAY + 'Area.java',
    from: 'beneath ? round + blocks : round - blocks', to: 'beneath ? round + blocks : round', expect: 'AreaFloorTest' },
  { name: 'floor: beneath a valley it goes till that counts', file: WAY + 'Area.java',
    from: 'beneath ? round + blocks : round - blocks', to: 'beneath ? round : round - blocks', expect: 'AreaFloorTest' },
  { name: 'floor: one that lives beneath comes up to the top', file: WAY + 'Area.java',
    from: 'land.reaches(px, pz, round, top, hint) != 1', to: 'true', expect: 'AreaFloorTest' },
  { name: 'floor: of land that was kept the lowest is not known', file: WAY + 'Surface.java',
    from: '        for (final int h : heights) least = Math.min(least, h);\n', to: '', expect: 'AreaFloorTest' },
  { name: 'floor: land that is not read cuts off what lies on it', file: WAY + 'Surface.java',
    from: 'return read ? 0 : -1;', to: 'return 0;', expect: 'AreaFloorTest' },
  { name: 'floor: whoever has read other land is told what others know', file: WAY + 'Going.java',
    from: 'edge == null ? 0 : edge.unread());', to: '0);', expect: 'ReachTest' },
  { name: 'floor: land read while it looks is not thought of', file: WAY + 'Search.java',
    from: ' && (edge == null || edge.unread() == unread)', to: '', expect: 'ReachTest' },
  { name: 'floor: one that was called in is told nothing', file: WAY + 'Surface.java',
    from: 'o == this || o instanceof Surface s && ', to: 'o == this || false && o instanceof Surface s && ', expect: 'ReachTest' },
  { name: 'floor: straight there it goes right down to it', file: WAY + 'Search.java',
    from: 'if (area != null && !area.holds(toX, sweep.y / 16.0, toZ)) return false;', to: 'if (area != null && !area.near(toX, sweep.y / 16.0, toZ)) return false;', expect: 'AreaFloorTest' },
  { name: 'floor: from under it no line leads up', file: WAY + 'Sweep.java',
    from: 'boolean above = in && edge.lets(', to: 'boolean above = edge != null || false && edge.lets(', expect: 'AreaFloorTest' },
  { name: 'floor: near to it a step leads through where it must not be', file: WAY + 'Here.java',
    from: 'low = sweep.edge != null &&', to: 'low = false &&', expect: 'AreaFloorTest' },
  { name: 'floor: near to it only the edge is looked at', file: WAY + 'Here.java',
    from: 'if (whole && (!low || same(Math.min(y, to[d]), over[d]))) return false;', to: 'if (whole) return false;', expect: 'AreaFloorTest' },
  { name: 'floor: of all that a step touches only its middle is asked for', file: WAY + 'Area.java',
    from: 'land.reaches(px, pz, round - step, least + deep, hint)', to: 'land.reaches(px, pz, round, least + deep, hint)', expect: 'AreaFloorTest' },
  { name: 'floor: from under it a step leads in and out again', file: WAY + 'Area.java',
    from: 'land.reaches(px, pz, round + step, most + deep, hint) != 1', to: 'land.reaches(px, pz, round + step, least + deep, hint) != 1', expect: 'AreaFloorTest' },
  { name: 'floor: the height that answered last answers for every place', file: WAY + 'Surface.java',
    from: 'if (hint.height <= height && (', to: 'if (hint.height <= height && 0 * (', expect: 'AreaFloorTest' },
  { name: 'floor: far outside it counts as one that has been above it', file: WAY + 'Search.java',
    from: '(mark[from] & ABOVE) != 0 && (sweep.inside || (mark[from] & NEAR) != 0);', to: '(mark[from] & ABOVE) != 0;', expect: 'AreaFloorTest' },
  { name: 'floor: lifted over the edge it goes on under it', file: WAY + 'Search.java',
    from: '(mark[from] & ABOVE) != 0 && (sweep.inside || (mark[from] & NEAR) != 0);', to: '(mark[from] & ABOVE) != 0 && (mark[from] & NEAR) != 0;', expect: 'AreaFloorTest' },
  { name: 'floor: a line that begins far outside counts as one from above it', file: WAY + 'Sweep.java',
    from: 'boolean above = in && edge.lets(', to: 'boolean above = edge != null && edge.lets(', expect: 'AreaFloorTest' },
  { name: 'floor: on a line outside the edge it holds too', file: WAY + 'Sweep.java',
    from: 'above |= in;', to: 'above = true;', expect: 'AreaFloorTest' },
  { name: 'floor: a goal just under it is one that it cannot come to', file: WAY + 'Search.java',
    from: ' && area.lets(px + off, ask.y1(), pz + off, LEVEL, sweep.hint)', to: ' && area.lets(px + off, ask.y1(), pz + off, 0, sweep.hint)', expect: 'AreaFloorTest' },
  { name: 'floor: beneath, a goal just over the top is one that it cannot come to', file: WAY + 'Area.java',
    from: 'final double top = py - within + free;', to: 'final double top = py + free;', expect: 'AreaFloorTest' },
  { name: 'floor: of land that it reads itself the lowest is not known', file: WAY + 'Surface.java',
    from: '            for (final int h : read) least = Math.min(least, h);\n', to: '', expect: 'AreaFloorTest' },
  { name: 'floor: other land that is read as far is taken for the same', file: WAY + 'Surface.java',
    from: ' && Arrays.equals(heights, s.heights);', to: ';', expect: 'ReachTest' },
  { name: 'floor: told of land it ends beside it', file: WAY + 'Search.java',
    from: 'off >= nearestOff || area != null && !area.holds(', to: 'off >= nearestOff || area != null && !edge.holds(', expect: 'ReachTest' },
  { name: 'floor: it is told by the land that was read as it was called', file: WAY + 'Scout.java',
    from: '        if (kind != null) kind = search.kind();\n', to: '', expect: 'ReachTest' },
  { name: 'journey: its way is taken along right down to its floor', file: WAY + 'Mends.java',
    from: '!sweep.going.area.holds(toX, ', to: '!sweep.going.area.near(toX, ', expect: 'JourneyTest' },
  { name: 'journey: under its floor it waits there for a goal it cannot come to', file: WAY + 'Journey.java',
    from: 'if (goal.area != null && !goal.area.holds(x, y, z) && ', to: 'if (goal.area != null && !goal.area.near(x, y, z) && ', expect: 'JourneyTest' },
  // ---- what searches that found nothing leave for the next ----
  { name: 'reach: what a vain search learnt is not kept', file: WAY + 'Search.java',
    from: 'final Reach.Kind kind = whole && land.changes == changes && (edge == null || edge.unread() == unread) ? kind() : null;', to: 'final Reach.Kind kind = null;', expect: 'ReachTest' },
  { name: 'reach: a search that broke off at its last place leaves what it saw', file: WAY + 'Search.java',
    from: 'whole = waiting == 0 && !kept', to: 'whole = !kept', expect: 'ReachTest' },
  { name: 'reach: land that changed while it was looked at is kept', file: WAY + 'Search.java',
    from: 'whole && land.changes == changes', to: 'whole', expect: 'ReachTest' },
  { name: 'reach: from outside its area it leaves what those inside may not do', file: WAY + 'Search.java',
    from: 'return among ? going.kind() : null;', to: 'return going.kind();', expect: 'ReachTest' },
  { name: 'reach: told of land, it goes to the nearest place though its goal can be reached', file: WAY + 'Search.java',
    from: '            if (there) {\n                on = known;\n                known = null;\n                return;\n            }\n', to: '', expect: 'ReachTest' },
  { name: 'reach: told of land, it ends beside the edge of its area', file: WAY + 'Search.java',
    from: ' || area != null && !area.holds(here.middle(px), py / 16.0, here.middle(pz), sweep.hint)) continue;', to: ') continue;', expect: 'ReachTest' },
  { name: 'reach: told of land where it does not stand, it goes by that', file: WAY + 'Search.java',
    from: 'if (through == 0 && !known.holds(x(first), y(first), z(first))) {', to: 'if (false) {', expect: 'ReachTest' },
  { name: 'reach: told of land, it says that it found a way', file: WAY + 'Search.java',
    from: 'begins(i, aims ? says(aimX, py, aimZ, knew) : Route.Why.NONE);', to: 'begins(i, Route.Why.NONE);', expect: 'ReachTest' },
  { name: 'reach: told of land, its map stays as small as it was', file: WAY + 'Search.java',
    from: '        land.grow(known.land); // the way there may lead over land that its own map did not hold\n', to: '', expect: 'ReachTest' },
  { name: 'reach: told of land in the middle of its look, it takes places for seen that it has not seen', file: WAY + 'Search.java',
    from: 'mark[n] = (byte) (says & ALL); // it may have begun anew', to: 'mark[n] |= (byte) (says & ALL);', expect: 'ReachTest' },
  { name: 'reach: told of land in the middle of its look, it forgets how many places it saw', file: WAY + 'Search.java',
    from: 'sum(), ++looked);', to: 'sum(), looked = 1);', expect: 'ReachTest' },
  { name: 'reach: a map that grows loses its cubes', file: WAY + 'Floors.java',
    from: '            cubes[index(x, y, z)] = cube;\n            return true;\n', to: '            return true;\n', expect: 'ReachTest' },
  { name: 'reach: one that falls deeper is told what others know', file: WAY + 'Going.java',
    from: 'new Reach.Kind(body.wide, low, step, wade, drop,', to: 'new Reach.Kind(body.wide, low, step, wade, 0,', expect: 'ReachTest' },
  { name: 'reach: one that climbs is told what others know', file: WAY + 'Going.java',
    from: 'for (final Way w : near) if (!(w instanceof Ways.Walk || w instanceof Ways.Wade || w instanceof Ways.Drop)) return null;', to: '', expect: 'ReachTest' },
  { name: 'reach: one that keeps to another area is told what others know', file: WAY + 'Going.java',
    from: 'body.limbs, edge, edge == null', to: 'body.limbs, null, edge == null', expect: 'ReachTest' },
  { name: 'reach: of one that leaps only toward its goal something is kept', file: WAY + 'Going.java',
    from: '        if (!dear.isEmpty()) return null;\n', to: '', expect: 'ReachTest' },
  { name: 'reach: whoever sees farther is told that the land ends', file: WAY + 'Reach.java',
    from: '&& !(cut[4] && map.z0 < land.z0) && !(cut[5] && map.z0 + map.deep > land.z0 + land.deep)', to: '', expect: 'ReachTest' },
  { name: 'reach: what is known outlasts the land', file: WAY + 'Reaches.java',
    from: '                if (!k.reach.lasts(land)) {', to: '                if (false) {', expect: 'ReachTest' },
  { name: 'reach: what is known is kept for good', file: WAY + 'Reaches.java',
    from: 'return now - used > KEPT || !reach', to: 'return !reach', expect: 'ReachTest' },
  { name: 'reach: each look over the same land is kept beside the last', file: WAY + 'Reaches.java',
    from: '        all.removeIf(k -> reach.over(k.reach));\n', to: '', expect: 'ReachTest' },
  { name: 'reach: of a pack that asks at once all look', file: WAY + 'Scout.java',
    from: 'return leader != null && leader.search != null;', to: 'return false;', expect: 'ReachTest' },
  { name: 'reach: whoever waited does not hear what was learnt', file: WAY + 'Scout.java',
    from: '(heard < 0 || told) && ', to: 'heard < 0 && ', expect: 'ReachTest' },
  { name: 'reach: one waits for another that was stopped', file: WAY + 'Scout.java',
    from: 'return leader != null && leader.search != null;', to: 'return leader != null;', expect: 'ReachTest' },
  { name: 'reach: one waits for another that has no turn', file: WAY + 'Scout.java',
    from: 'reaches.now() - had <= WITHIN && ', to: '', expect: 'ReachTest' },
  { name: 'reach: one waits for another over other land', file: WAY + 'Scout.java',
    from: ' && search.meets(other.search)', to: '', expect: 'ReachTest' },
  { name: 'reach: a line in which all wait never ends its tick', file: BUDGET,
    from: ' || every <= 1 && p.who.waits()) {', to: ') {', expect: 'BudgetTest' },
  { name: 'reach: it does not know that its map ended at the least x', file: WAY + 'Reach.java',
    from: 'cut[0] |= x(i) - back < kx;', to: '', expect: 'ReachTest' },
  { name: 'reach: it does not know that its map ended at the greatest x', file: WAY + 'Reach.java',
    from: 'cut[1] |= x(i) - cells / 2 + cells + feet >= kx + land.wide * Floors.BLOCK;', to: '', expect: 'ReachTest' },
  { name: 'reach: it does not know that its map ended at the least y', file: WAY + 'Reach.java',
    from: 'cut[2] |= y(i) - down < ky;', to: '', expect: 'ReachTest' },
  { name: 'reach: it does not know that its map ended at the greatest y', file: WAY + 'Reach.java',
    from: 'cut[3] |= y(i) + up >= ky + land.high * Floors.CUBE;', to: '', expect: 'ReachTest' },
  { name: 'reach: it does not know that its map ended at the least z', file: WAY + 'Reach.java',
    from: 'cut[4] |= z(i) - back < kz;', to: '', expect: 'ReachTest' },
  { name: 'reach: it does not know that its map ended at the greatest z', file: WAY + 'Reach.java',
    from: 'cut[5] |= z(i) - cells / 2 + cells + feet >= kz + land.deep * Floors.BLOCK;', to: '', expect: 'ReachTest' },
  { name: 'reach: of feet that hung over the end of its map it does not know', file: WAY + 'Reach.java',
    from: 'feet = Math.max(feet, (int) Math.ceil(Math.hypot(l.ahead(), l.left()) + l.reach()));', to: '', expect: 'ReachTest' },
  { name: 'reach: one with feet is told what others know', file: WAY + 'Going.java',
    from: 'body.limbs, edge, edge == null', to: 'List.of(), edge, edge == null', expect: 'ReachTest' },
  { name: 'reach: told of land, its map grows wider than a map may be', file: WAY + 'Reach.java',
    from: '&& map.fits(land) && about(', to: '&& about(', expect: 'ReachTest' },
  { name: 'reach: what knows less takes the place of what knows more', file: WAY + 'Reach.java',
    from: 'land.holds(other.land) && ', to: '', expect: 'ReachTest' },
  { name: 'reach: what is known of a body with limbs is kept as long as it is of use', file: WAY + 'Reaches.java',
    from: 'return now - used > KEPT || !reach.kind.sure() && now - made > UNSURE;', to: 'return now - used > KEPT;', expect: 'ReachTest' },
  { name: 'reach: more than eight are kept', file: WAY + 'Reaches.java',
    from: '        if (all.size() > MOST) all.remove(MOST);\n', to: '', expect: 'ReachTest' },
  { name: 'reach: land that changed in the tick in which it was learnt is not looked at', file: WAY + 'Reaches.java',
    from: 'seen = now - SURE;', to: 'seen = now;', expect: 'ReachTest' },
  { name: 'reach: where nobody looks any more it is held for ever', file: WAY + 'Reaches.java',
    from: '        all.removeIf(k -> k.over(now()));\n', to: '', expect: 'ReachTest' },
  { name: 'reach: one waits for another whose goal is elsewhere', file: WAY + 'Search.java',
    from: ' > SAME * SAME) return false;', to: ' > 1e9) return false;', expect: 'ReachTest' },
  { name: 'reach: one that waits does not hear of news while a third one looks', file: WAY + 'Scout.java',
    from: ' || heard != reaches.learnt()) return false;', to: ') return false;', expect: 'ReachTest' },
  { name: 'reach: one that knows that a way is there waits all the same', file: WAY + 'Search.java',
    from: '                on = known;\n', to: '', expect: 'ReachTest' },
  { name: 'reach: it looks through the same land at each piece of news', file: WAY + 'Search.java',
    from: 'if (reach == told || knows()', to: 'if (knows()', expect: 'ReachTest' },
  { name: 'reach: one in a pit takes the land above it for a way', file: WAY + 'Search.java',
    from: 'on != null && came(on.x(0), on.y(0), on.z(0));', to: 'on != null;', expect: 'ReachTest' },
  { name: 'reach: one that is far lets its few turns pass', file: BUDGET,
    from: 'every <= 1 && p.who.waits()', to: 'p.who.waits()', expect: 'BudgetTest' },
  { name: 'journey: its way is taken along out of its area', file: WAY + 'Mends.java',
    from: '            if (sweep.going.area != null && !sweep.going.area.holds(toX, sweep.y / 16.0, toZ)) return false;\n', to: '', expect: 'JourneyTest' },
  { name: 'journey: let go again it goes on out of its area', file: WAY + 'Journey.java',
    from: ' || !Objects.equals(goal.area, to.area()) ||', to: ' ||', expect: 'JourneyTest' },
  { name: 'journey: a way that leads out of its area is made longer', file: WAY + 'Journey.java',
    from: 'follower.cut() || others(goal) || ticks - tried', to: 'follower.cut() || ticks - tried', expect: 'JourneyTest' },
  { name: 'journey: called away it waits out its turn', file: WAY + 'Journey.java',
    from: ' >= ELSEWHERE || !Objects.equals(goal.area, asked.area()) ||', to: ' >= ELSEWHERE ||', expect: 'JourneyTest' },
  { name: 'journey: outside it stays with a goal outside', file: WAY + 'Journey.java',
    from: 'if (goal.area != null && !goal.area.holds(x, y, z)', to: 'if (false', expect: 'JourneyTest' },
  { name: 'journey: told to stand it looks on', file: WAY + 'Journey.java',
    from: '(able > 0 || follower == null) && ', to: '', expect: 'JourneyTest' },
  { name: 'journey: it does not see the land change', file: WAY + 'Journey.java',
    from: '        over.renew();\n', to: '', expect: 'JourneyTest' },
  // ---- the moves on its way ----
  { name: 'move: how long it stands before one counts as being stuck', file: WAY + 'Follower.java',
    from: '            idle = 0; // how long it stands there is for whoever plays that to say\n', to: '', expect: 'JourneyTest' },
  { name: 'move: had to stand now and then it is never stuck', file: WAY + 'Follower.java',
    from: '        told = Math.max(0, told - pace);\n        since = Math.max(0, since - 1);\n        idle = Math.max(0, idle - 1);\n', to: '        fresh();\n        idle = 0;\n', expect: 'JourneyTest' },
  { name: 'move: had to stand it is stuck', file: WAY + 'Follower.java',
    from: '        idle = Math.max(0, idle - 1);\n', to: '', expect: 'JourneyTest' },
  { name: 'move: where one came to nothing it tries it again and again', file: WAY + 'Journey.java',
    from: '        refusedX = x; // from where it stands now, though that is elsewhere, the same would come to nothing\n        refusedZ = z;\n', to: '', expect: 'JourneyTest' },
  { name: 'move: on its way round it turns back for the one that came to nothing', file: WAY + 'Journey.java',
    from: 'if (round) return off >= AWAY;', to: 'if (round) return off >= ELSEWHERE;', expect: 'JourneyTest' },
  { name: 'move: after a pause it forgets that it goes round', file: WAY + 'Journey.java',
    from: 'if (round) return off >= AWAY;', to: 'if (follower != null && round) return off >= AWAY;', expect: 'JourneyTest' },
  { name: 'move: a run-up counts as part of the leap', file: WAY + 'Follower.java',
    from: 'move == runs ? before / Math.max(1e-6, move.far()) : 0;', to: '0;', expect: 'JourneyTest' },
  { name: 'move: a long run-up is not gone back to', file: WAY + 'Follower.java',
    from: 'Math.max(RUNS, 2 * move.way().begins())', to: 'RUNS', expect: 'JourneyTest' },
  { name: 'move: a leap is longer than its body says', file: WAY + 'Ways.java',
    from: '> far + 1e-9', to: '> 9999', expect: 'JourneyTest' },
  { name: 'move: one that stoops before a passage waits for its turn', file: WAY + 'Journey.java',
    from: 'if (follower != null && follower.wears(now, to)) return;', to: 'if (follower == null || follower.wears(now, to)) return;', expect: 'JourneyTest' },
  { name: 'show: a search goes by its notes', file: WAY + 'Search.java',
    from: 'if (trace != null) trace.looks(x(i), y(i), z(i));', to: 'if (trace != null) { trace.looks(x(i), y(i), z(i)); if (looked % 40 == 0) left(); }\n    }\n\n    private void left() {\n        looked++;', expect: 'TraceTest' },
  { name: 'show: a place that gives no foothold is not noted', file: WAY + 'Search.java',
    from: '                        looks(i);\n                    }\n', to: '                        looked++;\n                    }\n', expect: 'TraceTest' },
  { name: 'show: north is noted as east', file: WAY + 'Search.java',
    from: 'trace.looks(x(i), y(i), z(i));', to: 'trace.looks(z(i) - trace.z + trace.x, y(i), x(i) - trace.x + trace.z);', expect: 'TraceTest' },
  { name: 'show: of a long search the end is forgotten', file: WAY + 'Trace.java',
    from: '            count = thin(places, count, 2);\n            step *= 2;\n', to: '            return;\n        }\n        if (count < 0) {\n', expect: 'TraceTest' },
  { name: 'show: a full list loses the wrong half', file: WAY + 'Trace.java',
    from: 'count = thin(places, count, 2);', to: 'count /= 2;', expect: 'TraceTest' },
  { name: 'show: it stands where it does not fit', file: WAY + 'Standing.java',
    from: 'if (!sweep.stands()) continue;', to: 'if (false) continue;', expect: 'TraceTest' },
  { name: 'show: only the topmost ground is seen', file: WAY + 'Standing.java',
    from: 'limit = sweep.top - 1;', to: 'limit = least - 1;', expect: 'TraceTest' },
  { name: 'show: under a cube that nobody asked for nothing is known', file: WAY + 'Standing.java',
    from: 'then = cube - going.tall - 1;', to: 'then = least - 1;', expect: 'TraceTest' },
  { name: 'show: over a cube that nobody asked for nothing is known', file: WAY + 'Standing.java',
    from: 'low = Math.min(limit + 1, cube + Floors.CUBE + Floors.OVER + 1);', to: 'low = limit + 1;', expect: 'TraceTest' },
  { name: 'show: what did not change is made anew', file: C + 'show/Shot.java',
    from: 'had == was.at.length && step == was.step) return was;', to: 'false) return was;', expect: 'ShowTest' },
  { name: 'show: its area is left out', file: WAY + 'Standing.java',
    from: 'final int is = area == null || ', to: 'final int is = area != null || ', expect: 'TraceTest' },
  { name: 'show: a leg is drawn through the hills', file: WAY + 'Leg.java',
    from: 'if (rise / (i - from) < least || rise / (i - from) > most) {', to: 'if (false) {', expect: 'TraceTest' },
  { name: 'show: another search goes on from the one before', file: C + 'show/Shot.java',
    from: 'was instanceof Search o && o.number == s.number ? o.at : null', to: 'was instanceof Search o ? o.at : null', expect: 'ShowTest' },
  { name: 'show: places are sent whole each time', file: C + 'show/Shot.java',
    from: '        final int had = is.had(was);\n', to: '        final int had = 0;\n', expect: 'ShowTest' },
  { name: 'show: places that changed are taken for known', file: C + 'show/Shot.java',
    from: 'if (at[i] != o.at[i * every]) return 0;', to: 'if (at[i] == 0 && o.at[i * every] == 0) return 0;', expect: 'ShowTest' },
  { name: 'show: a label climbs out of sight', file: C + 'show/Stack.java',
    from: 'if (box.y - b.y > most) return null;', to: '', expect: 'ShowTest' },
  { name: 'show: a label lies under the minimap', file: C + 'show/Stack.java',
    from: 'b.y < by.rightHigh ? by.screen - by.right : by.screen', to: 'by.screen', expect: 'ShowTest' },
  { name: 'show: a label lies under the panel', file: C + 'show/Stack.java',
    from: 'b.y < by.leftHigh ? by.left : 0', to: '0', expect: 'ShowTest' },
];

// Runs the named test classes (all of them for none) and prints "<Class> > <test> FAILED" for each failure.
const RUNNER = `
import java.util.*;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;
public class PlainRun {
    public static void main(String[] args) {
        int[] ran = {0, 0};
        LauncherDiscoveryRequest q = LauncherDiscoveryRequestBuilder.request().selectors(Arrays.stream(args).map(DiscoverySelectors::selectClass).toList()).build();
        LauncherFactory.create().execute(q, new TestExecutionListener() {
            @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                if (id.isTest()) ran[0]++;
                if (r.getStatus() == TestExecutionResult.Status.SUCCESSFUL) return;
                ran[1]++;
                String u = id.getUniqueId();
                String c = u.replaceAll(".*\\\\[class:([^\\\\]]+)\\\\].*", "$1");
                System.out.println(c.substring(c.lastIndexOf('.') + 1) + " > " + id.getDisplayName() + " FAILED");
                r.getThrowable().ifPresent(t -> { System.out.println("    " + t); for (StackTraceElement e : t.getStackTrace()) if (e.getClassName().startsWith("dev.acemagex")) { System.out.println("      at " + e); } });
            }
        });
        System.out.println("ran " + ran[0] + " tests, " + ran[1] + " failed");
        System.exit(ran[1] > 0 || ran[0] == 0 ? 1 : 0);
    }
}
`;

function args() {
  const a = process.argv.slice(2);
  const opt = (n) => { const i = a.indexOf(n); return i >= 0 ? a[i + 1] : undefined; };
  return { only: opt('--only'), java: opt('--java'), jobs: Math.max(1, Number(opt('--jobs')) || 3), clean: a.includes('--clean') };
}

function javaFiles(dir) {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap((e) => (e.isDirectory() ? javaFiles(path.join(dir, e.name)) : e.name.endsWith('.java') ? [path.join(dir, e.name)] : []));
}

// JUnit's jars at the versions suite/instinct/build.gradle asks for, from Gradle's cache.
function junitJars() {
  const cache = path.join(process.env.GRADLE_USER_HOME || path.join(os.homedir(), '.gradle'), 'caches', 'modules-2', 'files-2.1');
  const want = [['org.junit.jupiter', 'junit-jupiter-api', '5.11.3'], ['org.junit.jupiter', 'junit-jupiter-engine', '5.11.3'], ['org.junit.jupiter', 'junit-jupiter-params', '5.11.3'],
    ['org.junit.platform', 'junit-platform-commons', '1.11.3'], ['org.junit.platform', 'junit-platform-engine', '1.11.3'], ['org.junit.platform', 'junit-platform-launcher', '1.11.3'],
    ['org.opentest4j', 'opentest4j', '1.3.0'], ['org.apiguardian', 'apiguardian-api', '1.1.2']];
  return want.map(([g, n, v]) => {
    const dir = path.join(cache, g, n, v);
    const jar = (fs.existsSync(dir) ? fs.readdirSync(dir) : []).map((h) => path.join(dir, h, `${n}-${v}.jar`)).find((p) => fs.existsSync(p));
    if (!jar) throw new Error(`instinct-mutants: ${n} ${v} is not in Gradle's cache: run node tools/suite.js build once`);
    return jar;
  });
}

function run(exe, argv, minutes = 4) {
  return new Promise((done) => {
    const p = spawn(exe, argv, { windowsHide: true });
    let out = '';
    p.stdout.on('data', (d) => { out += d; });
    p.stderr.on('data', (d) => { out += d; });
    const timer = setTimeout(() => { out += '\ntook too long: stopped'; p.kill(); }, minutes * 60000);
    p.on('error', (e) => { clearTimeout(timer); done({ status: 2, out: String(e) }); });
    p.on('close', (status) => { clearTimeout(timer); done({ status: status === null ? 1 : status, out }); });
  });
}

async function main() {
  const opts = args();
  const home = findJdk(opts.java).home;
  const exe = (n) => path.join(home, 'bin', process.platform === 'win32' ? `${n}.exe` : n);
  const suite = path.join(ROOT, 'suite');
  const src = path.join(suite, 'instinct', 'src', 'main', 'java');
  const tests = path.join(suite, 'instinct', 'src', 'test');
  const plain = (f) => /[\\/]instinct[\\/](core|tool|way)[\\/]/.test(f);
  const cp = (...p) => p.join(path.delimiter);
  const jars = junitJars();
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'instinct-mutants-'));
  const argFile = (name, list) => {
    const f = path.join(base, name);
    fs.writeFileSync(f, list.map((x) => `"${x.split(path.sep).join('/')}"`).join('\n'));
    return '@' + f;
  };
  const failed = [];
  try {
    // Heddle's rule schema, where Heddle's jar has it, for the names of its rules.
    const heddle = path.join(base, 'heddle', 'META-INF', 'heddle', 'schemas');
    fs.mkdirSync(heddle, { recursive: true });
    fs.copyFileSync(path.join(suite, 'heddle', 'schemas', 'rule.schema.json'), path.join(heddle, 'rule.schema.json'));
    const main = path.join(base, 'main');
    const test = path.join(base, 'test');
    fs.writeFileSync(path.join(base, 'PlainRun.java'), RUNNER);
    // With the clean code, not after its run: a merge in between would test code the clean run never saw.
    const texts = new Map(MUTANTS.map((m) => [m, fs.readFileSync(path.join(src, m.file), 'utf8').replace(/\r\n/g, '\n')]));
    // All of them, also those that are not asked for: else nobody sees that a change took a fault's text away.
    const lost = MUTANTS.filter((m) => texts.get(m).split(m.from).length !== 2);
    if (lost.length) throw new Error(lost.map((m) => `instinct-mutants: "${m.name}": the text to replace is not in ${m.file} exactly once`).join('\n'));
    const mainFiles = javaFiles(src).filter(plain);
    // A plain test is one in the mod's root test package: the world layer's own tests sit in packages below it.
    const testDir = path.join(tests, 'java', 'dev', 'acemagex', 'instinct');
    const testFiles = fs.readdirSync(testDir).filter((f) => f.endsWith('.java')).map((f) => path.join(testDir, f));
    const javac = (out, list, classpath, name) => run(exe('javac'), ['-nowarn', '-proc:none', '-encoding', 'UTF-8', '-d', out, '-cp', classpath, argFile(name, list)]);
    let r = await javac(main, mainFiles, cp(base), 'main.txt');
    if (r.status === 0) r = await javac(test, [...testFiles, path.join(base, 'PlainRun.java')], cp(main, ...jars), 'test.txt');
    if (r.status !== 0) throw new Error(`instinct-mutants: the code does not compile\n${r.out}`);
    fs.cpSync(path.join(src, '..', 'resources'), main, { recursive: true });
    fs.cpSync(path.join(tests, 'resources'), test, { recursive: true });
    const classes = testFiles.map((f) => path.basename(f, '.java')).filter((n) => n.endsWith('Test'));
    const props = ['-Xmx512m', '-XX:+UseSerialGC', '-Dstdout.encoding=UTF-8', `-Dinstinct.docs=${path.join(suite, 'instinct', 'docs')}`, `-Dinstinct.schemas=${path.join(suite, 'instinct', 'schemas')}`, '-Dinstinct.quick=true'];
    const go = (dir, names) => run(exe('java'), [...props, '-cp', cp(dir, test, path.join(base, 'heddle'), ...jars), 'PlainRun', ...names.map((n) => `dev.acemagex.instinct.${n}`)]);
    // The clean run, in parts that do not depend on each other.
    const clean = await pool(classes, opts.jobs, (n) => go(main, [n]).then((x) => ({ n, ...x })));
    for (const c of clean) console.log(`${c.status === 0 ? 'passes' : 'FAILS '} ${c.n}: ${c.out.trim().split(/\r?\n/).slice(c.status === 0 ? -1 : 0).join('\n')}`);
    if (clean.some((c) => c.status !== 0)) throw Object.assign(new Error("instinct-mutants: the clean code's tests fail; fix them first"), { exit: 1 });
    if (opts.clean) return;
    const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
    if (!chosen.length) throw new Error(`instinct-mutants: no mutant's name starts with "${opts.only}"`);
    const textOf = (m) => texts.get(m);
    await pool(chosen, opts.jobs, async (m, i) => {
      const text = textOf(m);
      const dir = path.join(base, `m${i}`);
      fs.cpSync(main, dir, { recursive: true });
      const file = path.join(base, `src${i}`, path.basename(m.file));
      fs.mkdirSync(path.dirname(file));
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const built = await javac(dir, [file], cp(main), `m${i}.txt`);
      const ran = built.status === 0 ? await go(dir, [m.expect]) : built;
      const caught = built.status === 0 && ran.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(ran.out);
      if (!caught) failed.push(m.name);
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${built.status !== 0 ? '; it does not compile' : ran.status === 0 ? '; every test passed' : ''})`);
      if (!caught && ran.status !== 0) console.log(ran.out.split(/\r?\n/).slice(0, 8).join('\n'));
    });
    if (failed.length) throw Object.assign(new Error(`instinct-mutants: ${failed.length} of ${chosen.length} mutant(s) not caught`), { exit: 1 });
    console.log(`instinct-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
}

async function pool(list, n, job) {
  const out = [];
  let next = 0;
  await Promise.all(Array.from({ length: Math.min(n, list.length) }, async () => {
    while (next < list.length) {
      const i = next++;
      out[i] = await job(list[i], i);
    }
  }));
  return out;
}

main().catch((e) => {
  console.error(e.message);
  process.exitCode = e.exit || 2;
});
