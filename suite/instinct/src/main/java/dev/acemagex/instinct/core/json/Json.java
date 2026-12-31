package dev.acemagex.instinct.core.json;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small JSON reader and writer of Instinct's own (docs/engine.md). It keeps the order of keys,
 * notes every key written twice in one object with its place (JSON keeps the last in silence), says the line and column
 * of what it cannot read, and drops a leading byte-order mark. Values: {@link Obj} for an object, {@code List<Object>}
 * for an array, {@code Double}, {@code Boolean}, {@code String}, and {@code null}. It names nothing outside the JDK, so
 * the command line runs on the bare jar.
 */
public final class Json {
    private Json() {
    }

    /** A JSON object: its keys in the order written, and the keys written twice anywhere inside the whole document. */
    public static final class Obj extends LinkedHashMap<String, Object> {
        private static final long serialVersionUID = 1L;
    }

    /** Text that is not JSON: the message says where. */
    public static final class Bad extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Bad(final String message) {
            super(message);
        }
    }

    /** What a read gives: the value, and each key written twice as "place: key" (the place as a tree file names it). */
    public record Read(Object value, List<String[]> twice) {
    }

    public static Read read(final String text) {
        final Reader r = new Reader(text);
        r.space();
        final Object v = r.value(new ArrayList<>());
        r.space();
        if (r.at < r.s.length()) throw r.bad("did not expect more after the end");
        return new Read(v, r.twice);
    }

    public static Object parse(final String text) {
        return read(text).value();
    }

    /** Where the number at a place stands in a text, from its first letter to behind its last; null where none is there. The place is its keys from the outside in, a list's entries as [n] from 1. */
    public static int[] span(final String text, final List<String> place) {
        final Reader r = new Reader(text);
        r.wanted = place;
        r.space();
        r.value(new ArrayList<>());
        if (r.found == null) return null;
        final int before = text.length() - r.s.length(); // a byte-order mark
        return new int[] {r.found[0] + before, r.found[1] + before};
    }

    /** The number at a place in a text, or null. */
    public static Double number(final String text, final List<String> place) {
        final int[] at = span(text, place);
        return at == null ? null : Double.valueOf(text.substring(at[0], at[1]));
    }

    /** The same text with another number at that place, and nothing else changed. */
    public static String put(final String text, final List<String> place, final double value) {
        final int[] at = span(text, place);
        if (at == null) throw new Bad("there is no number at " + place(place));
        return text.substring(0, at[0]) + number(value) + text.substring(at[1]);
    }

    private static final class Reader {
        final String s;
        int at;
        /** The number looked for, and where it was. */
        List<String> wanted;
        int[] found;
        final List<String[]> twice = new ArrayList<>();

        Reader(final String text) {
            this.s = !text.isEmpty() && text.charAt(0) == (char) 0xFEFF ? text.substring(1) : text;
        }

        Bad bad(final String what) {
            int line = 1;
            int col = 1;
            for (int i = 0; i < Math.min(at, s.length()); i++) {
                if (s.charAt(i) == '\n') {
                    line++;
                    col = 1;
                } else {
                    col++;
                }
            }
            return new Bad("line " + line + ", column " + col + ": " + what);
        }

        void space() {
            while (at < s.length() && (s.charAt(at) == ' ' || s.charAt(at) == '\t' || s.charAt(at) == '\n' || s.charAt(at) == '\r')) at++;
        }

        Object value(final List<String> path) {
            if (at >= s.length()) throw bad("the text ends too early");
            final char c = s.charAt(at);
            if (c == '{') return object(path);
            if (c == '[') return array(path);
            if (c == '"') return string();
            if (c == '-' || (c >= '0' && c <= '9')) {
                final int from = at;
                final Double is = number();
                if (path.equals(wanted)) found = new int[] {from, at};
                return is;
            }
            if (s.startsWith("true", at)) {
                at += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", at)) {
                at += 5;
                return Boolean.FALSE;
            }
            if (s.startsWith("null", at)) {
                at += 4;
                return null;
            }
            throw bad("did not expect \"" + c + "\"" + (c == '\'' ? ": JSON writes text in double quotes" : ""));
        }

        Obj object(final List<String> path) {
            final Obj o = new Obj();
            at++;
            space();
            if (at < s.length() && s.charAt(at) == '}') {
                at++;
                return o;
            }
            while (true) {
                space();
                if (at >= s.length() || s.charAt(at) != '"') throw bad("expected a key in double quotes" + (at < s.length() && s.charAt(at) == '}' ? ": a comma before \"}\" is not JSON" : ""));
                final String k = string();
                space();
                if (at >= s.length() || s.charAt(at) != ':') throw bad("expected \":\" after \"" + k + "\"");
                at++;
                space();
                final List<String> inner = new ArrayList<>(path);
                inner.add(k);
                final Object v = value(inner);
                if (o.containsKey(k)) twice.add(new String[] {place(path), k});
                o.remove(k);
                o.put(k, v);
                space();
                if (at < s.length() && s.charAt(at) == ',') {
                    at++;
                    continue;
                }
                if (at < s.length() && s.charAt(at) == '}') {
                    at++;
                    return o;
                }
                throw bad("expected \",\" or \"}\"");
            }
        }

        List<Object> array(final List<String> path) {
            final List<Object> a = new ArrayList<>();
            at++;
            space();
            if (at < s.length() && s.charAt(at) == ']') {
                at++;
                return a;
            }
            while (true) {
                space();
                final List<String> inner = new ArrayList<>(path);
                inner.add("[" + (a.size() + 1) + "]");
                a.add(value(inner));
                space();
                if (at < s.length() && s.charAt(at) == ',') {
                    at++;
                    continue;
                }
                if (at < s.length() && s.charAt(at) == ']') {
                    at++;
                    return a;
                }
                throw bad("expected \",\" or \"]\"");
            }
        }

        String string() {
            at++;
            final StringBuilder b = new StringBuilder();
            while (true) {
                if (at >= s.length()) throw bad("a text in quotes never ends");
                final char c = s.charAt(at++);
                if (c == '"') return b.toString();
                if (c == '\\') {
                    if (at >= s.length()) throw bad("a text in quotes never ends");
                    final char e = s.charAt(at++);
                    switch (e) {
                        case '"', '\\', '/' -> b.append(e);
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'n' -> b.append('\n');
                        case 'r' -> b.append('\r');
                        case 't' -> b.append('\t');
                        case 'u' -> {
                            if (at + 4 > s.length()) throw bad("a \\u needs four hex digits");
                            try {
                                b.append((char) Integer.parseInt(s.substring(at, at + 4), 16));
                            } catch (final NumberFormatException ex) {
                                throw bad("a \\u needs four hex digits");
                            }
                            at += 4;
                        }
                        default -> throw bad("there is no \\" + e + " in JSON");
                    }
                } else if (c == '\n') {
                    throw bad("a text in quotes runs over the end of its line");
                } else {
                    b.append(c);
                }
            }
        }

        Double number() {
            final int from = at;
            if (s.charAt(at) == '-') at++;
            while (at < s.length() && "0123456789.eE+-".indexOf(s.charAt(at)) >= 0) at++;
            try {
                return Double.valueOf(s.substring(from, at));
            } catch (final NumberFormatException ex) {
                at = from;
                throw bad("\"" + s.substring(from, Math.min(s.length(), from + 12)) + "\" is not a number");
            }
        }
    }

    /** A place as a tree file names it: keys joined with dots, list entries as [n] from 1; "the file" at the top. */
    public static String place(final List<String> path) {
        if (path.isEmpty()) return "the file";
        final StringBuilder b = new StringBuilder();
        for (final String p : path) {
            if (p.startsWith("[") || b.isEmpty()) b.append(p);
            else b.append('.').append(p);
        }
        return b.toString();
    }

    // ---- writing, as JavaScript's JSON.stringify writes ----

    public static String write(final Object v) {
        final StringBuilder b = new StringBuilder();
        write(b, v);
        return b.toString();
    }

    private static void write(final StringBuilder b, final Object v) {
        if (v == null) b.append("null");
        else if (v instanceof Boolean) b.append(v);
        else if (v instanceof Number n) b.append(number(n.doubleValue()));
        else if (v instanceof String str) quote(b, str);
        else if (v instanceof Map<?, ?> m) {
            b.append('{');
            boolean first = true;
            for (final Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) b.append(',');
                first = false;
                quote(b, String.valueOf(e.getKey()));
                b.append(':');
                write(b, e.getValue());
            }
            b.append('}');
        } else if (v instanceof List<?> l) {
            b.append('[');
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) b.append(',');
                write(b, l.get(i));
            }
            b.append(']');
        } else quote(b, v.toString());
    }

    private static void quote(final StringBuilder b, final String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            final char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                case '\b' -> b.append("\\b");
                case '\f' -> b.append("\\f");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        b.append('"');
    }

    /** A number as JavaScript's String(n) writes it, for the values a tree holds: 5, 4.6, 0.005, -2.5. */
    public static String number(final double d) {
        if (Double.isNaN(d)) return "NaN";
        if (Double.isInfinite(d)) return d > 0 ? "Infinity" : "-Infinity";
        if (d == 0) return "0";
        if (d == Math.rint(d) && Math.abs(d) < 1e21) return BigDecimal.valueOf(d).toBigInteger().toString();
        final double a = Math.abs(d);
        if (a >= 1e-6 && a < 1e21) return new BigDecimal(Double.toString(d)).stripTrailingZeros().toPlainString();
        final String j = Double.toString(d); // 1.0E-7 -> 1e-7, as JavaScript writes it
        final int e = j.indexOf('E');
        final String mant = j.substring(0, e).endsWith(".0") ? j.substring(0, e - 2) : j.substring(0, e);
        final String exp = j.substring(e + 1);
        return mant + "e" + (exp.startsWith("-") ? exp : "+" + exp);
    }
}
