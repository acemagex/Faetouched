package dev.acemagex.pollard.tree;

import com.dtteam.dynamictrees.block.branch.BasicRootsBlock;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.TreeHelper;
import com.dtteam.dynamictrees.tree.species.Species;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.rules.TreeRules;
import dev.acemagex.stint.api.RecordView;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Dynamic Trees tree as it stands, known by its lowest trunk block. Reads the world and never loads a chunk. Server
 * thread, but for what takes any level.
 */
public record Trunk(ServerLevel level, BlockPos base, BlockState state, BranchBlock wood) {

    /** How far above the lowest block a touch on the trunk still means the whole tree. */
    public static final int REACH = 4;

    /** The tree whose lowest trunk block is here: a branch, with its soil right below it, of a family whose log is one of {@code #minecraft:logs} (a cactus or a giant mushroom of Dynamic Trees Plus is no tree). */
    public static Optional<Trunk> at(final ServerLevel level, final BlockPos base) {
        if (!isFoot(level, base)) return Optional.empty();
        final BlockState state = level.getBlockState(base);
        return Optional.of(new Trunk(level, base.immutable(), state, wood(state)));
    }

    static boolean isFoot(final Level level, final BlockPos base) {
        if (!level.isLoaded(base)) return false;
        final BranchBlock wood = wood(level.getBlockState(base));
        final BlockPos under = base.below();
        return wood != null && isTimber(wood) && level.getBlockState(under).getBlock() instanceof SoilBlock soil && soil.getTrunkDirection(level, under) == Direction.UP;
    }

    /** The tree a stint is about. */
    public static Optional<Trunk> of(final ServerLevel level, final RecordView stint) {
        return at(level, stint.target().members().get(0));
    }

    /** Why a step about a tree cannot begin where none stands. */
    public static Optional<Component> missing(final ServerLevel level, final RecordView stint) {
        return stint.target().members().isEmpty() || of(level, stint).isEmpty() ? Optional.of(Component.translatable("pollard.fell.no_tree")) : Optional.empty();
    }

    /** The tree whose trunk was touched: straight down from the touched block, or from the middle of the thick trunk it is the bark of. */
    public static Optional<Trunk> touched(final ServerLevel level, final BlockPos touched) {
        return foot(level, touched).flatMap(base -> at(level, base));
    }

    /** The lowest trunk block of the tree whose trunk was touched, on either side of the game. */
    public static Optional<BlockPos> foot(final Level level, final BlockPos touched) {
        return foot(level, touched, REACH);
    }

    /** The same, no more than so many blocks further down. */
    static Optional<BlockPos> foot(final Level level, final BlockPos touched, final int reach) {
        if (!level.isLoaded(touched)) return Optional.empty();
        BlockPos at = TreeHelper.dereferenceTrunkShell(level, touched);
        for (int up = 0; up <= reach; up++) {
            if (!level.isLoaded(at) || wood(level.getBlockState(at)) == null) return Optional.empty();
            if (isFoot(level, at)) return Optional.of(at.immutable());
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

    /** Whether it is of a family whose log is one of {@code #minecraft:logs}. */
    static boolean isTimber(final BranchBlock wood) {
        return wood.getFamily().getPrimitiveLog().filter(log -> log.defaultBlockState().is(BlockTags.LOGS)).isPresent();
    }

    /** Whether this is a tree's wood above the ground, not its roots. */
    public static boolean isWood(final Block block) {
        return block instanceof BranchBlock && !(block instanceof BasicRootsBlock);
    }

    /** The trunk's radius at its foot, in pixels. */
    public int radius() {
        return wood.getRadius(state);
    }

    /** The blocks of trunk that stand straight above each other. */
    public int height() {
        return height(level, base);
    }

    /** The bark at a trunk's foot as a client sees it; none where no trunk stands. */
    public static Optional<Bark> seen(final Level level, final BlockPos base) {
        final BlockState state = level.getBlockState(base);
        return Optional.ofNullable(wood(state)).map(wood -> new Bark(base, wood.getRadius(state)));
    }

    public static int height(final Level level, final BlockPos base) {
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

    public Bark bark() {
        return new Bark(base, radius());
    }

    public Lean lean() {
        return Lean.at(base);
    }
}
