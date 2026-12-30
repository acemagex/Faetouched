package dev.acemagex.knack.run;

import dev.acemagex.knack.data.Definitions;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * When Knack clears a knack's data, and when it drops what it noted (suite/knack/docs/behaviours.md, the lifecycle table).
 * Cooldowns are kept through all of it; runs are Heddle's to end.
 */
public final class Lifecycle {

    private final RunningImpl running;
    private final Definitions definitions;
    private final Predicate<ServerPlayer> real;

    /** @param real whether a player counts (never a stand-in, but under the test switch) */
    public Lifecycle(final RunningImpl running, final Definitions definitions, final Predicate<ServerPlayer> real) {
        this.running = running;
        this.definitions = definitions;
        this.real = real;
    }

    /**
     * Registers on the NeoForge bus. Death and the game mode at the lowest priority, not cancelled, after Heddle's own ends
     * (Heddle registered its listeners first: Knack is constructed after it, ordering AFTER in its mods.toml). The reload's
     * sync at LOW, after Heddle's (normal priority) has ended the runs, so the previous set was there to tell them.
     */
    public void register(final IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && real.test(p)) clear(p);
        });
        bus.addListener(EventPriority.LOWEST, false, PlayerEvent.PlayerChangeGameModeEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && real.test(p) && e.getNewGameMode() != GameType.SURVIVAL) clear(p);
        });
        // a change the game makes with no event (ServerPlayerGameMode.changeGameModeForPlayer): once a second
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL && real.test(p)) clear(p);
        });
        bus.addListener(EventPriority.LOW, false, OnDatapackSyncEvent.class, e -> {
            if (e.getPlayer() != null) return; // a join, not a reload
            for (final ServerPlayer p : e.getPlayerList().getPlayers()) {
                final long clock = running.clock(p);
                if (running.stateData().get(p).holdsData()) running.stateData().update(p, s -> s.fallAll(clock));
            }
            definitions.dropPrevious();
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> running.forget(e.getEntity().getUUID()));
        bus.addListener(ServerStoppedEvent.class, e -> {
            running.forgetAll();
            definitions.serverStopped(); // one world's set is never the next world's fallback
        });
    }

    /** Every knack's data cleared at once, cooldowns kept; written only when there is data to clear. */
    private void clear(final ServerPlayer p) {
        if (running.stateData().get(p).holdsData()) running.stateData().update(p, KnackState::clearData);
    }
}
