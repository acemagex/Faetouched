package dev.acemagex.instinct.core.tune;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Every number of a creature's files as a {@link Dial}: what it is about, in which unit, and where its tree asks for it. A tree's
 * own numbers say in the file what they do; those of a body, a group and a guardian file are the same for every creature, and
 * {@code dials.json} says it of them.
 */
public final class Dials {
    /** Topics that are no state's name begin with a #: these two, and those of {@code dials.json}. */
    public static final String SENSES = "#senses";
    public static final String AREA = "#area";
    private static final List<String> UNITS = List.of("blocks a tick", "blocks", "ticks", "half hearts", "share", "degrees");
    private static final List<String> COMPARES = List.of("<", "<=", ">", ">=", "==", "!=");
    /** Settings that say how far off from the creature. */
    private static final List<String> DISTANCES = List.of("stands", "crouches", "keeps_within", "within");
    private static final Map<String, Map<List<String>, Json.Obj>> KNOWN = known();

    private Dials() {
    }

    // ---- a tree ----

    /** The numbers of a tree's file, by its text too: those it names, then those written straight into its states. */
    public static List<Dial> tree(final String file, final Tree tree, final String text) {
        final Json.Obj raw = (Json.Obj) Json.parse(text);
        final Map<String, Set<String>> uses = new LinkedHashMap<>();
        final Map<String, List<String>> asks = new LinkedHashMap<>(); // which states ask for a name
        uses(tree, raw, (name, at) -> {
            uses.computeIfAbsent(name, k -> new LinkedHashSet<>()).add(at);
            final String state = stateOf(tree, at);
            if (state != null) asks.computeIfAbsent(name, k -> new ArrayList<>()).add(state);
        });
        final Map<String, Set<String>> against = against(tree);
        final List<Dial> out = new ArrayList<>();
        String unit = "";
        for (final Map.Entry<String, Json.Obj> e : tree.notes.entrySet()) {
            final String n = e.getKey();
            final String says = String.valueOf(e.getValue().get("says"));
            unit = unit(e.getValue().get("unit"), says, unit);
            final String in = unit;
            final List<String> held = against.getOrDefault(n, Set.of()).stream().filter(tree.facts::containsKey).filter(a -> {
                final String its = tree.names.get(a).unit();
                return its == null || in.isEmpty() || its.replace('_', ' ').equals(in);
            }).toList();
            out.add(Dial.of(file, List.of("numbers", n, "value"), n, tree.numbers.get(n), unit, topic(tree, n, uses.getOrDefault(n, Set.of()), asks), says, List.copyOf(uses.getOrDefault(n, Set.of())))
                    .with(ring(tree, uses.getOrDefault(n, Set.of()), held), held));
        }
        for (final Tree.State s : tree.states.values()) literals(file, tree, s, state(raw, s.name), out);
        return out;
    }

    private static Json.Obj state(final Json.Obj raw, final String name) {
        return (Json.Obj) ((Json.Obj) raw.get("states")).get(name);
    }

    /** What is a plain number in a state: how long it takes and rests, and the settings of its tasks. */
    private static void literals(final String file, final Tree tree, final Tree.State s, final Json.Obj raw, final List<Dial> out) {
        final String topic = root(s.name);
        if (raw.get("most") instanceof Double most) literal(file, List.of("states", s.name, "most"), s.name + ": most", most, "ticks", topic, "ticks it is in this state at the most", s.name + ".most", out);
        if (raw.get("rest") instanceof Double rest) literal(file, List.of("states", s.name, "rest"), s.name + ": rest", rest, "ticks", topic, "ticks from its end until it may begin again", s.name + ".rest", out);
        if (raw.get("while") instanceof Json.Obj holds) {
            for (final Map.Entry<String, Object> e : holds.entrySet()) {
                final boolean by = e.getValue() instanceof Json.Obj; // { is, from, until }
                if (!((by ? ((Json.Obj) e.getValue()).get("is") : e.getValue()) instanceof Double d)) continue;
                final List<String> place = by ? List.of("states", s.name, "while", e.getKey(), "is") : List.of("states", s.name, "while", e.getKey());
                final Json.Obj aspect = tree.vocabulary.aspects().get(e.getKey());
                literal(file, place, s.name + ": " + e.getKey().replace('_', ' '), d, "", topic, "while it is in this state: " + (aspect == null ? e.getKey() : aspect.get("says")), s.name + ".while." + e.getKey(), out);
            }
        }
        int i = 0;
        for (final Tree.TaskSpec k : s.tasks) {
            i++;
            final Json.Obj type = tree.vocabulary.tasks().get(k.type);
            for (final Map.Entry<String, Object> e : k.settings.entrySet()) {
                if (!(e.getValue() instanceof Double d)) continue;
                literal(file, List.of("states", s.name, "do", "[" + i + "]", e.getKey()), s.name + ": " + k.type.replace('_', ' ') + " " + e.getKey().replace('_', ' '), d, e.getKey().equals("within") ? "blocks" : "", topic, "of what it does here: " + (type == null ? k.type : type.get("says")), k.at + "." + e.getKey(), out);
            }
        }
    }

    private static void literal(final String file, final List<String> place, final String name, final double value, final String unit, final String topic, final String says, final String use, final List<Dial> out) {
        out.add(Dial.of(file, place, name, value, unit, topic, says, List.of(use)).with(use.endsWith(".within") ? Dial.ROUND : "", List.of()));
    }

    /** What each name is held against somewhere: whatever is on the other side of a comparison. */
    private static Map<String, Set<String>> against(final Tree tree) {
        final Map<String, Set<String>> out = new LinkedHashMap<>();
        final List<Tree.Door> all = new ArrayList<>(tree.anytime);
        for (final Tree.State s : tree.states.values()) {
            all.addAll(s.go);
            if (s.then != null) all.addAll(s.then);
            if (s.start != null) all.addAll(s.start);
            against(s.needs, out);
        }
        for (final Tree.Door d : all) {
            against(d.when, out);
            for (final Tree.Choice c : d.of) {
                against(c.when, out);
                against(c.by, out);
            }
        }
        return out;
    }

    private static void against(final Expr.Node of, final Map<String, Set<String>> to) {
        if (of instanceof Expr.Call c) for (final Expr.Node a : c.args()) against(a, to);
        if (!(of instanceof Expr.Op o)) return;
        if (COMPARES.contains(o.op())) {
            for (final String a : Expr.names(o.a())) for (final String b : Expr.names(o.b())) {
                to.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(b);
                to.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a);
            }
            return;
        }
        against(o.a(), to);
        against(o.b(), to);
    }

    /** How a distance lies on the ground, by what asks for it; empty for a height, a speed and all else. */
    private static String ring(final Tree tree, final Set<String> uses, final List<String> against) {
        if (uses.contains("area.radius")) return Dial.HOME;
        for (final String u : uses) {
            final String setting = u.substring(u.lastIndexOf('.') + 1);
            if (setting.equals("behind")) return Dial.BEHIND;
            if (DISTANCES.contains(setting)) return Dial.ROUND;
        }
        for (final String a : against) if ("distance".equals(String.valueOf(tree.facts.get(a).get("type")))) return Dial.ROUND;
        return "";
    }

    /** Every name that something of the tree asks for, with the place: a door, or a setting. */
    private static void uses(final Tree tree, final Json.Obj raw, final BiConsumer<String, String> to) {
        if (raw.get("area") instanceof Json.Obj area) for (final Map.Entry<String, Object> e : area.entrySet()) names(e.getValue(), "area." + e.getKey(), to);
        for (final Map.Entry<String, Json.Obj> f : tree.facts.entrySet()) for (final Map.Entry<String, Object> s : f.getValue().entrySet()) if (!s.getKey().equals("type")) names(s.getValue(), "facts." + f.getKey() + "." + s.getKey(), to);
        doors(tree.anytime, to);
        for (final Tree.State s : tree.states.values()) {
            for (final String k : List.of("most", "rest")) names(state(raw, s.name).get(k), s.name + "." + k, to); // the tree keeps what they came to
            names(s.needs, s.name + ".needs", to);
            doors(s.go, to);
            if (s.then != null) doors(s.then, to);
            if (s.start != null) doors(s.start, to);
            for (final Map.Entry<String, Expr.Node> e : s.set.entrySet()) names(e.getValue(), s.name + ".set." + e.getKey(), to);
            for (final Tree.TaskSpec k : s.tasks) for (final Map.Entry<String, Object> e : k.settings.entrySet()) if (!e.getKey().equals("type")) names(e.getValue(), k.at + "." + e.getKey(), to);
            for (final Map.Entry<String, Object> e : s.holds.entrySet()) names(e.getValue(), s.name + ".while." + e.getKey(), to);
        }
    }

    private static void doors(final List<Tree.Door> doors, final BiConsumer<String, String> to) {
        for (final Tree.Door d : doors) {
            names(d.when, d.at, to);
            for (final Tree.Choice c : d.of) {
                names(c.when, c.at, to);
                names(c.by, c.at, to);
            }
        }
    }

    private static void names(final Expr.Node of, final String at, final BiConsumer<String, String> to) {
        if (of != null) for (final String n : Expr.names(of)) to.accept(n, at);
    }

    /** A setting: a name, a sum of names, or something that is neither. */
    private static void names(final Object setting, final String at, final BiConsumer<String, String> to) {
        if (!(setting instanceof String s)) return;
        try {
            names(Expr.parse(s), at, to);
        } catch (final Expr.Wrong ex) {
            // a word of another kind
        }
    }

    /** The state that a use belongs to, or for a door that is always asked the one it leads to; null for a fact. */
    private static String stateOf(final Tree tree, final String at) {
        if (at.startsWith("facts.")) return null;
        for (final Tree.Door d : tree.anytime) if (at.startsWith(d.at)) return d.targets().isEmpty() ? null : d.targets().get(0);
        String best = null;
        for (final String s : tree.states.keySet()) if (at.startsWith(s + ".") && (best == null || s.length() > best.length())) best = s;
        return best;
    }

    /**
     * What a number is about: its senses, where it settles whom it notices; its area; else the state it is named after ("gore_rest"),
     * or the first that asks for it, by a fact or itself.
     */
    private static String topic(final Tree tree, final String name, final Set<String> uses, final Map<String, List<String>> asks) {
        if (tree.area != null && name.startsWith("area")) return AREA;
        final List<String> states = new ArrayList<>(asks.getOrDefault(name, List.of()));
        for (final String u : uses) {
            if (!u.startsWith("facts.")) continue;
            final String fact = u.substring(6, u.indexOf('.', 6));
            if (tree.names.get(fact).is().equals("creature")) return SENSES;
            states.addAll(asks.getOrDefault(fact, List.of()));
        }
        final List<String> asked = states.stream().map(Dials::root).toList();
        String named = null;
        int longest = 0;
        for (final String s : tree.states.keySet()) {
            final String last = s.substring(s.lastIndexOf('.') + 1);
            if (!name.equals(last) && !name.startsWith(last + "_") || last.length() < longest) continue;
            if (!s.equals(last) && !asked.isEmpty() && !asked.contains(root(s))) continue; // "stand_most" is of the hunt that asks for it, and not of another "stand"
            if (last.length() == longest && (!asked.contains(root(s)) || asked.contains(root(named)))) continue;
            named = s;
            longest = last.length();
        }
        if (named != null) return root(named);
        return states.isEmpty() ? AREA : root(states.get(0));
    }

    private static String root(final String state) {
        final int dot = state.indexOf('.');
        return dot < 0 ? state : state.substring(0, dot);
    }

    /** The unit that is written, or with which its words begin; "the same", or "and", goes on from the number before it. */
    private static String unit(final Object written, final String says, final String before) {
        if (written != null) return String.valueOf(written).replace('_', ' ');
        for (final String u : UNITS) if (says.startsWith(u + " ")) return u;
        return says.startsWith("the same") || says.startsWith("and ") ? before : "";
    }

    // ---- the files whose numbers are the same for all ----

    /** The numbers of a body, a group or a guardian file, for which {@code kind} stands; a pace of 0 is none, since "still" means just that. */
    public static List<Dial> file(final String file, final String kind, final String text) {
        final List<Dial> out = new ArrayList<>();
        final Map<List<String>, Json.Obj> known = KNOWN.get(kind);
        walk(Json.parse(text), new ArrayList<>(), (place, value) -> {
            if (kind.equals("body") && place.get(0).equals("paces") && value == 0) return;
            for (final Map.Entry<List<String>, Json.Obj> e : known.entrySet()) {
                final String name = fits(e.getKey(), place, String.valueOf(e.getValue().get("name")));
                if (name == null) continue;
                final Json.Obj k = e.getValue();
                final Dial d = Dial.of(file, place, name, value, String.valueOf(k.get("unit")), "#" + k.get("topic"), String.valueOf(k.get("says")), List.of()).with(k.get("ring") == null ? "" : String.valueOf(k.get("ring")), List.of());
                out.add(!(k.get("ends") instanceof List<?> l) ? d : new Dial(d.file(), d.place(), d.name(), d.value(), d.unit(), d.topic(), d.says(), (Double) l.get(0), (Double) l.get(1), 100, d.uses(), d.ring(), d.against()));
                break;
            }
        });
        return out;
    }

    /** The name of a number at a place that a pattern fits, with what its last * stands for; null where it does not. */
    private static String fits(final List<String> pattern, final List<String> place, final String name) {
        if (pattern.size() != place.size()) return null;
        String any = "";
        for (int i = 0; i < place.size(); i++) {
            if (pattern.get(i).equals("*")) any = place.get(i);
            else if (!pattern.get(i).equals(place.get(i))) return null;
        }
        return name.replace("*", any.replace('_', ' '));
    }

    private interface Numbers {
        void take(List<String> place, double value);
    }

    private static void walk(final Object of, final List<String> place, final Numbers to) {
        if (of instanceof Double d) to.take(List.copyOf(place), d);
        else if (of instanceof Json.Obj o) for (final Map.Entry<String, Object> e : o.entrySet()) inner(e.getValue(), e.getKey(), place, to);
        else if (of instanceof List<?> l) for (int i = 0; i < l.size(); i++) inner(l.get(i), "[" + (i + 1) + "]", place, to);
    }

    private static void inner(final Object of, final String key, final List<String> place, final Numbers to) {
        final List<String> in = new ArrayList<>(place);
        in.add(key);
        walk(of, in, to);
    }

    private static Map<String, Map<List<String>, Json.Obj>> known() {
        try (InputStream in = Dials.class.getResourceAsStream("dials.json")) {
            final Map<String, Map<List<String>, Json.Obj>> out = new LinkedHashMap<>();
            for (final Map.Entry<String, Object> kind : ((Json.Obj) Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))).entrySet()) {
                if (!(kind.getValue() instanceof Json.Obj of)) continue;
                final Map<List<String>, Json.Obj> each = new LinkedHashMap<>();
                for (final Map.Entry<String, Object> e : of.entrySet()) each.put(List.of(e.getKey().split("\\.")), (Json.Obj) e.getValue());
                out.put(kind.getKey(), each);
            }
            return out;
        } catch (final IOException ex) {
            throw new IllegalStateException("Instinct's dials.json cannot be read", ex);
        }
    }
}
