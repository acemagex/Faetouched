package dev.acemagex.helve.api;

import net.minecraft.resources.ResourceLocation;

/** A fan that a player has, or had. Once it is closed, every call here does nothing. */
public interface FanHandle {

    ResourceLocation kind();

    /** False once it was picked from or closed. */
    boolean live();

    /** The same offer, looking or reading differently: a pick of what the player saw still counts. The choice must be in the fan already, since nothing moves in an open fan. */
    void draw(FanChoice choice);

    /** No longer the same offer: a pick by a player who saw the old one is refused. */
    void changed(FanChoice choice);

    void close();
}
