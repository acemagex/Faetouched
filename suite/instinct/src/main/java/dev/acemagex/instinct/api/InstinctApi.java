package dev.acemagex.instinct.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** What a pack's script or another mod may ask of Instinct and tell it. Server side, but for {@link #clip} and {@link #glow}. */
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

    /** How bright its state has it glow, 0 to 15, on the server and on every player's computer that sees it. What draws the creature says what that looks like. */
    public static int glow(final Entity creature) {
        return hands().glow(creature);
    }

    /** The UUID of whoever it follows in its group; null for one that leads or is in none, and once its leader is dead. */
    @Nullable
    public static String leader(final Entity creature) {
        return hands().leader(creature);
    }

    /**
     * A number that its body's file gives one of its ways of crossing, as {@code way.leap.gravity} is "leap" and "gravity": as
     * it holds now, turned in the game or not. {@code otherwise} where the file gives none, and for a creature that no tree drives.
     */
    public static double crossing(final Entity creature, final String way, final String number, final double otherwise) {
        return hands().crossing(creature, way, number, otherwise);
    }

    /** Whether its state gives it a box of its own now. */
    public static boolean boxed(final Entity creature) {
        return hands().boxed(creature);
    }

    /**
     * Who knows how creatures of a type cross what they cannot walk: a leap, say. Asked and played on the server. Another
     * for the same type takes the place of the one before; null for none.
     */
    public static void crosses(final String type, @Nullable final Look look, @Nullable final Move move) {
        hands().crosses(type, look, move);
    }

    /**
     * Who knows where a kind of creature is kept away, by a ward, say. Asked on the server of the place where a creature would be put
     * down, and only for one whose guardian file says that it heeds wards. Another takes the place of the one before; null for none.
     */
    public static void keepsAway(@Nullable final KeepsAway by) {
        hands().keepsAway(by);
    }

    /** Whether creatures of this type, namespace:name, are kept away from there. */
    @FunctionalInterface
    public interface KeepsAway {
        boolean keepsAway(ServerLevel level, String type, BlockPos at);
    }

    /** Looks whether a crossing may be begun here and now, and says so by {@link Ask#offer}. */
    @FunctionalInterface
    public interface Look {
        void look(Mob creature, Ask ask);
    }

    /** Moves a creature one tick along a crossing it has begun. */
    @FunctionalInterface
    public interface Move {
        void move(Mob creature, Leg leg);
    }

    /** What a creature that stands before something it cannot walk asks. */
    public interface Ask {
        /** Where it wants to get to. For one that goes by Instinct's own way-finding: where the next move of its way ends. */
        double x();

        double y();

        double z();

        /** Blocks it can still go straight towards that; on a way of its own, those left of it to where that move leaves the ground. */
        double clear();

        /** Blocks it went over the ground in the last tick. */
        double speed();

        /**
         * How far it comes along x in each tick that this look goes on: as fast as in the last tick, along the line it is sent
         * now. The creature itself cannot tell: while it thinks, its old place, {@code xo}, is the one it is at.
         */
        double stepX();

        /** The same along z. */
        double stepZ();

        /** Ticks since its state gave it the pace it has. */
        int paced();

        /** Whether its state allows this way of going now. On a way of its own that is so for its next move only. */
        boolean allows(String way);

        /**
         * Offers a crossing that begins here and lands there. The plan is the asked one's own text, and comes back with each
         * {@link Leg}. Gives whether it stands: not where its state does not allow it, or where it would leave its area.
         */
        boolean offer(String way, String plan, double x, double y, double z);

        /**
         * Asks it to stand where it is, for a crossing that begins from standing; the next look finds it slower. It does so once,
         * and again each time it has come a block and a half nearer the edge, so it is never held for good.
         */
        void halt();

        /** Whether this goes on with the look it last put off with {@link #later}, and is not a new one. */
        boolean goesOn();

        /**
         * Whether this look has had its time of this tick, a few milliseconds for all creatures together. One that is not
         * done then calls {@link #later}, so that no look, however long, holds the server up. Ask it after every small step.
         */
        boolean late();

        /**
         * It is not done, and goes on when it is asked again: in the very next tick, or as soon as the creature has ground under
         * it. Until then that goes on as it went, or stands where it is. What the look knew it keeps itself. Where whom it goes to
         * has moved well aside or come over to its side meanwhile, the next one is a new look: {@link #goesOn} tells them apart.
         */
        void later(boolean stand);
    }

    /** A crossing under way. */
    public interface Leg {
        String plan();

        /** Ticks since it began, from 0. */
        int age();

        /** Whether it is over, ended or broken off by anything at all: the last call for it, to clean up. Nothing is to be moved. */
        boolean over();

        /** How far it has got: {@code lead}, {@code wind_up}, {@code air} or {@code landing}. */
        void stage(String stage);

        /** This tick is its last. It landed on its {@code hands}, running on, or on its {@code feet}. */
        void done(String landed);

        /** It has left its plan. */
        void fail(String why);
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

        int glow(Entity creature);

        @Nullable
        String leader(Entity creature);

        double crossing(Entity creature, String way, String number, double otherwise);

        boolean boxed(Entity creature);

        void crosses(String type, @Nullable Look look, @Nullable Move move);

        void keepsAway(@Nullable KeepsAway by);
    }

    /** For Instinct alone. */
    public static void set(final Hands its) {
        if (hands != null) throw new IllegalStateException("Instinct has set this already");
        hands = its;
    }
}
