package net.faetouched.fixes.fix.citadel;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Fix {@code citadel_tick_rate}. Citadel 2.7.1's {@code CitadelEvents.onServerTick} (a
 * {@code ServerTickEvent.Pre} handler) asks its {@code ServerTickRateTracker} for the server's tick
 * length on every tick. With no global tick-rate modifier active the answer is 50 ms, and it calls
 * {@code ModifiableTickRateServer.resetGlobalTickLengthMs()}, which its {@code MinecraftServerMixin}
 * turns into {@code ServerTickRateManager.setTickRate(20)} (or the rate it saw before its first own
 * change): so the game's own {@code /tick rate} is undone on the next tick, and a tick-state packet
 * goes to every player on every tick. With a global modifier active it calls
 * {@code setGlobalTickLengthMs(ms)}, which sets {@code 1000 / ms} again on every tick.
 *
 * <p>This gate lets those calls through only when they change something Citadel owns: a reset only
 * after Citadel itself set a rate (its modifier ended), and a set only when the length differs from
 * the one it last set, or the server no longer holds the rate Citadel set (a {@code /tick rate}
 * during Citadel's modifier is overruled, as before). One gate per server; the map holds servers
 * weakly, so a closed single-player world's server is not kept.
 */
public final class CitadelTickRateGate {

    /** No rate of Citadel's in force: the game's own rate stands. */
    public static final long NONE = -1L;

    private static final Map<Object, CitadelTickRateGate> BY_SERVER = new WeakHashMap<>();

    private long applied = NONE;

    /** The gate for one server (the object Citadel calls, which is the {@code MinecraftServer}). */
    public static synchronized CitadelTickRateGate of(Object server) {
        return BY_SERVER.computeIfAbsent(server, s -> new CitadelTickRateGate());
    }

    /** Citadel asks to put the rate back. True only when a rate of its own is in force. */
    public boolean allowReset() {
        final boolean allow = applied != NONE;
        applied = NONE;
        return allow;
    }

    /**
     * Citadel asks for {@code msPerTick} under a global modifier. True when that is a new length,
     * or when the server's rate is no longer the one Citadel sets for it.
     */
    public boolean allowSet(long msPerTick, float currentRate) {
        final boolean allow = applied != msPerTick || Float.compare(currentRate, rateFor(msPerTick)) != 0;
        applied = msPerTick;
        return allow;
    }

    /**
     * The rate the server holds after Citadel's {@code setGlobalTickLengthMs}: its own expression,
     * {@code 1000.0F / ms}, clamped at 1 as vanilla's {@code TickRateManager.setTickRate} stores it, so a
     * length over 1000 ms is not set again on every tick.
     */
    public static float rateFor(long msPerTick) {
        return Math.max(1000.0F / msPerTick, 1.0F);
    }
}
