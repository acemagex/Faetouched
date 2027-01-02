package dev.acemagex.dwindle.compat.lambdynlights.client;

import dev.lambdaurora.lambdynlights.engine.source.EntityDynamicLightSource;
import java.util.function.ToIntFunction;
import net.minecraft.world.entity.Entity;

/** How strongly a creature shines by what it holds, as LambDynamicLights found it at its last tick; nothing while that is switched off. */
public final class CarriedLight implements ToIntFunction<Entity> {

    @Override
    public int applyAsInt(final Entity who) {
        return who instanceof EntityDynamicLightSource s && s.getLuminance() > 0 && s.isDynamicLightEnabled() ? s.getLuminance() : 0;
    }
}
