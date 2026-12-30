package dev.acemagex.qualia.look;

/**
 * The holder through which common code (the read-only script object's {@code Qualia.recoloured}) reaches the client's
 * recolour cache (suite/qualia/docs/look-tints.md), as the tooltip reaches the client's level: common code names no
 * client class (the build's rule 4). The client entry point sets it; until then, and on a server, it answers the
 * texture unchanged. Internal.
 */
public final class Recolouring {

    /** Answers a recoloured texture's location as text, or {@code texture} unchanged when it cannot; never throws. */
    @FunctionalInterface
    public interface Hook {
        String recoloured(String texture, Recolour.Mode mode, int arg);
    }

    private static volatile Hook hook = (texture, mode, arg) -> texture;

    private Recolouring() {
    }

    /** By the client entry point. */
    public static void set(final Hook h) {
        hook = h;
    }

    public static String recoloured(final String texture, final Recolour.Mode mode, final int arg) {
        return hook.recoloured(texture, mode, arg);
    }
}
