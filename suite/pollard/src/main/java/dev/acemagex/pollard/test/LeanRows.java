package dev.acemagex.pollard.test;

import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.mojang.logging.LogUtils;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Rootward;
import dev.acemagex.pollard.tree.Rooted;
import dev.acemagex.pollard.tree.Trunk;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/** The rows about which tree a block is drawn with, on trees only Dynamic Trees can grow. What is drawn needs a client. Test only. */
final class LeanRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final double HALF = 0.5;
    private static final int AROUND = 12;
    private static final int HIGH = 24;
    /** How far a vine hangs down from its leaf. */
    private static final int LONG = 3;
    /** A grown oak has more wood and leaves than this. */
    private static final int A_TREE = 100;
    /** Set, and nothing told: a vine in the air would drop. */
    private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private LeanRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("rooted", LeanRows::rooted);
        rows.put("hangs", LeanRows::hangs);
        rows.put("bark", LeanRows::onBark);
        rows.put("remnant", LeanRows::remnant);
    }

    private static Optional<Rooted.Place> place(final Scene s, final BlockPos at, final Rootward.Known known) {
        return Rooted.of(s.level, at, s.level.getBlockState(at), known);
    }

    private static void goesAt(final Scene s, final String what, final BlockPos at, final double up) {
        final Optional<Rooted.Place> place = place(s, at, new Rootward.Known());
        s.check(place.equals(Optional.of(new Rooted.Place(s.base, up))), what + " goes with " + place + ", not with the tree at " + s.base.toShortString() + ", " + up + " up");
    }

    private static Iterable<BlockPos> about(final Scene s) {
        return BlockPos.betweenClosed(s.base.offset(-AROUND, 0, -AROUND), s.base.offset(AROUND, HIGH, AROUND));
    }

    /** All wood and every leaf of a grown oak finds its foot, one after the other as each by itself, and by way of stripped trunk too; wood without soil finds none. */
    private static void rooted(final Scene s) {
        s.grown("oak", Rows.GROWN);
        final Rootward.Known known = new Rootward.Known();
        int wood = 0;
        int leaves = 0;
        long took = 0;
        final List<String> astray = new ArrayList<>();
        for (final BlockPos p : about(s)) {
            final BlockState state = s.level.getBlockState(p);
            final boolean leaf = state.getBlock() instanceof DynamicLeavesBlock;
            if (!leaf && !Trunk.isWood(state.getBlock())) continue;
            final BlockPos at = p.immutable();
            final long began = System.nanoTime();
            final Optional<Rooted.Place> place = Rooted.of(s.level, at, state, known);
            took += System.nanoTime() - began;
            final double up = at.getY() - s.base.getY() + (leaf ? HALF : 0);
            final Optional<Rooted.Place> right = Optional.of(new Rooted.Place(s.base, up));
            if (!place.equals(right)) astray.add(state + " at " + at.subtract(s.base).toShortString() + " from the foot goes with " + place);
            final Optional<Rooted.Place> alone = place(s, at, new Rootward.Known());
            if (!alone.equals(right)) astray.add("alone, " + state + " at " + at.subtract(s.base).toShortString() + " goes with " + alone);
            if (leaf) leaves++;
            else wood++;
        }
        s.check(astray.isEmpty(), astray.size() + " answers of " + 2 * (wood + leaves) + " are wrong: " + astray.stream().limit(8).toList());
        s.check(wood + leaves > A_TREE && leaves > 0, "the oak has " + wood + " wood and " + leaves + " leaves");
        LOG.info("[pollard-test] rooted: {} wood and {} leaves in {} us", wood, leaves, took / 1000);
        // stripped with an axe, trunk as thick as what stands on it is a pixel thinner than that, and still the way down
        int up = 0;
        while (thick(s, up) > thick(s, up + 1)) up++;
        final int was = thick(s, up);
        final BlockPos bare = s.base.above(up);
        if (s.level.getBlockState(bare).getBlock() instanceof final BranchBlock trunk) trunk.stripBranch(s.level.getBlockState(bare), s.level, bare, was);
        s.check(was > 1 && thick(s, up) == was - 1 && thick(s, up + 1) == was, "the trunk " + up + " up was " + was + " thick and is " + s.level.getBlockState(bare) + " now");
        goesAt(s, "the trunk on stripped wood", bare.above(), up + 1);
        // the same oak without a foot
        s.level.setBlock(s.base.below(), Blocks.STONE.defaultBlockState(), SILENT);
        s.check(place(s, s.base.above(2), new Rootward.Known()).isEmpty(), "wood without soil goes with a tree");
        s.ok();
    }

    /** Half the thickness of the trunk this high, in pixels; 0 where there is none. */
    private static int thick(final Scene s, final int up) {
        final BlockState state = s.level.getBlockState(s.base.above(up));
        return state.getBlock() instanceof final BranchBlock wood ? wood.getRadius(state) : 0;
    }

    /** What hangs on a tree goes with what it hangs on: a vine all the way down with the leaf it hangs from, the rest at its own height. */
    private static void hangs(final Scene s) {
        s.grown("oak", Rows.GROWN);
        final Predicate<BlockPos> air = p -> s.level.getBlockState(p).isAir();
        final BlockPos top = leaf(s, p -> air.test(p.above()));
        s.level.setBlock(top.above(), Blocks.SNOW.defaultBlockState(), SILENT);
        goesAt(s, "snow", top.above(), top.getY() - s.base.getY() + HALF);

        // a leaf at the crown's edge with nothing below: only the first of the vines clings to it
        final BlockPos edge = leaf(s, p -> IntStream.rangeClosed(0, LONG).allMatch(down -> air.test(p.east().below(down))) && IntStream.rangeClosed(1, LONG).allMatch(down -> air.test(p.below(down))));
        for (int down = 0; down <= LONG; down++) {
            s.level.setBlock(edge.east().below(down), Blocks.VINE.defaultBlockState().setValue(VineBlock.WEST, true), SILENT);
        }
        for (int down = 0; down <= LONG; down++) goesAt(s, "a vine " + down + " down", edge.east().below(down), edge.getY() - s.base.getY() + HALF);

        final BlockPos cocoa = s.base.above().east();
        s.check(air.test(cocoa) && air.test(cocoa.west(2)), "there is no room at the trunk");
        s.level.setBlock(cocoa, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.WEST), SILENT);
        goesAt(s, "cocoa", cocoa, 1 + HALF);
        s.level.setBlock(cocoa.west(2), Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.WEST), SILENT);
        goesAt(s, "a bee nest", cocoa.west(2), 1 + HALF);

        // none of these is on the tree
        final BlockPos far = s.base.offset(AROUND, 0, AROUND);
        s.level.setBlock(far, Blocks.SNOW.defaultBlockState(), SILENT);
        s.level.setBlock(far.above(3), Blocks.VINE.defaultBlockState().setValue(VineBlock.WEST, true), SILENT);
        for (final BlockPos p : List.of(far, far.above(3))) s.check(place(s, p, new Rootward.Known()).isEmpty(), s.level.getBlockState(p) + " far off goes with the tree");
        s.ok();
    }

    /** On a trunk thicker than a block a vine clings to bark that is no wood: it goes with the trunk within. */
    private static void onBark(final Scene s) {
        s.trunk("dark_oak", 12, 6);
        final BlockPos vine = s.base.offset(2, 3, 1);
        s.check(!Trunk.isWood(s.level.getBlockState(vine.west()).getBlock()) && !s.level.getBlockState(vine.west()).isAir(), "there is no bark beside the trunk");
        s.level.setBlock(vine, Blocks.VINE.defaultBlockState().setValue(VineBlock.WEST, true), SILENT);
        goesAt(s, "a vine on bark", vine, 3 + HALF);
        s.ok();
    }

    private static BlockPos leaf(final Scene s, final Predicate<BlockPos> fits) {
        for (final BlockPos p : about(s)) {
            if (s.level.getBlockState(p).getBlock() instanceof DynamicLeavesBlock && fits.test(p)) return p.immutable();
        }
        s.fail("the oak has no leaf like that");
        return s.base;
    }

    /** What falls knows the tree it was cut from: a limb, the top of a trunk, and the whole of it. */
    private static void remnant(final Scene s) {
        Rows.wholeOak(s);
        cut(s, s.base.offset(2, 4, 0), () -> cut(s, s.base.above(6), () -> cut(s, s.base, s::ok)));
    }

    private static void cut(final Scene s, final BlockPos at, final Runnable then) {
        s.feller(GameType.SURVIVAL, Direction.NORTH).gameMode.destroyBlock(at);
        s.until(20, () -> !s.falling().isEmpty(), "what was cut to fall", () -> {
            final FallingTreeEntity falls = s.falling().get(0);
            final Optional<Bark> foot = Rooted.cut(s.level, falls.getDestroyData());
            s.check(foot.equals(Optional.of(new Bark(s.base, 8))), "cut " + at.subtract(s.base).toShortString() + " from the foot it falls as a part of " + foot);
            falls.discard();
            then.run();
        });
    }
}
