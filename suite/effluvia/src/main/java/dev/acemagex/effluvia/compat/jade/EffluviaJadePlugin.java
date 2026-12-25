package dev.acemagex.effluvia.compat.jade;

import dev.acemagex.effluvia.gear.CollectorBlock;
import dev.acemagex.effluvia.gear.CollectorEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Jade finds this class by its annotation, so nothing else names it and it is never loaded without Jade. */
@WailaPlugin
public final class EffluviaJadePlugin implements IWailaPlugin {

    @Override
    public void register(final IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(CollectorFilter.INSTANCE, CollectorEntity.class);
    }

    @Override
    public void registerClient(final IWailaClientRegistration registration) {
        registration.registerBlockComponent(new GasInFront<BlockAccessor>(), Block.class);
        registration.registerEntityComponent(new GasInFront<EntityAccessor>(), Entity.class);
        registration.registerBlockComponent(CollectorFilter.INSTANCE, CollectorBlock.class);
    }
}
