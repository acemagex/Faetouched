package dev.acemagex.instinct.core.show;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a client needs to know of a tree to show a mind's choices: its doors with their conditions, and its names. Sent once to
 * one who watches; what changes is in each {@link Shot}, whose values are in the order of {@link #names}.
 *
 * @param names every fact and memory, but for the facts that a mind counts itself
 * @param memory how many of {@code names}, from its end, are memory
 * @param kinds of what kind each name is, as {@link Expr.Kind#is()} says it
 * @param since the facts that count from the end of a state, with that state
 * @param off the states and doors that are switched off
 */
public record Sheet(String creature, List<String> names, int memory, Map<String, String> kinds, Map<String, String> since, Map<String, Double> numbers,
        List<Way> anytime, Map<String, State> states, Set<String> off) {
    /** A door: its place, its condition, or null; and where it picks among several, how ("best" or "odds") and which. */
    public record Way(String at, String to, Expr.Node when, String pick, List<Choice> of) {
    }

    public record Choice(String at, String to, Expr.Node when, Expr.Node by) {
    }

    /** {@code then} is null where nothing it does has an end that leads on. */
    public record State(String says, boolean commits, int most, Expr.Node needs, List<String> ignores, List<Way> go, List<Way> then, String otherwise) {
    }

    public static Sheet of(final Tree tree) {
        final List<String> names = new ArrayList<>();
        final Map<String, String> kinds = new LinkedHashMap<>();
        final Map<String, String> since = new LinkedHashMap<>();
        for (final Map.Entry<String, Json.Obj> e : tree.facts.entrySet()) {
            if ("since_state".equals(e.getValue().get("type"))) since.put(e.getKey(), String.valueOf(e.getValue().get("state")));
            else names.add(e.getKey());
        }
        names.addAll(tree.memoryStart.keySet());
        for (final String n : names) kinds.put(n, tree.names.get(n).is());
        final Map<String, State> states = new LinkedHashMap<>();
        for (final Tree.State s : tree.states.values()) {
            states.put(s.name, new State(s.says == null ? "" : s.says, s.commits, s.most, s.needs, List.copyOf(s.ignores), ways(s.go), s.then == null ? null : ways(s.then), s.otherwiseAt));
        }
        return new Sheet(tree.creature == null ? "" : tree.creature, List.copyOf(names), tree.memoryStart.size(), kinds, since, new LinkedHashMap<>(tree.numbers), ways(tree.anytime), states, tree.off);
    }

    private static List<Way> ways(final List<Tree.Door> doors) {
        return doors.stream().map(d -> new Way(d.at, d.to, d.when, d.pick, d.of.stream().map(c -> new Choice(c.at, c.to, c.when, c.by)).toList())).toList();
    }

    public byte[] write() {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(all)) {
            out.writeUTF(creature);
            Wire.list(out, names, out::writeUTF);
            out.writeShort(memory);
            Wire.map(out, kinds, out::writeUTF);
            Wire.map(out, since, out::writeUTF);
            Wire.map(out, numbers, out::writeDouble);
            ways(out, anytime);
            Wire.map(out, states, s -> {
                out.writeUTF(s.says);
                out.writeBoolean(s.commits);
                out.writeInt(s.most);
                node(out, s.needs);
                Wire.list(out, s.ignores, out::writeUTF);
                ways(out, s.go);
                out.writeBoolean(s.then != null);
                if (s.then != null) ways(out, s.then);
                Wire.text(out, s.otherwise);
            });
            Wire.list(out, List.copyOf(off), out::writeUTF);
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
        return all.toByteArray();
    }

    public static Sheet read(final byte[] from) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(from));
        return new Sheet(in.readUTF(), Wire.list(in, in::readUTF), in.readUnsignedShort(), Wire.map(in, in::readUTF), Wire.map(in, in::readUTF), Wire.map(in, in::readDouble),
                ways(in), Wire.map(in, () -> new State(in.readUTF(), in.readBoolean(), in.readInt(), node(in), Wire.list(in, in::readUTF), ways(in), in.readBoolean() ? ways(in) : null, Wire.text(in))), Set.copyOf(Wire.list(in, in::readUTF)));
    }

    /** A condition goes as its text, which reads back the same. */
    private static void node(final DataOutputStream out, final Expr.Node e) throws IOException {
        Wire.text(out, e == null ? null : Expr.show(e));
    }

    private static Expr.Node node(final DataInputStream in) throws IOException {
        final String text = Wire.text(in);
        try {
            return text == null ? null : Expr.parse(text);
        } catch (final Expr.Wrong ex) {
            throw new IOException(ex);
        }
    }

    private static void ways(final DataOutputStream out, final List<Way> ways) throws IOException {
        Wire.list(out, ways, w -> {
            out.writeUTF(w.at);
            Wire.text(out, w.to);
            node(out, w.when);
            Wire.text(out, w.pick);
            Wire.list(out, w.of, c -> {
                out.writeUTF(c.at);
                out.writeUTF(c.to);
                node(out, c.when);
                node(out, c.by);
            });
        });
    }

    private static List<Way> ways(final DataInputStream in) throws IOException {
        return Wire.list(in, () -> new Way(in.readUTF(), Wire.text(in), node(in), Wire.text(in), Wire.list(in, () -> new Choice(in.readUTF(), in.readUTF(), node(in), node(in)))));
    }
}
