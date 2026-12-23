package dev.acemagex.instinct.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What each name may be for a condition to hold, when the condition is plain: parts joined by "and", each a name against
 * a fixed number or word. The checker uses it to find doors that can never open, doors always beaten by an earlier one,
 * and doors that take turns every tick; the random run uses it to bend facts toward a door. The trial's
 * {@code interval}, {@code within}, {@code implies} and {@code meet}.
 */
public final class Interval {
    private Interval() {
    }

    /** One name's allowed values: a list of yes, no or words; or a span of numbers. Mutable, as the trial's. */
    public static final class Range {
        public List<Object> is;
        public double lo;
        public double hi;
        public boolean loOpen;
        public boolean hiOpen;

        static Range of(final List<Object> is) {
            final Range r = new Range();
            r.is = is;
            return r;
        }
    }

    /** Nothing fits: the condition can never hold. */
    public static final Map<String, Range> NEVER = new LinkedHashMap<>();

    /** The names' ranges; null when the condition is not that plain; {@link #NEVER} when nothing fits. */
    public static Map<String, Range> of(final Expr.Node e, final Map<String, Expr.Kind> names, final Map<String, Double> numbers) {
        final Map<String, Range> out = new LinkedHashMap<>();
        for (final Expr.Node p : Expr.parts(e)) {
            final Expr.Node not = p instanceof Expr.Op o && o.op().equals("not") ? o.a() : null;
            final Expr.Node plain = not != null ? not : p;
            String key = null;
            if (plain instanceof Expr.Name n) key = n.name();
            else if (plain instanceof Expr.Call c && c.call().equals("has") && c.args().get(0) instanceof Expr.Name n) key = "has(" + n.name() + ")";
            if (key != null) {
                final boolean v = not == null;
                if (out.containsKey(key) && !out.get(key).is.contains(v)) return NEVER;
                out.put(key, Range.of(new ArrayList<>(List.of(v))));
                continue;
            }
            if (not != null || !(p instanceof Expr.Op op0) || op0.b() == null) return null;
            String op = op0.op();
            Expr.Node a = op0.a();
            Expr.Node b = op0.b();
            if (!(a instanceof Expr.Name an) || numbers.containsKey(an.name())) {
                if (b instanceof Expr.Name bn && !numbers.containsKey(bn.name())) {
                    final Expr.Node t = a;
                    a = b;
                    b = t;
                    op = switch (op) {
                        case "<" -> ">";
                        case ">" -> "<";
                        case "<=" -> ">=";
                        case ">=" -> "<=";
                        default -> op;
                    };
                } else return null;
            }
            final String name = ((Expr.Name) a).name();
            final Expr.Kind t = names.get(name);
            if (t == null) return null;
            if (b instanceof Expr.Str s) {
                if (t.values() == null) return null;
                final String fop = op;
                final List<Object> is = new ArrayList<>();
                for (final String v : t.values()) if (fop.equals("==") == v.equals(s.v())) is.add(v);
                final List<Object> was = out.containsKey(name) ? out.get(name).is : new ArrayList<>(t.values());
                final List<Object> kept = new ArrayList<>();
                for (final Object v : was) if (is.contains(v)) kept.add(v);
                out.put(name, Range.of(kept));
                if (kept.isEmpty()) return NEVER;
                continue;
            }
            final Double v = fixedNumber(b, numbers);
            if (v == null || t.range() == null || op.equals("!=")) return null;
            Range r = out.get(name);
            if (r == null || r.is != null) {
                r = new Range();
                r.lo = t.range()[0];
                r.hi = Math.max(t.range()[1], t.nobody() instanceof Number nb ? nb.doubleValue() : Double.NEGATIVE_INFINITY);
            }
            final double x = v;
            if ((op.equals("<") || op.equals("<=") || op.equals("==")) && x <= r.hi) {
                r.hiOpen = op.equals("<") || (x == r.hi && r.hiOpen);
                r.hi = x;
            }
            if ((op.equals(">") || op.equals(">=") || op.equals("==")) && x >= r.lo) {
                r.loOpen = op.equals(">") || (x == r.lo && r.loOpen);
                r.lo = x;
            }
            if ((op.equals(">") && x >= r.hi) || (op.equals("<") && x <= r.lo) || r.lo > r.hi || (r.lo == r.hi && (r.loOpen || r.hiOpen))) return NEVER;
            out.put(name, r);
        }
        return out;
    }

    /** A number fixed when the file loads: made of literals and the file's numbers only; else null. */
    static Double fixedNumber(final Expr.Node e, final Map<String, Double> numbers) {
        for (final String n : Expr.names(e)) if (!numbers.containsKey(n)) return null;
        final Object v = Expr.run(e, numbers::get);
        return v instanceof Number n ? n.doubleValue() : null;
    }

    static boolean within(final Range a, final Range b) {
        if (a.is != null) return b.is != null && b.is.containsAll(a.is);
        if (b.is != null) return false;
        return (a.lo > b.lo || (a.lo == b.lo && (a.loOpen || !b.loOpen))) && (a.hi < b.hi || (a.hi == b.hi && (a.hiOpen || !b.hiOpen)));
    }

    /** Whenever a holds, b holds. */
    public static boolean implies(final Map<String, Range> a, final Map<String, Range> b) {
        for (final Map.Entry<String, Range> e : b.entrySet()) {
            if (!a.containsKey(e.getKey()) || !within(a.get(e.getKey()), e.getValue())) return false;
        }
        return true;
    }

    /** a and b can hold at once. */
    public static boolean meet(final Map<String, Range> a, final Map<String, Range> b) {
        for (final Map.Entry<String, Range> e : a.entrySet()) {
            final Range x = e.getValue();
            final Range y = b.get(e.getKey());
            if (y == null) continue;
            if (x.is != null) {
                if (y.is == null || x.is.stream().noneMatch(y.is::contains)) return false;
                continue;
            }
            if (y.is != null) return false;
            final double lo = Math.max(x.lo, y.lo);
            final double hi = Math.min(x.hi, y.hi);
            if (!(lo < hi || (lo == hi && !x.loOpen && !y.loOpen && !x.hiOpen && !y.hiOpen))) return false;
        }
        return true;
    }

    public static boolean plain(final Map<String, Range> r) {
        return r != null && r != NEVER;
    }
}
