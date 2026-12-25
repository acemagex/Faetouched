package dev.acemagex.handandhearth.compat.jade;

import dev.acemagex.handandhearth.host.HostBlock;
import dev.acemagex.handandhearth.host.HostEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Hand and Hearth's Jade plugin, found by Jade alone through its annotation. Jade itself lists what lies in a station, and
 * Helve's words say how each thing stands; this adds what the station as a whole has.
 */
@WailaPlugin
public final class HearthJadePlugin implements IWailaPlugin {

    @Override
    public void register(final IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(StoreLines.INSTANCE, HostEntity.class);
    }

    @Override
    public void registerClient(final IWailaClientRegistration registration) {
        registration.registerBlockComponent(StoreLines.INSTANCE, HostBlock.class);
    }
}
