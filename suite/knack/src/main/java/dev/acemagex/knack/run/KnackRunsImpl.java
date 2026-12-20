package dev.acemagex.knack.run;

import dev.acemagex.heddle.api.Activities;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Begun;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.KnackRuns;
import dev.acemagex.knack.api.RunStart;
import dev.acemagex.knack.api.RunningKind;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What one activation may do with runs: one player, one knack, the behaviour's running kind. */
public final class KnackRunsImpl implements KnackRuns {

    private final RunningImpl running;
    private final Activities activities;
    private final ServerPlayer player;
    private final ResourceLocation knack;
    private final RunningKind kind;

    public KnackRunsImpl(final RunningImpl running, final Activities activities, final ServerPlayer player, final ResourceLocation knack, final RunningKind kind) {
        this.running = running;
        this.activities = activities;
        this.player = player;
        this.knack = knack;
        this.kind = kind;
    }

    @Override
    public Optional<KnackRun> current() {
        return running.run(player, knack);
    }

    @Override
    public RunStart start(final OptionalLong durationTicks) {
        final Optional<KnackRun> now = current();
        if (now.isPresent()) return new RunStart.AlreadyRunning(now.get());
        if (kind == RunningKind.MODE) {
            // R1: one mode per player. A paused mode means something higher holds the claim: it stays, and Heddle's
            // refusal (naming the holder) stands.
            for (final Activity other : running.modes(player)) {
                if (!other.key().equals(knack.toString()) && !other.paused()) running.end(player, other, KnackEndReason.STOPPED);
            }
        }
        BeginRequest request = BeginRequest.of(Kinds.of(kind), knack.toString());
        if (durationTicks.isPresent()) request = request.endsAt(running.clock(player) + Math.max(1, durationTicks.getAsLong()) + MARGIN_TICKS);
        final Begun begun = activities.begin(player, request);
        return switch (begun) {
            case Begun.Started s -> new RunStart.Started(new KnackRunImpl(running, player, s.activity()));
            case Begun.AlreadyRunning a -> new RunStart.AlreadyRunning(new KnackRunImpl(running, player, a.activity()));
            case Begun.Refused r -> new RunStart.Refused(r.reason(), r.by());
        };
    }

    @Override
    public void stop() {
        running.handle(player, knack).ifPresent(a -> running.end(player, a, KnackEndReason.ACTIVATED_AGAIN));
    }
}
