package dev.acemagex.knack.behaviour.ramp;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.knack.behaviour.shared.Players;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The ramp's mining, as the server sees it, and its step. Server-only bookkeeping in a map keyed by the player's UUID
 * (never saved, cleared at logout, death and server stop): a streak per player and knack. NeoForge alone says when a
 * player mines: {@code LeftClickBlock} START (not cancelled: a timed input that suppresses mining cancels it) on a block that can
 * be broken begins it, STOP and ABORT end it (the client sends ABORT when the button is let go or the aim leaves the
 * block), and a break ends it too. A streak counts only the ticks between, so it holds while the player is not mining.
 * The game pauses about 6 ticks between blocks without telling the server: the pause is counted when the next block
 * starts soon after one was finished ({@link #BREAK_PAUSE_TICKS}), and the grace window (at least 7 ticks) covers it.
 * A screen the player opens by no key of the game's own handling (Escape, a menu the server opens, many a mod's screen)
 * leaves the client silent, with no ABORT (Minecraft handles no keys then), so between a START and its end a tick counts
 * only while the player still swings, as the client does on every tick of mining (0.4.3).
 */
public final class RampMining {

    /** A START this many ticks at most after a finished block follows it with the button held: the ticks between count. */
    public static final int BREAK_PAUSE_TICKS = 10;
    /** This many ticks without a swing and the player is not mining, whatever the client last said. */
    public static final int SWING_TICKS = 5;
    /** Asked of the game's attack strength this far back, it is still 0 while the last swing is at most SWING_TICKS ago. */
    static final float SWING_LOOK = -(SWING_TICKS + 0.5f);

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final Map<UUID, Map<ResourceLocation, Streak>> STREAKS = new ConcurrentHashMap<>();

    private RampMining() {
    }

    /** One streak of mining with a tool that carries one ramp knack. Plain state, tested without a game. */
    public static final class Streak {
        boolean running;
        /** Ticks spent mining in this streak, the bonuses of finished blocks added: what the step is read from. */
        long built;
        long lastMined;
        /** When the block being mined was finished, until the next one begins (-1: none). */
        long brokeAt = -1;
        boolean destroying;
        boolean capped;
        int cappedAtRemaining;
        double written = 1;
        int writtenBar;
        /** The block the player began and has not finished (null: none). */
        BlockPos mining;

        /** A moment of mining: starts the streak if none runs, and counts one tick at most for each tick of the clock. */
        public void mined(final long clock) {
            if (!running) {
                running = true;
                built = 0;
            } else if (clock > lastMined) {
                built++;
            }
            lastMined = clock;
        }

        /** A block that takes time, begun. */
        public void began(final long clock, final BlockPos at) {
            began(clock, at, false);
        }

        /**
         * A block begun: mining from now on. One begun soon after a finished one counts the game's pause between them. One
         * broken at once (atOnce) is this tick alone: the client says nothing more of it, and if the server refuses the
         * break (a protected place, a cancelled BreakEvent), no event ends it either.
         */
        public void began(final long clock, final BlockPos at, final boolean atOnce) {
            if (running && brokeAt >= 0 && clock - brokeAt > 1 && clock - brokeAt <= BREAK_PAUSE_TICKS) {
                built += clock - brokeAt - 1;
            }
            brokeAt = -1;
            destroying = !atOnce;
            mining = at == null ? null : at.immutable();
            mined(clock);
        }

        /** A tick with a block under way: mining only while the player swings at it. */
        public void under(final long clock, final boolean swinging) {
            if (destroying && swinging) mined(clock);
        }

        /** STOP (the block is done: that tick counts) or ABORT (let go, or looked away: it does not). */
        public void stopped(final long clock, final boolean finished) {
            // with no block under way (bedrock's, whose START is refused) it is no mining, and keeps no grace alive
            if (!destroying) return;
            destroying = false;
            if (!running) return;
            if (finished) mined(clock);
            else if (clock - lastMined <= 1) lastMined = clock; // not after a silence: the grace runs since its beginning
        }

        /** A finished block's bonus, in ticks of mining. */
        public void bonus(final long clock, final int ticks) {
            mined(clock);
            built += ticks;
        }

        /**
         * A block broken: a moment of mining, and, when it is the block the player began, its end and its bonus. A block
         * broken at once sends START and no STOP or ABORT (the client sends either only for a block it took time over), so
         * without this the streak would go on "mining" forever and rise with nothing mined. Another block broken meanwhile
         * (by a script, or a tool that breaks several) earns no bonus and does not end the one under way.
         */
        public void broke(final long clock, final BlockPos at, final int bonusTicks) {
            mined(clock);
            if (mining != null && mining.equals(at)) {
                built += bonusTicks;
                brokeAt = clock;
                mining = null;
                destroying = false;
            } else if (mining == null || at == null) {
                destroying = false;
            }
        }

        public boolean destroying() {
            return destroying;
        }

        /** Whether a running streak has gone more than graceTicks without mining. */
        public boolean lapsed(final long clock, final int graceTicks) {
            return running && clock - lastMined > graceTicks;
        }

        /** The bar's pixels now: how far the ticks mined have got, held at the worn tool's step while capped. */
        public int bar(final Ramp.Settings s) {
            if (!running) return 0;
            final double line = Math.min(s.max(), 1 + (double) built / s.rampTicks() * (s.max() - 1));
            return Ramp.barPixels(s, capped ? Math.min(line, s.wornMax()) : line);
        }

        /** The step the streak gives now: 1 with no streak; capped at worn_max_multiplier while capped. */
        public double target(final Ramp.Settings s) {
            if (!running) return 1;
            final double v = Ramp.stepAt(s, built);
            return capped ? Math.min(v, s.wornMax()) : v;
        }

        /**
         * Ends the streak. The cap stays: a new streak on the same worn tool would otherwise climb past
         * worn_max_multiplier and mine one fast block unpaid before the cost is refused again (the sketch keeps the cap
         * beyond a streak). It lifts only through {@link #heldRemaining}, or with the bookkeeping (a death, a reload,
         * leaving survival, a logout).
         */
        public void reset() {
            running = false;
            built = 0;
            brokeAt = -1;
            destroying = false;
            mining = null;
        }

        /**
         * The grace ran out: the streak ends. A block still under way stays so (the client went quiet over it, for a
         * screen or a gap in the connection), and swings at it begin the next streak.
         */
        public void lapse() {
            final boolean under = destroying;
            final BlockPos at = mining;
            reset();
            destroying = under;
            mining = under ? at : null;
        }

        public boolean running() {
            return running;
        }

        /**
         * The per-block cost would have broken the tool, which had this many points left: hold the step at
         * worn_max_multiplier. A cost asked again while capped would read the capped step (Momentum's is 0 at 2 or
         * below), so the cap lifts only when the held tool has more points left than then (a repair, a fresher tool).
         * It outlives a streak's lapse, and goes with the bookkeeping (a death, a reload, leaving survival, a logout).
         */
        public void cap(final int remaining) {
            capped = true;
            cappedAtRemaining = remaining;
        }

        /** Lifts the cap when the held tool has more points left than when the cap began. */
        public void heldRemaining(final int remaining) {
            if (capped && remaining > cappedAtRemaining) capped = false;
        }

        public boolean capped() {
            return capped;
        }
    }

    public static void register() {
        if (!REGISTERED.compareAndSet(false, true)) return;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerInteractEvent.LeftClickBlock.class, RampMining::onLeftClick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, RampMining::onBreak);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> STREAKS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) STREAKS.remove(p.getUUID());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> STREAKS.clear());
        // a /reload clears every knack's data (as a fall): forget every streak, so a rise inside the reload's margin
        // cannot write an old streak's step back over it (a join posts the same event with its player: not a reload)
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, e -> {
            if (e.getPlayer() == null) STREAKS.clear();
        });
    }

    /**
     * Whether a player swung in the last {@link #SWING_TICKS} ticks. The game counts the ticks since a swing and gives them
     * out as the attack's strength, a part of the attack's delay held between 0 and 1: strengthThen is that strength
     * {@link #SWING_LOOK} ticks from now. With no delay to be a part of (an attack speed of 0) the arm tells.
     */
    static boolean swungLately(final float strengthThen, final float delay, final boolean arm) {
        return Float.isFinite(delay) ? strengthThen <= 0 : arm;
    }

    private static boolean counts(final ServerPlayer p) {
        return Players.actsFor(p);
    }

    private static Map<ResourceLocation, Streak> of(final ServerPlayer p) {
        return STREAKS.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
    }

    private static void onLeftClick(final PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !counts(p)) return;
        final List<KnackContext<Ramp.Settings>> held = KnackApi.knacks().held(p, Ramp.INSTANCE);
        if (held.isEmpty()) return;
        final long clock = HeddleApi.activities().clock(p);
        final boolean start = e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START;
        // the event comes before the server looks at the reach: a block too far off is refused, and its chunk not asked for
        if (start && !p.canInteractWithBlock(e.getPos(), 1)) return;
        // a block that cannot be broken (bedrock) is not mined, however long the button is held on it
        final BlockState block = start ? e.getLevel().getBlockState(e.getPos()) : null;
        final boolean breakable = start && block.getDestroySpeed(e.getLevel(), e.getPos()) >= 0;
        for (final KnackContext<Ramp.Settings> k : held) {
            switch (e.getAction()) {
                case START -> {
                    if (breakable) of(p).computeIfAbsent(k.id(), x -> new Streak()).began(clock, e.getPos(), block.getDestroyProgress(p, e.getLevel(), e.getPos()) >= 1);
                }
                case STOP, ABORT -> {
                    final Streak s = of(p).get(k.id());
                    if (s != null) s.stopped(clock, e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.STOP);
                }
                default -> { }
            }
        }
    }

    private static void onBreak(final BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !counts(p)) return;
        final long clock = HeddleApi.activities().clock(p);
        for (final KnackContext<Ramp.Settings> k : KnackApi.knacks().held(p, Ramp.INSTANCE)) {
            of(p).computeIfAbsent(k.id(), x -> new Streak()).broke(clock, e.getPos(), k.knack().settings().blockBonus());
        }
    }

    /** Ramp.costRefused: hold the streak at worn_max_multiplier until the held tool has more points left than now. */
    static void cap(final ServerPlayer p, final ResourceLocation knack, final ItemStack tool) {
        of(p).computeIfAbsent(knack, x -> new Streak()).cap(remaining(tool));
    }

    /** The points a tool has left before it breaks (a tool that takes no damage: as many as an int holds). */
    static int remaining(final ItemStack tool) {
        return tool.isDamageableItem() ? tool.getMaxDamage() - tool.getDamageValue() : Integer.MAX_VALUE;
    }

    /** The streak of a player and knack, for tests and commands; empty when none. */
    public static Optional<Streak> streak(final ServerPlayer p, final ResourceLocation knack) {
        final Map<ResourceLocation, Streak> m = STREAKS.get(p.getUUID());
        return m == null ? Optional.empty() : Optional.ofNullable(m.get(knack));
    }

    /**
     * Each tick of a player, before the modifiers are brought in line: every streak's step, written as a rise or a fall.
     *
     * @param carried every knack the held stack carries, whatever its behaviour
     */
    @SuppressWarnings("unchecked")
    static void tick(final ServerPlayer p, final List<KnackContext<?>> carried) {
        if (!counts(p)) {
            STREAKS.remove(p.getUUID());
            return;
        }
        Map<ResourceLocation, Streak> mine = STREAKS.get(p.getUUID());
        if (carried.isEmpty() && (mine == null || mine.isEmpty())) return; // most players, every tick
        final Map<ResourceLocation, KnackContext<Ramp.Settings>> held = new HashMap<>();
        for (final KnackContext<?> k : carried) if (k.knack().behaviour() == Ramp.INSTANCE) held.put(k.id(), (KnackContext<Ramp.Settings>) k);
        // a step in the knack's data with no streak behind it (kept through a logout, a server restart or a reload's
        // margin): an ended streak that has written it, so it falls to 1 now (no mining since)
        for (final ResourceLocation id : held.keySet()) {
            if ((mine == null || !mine.containsKey(id)) && leftover(KnackApi.running().view(p, id))) {
                if (mine == null) mine = of(p);
                final Streak orphan = new Streak();
                orphan.written = Ramp.stepOf(KnackApi.running().view(p, id));
                orphan.writtenBar = Ramp.barOf(KnackApi.running().view(p, id));
                mine.put(id, orphan);
            }
        }
        if (mine == null || mine.isEmpty()) return;
        final long clock = HeddleApi.activities().clock(p);
        for (final Map.Entry<ResourceLocation, Streak> entry : new ArrayList<>(mine.entrySet())) {
            final ResourceLocation id = entry.getKey();
            final Streak s = entry.getValue();
            final KnackContext<Ramp.Settings> ramp = held.get(id);
            final Optional<KnackDefinition<Ramp.Settings>> def = ramp != null ? Optional.of(ramp.knack())
                    : KnackApi.knacks().knack(LogicalSide.SERVER, id, Ramp.INSTANCE);
            final double now = Ramp.stepOf(KnackApi.running().view(p, id));
            final int nowBar = Ramp.barOf(KnackApi.running().view(p, id));
            if (def.isEmpty()) {
                // the knack's file is gone, or no longer a ramp: its step falls and the streak is forgotten
                if (now > 1 || nowBar > 0) write(p, id, 1, 0, now, nowBar, null);
                mine.remove(id);
                continue;
            }
            final Ramp.Settings settings = def.get().settings();
            if (ramp == null) s.destroying = false;
            s.under(clock, swungLately(p.getAttackStrengthScale(SWING_LOOK), p.getCurrentItemAttackStrengthDelay(), p.swinging));
            if (s.lapsed(clock, settings.graceTicks())) s.lapse();
            // Knack cleared the data (a death, a reload, leaving survival) while this bookkeeping survived it: the streak
            // starts again from 1, and the cap goes with the data, as those events forget it everywhere else
            if ((s.written > 1 || s.writtenBar > 0) && now <= 1 && nowBar == 0) {
                final boolean destroying = s.destroying;
                final BlockPos mining = s.mining;
                s.reset();
                s.capped = false;
                s.destroying = destroying;
                s.mining = mining;
                if (destroying) s.mined(clock);
                s.written = 1;
                s.writtenBar = 0;
            }
            if (ramp != null) ramp.carried().ifPresent(c -> s.heldRemaining(remaining(c.stack())));
            final double target = s.target(settings);
            final int bar = s.bar(settings);
            write(p, id, target, bar, now, nowBar,
                    ramp != null && target >= settings.max() - 1e-9 && now < settings.max() - 1e-9 ? def.get() : null);
            s.written = target;
            s.writtenBar = bar;
            // an ended streak is forgotten once its step has fallen, unless it holds a cap (kept for the same worn tool) or
            // its block is still under way
            if (!s.running() && target <= 1 && now <= 1 && !s.capped && !s.destroying) mine.remove(id);
        }
    }

    /** How a step and a bar reach the data: not at all, at once on both sides, or as a fall (the client first). */
    enum Write { NONE, RISE, FALL }

    /**
     * Only the step decides a fall. A bar that changes beside an unchanged step goes out at once, and both keys are
     * always written: a change of the bar alone, sent while a fall's margin holds the old step, would hand it back.
     */
    static Write how(final double target, final int bar, final double now, final int nowBar) {
        if (target < now - 1e-9) return Write.FALL;
        return target > now + 1e-9 || bar != nowBar ? Write.RISE : Write.NONE;
    }

    /** Data left behind with no streak (a logout, a restart): a step above 1, or anything in the bar. */
    static boolean leftover(final KnackView view) {
        return Ramp.stepOf(view) > 1 || Ramp.barOf(view) > 0;
    }

    /** full: the knack whose full sound this write plays. */
    private static void write(final ServerPlayer p, final ResourceLocation id, final double target, final int bar, final double now,
            final int nowBar, final KnackDefinition<?> full) {
        final Write how = how(target, bar, now, nowBar);
        if (how == Write.RISE) {
            KnackApi.running().updateData(p, id, t -> withRamp(t, target, bar));
            if (full != null && target > now + 1e-9) KnackApi.knacks().playSound(p, full, "full");
        } else if (how == Write.FALL) {
            KnackApi.running().fallData(p, id, t -> withRamp(t, target, bar));
        }
    }

    /** A step of 1 and a bar of 0 are no data, so Knack drops the entry. */
    static net.minecraft.nbt.CompoundTag withRamp(final net.minecraft.nbt.CompoundTag tag, final double step, final int bar) {
        final net.minecraft.nbt.CompoundTag c = tag.copy();
        if (step > 1) c.putDouble(Ramp.STEP, step);
        else c.remove(Ramp.STEP);
        if (bar > 0) c.putInt(Ramp.BAR, bar);
        else c.remove(Ramp.BAR);
        return c;
    }
}
