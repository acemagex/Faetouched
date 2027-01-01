package net.faetouched.faults;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The server row of {@code flight_speed_limit} (tools/fixes-server.js): a real {@link ServerPlayer} on a connection that goes nowhere,
 * who joins as any does and writes down what Faetouched Fixes sends them. {@code guest heard} prints the last of it since last asked,
 * and {@code guest writes} changes a line of the settings file as somebody with an editor would.
 *
 * <p>{@code guest early} is for {@code fabric_early_packets}: the guest sends the roll of Do a Barrel Roll before that mod's server
 * half listens, and is then still there or put out.
 */
final class Guest {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");
    private static final Path SETTINGS = Path.of("config/faetouched_fixes-server.toml");

    private static EmbeddedChannel channel;
    private static ServerPlayer guest;

    private Guest() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("guest")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("join").executes(c -> join(c.getSource())))
                .then(Commands.literal("heard").executes(c -> heard()))
                .then(Commands.literal("early").executes(c -> early()))
                .then(Commands.literal("writes").then(Commands.argument("key", StringArgumentType.word())
                        .then(Commands.argument("value", StringArgumentType.word())
                                .executes(c -> writes(StringArgumentType.getString(c, "key"), StringArgumentType.getString(c, "value")))))));
    }

    static int join(CommandSourceStack source) {
        final MinecraftServer server = source.getServer();
        final GameProfile profile = new GameProfile(new UUID(0, 1), "Guest");
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        final ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        guest = player;
        return heard();
    }

    private static int heard() {
        CustomPacketPayload last = null;
        for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) {
            if (m instanceof ClientboundCustomPayloadPacket c && c.payload().type().id().getNamespace().equals("faetouched_fixes")) last = c.payload();
        }
        LOG.info("[guest] heard {}", last == null ? "nothing" : last);
        return 1;
    }

    private static int early() {
        try {
            final CustomPacketPayload roll = (CustomPacketPayload) Class.forName("nl.enjarai.doabarrelroll.net.packet.RollSyncC2SPacket")
                    .getConstructor(boolean.class, float.class).newInstance(false, 0F);
            final ServerCommonPacketListener listener = guest.connection;
            channel.releaseOutbound();
            // a real player's game has named the channel while it joined. Without that the game refuses in its first place, which is guarded
            final ResourceLocation id = roll.type().id();
            ChannelAttributes.setPayloadSetup(listener.getConnection(), new NetworkPayloadSetup(Map.of(ConnectionProtocol.PLAY, Map.of(id, new NetworkChannel(id, "1")))));
            NetworkRegistry.handleModdedPayload(listener, new ServerboundCustomPayloadPacket(roll));
            channel.runPendingTasks();
            String put = null;
            for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) {
                if (m instanceof ClientboundDisconnectPacket d) put = d.reason().getString();
            }
            LOG.info("[guest] early: {}", put == null && channel.isOpen() ? "still there" : "put out: " + put);
            return 1;
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.error("[guest] FAIL", e);
            return 0;
        }
    }

    private static int writes(String key, String value) {
        try {
            final String text = Files.readString(SETTINGS);
            final String changed = text.replaceFirst("(?m)^(\\s*" + key + " = ).*$", "$1" + value);
            if (changed.equals(text)) throw new IllegalStateException("no other " + key + " to write");
            Files.writeString(SETTINGS, changed);
            LOG.info("[guest] wrote {} = {}", key, value);
            return 1;
        } catch (IOException | IllegalStateException e) {
            LOG.error("[guest] FAIL {}", e.toString());
            return 0;
        }
    }
}
