package dev.acemagex.instinct.core.show;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One look at a creature, as the server sends it to one who watches: some {@link Part}s, each whole and never changed again.
 * What is sent is what differs from the look before ({@link #since}); the next look shares every part that stayed, so a row of
 * them can be kept for a while at little cost.
 */
public final class Shot {
    public static final Shot NONE = new Shot(new EnumMap<>(Part.class));

    /** Places are kept to 1/32 of a block. */
    static final double FINE = 32;

    public static final int NO_TURN = 0;
    /** It may begin its attack. */
    public static final int GIVEN = 1;
    public static final int STRIKES = 2;

    /** Read within the last {@link #LATELY} ticks. */
    public static final int FRESH = -2;
    /** Not read since somebody looks on. */
    public static final int NEVER = -1;
    public static final int LATELY = 20;

    /** What {@link Now#still} says of one that comes up out of the ground. */
    public static final String RISES = "rises";

    /**
     * Of the kinds of a track: by the game's way-finding, in one straight line, and a crossing. Then one stretch of a way that it
     * found itself, whose word is its {@code way.Way}, and the same of the best way so far while it still looks. The last stretch
     * has the goal, and one without points is a goal that no way leads to.
     */
    public static final int BY_GAME = 0;
    public static final int STRAIGHT = 1;
    public static final int CROSSING = 2;
    public static final int OWN = 3;
    public static final int GUESS = 4;

    public record Point(double x, double y, double z) {
        public Point {
            x = Math.round(x * FINE) / FINE;
            y = Math.round(y * FINE) / FINE;
            z = Math.round(z * FINE) / FINE;
        }
    }

    /**
     * Its state, and since which tick of its mind.
     *
     * @param clock what to take from the level's time to get the mind's own
     * @param why why it last changed
     * @param still why it does not think, or null
     */
    public record Now(String state, int since, long clock, String why, String still) {
    }

    /** Every fact and memory in the order of its {@link Sheet#names()}: its value, and the mind's tick at which it was read, or {@link #FRESH} or {@link #NEVER}. */
    public record Values(int sheet, List<Object> is, List<Integer> read) {
    }

    /** When its states began, when others ended that a fact counts from, and until when one rests: ticks of the mind. */
    public record Clocks(Map<String, Integer> began, Map<String, Integer> left, Map<String, Integer> rests) {
    }

    /** How far it sees somebody who stands, crouches, or crouches behind it, and how far it keeps to one it has found. */
    public record Eye(double stands, double crouches, double behind, double keeps) {
    }

    /** The land it keeps to, as {@code way.Area} has it; {@code under} or {@code free} is NaN. */
    public record Land(Point home, double radius, double under, double free) {
    }

    /** @param prey the entity it hunts, or -1 */
    public record Sight(List<Eye> eyes, int prey, Point home, Land land) {
    }

    /** One of its group. {@code part} is "none" for one with nothing to do, and {@code to} null where it is sent nowhere. */
    public record Mate(int entity, boolean leads, String part, Point to, int turn) {
    }

    /**
     * A line it goes by.
     *
     * @param at the point it makes for next
     * @param reaches whether it leads to the goal
     * @param word what else is to be said of it: a crossing's stage, say; or ""
     */
    public record Track(int kind, List<Point> points, int at, Point goal, boolean reaches, String word) {
    }

    /**
     * Places, each a number as {@code way.Trace} has it, counted from one (y in sixteenths of a block). Never changed once made.
     *
     * @param middle whether a place is the middle of a block, and not a corner
     * @param step how many there were for each of these
     */
    public record Places(int x, int y, int z, boolean middle, int step, int[] at) {
        @Override
        public boolean equals(final Object o) {
            return o == this || o instanceof Places p && x == p.x && y == p.y && z == p.z && middle == p.middle && step == p.step && Arrays.equals(at, p.at);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(at) * 31 + x;
        }

        @Override
        public String toString() {
            return at.length + " places, one of every " + step + ", from " + x + " " + y + " " + z;
        }

        /** How many of the first of these another had already, which may have kept more of them. */
        private int had(final Places o) {
            if (o == null || x != o.x || y != o.y || z != o.z || middle != o.middle || step % o.step != 0) return 0;
            final int every = step / o.step;
            final int n = Math.min(at.length, Math.ceilDiv(o.at.length, every));
            for (int i = 0; i < n; i++) if (at[i] != o.at[i * every]) return 0;
            return n;
        }
    }

    /**
     * Its last search for a way.
     *
     * @param number tells it from the one before
     * @param at where it looked, in that order, as far as was sent yet
     * @param looked how many places it looked at in all
     * @param micros what it took of the server's time
     * @param ticks from its beginning to its end, or to now
     * @param why why it ended, as {@code way.Route.Why} has it, or "looking", "stopped" or "broken"
     * @param told whether it goes where another search had come to
     */
    public record Search(int number, Places at, int looked, int micros, int ticks, String why, boolean told) {
    }

    /** @param stands where its box can stand; @param out where only its area forbids it */
    public record Ground(Places stands, Places out) {
    }

    /** What a look holds. A new part goes last; one that is not known is passed over, so that either side may be the older. */
    public enum Part {
        NOW, VALUES, CLOCKS, CHANGES, SIGHT, PACK, ROUTE, SEARCH, GROUND
    }

    private final Map<Part, Object> parts;

    private Shot(final Map<Part, Object> parts) {
        this.parts = parts;
    }

    /** The same with one part put in, or taken out with null. */
    public Shot with(final Part part, final Object value) {
        if (Objects.equals(parts.get(part), value)) return this;
        final Map<Part, Object> next = new EnumMap<>(parts);
        if (value == null) next.remove(part);
        else next.put(part, value);
        return new Shot(next);
    }

    public Now now() {
        return (Now) parts.get(Part.NOW);
    }

    public Values values() {
        return (Values) parts.get(Part.VALUES);
    }

    public Clocks clocks() {
        return (Clocks) parts.get(Part.CLOCKS);
    }

    /** Its last changes, as its log has them, oldest first. */
    @SuppressWarnings("unchecked")
    public List<String> changes() {
        return (List<String>) parts.getOrDefault(Part.CHANGES, List.of());
    }

    public Sight sight() {
        return (Sight) parts.get(Part.SIGHT);
    }

    @SuppressWarnings("unchecked")
    public List<Mate> pack() {
        return (List<Mate>) parts.getOrDefault(Part.PACK, List.of());
    }

    @SuppressWarnings("unchecked")
    public List<Track> route() {
        return (List<Track>) parts.getOrDefault(Part.ROUTE, List.of());
    }

    public Search search() {
        return (Search) parts.get(Part.SEARCH);
    }

    public Ground ground() {
        return (Ground) parts.get(Part.GROUND);
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Shot s && s.parts.equals(parts);
    }

    @Override
    public int hashCode() {
        return parts.hashCode();
    }

    @Override
    public String toString() {
        return parts.toString();
    }

    // ---- what is sent ----

    /** What makes this look of the one before, or null where they are the same. */
    public byte[] since(final Shot before) {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(all)) {
            for (final Part p : Part.values()) {
                final Object is = parts.get(p);
                final Object was = before.parts.get(p);
                if (is == was || Objects.equals(is, was)) continue;
                final ByteArrayOutputStream one = new ByteArrayOutputStream();
                final DataOutputStream to = new DataOutputStream(one);
                to.writeBoolean(is != null);
                if (is != null) write(p, to, is, was);
                out.writeByte(p.ordinal());
                out.writeShort(one.size());
                one.writeTo(out);
            }
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
        return all.size() == 0 ? null : all.toByteArray();
    }

    /** The look that follows this one by what was sent. */
    public Shot then(final byte[] news) throws IOException {
        final Map<Part, Object> next = new EnumMap<>(Part.class);
        next.putAll(parts);
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(news));
        while (in.available() > 0) {
            final int which = in.readUnsignedByte();
            final byte[] one = new byte[in.readUnsignedShort()];
            in.readFully(one);
            if (which >= Part.values().length) continue;
            final Part p = Part.values()[which];
            final DataInputStream from = new DataInputStream(new ByteArrayInputStream(one));
            if (from.readBoolean()) next.put(p, read(p, from, parts.get(p)));
            else next.remove(p);
        }
        return new Shot(next);
    }

    @SuppressWarnings("unchecked")
    private static void write(final Part p, final DataOutputStream out, final Object is, final Object was) throws IOException {
        switch (p) {
            case NOW -> {
                final Now n = (Now) is;
                Wire.text(out, n.state);
                out.writeInt(n.since);
                out.writeLong(n.clock);
                Wire.text(out, n.why);
                Wire.text(out, n.still);
            }
            case VALUES -> {
                final Values v = (Values) is;
                final Values old = was instanceof Values o && o.sheet == v.sheet && o.is.size() == v.is.size() ? o : null;
                out.writeInt(v.sheet);
                out.writeBoolean(old == null);
                out.writeShort(v.is.size());
                for (int i = 0; i < v.is.size(); i++) {
                    if (old != null && Objects.equals(old.is.get(i), v.is.get(i)) && old.read.get(i).equals(v.read.get(i))) continue;
                    out.writeShort(i);
                    out.writeInt(v.read.get(i));
                    Wire.value(out, v.is.get(i));
                }
                out.writeShort(0xFFFF);
            }
            case CLOCKS -> {
                final Clocks c = (Clocks) is;
                for (final Map<String, Integer> m : List.of(c.began, c.left, c.rests)) Wire.map(out, m, out::writeInt);
            }
            case CHANGES -> {
                final List<String> l = (List<String>) is;
                final List<String> old = was == null ? List.of() : (List<String>) was;
                int kept = Math.min(l.size(), old.size());
                while (kept > 0 && !old.subList(old.size() - kept, old.size()).equals(l.subList(0, kept))) kept--;
                out.writeByte(kept);
                Wire.list(out, l.subList(kept, l.size()), out::writeUTF);
            }
            case SIGHT -> {
                final Sight s = (Sight) is;
                Wire.list(out, s.eyes, e -> {
                    out.writeFloat((float) e.stands);
                    out.writeFloat((float) e.crouches);
                    out.writeFloat((float) e.behind);
                    out.writeFloat((float) e.keeps);
                });
                out.writeInt(s.prey);
                Wire.point(out, s.home);
                out.writeBoolean(s.land != null);
                if (s.land == null) return;
                Wire.point(out, s.land.home);
                out.writeDouble(s.land.radius);
                out.writeDouble(s.land.under);
                out.writeDouble(s.land.free);
            }
            case PACK -> Wire.list(out, (List<Mate>) is, m -> {
                out.writeInt(m.entity);
                out.writeBoolean(m.leads);
                out.writeUTF(m.part);
                Wire.point(out, m.to);
                out.writeByte(m.turn);
            });
            case ROUTE -> {
                final List<Track> l = (List<Track>) is;
                final List<Track> old = was == null ? List.of() : (List<Track>) was;
                out.writeByte(l.size());
                for (int i = 0; i < l.size(); i++) {
                    final Track t = l.get(i);
                    final boolean same = i < old.size() && old.get(i).points.equals(t.points);
                    out.writeByte(t.kind);
                    out.writeBoolean(same);
                    if (!same) Wire.list(out, t.points, q -> Wire.point(out, q));
                    out.writeShort(t.at);
                    Wire.point(out, t.goal);
                    out.writeBoolean(t.reaches);
                    out.writeUTF(t.word);
                }
            }
            case SEARCH -> {
                final Search s = (Search) is;
                out.writeInt(s.number);
                out.writeInt(s.looked);
                out.writeInt(s.micros);
                out.writeInt(s.ticks);
                out.writeUTF(s.why);
                out.writeBoolean(s.told);
                places(out, s.at, was instanceof Search o && o.number == s.number ? o.at : null);
            }
            case GROUND -> {
                final Ground g = (Ground) is;
                places(out, g.stands, null);
                places(out, g.out, null);
            }
        }
    }

    /** Places, but for the first of them that whoever reads this has. */
    private static void places(final DataOutputStream out, final Places is, final Places was) throws IOException {
        out.writeInt(is.x);
        out.writeInt(is.y);
        out.writeInt(is.z);
        out.writeBoolean(is.middle);
        out.writeInt(is.step);
        final int had = is.had(was);
        out.writeShort(had);
        out.writeShort(is.at.length - had);
        for (int i = had; i < is.at.length; i++) out.writeInt(is.at[i]);
    }

    private static Places places(final DataInputStream in, final Places was) throws IOException {
        final int x = in.readInt();
        final int y = in.readInt();
        final int z = in.readInt();
        final boolean middle = in.readBoolean();
        final int step = in.readInt();
        final int had = in.readUnsignedShort();
        final int[] at = new int[had + in.readUnsignedShort()];
        if (had > 0) {
            final int every = was == null ? 0 : step / was.step;
            if (every < 1 || Math.ceilDiv(was.at.length, every) < had) throw new IOException("places that follow none");
            for (int i = 0; i < had; i++) at[i] = was.at[i * every];
        }
        for (int i = had; i < at.length; i++) at[i] = in.readInt();
        // the very same, where nothing came: whoever draws them needs to do nothing then
        if (was != null && had == at.length && had == was.at.length && step == was.step) return was;
        return new Places(x, y, z, middle, step, at);
    }

    @SuppressWarnings("unchecked")
    private static Object read(final Part p, final DataInputStream in, final Object was) throws IOException {
        return switch (p) {
            case NOW -> new Now(Wire.text(in), in.readInt(), in.readLong(), Wire.text(in), Wire.text(in));
            case VALUES -> {
                final int sheet = in.readInt();
                final boolean whole = in.readBoolean();
                final int size = in.readUnsignedShort();
                final Values old = (Values) was;
                if (!whole && (old == null || old.is.size() != size)) throw new IOException("values that follow none");
                final List<Object> is = new ArrayList<>(whole ? Collections.nCopies(size, null) : old.is);
                final List<Integer> read = new ArrayList<>(whole ? Collections.nCopies(size, NEVER) : old.read);
                for (int i = in.readUnsignedShort(); i != 0xFFFF; i = in.readUnsignedShort()) {
                    read.set(i, in.readInt());
                    is.set(i, Wire.value(in));
                }
                yield new Values(sheet, Collections.unmodifiableList(is), Collections.unmodifiableList(read));
            }
            case CLOCKS -> new Clocks(Wire.map(in, in::readInt), Wire.map(in, in::readInt), Wire.map(in, in::readInt));
            case CHANGES -> {
                final int kept = in.readUnsignedByte();
                final List<String> old = was == null ? List.of() : (List<String>) was;
                if (kept > old.size()) throw new IOException("changes that follow none");
                final List<String> l = new ArrayList<>(old.subList(old.size() - kept, old.size()));
                l.addAll(Wire.list(in, in::readUTF));
                yield List.copyOf(l);
            }
            case SIGHT -> {
                final List<Eye> eyes = Wire.list(in, () -> new Eye(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()));
                final int prey = in.readInt();
                final Point home = Wire.point(in);
                yield new Sight(eyes, prey, home, in.readBoolean() ? new Land(Wire.point(in), in.readDouble(), in.readDouble(), in.readDouble()) : null);
            }
            case PACK -> Wire.list(in, () -> new Mate(in.readInt(), in.readBoolean(), in.readUTF(), Wire.point(in), in.readByte()));
            case ROUTE -> {
                final List<Track> old = was == null ? List.of() : (List<Track>) was;
                final List<Track> l = new ArrayList<>();
                final int n = in.readUnsignedByte();
                for (int i = 0; i < n; i++) {
                    final int kind = in.readUnsignedByte();
                    final boolean same = in.readBoolean();
                    if (same && i >= old.size()) throw new IOException("a track that follows none");
                    final List<Point> points = same ? old.get(i).points : Wire.list(in, () -> Wire.point(in));
                    l.add(new Track(kind, points, in.readUnsignedShort(), Wire.point(in), in.readBoolean(), in.readUTF()));
                }
                yield List.copyOf(l);
            }
            case SEARCH -> {
                final Search old = (Search) was;
                final int number = in.readInt();
                final int looked = in.readInt();
                final int micros = in.readInt();
                final int ticks = in.readInt();
                final String why = in.readUTF();
                final boolean told = in.readBoolean();
                yield new Search(number, places(in, old == null || old.number != number ? null : old.at), looked, micros, ticks, why, told);
            }
            case GROUND -> new Ground(places(in, null), places(in, null));
        };
    }
}
