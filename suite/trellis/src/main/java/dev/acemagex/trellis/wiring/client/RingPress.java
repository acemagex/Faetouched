package dev.acemagex.trellis.wiring.client;

import dev.acemagex.helve.api.client.HelveClientApi;

/** What the player's own computer asks of Helve. */
public final class RingPress {

    private RingPress() {
    }

    /** A ring stands around the crosshair. */
    public static boolean ringOpen() {
        return HelveClientApi.fanOpen();
    }

    /** The press has picked from a ring, or closed one, since it began: nothing more may come of it. Asked after Helve's own tick. */
    public static boolean taken() {
        return HelveClientApi.pressTaken();
    }
}
