package dev.acemagex.stint.record;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DynamicOps;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.api.StintProp;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.slf4j.Logger;

/**
 * A record's props (Stint 0.2.0), kept in {@link Rec#props} as 0.1.0 reserved them: {@code { step, line }}, the line
 * Heddle's own {@link PropLine#CODEC} as NBT, under {@link Rec#PROPS_FORMAT} 1. A line that no longer reads (a model
 * since removed) is kept as its tag and skipped when read, as an unreadable step state is kept. Internal.
 */
public final class PropStore {

    private static final Logger LOG = LogUtils.getLogger();
    /** A prop's key is at most this long, so the drawing key {@code <step index>.<key>} stays within Heddle's 32 characters (current values, not api). */
    public static final int MAX_KEY = 24;
    /** At most this many props a step owns (about 260 bytes a line as NBT: eight keep a step's shown data under its 4 KiB). */
    public static final int MAX_PER_STEP = 8;
    /** At most this many props a record holds. */
    public static final int MAX_PER_RECORD = 32;
    private static final Set<String> warned = new HashSet<>();

    private PropStore() {
    }

    /** Every readable prop, in the order set. */
    public static List<StintProp> all(final Rec r, final DynamicOps<Tag> ops) {
        final List<StintProp> out = new ArrayList<>();
        for (final CompoundTag t : r.props) read(t, ops).ifPresent(out::add);
        return out;
    }

    /** The readable props a step owns, in the order set. */
    public static List<PropLine> of(final Rec r, final String step, final DynamicOps<Tag> ops) {
        final List<PropLine> out = new ArrayList<>();
        for (final CompoundTag t : r.props) {
            if (!step.equals(t.getString("step"))) continue;
            read(t, ops).ifPresent(p -> out.add(p.line()));
        }
        return out;
    }

    /** Adds a prop a step owns, or replaces the one with the same key; throws past the bounds above. */
    public static void set(final Rec r, final String step, final PropLine line, final DynamicOps<Tag> ops) {
        Objects.requireNonNull(line, "line");
        if (line.key().length() > MAX_KEY) throw new IllegalArgumentException("a prop's key is at most " + MAX_KEY + " characters, not " + line.key());
        // a prop backed by an entity needs Stint to make and remove the entity (the contract's "Props"): not in 0.2.0
        if (line.entity().isPresent()) throw new IllegalArgumentException("a prop backed by an entity is not supported in Stint 0.2.0: " + line.key());
        final CompoundTag tag = write(step, line, ops);
        final int at = index(r, step, line.key());
        if (at >= 0) {
            r.props.set(at, tag);
            return;
        }
        if (count(r, step) >= MAX_PER_STEP) throw new IllegalArgumentException("a step owns at most " + MAX_PER_STEP + " props");
        if (r.props.size() >= MAX_PER_RECORD) throw new IllegalArgumentException("a record holds at most " + MAX_PER_RECORD + " props");
        r.props.add(tag);
    }

    /** Changes a prop by step and key; false when there is none, or its line no longer reads. */
    public static boolean change(final Rec r, final String step, final String key, final UnaryOperator<PropLine> change, final DynamicOps<Tag> ops) {
        final int at = index(r, step, key);
        if (at < 0) return false;
        final Optional<StintProp> p = read(r.props.get(at), ops);
        if (p.isEmpty()) return false;
        final PropLine next = Objects.requireNonNull(change.apply(p.get().line()), "a changed prop");
        if (!next.key().equals(key)) throw new IllegalArgumentException("a change keeps the prop's key (" + key + ", not " + next.key() + ")");
        r.props.set(at, write(step, next, ops));
        return true;
    }

    /** Removes a prop by step and key; false when there is none. */
    public static boolean remove(final Rec r, final String step, final String key) {
        final int at = index(r, step, key);
        if (at < 0) return false;
        r.props.remove(at);
        return true;
    }

    /** The lines a step owns as a list tag for its shown data (only the readable ones), or empty when it owns none. */
    public static Optional<ListTag> shown(final Rec r, final String step, final DynamicOps<Tag> ops) {
        final ListTag out = new ListTag();
        for (final CompoundTag t : r.props) {
            if (!step.equals(t.getString("step")) || read(t, ops).isEmpty()) continue;
            out.add(t.getCompound("line").copy());
        }
        return out.isEmpty() ? Optional.empty() : Optional.of(out);
    }

    static CompoundTag write(final String step, final PropLine line, final DynamicOps<Tag> ops) {
        final CompoundTag t = new CompoundTag();
        t.putString("step", step);
        t.put("line", PropLine.CODEC.encodeStart(ops, line).getOrThrow(IllegalArgumentException::new));
        return t;
    }

    static Optional<StintProp> read(final CompoundTag t, final DynamicOps<Tag> ops) {
        final String step = t.getString("step");
        final Optional<PropLine> l = PropLine.CODEC.parse(ops, t.get("line")).result();
        if (l.isEmpty() || step.isEmpty()) {
            if (warned.add(t.toString())) LOG.warn("Stint: a prop in a record could not be read and is kept, skipped: {}", t);
            return Optional.empty();
        }
        return Optional.of(new StintProp(step, l.get()));
    }

    private static int index(final Rec r, final String step, final String key) {
        for (int i = 0; i < r.props.size(); i++) {
            final CompoundTag t = r.props.get(i);
            if (step.equals(t.getString("step")) && key.equals(t.getCompound("line").getString("key"))) return i;
        }
        return -1;
    }

    private static int count(final Rec r, final String step) {
        int n = 0;
        for (final CompoundTag t : r.props) if (step.equals(t.getString("step"))) n++;
        return n;
    }
}
