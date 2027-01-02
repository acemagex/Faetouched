package dev.acemagex.dwindle.hands;

import dev.acemagex.dwindle.cells.Keeper;
import dev.acemagex.dwindle.cells.Own;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/** What goes with a tiny hand carving a real block (docs/tiny-carving.md). What a pixel gives is {@link dev.acemagex.dwindle.cells.Yield}'s to say. */
final class Carving {

    private Carving() {
    }

    /** The state that is kept of a block: of leaves as of those that somebody set down, or what was mended far from its tree would wither. */
    static BlockState kept(final BlockState real) {
        return real.hasProperty(BlockStateProperties.PERSISTENT) ? real.setValue(BlockStateProperties.PERSISTENT, true) : real;
    }

    /**
     * What the real block has of its own, such as its grade, goes over to its pixels. Null when that is more than they can carry: then the
     * block keeps it.
     */
    @Nullable
    static Piece lifts(final ServerLevel level, final BlockPos pos, final BlockState kept) {
        final ItemStack one = new ItemStack(kept.getBlock());
        Keeper.now().lifts(level, pos, one);
        final Optional<Own> own = Own.of(one, level.registryAccess());
        if (own.isEmpty()) Keeper.now().lays(level, pos, one);
        return own.map(o -> new Piece(kept, o)).orElse(null);
    }

    /** A tool wears as much by a whole block of pixels as by one real block: now and then, by chance. */
    static void wears(final ServerPlayer player, final BlockPos pos, final BlockState s) {
        final ItemStack with = player.getMainHandItem();
        final Tool tool = with.get(DataComponents.TOOL);
        if (tool == null || player.hasInfiniteMaterials() || s.getDestroySpeed(player.serverLevel(), pos) == 0 || player.getRandom().nextInt(TinyCells.SIZE) != 0) return;
        with.hurtAndBreak(tool.damagePerBlock(), player, EquipmentSlot.MAINHAND);
    }

    /**
     * Somebody forbade it: the real block stands there again, and nobody beside it heard of anything.
     *
     * @param had what it had of its own
     */
    static void back(final ServerLevel level, final BlockPos pos, final BlockState real, final Piece had) {
        if (!level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get())) return;
        final boolean was = level.restoringBlockSnapshots;
        final boolean due = level.getBlockTicks().hasScheduledTick(pos, real.getBlock());
        level.restoringBlockSnapshots = true;
        try {
            level.setBlock(pos, real, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } finally {
            level.restoringBlockSnapshots = was;
        }
        if (!had.own().plain()) had.kind().real(level.registryAccess()).ifPresent(one -> Keeper.now().lays(level, pos, one));
        // sand that hangs in the air asks for a tick as it is set there, and would fall
        if (!due) level.getBlockTicks().clearArea(new BoundingBox(pos));
    }
}
