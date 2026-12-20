package dev.acemagex.knack.behaviour.strike;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TimedInput;
import dev.acemagex.heddle.api.TimedInputSpec;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.ActivationRequest;
import dev.acemagex.knack.api.ActivationResult;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.ChargeQuery;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.RegisterKnackEvent;
import dev.acemagex.knack.api.RunStart;
import dev.acemagex.knack.api.RunningKind;
import dev.acemagex.knack.api.SettingsRead;
import dev.acemagex.knack.behaviour.shared.Fields;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code knack:timed_strike}, a strike on the beat (the pack's Tempo striking): activation switches a mode on and off. While
 * it is on, a steady beat runs (Heddle's timed input, kept by the player from block to block); a fresh press of the mining
 * button inside a window breaks the block looked at at once, if the tool is the right one and the block no harder than
 * {@code max_hardness}; a press outside it flashes the block red and nothing else (Heddle judges, spends the beat and
 * sends no hit). Ordinary mining is suppressed only on blocks the strike can break. It sets no break speed. Its server
 * half is {@link StrikeHandler}; its client half draws the cue and sounds the beat (behaviours-plan-0.2.md, section 3).
 * Page: suite/knack/docs/timed-strike.md.
 */
public final class TimedStrike implements KnackBehaviour<TimedStrike.Settings> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("knack", "timed_strike");
    /** Heddle's timed input kind, and the break's cause, are the behaviour's own ID. */
    public static final ResourceLocation INPUT = ID;
    public static final TimedStrike INSTANCE = new TimedStrike();

    /** The cue colours when the knack file names none: opaque blue, gold in the window, red for a miss. */
    public static final int FADE_TO = 0xFF2050FF;
    public static final int WINDOW = 0xFFFFC000;
    public static final int MISS = 0xFFFF2020;

    /**
     * period: ticks between beats; window: ticks either side; maxHardness: the hardest block it breaks; missFlash: ticks;
     * toolGoneSeconds: how long the mode outlives every stack that carries it (0: for ever), since 0.3.2 (B-157).
     */
    public record Settings(double period, double window, float maxHardness, double missFlashTicks, int toolGoneSeconds) { }

    static final Set<String> KEYS = Set.of("period_ticks", "window_ticks", "max_hardness", "miss_flash_ticks", "tool_gone_seconds");

    private TimedStrike() {
    }

    public static void register(final RegisterKnackEvent e) {
        e.behaviour(ID, INSTANCE);
        ToolGone.register();
    }

    /** Its timed input, registered with Heddle. */
    public static void registerHeddle(final RegisterHeddleEvent e) {
        e.timedInput(INPUT, StrikeHandler.INSTANCE);
    }

    @Override
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.TOGGLE).running(RunningKind.MODE).costs(Set.of(CostWhen.STRIKE))
                .sounds(Set.of("beat", "on", "off", "strike", "miss")).cues(Set.of("fade_to", "window", "miss")).build();
    }

    @Override
    public DataResult<Settings> settings(final SettingsRead read) {
        return read(read.settings());
    }

    /** Reads the settings object (both sides, the same answer). */
    public static DataResult<Settings> read(final JsonObject o) {
        try {
            final Fields f = new Fields(o, KEYS);
            final double period = f.number("period_ticks", 8, 2, true, 200);
            // the default follows the period, so a short period left without a window is not refused for the default's sake
            final double window = f.number("window_ticks", Math.min(2, period / 4), 0, true, 100);
            if (window * 2 >= period) {
                throw new Fields.Refused("window_ticks: below half of period_ticks (" + Fields.plain(period) + "), so two windows never meet, not " + Fields.plain(window));
            }
            final double hardness = f.number("max_hardness", 5, 0, true, 1000);
            final double miss = f.number("miss_flash_ticks", 4, 0, true, 40);
            // 0 (never) by default, so a file that does not name it means what it meant before 0.3.2; the pack's Tempo names 10
            final int gone = f.whole("tool_gone_seconds", 0, 0, 600);
            return DataResult.success(new Settings(period, window, (float) hardness, miss, gone));
        } catch (final Fields.Refused e) {
            return DataResult.error(e::getMessage);
        }
    }

    /**
     * Switches the mode: off when it runs ({@code ACTIVATED_AGAIN}); else begins a mode run (Knack ends the player's other
     * unpaused mode first, R1) and its beat. A refusal passes Heddle's reason through.
     */
    @Override
    public ActivationResult activated(final ActivationRequest<Settings> a) {
        final ServerPlayer p = a.player();
        if (a.runs().current().isPresent()) {
            a.runs().stop();
            KnackApi.knacks().playSound(p, a.knack().knack(), "off");
            return new ActivationResult.Stopped();
        }
        return switch (a.runs().start(OptionalLong.empty())) {
            case RunStart.Started st -> {
                final Settings s = a.knack().settings();
                final Optional<TimedInput> in = HeddleApi.timedInputs().start(p, INPUT, st.run().activity(),
                        TimedInputSpec.of(new Beat(s.period(), s.window())).suppressMining().data(clientData(a.knack().knack())));
                if (in.isEmpty()) {
                    // Heddle refused the beat (its log says why): no mode without a beat
                    st.run().stop();
                    yield new ActivationResult.Refused(Component.translatable("knack.timed_strike.no_beat"));
                }
                KnackApi.knacks().playSound(p, a.knack().knack(), "on");
                yield new ActivationResult.Started(Optional.of(st.run()));
            }
            case RunStart.AlreadyRunning ar -> new ActivationResult.Ignored();
            case RunStart.Refused r -> new ActivationResult.Refused(r.reason());
        };
    }

    /** knack:charge: 1 while the mode runs unpaused, else 0. */
    @Override
    public double charge(final ChargeQuery<Settings> c) {
        return KnackApi.running().view(c.player(), c.knack().id()).running() ? 1 : 0;
    }

    /**
     * What the client half reads from the beat's data: the cue colours (the file's, else the defaults), the hardness limit
     * and the miss's length. Saved with the beat by Heddle, so a beat restarted at login keeps the colours it began with.
     */
    public static CompoundTag clientData(final KnackDefinition<Settings> knack) {
        final CompoundTag t = new CompoundTag();
        t.putInt("fade_to", knack.cues().getOrDefault("fade_to", FADE_TO));
        t.putInt("window", knack.cues().getOrDefault("window", WINDOW));
        t.putInt("miss", knack.cues().getOrDefault("miss", MISS));
        t.putFloat("max_hardness", knack.settings().maxHardness());
        t.putDouble("miss_flash_ticks", knack.settings().missFlashTicks());
        return t;
    }

    /**
     * Whether the strike may break a block: the held stack is the right tool for it, and its hardness is from 0 to the limit
     * (below 0 is unbreakable). The same test on both sides; the break itself asks it again (Heddle's checks).
     */
    public static boolean applies(final boolean correctTool, final float hardness, final float maxHardness) {
        return correctTool && hardness >= 0 && hardness <= maxHardness;
    }
}
