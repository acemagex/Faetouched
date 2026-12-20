package dev.acemagex.knack.behaviour.ramp;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.ChargeQuery;
import dev.acemagex.knack.api.CostWhen;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackCostRefused;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.RegisterKnackEvent;
import dev.acemagex.knack.api.SettingsRead;
import dev.acemagex.knack.behaviour.shared.Fields;
import dev.acemagex.knack.behaviour.speed.SpeedModifiers;
import dev.acemagex.knack.behaviour.speed.SpeedSource;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code knack:ramp}, speed that builds (the pack's Momentum): a break-speed multiplier that rises in steps with the
 * ticks the player spends mining a block with a tool that carries it (and by a bonus at each block finished, B-181),
 * holds while they are not mining, and falls back to 1 after a grace window without mining. Never
 * activated. The speed reaches the client as Knack's attribute modifier ({@link SpeedModifiers}); a step down is a fall
 * ({@code fallData}), so the client falls first and the server a margin later (behaviours-plan-0.2.md, section 2).
 * Page: suite/knack/docs/ramp.md.
 */
public final class Ramp implements KnackBehaviour<Ramp.Settings>, SpeedSource<Ramp.Settings> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("knack", "ramp");
    public static final Ramp INSTANCE = new Ramp();
    /** The key of the step in the knack's data. */
    public static final String STEP = "step";
    /** The knack's synced data beside the step: the HUD bar's filled pixels, 0 to {@link #BAR_PIXELS}, absent for 0. */
    public static final String BAR = "bar";
    /** The HUD bar's width in GUI pixels, and so the finest the bar is sent. */
    public static final int BAR_PIXELS = 32;

    /**
     * max: the top multiplier; rampTicks: ticks of mining from 1 to the top; graceTicks: ticks without mining before the
     * streak ends; step: the size of each rise; wornMax: the cap while the per-block cost would break the tool;
     * blockBonus: ticks of mining added for each block finished.
     */
    public record Settings(double max, int rampTicks, int graceTicks, double step, double wornMax, int blockBonus) { }

    static final Set<String> KEYS = Set.of("max_multiplier", "ramp_ticks", "grace_ticks", "step", "worn_max_multiplier",
            "block_bonus_ticks");

    private Ramp() {
    }

    public static void register(final RegisterKnackEvent e) {
        e.behaviour(ID, INSTANCE);
        RampMining.register();
        SpeedModifiers.register(RampMining::tick);
    }

    @Override
    public BehaviourSpec spec() {
        return BehaviourSpec.builder(ActivationKind.NONE).costs(Set.of(CostWhen.BLOCK))
                .sounds(Set.of("full")).cues(Set.of("meter", "meter_full")).build();
    }

    @Override
    public DataResult<Settings> settings(final SettingsRead read) {
        return read(read.settings());
    }

    /** Reads the settings object (both sides, the same answer). */
    public static DataResult<Settings> read(final JsonObject o) {
        try {
            final Fields f = new Fields(o, KEYS);
            final double max = f.number("max_multiplier", 2.5, 1, false, 64);
            final int ramp = f.whole("ramp_ticks", 120, 1, 72000);
            final int grace = f.whole("grace_ticks", 20, 7, 1200);
            // the default follows the top, so a low top left without a step is not refused for the default's sake
            final double step = f.number("step", Math.min(0.25, max - 1), 0, false, max - 1);
            final double worn = f.number("worn_max_multiplier", Math.min(2.0, max), 1, true, max);
            final int bonus = f.whole("block_bonus_ticks", 0, 0, 72000);
            return DataResult.success(new Settings(max, ramp, grace, step, worn, bonus));
        } catch (final Fields.Refused e) {
            return DataResult.error(e::getMessage);
        }
    }

    /**
     * The multiplier after {@code elapsed} ticks of mining in a streak: from 1, rising by whole steps along the line to the top at
     * {@code rampTicks}, the top exactly from then on (even when the top is not a whole number of steps above 1).
     */
    public static double stepAt(final Settings s, final long elapsed) {
        if (elapsed >= s.rampTicks()) return s.max();
        if (elapsed <= 0) return 1;
        final double raw = (double) elapsed / s.rampTicks() * (s.max() - 1);
        final double steps = Math.floor(raw / s.step() + 1e-9);
        return Math.min(s.max(), 1 + steps * s.step());
    }

    /**
     * The bar's pixels for a point on the streak's straight line (a multiplier from 1, empty, to the top): rounded, at
     * least 1 once anything is built. The HUD draws this many, so the server sends nothing finer.
     */
    static int barPixels(final Settings s, final double line) {
        final double share = (line - 1) / (s.max() - 1);
        if (!(share > 0)) return 0;
        return (int) Math.max(1, Math.min(BAR_PIXELS, Math.round(share * BAR_PIXELS)));
    }

    /** The bar as either side holds it in the knack's data (0 when none). */
    public static int barOf(final KnackView view) {
        return Math.max(0, Math.min(BAR_PIXELS, view.data().getInt(BAR)));
    }

    /** The step as either side holds it in the knack's data (1 when none). */
    public static double stepOf(final KnackView view) {
        final double v = view.data().getDouble(STEP);
        return v > 1 && Double.isFinite(v) ? v : 1;
    }

    /** The modifier reads the step this side holds: the server's keeps a fall for the margin, a client's falls at once. */
    @Override
    public double multiplier(final Settings settings, final KnackView view) {
        return Math.min(settings.max(), stepOf(view));
    }

    /** knack:charge: the server's step, at least 1 (Momentum's per-block cost reads it). */
    @Override
    public double charge(final ChargeQuery<Settings> c) {
        return stepOf(KnackApi.running().view(c.player(), c.knack().id()));
    }

    /** The per-block cost would break the tool: hold the streak at worn_max_multiplier until the tool is repaired or a
     *  fresher one is held; it outlives a streak's lapse and goes with the bookkeeping (RampMining.Streak.cap). */
    @Override
    public void costRefused(final KnackCostRefused<Settings> refused) {
        RampMining.cap(refused.player(), refused.knack().id(), refused.carried().stack());
    }
}
