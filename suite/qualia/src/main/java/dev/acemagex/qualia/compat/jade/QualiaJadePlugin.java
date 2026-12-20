package dev.acemagex.qualia.compat.jade;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Qualia's Jade plugin, found by Jade alone through its annotation (Jade scans for {@code @WailaPlugin} after loading),
 * so no class of this package is loaded without Jade, and {@code tools/suite.js check} keeps every Jade name inside it.
 * A dropped item needs nothing here: Jade draws the item's tooltip, where Qualia's lines already are. This adds a
 * block's tanks' qualia as lines of their own under Jade's tank bars.
 */
@WailaPlugin
public final class QualiaJadePlugin implements IWailaPlugin {

    @Override
    public void register(final IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(TankQualia.INSTANCE, BlockEntity.class);
    }

    @Override
    public void registerClient(final IWailaClientRegistration registration) {
        registration.registerBlockComponent(TankQualia.INSTANCE, Block.class);
        // 0.4.0: an entity's qualia, from the values synced with it
        registration.registerEntityComponent(EntityQualia.INSTANCE, Entity.class);
    }
}
