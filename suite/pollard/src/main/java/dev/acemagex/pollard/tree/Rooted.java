package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.api.network.BranchDestructionData;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.block.fruit.FruitBlock;
import com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.dtteam.dynamictrees.block.pod.PodBlock;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.tree.family.Family;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Rootward;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which tree a block is part of or hangs on, for the tree to be drawn as it leans in one piece. Reads the world and never
 * loads a chunk; any thread that may read this level.
 */
public final class Rooted {

    /**
     * Where on a tree a block belongs.
     *
     * @param foot the tree's lowest trunk block
     * @param up   how high above the foot the place is that the block goes with: for wood its own lower end, for leaves their middle, for what hangs on a tree the place it hangs from
     */
    public record Place(BlockPos foot, double up) { }

    private static final double MIDDLE = 0.5;
    /** How far a vine is followed up to what it hangs from. */
    private static final int VINE = 24;
    private static final Direction[] WAYS = Direction.values();

    private Rooted() {
    }

    /** Whether a block like this may be part of a tree or hang on one. Asked of every block that is drawn. */
    public static boolean may(final Block block) {
        return block instanceof DynamicLeavesBlock || Trunk.isWood(block) || block instanceof VineBlock || block instanceof SnowLayerBlock
                || block instanceof FruitBlock || block instanceof PodBlock || block instanceof CocoaBlock || block == Blocks.BEE_NEST;
    }

    /** Whether it is the bark of a trunk thicker than a block, which Dynamic Trees keeps in the blocks round its middle. */
    public static boolean isShell(final Block block) {
        return block instanceof TrunkShellBlock;
    }

    /** The wood in the middle of a thick trunk, for a block of its bark. */
    public static BlockPos middle(final Level level, final BlockPos bark) {
        return TreeHelper.dereferenceTrunkShell(level, bark);
    }

    /**
     * Where this block belongs, if on a tree at all. A cactus or a giant mushroom of Dynamic Trees Plus is no tree, as for {@link Trunk}.
     *
     * @param known what was found so far in this level, to which it adds
     */
    public static Optional<Place> of(final Level level, final BlockPos at, final BlockState state, final Rootward.Known known) {
        final Block block = state.getBlock();
        final Grid grid = new Grid(level);
        if (block instanceof BranchBlock || block instanceof DynamicLeavesBlock) return part(grid, at, state, known);
        if (block instanceof VineBlock) return vine(grid, at, state, known);
        if (block instanceof SnowLayerBlock) return beside(grid, at, Direction.DOWN, known).map(under -> new Place(under.foot, under.up - 1));
        if (block instanceof FruitBlock) return beside(grid, at, Direction.UP, known).map(over -> new Place(over.foot, over.up + 1));
        if (block instanceof PodBlock || block instanceof CocoaBlock) return beside(grid, at, state.getValue(HorizontalDirectionalBlock.FACING), known);
        if (block == Blocks.BEE_NEST) {
            for (final Direction way : WAYS) {
                final Optional<Place> on = beside(grid, at, way, known);
                if (on.isPresent()) return on;
            }
        }
        return Optional.empty();
    }

    /** The foot of the tree a falling one was cut from, as thick as it stood: of what is left of it, or of what falls if that is all. None for a cactus and the like. */
    public static Optional<Bark> cut(final Level level, final BranchDestructionData falling) {
        final BlockState lowest = falling.getNumBranches() == 0 ? null : falling.getBranchBlockState(0);
        if (lowest == null || !(lowest.getBlock() instanceof final BranchBlock wood) || !Trunk.isWood(wood) || !Trunk.isTimber(wood)) return Optional.empty();
        final Grid grid = new Grid(level);
        final BlockPos left = falling.cutPos.relative(falling.cutDir);
        if (grid.wood(left) > 0) return Rootward.fromWood(grid, left, new Rootward.Known()).flatMap(foot -> Trunk.seen(level, foot));
        // cut right above the soil, which is earth again by now
        return falling.cutDir == Direction.DOWN ? Optional.of(new Bark(falling.cutPos, falling.getBranchRadius(0))) : Optional.empty();
    }

    /** A tree's own wood or leaves. */
    private static Optional<Place> part(final Grid grid, final BlockPos at, final BlockState state, final Rootward.Known known) {
        if (state.getBlock() instanceof DynamicLeavesBlock) return Rootward.fromLeaves(grid, at, known).map(foot -> new Place(foot, at.getY() - foot.getY() + MIDDLE));
        if (!(state.getBlock() instanceof final BranchBlock wood) || !Trunk.isWood(wood) || !Trunk.isTimber(wood)) return Optional.empty();
        return Rootward.fromWood(grid, at, known).map(foot -> new Place(foot, at.getY() - foot.getY()));
    }

    /** What stands beside this block, if it is of a tree, as the place this block goes with: at its own height. The bark of a thick trunk is its trunk. */
    private static Optional<Place> beside(final Grid grid, final BlockPos at, final Direction way, final Rootward.Known known) {
        final BlockPos next = grid.core(at.relative(way));
        return part(grid, next, grid.state(next), known).map(on -> new Place(on.foot, at.getY() - on.foot.getY() + MIDDLE));
    }

    /** A vine clings to what is beside it, or hangs from the one above it, all of it straight down from there. */
    private static Optional<Place> vine(final Grid grid, final BlockPos at, final BlockState state, final Rootward.Known known) {
        BlockPos up = at;
        BlockState here = state;
        for (int i = 0; i < VINE && here.getBlock() instanceof VineBlock; i++) {
            for (final Direction way : WAYS) {
                if (way == Direction.DOWN || !here.getValue(VineBlock.getPropertyForFace(way))) continue;
                final Optional<Place> on = beside(grid, up, way, known);
                if (on.isPresent()) return on;
            }
            up = up.above();
            here = grid.state(up);
        }
        return Optional.empty();
    }

    /** What the search for a tree's foot asks, read from a level. */
    private record Grid(Level level) implements Rootward.Grid {

        private BlockState state(final BlockPos at) {
            return level.isLoaded(at) ? level.getBlockState(at) : Blocks.AIR.defaultBlockState();
        }

        /** The wood in the middle of a thick trunk for a block of its bark; any other place itself. */
        private BlockPos core(final BlockPos at) {
            return isShell(state(at).getBlock()) ? middle(level, at) : at;
        }

        @Override
        public int leaves(final BlockPos at) {
            final BlockState state = state(at);
            return state.getBlock() instanceof DynamicLeavesBlock ? state.getValue(DynamicLeavesBlock.DISTANCE) : 0;
        }

        @Override
        public int wood(final BlockPos at) {
            final BlockState state = state(at);
            return state.getBlock() instanceof final BranchBlock wood && Trunk.isWood(wood) && Trunk.isTimber(wood) ? wood.getRadius(state) : 0;
        }

        @Override
        public boolean stripped(final BlockPos at) {
            return state(at).getBlock() instanceof final BranchBlock wood && wood.isStrippedBranch();
        }

        @Override
        public boolean alike(final BlockPos one, final BlockPos other) {
            final Family family = family(state(one).getBlock());
            return family != null && family == family(state(other).getBlock());
        }

        private static Family family(final Block block) {
            if (block instanceof final BranchBlock wood) return wood.getFamily();
            return block instanceof final DynamicLeavesBlock leaves ? leaves.getLeavesProperties().getFamily() : null;
        }

        @Override
        public boolean foot(final BlockPos at) {
            return Trunk.isFoot(level, at);
        }
    }
}
