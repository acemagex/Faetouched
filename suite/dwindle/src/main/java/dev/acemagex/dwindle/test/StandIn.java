package dev.acemagex.dwindle.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A player with no client, as the game's own test helper makes one: a real {@link ServerPlayer} that joins, rides, is saved, dies and
 * leaves as any does, on a connection that goes nowhere. NeoForge's {@code FakePlayer} does none of that. Cantrip's rows use the same.
 * Test only.
 */
final class StandIn {

    private final GameProfile profile;
    private final EmbeddedChannel channel;
    /** Messages of the mods that were sent and not yet asked for. */
    private final List<CustomPacketPayload> heard = new ArrayList<>();
    private int damages;
    private int told;
    private ServerPlayer player;

    private StandIn(final GameProfile profile, final ServerPlayer player, final EmbeddedChannel channel) {
        this.profile = profile;
        this.player = player;
        this.channel = channel;
    }

    /** Joins as a player of this name does, in survival; one who was here before is as the save has them. */
    static StandIn join(final MinecraftServer server, final String name) {
        final GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("dwindle-test-" + name).getBytes(StandardCharsets.UTF_8)), name);
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        final ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return new StandIn(profile, player, channel);
    }

    ServerPlayer player() {
        return player;
    }

    /** The half of a player's tick that its connection does. It also puts them back to where the tick began, as it does with everybody. */
    void tick() {
        if (player.isRemoved()) return;
        player.connection.tick();
        hears();
    }

    /** Takes what was sent. Who doesn't answer the server's sign of life is thrown out after half a minute. */
    private void hears() {
        for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) {
            if (m instanceof ClientboundCustomPayloadPacket c) heard.add(c.payload());
            else if (m instanceof ClientboundDamageEventPacket d && d.entityId() == player.getId()) damages++;
            else if (m instanceof ClientboundSystemChatPacket says && says.overlay()) told++;
            else if (m instanceof ClientboundKeepAlivePacket alive) player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(alive.getId()));
        }
    }

    void leave() {
        if (player.server.getPlayerList().getPlayer(profile.getId()) == player) player.server.getPlayerList().remove(player);
    }

    /** Presses the button after a death, or walks out of the End: the game gives them a new body. */
    void wakes(final boolean fromTheEnd) {
        player.connection.player = player.server.getPlayerList().respawn(player, fromTheEnd, fromTheEnd ? Entity.RemovalReason.CHANGED_DIMENSION : Entity.RemovalReason.KILLED);
        player = player.connection.player;
    }

    /** How often they were told of a hit on themselves since last asked: that is what tilts the view and sounds. */
    int damages() {
        hears();
        final int all = damages;
        damages = 0;
        return all;
    }

    /** How often words were shown above their hotbar since last asked. */
    int told() {
        hears();
        final int all = told;
        told = 0;
        return all;
    }

    /** The last message of a kind that was sent since last asked, or null; all others are let go. */
    <T extends CustomPacketPayload> T last(final Class<T> kind) {
        hears();
        T last = null;
        for (final CustomPacketPayload m : heard) if (kind.isInstance(m)) last = kind.cast(m);
        heard.clear();
        return last;
    }
}
