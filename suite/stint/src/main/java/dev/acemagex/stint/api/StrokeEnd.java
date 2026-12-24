package dev.acemagex.stint.api;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/** How the one stroke of a {@code stint:trace} with a {@code "stroke"} ended (Stint 0.16.0). A later version may add an end. */
public enum StrokeEnd {
    /** The line was covered as far as its file asks. */
    COVERED,
    /** The player let the button go. */
    RELEASED,
    /** The server's ticks for one stroke ran out. */
    OUT_OF_TIME,
    /** The player looked away from what is traced. */
    LOOKED_AWAY,
    /** A screen opened in front of the player, their other button began another held stroke, or the sequence moved on. */
    INTERRUPTED,
    /** The player left: logged out, died, walked off or changed dimension. */
    LEFT;

    /** What tells the player why their stroke was cut short; empty when they covered the line. Stint tells it to one who is still there. */
    public Optional<Component> word() {
        return this == COVERED ? Optional.empty() : Optional.of(Component.translatable("stint.trace.stroke." + name().toLowerCase(Locale.ROOT)));
    }
}
