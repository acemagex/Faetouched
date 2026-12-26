package dev.acemagex.heddle.client.effect;

import dev.acemagex.heddle.effect.SpellColour;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;

/**
 * What Photon does for spell files (0.28.0). Implemented only under {@code dev.acemagex.heddle.compat.photon.client}, and had from
 * its hook where Photon is. Any call may throw: whoever calls sees to it that a spell then shows the plain mark. Client thread
 * only. Internal.
 */
public interface SpellHook {

    /** The effect in a saved project, brought up to date for this Photon where an older one wrote it. */
    CompoundTag effect(CompoundTag project);

    /** Throws, in words, where this Photon can't read all of an effect: what it doesn't know it would leave out in silence. */
    void known(CompoundTag fx);

    /** A colour that goes from one to the other over a life, as Photon saves one. */
    CompoundTag gradient(SpellColour.End start, SpellColour.End end);

    /** Makes one moment ready to be played as often as asked, in a cast's colours; 0 is none. */
    Object ready(CompoundTag fx, int gem, int wood);

    /** Starts what {@link #ready} made. */
    Played start(Object ready, ClientLevel level, Where where);

    /** Where a moment is while it plays. */
    interface Where {
        /** To be called as each tick of Photon's begins, before {@link #at}. */
        void tick();

        /** @param partial how far between the last tick and this one */
        MomentRun.Place at(float partial);

        float scale();
    }

    /** One moment as it plays. */
    interface Played {
        /** The ticks its longest emitter, light or timeline takes to go through once. */
        int length();

        /** Plays it faster or slower than it was made. */
        void rate(float rate);

        /** Whether the game has thrown its particles away, as at a resource reload, though it had more to show. */
        boolean lost();

        /** Whether anything of it is still seen, or still to come. */
        boolean alive();

        int sprites();

        /** Lets nothing more go; what is in the air lives out its life. */
        void finish();

        /** Takes away also what is in the air. */
        void end();
    }
}
