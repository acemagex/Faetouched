package dev.acemagex.haftandhelm.form;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What lies on one form, each piece at a place of its own, as its file has it. A piece on its way between a player and the form
 * carries the player's move: whether that move is in the player's own save tells, after a crash, which of the two has it.
 */
final class FormWork {

    private static final Logger LOG = LogUtils.getLogger();
    /** Raised when an older version could not read what this one writes. */
    private static final int FORMAT = 1;

    /** The {@code count}-th time that this player laid a piece on a form or took one off. */
    record Move(UUID by, long count) { }

    /** A piece as the game reads it, or, where it cannot, as the file has it. {@code move}: of a player whose save may not have it yet. */
    record Piece(ItemStack stack, @Nullable CompoundTag unread, @Nullable Move move) {
        static Piece settled(final ItemStack stack) {
            return new Piece(stack, null, null);
        }

        Piece settled() {
            return new Piece(stack, unread, null);
        }

        Piece moved(final Move by) {
            return new Piece(stack, unread, by);
        }

        /** Whether it can be worked and taken. */
        boolean there() {
            return unread == null && move == null;
        }
    }

    final Map<String, Piece> lying = new TreeMap<>();
    /** Taken off, by a player whose save may not have it yet: by the place it lay at. */
    final Map<String, Piece> leaving = new TreeMap<>();
    /** Whether the file says otherwise. */
    boolean changed;

    boolean isEmpty() {
        return lying.isEmpty() && leaving.isEmpty();
    }

    /** What the file is to say; nothing is left out: a piece that cannot be written fails it all. */
    CompoundTag write(final HolderLookup.Provider registries) throws IOException {
        final CompoundTag out = new CompoundTag();
        out.putInt("format", FORMAT);
        out.put("lying", write(lying, registries));
        if (!leaving.isEmpty()) out.put("leaving", write(leaving, registries));
        return out;
    }

    private static ListTag write(final Map<String, Piece> pieces, final HolderLookup.Provider registries) throws IOException {
        final ListTag out = new ListTag();
        for (final Map.Entry<String, Piece> e : pieces.entrySet()) {
            final Piece p = e.getValue();
            final CompoundTag one = new CompoundTag();
            one.putString("place", e.getKey());
            one.put("piece", p.unread() != null ? p.unread() : write(p.stack(), registries));
            if (p.move() != null) {
                one.putUUID("by", p.move().by());
                one.putLong("move", p.move().count());
            }
            out.add(one);
        }
        return out;
    }

    private static Tag write(final ItemStack stack, final HolderLookup.Provider registries) throws IOException {
        try {
            return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
        } catch (final RuntimeException cannot) {                                          // a component may throw as well as refuse
            throw new IOException("a piece cannot be written: " + cannot.getMessage(), cannot);
        }
    }

    static FormWork read(final CompoundTag file, final HolderLookup.Provider registries) throws IOException {
        if (file.getInt("format") > FORMAT) throw new IOException("written by a newer version, format " + file.getInt("format"));
        final FormWork out = new FormWork();
        read(file.getList("lying", Tag.TAG_COMPOUND), out.lying, registries);
        read(file.getList("leaving", Tag.TAG_COMPOUND), out.leaving, registries);
        return out;
    }

    private static void read(final ListTag from, final Map<String, Piece> to, final HolderLookup.Provider registries) {
        for (final Tag each : from) {
            final CompoundTag one = (CompoundTag) each;
            final CompoundTag piece = one.getCompound("piece");
            ItemStack stack;
            try {
                // strictly: one read without a component that is away would be written without it
                stack = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), piece).result().orElse(ItemStack.EMPTY);
            } catch (final RuntimeException threw) {
                stack = ItemStack.EMPTY;
            }
            if (stack.isEmpty()) LOG.error("A piece on a form cannot be read, so it stays in the file as it is: {}", one);
            to.put(one.getString("place"), new Piece(stack, stack.isEmpty() ? piece : null, one.hasUUID("by") ? new Move(one.getUUID("by"), one.getLong("move")) : null));
        }
    }

    /**
     * As a world opens: each move that a crash may have cut in two is counted as made if the player's save has it, and otherwise as
     * not made. {@code moves}: how many a player's save has; empty where they have none, and then the form keeps the piece.
     */
    void settle(final Function<UUID, OptionalLong> moves) {
        for (final String place : List.copyOf(lying.keySet())) {
            final Piece p = lying.get(place);
            if (p.move() == null) continue;
            changed = true;
            final OptionalLong saved = moves.apply(p.move().by());
            if (saved.isEmpty() || saved.getAsLong() >= p.move().count()) lying.put(place, p.settled());
            else {
                lying.remove(place);
                LOG.info("A crash came as {} was laid on a form: its owner still has it", p.stack());
            }
        }
        for (final Map.Entry<String, Piece> e : new ArrayList<>(leaving.entrySet())) {
            changed = true;
            final OptionalLong saved = moves.apply(e.getValue().move().by());
            if (saved.isPresent() && saved.getAsLong() >= e.getValue().move().count()) continue;
            lying.put(e.getKey(), e.getValue().settled());
            LOG.info("A crash came as {} was taken off a form: it lies there still", e.getValue().stack());
        }
        leaving.clear();
    }
}
