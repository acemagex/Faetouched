package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The names a tree may use (docs/engine.md): each kind of fact, task and aspect with its settings,
 * the units, and the Heddle rule names. The jar's own shelf, Heddle's rule names from Heddle's schema where its jar is on
 * the class path, and declarations files that a pack script or another mod writes. Immutable: each addition is a copy.
 */
public final class Vocabulary {
    /** Where Heddle's jar carries the schema of its rules (rule 7 of the suite's build). */
    public static final String HEDDLE_RULES = "META-INF/heddle/schemas/rule.schema.json";

    final Map<String, Json.Obj> facts = new LinkedHashMap<>();
    final Map<String, Json.Obj> tasks = new LinkedHashMap<>();
    final Map<String, Json.Obj> aspects = new LinkedHashMap<>();
    final Set<String> rules = new LinkedHashSet<>();
    final List<String> units = new ArrayList<>();
    final Map<String, String> from = new LinkedHashMap<>();
    boolean rulesKnown;

    private Vocabulary() {
    }

    /** A declarations file, or the shelf, that cannot be taken: every fault, each with its place. */
    public static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public final List<String> faults;

        Refused(final List<String> faults) {
            super(String.join("\n", faults));
            this.faults = faults;
        }
    }

    private Vocabulary copy() {
        final Vocabulary v = new Vocabulary();
        v.facts.putAll(facts);
        v.tasks.putAll(tasks);
        v.aspects.putAll(aspects);
        v.rules.addAll(rules);
        v.units.addAll(units);
        v.from.putAll(from);
        v.rulesKnown = rulesKnown;
        return v;
    }

    /** The jar's own shelf. */
    public static Vocabulary shelf() {
        try (InputStream in = Vocabulary.class.getResourceAsStream("shelf.json")) {
            if (in == null) throw new IllegalStateException("Instinct's shelf.json is not in its jar");
            return new Vocabulary().with("the shelf", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (final IOException ex) {
            throw new IllegalStateException("Instinct's shelf.json cannot be read", ex);
        }
    }

    /**
     * This vocabulary with a declarations file added ({@code "format": 1}, any of {@code rules}, {@code facts},
     * {@code tasks}, {@code aspects}, each entry of the shelf's own shape). A name taken already is refused.
     */
    public Vocabulary with(final String source, final String text) {
        final Vocabulary v = copy();
        final List<String> faults = new ArrayList<>();
        final Object raw;
        try {
            raw = Json.parse(text);
        } catch (final Json.Bad ex) {
            throw new Refused(List.of(source + ": not JSON: " + ex.getMessage()));
        }
        if (!(raw instanceof Json.Obj o)) throw new Refused(List.of(source + ": must be an object"));
        for (final String k : o.keySet()) {
            if (!List.of("format", "note", "units", "rules", "facts", "tasks", "aspects").contains(k)) faults.add(source + ": there is no \"" + k + "\" in a declarations file. There are: format, note, units, rules, facts, tasks, aspects");
        }
        if (!Double.valueOf(1).equals(o.get("format"))) faults.add(source + ": \"format\" must be 1");
        if (o.get("units") instanceof List<?> u) u.forEach(x -> { if (!v.units.contains(String.valueOf(x))) v.units.add(String.valueOf(x)); });
        if (o.get("rules") instanceof List<?> l) {
            for (final Object r : l) {
                if (!(r instanceof String s) || !s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) faults.add(source + ": rules: \"" + r + "\" is not a name such as mymod:is_broken");
                else if (v.rules.contains(s)) faults.add(source + ": rules: \"" + s + "\" is declared already" + (v.from.containsKey("rule " + s) ? " (" + v.from.get("rule " + s) + ")" : ""));
                else {
                    v.rules.add(s);
                    v.from.put("rule " + s, source);
                }
            }
        } else if (o.containsKey("rules")) faults.add(source + ": \"rules\" must be a list of names");
        add(v, source, o, "facts", v.facts, faults);
        add(v, source, o, "tasks", v.tasks, faults);
        add(v, source, o, "aspects", v.aspects, faults);
        if (!faults.isEmpty()) throw new Refused(faults);
        return v;
    }

    private static void add(final Vocabulary v, final String source, final Json.Obj o, final String key, final Map<String, Json.Obj> into, final List<String> faults) {
        if (!o.containsKey(key)) return;
        if (!(o.get(key) instanceof Json.Obj m)) {
            faults.add(source + ": \"" + key + "\" must be an object of names");
            return;
        }
        for (final Map.Entry<String, Object> e : m.entrySet()) {
            final String where = source + ": " + key + "." + e.getKey();
            if (into.containsKey(e.getKey())) {
                faults.add(where + ": is declared already (" + v.from.get(key + " " + e.getKey()) + ")");
                continue;
            }
            if (!(e.getValue() instanceof Json.Obj d)) {
                faults.add(where + ": must be an object");
                continue;
            }
            if (!(d.get("says") instanceof String)) faults.add(where + ": needs \"says\": what it is, in plain words");
            if (key.equals("facts") && !List.of("number", "yesno", "one_of", "creature", "place", "rule").contains(String.valueOf(d.get("gives")))) {
                faults.add(where + ": \"gives\" must be one of number, yesno, one_of, creature, place, rule");
            }
            if (key.equals("facts") && "one_of".equals(d.get("gives")) && !some(d.get("values"))) faults.add(where + ": a one_of needs \"values\", one or more");
            if (key.equals("facts") && "number".equals(d.get("gives")) && !(d.get("range") instanceof List)) faults.add(where + ": a number needs \"range\": [least, most], so that a run at random can vary it");
            if (key.equals("facts") && d.get("unit") != null && !v.units.isEmpty() && !v.units.contains(String.valueOf(d.get("unit")))) faults.add(where + ": there is no unit \"" + d.get("unit") + "\". There are: " + String.join(", ", v.units));
            if (key.equals("tasks") && !(d.get("ends") instanceof Boolean)) faults.add(where + ": needs \"ends\": true or false");
            if (key.equals("aspects") && !(d.get("is") instanceof String)) faults.add(where + ": needs \"is\": what kind of value it holds");
            if (key.equals("aspects") && "ways".equals(d.get("is")) && !some(d.get("values"))) faults.add(where + ": ways need \"values\", one or more");
            if (!key.equals("aspects") && !(d.get("settings") instanceof Json.Obj)) faults.add(where + ": needs \"settings\", {} for none");
            into.put(e.getKey(), d);
            v.from.put(key + " " + e.getKey(), source);
        }
    }

    private static boolean some(final Object list) {
        return list instanceof List<?> l && !l.isEmpty();
    }

    /** This vocabulary with these rule names known: from then on a rule nobody declared is flagged. */
    public Vocabulary withRules(final Collection<String> names) {
        final Vocabulary v = copy();
        v.rules.addAll(names);
        v.rulesKnown = true;
        return v;
    }

    /** Heddle's rule names, from the schema its jar carries, where the class loader finds it; else this unchanged. */
    public Vocabulary withHeddleRules(final ClassLoader loader) {
        try (InputStream in = loader.getResourceAsStream(HEDDLE_RULES)) {
            if (in == null) return this;
            return withRules(heddleRules(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        } catch (final IOException ex) {
            return this;
        }
    }

    /** Every name in an {@code enum} of Heddle's rule schema that lists a {@code heddle:} name: {@code all}, {@code heddle:all}. */
    public static Set<String> heddleRules(final String schema) {
        final Set<String> out = new LinkedHashSet<>();
        walk(Json.parse(schema), out);
        return out;
    }

    private static void walk(final Object o, final Set<String> out) {
        if (o instanceof Map<?, ?> m) {
            if (m.get("enum") instanceof List<?> l && l.stream().anyMatch(x -> x instanceof String s && s.startsWith("heddle:"))) {
                l.forEach(x -> out.add(String.valueOf(x)));
            }
            m.values().forEach(x -> walk(x, out));
        } else if (o instanceof List<?> l) l.forEach(x -> walk(x, out));
    }

    public boolean rulesKnown() {
        return rulesKnown;
    }

    public Map<String, Json.Obj> facts() {
        return java.util.Collections.unmodifiableMap(facts);
    }

    public Map<String, Json.Obj> tasks() {
        return java.util.Collections.unmodifiableMap(tasks);
    }

    public Map<String, Json.Obj> aspects() {
        return java.util.Collections.unmodifiableMap(aspects);
    }

    /** The list of every fact, task and aspect, as `instinct shelf` prints it. */
    public String print() {
        final StringBuilder b = new StringBuilder();
        b.append("Facts (\"facts\": { \"<name>\": { \"type\": <type>, <settings> } }):\n");
        facts.forEach((n, d) -> b.append(line(n, d, "gives")));
        b.append("\nTasks (\"do\": [{ \"type\": <type>, <settings> }]):\n");
        tasks.forEach((n, d) -> b.append(line(n, d, null)));
        b.append("\nAspects (\"while\": { <aspect>: <value> }):\n");
        aspects.forEach((n, d) -> b.append("  ").append(n).append(" (").append(d.get("is")).append(d.get("values") instanceof List<?> l ? ": " + String.join(", ", l.stream().map(String::valueOf).toList()) : "").append("): ").append(d.get("says")).append('\n'));
        b.append("\nUnits (\"unit\" on a number or a memory): ").append(String.join(", ", units)).append('\n');
        b.append("\nRules (a fact { \"type\": \"rule\", \"condition\" or \"quantity\": { \"type\": <rule> } }): ");
        b.append(rulesKnown ? String.join(", ", rules) : "Heddle's are not known here (its jar is not on the class path)" + (rules.isEmpty() ? "" : "; declared: " + String.join(", ", rules))).append('\n');
        return b.toString();
    }

    private static String line(final String n, final Json.Obj d, final String gives) {
        final StringBuilder b = new StringBuilder("  ").append(n);
        final List<String> notes = new ArrayList<>();
        if (gives != null) {
            String g = String.valueOf(d.get("gives"));
            if (d.get("values") instanceof List<?> l) g += " " + String.join("|", l.stream().map(String::valueOf).toList());
            if (d.get("unit") != null) g += " in " + d.get("unit");
            notes.add(g);
        } else {
            notes.add(Boolean.TRUE.equals(d.get("ends")) ? "ends by itself" : "runs while its state lasts");
            if (Boolean.TRUE.equals(d.get("can_fail"))) notes.add("can fail");
        }
        if (d.get("settings") instanceof Map<?, ?> s && !s.isEmpty()) {
            notes.add(String.join(", ", s.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).toList()));
        }
        return b.append(" (").append(String.join("; ", notes)).append("): ").append(d.get("says")).append('\n').toString();
    }
}
