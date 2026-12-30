package dev.acemagex.heddle.zone;

import dev.acemagex.heddle.api.DisturbanceCause;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The causes the game's events name just before a block changes (a player's break or placement, an explosion, a piston,
 * a fluid making a block, a mob griefing), and those a mod notes under a key of its own (0.11.0), kept by position for a
 * few ticks, so the comparison that then finds the change can say why. Pure: positions are packed longs, time is a tick
 * count, the actor is any object. Internal.
 *
 * <p>Since 0.11.0 a mob's griefing check is a guess, not a cause seen: the game posts it every tick or two for many mobs
 * whatever they then do. So a guess never replaces a live note of anything else, and a plant growing near a position
 * (NeoForge's {@code CropGrowEvent.Pre}, marked over a box around its position by the caller) drops a guess there and
 * keeps new guesses out until the tick ends (suite/heddle/docs/zone-watches-and-input.md).
 */
final class CauseBook {

    /** A cause noted at a position, until a tick; {@code key} only for {@link DisturbanceCause#OTHER}. */
    record Noted(DisturbanceCause cause, @Nullable Object by, long until, @Nullable ResourceLocation key, boolean guess) {
        Noted(final DisturbanceCause cause, @Nullable final Object by, final long until) {
            this(cause, by, until, null, false);
        }
    }

    private final Map<Long, Noted> byPos = new HashMap<>();
    /** Positions where a plant is growing: no guess until the tick given. */
    private final Map<Long, Long> quiet = new HashMap<>();

    /** Notes a cause the game's event names at a position until the given tick; a later note replaces an earlier one. */
    void note(final long pos, final DisturbanceCause cause, @Nullable final Object by, final long until) {
        byPos.put(pos, new Noted(cause, by, until));
    }

    /** A mod's own cause under its key (0.11.0); replaces an earlier note, as the game's events do. */
    void noteKey(final long pos, final ResourceLocation key, @Nullable final Object by, final long until) {
        byPos.put(pos, new Noted(DisturbanceCause.OTHER, by, until, key, false));
    }

    /**
     * A mob's griefing check at a position, noted as {@code MOB} unless a live note of anything else is there, or a plant is
     * growing there this tick. Answers whether it was noted.
     */
    boolean guessMob(final long pos, @Nullable final Object by, final long until, final long now) {
        final Long q = quiet.get(pos);
        if (q != null && q >= now) return false;
        final Noted n = byPos.get(pos);
        if (n != null && n.until() >= now && !n.guess()) return false;
        byPos.put(pos, new Noted(DisturbanceCause.MOB, by, until, null, true));
        return true;
    }

    /** A plant grows at a position (CropGrowEvent.Pre): a guess there is dropped, and new ones kept out until {@code until}. */
    void growing(final long pos, final long until) {
        final Noted n = byPos.get(pos);
        if (n != null && n.guess()) byPos.remove(pos);
        quiet.put(pos, until);
    }

    /** The cause noted at a position that has not yet expired at this tick, or null. */
    @Nullable
    Noted at(final long pos, final long now) {
        final Noted n = byPos.get(pos);
        return n != null && n.until() >= now ? n : null;
    }

    /** Drops what has expired at this tick. */
    void expire(final long now) {
        for (final Iterator<Noted> it = byPos.values().iterator(); it.hasNext();) if (it.next().until() < now) it.remove();
        quiet.values().removeIf(until -> until < now);
    }

    int size() {
        return byPos.size();
    }

    void clear() {
        byPos.clear();
        quiet.clear();
    }
}
