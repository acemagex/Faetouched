package dev.acemagex.effluvia.compat.jade;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.Sight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import snownee.jade.api.Accessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * The first gas between the player's eye and what they look at, as a line on that. A cloud has no shape to look at, and
 * Jade asks no plugin while there is nothing else in reach, so gas before open air shows nothing.
 */
final class GasInFront<A extends Accessor<?>> implements IComponentProvider<A> {

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("effluvia", "gas_in_front");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final A accessor, final IPluginConfig config) {
        final HitResult hit = accessor.getHitResult();
        if (hit == null) {
            return;
        }
        final Level level = accessor.getLevel();
        final Vec3 eye = accessor.getPlayer().getEyePosition();
        final Vec3 way = hit.getLocation().subtract(eye);
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        final Sight sight = Sight.along((x, y, z) -> cell(level.getBlockState(at.set(x, y, z))), new double[] {eye.x, eye.y, eye.z},
                new double[] {way.x, way.y, way.z}, way.length());
        if (sight != null) {
            tooltip.add(Component.translatable("effluvia.jade.in_front", level.getBlockState(at.set(sight.x(), sight.y(), sight.z())).getBlock().getName(),
                    CellAccess.layersOf(sight.cell()), CellAccess.MAX_LAYERS));
        }
    }

    /** The line is known to end where the look does, so all that is not gas is passed. A client does not number its gases: each is 0. */
    private static int cell(final BlockState state) {
        return state.getBlock() instanceof CloudBlock ? CellAccess.gas(0, state.getValue(CloudBlock.LAYERS)) : CellAccess.AIR;
    }
}
