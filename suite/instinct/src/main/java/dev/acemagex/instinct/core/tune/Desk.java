package dev.acemagex.instinct.core.tune;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.show.Wire;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything that can be turned of one kind of creature, in the order in which it is shown: as its files say it. */
public record Desk(String creature, List<Topic> topics, List<Dial> dials, List<Does> does) {
    public static final Desk NONE = new Desk("", List.of(), List.of(), List.of());

    /** What some of the numbers are about: a state with its own words, or one of {@link Dials}'s topics with none. */
    public record Topic(String id, String says) {
    }

    /**
     * Something that can be switched off, and a state that it can be sent to besides.
     *
     * @param id a state's name, or where a door stands
     * @param of the state whose door it is, "anytime" for one of any state's, empty for a state
     * @param to where a door leads, empty for a state
     * @param says a state's words, or a door's condition
     * @param still the states that go there all the same, since they have nowhere else to go
     */
    public record Does(String id, String of, String to, String says, List<String> still) {
        public boolean state() {
            return of.isEmpty();
        }
    }

    /** What is not as the files say it: numbers, and by each kind of creature what is switched off. */
    public record Now(Map<Dial.Key, Changes.Change> changes, Map<String, Set<String>> off) {
    }

    /** Its states in the order of its file, each with its doors after it; those that open at any time come first. */
    static List<Does> does(final Tree tree) {
        final List<Does> out = new ArrayList<>();
        doors(out, "anytime", tree.anytime, false);
        for (final Tree.State s : tree.states.values()) {
            final List<String> still = new ArrayList<>();
            if (within(tree.start, s.name)) still.add("its start");
            for (final Tree.State o : tree.states.values()) {
                if (within(o.name, s.name)) continue; // it is in it then
                if (o.otherwiseAt != null && within(o.otherwiseAt, s.name) || leads(o.then, s.name) || leads(o.start, s.name)) still.add(o.name);
            }
            out.add(new Does(s.name, "", "", s.says == null ? "" : s.says, still));
            doors(out, s.name, s.go, false);
            doors(out, s.name, s.then, true);
            doors(out, s.name, s.start, true);
        }
        return out;
    }

    private static void doors(final List<Does> out, final String of, final List<Tree.Door> doors, final boolean must) {
        for (int i = 0; doors != null && i < doors.size(); i++) {
            final Tree.Door d = doors.get(i);
            final List<String> still = must && i == doors.size() - 1 ? List.of(of) : List.of();
            out.add(new Does(d.at, of, String.join(", ", d.targets()), d.when == null ? "" : Expr.show(d.when), still));
            for (final Tree.Choice c : d.of) out.add(new Does(c.at, of, c.to, c.when == null ? "" : Expr.show(c.when), still));
        }
    }

    private static boolean within(final String state, final String in) {
        return Tree.line(state).contains(in);
    }

    /** Whether the last door of a list, which always opens, may lead into it: among several, once the others rest or need something. */
    private static boolean leads(final List<Tree.Door> doors, final String into) {
        return doors != null && !doors.isEmpty() && doors.get(doors.size() - 1).targets().stream().anyMatch(t -> within(t, into));
    }

    /** Its topics by their dials: the senses and the area, then its states as its file has them, then the others. */
    public static Desk of(final String creature, final Tree tree, final List<Dial> dials) {
        final Set<String> ids = new LinkedHashSet<>(List.of(Dials.SENSES));
        ids.addAll(tree.states.keySet());
        ids.add(Dials.AREA);
        for (final Dial d : dials) ids.add(d.topic());
        final List<Topic> topics = new ArrayList<>();
        final List<Dial> sorted = new ArrayList<>();
        for (final String id : ids) {
            final List<Dial> of = dials.stream().filter(d -> d.topic().equals(id)).toList();
            if (of.isEmpty()) continue;
            final Tree.State s = tree.states.get(id);
            topics.add(new Topic(id, s == null ? "" : s.says));
            sorted.addAll(of);
        }
        if (!tree.states.isEmpty()) topics.add(Math.min(1, topics.size()), new Topic(DOES, ""));
        return new Desk(creature, topics, sorted, does(tree));
    }

    /** The topic of what it does, which has no numbers. */
    public static final String DOES = "#does";

    public byte[] write() {
        return bytes(out -> {
            out.writeUTF(creature);
            Wire.list(out, topics, t -> {
                out.writeUTF(t.id);
                out.writeUTF(t.says);
            });
            Wire.list(out, dials, d -> {
                key(out, d.key());
                out.writeUTF(d.name());
                out.writeDouble(d.value());
                out.writeUTF(d.unit());
                out.writeUTF(d.topic());
                out.writeUTF(d.says());
                out.writeDouble(d.least());
                out.writeDouble(d.most());
                out.writeDouble(d.step());
                Wire.list(out, d.uses(), out::writeUTF);
                out.writeUTF(d.ring());
                Wire.list(out, d.against(), out::writeUTF);
            });
            Wire.list(out, does, d -> {
                out.writeUTF(d.id);
                out.writeUTF(d.of);
                out.writeUTF(d.to);
                out.writeUTF(d.says);
                Wire.list(out, d.still, out::writeUTF);
            });
        });
    }

    public static Desk read(final byte[] from) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(from));
        return new Desk(in.readUTF(), Wire.list(in, () -> new Topic(in.readUTF(), in.readUTF())), Wire.list(in, () -> {
            final Dial.Key k = key(in);
            return new Dial(k.file(), k.place(), in.readUTF(), in.readDouble(), in.readUTF(), in.readUTF(), in.readUTF(), in.readDouble(), in.readDouble(), in.readDouble(), Wire.list(in, in::readUTF), in.readUTF(), Wire.list(in, in::readUTF));
        }), Wire.list(in, () -> new Does(in.readUTF(), in.readUTF(), in.readUTF(), in.readUTF(), Wire.list(in, in::readUTF))));
    }

    /** What is changed and switched off, as every one who has a desk open is told it. */
    public static byte[] write(final Changes changes, final Map<String, Set<String>> off) {
        return bytes(out -> {
            Wire.list(out, List.copyOf(changes.all().entrySet()), e -> {
                key(out, e.getKey());
                out.writeDouble(e.getValue().from());
                out.writeDouble(e.getValue().to());
                out.writeUTF(e.getValue().by());
            });
            Wire.map(out, off, s -> Wire.list(out, List.copyOf(s), out::writeUTF));
        });
    }

    public static Now now(final byte[] from) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(from));
        final Map<Dial.Key, Changes.Change> out = new LinkedHashMap<>();
        Wire.list(in, () -> out.put(key(in), new Changes.Change(in.readDouble(), in.readDouble(), in.readUTF())) == null);
        return new Now(out, Wire.map(in, () -> new LinkedHashSet<>(Wire.list(in, in::readUTF))));
    }

    private static void key(final DataOutput out, final Dial.Key k) throws IOException {
        out.writeUTF(k.file());
        Wire.list(out, k.place(), out::writeUTF);
    }

    private static Dial.Key key(final DataInput in) throws IOException {
        return new Dial.Key(in.readUTF(), Wire.list(in, in::readUTF));
    }

    private static byte[] bytes(final Wire.Out<DataOutputStream> how) {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(all)) {
            how.write(out);
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
        return all.toByteArray();
    }
}
