package dev.acemagex.instinct.core.show;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** How the plain parts of what is sent are written. */
public final class Wire {
    private Wire() {
    }

    public interface Out<T> {
        void write(T what) throws IOException;
    }

    public interface In<T> {
        T read() throws IOException;
    }

    /** A text or nothing. */
    static void text(final DataOutput out, final String s) throws IOException {
        out.writeBoolean(s != null);
        if (s != null) out.writeUTF(s);
    }

    static String text(final DataInput in) throws IOException {
        return in.readBoolean() ? in.readUTF() : null;
    }

    public static <T> void list(final DataOutput out, final List<T> l, final Out<T> each) throws IOException {
        out.writeShort(l.size());
        for (final T t : l) each.write(t);
    }

    public static <T> List<T> list(final DataInput in, final In<T> each) throws IOException {
        final int n = in.readUnsignedShort();
        final List<T> l = new ArrayList<>(Math.min(n, 256));
        for (int i = 0; i < n; i++) l.add(each.read());
        return List.copyOf(l);
    }

    public static <T> void map(final DataOutput out, final Map<String, T> m, final Out<T> each) throws IOException {
        out.writeShort(m.size());
        for (final Map.Entry<String, T> e : m.entrySet()) {
            out.writeUTF(e.getKey());
            each.write(e.getValue());
        }
    }

    public static <T> Map<String, T> map(final DataInput in, final In<T> each) throws IOException {
        final int n = in.readUnsignedShort();
        final Map<String, T> m = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            final String k = in.readUTF();
            m.put(k, each.read());
        }
        return m;
    }

    /** A value as a mind holds one: nobody, yes or no, a number, a word. Most numbers have two decimals at most, and fit an int as hundredths. */
    static void value(final DataOutput out, final Object v) throws IOException {
        if (v == null) out.writeByte(0);
        else if (v instanceof Boolean b) out.writeByte(b ? 2 : 1);
        else if (v instanceof Number n) {
            final double d = n.doubleValue();
            final int hundredths = (int) Math.round(d * 100);
            if (hundredths / 100.0 == d) {
                out.writeByte(3);
                out.writeInt(hundredths);
            } else {
                out.writeByte(4);
                out.writeDouble(d);
            }
        } else {
            out.writeByte(5);
            out.writeUTF(v.toString());
        }
    }

    static Object value(final DataInput in) throws IOException {
        final byte is = in.readByte();
        return switch (is) {
            case 0 -> null;
            case 1 -> Boolean.FALSE;
            case 2 -> Boolean.TRUE;
            case 3 -> in.readInt() / 100.0;
            case 4 -> in.readDouble();
            case 5 -> in.readUTF();
            default -> throw new IOException("no value begins with " + is);
        };
    }

    static void point(final DataOutput out, final Shot.Point p) throws IOException {
        out.writeBoolean(p != null);
        if (p == null) return;
        out.writeInt((int) Math.round(p.x() * Shot.FINE));
        out.writeInt((int) Math.round(p.y() * Shot.FINE));
        out.writeInt((int) Math.round(p.z() * Shot.FINE));
    }

    static Shot.Point point(final DataInput in) throws IOException {
        return in.readBoolean() ? new Shot.Point(in.readInt() / Shot.FINE, in.readInt() / Shot.FINE, in.readInt() / Shot.FINE) : null;
    }
}
