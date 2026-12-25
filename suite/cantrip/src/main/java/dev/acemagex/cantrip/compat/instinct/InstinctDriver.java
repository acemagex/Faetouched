package dev.acemagex.cantrip.compat.instinct;

import dev.acemagex.cantrip.world.Driver;
import dev.acemagex.instinct.api.InstinctApi;
import net.minecraft.world.entity.Entity;

/** Instinct's trees, as what drives a creature. Loaded only with Instinct, by {@code META-INF/cantrip/common-hooks.properties}. */
public final class InstinctDriver implements Driver {

    @Override
    public boolean drives(final Entity creature) {
        return InstinctApi.drives(creature);
    }

    @Override
    public void tell(final Entity creature, final String word, final boolean on) {
        InstinctApi.tell(creature, word, on);
    }
}
