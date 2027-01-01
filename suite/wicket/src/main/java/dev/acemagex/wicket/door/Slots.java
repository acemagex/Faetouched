package dev.acemagex.wicket.door;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The places where a game keeps the one session it knows of: fields, and maps that are never replaced. Two sessions take turns
 * in them. Collected once; it knows no class of the game, so plain tests cover it.
 */
public final class Slots {

    private record Slot(Object owner, Field field, Object empty) {
    }

    /** What one session has in those places, while another one's lies in them. */
    public static final class Kept {
        private final Object[] values;
        private final List<Map<Object, Object>> maps = new ArrayList<>();

        private Kept(final Slots of) {
            values = of.slots.stream().map(Slot::empty).toArray();
            for (int i = 0; i < of.maps.size(); i++) maps.add(new HashMap<>());
        }

        public Object get(final int slot) {
            return values[slot];
        }

        public void put(final int slot, final Object value) {
            values[slot] = value;
        }
    }

    private final List<Slot> slots = new ArrayList<>();
    private final List<Map<Object, Object>> maps = new ArrayList<>();

    /** A field, and what it holds before a session has begun. Answers its number. A static one has no owner. */
    public int field(final Object owner, final Class<?> in, final String name, final Object empty) throws ReflectiveOperationException {
        final Field f = in.getDeclaredField(name);
        f.setAccessible(true);
        slots.add(new Slot(owner, f, empty));
        return slots.size() - 1;
    }

    /** A static map: its entries change places, the map itself stays. */
    @SuppressWarnings("unchecked")
    public void map(final Class<?> in, final String name) throws ReflectiveOperationException {
        final Field f = in.getDeclaredField(name);
        f.setAccessible(true);
        maps.add((Map<Object, Object>) f.get(null));
    }

    public Kept fresh() {
        return new Kept(this);
    }

    public Object live(final int slot) {
        try {
            return slots.get(slot).field.get(slots.get(slot).owner);
        } catch (final IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    public void put(final int slot, final Object value) {
        try {
            slots.get(slot).field.set(slots.get(slot).owner, value);
        } catch (final IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What the fields hold now, to be remembered beside them. Of the maps nothing is taken. */
    public Kept look() {
        final Kept k = fresh();
        for (int i = 0; i < slots.size(); i++) k.values[i] = live(i);
        return k;
    }

    /** The remembered values of the fields take the place of those that lie here. The maps stay. */
    public void remember(final Kept here, final Kept remembered) {
        System.arraycopy(remembered.values, 0, here.values, 0, here.values.length);
    }

    /**
     * What lies in the places goes to the one, and the other's comes in.
     *
     * @param stay fields that are left as they are, for whoever reads them from elsewhere meanwhile. What the two have of these stays with them
     */
    public void change(final Kept from, final Kept to, final int... stay) {
        for (int i = 0; i < slots.size(); i++) {
            if (has(stay, i)) continue;
            from.values[i] = live(i);
            put(i, to.values[i]);
        }
        for (int i = 0; i < maps.size(); i++) {
            final Map<Object, Object> live = maps.get(i), kept = from.maps.get(i);
            kept.clear();
            kept.putAll(live);
            live.clear();
            live.putAll(to.maps.get(i));
        }
    }

    private static boolean has(final int[] some, final int one) {
        for (final int i : some) if (i == one) return true;
        return false;
    }
}
