package dev.acemagex.knack.client.behaviour.ramp;

import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.knack.api.client.KnackClientBehaviour;
import dev.acemagex.knack.api.client.KnackHudFrame;
import dev.acemagex.knack.api.client.KnackHudQuery;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import dev.acemagex.knack.behaviour.ramp.Ramp;
import dev.acemagex.knack.client.behaviour.shared.HudBar;
import dev.acemagex.knack.client.behaviour.speed.SpeedGuardClient;

/**
 * The ramp on the client: its HUD bar, drawn from the server's data. The bar's pixels and the step are both the server's
 * (B-181): the client counts nothing of its own, so the bar holds, jumps and empties exactly as the server's streak does,
 * a trip over the network later. The bar turns the full colour with the step that gives the top speed.
 */
public final class RampClient implements KnackClientBehaviour<Ramp.Settings> {

    /** The cue colours when the knack file names none. */
    public static final int METER = 0xFF55AAFF;
    public static final int METER_FULL = 0xFFFFC020;

    private RampClient() {
    }

    public static void register(final RegisterKnackClientEvent e) {
        e.behaviour(Ramp.ID, new RampClient());
        SpeedGuardClient.register();
    }

    public static void registerHeddle(final RegisterHeddleClientEvent e) {
    }

    @Override
    public boolean hudVisible(final KnackHudQuery<Ramp.Settings> q) {
        return Ramp.barOf(q.view()) > 0;
    }

    @Override
    public int hudWidth(final KnackHudQuery<Ramp.Settings> q) {
        return HudBar.OUTER_WIDTH;
    }

    @Override
    public int hudHeight(final KnackHudQuery<Ramp.Settings> q) {
        return HudBar.OUTER_HEIGHT;
    }

    @Override
    public void renderHud(final KnackHudFrame<Ramp.Settings> f) {
        final Ramp.Settings s = f.query().knack().settings();
        final boolean full = Ramp.stepOf(f.query().view()) >= s.max() - 1e-9;
        final int colour = f.query().knack().knack().cues().getOrDefault(full ? "meter_full" : "meter", full ? METER_FULL : METER);
        HudBar.draw(f.graphics(), f.x(), f.y(), (double) Ramp.barOf(f.query().view()) / Ramp.BAR_PIXELS, colour);
    }
}
