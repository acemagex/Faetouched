package dev.acemagex.instinct.core.show;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Tree;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The ways out of the states a creature is in, as text with colours: in the order in which its mind asks them, each with its
 * condition, what every name in it was at last, and which parts hold. Worked out from a {@link Sheet} and a {@link Shot}
 * alone, wherever those are; it asks no mind anything.
 */
public final class Choices {
    /** GOOD helps a door to open, BAD keeps it shut, WAIT is what opens later by itself. */
    public enum Tone {
        HEAD, PLAIN, GOOD, BAD, WAIT, FAINT
    }

    /** What stands before a door: it opens at the mind's next look; its state rests or lacks something; its condition does not hold; or something other than its condition decides. */
    public enum Is {
        OPEN, BARRED, SHUT, OTHER
    }

    /** @param names every name of the tree in it */
    public record Span(String text, Tone tone, Set<String> names) {
        Span(final String text, final Tone tone) {
            this(text, tone, Set.of());
        }
    }

    /** @param to where it leads, or null for a line that is no door; @param at the place of the door, or empty */
    public record Line(int indent, String to, String at, Is is, List<Span> spans) {
        /** Every name of the tree in its conditions. */
        public Set<String> names() {
            final Set<String> all = new LinkedHashSet<>();
            for (final Span s : spans) all.addAll(s.names);
            return all;
        }

        public String text() {
            final StringBuilder b = new StringBuilder();
            for (final Span s : spans) b.append(s.text);
            return b.toString();
        }
    }

    /** The words of whoever shows it. */
    public interface Words {
        String say(String key, Object... with);

        /** A creature by the name the mind keeps it under. */
        String who(String id);
    }

    private final Sheet sheet;
    private final Shot shot;
    private final int t;
    private final Words words;
    private final List<String> way;
    private final Map<String, Integer> at = new HashMap<>();
    private final List<Line> out = new ArrayList<>();

    private Choices(final Sheet sheet, final Shot shot, final int t, final Words words) {
        this.sheet = sheet;
        this.shot = shot;
        this.t = t;
        this.words = words;
        way = Tree.line(shot.now().state());
        for (int i = 0; i < sheet.names().size(); i++) at.put(sheet.names().get(i), i);
    }

    /** @param t the mind's tick now; empty for one in no state, and for a look that is not of this sheet */
    public static List<Line> of(final Sheet sheet, final Shot shot, final int t, final Words words) {
        final Shot.Now now = shot.now();
        if (now == null || now.state() == null || shot.values() == null || shot.clocks() == null || shot.values().is().size() != sheet.names().size() || !sheet.states().containsKey(now.state())) return List.of();
        final Choices c = new Choices(sheet, shot, t, words);
        c.lines();
        return c.out;
    }

    private void lines() {
        final List<String> deaf = new ArrayList<>(way);
        for (final String n : way) deaf.addAll(sheet.states().get(n).ignores());
        doors("instinct.show.anytime", null, sheet.anytime(), null, deaf);
        final List<String> asked = new ArrayList<>();
        for (final String n : way) {
            asked.add(n);
            if (sheet.states().get(n).commits()) break;
        }
        for (final String n : asked) doors("instinct.show.from", n, sheet.states().get(n).go(), n, way);
        for (final String n : asked) {
            final Sheet.State s = sheet.states().get(n);
            if (s.otherwise() != null) other(words.say("instinct.show.fails", n), s.otherwise());
        }
        for (final String n : asked) {
            final Sheet.State s = sheet.states().get(n);
            if (s.then() != null) doors("instinct.show.done", n, s.then(), n, List.of());
        }
        for (final String n : asked) {
            final Sheet.State s = sheet.states().get(n);
            if (s.most() != 0) other(words.say("instinct.show.most", n, s.most(), t - began(n)), s.otherwise());
        }
        if (asked.size() < way.size()) out.add(new Line(0, null, "", Is.OTHER, List.of(new Span(words.say("instinct.show.waits", String.join(", ", way.subList(asked.size(), way.size()))), Tone.FAINT))));
    }

    private void other(final String when, final String to) {
        out.add(new Line(0, to, "", Is.OTHER, List.of(new Span(when + " → " + to, Tone.PLAIN))));
    }

    private void doors(final String head, final String of, final List<Sheet.Way> ways, final String owner, final List<String> deaf) {
        final List<Line> mine = new ArrayList<>();
        final boolean then = head.equals("instinct.show.done");
        for (final Sheet.Way w : ways) {
            if (w.to() != null && deaf.contains(w.to())) continue;
            final boolean on = then && w == ways.get(ways.size() - 1); // it must have somewhere to go, whatever is switched off
            if (w.pick() == null) {
                mine.add(door(1, w.at(), w.to(), w.when(), owner, null, then, on));
                continue;
            }
            final List<Span> spans = new ArrayList<>();
            spans.add(new Span(words.say(w.pick().equals("best") ? "instinct.show.best" : "instinct.show.odds"), Tone.PLAIN));
            condition(spans, w.when(), owner);
            final boolean off = !on && sheet.off().contains(w.at());
            if (off) spans.addAll(off("instinct.show.door_off"));
            mine.add(new Line(1, null, w.at(), w.when() != null && !holds(w.when(), owner) ? Is.SHUT : off ? Is.BARRED : Is.OTHER, spans));
            final boolean must = on && w.of().stream().noneMatch(c -> (c.when() == null || holds(c.when(), owner)) && !sheet.off().contains(c.at()) && bars(c.to(), false) == null); // as the mind has it: none is left, so the switches don't count
            for (final Sheet.Choice c : w.of()) if (!deaf.contains(c.to())) mine.add(door(2, c.at(), c.to(), c.when(), owner, c.by(), true, must));
        }
        if (mine.isEmpty()) return;
        out.add(new Line(0, null, "", Is.OTHER, List.of(new Span(of == null ? words.say(head) : words.say(head, of), Tone.HEAD))));
        out.addAll(mine);
    }

    /** @param by its score or odds, or null; @param more whether more than its condition decides, so that it is never simply open; @param on whether it opens although it is switched off */
    private Line door(final int indent, final String at, final String to, final Expr.Node when, final String owner, final Expr.Node by, final boolean more, final boolean on) {
        final boolean holds = when == null || holds(when, owner);
        final List<Span> bars = !on && sheet.off().contains(at) ? off("instinct.show.door_off") : bars(to, on);
        final List<Span> spans = new ArrayList<>();
        spans.add(new Span("→ " + to, !holds ? Tone.BAD : bars != null ? Tone.WAIT : Tone.GOOD));
        if (by != null) spans.add(new Span(" " + Expr.say(Math.round(Expr.num(Expr.run(by, n -> value(n, owner))) * 100) / 100.0), Tone.PLAIN, Expr.names(by)));
        condition(spans, when, owner);
        if (bars != null) spans.addAll(bars);
        return new Line(indent, to, at, !holds ? Is.SHUT : bars != null ? Is.BARRED : more ? Is.OTHER : Is.OPEN, spans);
    }

    private void condition(final List<Span> spans, final Expr.Node when, final String owner) {
        if (when == null) return;
        spans.add(new Span(": ", Tone.PLAIN));
        parts(spans, when, owner, true);
    }

    /** Why a state would not be entered now, as {@code Mind.bars} has it; null for nothing. */
    private List<Span> bars(final String to, final boolean on) {
        final List<String> line = Tree.line(to);
        for (final String n : line) {
            if (way.contains(n) && !n.equals(to)) continue;
            if (!on && sheet.off().contains(n)) return off("instinct.show.off", n);
            final int until = shot.clocks().rests().getOrDefault(n, t);
            if (until > t) return List.of(new Span("; ", Tone.PLAIN), new Span(words.say("instinct.show.rests", n, until - t), Tone.WAIT));
            final Sheet.State s = sheet.states().get(n);
            if (s != null && s.needs() != null && !holds(s.needs(), null)) {
                final List<Span> out = new ArrayList<>();
                out.add(new Span("; " + words.say("instinct.show.needs", n) + " ", Tone.PLAIN));
                parts(out, s.needs(), null, true);
                return out;
            }
        }
        return null;
    }

    private List<Span> off(final String key, final Object... with) {
        return List.of(new Span("; ", Tone.PLAIN), new Span(words.say(key, with), Tone.WAIT));
    }

    // ---- a condition in colours ----

    /** Each comparison by itself, coloured by whether it helps the whole. {@code good} is false inside a "not". */
    private void parts(final List<Span> into, final Expr.Node e, final String owner, final boolean good) {
        if (e instanceof Expr.Op o && (o.op().equals("and") || o.op().equals("or"))) {
            part(into, o.a(), owner, good, o.op());
            into.add(new Span(" " + o.op() + " ", Tone.PLAIN));
            part(into, o.b(), owner, good, o.op());
        } else if (e instanceof Expr.Op o && o.op().equals("not") && joined(o.a())) {
            into.add(new Span("not (", Tone.PLAIN));
            parts(into, o.a(), owner, !good);
            into.add(new Span(")", Tone.PLAIN));
        } else into.add(new Span(Expr.show(e, n -> shown(n, owner)), holds(e, owner) == good ? Tone.GOOD : Tone.BAD, Expr.names(e)));
    }

    private void part(final List<Span> into, final Expr.Node e, final String owner, final boolean good, final String in) {
        final boolean brackets = in.equals("and") && e instanceof Expr.Op o && o.op().equals("or");
        if (brackets) into.add(new Span("(", Tone.PLAIN));
        parts(into, e, owner, good);
        if (brackets) into.add(new Span(")", Tone.PLAIN));
    }

    private static boolean joined(final Expr.Node e) {
        return e instanceof Expr.Op o && (o.op().equals("and") || o.op().equals("or") || o.op().equals("not") && joined(o.a()));
    }

    private boolean holds(final Expr.Node e, final String owner) {
        return Expr.truth(Expr.run(e, n -> value(n, owner)));
    }

    // ---- values ----

    private int began(final String state) {
        return shot.clocks().began().getOrDefault(state, t);
    }

    /** As {@code Mind.get} has it, of what was last known. */
    private Object value(final String name, final String owner) {
        if (name.equals("time_here")) return owner == null ? 0.0 : (double) (t - began(owner));
        if (sheet.numbers().containsKey(name)) return sheet.numbers().get(name);
        final String state = sheet.since().get(name);
        if (state != null) return way.contains(state) ? 0.0 : shot.clocks().left().containsKey(state) ? (double) Math.min(999, t - shot.clocks().left().get(state)) : 999.0;
        final Integer i = at.get(name);
        return i == null ? null : shot.values().is().get(i);
    }

    /** The same in words: with "~" before what was not read lately, and "?" after what was not read since somebody looks on. */
    private String shown(final String name, final String owner) {
        final Object v = value(name, owner);
        final Integer i = at.get(name);
        final String kind = i == null ? "" : sheet.kinds().get(name);
        String s = Expr.say(v);
        if (v instanceof String id && "creature".equals(kind)) s = words.who(id);
        if (v instanceof String place && "place".equals(kind)) s = place(place);
        if (i == null || i >= sheet.names().size() - sheet.memory()) return s;
        final int read = shot.values().read().get(i);
        return read == Shot.FRESH ? s : read == Shot.NEVER ? s + "?" : "~" + s;
    }

    /** Whole blocks are enough to find it by. */
    private static String place(final String at) {
        final String[] p = at.split(",");
        if (p.length != 3) return at;
        try {
            return Math.round(Double.parseDouble(p[0])) + " " + Math.round(Double.parseDouble(p[1])) + " " + Math.round(Double.parseDouble(p[2]));
        } catch (final NumberFormatException ex) {
            return at;
        }
    }
}
