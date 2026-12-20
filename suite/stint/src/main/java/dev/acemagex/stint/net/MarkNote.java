package dev.acemagex.stint.net;

import dev.acemagex.heddle.api.TargetIdentity;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * The note Stint's client attaches to Heddle's unused right-click under {@code stint:mark} (one long, Heddle 0.9.0): a
 * hash of the identity of the record the client holds at the hit block or entity, or 0 when it holds none. The server
 * compares it with its own answer and acts on its own view; a disagreement is logged at debug. In common code, so the
 * test world builds the note with this same method (the lesson of B-129).
 */
public final class MarkNote {

    private MarkNote() {
    }

    /** 0 for none; otherwise FNV-1a over the identity's key, never 0. */
    public static long of(final Optional<TargetIdentity> seen) {
        if (seen.isEmpty()) return 0L;
        long h = 0xcbf29ce484222325L;
        for (final byte b : seen.get().asKey().getBytes(StandardCharsets.UTF_8)) {
            h ^= b & 0xff;
            h *= 0x100000001b3L;
        }
        return h == 0 ? 1 : h;
    }

    /**
     * The notes map a report carries, holding only Stint's note: for the test world, which hands Heddle's server path a
     * report as Stint's client would, without the 64-bit note passing through a script (a script number is a double and
     * would lose its low bits).
     */
    public static java.util.Map<net.minecraft.resources.ResourceLocation, Long> notes(final Optional<TargetIdentity> seen) {
        return java.util.Map.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stint", "mark"), of(seen));
    }

    /** The note as text, for comparing in a script. */
    public static String text(final Optional<TargetIdentity> seen) {
        return Long.toString(of(seen));
    }
}
