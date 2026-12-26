package dev.acemagex.instinct.world;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A player with no client, for the server rows, as the game's own test helper makes one: a real {@link ServerPlayer} that
 * logs in on a connection that goes nowhere, in survival. NeoForge's {@code FakePlayer} joins no level, so nothing would
 * sense it. No list of the server's ticks its connection: {@link #tick} does that half of a player's tick.
 */
final class StandIn {
    final ServerPlayer player;
    private final EmbeddedChannel channel;

    private StandIn(final ServerPlayer player, final EmbeddedChannel channel) {
        this.player = player;
        this.channel = channel;
    }

    /** A name holds 16 characters at most: a longer one fails as soon as any mod has it sent. */
    static StandIn join(final ServerLevel level, final String name, final double x, final double y, final double z) {
        if (name.length() > 16) throw new IllegalArgumentException("a player name of over 16 characters: " + name);
        if (!TestPack.ON) throw new IllegalStateException("the server runs without -Dinstinct.test=true");
        final GameProfile who = new GameProfile(UUID.nameUUIDFromBytes(("instinct-test-" + name).getBytes(StandardCharsets.UTF_8)), name);
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(who, false);
        final ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        if (!p.isAlive()) { // the game kept that they died in an earlier row
            p.setHealth(p.getMaxHealth());
            p.deathTime = 0;
        }
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, x, y, z, 0, 0);
        return new StandIn(p, channel);
    }

    void tick() {
        while (channel.readOutbound() != null) { } // what it is sent goes nowhere
        if (!player.isRemoved()) player.doTick();
    }

    void leave() {
        if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) player.server.getPlayerList().remove(player);
    }
}
