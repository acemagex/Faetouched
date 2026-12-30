package dev.acemagex.cantrip.compat.jade;

import dev.acemagex.cantrip.api.block.WorkshopBlock;
import dev.acemagex.cantrip.world.CantripEntities;
import net.minecraft.core.registries.BuiltInRegistries;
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
        // Jade does not ask an entity whether it can be picked. A wind-up hangs before its caster's own eyes, and a zone or a pool
        // covers what a player looks at through it.
        registration.hideTarget(CantripEntities.WIND_UP.get());
        registration.hideTarget(CantripEntities.ZONE.get());
        registration.hideTarget(CantripEntities.POOL.get());
        // The workshop says its own words beside the part that is looked at.
        BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof WorkshopBlock).forEach(registration::hideTarget);
    }
}
