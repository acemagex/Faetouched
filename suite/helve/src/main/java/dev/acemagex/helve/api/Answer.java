package dev.acemagex.helve.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * Whether a player may do a thing.
 *
 * @param yes    they may
 * @param reason why not, shown above the hotbar; empty when there is nothing to say, or the owner has said it already
 */
public record Answer(boolean yes, Optional<Component> reason) {

    public static final Answer YES = new Answer(true, Optional.empty());
    /** No, without a word. */
    public static final Answer NO = new Answer(false, Optional.empty());

    public Answer {
        Objects.requireNonNull(reason, "reason");
        if (yes && reason.isPresent()) throw new IllegalArgumentException("a yes needs no reason");
    }

    public static Answer no(final Component why) {
        return new Answer(false, Optional.of(why));
    }
}
