package dev.acemagex.wicket.door;

import java.util.Locale;

/** What the door says about the world behind it, one short line each. */
public enum Word {
    /** The world before is still being saved. */
    CLOSING,
    READING,
    STARTING,
    JOINING,
    LAND,
    READY,
    /** A server: one goes in the game's own way. */
    SERVER,
    NOT_OPENED,
    LOST,
    NO_WAY;

    public String key() {
        return "wicket.door." + name().toLowerCase(Locale.ROOT);
    }
}
