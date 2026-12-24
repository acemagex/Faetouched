package dev.acemagex.cantrip.compat.jade;

import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Cantrip's Jade plugin, found by Jade alone through its annotation, so no class of this package is loaded without Jade. It
 *  adds what a player sees of a creature's magic under the creature's name. */
@WailaPlugin
public final class CantripJadePlugin implements IWailaPlugin {

    @Override
    public void register(final IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(CreatureLines.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(final IWailaClientRegistration registration) {
        registration.registerEntityComponent(CreatureLines.INSTANCE, LivingEntity.class);
    }
}
