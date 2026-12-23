package dev.acemagex.effluvia.api;

import java.util.Objects;
import net.minecraft.world.level.block.Block;

/** What a pack or another mod may call. */
public final class EffluviaApi {

    /** Effluvia's side of this api. Only Effluvia implements it, once, at startup. */
    public interface Backend {
        Block cloud(CloudLook look);
    }

    private static volatile Backend backend;

    private EffluviaApi() {
    }

    /** Effluvia's own startup hands its backend over here; a second call is refused. */
    public static void install(final Backend b) {
        if (backend != null) {
            throw new IllegalStateException("Effluvia's backend is already installed");
        }
        backend = Objects.requireNonNull(b);
    }

    /**
     * A new cloud block, for the caller to register under an id of its own while blocks are being registered. The block has
     * the state property {@code layers} (1 to 8); its blockstate and model files are the caller's.
     */
    public static Block cloud(final boolean rising, final int tint, final int light) {
        final Backend b = backend;
        if (b == null) {
            throw new IllegalStateException("Effluvia is not loaded yet");
        }
        return b.cloud(new CloudLook(rising, tint, light));
    }
}
