package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Stories, logs and their replay (docs/engine.md): a story is facts by tick with what is
 * expected; its log holds every fact that changed, everything the world told, every change of state and refusal, and
 * plays again to the same lines. The trial's {@code tree.js} play, again and why, their words kept.
 */
public final class Stories {
    private static final Pattern HEAD = Pattern.compile("^tree (\\S+) seed (-?\\d+)");
    /** The second line of a log that began in the middle of a creature's life: what was kept of it. */
    private static final String FROM = "from ";
    /** A number that somebody turned meanwhile. */
    private static final String TUNED = "tuned ";
    private static final String TRIED = "tried ";
    private static final Pattern ROW = Pattern.compile("^t=(\\d+) (.*)$");
    private static final Pattern NUMBER = Pattern.compile("^-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?$");

    private Stories() {
    }

    // ---- the log ----

    /**
     * A fact's value as the log writes it. Read back by the fact's kind, only a creature or a place named "none" (or
     * one whose name begins with a quote) would come back as something else, so only such a name is written in single
     * quotes: a player named "none" stays a name. Every other value is written as the trial wrote it.
     */
    static String say(final Tree tree, final String name, final Object v) {
        final Expr.Kind k = tree.names.get(name);
        final boolean thing = k != null && (k.is().equals("creature") || k.is().equals("place") || k.is().equals("crossing"));
        if (thing && v instanceof String s && (s.equals("none") || s.startsWith("'"))) return "'" + s + "'";
        return Expr.say(v);
    }

    /** A fact's value as the log is read back, by the fact's kind: a player named "none" or "12345" stays a name. */
    static Object unsay(final Tree tree, final String name, final String s) {
        if (s.length() >= 2 && s.startsWith("'") && s.endsWith("'")) return s.substring(1, s.length() - 1);
        final Expr.Kind k = tree.names.get(name);
        final String is = k == null ? "" : k.is();
        switch (is) {
            case "number":
                return NUMBER.matcher(s).matches() ? Double.valueOf(s) : null;
            case "yesno":
                return s.equals("yes");
            case "one_of":
                return s;
            case "creature", "place", "crossing":
                return s.equals("none") ? null : s;
            default:
                if (s.equals("none")) return null;
                if (s.equals("yes")) return Boolean.TRUE;
                if (s.equals("no")) return Boolean.FALSE;
                return NUMBER.matcher(s).matches() ? Double.valueOf(s) : s;
        }
    }

    /** Writes a log: a head line, then for each tick the facts that changed and what the world told. */
    public static final class Recorder {
        public final List<String> lines = new ArrayList<>();
        private final Map<String, String> was = new LinkedHashMap<>();
        private final Tree tree;

        public Recorder(final Tree tree, final String treePath, final long seed) {
            this.tree = tree;
            lines.add("tree " + treePath + " seed " + seed);
        }

        /** Of a creature that lives already: its log begins as a load of what is kept of it does. */
        public Recorder(final Tree tree, final String treePath, final Mind.Saved from) {
            this(tree, treePath, from.seed());
            final Json.Obj o = new Json.Obj();
            o.put("at", from.at());
            o.put("memory", new LinkedHashMap<>(from.memory()));
            o.put("rests", numbers(from.rests()));
            o.put("left", numbers(from.left()));
            o.put("draws", (double) from.draws());
            lines.add(FROM + Json.write(o));
        }

        private static Map<String, Object> numbers(final Map<String, Integer> of) {
            final Map<String, Object> out = new LinkedHashMap<>();
            of.forEach((k, v) -> out.put(k, (double) v));
            return out;
        }

        public void tick(final int t, final Map<String, Object> facts, final Map<String, Object> tells) {
            final List<String> diff = new ArrayList<>();
            for (final Map.Entry<String, Object> e : facts.entrySet()) {
                final String v = say(tree, e.getKey(), Mind.round(e.getValue()));
                if (!v.equals(was.get(e.getKey()))) {
                    was.put(e.getKey(), v);
                    diff.add(e.getKey() + "=" + v);
                }
            }
            if (!diff.isEmpty()) lines.add("t=" + t + " facts " + String.join(" ", diff));
            if (!tells.isEmpty()) lines.add("t=" + t + " world " + Json.write(tells));
        }
    }

    /** The tells a step or a world line holds, for the mind. */
    @SuppressWarnings("unchecked")
    static Mind.Tells tells(final Map<String, Object> raw) {
        final Map<String, String> fail = new LinkedHashMap<>();
        if (raw.get("fail") instanceof Map<?, ?> m) m.forEach((k, v) -> fail.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
        final List<String> done = new ArrayList<>();
        if (raw.get("done") instanceof List<?> l) l.forEach(x -> done.add(String.valueOf(x)));
        final Map<String, String> lose = new LinkedHashMap<>();
        if (raw.get("lose") instanceof Map<?, ?> m) m.forEach((k, v) -> lose.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
        final Double roll = raw.get("roll") instanceof Number n ? n.doubleValue() : null;
        return new Mind.Tells(fail, done, lose, roll);
    }

    // ---- a story ----

    /** What a story gave: the story as read, what went otherwise than told, and its log. */
    public record Played(Json.Obj story, List<String> wrong, List<String> lines) {
    }

    public static Played play(final Path file, final Path logTo, final List<Path> declares) {
        final Path story0 = file.toAbsolutePath().normalize();
        final Json.Obj story = (Json.Obj) Json.parse(Load.text(story0));
        final Path treeFile = story0.getParent().resolve(String.valueOf(story.get("tree"))).normalize();
        final Tree tree = Load.tree(treeFile, declares);
        final long seed = story.get("seed") instanceof Number n && n.doubleValue() != 0 ? (long) n.doubleValue() : 1;
        final Path from = logTo != null ? logTo.toAbsolutePath().normalize().getParent() : story0.getParent();
        final Recorder rec = new Recorder(tree, from.relativize(treeFile).toString().replace('\\', '/'), seed);
        final Set<Mind.Task> running = new HashSet<>();
        final List<String> wrong = new ArrayList<>();
        final Mind.Host host = new Mind.Host() {
            @Override
            public void start(final Mind.Task task) {
                running.add(task);
            }

            @Override
            public void stop(final Mind.Task task) {
                if (!running.remove(task)) wrong.add("stopped " + task.type() + " of " + task.state + ", which was not running");
            }
        };
        final Mind.Log log = rec.lines::add;
        Mind e = new Mind(tree, seed, host, log);
        final Map<String, Object> facts = new LinkedHashMap<>(Mind.nothing(tree));
        if (story.get("facts") instanceof Json.Obj f) facts.putAll(f);
        final List<Json.Obj> steps = new ArrayList<>();
        for (final Object s : (List<?>) story.get("steps")) steps.add((Json.Obj) s);
        int end = story.get("end") instanceof Number n ? (int) n.doubleValue() : 0;
        for (final Json.Obj s : steps) end = Math.max(end, (int) Expr.num(s.get("at")));
        for (int t = 1; t <= end; t++) {
            final int now = t;
            final List<Json.Obj> step = steps.stream().filter(s -> (int) Expr.num(s.get("at")) == now).toList();
            final Map<String, Object> tells = new LinkedHashMap<>();
            for (final Json.Obj s : step) {
                if (s.get("facts") instanceof Json.Obj f) f.forEach(facts::put);
                for (final String k : List.of("fail", "done", "lose", "roll")) if (s.containsKey(k)) tells.put(k, s.get(k));
                if (s.get("settle") instanceof String why) {
                    tells.put("settle", why);
                    e.settle(why);
                }
                if (Boolean.TRUE.equals(s.get("save_and_load"))) {
                    final Mind.Saved kept = e.save();
                    running.clear();
                    e = Mind.load(tree, kept, host, log);
                    e.resumeAt(t - 1);
                }
            }
            rec.tick(t, facts, tells);
            e.tick(facts, tells(tells));
            for (final Json.Obj s : step) {
                if (s.get("expect") instanceof String want && !want.equals(e.at())) wrong.add("t=" + t + ": expected " + want + ", and it is in " + e.at());
                if (s.get("holds") instanceof Json.Obj h) {
                    final Map<String, Object> held = e.holds();
                    for (final Map.Entry<String, Object> x : h.entrySet()) {
                        final String got = held.containsKey(x.getKey()) ? Json.write(held.get(x.getKey())) : "null";
                        if (!got.equals(Json.write(x.getValue()))) wrong.add("t=" + t + ": expected " + x.getKey() + " " + Json.write(x.getValue()) + ", and it is " + (held.containsKey(x.getKey()) ? got : "nothing"));
                    }
                }
            }
            final Set<Mind.Task> want = new HashSet<>(e.tasks());
            if (!want.equals(running)) wrong.add("t=" + t + ": the tasks running are not the active states' own");
        }
        final long changes = rec.lines.stream().filter(l -> l.contains(" -> ")).count();
        if (story.get("most_changes") instanceof Number most && changes > most.doubleValue()) wrong.add("changed " + changes + " times, and at most " + Json.number(most.doubleValue()) + " were expected");
        if (story.get("runs_on") instanceof String type && e.tasks().stream().filter(k -> k.type().equals(type) && k.since() <= 10 + 60).count() != 1) wrong.add(type + " was begun anew");
        rec.lines.add("t=" + end + " end");
        if (logTo != null) write(logTo, String.join("\n", rec.lines) + "\n");
        return new Played(story, wrong, rec.lines);
    }

    static void write(final Path p, final String text) {
        try {
            if (p.toAbsolutePath().getParent() != null) Files.createDirectories(p.toAbsolutePath().getParent());
            Files.writeString(p, text, StandardCharsets.UTF_8);
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // ---- a log played again ----

    /** A log played again: the mind as it ended, the change and refusal lines the log holds, and those that came out. */
    public record Again(Mind mind, List<String> told, List<String> got, Tree tree) {
        public boolean same() {
            return told.equals(got);
        }
    }

    private record Row(Map<String, Object> facts, Map<String, Object> tells, List<Json.Obj> tuned, List<Json.Obj> tried) {
        Row() {
            this(new LinkedHashMap<>(), new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

    /** All that is switched off in its tree from then on, as its log says it. */
    public static String switched(final Collection<String> off, final String by) {
        return tried("off", off.stream().sorted().toList(), by);
    }

    /** That somebody sends it to a state, as its log says it. */
    public static String sent(final String state, final String by) {
        return tried("do", state, by);
    }

    private static String tried(final String what, final Object is, final String by) {
        final Json.Obj o = new Json.Obj();
        o.put(what, is);
        o.put("by", by);
        return TRIED + Json.write(o);
    }

    /** A number of a creature's files that somebody turned while it lived, as its log says it. The file by its name beside the tree. */
    public static String tuned(final String file, final List<String> place, final double from, final double to, final String by) {
        final Json.Obj o = new Json.Obj();
        o.put("file", file);
        o.put("place", List.copyOf(place));
        o.put("from", from);
        o.put("to", to);
        o.put("by", by);
        return TUNED + Json.write(o);
    }

    /** The tree from that tick on. A file that does not lie beside it, such as its group's, changes nothing of its own mind. */
    private static Tree tuned(final Tree tree, final Path file, final List<Json.Obj> turned, final Map<String, String> texts) {
        final String own = file.getFileName().toString();
        texts.putIfAbsent(own, Load.text(file));
        boolean other = false;
        for (final Json.Obj o : turned) {
            final String name = String.valueOf(o.get("file"));
            if (name.indexOf(':') >= 0) continue; // one by its id lies in another place, and no path may hold that sign
            final Path at = file.getParent().resolve(name);
            if (!texts.containsKey(name) && !Files.isRegularFile(at)) continue;
            texts.put(name, Json.put(texts.containsKey(name) ? texts.get(name) : Load.text(at), ((List<?>) o.get("place")).stream().map(String::valueOf).toList(), Expr.num(o.get("to"))));
            other = true;
        }
        return other ? Load.tree(tree, file, texts) : tree;
    }

    public static Again again(final Path log, final int upto, final List<Path> declares) {
        final List<String> rows = new ArrayList<>(Load.text(log).lines().filter(l -> !l.isEmpty()).toList());
        final Matcher head = HEAD.matcher(rows.isEmpty() ? "" : rows.get(0));
        if (!head.find()) throw new IllegalArgumentException(log.getFileName() + " is not a log: its first line must be \"tree <file> seed <n>\"");
        final Path file = log.toAbsolutePath().normalize().getParent().resolve(head.group(1)).normalize();
        Tree tree = Load.tree(file, declares);
        final Map<Integer, Row> at = new TreeMap<>();
        final List<String> told = new ArrayList<>();
        int last = 0;
        for (final String r : rows.subList(1, rows.size())) {
            final Matcher m = ROW.matcher(r);
            if (!m.find()) continue;
            final int t = Integer.parseInt(m.group(1));
            final Row row = at.computeIfAbsent(t, k -> new Row());
            last = Math.max(last, t);
            final String rest = m.group(2);
            if (rest.startsWith("facts ")) {
                for (final String p : rest.substring(6).split(" ")) {
                    final int eq = p.indexOf('=');
                    row.facts().put(p.substring(0, eq), unsay(tree, p.substring(0, eq), p.substring(eq + 1)));
                }
            } else if (rest.startsWith("world ")) {
                row.tells().putAll((Json.Obj) Json.parse(rest.substring(6)));
            } else if (rest.startsWith(TUNED)) {
                row.tuned().add((Json.Obj) Json.parse(rest.substring(TUNED.length())));
            } else if (rest.startsWith(TRIED)) {
                row.tried().add((Json.Obj) Json.parse(rest.substring(TRIED.length())));
            } else if (rest.startsWith("end")) {
                last = t;
            } else told.add(r);
        }
        final List<String> got = new ArrayList<>();
        final long seed = Long.parseLong(head.group(2));
        final Mind e = rows.size() > 1 && rows.get(1).startsWith(FROM) ? Mind.load(tree, saved(rows.get(1).substring(FROM.length()), seed), null, got::add) : new Mind(tree, seed, null, got::add);
        final Map<String, String> texts = new LinkedHashMap<>();
        for (int t = 1; t <= Math.min(last, upto); t++) {
            final Row row = at.getOrDefault(t, new Row());
            if (!row.tuned().isEmpty()) {
                tree = tuned(tree, file, row.tuned(), texts).without(tree.off);
                e.tune(tree);
            }
            for (final Json.Obj o : row.tried()) {
                if (o.get("do") instanceof String state) e.send(state);
                if (!(o.get("off") instanceof List<?> off)) continue;
                tree = tree.without(off.stream().map(String::valueOf).collect(Collectors.toSet()));
                e.tune(tree);
            }
            if (row.tells().get("settle") instanceof String why) e.settle(why);
            e.tick(row.facts(), tells(row.tells()));
        }
        return new Again(e, told, got, tree);
    }

    private static Mind.Saved saved(final String text, final long seed) {
        final Json.Obj o = (Json.Obj) Json.parse(text);
        return new Mind.Saved((String) o.get("at"), (Json.Obj) o.get("memory"), ticks(o.get("rests")), ticks(o.get("left")), seed, (int) Expr.num(o.get("draws")));
    }

    private static Map<String, Integer> ticks(final Object of) {
        final Map<String, Integer> out = new LinkedHashMap<>();
        ((Json.Obj) of).forEach((k, v) -> out.put(k, (int) Expr.num(v)));
        return out;
    }

    /** Every fact as it stood at a tick, from a log's fact lines. */
    static Map<String, Object> factsAt(final Tree tree, final Path log, final int t) {
        final Map<String, Object> f = new LinkedHashMap<>();
        for (final String r : Load.text(log).lines().toList()) {
            final Matcher m = Pattern.compile("^t=(\\d+) facts (.*)$").matcher(r);
            if (m.find() && Integer.parseInt(m.group(1)) <= t) {
                for (final String p : m.group(2).split(" ")) {
                    final int eq = p.indexOf('=');
                    f.put(p.substring(0, eq), unsay(tree, p.substring(0, eq), p.substring(eq + 1)));
                }
            }
        }
        return f;
    }

    /** Why it did or did not go to that state at that tick. */
    public static String why(final Path log, final String want, final int t, final List<Path> declares) {
        final Again a = again(log, t - 1, declares);
        if (!a.tree().states.containsKey(want)) return "there is no state \"" + want + "\" in " + a.tree().file;
        final Map<String, Object> known = factsAt(a.tree(), log, t);
        final String told = a.mind().why(t, known, want);
        // a fact is read only when a door asks: what the log never names is shown as with nobody about
        final List<String> unread = Mind.nothing(a.tree()).keySet().stream().filter(n -> !known.containsKey(n) && Pattern.compile("\\b" + n + "\\b").matcher(told).find()).toList();
        return unread.isEmpty() ? told : told + "\n  not in the log by then, so shown as with nobody about: " + String.join(", ", unread);
    }
}
