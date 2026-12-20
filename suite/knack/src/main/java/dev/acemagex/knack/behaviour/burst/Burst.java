package dev.acemagex.knack.behaviour.burst;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.ActivationRequest;
import dev.acemagex.knack.api.ActivationResult;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.ChargeQuery;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackEnd;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.RegisterKnackEvent;
import dev.acemagex.knack.api.RunStart;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.api.SettingsRead;
import dev.acemagex.knack.behaviour.shared.Fields;
import dev.acemagex.knack.behaviour.speed.SpeedModifiers;
import dev.acemagex.knack.behaviour.speed.SpeedSource;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code knack:burst}, a burst (the pack's Surge): activation starts a flat multiplier on break speed for a duration,
 * then a cooldown. The speed reaches the client as Knack's attribute modifier ({@link SpeedModifiers}), only while a stack
 * that carries the knack is held; the run belongs to the player and goes on while another tool is held. On the server the
 * speed lasts to the run's own end (the stated end plus Knack's margin), on a client to the stated end, so the client
 * stops first (behaviours-plan-0.2.md, section 2). Page: suite/knack/docs/burst.md.
 */
public final class Burst implements KnackBehaviour<Burst.Settings>, SpeedSource<Burst.Settings> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("knack", "burst");
    public static final Burst INSTANCE = new Burst();

    /** multiplier: on break speed while the run goes; durationTicks: the stated duration; cooldownTicks: after it. */
    public record Settings(double multiplier, int durationTicks, int cooldownTicks) { }

    static final Set<String> KEYS = Set.of("multiplier", "duration_ticks", "cooldown_ticks");

    private Burst() {
    }

    public static void register(final RegisterKnackEvent e) {
        e.behaviour(ID, INSTANCE);
        SpeedModifiers.register(null);
    }

    @Override
    public BehaviourSpec spec() {
        // activation only: a per-block cost refused near a tool's end would need the burst to stop speeding, which a run
        // that the player plays to its stated end cannot do without the client being faster (the plan's review)
        return BehaviourSpec.builder(ActivationKind.START).running(RunningKind.PLAIN).costs(Set.of(CostWhen.ACTIVATION))
                .sounds(Set.of("start", "end", "ready")).cues(Set.of("timer", "cooldown")).build();
    }

    @Override
    public DataResult<Settings> settings(final SettingsRead read) {
        return read(read.settings());
    }

    /** Reads the settings object (both sides, the same answer). */
    public static DataResult<Settings> read(final JsonObject o) {
        try {
            final Fields f = new Fields(o, KEYS);
            return DataResult.success(new Settings(f.number("multiplier", 8, 1, false, 64), f.whole("duration_ticks", 100, 1, 72000),
                    f.whole("cooldown_ticks", 600, 0, 72000)));
        } catch (final Fields.Refused e) {
            return DataResult.error(e::getMessage);
        }
    }

    /** Starts the run and the cooldown from now, over the stated duration (so a death mid-burst keeps it). */
    @Override
    public ActivationResult activated(final ActivationRequest<Settings> a) {
        final Settings s = a.knack().settings();
        return switch (a.runs().start(OptionalLong.of(s.durationTicks()))) {
            case RunStart.Started st -> {
                KnackApi.running().startCooldown(a.player(), a.knack().id(), (long) s.durationTicks() + s.cooldownTicks());
                KnackApi.knacks().playSound(a.player(), a.knack().knack(), "start");
                yield new ActivationResult.Started(Optional.of(st.run()));
            }
            // inside Knack's margin the HUD already shows the cooldown: a press there shows it too, as during the cooldown
            case RunStart.AlreadyRunning ar -> pastStatedEnd(ar.run().endsAt(), a.clock())
                    ? new ActivationResult.Refused(Component.translatable("knack.cooldown", a.knack().knack().name(),
                            Burst.seconds(Math.max(1, KnackApi.running().cooldownUntil(a.player(), a.knack().id()) - a.clock()))))
                    : new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());
        };
    }

    /** The multiplier while this side's view says the run speeds: the server's to its own end, a client's to the stated end. */
    @Override
    public double multiplier(final Settings settings, final KnackView view) {
        return view.speeding() ? settings.multiplier() : 1;
    }

    /** knack:charge: the share of the stated time left, from 1 at the start to 0. */
    @Override
    public double charge(final ChargeQuery<Settings> c) {
        return share(KnackApi.running().view(c.player(), c.knack().id()).timeLeft(), c.knack().settings().durationTicks());
    }

    /** The client plays "end" at the stated end; for an end before it the server plays it here. */
    @Override
    public void ended(final KnackEnd<Settings> e) {
        if (serverPlaysEnd(e.reason(), e.run().endsAt(), HeddleApi.activities().clock(e.player()))) KnackApi.knacks().playSound(e.player(), e.knack(), "end");
    }

    /**
     * Whether the server plays "end" for an end: never for RAN_OUT, and never once the stated end has passed (an end
     * inside Knack's margin: the client already played it at the stated end).
     */
    public static boolean serverPlaysEnd(final KnackEndReason reason, final OptionalLong statedEnd, final long clock) {
        if (reason == KnackEndReason.RAN_OUT) return false;
        return statedEnd.isEmpty() || clock < statedEnd.getAsLong();
    }

    /** Whether the clock has reached a run's stated end (a run with no end never has). */
    public static boolean pastStatedEnd(final OptionalLong statedEnd, final long clock) {
        return statedEnd.isPresent() && clock >= statedEnd.getAsLong();
    }

    /** Time left over the stated duration, 0 to 1; 0 with no run. */
    public static double share(final OptionalLong timeLeft, final int durationTicks) {
        if (timeLeft.isEmpty() || durationTicks <= 0) return 0;
        return Math.max(0, Math.min(1, (double) timeLeft.getAsLong() / durationTicks));
    }

    /** How much of the cooldown has passed, 0 to 1 (the cooldown's bar fills); 1 with no cooldown left. */
    public static double cooledShare(final long cooldownLeft, final int cooldownTicks) {
        if (cooldownLeft <= 0 || cooldownTicks <= 0) return 1;
        return Math.max(0, Math.min(1, 1 - (double) cooldownLeft / cooldownTicks));
    }

    /** Whole seconds shown for ticks left: rounded up, so "1s" lasts until the very end. */
    public static long seconds(final long ticks) {
        return ticks <= 0 ? 0 : (ticks + 19) / 20;
    }
}
