package dev.acemagex.stint.api;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;

/** Helpers for a step type's acts. */
public final class Acts {

    /** At most this many bytes of an act's encoding travel in one {@code stint:act} payload. */
    public static final int MAX_BYTES = 1024;

    private static final StreamCodec<RegistryFriendlyByteBuf, Unit> NONE = StreamCodec.unit(Unit.INSTANCE);

    private Acts() {
    }

    /** The codec of a step that takes no acts. */
    public static StreamCodec<RegistryFriendlyByteBuf, Unit> none() {
        return NONE;
    }
}
