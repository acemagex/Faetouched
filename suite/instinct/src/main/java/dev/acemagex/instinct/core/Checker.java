package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Reads a tree file and says everything wrong with it: where, what, and the cure (docs/engine.md). A
 * tree with a fault is not run. The trial's {@code check.js}, its words kept, with keys written twice named by their
 * place, JSON faults by line and column, and units.
 */
public final class Checker {
    private static final List<String> TOP = List.of("format", "creature", "says", "body", "area", "comes_back", "start", "numbers", "facts", "memory", "anytime", "states");
    private static final List<String> STATE = List.of("says", "needs", "rest", "set", "while", "do", "start", "go", "ignores", "commits", "stays", "most", "then", "otherwise");
    /** What a body file may say of how it goes, beside its box and its paces. */
    private static final List<String> WAY = List.of("turn", "length", "drop", "jump", "wade", "dives", "precision", "search", "eager");
    /** The moves among that, each with its numbers; the first of each must be there. */
    private static final Map<String, List<String>> MOVES = Map.of("leap", List.of("far", "near", "up", "down", "run", "high", "level", "carried", "gravity", "ticks", "ticks_a_block"), "climb", List.of("up", "ticks", "high", "level", "whole"));
    /** The numbers of one that flies; none may be left at 0 but the first. */
    private static final List<String> FLY = List.of("over", "up", "down", "gather", "search");
    /** What stands beside that: the rest is for one that walks. */
    private static final List<String> FLY_BESIDE = List.of("turn", "precision");
    /** The numbers of one that swims; only the time it stays under may be 0. */
    private static final List<String> SWIM = List.of("draft", "share", "up", "down", "under", "out");
    /** Places it may look at for a way at the least and the most. */
    private static final int MOST_LEAST = 100;
    /** Blocks from its home to every side that an area may have. */
    private static final int FARTHEST = 256;
    private static final int MOST_MOST = 100000;
    /** Those of them that are a share. */
    private static final List<String> WAY_SHARE = List.of("precision", "eager");
    /** The numbers of a move that may be 0, but for the first of each. */
    private static final List<String> MOVE_NONE = List.of("near", "up", "down", "run", "level", "carried", "whole", "ticks_a_block");
    private static final Pattern NAME = Pattern.compile("^[a-z][a-z0-9_]*$");
    private static final Pattern STATE_NAME = Pattern.compile("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*$");

    /** What a check gives: the tree (null when it could not be read), its faults and what to look at. */
    public record Result(Tree tree, List<String> errors, List<String> warnings) {
        public boolean good() {
            return errors.isEmpty();
        }
    }

    private Checker() {
    }

    /**
     * Checks a tree file's text. {@code beside} reads a file the tree names (its body), relative to it, or returns null
     * when there is none.
     */
    public static Result check(final String name, final String text, final Vocabulary vocabulary, final Function<String, String> beside) {
        return new Run(name, text, vocabulary, beside).go();
    }

    /** The near name, or the list of names: ": did you mean "x"?" or ". There are: a, b". */
    public static String near(final String word, final Collection<String> list) {
        String best = null;
        int bestD = Integer.MAX_VALUE;
        for (final String w : list) {
            final int d = distance(word, w);
            if (d < bestD) {
                bestD = d;
                best = w;
            }
        }
        if (best != null && bestD <= Math.max(2, word.length() / 3.0)) return ": did you mean \"" + best + "\"?";
        return ". There are: " + String.join(", ", list);
    }

    static int distance(final String a, final String b) {
        final int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int last = row[0]++;
            for (int j = 1; j <= b.length(); j++) {
                final int was = row[j];
                row[j] = Math.min(Math.min(row[j] + 1, row[j - 1] + 1), last + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                last = was;
            }
        }
        return row[b.length()];
    }

    private static final class Run {
        final String file;
        final String text;
        final Vocabulary voc;
        final Function<String, String> beside;
        final List<String> errors = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        final Tree tree = new Tree();
        final Map<String, String> from = new LinkedHashMap<>();
        final Set<String> used = new HashSet<>();
        Json.Obj raw;
        String bodyName;

        Run(final String file, final String text, final Vocabulary voc, final Function<String, String> beside) {
            this.file = file;
            this.text = text;
            this.voc = voc;
            this.beside = beside;
        }

        void err(final String where, final String what) {
            errors.add(where + ": " + what);
        }

        void warn(final String where, final String what) {
            warnings.add(where + ": " + what);
        }

        Json.Obj obj(final Object o) {
            return o instanceof Json.Obj j ? j : new Json.Obj();
        }

        void keys(final Object o, final List<String> allowed, final String where) {
            if (!(o instanceof Json.Obj j)) return;
            for (final String k : j.keySet()) if (!allowed.contains(k)) err(where, "there is no \"" + k + "\" here" + near(k, allowed));
        }

        Result go() {
            tree.file = file.replace('\\', '/').substring(file.replace('\\', '/').lastIndexOf('/') + 1);
            tree.vocabulary = voc;
            final Json.Read read;
            try {
                read = Json.read(text);
            } catch (final Json.Bad ex) {
                return new Result(null, List.of("the file: not JSON: " + ex.getMessage()), warnings);
            }
            for (final String[] t : read.twice()) {
                final String place = t[0].startsWith("states.") ? t[0].substring(7) : t[0];
                err(place, "\"" + t[1] + "\" is written twice; the second would silently replace the first");
            }
            if (!(read.value() instanceof Json.Obj o)) return new Result(null, List.of("the file: must be an object: { \"format\": 1, ... }"), warnings);
            raw = o;
            keys(raw, TOP, "the file");
            if (!Double.valueOf(1).equals(raw.get("format"))) err("format", "must be 1");
            for (final String k : List.of("start", "facts", "states")) if (raw.get(k) == null) err("the file", "needs \"" + k + "\"");
            if (!errors.isEmpty()) return new Result(null, errors, warnings);
            if (!(raw.get("facts") instanceof Json.Obj) || !(raw.get("states") instanceof Json.Obj)) {
                if (!(raw.get("facts") instanceof Json.Obj)) err("facts", "must be an object of names");
                if (!(raw.get("states") instanceof Json.Obj)) err("states", "must be an object of states, by their full names");
                return new Result(null, errors, warnings);
            }
            body();
            names();
            for (final Map.Entry<String, Object> f : obj(raw.get("facts")).entrySet()) {
                final Json.Obj spec = voc.facts.get(String.valueOf(obj(f.getValue()).get("type")));
                if (spec != null) settings("facts." + f.getKey(), obj(f.getValue()), obj(spec.get("settings")), null);
            }
            area();
            states();
            if (!errors.isEmpty()) return new Result(tree, errors, warnings);
            shape();
            way();
            doors();
            for (final String n : obj(raw.get("numbers")).keySet()) if (!used.contains(n)) warn("numbers." + n, "is used nowhere");
            for (final String n : obj(raw.get("facts")).keySet()) if (!used.contains(n)) warn("facts." + n, "is used nowhere");
            return new Result(tree, errors, warnings);
        }

        // ---- the body ----

        void body() {
            bodyName = raw.get("body") instanceof String s ? s : "the body file";
            if (raw.get("body") == null) return;
            final String t = raw.get("body") instanceof String s ? beside.apply(s) : null;
            final Object b;
            try {
                b = t == null ? null : Json.parse(t);
            } catch (final Json.Bad ex) {
                err("body", "cannot read " + raw.get("body") + ": " + ex.getMessage());
                return;
            }
            if (!(b instanceof Json.Obj bo)) {
                err("body", "cannot read " + raw.get("body"));
                return;
            }
            // the body is checked too: a clip with no length would never end
            final String b0 = "body (" + bodyName + ")";
            for (final Map.Entry<String, Object> e : obj(bo.get("paces")).entrySet()) {
                if (!(e.getValue() instanceof Double d) || d < 0) err(b0, "paces." + e.getKey() + " must be a number of blocks a tick, 0 or more");
                tree.body.paces.put(e.getKey(), Expr.num(e.getValue()));
            }
            for (final Map.Entry<String, Object> e : obj(bo.get("boxes")).entrySet()) {
                if (!(e.getValue() instanceof List<?> l) || l.size() != 2 || !(l.get(0) instanceof Double w) || !(l.get(1) instanceof Double h) || w <= 0 || h <= 0) err(b0, "boxes." + e.getKey() + " must be [width, height] in blocks");
                tree.body.boxes.put(e.getKey(), e.getValue());
            }
            for (final Map.Entry<String, Object> e : obj(bo.get("clips")).entrySet()) {
                final Json.Obj c = obj(e.getValue());
                final boolean whole = c.get("ticks") instanceof Double d && d >= 1 && d == Math.rint(d);
                if (!whole) err(b0, "clips." + e.getKey() + ".ticks must be a whole number of ticks, 1 or more");
                final int ticks = (int) Expr.num(c.get("ticks"));
                final Map<String, Integer> marks = new LinkedHashMap<>();
                for (final Map.Entry<String, Object> m : obj(c.get("marks")).entrySet()) {
                    final boolean ok = m.getValue() instanceof Double d && d >= 0 && d == Math.rint(d) && (!whole || d <= ticks);
                    if (!ok) err(b0, "clips." + e.getKey() + ".marks." + m.getKey() + " must be a whole tick within the clip, 0 to " + ticks);
                    marks.put(m.getKey(), (int) Expr.num(m.getValue()));
                }
                if (c.get("carries") != null && !(c.get("carries") instanceof Double d && d >= 0)) err(b0, "clips." + e.getKey() + ".carries must be a number of blocks a tick, 0 or more");
                tree.body.clips.put(e.getKey(), new Tree.Clip(ticks, marks, Expr.num(c.get("carries"))));
            }
            if (bo.get("steep") != null) {
                final List<String> keys = List.of("rise", "within", "level", "ahead");
                final Json.Obj s = obj(bo.get("steep"));
                final boolean whole = s.keySet().equals(new java.util.LinkedHashSet<>(keys)) && keys.stream().allMatch(k -> s.get(k) instanceof Double d && d >= 0);
                if (!whole) err(b0, "steep must have rise, within, level and ahead, each a number of blocks");
                else tree.body.steep = keys.stream().mapToDouble(k -> (Double) s.get(k)).toArray();
            }
            if (bo.get("front") != null) {
                if (!(bo.get("front") instanceof List<?> l) || l.size() != 2 || !(l.get(0) instanceof Double from) || !(l.get(1) instanceof Double to) || from < 0 || to <= from) err(b0, "front must be [from, to] in blocks aside of its middle, the second the larger");
                else tree.body.front = new double[] {from, to};
            }
            if (bo.get("way") != null) {
                tree.body.way = new LinkedHashMap<>();
                tree.body.moves = new LinkedHashMap<>();
                if (!(bo.get("way") instanceof Json.Obj)) err(b0, "way must be an object: {} for a body as its box and its paces say");
                for (final Map.Entry<String, Object> e : obj(bo.get("way")).entrySet()) {
                    if (e.getKey().equals("fly")) {
                        fly(b0, e.getValue());
                        continue;
                    }
                    if (e.getKey().equals("swim")) {
                        swim(b0, e.getValue());
                        continue;
                    }
                    if (MOVES.containsKey(e.getKey())) {
                        move(b0, e.getKey(), e.getValue());
                        continue;
                    }
                    final boolean share = WAY_SHARE.contains(e.getKey());
                    final boolean none = share || List.of("drop", "jump", "wade", "dives").contains(e.getKey()); // what it may do not at all
                    if (!WAY.contains(e.getKey())) err(b0, "way." + e.getKey() + " is not known" + near(e.getKey(), java.util.stream.Stream.concat(WAY.stream(), java.util.stream.Stream.concat(MOVES.keySet().stream(), java.util.stream.Stream.of("fly", "swim")).sorted()).toList()));
                    else if (!(e.getValue() instanceof Double d) || d < 0 || d == 0 && !none || d > 1 && share) err(b0, "way." + e.getKey() + " must be a number " + (share ? "from 0 to 1" : e.getKey().equals("dives") ? "of times, 0 or more" : none ? "of blocks, 0 or more" : "above 0"));
                    else if (e.getKey().equals("search") && (d < MOST_LEAST || d > MOST_MOST)) err(b0, "way.search must be a number of places from " + MOST_LEAST + " to " + MOST_MOST + ": about two thousand cost a millisecond");
                    else tree.body.way.put(e.getKey(), d);
                }
                if (obj(bo.get("way")).containsKey("fly")) for (final String k : obj(bo.get("way")).keySet()) if (!k.equals("fly") && !FLY_BESIDE.contains(k) && (WAY.contains(k) || MOVES.containsKey(k) || k.equals("swim"))) err(b0, "way." + k + (k.equals("search") ? " is for one that walks: one that flies has way.fly.search" : " is for one that walks, and way.fly says that it flies"));
                if (obj(bo.get("way")).containsKey("swim")) {
                    if (obj(bo.get("way")).get("dives") instanceof Double d && d > 0) err(b0, "way.dives is for one that goes along the bottom, and way.swim says that it swims");
                    if (obj(bo.get("way")).containsKey("wade")) err(b0, "way.wade is for one that does not swim: way.swim.draft says how deep this one wades");
                }
                if (tree.body.paces.values().stream().noneMatch(p -> p > 0)) err(b0, "way needs a pace above 0");
            }
        }

        /** That it flies on its way, and how. */
        private void fly(final String b0, final Object value) {
            tree.body.fly = new LinkedHashMap<>();
            if (!(value instanceof Json.Obj o)) {
                err(b0, "way.fly must be an object: {} for one that flies by the numbers that are there");
                return;
            }
            for (final Map.Entry<String, Object> e : o.entrySet()) {
                final String k = e.getKey();
                final boolean none = k.equals("over");
                if (!FLY.contains(k)) err(b0, "way.fly." + k + " is not known" + near(k, FLY));
                else if (!(e.getValue() instanceof Double d) || d < 0 || d == 0 && !none) err(b0, "way.fly." + k + " must be a number " + (none ? "of blocks, 0 or more" : "above 0"));
                else if (k.equals("search") && (d < MOST_LEAST || d > MOST_MOST)) err(b0, "way.fly.search must be a number of places from " + MOST_LEAST + " to " + MOST_MOST);
                else tree.body.fly.put(k, d);
            }
        }

        /** That it swims on its way, and how. */
        private void swim(final String b0, final Object value) {
            tree.body.swim = new LinkedHashMap<>();
            if (!(value instanceof Json.Obj o)) {
                err(b0, "way.swim must be an object: {} for one that swims by the numbers that are there");
                return;
            }
            for (final Map.Entry<String, Object> e : o.entrySet()) {
                final String k = e.getKey();
                final boolean none = k.equals("under");
                final boolean share = k.equals("share");
                if (!SWIM.contains(k)) err(b0, "way.swim." + k + " is not known" + near(k, SWIM));
                else if (!(e.getValue() instanceof Double d) || d < 0 || d == 0 && !none || d > 1 && share) err(b0, "way.swim." + k + " must be a number " + (none ? "of ticks, 0 or more" : share ? "above 0, and no more than 1" : "above 0"));
                else tree.body.swim.put(k, d);
            }
        }

        /** A move of its own way-finding: how far, how high and how long it is. */
        private void move(final String b0, final String name, final Object value) {
            final List<String> keys = MOVES.get(name);
            final Map<String, Double> out = new LinkedHashMap<>();
            if (!(value instanceof Json.Obj o) || !(o.get(keys.get(0)) instanceof Double)) {
                err(b0, "way." + name + " must be an object with \"" + keys.get(0) + "\", a number of blocks");
                return;
            }
            for (final Map.Entry<String, Object> e : o.entrySet()) {
                final boolean none = MOVE_NONE.contains(e.getKey()) && !e.getKey().equals(keys.get(0));
                if (!keys.contains(e.getKey())) err(b0, "way." + name + "." + e.getKey() + " is not known" + near(e.getKey(), keys));
                else if (!(e.getValue() instanceof Double d) || d < 0 || d == 0 && !none) err(b0, "way." + name + "." + e.getKey() + " must be a number " + (none ? "0 or above" : "above 0"));
                else out.put(e.getKey(), d);
            }
            if (name.equals("leap") && out.containsKey("far") && out.getOrDefault("near", 1.0) + 1 > out.get("far")) err(b0, "way.leap.far must be at least a block more than way.leap.near, which is 1 where it is left out");
            if (out.getOrDefault("whole", 0.0) >= 0.5) err(b0, "way.climb.whole must be less than 0.5: no height is farther than that from a whole number of blocks");
            if (out.getOrDefault("carried", 0.0) > out.getOrDefault("near", 1.0)) err(b0, "way.leap.carried must be no more than way.leap.near, which is 1 where it is left out: a leap goes through the air first");
            tree.body.moves.put(name, out);
        }

        // ---- the names a condition may use ----

        void name(final String n, final String kind, final Expr.Kind is) {
            if (!NAME.matcher(n).matches()) err(kind + " " + n, "a name is lower-case letters, digits and _");
            if (tree.names.containsKey(n)) err(kind + " " + n, "the name is taken (" + from.get(n) + ")");
            tree.names.put(n, is);
            from.put(n, kind);
        }

        String unit(final Object u, final String where) {
            if (u == null) return null;
            if (!(u instanceof String s) || !voc.units.contains(s)) {
                err(where, "there is no unit \"" + u + "\"" + near(String.valueOf(u), voc.units));
                return null;
            }
            return s;
        }

        void names() {
            tree.names.put("time_here", new Expr.Kind("number", null, null, new double[] {0, 1e9}, null, "ticks"));
            from.put("time_here", "built in");
            for (final Map.Entry<String, Object> e : obj(raw.get("numbers")).entrySet()) {
                final String n = e.getKey();
                final Json.Obj v = obj(e.getValue());
                keys(v, List.of("value", "says", "unit"), "numbers." + n);
                final String u = unit(v.get("unit"), "numbers." + n + ".unit");
                name(n, "number", new Expr.Kind("number", null, null, null, null, u));
                if (!(v.get("value") instanceof Double)) err("numbers." + n, "needs a \"value\" that is a number");
                if (!(v.get("says") instanceof String s) || s.isEmpty()) err("numbers." + n, "needs \"says\": what it changes, in plain words");
                tree.numbers.put(n, v.get("value") instanceof Double d ? d : 0.0);
                tree.notes.put(n, v);
            }
            final List<String> kinds = List.of("number", "yesno", "creature", "place", "crossing");
            for (final Map.Entry<String, Object> e : obj(raw.get("memory")).entrySet()) {
                final String n = e.getKey();
                final Json.Obj m = obj(e.getValue());
                final String is = String.valueOf(m.get("is"));
                if (!kinds.contains(is)) err("memory." + n, "\"is\" must be one of " + String.join(", ", kinds));
                final Object start = m.containsKey("start") ? m.get("start") : is.equals("number") ? (Object) 0.0 : is.equals("yesno") ? (Object) Boolean.FALSE : null;
                final boolean fits = is.equals("number") ? start instanceof Double : is.equals("yesno") ? start instanceof Boolean : start == null;
                if (kinds.contains(is) && !fits) err("memory." + n, "\"start\" must be " + (is.equals("number") ? "a number" : is.equals("yesno") ? "true or false" : "left out: a " + is + " begins as nobody"));
                name(n, "memory", new Expr.Kind(is, null, null, new double[] {-999, 999}, null, unit(m.get("unit"), "memory." + n + ".unit")));
                tree.memoryStart.put(n, start);
            }
            for (final Map.Entry<String, Object> e : obj(raw.get("facts")).entrySet()) {
                final String n = e.getKey();
                final Json.Obj f = obj(e.getValue());
                tree.facts.put(n, f);
                final Json.Obj t = voc.facts.get(String.valueOf(f.get("type")));
                if (t == null) {
                    err("facts." + n, "there is no fact type \"" + f.get("type") + "\"" + near(String.valueOf(f.get("type")), voc.facts.keySet()));
                    name(n, "fact", Expr.Kind.number(null));
                    continue;
                }
                final String gives = String.valueOf(t.get("gives"));
                final String is = gives.equals("rule") ? (f.get("condition") != null ? "yesno" : "number") : gives;
                if (gives.equals("rule") && (f.get("condition") == null) == (f.get("quantity") == null)) err("facts." + n, "a rule needs one of the two: \"condition\" (it gives a yes or no) or \"quantity\" (it gives a number)");
                if (f.get("quantity") != null && f.get("range") == null) err("facts." + n, "a quantity needs \"range\": [least, most], so that a run at random can vary it");
                final List<String> values = t.get("values") instanceof List<?> l ? l.stream().map(String::valueOf).toList() : null;
                final double[] range = range(f.get("range") != null ? f.get("range") : t.get("range"));
                name(n, "fact", new Expr.Kind(is, values, null, range, t.get("nobody"), t.get("unit") instanceof String u ? u : null));
            }
        }

        double[] range(final Object o) {
            if (!(o instanceof List<?> l) || l.size() != 2) return null;
            return new double[] {Expr.num(l.get(0)), Expr.num(l.get(1))};
        }

        String unknown(final String n) {
            if (voc.facts.containsKey(n)) return "there is no fact \"" + n + "\": add " + declare(n) + " to \"facts\"";
            return "there is no \"" + n + "\"" + near(n, tree.names.keySet());
        }

        String declare(final String n) {
            final Json.Obj o = new Json.Obj();
            o.put("type", n);
            for (final Map.Entry<String, Object> s : obj(voc.facts.get(n).get("settings")).entrySet()) {
                final String spec = String.valueOf(s.getValue());
                if (!spec.contains("?") && !spec.contains("=")) o.put(s.getKey(), "...");
            }
            return "\"" + n + "\": " + Json.write(o);
        }

        /** A condition or number, typed as wanted; null after an error. Its kind is kept for units. */
        record Typed(Expr.Node node, Expr.Kind kind) {
        }

        Typed read(final String where, final Object src, final String want) {
            if (src instanceof Double d && want.equals("number")) return new Typed(new Expr.Num(d), Expr.Kind.number(null));
            if (!(src instanceof String s)) {
                err(where, "must be a text such as \"gap < 5\"");
                return null;
            }
            try {
                final Expr.Node e = Expr.parse(s);
                final Expr.Kind got = Expr.type(e, tree.names, this::unknown);
                if (!got.is().equals(want)) {
                    final boolean thing = got.is().equals("creature") || got.is().equals("place") || got.is().equals("crossing");
                    throw new Expr.Wrong("gives a " + got.is() + ", and a " + want + " is wanted" + (thing ? ": ask has(" + s + ")" : ""));
                }
                used.addAll(Expr.names(e));
                if (Expr.names(e).contains("random()") && !where.contains(".set.")) err(where, "random() is only for \"set\": a condition asked every tick would roll every tick. Keep the number in memory, or use a pick by odds");
                return new Typed(e, got);
            } catch (final Expr.Wrong ex) {
                err(where, "\"" + s + "\" " + ex.getMessage());
                return null;
            }
        }

        Expr.Node node(final Typed t) {
            return t == null ? null : t.node();
        }

        /** A length fixed when the file loads, in the unit wanted: a number, or a text of the file's numbers. */
        double fixed(final String where, final Object src, final String unit) {
            if (src == null) return 0;
            if (src instanceof Double d) return d;
            final Typed e = read(where, src, "number");
            if (e == null) return 0;
            for (final String n : Expr.names(e.node())) {
                if (!tree.numbers.containsKey(n)) {
                    err(where, "must be fixed when the file loads, and \"" + n + "\" changes");
                    return 0;
                }
            }
            if (e.kind().unit() != null && !e.kind().unit().equals(unit)) err(where, "is a length in " + unit + ", and \"" + src + "\" is in " + e.kind().unit());
            return Math.round(Expr.num(Expr.run(e.node(), tree.numbers::get)));
        }

        void settings(final String where, final Json.Obj o, final Json.Obj spec, final String clip) {
            final List<String> allowed = new ArrayList<>(List.of("type"));
            allowed.addAll(spec.keySet());
            keys(o, allowed, where);
            for (final Map.Entry<String, Object> e : spec.entrySet()) {
                final String k = e.getKey();
                final String s = String.valueOf(e.getValue());
                final Object v = o.get(k);
                final boolean opt = s.endsWith("?") || s.contains("=");
                final String kind = s.replaceAll("\\?|=.*", "");
                if (!o.containsKey(k)) {
                    if (!opt) err(where, "needs \"" + k + "\" (" + kind + ")");
                    continue;
                }
                switch (kind) {
                    case "rule" -> rule(where + "." + k, v);
                    case "number" -> read(where + "." + k, v, "number");
                    case "state" -> {
                        if (!(raw.get("states") instanceof Json.Obj st) || !st.containsKey(String.valueOf(v))) err(where + "." + k, "there is no state \"" + v + "\"" + near(String.valueOf(v), obj(raw.get("states")).keySet()));
                    }
                    case "clip" -> {
                        if (!tree.body.clips.containsKey(String.valueOf(v))) err(where + "." + k, bodyName + " has no clip \"" + v + "\"" + near(String.valueOf(v), tree.body.clips.keySet()));
                    }
                    case "mark" -> mark(where + "." + k, String.valueOf(v), o.get("clip") instanceof String own ? own : clip);
                    default -> {
                        if (kind.matches(".*(creature|place|crossing).*")) {
                            final String nv = String.valueOf(v);
                            final List<String> wanted = List.of(kind.split("\\|"));
                            if (!tree.names.containsKey(nv)) err(where + "." + k, unknown(nv));
                            else if (!wanted.contains(tree.names.get(nv).is())) err(where + "." + k, "\"" + nv + "\" is a " + tree.names.get(nv).is() + ", and a " + String.join(" or ", wanted) + " is wanted");
                            else used.add(nv);
                        }
                    }
                }
            }
        }

        void rule(final String where, final Object v) {
            if (v instanceof List<?> several) {
                for (int i = 0; i < several.size(); i++) rule(where + "[" + (i + 1) + "]", several.get(i));
                return;
            }
            final String type = v instanceof Json.Obj o ? String.valueOf(o.get("type")) : String.valueOf(v);
            if (voc.rules.contains(type) || voc.rules.contains(type.replaceFirst("^heddle:", "")) || voc.rules.contains("heddle:" + type)) return;
            if (!voc.rulesKnown) {
                warn(where, "no rule \"" + type + "\" can be checked here: Heddle's rule names are not known (its jar is not on the class path), and no declarations file names it");
                return;
            }
            warn(where, "no rule \"" + type + "\" is known here" + near(type, voc.rules) + " If it is a new one, declare it in a declarations file, and say so to whoever writes it");
        }

        void mark(final String where, final String m, final String clip) {
            if (clip == null) err(where, "waits for the mark \"" + m + "\", and no task here plays a clip");
            else if (tree.body.clips.containsKey(clip) && !tree.body.clips.get(clip).marks().containsKey(m)) {
                final Set<String> marks = tree.body.clips.get(clip).marks().keySet();
                err(where, "the clip \"" + clip + "\" has no mark \"" + m + "\"" + (marks.isEmpty() ? ". It has none" : near(m, marks)));
            }
        }

        /** What waits from one mark to another is looked at first the tick after its clip began: before that it can do nothing. */
        void window(final String where, final Json.Obj t, final Tree.Clip clip, final int from) {
            final Integer at = clip.marks().get(String.valueOf(t.get("at")));
            final Integer until = t.containsKey("until") ? clip.marks().get(String.valueOf(t.get("until"))) : at;
            if (at == null || until == null) return;
            if (until < at) err(where + ".until", "the mark \"" + t.get("until") + "\" comes before \"" + t.get("at") + "\", so it would never act");
            else if (until <= from) err(where + ".at", "its last mark is where the clip begins, so it would never act: it acts from the tick after");
        }

        // ---- the area it never leaves, and how it comes back ----

        void area() {
            if (raw.containsKey("area")) {
                final Json.Obj a = obj(raw.get("area"));
                keys(a, List.of("radius", "under", "free"), "area");
                if (a.get("radius") == null) err("area", "needs \"radius\", in blocks");
                if ((a.get("under") == null) == (a.get("free") == null)) err("area", "needs one of the two: \"under\" (it lives on the surface, and its area goes so many blocks below) or \"free\" (it lives below, and leaves so many blocks of the surface)");
                tree.area = new LinkedHashMap<>();
                for (final Map.Entry<String, Object> e : a.entrySet()) tree.area.put(e.getKey(), fixed("area." + e.getKey(), e.getValue(), "blocks"));
                if (tree.area.getOrDefault("radius", 0.0) > FARTHEST) err("area.radius", "is " + Json.number(tree.area.get("radius")) + " blocks, and no more than " + FARTHEST + " can be: each creature keeps the heights of all its land");
            }
            for (final Map.Entry<String, Object> f : obj(raw.get("facts")).entrySet()) {
                final Json.Obj spec = voc.facts.get(String.valueOf(obj(f.getValue()).get("type")));
                if (spec != null && Boolean.TRUE.equals(spec.get("needs_area")) && tree.area == null) err("facts." + f.getKey(), "asks about its area, and the file has no \"area\"");
            }
            final Object cb = raw.get("comes_back");
            if (cb != null && !cb.equals("as_it_was") && !cb.equals("fresh")) err("comes_back", "\"as_it_was\" (its state, memory and health are kept; so too when left out) or \"fresh\" (at its start, with full health, where it last stood well)");
            tree.fresh = "fresh".equals(cb);
            tree.creature = raw.get("creature") instanceof String s ? s : null;
            tree.says = raw.get("says") instanceof String s ? s : null;
            tree.start = String.valueOf(raw.get("start"));
        }

        // ---- the states ----

        List<String> all;

        String target(final String where, final Object n) {
            if (!(n instanceof String s) || !all.contains(s)) {
                err(where, "there is no state \"" + n + "\"" + near(String.valueOf(n), all));
                return null;
            }
            return s;
        }

        List<Tree.Door> doors(final String where, final Object list, final boolean must) {
            final List<Object> l;
            if (list instanceof String s) {
                final Json.Obj d = new Json.Obj();
                d.put("to", s);
                l = List.of(d);
            } else if (list instanceof List<?> x) l = new ArrayList<>(x);
            else {
                err(where, "must be a state's name or a list of doors");
                return new ArrayList<>();
            }
            final List<Tree.Door> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                final String at = where + "[" + (i + 1) + "]";
                if (!(l.get(i) instanceof Json.Obj d)) {
                    err(at, "must be a door: { \"to\": \"<state>\", \"when\": \"<condition>\" }");
                    continue;
                }
                final Tree.Door door = new Tree.Door();
                door.at = at;
                if (d.get("pick") != null) {
                    keys(d, List.of("pick", "when", "of"), at);
                    final String pick = String.valueOf(d.get("pick"));
                    if (!pick.equals("best") && !pick.equals("odds")) err(at, "\"pick\" is \"best\" (the highest score) or \"odds\" (by chance)");
                    final String by = pick.equals("best") ? "score" : "odds";
                    door.pick = pick;
                    final List<?> of = d.get("of") instanceof List<?> x ? x : List.of();
                    for (int j = 0; j < of.size(); j++) {
                        final String oat = at + ".of[" + (j + 1) + "]";
                        final Json.Obj o = obj(of.get(j));
                        keys(o, List.of("to", "when", by), oat);
                        if (o.get(by) == null) err(oat, "needs \"" + by + "\"");
                        final Tree.Choice c = new Tree.Choice();
                        c.to = target(oat, o.get("to"));
                        c.when = o.get("when") == null ? null : node(read(oat, o.get("when"), "yesno"));
                        c.by = o.get(by) == null ? null : node(read(oat + "." + by, o.get(by), "number"));
                        c.at = oat;
                        door.of.add(c);
                    }
                    if (door.of.size() < 2) err(at, "a pick needs two or more in \"of\"");
                    door.when = d.get("when") == null ? null : node(read(at, d.get("when"), "yesno"));
                } else {
                    keys(d, List.of("to", "when"), at);
                    if (d.get("when") == null && !must) err(at, "needs \"when\": without it this door is taken at once");
                    door.to = target(at, d.get("to"));
                    door.when = d.get("when") == null ? null : node(read(at, d.get("when"), "yesno"));
                }
                out.add(door);
            }
            return out;
        }

        void states() {
            final Json.Obj states = obj(raw.get("states"));
            all = new ArrayList<>(states.keySet());
            tree.order.addAll(all);
            for (final String n : all) {
                final Json.Obj s = obj(states.get(n));
                keys(s, STATE, n);
                // what is of another shape would be read as if it were left out
                for (final String k : List.of("do", "ignores")) if (s.get(k) != null && !(s.get(k) instanceof List<?>)) err(n + "." + k, "must be a list");
                for (final String k : List.of("while", "set")) if (s.get(k) != null && !(s.get(k) instanceof Json.Obj)) err(n + "." + k, "must be an object of names");
                for (final String k : List.of("commits", "stays")) if (s.get(k) != null && !(s.get(k) instanceof Boolean)) err(n + "." + k, "must be true or false");
                if (!STATE_NAME.matcher(n).matches()) err(n, "a state's name is lower-case words joined by dots");
                if (Tree.parent(n) != null && !all.contains(Tree.parent(n))) err(n, "lies inside \"" + Tree.parent(n) + "\", which is not written");
                if (!(s.get("says") instanceof String says) || says.isEmpty()) err(n, "needs \"says\": one line in plain words");
                final Tree.State c = new Tree.State();
                tree.states.put(n, c);
                c.name = n;
                c.says = s.get("says") instanceof String says ? says : "";
                for (final String m : all) if (n.equals(Tree.parent(m))) c.inside.add(m);
                c.stays = Boolean.TRUE.equals(s.get("stays"));
                c.commits = Boolean.TRUE.equals(s.get("commits"));
                c.most = (int) fixed(n + ".most", s.get("most"), "ticks");
                if (c.most < 1 && (s.get("most") instanceof Double || tree.numbers.containsKey(String.valueOf(s.get("most"))))) err(n + ".most", "must be at least 1 tick");
                c.rest = (int) fixed(n + ".rest", s.get("rest"), "ticks");
                if (s.get("ignores") instanceof List<?> ig) ig.forEach(x -> c.ignores.add(String.valueOf(x)));
                c.holds = obj(s.get("while"));
                if (s.containsKey("needs")) c.needs = node(read(n + ".needs", s.get("needs"), "yesno"));
                final List<?> dos = s.get("do") instanceof List<?> x ? x : List.of();
                String clip = null;
                String from = null;
                for (final Object t : dos) if (obj(t).get("clip") instanceof String cl) {
                    clip = cl;
                    from = obj(t).get("from") instanceof String fr ? fr : null;
                    break;
                }
                for (int i = 0; i < dos.size(); i++) {
                    final String at = n + ".do[" + (i + 1) + "]";
                    final Json.Obj t = obj(dos.get(i));
                    final Json.Obj type = voc.tasks.get(String.valueOf(t.get("type")));
                    if (type == null) {
                        err(at, "there is no task \"" + t.get("type") + "\"" + near(String.valueOf(t.get("type")), voc.tasks.keySet()));
                        continue;
                    }
                    settings(at, t, obj(type.get("settings")), clip);
                    final Tree.Clip plays = clip == null ? null : tree.body.clips.get(clip);
                    if (plays != null && obj(type.get("settings")).containsKey("until")) window(at, t, plays, from == null ? 0 : plays.marks().getOrDefault(from, 0));
                    final Tree.TaskSpec k = new Tree.TaskSpec();
                    k.type = String.valueOf(t.get("type"));
                    k.settings = t;
                    k.ends = Boolean.TRUE.equals(type.get("ends"));
                    k.canFail = Boolean.TRUE.equals(type.get("can_fail"));
                    k.asksWay = Boolean.TRUE.equals(type.get("asks_way"));
                    k.clip = t.get("clip") instanceof String cl ? cl : null;
                    k.from = t.get("from") instanceof String fr ? fr : null;
                    k.at = at;
                    if (Boolean.TRUE.equals(type.get("clip"))) {
                        final Tree.Clip cl = tree.body.clips.get(k.clip);
                        k.ticks = cl == null ? null : cl.ticks() - (k.from != null ? cl.marks().getOrDefault(k.from, 0) : 0);
                    } else if ("mark".equals(type.get("ticks"))) {
                        final Tree.Clip cl = clip == null ? null : tree.body.clips.get(clip);
                        k.ticks = cl == null ? null : cl.marks().get(String.valueOf(t.get("at")));
                    } else if (type.get("ticks") instanceof Double d) k.ticks = d.intValue();
                    c.tasks.add(k);
                }
                for (final Map.Entry<String, Object> e : c.holds.entrySet()) holds(n, c, e.getKey(), e.getValue(), clip);
                final Json.Obj memory = obj(raw.get("memory"));
                for (final Map.Entry<String, Object> e : obj(s.get("set")).entrySet()) {
                    final String k = e.getKey();
                    final Object v = e.getValue();
                    final String at = n + ".set." + k;
                    if (!memory.containsKey(k)) {
                        err(at, "\"" + k + "\" is not in \"memory\"" + near(k, memory.keySet()));
                        continue;
                    }
                    final String is = tree.names.get(k).is();
                    if (is.equals("number") || is.equals("yesno")) c.set.put(k, node(read(at, v, is)));
                    else if ("nobody".equals(v)) c.set.put(k, null);
                    else {
                        final Expr.Kind vk = tree.names.get(String.valueOf(v));
                        if (vk == null || !vk.is().equals(is)) err(at, vk != null ? "\"" + v + "\" is a " + vk.is() + ", and \"" + k + "\" keeps a " + is : unknown(String.valueOf(v)));
                        else {
                            c.set.put(k, new Expr.Name(String.valueOf(v)));
                            used.add(String.valueOf(v));
                        }
                    }
                }
                if (s.get("go") != null) c.go.addAll(doors(n + ".go", s.get("go"), false));
                if (s.containsKey("then")) c.then = doors(n + ".then", s.get("then"), true);
                if (s.containsKey("start")) c.start = doors(n + ".start", s.get("start"), true);
                if (s.containsKey("otherwise")) c.otherwise = target(n + ".otherwise", s.get("otherwise"));
            }
            if (raw.get("anytime") != null) tree.anytime.addAll(doors("anytime", raw.get("anytime"), false));
            for (final String n : all) {
                for (final String i : tree.states.get(n).ignores) {
                    final boolean comes = tree.anytime.stream().anyMatch(d -> i.equals(d.to) || d.of.stream().anyMatch(o -> i.equals(o.to)));
                    if (!comes) err(n + ".ignores", "nothing in \"anytime\" goes to \"" + i + "\"");
                }
            }
            if (!all.contains(tree.start)) err("start", "there is no state \"" + tree.start + "\"" + near(tree.start, all));
        }

        void holds(final String n, final Tree.State c, final String k, final Object whole, final String clip) {
            final Json.Obj a = voc.aspects.get(k);
            final String at = n + ".while." + k;
            final boolean timed = whole instanceof Json.Obj;
            final Object v = timed ? ((Json.Obj) whole).get("is") : whole;
            if (timed) {
                final Json.Obj w = (Json.Obj) whole;
                keys(w, List.of("is", "from", "until"), at);
                for (final String key : List.of("from", "until")) {
                    if (w.get(key) == null) continue;
                    final String m = String.valueOf(w.get(key));
                    if (clip == null) err(at, "waits for the mark \"" + m + "\", and no task here plays a clip");
                    else if (tree.body.clips.containsKey(clip) && !tree.body.clips.get(clip).marks().containsKey(m)) err(at, "the clip \"" + clip + "\" has no mark \"" + m + "\"" + near(m, tree.body.clips.get(clip).marks().keySet()));
                }
            }
            if (a == null) {
                err(at, "there is no aspect \"" + k + "\"" + near(k, voc.aspects.keySet()));
                return;
            }
            final String is = String.valueOf(a.get("is"));
            switch (is) {
                case "pace" -> {
                    if (!tree.body.paces.containsKey(String.valueOf(v))) err(at, bodyName + " has no pace \"" + v + "\"" + near(String.valueOf(v), tree.body.paces.keySet()));
                }
                case "box" -> {
                    if (!tree.body.boxes.containsKey(String.valueOf(v))) err(at, bodyName + " has no box \"" + v + "\"" + near(String.valueOf(v), tree.body.boxes.keySet()));
                }
                case "ways" -> {
                    final List<String> values = ((List<?>) a.get("values")).stream().map(String::valueOf).toList();
                    if (!(v instanceof List<?> l)) err(at, "must be a list of ways of going: " + String.join(", ", values));
                    else for (final Object w : l) if (!values.contains(String.valueOf(w))) err(at, "there is no way of going \"" + w + "\"" + near(String.valueOf(w), values));
                }
                case "number" -> read(at, v, "number");
                case "yesno" -> {
                    if (!(v instanceof Boolean)) err(at, "must be true or false");
                }
                case "clip" -> {
                    if (!tree.body.clips.containsKey(String.valueOf(v))) err(at, bodyName + " has no clip \"" + v + "\"" + near(String.valueOf(v), tree.body.clips.keySet()));
                }
                case "creature" -> {
                    final Expr.Kind kv = tree.names.get(String.valueOf(v));
                    if (kv == null) err(at, unknown(String.valueOf(v)));
                    else if (!kv.is().equals("creature")) err(at, "\"" + v + "\" is a " + kv.is() + ", and a creature is wanted");
                    else used.add(String.valueOf(v));
                }
                default -> {
                }
            }
        }

        // ---- the shape: every state can be left, every leaving is foreseen, every state can be come to ----

        Tree.State s(final String n) {
            return tree.states.get(n);
        }

        /** Outward from a state as far as anything is asked: to the one that commits. */
        List<String> span(final String n) {
            final List<String> l = Tree.line(n);
            for (int i = 0; i < l.size(); i++) if (s(l.get(i)).commits) return l.subList(0, i + 1);
            return l;
        }

        Tree.State up(final String n, final java.util.function.Predicate<Tree.State> f) {
            for (final String m : span(n)) if (f.test(s(m))) return s(m);
            return null;
        }

        /** The state that could refuse a door from n to t: t itself, or one around it that n is not already in. */
        String refuses(final String t, final String n) {
            if (t == null) return null;
            final List<String> ln = Tree.line(n);
            for (final String m : Tree.line(t)) if ((m.equals(t) || !ln.contains(m)) && (s(m).needs != null || s(m).rest != 0)) return m;
            return null;
        }

        String has(final String r) {
            return s(r).needs != null ? "\"needs\"" : "\"rest\"";
        }

        /** Some door of "anytime" leads somewhere this state neither is in nor ignores. */
        boolean anytimeTakes(final String n) {
            final List<String> l = Tree.line(n);
            for (final Tree.Door d : tree.anytime) for (final String t : d.targets()) if (!l.contains(t) && !deaf(n, t)) return true;
            return false;
        }

        List<String> firsts(final String n, final Set<String> seen) {
            if (!seen.add(n)) return List.of();
            if (s(n).start == null) return List.of(n);
            final List<String> out = new ArrayList<>();
            for (final Tree.Door d : s(n).start) for (final String t : d.targets()) out.addAll(firsts(t, seen));
            return out;
        }

        String leafOf(final String n) {
            String m = n;
            for (int i = 0; s(m).start != null && !s(m).start.isEmpty() && i < 9; i++) {
                final Tree.Door last = s(m).start.get(s(m).start.size() - 1);
                final String next = last.to != null ? last.to : last.of.isEmpty() ? null : last.of.get(0).to;
                if (next == null) break;
                m = next;
            }
            return m;
        }

        void shape() {
            for (final String n : all) {
                final Tree.State c = s(n);
                final boolean leaf = c.inside.isEmpty();
                final Tree.State o = up(n, x -> x.otherwise != null);
                c.otherwiseAt = o == null ? null : o.otherwise;
                if (!leaf && c.start == null) err(n, "has states inside it and no \"start\": say which of them it begins in");
                if (leaf && c.start != null) err(n, "\"start\" is for a state with others inside it");
                if (c.start != null) for (final Tree.Door d : c.start) for (final String t : d.targets()) if (!n.equals(Tree.parent(t))) err(d.at, "\"start\" must lead to a state directly inside " + n + ", and " + t + " is not");
                final boolean ends = c.tasks.stream().anyMatch(t -> t.ends);
                final boolean fails = c.tasks.stream().anyMatch(t -> t.canFail) || c.holds.keySet().stream().anyMatch(k -> Boolean.TRUE.equals(voc.aspects.get(k).get("can_fail")));
                if (ends && c.then == null && !c.stays && up(n, x -> x.stays) == null) {
                    err(n, "its " + String.join(", ", c.tasks.stream().filter(t -> t.ends).map(t -> t.type).toList()) + " will end, and there is no \"then\" to say what follows");
                }
                if (c.then != null && !ends) err(n, "\"then\" is never reached: nothing in \"do\" ends by itself");
                if (leaf && up(n, x -> x.stays) != null) c.stays = true;
                final Tree.State most = up(n, x -> x.most != 0);
                if (leaf && c.stays && most != null) err(n, "\"stays\", but " + most.name + " around it has a \"most\": take out one of the two");
                if (leaf && c.stays && ends && c.then != null) err(n, "\"stays\", but a task in it ends by itself and \"then\" leads on: take out one of the two");
                if (leaf && !c.stays && !ends && most == null) err(n, "could last for ever: give it \"most\" (the longest it may take, in ticks), or say \"stays\": true");
                if ((fails || c.most != 0) && c.otherwiseAt == null) {
                    err(n, (fails ? "can fail" : "can run out of time") + " and has no \"otherwise\", nor has any state around it" + (span(n).size() < Tree.line(n).size() || c.commits ? " within the one that commits" : ""));
                }
                if (leaf && !c.stays && span(n).stream().noneMatch(m -> !s(m).tasks.isEmpty() || !s(m).go.isEmpty() || s(m).most != 0)) err(n, "does nothing and waits for nothing");
                // a move that stays never ends; a state nothing leads out of is never left
                if (leaf && c.stays && span(n).stream().anyMatch(m -> s(m).commits)) {
                    err(n, "is a move (\"commits\") that stays: nothing around it may break it off, so it would never end. Take out \"stays\", and end it by \"then\", or by \"most\" with \"otherwise\"");
                }
                if (leaf && span(n).stream().noneMatch(m -> !s(m).go.isEmpty() || s(m).then != null || s(m).otherwise != null || s(m).most != 0) && !anytimeTakes(n)) {
                    err(n, "is never left: no door, \"then\", \"otherwise\" or \"most\" here or around it, and nothing in \"anytime\" can take it from here");
                }
                for (final String k : List.of("then", "start")) {
                    final List<Tree.Door> list = k.equals("then") ? c.then : c.start;
                    if (list == null || list.isEmpty()) continue;
                    final Tree.Door last = list.get(list.size() - 1);
                    if (last.when != null || (last.pick != null && last.of.stream().noneMatch(x -> x.when == null && refuses(x.to, n) == null))) {
                        err(last.at, "the last door of \"" + k + "\" must be open always: " + (last.pick != null ? "one of its choices needs no \"when\", and no \"needs\" or \"rest\" on the state it leads to" : "leave out its \"when\""));
                    }
                    for (final String t : last.targets()) {
                        final String r = refuses(t, n);
                        if (r != null && last.to != null) err(last.at, "must always open, and " + r + " can refuse (it has " + has(r) + ")");
                    }
                }
            }
            // a door of "go" to a state that is active whenever it is asked is never taken
            for (final String n : all) for (final Tree.Door d : s(n).go) for (final String t : d.targets()) {
                if (Tree.line(n).contains(t)) err(d.at, "leads to " + t + ", which is active already whenever this is asked: name the state inside it that you mean");
            }
            // where it begins, and begins again after trouble, must always take it
            if (refuses(tree.start, null) != null) err("start", "must always open, and " + tree.start + " can refuse");
            for (final String n : firsts(tree.start, new HashSet<>())) {
                if (!s(n).stays) err("start", "may begin in " + n + ", which does not stay: after a reload or a load it begins here, so every state it may begin in must stay");
            }
            // "otherwise", or where there is none the last door of "then", must come in a few steps to a state that stays
            for (final String n : all) {
                final List<String> seen = new ArrayList<>();
                String at = n;
                while (at != null && !s(leafOf(at)).stays) {
                    if (seen.contains(at)) {
                        final List<String> ring = new ArrayList<>(seen);
                        ring.add(at);
                        err(n, "its ways out go round in a circle: " + String.join(" -> ", ring));
                        break;
                    }
                    seen.add(at);
                    final List<Tree.Door> then = s(leafOf(at)).then;
                    final Tree.Door last = then == null || then.isEmpty() ? null : then.get(then.size() - 1);
                    final String o = s(at).otherwiseAt != null ? s(at).otherwiseAt : last == null || last.targets().isEmpty() ? null : last.targets().get(0);
                    if (o == null) break;
                    final String r = refuses(o, at);
                    if (r != null) err(at + ".otherwise", "must always open, and " + r + " can refuse (it has " + has(r) + ")");
                    at = o;
                }
            }
            // come to, from the start
            final Set<String> reached = new HashSet<>();
            final Set<String> begun = new HashSet<>();
            final List<String> todo = new ArrayList<>();
            todo.add(tree.start);
            for (final Tree.Door d : tree.anytime) todo.addAll(d.targets());
            while (!todo.isEmpty()) {
                final String n = todo.remove(todo.size() - 1);
                for (final String m : Tree.line(n)) {
                    if (!reached.add(m)) continue;
                    final Tree.State c = s(m);
                    for (final Tree.Door d : c.go) todo.addAll(d.targets());
                    if (c.then != null) for (final Tree.Door d : c.then) todo.addAll(d.targets());
                    if (c.otherwise != null) todo.add(c.otherwise);
                }
                if (s(n).start != null && begun.add(n)) for (final Tree.Door d : s(n).start) todo.addAll(d.targets());
            }
            for (final String n : all) if (!reached.contains(n)) err(n, "nothing leads here");
        }

        // ---- what way-finding needs answered ----

        String factOf(final String type) {
            for (final Map.Entry<String, Json.Obj> e : tree.facts.entrySet()) if (type.equals(e.getValue().get("type"))) return e.getKey();
            return null;
        }

        void way() {
            final List<String> committing = ((List<?>) voc.aspects.get("ways").get("committing")).stream().map(String::valueOf).toList();
            for (final String n : all) {
                if (!s(n).inside.isEmpty()) continue;
                final List<Tree.State> l = span(n).stream().map(this::s).toList();
                final Tree.State goer = l.stream().filter(x -> x.tasks.stream().anyMatch(t -> t.asksWay)).findFirst().orElse(null);
                if (goer == null) continue;
                final String goes = "goes somewhere" + (goer.name.equals(n) ? "" : " (by the go_to of " + goer.name + ", where one door would do for all inside it)");
                final List<String> asked = new ArrayList<>();
                for (final Tree.State x : l) for (final Tree.Door d : x.go) if (d.when != null) asked.add(Expr.show(d.when));
                final Tree.State wayer = l.stream().filter(x -> x.holds.containsKey("ways")).findFirst().orElse(null);
                if (wayer == null && tree.body.fly == null) { // one that flies has one way to go
                    err(n, goes + ", and no \"ways\" says how it may go");
                    continue;
                }
                final String crossing = factOf("crossing");
                final String going = factOf("going");
                final List<?> ways = wayer != null && wayer.holds.get("ways") instanceof List<?> w ? w : List.of();
                for (final Object w : ways) {
                    if (!committing.contains(String.valueOf(w))) continue;
                    if (asked.stream().noneMatch(a -> a.contains(crossing + " == '" + w + "'"))) err(n, "allows way-finding to offer a " + w + ", and no door here or around it asks crossing == '" + w + "': the offer would lapse every time, and the way round it be taken, or none");
                }
                if (asked.stream().noneMatch(a -> going != null && a.contains(going) && a.contains("'no_way'"))) {
                    err(n, goes + ", and no door here or around it says what to do when there is no way: add { \"to\": ..., \"when\": \"going == 'no_way'\" } to \"go\"" + (going != null ? "" : ", and " + declare("going") + " to \"facts\""));
                }
                if (asked.stream().noneMatch(a -> going != null && a.contains("'arrived'"))) err(n, goes + ", and no door here or around it says what to do when it has arrived: going == 'arrived'");
            }
        }

        // ---- doors that can never open, or never be reached, or open both ways at once ----

        Map<String, Interval.Range> box(final Expr.Node e) {
            return Interval.of(e, tree.names, tree.numbers);
        }

        void doors() {
            final List<String> owners = new ArrayList<>();
            owners.add(null);
            owners.addAll(all);
            for (final String n : owners) {
                final List<List<Tree.Door>> lists = new ArrayList<>();
                if (n == null) lists.add(tree.anytime);
                else {
                    lists.add(s(n).go);
                    lists.add(s(n).then == null ? List.of() : s(n).then);
                    lists.add(s(n).start == null ? List.of() : s(n).start);
                }
                for (final List<Tree.Door> list : lists) {
                    for (int j = 0; j < list.size(); j++) {
                        final Tree.Door d = list.get(j);
                        if (d.when == null || d.pick != null) {
                            if (d.when == null && j < list.size() - 1 && d.pick == null) err(list.get(j + 1).at, "is never looked at: " + d.at + " always opens");
                            continue;
                        }
                        final List<Map<String, Interval.Range>> mine = Expr.branches(d.when).stream().map(this::box).toList();
                        if (mine.stream().allMatch(m -> m == Interval.NEVER)) {
                            err(d.at, "\"" + Expr.show(d.when) + "\" can never hold");
                            continue;
                        }
                        for (final Tree.Door b : list.subList(0, j)) {
                            if (b.pick != null || b.when == null || refuses(b.to, n) != null) continue;
                            final List<Map<String, Interval.Range>> theirs = Expr.branches(b.when).stream().map(this::box).filter(Interval::plain).toList();
                            final boolean beaten = mine.stream().allMatch(m -> m != null && (m == Interval.NEVER || theirs.stream().anyMatch(x -> Interval.implies(m, x))));
                            if (beaten) err(d.at, "is never taken: whenever \"" + Expr.show(d.when) + "\" holds, " + b.at + " \"" + Expr.show(b.when) + "\" holds as well and comes first");
                        }
                    }
                }
            }
            // two doors of "anytime" that can both be open, to states that do not ignore each other, take turns for ever
            final List<Tree.Door> any = new ArrayList<>();
            for (final Tree.Door d : tree.anytime) {
                if (d.pick == null) any.add(d);
                else for (final Tree.Choice o : d.of) {
                    final Tree.Door x = new Tree.Door();
                    x.to = o.to;
                    x.when = o.when != null ? o.when : d.when;
                    x.at = o.at;
                    any.add(x);
                }
            }
            for (int i = 0; i < any.size(); i++) {
                for (int j = i + 1; j < any.size(); j++) {
                    final Tree.Door a = any.get(i);
                    final Tree.Door b = any.get(j);
                    if (a.to.equals(b.to) || a.when == null || b.when == null) continue;
                    final Map<String, Interval.Range> one = box(a.when);
                    final Map<String, Interval.Range> two = box(b.when);
                    if (one == Interval.NEVER || two == Interval.NEVER || (one != null && two != null && !Interval.meet(one, two))) continue;
                    if (!deaf(a.to, b.to) && !deaf(b.to, a.to) && refuses(a.to, b.to) == null && refuses(b.to, a.to) == null) {
                        err(b.at, "and " + a.at + " can both be open at once: it would go to and fro between " + a.to + " and " + b.to + " every tick. Say in one of the two which it \"ignores\"");
                    }
                }
            }
            // a door out of a state that "anytime" at once fetches back from where it led
            for (final Tree.Door a : any) {
                if (a.when == null) continue;
                final Set<String> where = new LinkedHashSet<>(Tree.line(a.to));
                where.addAll(firsts(a.to, new HashSet<>()));
                for (final String n : where) for (final Tree.Door g : s(n).go) for (final String to : g.targets()) {
                    if (g.when == null || Tree.line(to).contains(a.to) || deaf(to, a.to) || refuses(a.to, to) != null || refuses(to, n) != null) continue;
                    if (clash(a.when, g.when, false)) {
                        err(g.at, "leads to " + to + " while " + a.at + " may still hold, which fetches it back to " + a.to + " at once: say in \"when\" that it does not hold, or let " + to + " ignore " + a.to);
                    }
                }
            }
            for (final String a : all) for (final Tree.Door d : s(a).go) {
                if (d.to == null || s(d.to) == null) continue;
                for (final Tree.Door back : s(d.to).go) {
                    if (!a.equals(back.to)) continue;
                    if (a.compareTo(d.to) > 0 || d.when == null || back.when == null || refuses(d.to, a) != null || refuses(a, d.to) != null) continue;
                    if (clash(d.when, back.when, true)) {
                        warn(d.at, "and " + back.at + " can both be open at once: it would go to and fro every tick. Leave a gap between the two numbers, or ask for time_here in one");
                    }
                }
            }
        }

        boolean deaf(final String n, final String to) {
            for (final String m : Tree.line(n)) if (s(m).ignores.contains(to)) return true;
            return false;
        }

        /** Some branch of one and some of the other can hold at once, neither asking time_here (the first only if both). */
        boolean clash(final Expr.Node x, final Expr.Node y, final boolean both) {
            for (final Expr.Node p : Expr.branches(x)) for (final Expr.Node q : Expr.branches(y)) {
                final Map<String, Interval.Range> one = box(p);
                final Map<String, Interval.Range> two = box(q);
                if (!Interval.plain(one) || !Interval.plain(two)) continue;
                if (two.containsKey("time_here") || (both && one.containsKey("time_here"))) continue;
                if (Interval.meet(one, two)) return true;
            }
            return false;
        }
    }
}
