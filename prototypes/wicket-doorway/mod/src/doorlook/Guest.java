package doorlook;

import com.mojang.authlib.GameProfile;
import dev.acemagex.wicket.others.DoorSeen;
import dev.acemagex.wicket.others.Doors;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Somebody else on a server, without a game of their own: a real player on a connection that goes nowhere. What they are sent can be read. */
final class Guest {
    final ServerPlayer player;
    private final EmbeddedChannel channel;

    private Guest(ServerPlayer player, EmbeddedChannel channel) {
        this.player = player;
        this.channel = channel;
    }

    /** On the server's own thread. Without Wicket they know every message but Wicket's. */
    static Guest join(MinecraftServer server, String name, boolean wicket) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("doorlook-" + name).getBytes(StandardCharsets.UTF_8)), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        if (!wicket) {
            Map<ConnectionProtocol, Map<ResourceLocation, NetworkChannel>> known = new HashMap<>();
            ChannelAttributes.getPayloadSetup(connection).channels().forEach((when, all) -> {
                Map<ResourceLocation, NetworkChannel> rest = new HashMap<>(all);
                rest.keySet().removeIf(id -> id.getNamespace().equals("wicket"));
                known.put(when, rest);
            });
            ChannelAttributes.setPayloadSetup(connection, new NetworkPayloadSetup(known));
        }
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        return new Guest(player, channel);
    }

    void stands(Vec3 at, float yaw) {
        player.moveTo(at.x, at.y, at.z, yaw, 0);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
    }

    /** As if their game had said so when it was asked. They never were: that is done before there is a player, and only a real line has it. */
    void comesByDoor() {
        try {
            Method came = Doors.class.getDeclaredMethod("came", ServerPlayer.class);
            came.setAccessible(true);
            came.invoke(null, player);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** What they were told of doors since last asked. */
    List<DoorSeen> heard() {
        List<DoorSeen> l = new ArrayList<>();
        for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) {
            if (m instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof DoorSeen seen) l.add(seen);
        }
        return l;
    }

    boolean isThere() { return player.server.getPlayerList().getPlayer(player.getUUID()) == player; }
    void leave() { player.server.getPlayerList().remove(player); }
}
