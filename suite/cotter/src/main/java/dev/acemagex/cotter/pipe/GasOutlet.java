package dev.acemagex.cotter.pipe;

import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import com.simibubi.create.api.registry.SimpleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What Create asks when a fluid runs out of an open pipe end, for every gas: a fluid in {@code c:gaseous} that has no block.
 * One with a block is left to Create, which places the block. Create asks once for each fluid and remembers the answer,
 * so a new set of tags makes it forget.
 */
public final class GasOutlet implements OpenPipeEffectHandler, SimpleRegistry.Provider<Fluid, OpenPipeEffectHandler> {

    @Override
    @SuppressWarnings("deprecation") // the tags of a fluid itself: Create's own providers read them the same way
    public OpenPipeEffectHandler get(final Fluid fluid) {
        return fluid.builtInRegistryHolder().is(Tags.Fluids.GASEOUS) && fluid.defaultFluidState().createLegacyBlock().isAir() ? this : null;
    }

    @Override
    public void onRegister(final Runnable invalidate) {
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> {
            if (e.shouldUpdateStaticData()) invalidate.run();
        });
    }

    /** Called once for every fill, with what went in: 1 mB, since the fluid has no block. */
    @Override
    public void apply(final Level level, final AABB area, final FluidStack fluid) {
        if (level instanceof ServerLevel server) PipeEnds.add(server, outlet(area), fluid);
    }

    /** The cell in front of the pipe: the area's top one, since Create stretches the area downward only. */
    static BlockPos outlet(final AABB area) {
        return BlockPos.containing(area.minX + 0.5, area.maxY - 0.5, area.minZ + 0.5);
    }
}
