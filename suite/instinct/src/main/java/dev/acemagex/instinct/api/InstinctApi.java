package dev.acemagex.instinct.api;

import java.util.Objects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** What a pack's script or another mod may ask of Instinct and tell it. Server side, but for {@link #clip}. */
public final class InstinctApi {
    private static Hands hands;

    private InstinctApi() {
    }

    /** Whether a tree drives this creature. */
    public static boolean drives(@Nullable final Entity creature) {
        return hands().state(creature) != null;
    }

    /** The state it is in; empty before its first tick and once it is dead, and null for a creature that no tree drives. */
    @Nullable
    public static String state(@Nullable final Entity creature) {
        return hands().state(creature);
    }

    /** Tells a creature a word its tree listens for (a {@code told} fact), or takes it back. It is kept with the creature. */
    public static void tell(final Entity creature, final String word, final boolean on) {
        hands().tell(creature, Objects.requireNonNull(word), on);
    }

    /** Whether it was told this word. */
    public static boolean told(final Entity creature, final String word) {
        return hands().told(creature, word);
    }

    /** Someone calls it (a {@code caller} fact); null calls it off. */
    public static void call(final Entity creature, @Nullable final LivingEntity who) {
        hands().call(creature, who);
    }

    /**
     * The clip it plays, on the server and on every player's computer that sees it: {@code <number> <the world's time at the
     * clip's start> <the clip's name in the body file>}; empty when it plays none. Another number is another playing.
     */
    public static String clip(final Entity creature) {
        return hands().clip(creature);
    }

    /** Whether its state gives it a box of its own now. */
    public static boolean boxed(final Entity creature) {
        return hands().boxed(creature);
    }

    private static Hands hands() {
        if (hands == null) throw new IllegalStateException("Instinct is not loaded yet");
        return hands;
    }

    /** Instinct's own side of this; set once, as it loads. */
    public interface Hands {
        @Nullable
        String state(@Nullable Entity creature);

        void tell(Entity creature, String word, boolean on);

        boolean told(Entity creature, String word);

        void call(Entity creature, @Nullable LivingEntity who);

        String clip(Entity creature);

        boolean boxed(Entity creature);
    }

    /** For Instinct alone. */
    public static void set(final Hands its) {
        if (hands != null) throw new IllegalStateException("Instinct has set this already");
        hands = its;
    }
}
