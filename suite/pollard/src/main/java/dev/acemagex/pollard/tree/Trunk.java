package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.block.branch.BasicRootsBlock;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.tree.species.Species;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.rules.TreeRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Dynamic Trees tree as it stands, known by its lowest trunk block. Reads the world and never loads a chunk. Server
 * thread.
 */
public record Trunk(ServerLevel level, BlockPos base, BlockState state, BranchBlock wood) {

    /** How far above the lowest block a touch on the trunk still means the whole tree. */
    public static final int REACH = 4;

    /** The tree whose lowest trunk block is here: a branch, with its soil right below it, of a family whose log is one of {@code #minecraft:logs} (a cactus or a giant mushroom of Dynamic Trees Plus is no tree). */
    public static Optional<Trunk> at(final ServerLevel level, final BlockPos base) {
        if (!level.isLoaded(base)) return Optional.empty();
        final BlockState state = level.getBlockState(base);
        final BranchBlock wood = wood(state);
        final BlockPos under = base.below();
        if (wood == null || !isTimber(wood) || !(level.getBlockState(under).getBlock() instanceof SoilBlock soil) || soil.getTrunkDirection(level, under) != Direction.UP) return Optional.empty();
        return Optional.of(new Trunk(level, base.immutable(), state, wood));
    }

    /** The tree whose trunk was touched: straight down from the touched block, or from the middle of the thick trunk it is the bark of. */
    public static Optional<Trunk> touched(final ServerLevel level, final BlockPos touched) {
        if (!level.isLoaded(touched)) return Optional.empty();
        BlockPos at = TreeHelper.dereferenceTrunkShell(level, touched);
        for (int up = 0; up <= REACH; up++) {
            if (!level.isLoaded(at) || wood(level.getBlockState(at)) == null) return Optional.empty();
            final Optional<Trunk> here = at(level, at);
            if (here.isPresent()) return here;
            at = at.below();
        }
        return Optional.empty();
    }

    /** The tree any part of which is here, however high: walks the whole tree, so for a command, not for every click. */
    public static Optional<Trunk> anywhere(final ServerLevel level, final BlockPos part) {
        if (!level.isLoaded(part)) return Optional.empty();
        final BlockPos root = TreeHelper.findRootNode(level, part);
        return root == BlockPos.ZERO ? Optional.empty() : at(level, root.above());
    }

    /** The branch block of this state; null for anything else, a tree's roots among it. */
    private static BranchBlock wood(final BlockState state) {
        return isWood(state.getBlock()) ? (BranchBlock) state.getBlock() : null;
    }

    private static boolean isTimber(final BranchBlock wood) {
        return wood.getFamily().getPrimitiveLog().filter(log -> log.defaultBlockState().is(BlockTags.LOGS)).isPresent();
    }

    static boolean isWood(final Block block) {
        return block instanceof BranchBlock && !(block instanceof BasicRootsBlock);
    }

    /** The trunk's radius at its foot, in pixels. */
    public int radius() {
        return wood.getRadius(state);
    }

    /** The blocks of trunk that stand straight above each other. */
    public int height() {
        int high = 1;
        while (high < TreeRules.TALLEST && wood(level.getBlockState(base.above(high))) != null) high++;
        return high;
    }

    public Species species() {
        final BlockPos under = base.below();
        final BlockState soil = level.getBlockState(under);
        return soil.getBlock() instanceof SoilBlock s ? s.getSpecies(soil, level, under) : Species.NULL_SPECIES;
    }

    public ResourceLocation family() {
        return wood.getFamily().getRegistryName();
    }

    public Lean lean() {
        return Lean.at(base);
    }
}
