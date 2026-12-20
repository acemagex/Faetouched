package dev.acemagex.stint.record;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A held zone's expected blocks: every position of the watched box, as a palette and a packed bit array, so the watch
 * can be started again after a restart and compared with the world (the contract, "What is fixed now"). Stored only,
 * never sent. Positions run x fastest, then z, then y, from the box's minimum corner.
 */
public final class Expected {

    private final BoundingBox box;
    private final List<BlockState> palette;
    private final Map<BlockState, Integer> index = new HashMap<>();
    private int[] cells;

    private Expected(final BoundingBox box, final List<BlockState> palette, final int[] cells) {
        this.box = Objects.requireNonNull(box, "box");
        this.palette = new ArrayList<>(palette);
        for (int i = 0; i < this.palette.size(); i++) index.putIfAbsent(this.palette.get(i), i);
        this.cells = cells;
        if (cells.length != volume(box)) throw new IllegalArgumentException("expected blocks for " + volume(box) + " positions, not " + cells.length);
    }

    /** Every position of the box as it is now, read by {@code at}. */
    public static Expected capture(final BoundingBox box, final java.util.function.Function<BlockPos, BlockState> at) {
        final int n = volume(box);
        final Expected e = new Expected(box, List.of(), new int[n]);
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) e.cells[i] = e.paletteIndex(at.apply(e.pos(i, p)));
        return e;
    }

    public static int volume(final BoundingBox b) {
        return b.getXSpan() * b.getYSpan() * b.getZSpan();
    }

    public BoundingBox box() {
        return box;
    }

    public int size() {
        return cells.length;
    }

    public BlockPos.MutableBlockPos pos(final int i, final BlockPos.MutableBlockPos out) {
        final int xs = box.getXSpan();
        final int zs = box.getZSpan();
        return out.set(box.minX() + i % xs, box.minY() + i / (xs * zs), box.minZ() + (i / xs) % zs);
    }

    public BlockState at(final int i) {
        return palette.get(cells[i]);
    }

    /** The expected block at a position of the box; null outside it. */
    public BlockState at(final BlockPos pos) {
        final int i = indexOf(pos);
        return i < 0 ? null : at(i);
    }

    public void set(final BlockPos pos, final BlockState state) {
        final int i = indexOf(pos);
        if (i >= 0) cells[i] = paletteIndex(state);
    }

    private int indexOf(final BlockPos pos) {
        if (!box.isInside(pos)) return -1;
        final int xs = box.getXSpan();
        final int zs = box.getZSpan();
        return (pos.getX() - box.minX()) + xs * ((pos.getZ() - box.minZ()) + zs * (pos.getY() - box.minY()));
    }

    private int paletteIndex(final BlockState state) {
        return index.computeIfAbsent(Objects.requireNonNull(state, "state"), s -> {
            palette.add(s);
            return palette.size() - 1;
        });
    }

    public CompoundTag save() {
        final CompoundTag t = new CompoundTag();
        t.putIntArray("box", new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        final ListTag p = new ListTag();
        for (final BlockState s : palette) p.add(NbtUtils.writeBlockState(s));
        t.put("palette", p);
        final int bits = Math.max(1, Mth.ceillog2(Math.max(1, palette.size())));
        final SimpleBitStorage storage = new SimpleBitStorage(bits, cells.length);
        for (int i = 0; i < cells.length; i++) storage.set(i, cells[i]);
        t.putInt("bits", bits);
        t.putLongArray("data", storage.getRaw());
        return t;
    }

    public static Expected load(final CompoundTag t) {
        final int[] b = t.getIntArray("box");
        if (b.length != 6) throw new IllegalArgumentException("an expected box is six numbers");
        final BoundingBox box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
        final List<BlockState> palette = new ArrayList<>();
        for (final Tag e : t.getList("palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) e));
        if (palette.isEmpty()) throw new IllegalArgumentException("an expected box has an empty palette");
        final int n = volume(box);
        final SimpleBitStorage storage = new SimpleBitStorage(t.getInt("bits"), n, t.getLongArray("data"));
        final int[] cells = new int[n];
        for (int i = 0; i < n; i++) {
            cells[i] = storage.get(i);
            if (cells[i] >= palette.size()) throw new IllegalArgumentException("an expected block outside its palette");
        }
        return new Expected(box, palette, cells);
    }
}
