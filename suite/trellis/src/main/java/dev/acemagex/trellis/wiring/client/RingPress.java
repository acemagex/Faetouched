package dev.acemagex.trellis.wiring.client;

import dev.acemagex.helve.api.client.HelveClientApi;

/** What the player's own computer asks of Helve about a press of the button. */
public final class RingPress {

    private RingPress() {
    }

    /** The press has picked from a ring, or closed one, since it began: nothing more may come of it. Asked after Helve's own tick. */
    public static boolean taken() {
        return HelveClientApi.pressTaken();
    }
}
