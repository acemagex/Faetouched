package dev.acemagex.knack.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.ActivationRequest;
import dev.acemagex.knack.api.ActivationResult;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.BreakSpeedQuery;
import dev.acemagex.knack.api.ChargeQuery;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackEnd;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.RunStart;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.api.SettingsRead;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.util.GsonHelper;

/**
 * {@code knack:test_flat}, registered only under {@code -Dknack.test=true}: a flat multiplier for a duration, then a
 * cooldown. The smallest behaviour that exercises activation, a run, a cooldown, both costs it takes, the break-speed
 * hook with its margin, the charge and every end (knowledge/archive/suite-api-sketches/knack/api-sketch-0.1.md, example 2).
 */
public final class TestFlat implements KnackBehaviour<TestFlat.Settings> {

    public record Settings(float multiplier, int durationTicks, int cooldownTicks) { }

    private static final Set<String> KEYS = Set.of("multiplier", "duration_ticks", "cooldown_ticks");

    @Override
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.START).running(RunningKind.PLAIN)
                .costs(Set.of(CostWhen.ACTIVATION, CostWhen.BLOCK)).sounds(Set.of("start", "end")).cues(Set.of("timer")).build();
    }

    @Override
    public DataResult<Settings> settings(final SettingsRead r) {
        final JsonObject s = r.settings();
        for (final String key : s.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown setting \"" + key + "\" (multiplier, duration_ticks, cooldown_ticks)");
        }
        final float m;
        final int d;
        final int c;
        try {
            m = GsonHelper.getAsFloat(s, "multiplier", 2f);
            d = GsonHelper.getAsInt(s, "duration_ticks", 100);
            c = GsonHelper.getAsInt(s, "cooldown_ticks", 200);
        } catch (final RuntimeException e) {
            return DataResult.error(() -> e.getMessage());
        }
        if (m < 1 || m > 64) return DataResult.error(() -> "multiplier: 1 to 64, not " + m);
        if (d < 1 || c < 0) return DataResult.error(() -> "duration_ticks at least 1, cooldown_ticks at least 0");
        return DataResult.success(new Settings(m, d, c));
    }

    @Override
    public ActivationResult activated(final ActivationRequest<Settings> a) {
        final Settings s = a.knack().settings();
        return switch (a.runs().start(OptionalLong.of(s.durationTicks()))) {
            case RunStart.Started st -> {
                // the cooldown from now, over the stated duration: it survives death
                KnackApi.running().startCooldown(a.player(), a.knack().id(), s.durationTicks() + s.cooldownTicks());
                KnackApi.knacks().playSound(a.player(), a.knack().knack(), "start");
                yield new ActivationResult.Started(Optional.of(st.run()));
            }
            case RunStart.AlreadyRunning ar -> new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());
        };
    }

    /** speeding() is Knack's asymmetric answer: the client stops first, and the player gets the stated duration. */
    @Override
    public float breakSpeed(final BreakSpeedQuery<Settings> q) {
        return q.view().speeding() ? q.speed() * q.knack().settings().multiplier() : q.speed();
    }

    @Override
    public double charge(final ChargeQuery<Settings> c) {
        final KnackView v = KnackApi.running().view(c.player(), c.knack().id());
        return v.timeLeft().isPresent() ? Math.max(0, (double) v.timeLeft().getAsLong() / c.knack().settings().durationTicks()) : 0;
    }

    /** RAN_OUT comes a margin after the stated end; the server plays "end" only for the other reasons. */
    @Override
    public void ended(final KnackEnd<Settings> e) {
        if (e.reason() != KnackEndReason.RAN_OUT) KnackApi.knacks().playSound(e.player(), e.knack(), "end");
    }
}
