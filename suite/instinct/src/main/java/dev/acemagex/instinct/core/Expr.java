package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The conditions and numbers a tree file writes as text: {@code gap < gore_range and not steep}. {@link #parse} gives a
 * tree of nodes; {@link #type} checks it against the names the file declares, units included; {@link #run} gives its
 * value; {@link #show} the same text with each name's value beside it, for the log. No assignment, no loops, no calls
 * but {@code has}, {@code min}, {@code max} and {@code random} (only in {@code set}). The trial's {@code expr.js}, word for
 * word in its messages.
 */
public final class Expr {
    private Expr() {
    }

    /** A condition or a number, as read. */
    public sealed interface Node permits Num, Str, Bool, Name, Call, Op {
    }

    public record Num(double v) implements Node {
    }

    public record Str(String v) implements Node {
    }

    public record Bool(boolean v) implements Node {
    }

    public record Name(String name) implements Node {
    }

    public record Call(String call, List<Node> args) implements Node {
    }

    /** A binary operator, or {@code not} and {@code neg} with {@code b} null. */
    public record Op(String op, Node a, Node b) implements Node {
    }

    /** A fault in how a condition is written, or in its types: the message follows the condition's text. */
    public static final class Wrong extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public Wrong(final String message) {
            super(message);
        }
    }

    /**
     * What a name is: {@code number}, {@code yesno}, {@code one_of} (with its values), {@code creature}, {@code place},
     * {@code crossing}, or {@code word} (a quoted word in a condition). A number may have a range, a value for nobody and
     * a unit (null: fits any).
     */
    public record Kind(String is, List<String> values, String word, double[] range, Object nobody, String unit) {
        public static Kind of(final String is) {
            return new Kind(is, null, null, null, null, null);
        }

        public static Kind number(final String unit) {
            return new Kind("number", null, null, null, null, unit);
        }

        Kind withUnit(final String u) {
            return new Kind(is, values, word, range, nobody, u);
        }
    }

    private static final Map<String, Integer> CALLS = Map.of("has", 1, "min", 2, "max", 2, "random", 2);
    private static final List<String> CALL_ORDER = List.of("has", "min", "max", "random");
    private static final Pattern WORD = Pattern.compile("^[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*");
    private static final Pattern NUM = Pattern.compile("^\\d+(\\.\\d+)?");
    private static final Pattern SIGN = Pattern.compile("^(<=|>=|==|!=|<|>|\\+|-|\\*|/|\\(|\\)|,)");
    private static final Pattern QUOTED = Pattern.compile("^'([a-z0-9_]*)'");
    private static final Set<String> COMPARE = Set.of("<", "<=", ">", ">=", "==", "!=");

    private record Tok(String k, String text, Object v, int at) {
    }

    /** JavaScript's whitespace ({@code \s}, {@code trim}): the no-break space and the byte-order mark among it. */
    public static boolean space(final char c) {
        return (c >= 9 && c <= 13) || c == 32 || c == 0xA0 || c == 0x1680 || (c >= 0x2000 && c <= 0x200A) || c == 0x2028 || c == 0x2029 || c == 0x202F || c == 0x205F || c == 0x3000 || c == 0xFEFF;
    }

    /** A word, a creature or a place as the log can hold it: trimmed, and each run of whitespace a comma. */
    public static String squeeze(final String s) {
        int a = 0;
        int b = s.length();
        while (a < b && space(s.charAt(a))) a++;
        while (b > a && space(s.charAt(b - 1))) b--;
        final StringBuilder out = new StringBuilder();
        boolean gap = false;
        for (int i = a; i < b; i++) {
            final char c = s.charAt(i);
            if (space(c)) gap = true;
            else {
                if (gap) out.append(',');
                gap = false;
                out.append(c);
            }
        }
        return out.toString();
    }

    public static Node parse(final String text) {
        final List<Tok> toks = new ArrayList<>();
        int at = 0;
        while (at < text.length()) {
            final String rest = text.substring(at);
            final char c = rest.charAt(0);
            if (space(c)) {
                at++;
                continue;
            }
            Matcher m;
            if ((m = NUM.matcher(rest)).find()) toks.add(new Tok("num", m.group(), Double.valueOf(m.group()), at));
            else if ((m = WORD.matcher(rest)).find()) {
                final String w = m.group();
                toks.add(new Tok(List.of("and", "or", "not", "true", "false").contains(w) ? w : "word", w, w, at));
            } else if ((m = SIGN.matcher(rest)).find()) toks.add(new Tok(m.group(), m.group(), null, at));
            else if ((m = QUOTED.matcher(rest)).find()) toks.add(new Tok("str", m.group(), m.group(1), at));
            else {
                final String hint = switch (c) {
                    case '&' -> ": write \"and\"";
                    case '|' -> ": write \"or\"";
                    case '!' -> ": write \"not\"";
                    case '=' -> ": write \"==\"";
                    default -> "";
                };
                throw new Wrong("cannot read \"" + c + "\" at character " + (at + 1) + hint);
            }
            at += m.group().length();
        }
        if (toks.isEmpty()) throw new Wrong("is empty");
        final Parser p = new Parser(toks);
        final Node e = p.or();
        if (p.i < toks.size()) throw new Wrong("did not expect \"" + toks.get(p.i).text() + "\" at character " + (toks.get(p.i).at() + 1));
        return e;
    }

    private static final class Parser {
        final List<Tok> toks;
        int i;

        Parser(final List<Tok> toks) {
            this.toks = toks;
        }

        String peek() {
            return i < toks.size() ? toks.get(i).k() : "end";
        }

        Tok take(final String k) {
            if (!peek().equals(k)) throw new Wrong("expected \"" + k + "\" " + (i < toks.size() ? "at character " + (toks.get(i).at() + 1) : "at the end"));
            return toks.get(i++);
        }

        Node atom() {
            final String k = peek();
            switch (k) {
                case "num":
                    return new Num((Double) toks.get(i++).v());
                case "str":
                    return new Str((String) toks.get(i++).v());
                case "true", "false":
                    i++;
                    return new Bool(k.equals("true"));
                case "-":
                    i++;
                    return new Op("neg", atom(), null);
                case "(": {
                    i++;
                    final Node e = or();
                    take(")");
                    return e;
                }
                case "word": {
                    final String name = (String) toks.get(i++).v();
                    if (!peek().equals("(")) return new Name(name);
                    i++;
                    final List<Node> args = new ArrayList<>();
                    args.add(or());
                    while (peek().equals(",")) {
                        i++;
                        args.add(or());
                    }
                    take(")");
                    return new Call(name, args);
                }
                default:
                    throw new Wrong(i < toks.size() ? "did not expect \"" + k + "\" at character " + (toks.get(i).at() + 1) : "ends too early");
            }
        }

        Node mul() {
            Node a = atom();
            while (peek().equals("*") || peek().equals("/")) {
                final String op = toks.get(i++).k();
                a = new Op(op, a, atom());
            }
            return a;
        }

        Node add() {
            Node a = mul();
            while (peek().equals("+") || peek().equals("-")) {
                final String op = toks.get(i++).k();
                a = new Op(op, a, mul());
            }
            return a;
        }

        Node cmp() {
            final Node a = add();
            if (!COMPARE.contains(peek())) return a;
            final String op = toks.get(i++).k();
            final Node e = new Op(op, a, add());
            if (COMPARE.contains(peek())) throw new Wrong("two comparisons in a row: join them with \"and\"");
            return e;
        }

        Node not() {
            if (peek().equals("not")) {
                i++;
                return new Op("not", not(), null);
            }
            return cmp();
        }

        Node and() {
            Node a = not();
            while (peek().equals("and")) {
                i++;
                a = new Op("and", a, not());
            }
            return a;
        }

        Node or() {
            Node a = and();
            while (peek().equals("or")) {
                i++;
                a = new Op("or", a, and());
            }
            return a;
        }
    }

    // ---- types ----

    /** Its kind, checked against the names given; {@code unknown} says what is wrong with a name not among them. */
    public static Kind type(final Node e, final Map<String, Kind> names, final Function<String, String> unknown) {
        return switch (e) {
            case Num n -> Kind.number(null);
            case Bool b -> Kind.of("yesno");
            case Str s -> new Kind("word", null, s.v(), null, null, null);
            case Name n -> {
                final Kind k = names.get(n.name());
                if (k == null) throw new Wrong(unknown.apply(n.name()));
                yield k;
            }
            case Call c -> {
                if (!CALLS.containsKey(c.call())) throw new Wrong("there is no " + c.call() + "(): there are " + String.join(", ", CALL_ORDER.stream().map(x -> x + "()").toList()));
                if (c.args().size() != CALLS.get(c.call())) throw new Wrong(c.call() + "() takes " + CALLS.get(c.call()));
                if (c.call().equals("has")) {
                    final Kind got = type(c.args().get(0), names, unknown);
                    if (!List.of("creature", "place", "crossing").contains(got.is())) throw new Wrong("has() asks after a creature, a place or a crossing, and " + show(c.args().get(0)) + " is a " + got.is());
                    yield Kind.of("yesno");
                }
                final Kind a = want(c.args().get(0), "number", c.call() + "()", names, unknown);
                final Kind b = want(c.args().get(1), "number", c.call() + "()", names, unknown);
                yield Kind.number(same(a, b, c.args().get(0), c.args().get(1), "the two of " + c.call() + "()"));
            }
            case Op o -> switch (o.op()) {
                case "not" -> {
                    want(o.a(), "yesno", "not", names, unknown);
                    yield Kind.of("yesno");
                }
                case "neg" -> Kind.number(want(o.a(), "number", "-", names, unknown).unit());
                case "and", "or" -> {
                    want(o.a(), "yesno", o.op(), names, unknown);
                    want(o.b(), "yesno", o.op(), names, unknown);
                    yield Kind.of("yesno");
                }
                case "+", "-" -> {
                    final Kind a = want(o.a(), "number", o.op(), names, unknown);
                    final Kind b = want(o.b(), "number", o.op(), names, unknown);
                    yield Kind.number(same(a, b, o.a(), o.b(), null));
                }
                case "*", "/" -> {
                    want(o.a(), "number", o.op(), names, unknown);
                    want(o.b(), "number", o.op(), names, unknown);
                    yield Kind.number(null);
                }
                case "<", "<=", ">", ">=" -> {
                    final Kind a = want(o.a(), "number", o.op(), names, unknown);
                    final Kind b = want(o.b(), "number", o.op(), names, unknown);
                    same(a, b, o.a(), o.b(), null);
                    yield Kind.of("yesno");
                }
                default -> { // == and !=
                    final Kind a = type(o.a(), names, unknown);
                    final Kind b = type(o.b(), names, unknown);
                    if (a.is().equals("one_of") && b.is().equals("word")) {
                        if (!a.values().contains(b.word())) throw new Wrong(show(o.a()) + " is never '" + b.word() + "': it is one of " + String.join(", ", a.values()));
                    } else if (!a.is().equals(b.is()) || a.is().equals("word")) {
                        throw new Wrong("cannot compare " + show(o.a()) + " (" + a.is() + ") with " + show(o.b()) + " (" + b.is() + ")");
                    } else if (a.is().equals("number")) {
                        same(a, b, o.a(), o.b(), null);
                    }
                    yield Kind.of("yesno");
                }
            };
        };
    }

    private static Kind want(final Node x, final String is, final String what, final Map<String, Kind> names, final Function<String, String> unknown) {
        final Kind got = type(x, names, unknown);
        if (!got.is().equals(is)) {
            final boolean thing = got.is().equals("creature") || got.is().equals("place");
            throw new Wrong(what + " wants a " + is + ", and " + show(x) + " is a " + got.is() + (thing ? ": ask has(" + show(x) + ")" : ""));
        }
        return got;
    }

    /** The unit two numbers share; refused when both have one and they differ. */
    private static String same(final Kind a, final Kind b, final Node x, final Node y, final String what) {
        if (a.unit() != null && b.unit() != null && !a.unit().equals(b.unit())) {
            throw new Wrong((what != null ? what : show(x) + " and " + show(y)) + " are not of one kind: " + show(x) + " is in " + a.unit() + ", " + show(y) + " in " + b.unit());
        }
        return a.unit() != null ? a.unit() : b.unit();
    }

    // ---- values ----

    /** The value of a name: a fact, number, memory, {@code time_here}, or "random()" for a draw. */
    @FunctionalInterface
    public interface Get {
        Object get(String name);
    }

    public static Object run(final Node e, final Get get) {
        return switch (e) {
            case Num n -> n.v();
            case Bool b -> b.v();
            case Str s -> s.v();
            case Name n -> get.get(n.name());
            case Call c -> switch (c.call()) {
                case "has" -> run(c.args().get(0), get) != null;
                case "random" -> {
                    final double a = num(run(c.args().get(0), get));
                    final double b = num(run(c.args().get(1), get));
                    yield a + num(get.get("random()")) * (b - a);
                }
                case "min" -> Math.min(num(run(c.args().get(0), get)), num(run(c.args().get(1), get)));
                default -> Math.max(num(run(c.args().get(0), get)), num(run(c.args().get(1), get)));
            };
            case Op o -> switch (o.op()) {
                case "not" -> !truth(run(o.a(), get));
                case "neg" -> -num(run(o.a(), get));
                case "and" -> truth(run(o.a(), get)) && truth(run(o.b(), get));
                case "or" -> truth(run(o.a(), get)) || truth(run(o.b(), get));
                case "+" -> num(run(o.a(), get)) + num(run(o.b(), get));
                case "-" -> num(run(o.a(), get)) - num(run(o.b(), get));
                case "*" -> num(run(o.a(), get)) * num(run(o.b(), get));
                case "/" -> {
                    final double d = num(run(o.b(), get));
                    yield d == 0 ? 0.0 : num(run(o.a(), get)) / d;
                }
                case "<" -> num(run(o.a(), get)) < num(run(o.b(), get));
                case "<=" -> num(run(o.a(), get)) <= num(run(o.b(), get));
                case ">" -> num(run(o.a(), get)) > num(run(o.b(), get));
                case ">=" -> num(run(o.a(), get)) >= num(run(o.b(), get));
                case "==" -> same(run(o.a(), get), run(o.b(), get));
                default -> !same(run(o.a(), get), run(o.b(), get));
            };
        };
    }

    /** JavaScript's ===, for the values a tree holds: numbers by value (0 and -0 alike), the rest by equals. */
    static boolean same(final Object a, final Object b) {
        if (a instanceof Number x && b instanceof Number y) return x.doubleValue() == y.doubleValue();
        return Objects.equals(a, b);
    }

    /** A number as JavaScript reads one: nobody and no are 0, yes is 1. */
    public static double num(final Object v) {
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof Boolean b) return b ? 1 : 0;
        return 0;
    }

    public static boolean truth(final Object v) {
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0 && !Double.isNaN(n.doubleValue());
        if (v instanceof String s) return !s.isEmpty();
        return false;
    }

    // ---- words ----

    public static String show(final Node e) {
        return show(e, null);
    }

    /** The text again; with get, each name followed by its value: "gap (4.7) < gore_range (5)". */
    public static String show(final Node e, final Get get) {
        return switch (e) {
            case Num n -> Json.number(n.v());
            case Bool b -> String.valueOf(b.v());
            case Str s -> "'" + s.v() + "'";
            case Name n -> get == null ? n.name() : n.name() + " (" + say(get.get(n.name())) + ")";
            case Call c -> c.call() + "(" + String.join(", ", c.args().stream().map(x -> show(x, get)).toList()) + ")";
            case Op o -> switch (o.op()) {
                case "not" -> "not " + (o.a() instanceof Op inner && !inner.op().equals("not") ? "(" + show(o.a(), get) + ")" : show(o.a(), get));
                case "neg" -> "-" + (o.a() instanceof Op ? "(" + show(o.a(), get) + ")" : show(o.a(), get));
                default -> wrap(o, o.a(), false, get) + " " + o.op() + " " + wrap(o, o.b(), true, get);
            };
        };
    }

    private static int rank(final String op) {
        return switch (op) {
            case "or" -> 1;
            case "and" -> 2;
            case "not" -> 3;
            case "<", "<=", ">", ">=", "==", "!=" -> 4;
            case "+", "-" -> 5;
            case "*", "/" -> 6;
            default -> 7;
        };
    }

    /** Brackets where the text needs them to read back the same. */
    private static String wrap(final Op parent, final Node child, final boolean right, final Get get) {
        final String s = show(child, get);
        if (!(child instanceof Op c) || c.op().equals("not") || c.op().equals("neg")) return s;
        final int p = rank(parent.op());
        final int k = rank(c.op());
        final boolean need = k < p || k == 4 && p == 4 || (right && k == p && (parent.op().equals("-") || parent.op().equals("/")));
        return need ? "(" + s + ")" : s;
    }

    /** A value as the log writes it: none, yes, no, a number as JavaScript writes it, or the text. */
    public static String say(final Object v) {
        if (v == null) return "none";
        if (v instanceof Boolean b) return b ? "yes" : "no";
        if (v instanceof Number n) return Json.number(n.doubleValue());
        return v.toString();
    }

    /** Every name it reads; "random()" when it draws. */
    public static Set<String> names(final Node e) {
        final Set<String> out = new LinkedHashSet<>();
        names(e, out);
        return out;
    }

    private static void names(final Node e, final Set<String> into) {
        switch (e) {
            case Name n -> into.add(n.name());
            case Call c -> {
                if (c.call().equals("random")) into.add("random()");
                c.args().forEach(a -> names(a, into));
            }
            case Op o -> {
                names(o.a(), into);
                if (o.b() != null) names(o.b(), into);
            }
            default -> {
            }
        }
    }

    /** The parts joined by "and" at the top, each alone. */
    public static List<Node> parts(final Node e) {
        final List<Node> out = new ArrayList<>();
        if (e instanceof Op o && o.op().equals("and")) {
            out.addAll(parts(o.a()));
            out.addAll(parts(o.b()));
        } else out.add(e);
        return out;
    }

    /** The parts joined by "or" at the top, each alone. */
    public static List<Node> branches(final Node e) {
        final List<Node> out = new ArrayList<>();
        if (e instanceof Op o && o.op().equals("or")) {
            out.addAll(branches(o.a()));
            out.addAll(branches(o.b()));
        } else out.add(e);
        return out;
    }
}
