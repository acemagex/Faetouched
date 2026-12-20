package dev.acemagex.knack.run;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.KnackRuns;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** A run: a Heddle activity of one of Knack's kinds, keyed by the knack's ID. Stopping it records the reason first. */
final class KnackRunImpl implements KnackRun {

    private final RunningImpl running;
    private final ServerPlayer player;
    private final Activity activity;
    private final ResourceLocation knack;

    KnackRunImpl(final RunningImpl running, final ServerPlayer player, final Activity activity) {
        this.running = running;
        this.player = player;
        this.activity = activity;
        this.knack = ResourceLocation.parse(activity.key());
    }

    @Override
    public ResourceLocation knack() {
        return knack;
    }

    @Override
    public Activity activity() {
        return activity;
    }

    @Override
    public OptionalLong endsAt() {
        final OptionalLong own = activity.endsAt();
        return own.isPresent() ? OptionalLong.of(own.getAsLong() - KnackRuns.MARGIN_TICKS) : OptionalLong.empty();
    }

    @Override
    public OptionalLong holdsUntil() {
        return activity.endsAt();
    }

    @Override
    public boolean paused() {
        return activity.paused();
    }

    @Override
    public boolean running() {
        return activity.running();
    }

    @Override
    public void stop() {
        running.end(player, activity, KnackEndReason.STOPPED);
    }

    @Override
    public String toString() {
        return "KnackRun[" + knack + ", " + activity.kind() + "]";
    }
}
