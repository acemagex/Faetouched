package dev.acemagex.pollard.rules;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * A tree taken apart into its stem and its limbs, and which limbs break when it falls (the author's rule, 2026-12-10):
 * every one on the side it falls on, none on the side away from it, and one at the sides only if a tip of it ends inside a
 * solid block. All places count from the tree's lowest trunk block.
 */
public final class Limbs {

    /** One block of a tree's wood: its place, its radius in pixels, and the faces it grows on from (bit = {@code Direction.get3DDataValue()}). */
    public record Wood(BlockPos at, int radius, int joins) {
        boolean joined(final Direction face) {
            return (joins >> face.get3DDataValue() & 1) != 0;
        }
    }

    /** Where a limb is on the lying tree. */
    public enum Side { UNDER, ABOVE, BESIDE }

    /** One limb: its blocks (places in the list given), its tips, and how far its wood hangs out from the stem. */
    public record Limb(List<Integer> blocks, List<BlockPos> tips, double east, double south) {

        /** Which side it is on once the tree has fallen this way: within 45 degrees of the fall is under it. */
        public Side side(final Direction toward) {
            final double out = Math.hypot(east, south);
            if (out < 1e-6) return Side.BESIDE;
            final double along = (east * toward.getStepX() + south * toward.getStepZ()) / out;
            if (along >= DIAGONAL) return Side.UNDER;
            return along <= -DIAGONAL ? Side.ABOVE : Side.BESIDE;
        }
    }

    /** The cosine of 45 degrees, a hair less so that a limb on the diagonal itself counts as within it. */
    private static final double DIAGONAL = Math.sqrt(0.5) - 1e-9;

    private final List<Wood> wood;
    private final Map<BlockPos, Integer> places = new HashMap<>();
    private final List<Integer> stem = new ArrayList<>();
    private final List<Limb> limbs = new ArrayList<>();

    /** The limbs of a log's own blocks, each place the same in both lists. */
    public static Limbs of(final List<Timber.Block> blocks) {
        return new Limbs(blocks.stream().map(b -> {
            int faces = 0;
            for (final Direction d : Direction.values()) if (b.joined(d) > 0) faces |= 1 << d.get3DDataValue();
            return new Wood(b.at(), b.radius(), faces);
        }).toList());
    }

    public Limbs(final List<Wood> wood) {
        this.wood = List.copyOf(wood);
        for (int i = 0; i < wood.size(); i++) places.put(wood.get(i).at(), i);
        final BitSet taken = new BitSet(wood.size());
        followStem(taken);
        for (final int at : stem) {
            for (final Direction d : Direction.values()) {
                final int next = beyond(at, d);
                if (next >= 0 && !taken.get(next)) limbs.add(limb(at, next, taken));
            }
        }
    }

    public List<Limb> limbs() {
        return List.copyOf(limbs);
    }

    /** The stem's blocks from the lowest up, as places in the list given. */
    public List<Integer> stem() {
        return List.copyOf(stem);
    }

    /**
     * The blocks that break when the tree falls this way, as places in the list given.
     *
     * @param solid whether there is a solid block at a place, counted from the lowest trunk block
     */
    public BitSet broken(final Direction toward, final Predicate<BlockPos> solid) {
        final BitSet out = new BitSet(wood.size());
        for (final Limb limb : limbs) {
            final Side side = limb.side(toward);
            final boolean breaks = side == Side.UNDER
                    || side == Side.BESIDE && limb.tips().stream().anyMatch(tip -> solid.test(lying(tip, toward)));
            if (breaks) limb.blocks().forEach(out::set);
        }
        return out;
    }

    /** Where a block of the standing tree is once the tree lies this way: its height is its way along the ground, its reach away from the fall its height. */
    public static BlockPos lying(final BlockPos at, final Direction toward) {
        final int along = at.getX() * toward.getStepX() + at.getZ() * toward.getStepZ();
        return new BlockPos(at.getX() - along * toward.getStepX() + at.getY() * toward.getStepX(), -along,
                at.getZ() - along * toward.getStepZ() + at.getY() * toward.getStepZ());
    }

    /**
     * From the lowest block straight up. It goes on sideways only where the trunk itself bends: into wood as thick as the
     * block below it, a pixel less at most, and thicker than all else there together. At a fork it ends, and so it does at its
     * last block that stands on another: what only sticks out from its top is a limb.
     */
    private void followStem(final BitSet taken) {
        Integer at = places.get(BlockPos.ZERO);
        int top = 0;
        while (at != null) {
            stem.add(at);
            taken.set(at);
            int thickest = -1;
            int all = 0;
            for (final Direction d : Direction.values()) {
                final int next = beyond(at, d);
                if (d == Direction.DOWN || next < 0 || taken.get(next)) continue;
                all += area(next);
                if (d != Direction.UP && (thickest < 0 || area(next) > area(thickest))) thickest = next;
            }
            final int up = beyond(at, Direction.UP);
            if (thickest >= 0 && wood.get(thickest).radius() >= wood.get(at).radius() - 1 && area(thickest) * 2 > all) at = thickest;
            else if (up >= 0 && !taken.get(up)) {
                at = up;
                top = stem.size();
            } else at = null;
        }
        while (stem.size() > top + 1) taken.clear(stem.remove(stem.size() - 1));
    }

    private int area(final int at) {
        return wood.get(at).radius() * wood.get(at).radius();
    }

    private Limb limb(final int joint, final int first, final BitSet taken) {
        final BlockPos from = wood.get(joint).at();
        final List<Integer> blocks = new ArrayList<>();
        final List<BlockPos> tips = new ArrayList<>();
        final Deque<Integer> open = new ArrayDeque<>();
        double east = 0;
        double south = 0;
        double weight = 0;
        open.add(first);
        taken.set(first);
        while (!open.isEmpty()) {
            final int at = open.remove();
            final Wood w = wood.get(at);
            final double heavy = w.radius() * w.radius();
            blocks.add(at);
            east += heavy * (w.at().getX() - from.getX());
            south += heavy * (w.at().getZ() - from.getZ());
            weight += heavy;
            boolean tip = true;
            for (final Direction d : Direction.values()) {
                final int next = beyond(at, d);
                if (next < 0 || taken.get(next)) continue;
                tip = false;
                taken.set(next);
                open.add(next);
            }
            if (tip) tips.add(w.at());
        }
        return new Limb(List.copyOf(blocks), List.copyOf(tips), weight == 0 ? 0 : east / weight, weight == 0 ? 0 : south / weight);
    }

    /** The block that grows on from this one at that face, or -1. */
    private int beyond(final int at, final Direction face) {
        final Integer next = places.get(wood.get(at).at().relative(face));
        if (next == null) return -1;
        return wood.get(at).joined(face) || wood.get(next).joined(face.getOpposite()) ? next : -1;
    }
}
