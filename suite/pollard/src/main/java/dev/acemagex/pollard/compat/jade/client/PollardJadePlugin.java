package dev.acemagex.pollard.compat.jade.client;

import dev.acemagex.pollard.client.lean.SeenAgain;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.callback.JadeRayTraceCallback;

/**
 * Jade finds this class by its annotation, so nothing else names it and it is never loaded without Jade. It is made on a server
 * too, where nothing in it is asked for.
 */
@WailaPlugin
public final class PollardJadePlugin implements IWailaPlugin {

    /** Before Jade's own at -1000 and those of other mods, which then see the right block. */
    private static final int FIRST = -2000;

    @Override
    public void registerClient(final IWailaClientRegistration registration) {
        try {
            final JadeRayTraceCallback hook = new SeenTarget(registration);
            // asked once here: another Jade may ask it otherwise, and would find out in the middle of the game
            hook.onRayTrace(null, null, null);
            registration.addRayTraceCallback(FIRST, hook);
            SeenAgain.taken();
        } catch (final LinkageError another) {
            // SeenAgain says so in the log once all is loaded
        }
    }
}
