package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A creature's mind: runs a checked tree a tick at a time, knowing nothing of any game (docs/engine.md).
 * The host gives the facts and says which tasks ended; the mind answers with its state, what holds, and the tasks to
 * start, pause and stop. The trial's {@code engine.js}, its order and its words kept:
 * <ol>
 * <li>The facts are read and rounded to 2 decimals. Nothing the tree decides on is finer than what the log says.</li>
 * <li>One door at most is taken, the first that opens: "anytime", but for states the active ones ignore; "go", of the
 * innermost state, then of each state around it; "otherwise", of the innermost state in which a task failed or an aspect
 * could not be kept; "then", of the innermost state whose tasks that can end have all ended; "otherwise", of the innermost
 * state whose "most" has run out. Beyond a state that "commits" nothing is asked: what lies around it waits, its tasks
 * paused. A door to a state that is active already is not asked ("then" and "otherwise" may begin one anew).</li>
 * <li>On a change the states left end, innermost first. Those come to begin, outermost first: "set", then tasks, then
 * "start". States around the one a door names run on untouched, but for one whose "then" or "otherwise" it was.</li>
 * <li>What holds ("while") is worked out from the active states, an inner one over an outer. Nobody switches it on or
 * off.</li>
 * </ol>
 */
public final class Mind {
    private static final String OFF = " is switched off";
    private static final Pattern DIGITS = Pattern.compile("[0-9.]+");
    private static final int RECENT = 20;
    /** More changes than this asked for from inside one another would never end. */
    private static final int LATER = 8;

    private Tree tree;
    private final Host host;
    private final Log log;
    private final long seed;
    private int draws;
    private int t;
    private String at;
    private final Map<String, Integer> entered = new LinkedHashMap<>();
    private final Map<String, Integer> left = new LinkedHashMap<>();
    private final Map<String, Integer> rests = new LinkedHashMap<>();
    private final List<Task> tasks = new ArrayList<>();
    private final Map<String, Object> facts = new LinkedHashMap<>();
    private final Map<String, Object> memory = new LinkedHashMap<>();
    private String refused = "";
    /** Where somebody sends it at its next tick, or null. */
    private String sent;
    private List<String> no = new ArrayList<>();
    private final List<Lost> lost = new ArrayList<>();
    private Double roll;
    private String wanted;
    private boolean ended;
    private Source source;
    /** The facts read of the source this tick: each is read once a tick, however many doors name it. */
    private final Set<String> readNow = new HashSet<>();
    /** The tick at which each fact was last read, for one who looks on; null while nobody does, and nothing is kept then. */
    private Map<String, Integer> readAt;
    /** In the middle of a change: what the host asks for from inside it waits in {@code later}. */
    private boolean busy;
    private boolean ending;
    private final Deque<Runnable> later = new ArrayDeque<>();
    /** What the host threw first in this change, thrown on once the change is whole. */
    private Throwable thrown;
    /** Where it was before a reload, for the change line: the old tree's states are gone by then. */
    private String cameFrom;
    private final Deque<String> recent = new ArrayDeque<>();

    /**
     * What the host does with tasks. A story, the random run and the game each have their own. A call may throw, and may
     * itself end, settle or reload the mind: the change under way is made whole first, then what was asked is done, and
     * what was thrown comes out of the mind's own call last.
     */
    public interface Host {
        default void start(final Task task) {
        }

        default void stop(final Task task) {
        }

        default void pause(final Task task) {
        }

        /** Whether a task with a known length ends by its count of ticks (the trial's {@code !host.slow}). */
        default boolean timed() {
            return true;
        }
    }

    /**
     * Where a fact comes from when a door asks for it, and not before: a game reads its world only for what is asked. A
     * story has none, and gives its facts with each tick.
     */
    public interface Source {
        /** The fact as it is now. Read at most once a tick; it may ask {@link Mind#get(String)} for another fact. */
        Object read(String fact);
    }

    /** Where the mind writes its log: a line for each change and refusal, and each change as a record. */
    public interface Log {
        void line(String text);

        default void change(final Change change) {
        }
    }

    /** A change of state: when, from, to, why, and which door ("hunt.sprint.go[1]"; null where it began or was loaded). */
    public record Change(int t, String from, String to, String why, String door, String text) {
    }

    /**
     * What the host tells of its tasks this tick: those that failed and why, those done, aspects that could not be kept
     * and why, and in a story what chance gave.
     */
    public record Tells(Map<String, String> fail, List<String> done, Map<String, String> lose, Double roll) {
        public static final Tells NONE = new Tells(Map.of(), List.of(), Map.of(), null);
    }

    /** What is kept of a creature between loads: its state if it stays, memory, rests and left (relative), the dice. */
    public record Saved(String at, Map<String, Object> memory, Map<String, Integer> rests, Map<String, Integer> left, long seed, int draws) {
    }

    private record Lost(String type, String why, String state) {
    }

    /** A task of an active state, as begun. */
    public static final class Task {
        public final Tree.TaskSpec spec;
        public final String state;
        int since;
        int pausedFor;
        String ended;
        String why;
        boolean paused;

        Task(final Tree.TaskSpec spec, final String state, final int since) {
            this.spec = spec;
            this.state = state;
            this.since = since;
        }

        public String type() {
            return spec.type;
        }

        public int since() {
            return since;
        }

        /** null while it runs; "done" or "failed". */
        public String ended() {
            return ended;
        }

        public String why() {
            return why;
        }

        public boolean paused() {
            return paused;
        }

        @Override
        public String toString() {
            return spec.type + " of " + state;
        }
    }

    public Mind(final Tree tree, final long seed, final Host host, final Log log) {
        this.tree = tree;
        this.seed = seed;
        this.host = host == null ? new Host() {
        } : host;
        this.log = log == null ? text -> {
        } : log;
        memory.putAll(tree.memoryStart);
        facts.putAll(nothing(tree));
    }

    /** Every fact as it is with nobody about: a number at its nobody value (else its least), no, a word's first, nobody. */
    public static Map<String, Object> nothing(final Tree tree) {
        final Map<String, Object> f = new LinkedHashMap<>();
        for (final Map.Entry<String, Json.Obj> e : tree.facts.entrySet()) {
            final Json.Obj spec = tree.vocabulary.facts.get(String.valueOf(e.getValue().get("type")));
            if (spec != null && Boolean.TRUE.equals(spec.get("own"))) continue;
            final Expr.Kind i = tree.names.get(e.getKey());
            f.put(e.getKey(), switch (i.is()) {
                case "number" -> i.nobody() != null ? (Object) Expr.num(i.nobody()) : i.range() != null ? (Object) i.range()[0] : (Object) 0.0;
                case "yesno" -> Boolean.FALSE;
                case "one_of" -> i.values().get(0);
                default -> null;
            });
        }
        return f;
    }

    /** A fact as the log can hold it: 2 decimals, and no spaces in a place or a name. */
    public static Object round(final Object v) {
        if (v instanceof Number n) return Math.round(n.doubleValue() * 100) / 100.0;
        if (v instanceof String s) return Expr.squeeze(s);
        return v;
    }

    /** The same numbers for the same seed, whatever the machine (mulberry32); a story may name what chance gave. */
    public double draw() {
        if (roll != null) {
            final double r = roll;
            roll = null;
            return r;
        }
        draws++;
        int a = (int) (seed + (long) draws * 0x6D2B79F5L);
        a = (a ^ (a >>> 15)) * (a | 1);
        a ^= a + (a ^ (a >>> 7)) * (a | 61);
        return ((a ^ (a >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** A name as the tree sees it now; {@code owner} is the state whose door asks, for {@code time_here}. */
    public Object get(final String name, final String owner) {
        if (name.equals("random()")) return draw();
        if (name.equals("time_here")) return owner != null ? (double) (t - entered.get(owner)) : 0.0;
        if (tree.numbers.containsKey(name)) return tree.numbers.get(name);
        final Json.Obj own = tree.facts.get(name);
        if (own != null && "since_state".equals(own.get("type"))) {
            final String s = String.valueOf(own.get("state"));
            if (line().contains(s)) return 0.0;
            return left.containsKey(s) ? (double) Math.min(999, t - left.get(s)) : 999.0;
        }
        if (memory.containsKey(name)) return memory.get(name);
        if (source != null && own != null && readNow.add(name)) {
            facts.put(name, round(source.read(name)));
            if (readAt != null) readAt.put(name, t);
        }
        return facts.get(name);
    }

    public Object get(final String name) {
        return get(name, null);
    }

    boolean ask(final Expr.Node e, final String owner) {
        return Expr.truth(Expr.run(e, n -> get(n, owner)));
    }

    Object value(final Expr.Node e, final String owner) {
        return Expr.run(e, n -> get(n, owner));
    }

    /** Of parts joined by "or", only those that made it so. */
    String tell(final Expr.Node e, final String owner) {
        if (e instanceof Expr.Op o && o.op().equals("or") && ask(e, owner)) {
            final List<String> out = new ArrayList<>();
            for (final Expr.Node x : List.of(o.a(), o.b())) if (ask(x, owner)) out.add(tell(x, owner));
            return String.join(" or ", out);
        }
        return Expr.show(e, n -> get(n, owner));
    }

    /** Why a condition does not hold: the parts of it that are not so. */
    String not(final Expr.Node e, final String owner) {
        final List<String> out = new ArrayList<>();
        for (final Expr.Node p : Expr.parts(e)) if (!ask(p, owner)) out.add(tell(p, owner));
        return String.join(" and ", out);
    }

    /** The active states, innermost first. */
    public List<String> line() {
        return Tree.line(at);
    }

    /** Of the active states, those that may be asked: up to and with the innermost that commits. */
    List<String> asked() {
        final List<String> w = line();
        for (int i = 0; i < w.size(); i++) if (tree.states.get(w.get(i)).commits) return w.subList(0, i + 1);
        return w;
    }

    /** What holds now, as written. An aspect written { is, from, until } holds between two marks of its state's clip. */
    public Map<String, Object> holds() {
        final Map<String, Object> out = new LinkedHashMap<>();
        for (final String n : line()) {
            final Tree.State s = tree.states.get(n);
            for (final Map.Entry<String, Object> e : s.holds.entrySet()) {
                if (out.containsKey(e.getKey())) continue;
                if (e.getValue() instanceof Json.Obj v && v.containsKey("is")) {
                    final Tree.TaskSpec play = s.tasks.stream().filter(k -> k.clip != null).findFirst().orElse(null);
                    final Map<String, Integer> marks = play == null ? Map.of() : tree.body.clips.get(play.clip).marks();
                    final int when = t - entered.get(n) + (play != null && play.from != null ? marks.getOrDefault(play.from, 0) : 0);
                    if ((v.get("from") != null && when < marks.get(String.valueOf(v.get("from")))) || (v.get("until") != null && when >= marks.get(String.valueOf(v.get("until"))))) continue;
                    out.put(e.getKey(), v.get("is"));
                } else out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    /** A number setting worked out now, for the host: a number, a file's number, or a text such as "8 + 4 * min(gap, 16) / 16". */
    public double number(final Object setting) {
        if (setting instanceof Number n) return n.doubleValue();
        return Expr.num(Expr.run(Expr.parse(String.valueOf(setting)), n -> get(n, null)));
    }

    /** Why a state will not be entered now, or null. */
    String bars(final String name) {
        return bars(name, true);
    }

    /** @param switches whether what is switched off counts: not where a state must have somewhere to go */
    private String bars(final String name, final boolean switches) {
        final List<String> way = line();
        for (final String n : Tree.line(name)) {
            if (way.contains(n) && !n.equals(name)) continue;
            if (switches && tree.off.contains(n)) return n + OFF;
            final Tree.State s = tree.states.get(n);
            if (s.rest != 0 && rests.containsKey(n) && rests.get(n) > t) return n + " rests " + (rests.get(n) - t) + " more";
            if (s.needs != null && !ask(s.needs, null)) return n + " needs " + tell(s.needs, null);
        }
        return null;
    }

    /** A door taken: to, why, which, and the state whose "then" or "otherwise" it was. */
    record Took(String to, String why, String at, String ended) {
    }

    private record Open(Tree.Choice c, double n, String bar) {
    }

    private List<Open> open(final Tree.Door d, final String owner, final List<String> deaf, final boolean switches) {
        final List<Open> open = new ArrayList<>();
        for (final Tree.Choice o : d.of) {
            if (deaf.contains(o.to) || (o.when != null && !ask(o.when, owner))) continue;
            open.add(new Open(o, Expr.num(round(value(o.by, owner))), switches && tree.off.contains(o.at) ? o.at + OFF : bars(o.to, switches)));
        }
        return open;
    }

    /** The first door of a list that opens, or null. deaf: states not to be asked after. must: its last always opens. */
    Took first(final List<Tree.Door> list, final String owner, final String why, final List<String> deaf, final boolean must) {
        final List<String> shut = new ArrayList<>();
        for (final Tree.Door d : list) {
            if (d.to != null && deaf.contains(d.to)) continue;
            if (d.when != null && !ask(d.when, owner)) {
                if (why != null && d.to != null) shut.add("not to " + d.to + ", since not " + not(d.when, owner));
                continue;
            }
            final List<String> parts = new ArrayList<>();
            if (why != null && !why.isEmpty()) parts.add(why);
            if (d.when != null) parts.add(tell(d.when, owner));
            parts.addAll(shut);
            final String said = String.join("; ", parts);
            final boolean last = must && d == list.get(list.size() - 1);
            if (!last && tree.off.contains(d.at)) {
                no.add(d.at + OFF);
                continue;
            }
            if (d.pick == null) {
                final String bar = bars(d.to, !last);
                if (bar == null) return new Took(d.to, said, d.at, null);
                no.add(d.to + ": " + bar);
                continue;
            }
            List<Open> open = open(d, owner, deaf, true);
            if (last && !tree.off.isEmpty() && open.stream().noneMatch(o -> o.bar() == null)) open = open(d, owner, deaf, false);
            for (final Open o : open) if (o.bar() != null) no.add(o.c().to + ": " + o.bar());
            final List<Open> able = open.stream().filter(o -> o.bar() == null).toList();
            if (able.isEmpty()) continue;
            final String told = (said.isEmpty() ? "" : said + "; ") + d.pick + " of " + String.join(", ", able.stream().map(o -> o.c().to + " " + Json.number(o.n())).toList());
            Open took;
            if (d.pick.equals("best")) {
                took = able.get(0);
                for (final Open o : able) if (o.n() > took.n()) took = o;
            } else {
                double sum = 0;
                for (final Open o : able) sum += Math.max(0, o.n());
                if (sum <= 0 && !must) continue; // no odds at all: nothing is chosen, but where something must be, the last is
                double r = draw() * sum;
                took = null;
                if (sum > 0) {
                    for (final Open o : able) {
                        r -= Math.max(0, o.n());
                        if (r < 0) {
                            took = o;
                            break;
                        }
                    }
                }
                if (took == null) took = able.get(able.size() - 1);
            }
            return new Took(took.c().to, told, took.c().at, null);
        }
        return null;
    }

    private List<Task> mine(final String n) {
        return tasks.stream().filter(k -> k.state.equals(n)).toList();
    }

    /** The door to take this tick, or null. */
    Took door() {
        final List<String> way = line();
        final List<String> asked = asked();
        final List<String> deafAny = new ArrayList<>(way);
        for (final String n : way) deafAny.addAll(tree.states.get(n).ignores);
        final Took any = first(tree.anytime, null, null, deafAny, false);
        if (any != null) return any;
        for (final String n : asked) {
            final Took d = first(tree.states.get(n).go, n, null, way, false);
            if (d != null) return d;
        }
        for (final String n : asked) {
            Task bad = null;
            for (final Task k : mine(n)) if ("failed".equals(k.ended)) {
                bad = k;
                break;
            }
            String type = null;
            String why = null;
            if (bad != null) {
                type = bad.type();
                why = bad.why;
            } else {
                for (final Lost l : lost) if (l.state().equals(n)) {
                    type = l.type();
                    why = l.why();
                    break;
                }
            }
            if (type == null) continue;
            final String said = type + " failed" + (why != null && !why.isEmpty() ? ": " + why : "");
            // the checker asks for an "otherwise" only of what can fail: anything else that fails is trouble, and ends as trouble does
            return tree.states.get(n).otherwiseAt == null ? anew(said) : new Took(tree.states.get(n).otherwiseAt, said, n + ".otherwise", n);
        }
        for (final String n : asked) {
            final List<Task> can = mine(n).stream().filter(k -> k.spec.ends).toList();
            if (tree.states.get(n).then != null && !can.isEmpty() && can.stream().allMatch(k -> "done".equals(k.ended))) {
                final Took d = first(tree.states.get(n).then, n, String.join(" and ", can.stream().map(Task::type).toList()) + " done", List.of(), true);
                if (d != null) return new Took(d.to(), d.why(), d.at(), n);
            }
        }
        for (final String n : asked) {
            final Tree.State s = tree.states.get(n);
            if (s.most != 0 && t - entered.get(n) >= s.most) return new Took(s.otherwiseAt, n + " took its " + s.most + " ticks", n + ".otherwise", n);
        }
        return null;
    }

    /** From now on a fact is read of this when a door asks for it. */
    public void readFrom(final Source from) {
        source = from;
        readNow.clear();
    }

    /** The facts read of the source since the last tick began, each as it was read: what a log needs to play the tick again. */
    public Map<String, Object> read() {
        final Map<String, Object> out = new LinkedHashMap<>();
        for (final String f : tree.facts.keySet()) if (readNow.contains(f)) out.put(f, facts.get(f));
        return out;
    }

    /** One tick: the host's facts, and what its tasks did. Returns the innermost state; null, and nothing done, after end(). */
    public String tick(final Map<String, ?> given, final Tells tells) {
        return tick(1, given, tells);
    }

    /** The same, so many ticks after the last: a creature far from everybody thinks more seldom, and its times still hold. */
    public String tick(final int ticks, final Map<String, ?> given, final Tells tells) {
        if (ended) return null;
        if (busy) throw new IllegalStateException("a task may not tick the mind that runs it");
        whole(() -> think(Math.max(1, ticks), given, tells == null ? Tells.NONE : tells));
        return at;
    }

    private void think(final int ticks, final Map<String, ?> given, final Tells told) {
        t += ticks;
        readNow.clear();
        no = new ArrayList<>();
        lost.clear();
        roll = told.roll();
        for (final Map.Entry<String, ?> e : given.entrySet()) {
            facts.put(e.getKey(), round(e.getValue()));
            if (readAt != null) readAt.put(e.getKey(), t);
        }
        if (at == null) {
            final Took first = new Took(wanted != null ? wanted : tree.start, wanted != null ? "it was loaded" : "it begins", null, null);
            wanted = null;
            change(first);
        } else {
            for (final Task k : tasks) {
                if (k.ended != null || k.paused) continue;
                if (told.fail() != null && told.fail().containsKey(k.type())) {
                    k.ended = "failed";
                    k.why = told.fail().get(k.type());
                } else if (k.spec.ends && ((told.done() != null && told.done().contains(k.type())) || (host.timed() && k.spec.ticks != null && t - k.since >= k.spec.ticks))) {
                    k.ended = "done";
                }
            }
            final Map<String, Object> held = holds();
            if (told.lose() != null) {
                for (final Map.Entry<String, String> e : told.lose().entrySet()) {
                    if (!held.containsKey(e.getKey())) continue;
                    for (final String n : line()) {
                        if (tree.states.get(n).holds.containsKey(e.getKey())) {
                            lost.add(new Lost(e.getKey(), e.getValue(), n));
                            break;
                        }
                    }
                }
            }
            final Took d = sent != null && tree.states.containsKey(sent) ? new Took(sent, "somebody has it do this", null, null) : door();
            sent = null;
            if (d != null) change(d);
            final String said = String.join("; ", no);
            final String which = DIGITS.matcher(said).replaceAll(""); // once for each refusal, not again as its count runs down
            if (!said.isEmpty() && !which.equals(refused)) write("t=" + t + " " + at + " refused " + said);
            refused = which;
        }
    }

    /** Does something whole, then what the host asked for from inside it, then throws on what the host threw. */
    private void whole(final Runnable what) {
        busy = true;
        try {
            what.run();
            for (int i = 0; !later.isEmpty(); i++) {
                if (i == LATER) throw new IllegalStateException("the host asks for another change from inside each change");
                later.poll().run();
            }
        } finally {
            busy = false;
            ending = false;
            later.clear();
            final Throwable was = thrown;
            thrown = null;
            if (was instanceof Error e) throw e;
            if (was != null) throw (RuntimeException) was;
        }
    }

    /** A call to the host. What it throws waits, so that a task that will not stop keeps no other from stopping. */
    private void call(final Runnable host) {
        try {
            host.run();
        } catch (final RuntimeException | LinkageError ex) {
            if (thrown == null) thrown = ex;
            else if (thrown != ex) thrown.addSuppressed(ex);
        }
    }

    private void write(final String line) {
        log.line(line);
    }

    private void remember(final String change) {
        recent.addLast(change);
        while (recent.size() > RECENT) recent.removeFirst();
    }

    private void change(final Took d) {
        final String was = at != null ? at : cameFrom;
        cameFrom = null;
        final List<String> old = line();
        final List<String> around = Tree.line(Tree.parent(d.to()));
        final List<String> stay = new ArrayList<>();
        for (final String n : old) if (around.contains(n) && !(d.ended() != null && Tree.line(n).contains(d.ended()))) stay.add(n);
        for (final String n : old) {
            if (stay.contains(n)) continue;
            leave(n);
        }
        at = stay.isEmpty() ? null : stay.get(0);
        final List<String> come = new ArrayList<>();
        for (final String n : Tree.line(d.to())) if (!stay.contains(n)) come.add(n);
        Collections.reverse(come);
        for (final String n : come) begin(n);
        for (int i = 0; tree.states.get(at).start != null && i < tree.states.size(); i++) {
            final Took s = first(tree.states.get(at).start, at, "its start", List.of(), true);
            if (s == null) break;
            begin(s.to());
        }
        final List<String> free = asked(); // what lies around a committed state waits
        for (final Task k : tasks) {
            final boolean p = !free.contains(k.state);
            if (p != k.paused) {
                k.paused = p;
                if (p) k.pausedFor = t - k.since;
                else k.since = t - k.pausedFor;
                call(() -> host.pause(k));
            }
        }
        final String text = "t=" + t + " " + (was != null ? was : "-") + " -> " + at + " because " + d.why() + (d.at() != null ? " [" + d.at() + "]" : "");
        log.change(new Change(t, was, at, d.why(), d.at(), text));
        remember(text);
        write(text);
    }

    private void begin(final String n) {
        at = n;
        entered.put(n, t);
        final Tree.State s = tree.states.get(n);
        for (final Map.Entry<String, Expr.Node> e : s.set.entrySet()) memory.put(e.getKey(), e.getValue() == null ? null : round(value(e.getValue(), null)));
        for (final Tree.TaskSpec spec : s.tasks) {
            if (ending) break; // the task before this one was the end of it
            final Task k = new Task(spec, n, t);
            tasks.add(k);
            call(() -> host.start(k));
        }
    }

    /** A state ends: its tasks, last begun first, each off the list before the host hears of it. */
    private void leave(final String n) {
        final List<Task> theirs = new ArrayList<>(mine(n));
        Collections.reverse(theirs);
        for (final Task k : theirs) {
            tasks.remove(k);
            call(() -> host.stop(k));
        }
        left.put(n, t);
        if (tree.states.get(n).rest != 0) rests.put(n, t + tree.states.get(n).rest);
    }

    /**
     * The one way out of trouble, for a reload or a fault, as for a load: a state that stays is begun anew, and from a
     * move it begins again where the tree starts. No move is ever taken up in the middle.
     */
    public void settle(final String why) {
        if (busy) later.add(() -> settled(why));
        else whole(() -> settled(why));
    }

    private void settled(final String why) {
        if (at == null) return;
        no = new ArrayList<>();
        change(anew(why));
    }

    private Took anew(final String why) {
        final String to = tree.states.get(at).stays ? at : tree.start;
        String ended = null;
        final List<String> way = line();
        for (final String n : Tree.line(to)) if (way.contains(n) && Tree.parent(n) == null) {
            ended = n;
            break;
        }
        return new Took(to, why, null, ended);
    }

    /**
     * The files were loaded again, and this creature's tree changed: every task ends, and it begins anew in the new tree,
     * in the state it was in if that stays and is in the new tree, else where the new tree starts. Memory of the same name
     * and kind, rests, times left and the dice are kept: the gore still rests (the design's section 9). One that has not
     * had its first tick yet takes the new tree the same way, and begins at that tick.
     */
    public void reload(final Tree next, final String why) {
        if (busy) later.add(() -> renew(next, why));
        else whole(() -> renew(next, why));
    }

    /**
     * Only numbers of the tree are others now: every state, task and time goes on as it is, and what is worked out from here on
     * goes by the new ones. What a number was read for as a state or a task began stays as it began.
     */
    public void tune(final Tree next) {
        if (!next.states.keySet().equals(tree.states.keySet()) || !next.names.keySet().equals(tree.names.keySet())) throw new IllegalArgumentException("another tree, and not only other numbers");
        if (busy) later.add(() -> tree = next);
        else tree = next;
    }

    /** At its next tick it goes to that state, whatever its doors say: no rest, no need and no switch holds it back. */
    public void send(final String state) {
        if (!tree.states.containsKey(state)) throw new IllegalArgumentException("there is no state " + state);
        sent = state;
    }

    private void renew(final Tree next, final String why) {
        final boolean running = at != null;
        final String was = running ? at : wanted;
        final String to = was != null && tree.states.get(was).stays && stays(next, was) ? was : next.start;
        if (running) stopAll();
        final Map<String, Object> kept = new LinkedHashMap<>(memory);
        final Map<String, Object> known = new LinkedHashMap<>(facts);
        final Tree before = tree;
        tree = next;
        memory.clear();
        memory.putAll(next.memoryStart);
        kept.forEach((k, v) -> {
            if (sameKind(before, next, k)) recall(k, v);
        });
        rests.keySet().retainAll(next.states.keySet());
        left.keySet().retainAll(next.states.keySet());
        facts.clear();
        facts.putAll(nothing(next));
        known.forEach((k, v) -> {
            if (facts.containsKey(k) && next.facts.get(k).equals(before.facts.get(k)) && sameKind(before, next, k)) facts.put(k, v);
        });
        if (!running) {
            if (wanted != null) wanted = to;
            return;
        }
        cameFrom = at;
        at = null;
        readNow.clear(); // what was read was the old tree's
        change(new Took(to, why, null, null));
    }

    /** Whether a name is of one kind in both: the declarations may have changed with the tree's own text as it was. */
    private static boolean sameKind(final Tree before, final Tree next, final String name) {
        final Expr.Kind a = before.names.get(name);
        final Expr.Kind b = next.names.get(name);
        return a != null && b != null && a.is().equals(b.is()) && Objects.equals(a.values(), b.values());
    }

    private static boolean stays(final Tree tree, final String state) {
        return tree.states.containsKey(state) && tree.states.get(state).stays;
    }

    /** A memory taken up again, where the tree has one of that name that can hold it; else it stays as the tree begins it. */
    private void recall(final String name, final Object value) {
        if (!memory.containsKey(name)) return;
        final boolean fits = switch (tree.names.get(name).is()) {
            case "number" -> value instanceof Number;
            case "yesno" -> value instanceof Boolean;
            default -> value == null || value instanceof String;
        };
        if (fits) memory.put(name, value);
    }

    /** It died or was taken away: every task ends, nothing holds, it is in no state, and it never begins again. */
    public void end(final String why) {
        if (busy) {
            ending = true;
            later.addFirst(() -> over(why));
        } else whole(() -> over(why));
    }

    private void over(final String why) {
        ended = true;
        if (at == null) return;
        final String was = at;
        stopAll();
        at = null;
        final String text = "t=" + t + " " + was + " -> - because " + why;
        log.change(new Change(t, was, null, why, null, text));
        remember(text);
        write(text);
    }

    private void stopAll() {
        for (final String n : line()) leave(n);
    }

    /** One that comes back fresh keeps nothing but its dice: where it stands is for whoever puts it back. */
    public Saved save() {
        if (tree.fresh) return new Saved(null, Map.of(), Map.of(), Map.of(), seed, draws);
        final Map<String, Integer> r = new LinkedHashMap<>();
        rests.forEach((k, v) -> {
            if (v > t) r.put(k, v - t);
        });
        final Map<String, Integer> l = new LinkedHashMap<>();
        left.forEach((k, v) -> l.put(k, v - t));
        // before its first tick it is in no state yet: a loaded one keeps the state it was loaded with, since land may load
        // and unload without a tick, and a new one keeps none; nor does one that ended
        final String now = ended ? null : at != null ? at : wanted;
        return new Saved(now != null && tree.states.get(now).stays ? now : null, new LinkedHashMap<>(memory), r, l, seed, draws);
    }

    public static Mind load(final Tree tree, final Saved saved, final Host host, final Log log) {
        final Mind e = new Mind(tree, saved.seed(), host, log);
        e.draws = saved.draws();
        e.wanted = tree.start;
        if (tree.fresh) return e;
        saved.rests().forEach((k, v) -> {
            if (tree.states.containsKey(k)) e.rests.put(k, v);
        });
        saved.left().forEach((k, v) -> {
            if (tree.states.containsKey(k)) e.left.put(k, v);
        });
        saved.memory().forEach(e::recall);
        if (saved.at() != null && stays(tree, saved.at())) e.wanted = saved.at();
        return e;
    }

    /** The clock set to the tick before the next, as after a load: every time the mind keeps moves with it. */
    public void resumeAt(final int tick) {
        final int by = tick - t;
        t = tick;
        rests.replaceAll((k, v) -> v + by);
        left.replaceAll((k, v) -> v + by);
        entered.replaceAll((k, v) -> v + by);
        for (final Task k : tasks) k.since += by;
    }

    /**
     * Why it did or did not go to a state at a tick, the mind standing as it was at the tick before: each door that
     * leads there, shut (and by what), open and refused (and why), taken, or beaten by another.
     */
    public String why(final int tick, final Map<String, ?> given, final String want) {
        t = tick;
        no = new ArrayList<>();
        lost.clear();
        for (final Map.Entry<String, ?> e : given.entrySet()) facts.put(e.getKey(), round(e.getValue()));
        final List<String> out = new ArrayList<>();
        out.add("t=" + tick + ", in " + at + ":");
        final Took took = door();
        final List<Map.Entry<String, List<Tree.Door>>> lists = new ArrayList<>();
        lists.add(Map.entry("", tree.anytime));
        for (final String m : line()) lists.add(Map.entry(m, tree.states.get(m).go));
        for (final Map.Entry<String, List<Tree.Door>> l : lists) {
            final String n = l.getKey().isEmpty() ? null : l.getKey();
            for (final Tree.Door d : l.getValue()) {
                final List<Object[]> each = new ArrayList<>();
                if (d.pick == null) each.add(new Object[] {d.to, d.when, d.at});
                else for (final Tree.Choice c : d.of) each.add(new Object[] {c.to, c.when, c.at});
                for (final Object[] o : each) {
                    final String to = (String) o[0];
                    final Expr.Node when = (Expr.Node) o[1];
                    final String at2 = (String) o[2];
                    if (!to.equals(want) && !Tree.line(to).contains(want)) continue;
                    final String bar = bars(to);
                    if (when != null && !ask(when, n)) out.add("  " + at2 + " was shut: not " + not(when, n));
                    else if (bar != null) out.add("  " + at2 + " was open, and refused: " + bar);
                    else if (took != null && at2.equals(took.at())) out.add("  " + at2 + " was taken");
                    else out.add("  " + at2 + " was open, and " + (took == null ? "nothing" : took.at()) + " came first: to " + (took == null ? "nowhere" : took.to()) + " because " + (took == null ? "" : took.why()));
                }
            }
        }
        if (out.size() == 1) out.add("  no door there leads to " + want);
        return String.join("\n", out);
    }

    // ---- for one who only looks on ----

    /** Somebody looks on, or nobody does any more: only meanwhile is it kept when each fact was read. It changes nothing else. */
    public void watched(final boolean on) {
        if (on != (readAt != null)) readAt = on ? new LinkedHashMap<>() : null;
    }

    /** The tick at which a fact was last read since somebody looks on; -1 for not yet. */
    public int readAt(final String fact) {
        final Integer when = readAt == null ? null : readAt.get(fact);
        return when == null ? -1 : when;
    }

    /**
     * A fact, memory or number as the mind last knew it. Unlike {@link #get(String)} it reads nothing of the source, since a source
     * may remember that it was asked, and it draws nothing. What the mind counts itself ({@code time_here}, {@code since_state}) is
     * null here: {@link #entered(String)} and {@link #left()} tell it.
     */
    public Object known(final String name) {
        if (tree.numbers.containsKey(name)) return tree.numbers.get(name);
        return memory.containsKey(name) ? memory.get(name) : facts.get(name);
    }

    /** A number setting worked out of what is {@link #known}; {@code otherwise} when it was left out. */
    public double knownNumber(final Object setting, final double otherwise) {
        if (setting == null) return otherwise;
        return setting instanceof Number n ? n.doubleValue() : Expr.num(Expr.run(Expr.parse(String.valueOf(setting)), this::known));
    }

    /** The tick at which each state was last left. */
    public Map<String, Integer> left() {
        return Collections.unmodifiableMap(left);
    }

    /** The tick until which each state rests; one that is past rests no more. */
    public Map<String, Integer> rests() {
        return Collections.unmodifiableMap(rests);
    }

    public String at() {
        return at;
    }

    public int t() {
        return t;
    }

    public Tree tree() {
        return tree;
    }

    public List<Task> tasks() {
        return Collections.unmodifiableList(tasks);
    }

    public Map<String, Object> memory() {
        return Collections.unmodifiableMap(memory);
    }

    /** The tick at which an active state was entered; null for one that is not. */
    public Integer entered(final String state) {
        return entered.get(state);
    }

    /** The last 20 lines of its log, for a fault report (the design's section 8). */
    public List<String> recent() {
        return List.copyOf(recent);
    }
}
