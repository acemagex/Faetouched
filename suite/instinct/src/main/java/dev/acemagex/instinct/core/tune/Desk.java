package dev.acemagex.instinct.core.tune;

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
public record Desk(String creature, List<Topic> topics, List<Dial> dials) {
    /** What some of the numbers are about: a state with its own words, or one of {@link Dials}'s topics with none. */
    public record Topic(String id, String says) {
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
        return new Desk(creature, topics, sorted);
    }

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
        });
    }

    public static Desk read(final byte[] from) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(from));
        return new Desk(in.readUTF(), Wire.list(in, () -> new Topic(in.readUTF(), in.readUTF())), Wire.list(in, () -> {
            final Dial.Key k = key(in);
            return new Dial(k.file(), k.place(), in.readUTF(), in.readDouble(), in.readUTF(), in.readUTF(), in.readUTF(), in.readDouble(), in.readDouble(), in.readDouble(), Wire.list(in, in::readUTF), in.readUTF(), Wire.list(in, in::readUTF));
        }));
    }

    /** What is changed, as every one who has a desk open is told it. */
    public static byte[] write(final Changes changes) {
        return bytes(out -> Wire.list(out, List.copyOf(changes.all().entrySet()), e -> {
            key(out, e.getKey());
            out.writeDouble(e.getValue().from());
            out.writeDouble(e.getValue().to());
            out.writeUTF(e.getValue().by());
        }));
    }

    public static Map<Dial.Key, Changes.Change> changes(final byte[] from) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(from));
        final Map<Dial.Key, Changes.Change> out = new LinkedHashMap<>();
        Wire.list(in, () -> out.put(key(in), new Changes.Change(in.readDouble(), in.readDouble(), in.readUTF())) == null);
        return out;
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
