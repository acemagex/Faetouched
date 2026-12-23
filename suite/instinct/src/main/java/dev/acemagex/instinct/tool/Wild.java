package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.core.Interval;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Facts at random, to find what no story thought of: states never come to, doors never taken, going to and fro, tasks
 * left running, states held past their "most". Chance alone seldom lines up three facts, so now and then a door is picked
 * and the facts are bent to open it. Its facts know nothing of each other: it may say "arrived" at 80 blocks off. The
 * trial's {@code wild}, draw for draw, so the two can be compared.
 */
public final class Wild {
    private Wild() {
    }

    /** What a run found. */
    public record Found(int runs, int ticks, long changes, Map<String, Integer> trouble, int flickers, List<String> sample, List<String> unseen, List<String> untaken) {
        public String text() {
            final StringBuilder b = new StringBuilder();
            b.append(runs).append(" runs of ").append(ticks).append(" ticks: ").append(changes).append(" changes\n");
            b.append("states never come to: ").append(unseen.isEmpty() ? "none" : String.join(", ", unseen)).append('\n');
            b.append("doors never taken: ").append(untaken.isEmpty() ? "none" : String.join(", ", untaken)).append('\n');
            b.append("to and fro (one door thrice in a second): ").append(flickers).append(" times\n");
            if (sample != null) for (final String l : sample) b.append("  ").append(l).append('\n');
            if (trouble.isEmpty()) b.append("trouble: none\n");
            else trouble.forEach((k, v) -> b.append("trouble: ").append(k).append(" (").append(v).append(" times)\n"));
            return b.toString();
        }
    }

    private static final List<String> STAGES = List.of("lead", "wind_up", "air", "air", "landing");

    public static Found run(final Tree tree, final int runs, final int ticks) {
        final Set<String> states = new HashSet<>();
        final Set<String> doors = new HashSet<>();
        final Map<String, Integer> trouble = new LinkedHashMap<>();
        final long[] changes = {0};
        final int[] flickers = {0};
        final java.util.concurrent.atomic.AtomicReference<List<String>> sample = new java.util.concurrent.atomic.AtomicReference<>();
        final Map<String, Object> none = Mind.nothing(tree);
        for (int run = 1; run <= runs; run++) {
            final Mind dice = new Mind(tree, run * 7919L, null, null);
            final Map<String, Object> facts = new LinkedHashMap<>(none);
            final List<String> recent = new ArrayList<>();
            final Map<String, List<Integer>> times = new HashMap<>();
            Map<String, Interval.Range> aim = null;
            int aimed = 0;
            final double calm = run % 3 == 0 ? 0.1 : 1; // every third run is a quiet world, in which things last
            final Set<Mind.Task> running = new HashSet<>();
            final boolean slow = run % 4 == 0;
            final Mind e = new Mind(tree, run, new Mind.Host() {
                @Override
                public void start(final Mind.Task task) {
                    running.add(task);
                }

                @Override
                public void stop(final Mind.Task task) {
                    running.remove(task);
                }

                @Override
                public boolean timed() {
                    return !slow;
                }
            }, new Mind.Log() {
                @Override
                public void line(final String text) {
                }

                @Override
                public void change(final Mind.Change c) {
                    changes[0]++;
                    if (c.door() != null) doors.add(c.door());
                    recent.add(c.text());
                    if (recent.size() > 6) recent.remove(0);
                    final String key = String.valueOf(c.door());
                    final List<Integer> was = new ArrayList<>();
                    for (final int t : times.getOrDefault(key, List.of())) if (t > c.t() - 20) was.add(t);
                    was.add(c.t());
                    times.put(key, was);
                    if (c.door() != null && was.size() >= 3) { // the same door three times in a second
                        flickers[0]++;
                        if (sample.get() == null) sample.set(new ArrayList<>(recent));
                        times.put(key, new ArrayList<>());
                    }
                }
            });
            for (int t = 1; t <= ticks; t++) {
                for (final Map.Entry<String, Json.Obj> fe : tree.facts.entrySet()) {
                    final String n = fe.getKey();
                    final Json.Obj f = fe.getValue();
                    final Json.Obj spec = tree.vocabulary.facts().get(String.valueOf(f.get("type")));
                    if (Boolean.TRUE.equals(spec.get("own"))) continue; // its own the mind counts
                    final var i = tree.names.get(n);
                    final Object aboutO = f.get("to") != null ? f.get("to") : f.get("what") != null ? f.get("what") : f.get("at");
                    final String about = aboutO instanceof String s && !s.isEmpty() ? s : null;
                    final Object who = about == null ? null : facts.containsKey(about) ? facts.get(about) : e.memory().get(about);
                    if (about != null && who == null) facts.put(n, none.get(n));
                    else if (Boolean.TRUE.equals(spec.get("rare"))) { // it is as usual, but for a moment now and then
                        final Object usual = i.nobody();
                        if (same(facts.get(n), usual)) {
                            if (dice.draw() < 0.002 * calm) {
                                facts.put(n, i.is().equals("yesno") ? (Object) Boolean.TRUE : i.is().equals("number") ? (Object) (i.range()[0] + dice.draw() * (i.range()[1] - i.range()[0])) : "it");
                            }
                        } else if (dice.draw() < 0.05) facts.put(n, usual);
                    } else if (i.is().equals("number")) {
                        final double lo = i.range() != null ? i.range()[0] : 0;
                        final double hi = i.range() != null ? i.range()[1] : 1;
                        final double v;
                        if (same(facts.get(n), i.nobody()) || dice.draw() < 0.01) v = lo + dice.draw() * (hi - lo);
                        else v = num(facts.get(n)) + (dice.draw() - 0.5) * (hi - lo) * 0.05;
                        facts.put(n, Math.min(hi, Math.max(lo, v)));
                    } else if (i.is().equals("yesno")) {
                        if (dice.draw() < (Boolean.TRUE.equals(facts.get(n)) ? 0.03 : 0.004 * calm)) facts.put(n, !Boolean.TRUE.equals(facts.get(n)));
                    } else if (i.is().equals("one_of")) {
                        if (dice.draw() < 0.04 * calm) facts.put(n, i.values().get((int) Math.floor(dice.draw() * i.values().size())));
                    } else if (facts.get(n) == null ? dice.draw() < 0.05 * calm : dice.draw() < 0.004) {
                        facts.put(n, facts.get(n) == null ? "it" : null);
                    }
                }
                // a crossing has stages only while it is being made
                String stage = null;
                for (final Map.Entry<String, Json.Obj> fe : tree.facts.entrySet()) if ("stage".equals(fe.getValue().get("type"))) {
                    stage = fe.getKey();
                    break;
                }
                if (stage != null) {
                    final Mind.Task on = e.tasks().stream().filter(k -> k.type().equals("cross")).findFirst().orElse(null);
                    facts.put(stage, on != null ? STAGES.get(Math.min(4, (int) Math.floor((e.t() - on.since()) / 10.0))) : "none");
                }
                // Chance alone seldom lines up three facts, so now and then a door is picked and the facts are bent to open it.
                if (e.at() != null && dice.draw() < 0.02) {
                    final List<dev.acemagex.instinct.core.Expr.Node> near = new ArrayList<>();
                    final List<Tree.Door> ds = new ArrayList<>(tree.anytime);
                    for (final String n : e.line()) {
                        ds.addAll(tree.states.get(n).go);
                        if (tree.states.get(n).then != null) ds.addAll(tree.states.get(n).then);
                    }
                    for (final Tree.Door d : ds) {
                        if (d.when != null) near.add(d.when);
                        for (final Tree.Choice c : d.of) if (c.when != null) near.add(c.when);
                    }
                    aim = near.isEmpty() ? null : Interval.of(near.get((int) Math.floor(dice.draw() * near.size())), tree.names, tree.numbers);
                    aimed = 30;
                }
                if (aim != null && aim != Interval.NEVER && aimed-- > 0) {
                    for (final Map.Entry<String, Interval.Range> a : aim.entrySet()) {
                        final String k = a.getKey();
                        final String n = k.startsWith("has(") ? k.substring(4, k.length() - 1) : k;
                        if (!facts.containsKey(n)) continue;
                        final Interval.Range v = a.getValue();
                        if (v.is != null) facts.put(n, k.equals(n) ? v.is.get(0) : Boolean.TRUE.equals(v.is.get(0)) ? "it" : null);
                        else facts.put(n, Math.min(v.hi, v.lo + (v.loOpen ? 0.01 : 0) + dice.draw() * Math.max(0, v.hi - v.lo - 0.02)));
                    }
                }
                final Map<String, String> fail = new LinkedHashMap<>();
                final List<String> done = new ArrayList<>();
                Map<String, String> failed = null;
                List<String> doneNow = null;
                for (final Mind.Task k : e.tasks()) {
                    if (k.ended() != null || k.paused()) continue;
                    if (k.spec.canFail && dice.draw() < 0.01) failed = Map.of(k.type(), "by chance");
                    else if (k.spec.ends && slow && dice.draw() < 0.02) doneNow = List.of(k.type());
                }
                if (failed != null) fail.putAll(failed);
                if (doneNow != null) done.addAll(doneNow);
                Map<String, String> lose = Map.of();
                String c = null;
                for (final String a : e.holds().keySet()) if (Boolean.TRUE.equals(tree.vocabulary.aspects().get(a).get("can_fail"))) {
                    c = a;
                    break;
                }
                if (c != null && dice.draw() < 0.01) lose = Map.of(c, "gone by chance");
                final String before = e.at();
                e.tick(new LinkedHashMap<>(facts), new Mind.Tells(fail, done, lose, null));
                states.add(e.at());
                for (final String n : e.line()) {
                    final Tree.State s = tree.states.get(n);
                    if (s.most != 0 && e.t() - e.entered(n) > s.most) {
                        trouble.merge(n + " went past its \"most\"", 1, Integer::sum);
                        break;
                    }
                }
                if (running.size() != e.tasks().size()) trouble.merge("tasks left running after " + before + " -> " + e.at(), 1, Integer::sum);
                if (dice.draw() < 0.0005) {
                    e.settle("a reload");
                    if (!tree.states.get(e.at()).stays) trouble.merge("settled in " + e.at() + ", which does not stay", 1, Integer::sum);
                }
            }
        }
        final List<String> all = new ArrayList<>();
        final List<Tree.Door> ds = new ArrayList<>(tree.anytime);
        for (final String n : tree.order) {
            ds.addAll(tree.states.get(n).go);
            if (tree.states.get(n).then != null) ds.addAll(tree.states.get(n).then);
        }
        for (final Tree.Door d : ds) {
            if (d.pick == null) all.add(d.at);
            else for (final Tree.Choice o : d.of) all.add(o.at);
        }
        final List<String> unseen = tree.order.stream().filter(n -> tree.states.get(n).inside.isEmpty() && !states.contains(n)).toList();
        final List<String> untaken = new ArrayList<>(new LinkedHashSet<>(all.stream().filter(a -> !doors.contains(a)).toList()));
        return new Found(runs, ticks, changes[0], trouble, flickers[0], sample.get(), unseen, untaken);
    }

    private static boolean same(final Object a, final Object b) {
        if (a instanceof Number x && b instanceof Number y) return x.doubleValue() == y.doubleValue();
        return a == null ? b == null : a.equals(b);
    }

    private static double num(final Object v) {
        return v instanceof Number n ? n.doubleValue() : 0;
    }
}
