package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * The time left on the stint this player holds (0.8.0, docs/api-sketch-0.8.md, section 7): minutes and seconds in
 * Heddle's row by the crosshair, while an open step has a deadline (its own, or the sequence's clock). Red in its last
 * ten seconds. Client only.
 */
public final class ClockPiece implements HudPiece {

    public static final ResourceLocation ID = dev.acemagex.stint.Stint.id("clock");
    private static final int LAST = 200;

    private final Supplier<List<ClientRecord>> records;

    public ClockPiece(final Supplier<List<ClientRecord>> records) {
        this.records = records;
    }

    /** The soonest deadline of an open step the player holds, counted from {@code now}, in ticks; empty when none. */
    static OptionalLong left(final List<ClientRecord> records, final UUID player, final long now) {
        long best = Long.MAX_VALUE;
        for (final ClientRecord r : records) {
            if (!r.holders().contains(player)) continue;
            for (final ClientStep s : r.steps()) {
                // a step with a deadline is an open one: a step's own is set when it opens; the clock covers later ones, at the same time
                if (s.state() == StepState.PENDING && s.deadline().isPresent()) best = Math.min(best, s.deadline().getAsLong());
            }
        }
        return best == Long.MAX_VALUE ? OptionalLong.empty() : OptionalLong.of(Math.max(0, best - now));
    }

    /** Ticks as minutes and seconds, a started second counted whole. */
    static String text(final long ticks) {
        final long s = (ticks + 19) / 20;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private OptionalLong now(final UUID player) {
        final var level = Minecraft.getInstance().level;
        return level == null ? OptionalLong.empty() : left(records.get(), player, level.getGameTime());
    }

    @Override
    public boolean visible(final HudQuery q) {
        return now(q.player().getUUID()).isPresent();
    }

    @Override
    public int width(final HudQuery q) {
        return Minecraft.getInstance().font.width(text(now(q.player().getUUID()).orElse(0)));
    }

    @Override
    public int height(final HudQuery q) {
        return Minecraft.getInstance().font.lineHeight;
    }

    @Override
    public void render(final HudFrame f) {
        final OptionalLong left = now(f.player().getUUID());
        if (left.isEmpty()) return;
        f.graphics().drawString(Minecraft.getInstance().font, text(left.getAsLong()), f.x(), f.y(), left.getAsLong() <= LAST ? 0xFFFF6060 : 0xFFFFFFFF);
    }
}
