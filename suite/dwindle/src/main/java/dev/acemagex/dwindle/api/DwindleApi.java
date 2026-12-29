package dev.acemagex.dwindle.api;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/**
 * Making players small and big again. Server side. How small a player is, from whatever cause, is the game's own answer
 * ({@code getScale()}), and Heddle's {@code BodySize} says what lengths and pushes become of it.
 */
public final class DwindleApi {

    /** Dwindle's side of this api. Only Dwindle implements it, once, at startup. */
    public interface Backend {
        SizeChange shrink(ServerPlayer player);

        SizeChange size(ServerPlayer player, double size);

        double sizeOf(ServerPlayer player);
    }

    private static volatile Backend backend;

    private DwindleApi() {
    }

    /** Dwindle's own startup hands its backend over here; a second call is refused. */
    public static void install(final Backend b) {
        if (backend != null) throw new IllegalStateException("Dwindle's backend is already installed");
        backend = Objects.requireNonNull(b);
    }

    private static Backend backend() {
        final Backend b = backend;
        if (b == null) throw new IllegalStateException("Dwindle is not loaded yet");
        return b;
    }

    /** Makes a player as small as the server's file says. */
    public static SizeChange shrink(final ServerPlayer player) {
        return backend().shrink(player);
    }

    /** Gives a player this size, from 0.0625 to 1. To a larger one they grow, and that finds them room if there is none where they are. */
    public static SizeChange size(final ServerPlayer player, final double size) {
        return backend().size(player, size);
    }

    /** Makes a player big again. It always succeeds for one who is alive: with no room here, they come out where they had some. */
    public static SizeChange grow(final ServerPlayer player) {
        return backend().size(player, 1);
    }

    /** The size Dwindle gave a player, 1 for none. Other causes aren't in it. */
    public static double sizeOf(final ServerPlayer player) {
        return backend().sizeOf(player);
    }
}
