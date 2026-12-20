package dev.acemagex.knack.behaviour.strike;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackRun;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * B-157, the author's answer of 2026-12-12: a strike mode whose tool is gone for good ends after
 * {@code tool_gone_seconds} (0, never, by default; the pack's Tempo names 10) with nothing carrying it. Once a second on the server, for each player with a
 * run of a timed-strike knack (paused or not), the watch looks for a stack carrying that knack in any of its slots
 * ({@code Knacks.on}: active or passive, not a stored, inactive one) anywhere the player keeps things: the inventory's
 * main slots and hotbar, the armour slots, the off hand, and the stack held on the cursor in an open menu. A chest, a
 * dropped item or another player's inventory is not the player's. While none is found the watch counts on the player's
 * own clock (a logout forgets the count, which starts afresh after login); when one turns up again before the time is up the count is
 * forgotten, and the next loss starts it afresh. At the time the run ends ({@code STOPPED}: Knack's own end), with the
 * knack's {@code off} sound and a line on the action bar. Server thread. Internal.
 */
public final class ToolGone {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final int EVERY = 20;
    private static final Map<UUID, Map<ResourceLocation, Watch>> WATCHES = new ConcurrentHashMap<>();

    private ToolGone() {
    }

    /** One knack's count for one player. Plain logic, tested without a game. */
    public static final class Watch {
        private long goneSince = -1;

        /**
         * One look at the player's things: true when the mode must end now. limitTicks 0 never ends it. A clock that went
         * back (a restart's new clock) starts the count again rather than ending at once.
         */
        public boolean look(final long clock, final boolean carried, final long limitTicks) {
            if (carried || limitTicks <= 0) {
                goneSince = -1;
                return false;
            }
            if (goneSince < 0 || clock < goneSince) {
                goneSince = clock;
                return false;
            }
            return clock - goneSince >= limitTicks;
        }

        public boolean counting() {
            return goneSince >= 0;
        }
    }

    static void register() {
        if (!REGISTERED.compareAndSet(false, true)) return;
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0) tick(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> WATCHES.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> WATCHES.clear());
    }

    /** A look at one player: public for the test world, which ticks its stand-in by hand. */
    public static void tick(final ServerPlayer p) {
        final Map<ResourceLocation, Watch> mine = WATCHES.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
        final long clock = HeddleApi.activities().clock(p);
        final Map<ResourceLocation, Boolean> seen = new HashMap<>();
        for (final KnackRun run : KnackApi.running().runs(p)) {
            final Optional<KnackDefinition<TimedStrike.Settings>> def = KnackApi.knacks().knack(LogicalSide.SERVER, run.knack(), TimedStrike.INSTANCE);
            if (def.isEmpty()) continue;
            seen.put(run.knack(), Boolean.TRUE);
            final Watch w = mine.computeIfAbsent(run.knack(), k -> new Watch());
            if (w.look(clock, carried(p, run.knack()), def.get().settings().toolGoneSeconds() * 20L)) {
                mine.remove(run.knack());
                run.stop();
                KnackApi.knacks().playSound(p, def.get(), "off");
                p.displayClientMessage(Component.translatable("knack.timed_strike.tool_gone", def.get().name()), true);
            }
        }
        // a watch whose run ended some other way is forgotten
        mine.keySet().removeIf(k -> !seen.containsKey(k));
        if (mine.isEmpty()) WATCHES.remove(p.getUUID());
    }

    /** Whether any stack the player keeps carries the knack: main slots, hotbar, armour, off hand, the cursor's stack. */
    static boolean carried(final ServerPlayer p, final ResourceLocation knack) {
        final Inventory inv = p.getInventory();
        for (final ItemStack s : inv.items) if (carries(p, s, knack)) return true;
        for (final ItemStack s : inv.armor) if (carries(p, s, knack)) return true;
        for (final ItemStack s : inv.offhand) if (carries(p, s, knack)) return true;
        return carries(p, p.containerMenu.getCarried(), knack);
    }

    private static boolean carries(final ServerPlayer p, final ItemStack s, final ResourceLocation knack) {
        if (s.isEmpty()) return false;
        for (final KnackOnStack k : KnackApi.knacks().on(s, p.level())) if (k.knack().id().equals(knack)) return true;
        return false;
    }
}
