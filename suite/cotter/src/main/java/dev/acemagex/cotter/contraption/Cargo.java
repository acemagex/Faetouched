package dev.acemagex.cotter.contraption;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** What is kept for the blocks of one contraption, by their place in it. What each tag says is its keeper's affair. */
public final class Cargo {

    /** The saved form's format: read and written. */
    static final int FORMAT = 1;
    /** A place is three numbers, and the fourth says which tag is its own. */
    private static final int EACH = 4;

    private final Map<BlockPos, CompoundTag> at = new LinkedHashMap<>();

    void put(final BlockPos local, final CompoundTag kept) {
        at.put(local.immutable(), kept);
    }

    @Nullable
    CompoundTag get(final BlockPos local) {
        return at.get(local);
    }

    int size() {
        return at.size();
    }

    /** {@code {format: 1, kept: [{...}, ...], at: [I; x, y, z, which, ...]}}: blocks with the same values share one tag. */
    CompoundTag write() {
        final Map<CompoundTag, Integer> numbers = new HashMap<>();
        final ListTag kept = new ListTag();
        final int[] places = new int[at.size() * EACH];
        int i = 0;
        for (final Map.Entry<BlockPos, CompoundTag> e : at.entrySet()) {
            final Integer known = numbers.get(e.getValue());
            final int which = known == null ? kept.size() : known;
            if (known == null) {
                numbers.put(e.getValue(), which);
                kept.add(e.getValue().copy());
            }
            places[i++] = e.getKey().getX();
            places[i++] = e.getKey().getY();
            places[i++] = e.getKey().getZ();
            places[i++] = which;
        }
        final CompoundTag out = new CompoundTag();
        out.putInt("format", FORMAT);
        out.put("kept", kept);
        out.putIntArray("at", places);
        return out;
    }

    /** What {@link #write} wrote, or null if it can't be read: of a newer format, or damaged. */
    @Nullable
    static Cargo read(final CompoundTag from) {
        final ListTag kept = from.getList("kept", Tag.TAG_COMPOUND);
        final int[] places = from.getIntArray("at");
        if (from.getInt("format") != FORMAT || places.length % EACH != 0) return null;
        final Cargo out = new Cargo();
        for (int i = 0; i < places.length; i += EACH) {
            final int which = places[i + 3];
            if (which < 0 || which >= kept.size()) return null;
            out.put(new BlockPos(places[i], places[i + 1], places[i + 2]), kept.getCompound(which));
        }
        return out;
    }
}
