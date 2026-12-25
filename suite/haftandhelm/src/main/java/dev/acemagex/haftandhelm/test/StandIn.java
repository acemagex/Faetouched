package dev.acemagex.haftandhelm.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A player who joins with no client, as the game's own test helper makes one, for the rows NeoForge's {@code FakePlayer} is no
 * good for: it never ticks, so it holds no use down and takes nothing from its tool's attributes, and it is never saved.
 */
final class StandIn {

    ServerPlayer player;
    private EmbeddedChannel channel;

    private StandIn(final ServerPlayer player, final EmbeddedChannel channel) {
        this.player = player;
        this.channel = channel;
    }

    /** One who has joined now: with what their file says, but nothing in their pack. */
    static StandIn join(final ServerLevel level, final String name, final double x, final double y, final double z) {
        final GameProfile who = new GameProfile(UUID.nameUUIDFromBytes(("haft-test-" + name).getBytes(StandardCharsets.UTF_8)), name);
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(who, false);
        final ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setNoGravity(true);
        p.teleportTo(level, x, y, z, 0, 0);
        return new StandIn(p, channel);
    }

    void tick(final int times) {
        for (int i = 0; i < times; i++) {
            while (channel.readOutbound() != null) { }                                    // what it is sent goes nowhere
            player.doTick();
        }
    }

    /** Past the three seconds in which the game lets nothing hurt one who has just joined, and with what they wear counted, but not worn by a second gone by. */
    void settles() {
        for (int i = 0; i < 60; i++) player.tick();
        player.tickCount = 1;                                                              // the level counts, not the player: it stands at 0, as at each full second
        tick(1);
    }

    /** The next look at what they have lying on benches, and one at which they are told of no room. */
    void looks() {
        player.tickCount = 99;
        player.tickCount++;                                                                // the level counts, not the player
        tick(1);
    }

    /** The first words of a line in the tooltip's dark grey, which is lost over the world. */
    static Optional<String> dark(final Component line) {
        return line.visit((style, text) -> TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY).equals(style.getColor()) ? Optional.of(text) : Optional.empty(), Style.EMPTY);
    }

    /** The lines shown over the hotbar since the last time, and of one that is not to be read there, that it is not. */
    List<String> told() {
        final List<String> out = new ArrayList<>();
        for (Object sent = channel.readOutbound(); sent != null; sent = channel.readOutbound()) {
            if (sent instanceof ClientboundSystemChatPacket line && line.overlay()) out.add((dark(line.content()).isPresent() ? "in the dark: " : "") + line.content().getString());
        }
        return out;
    }

    /** Leaves and joins again: what is not in their file is gone. */
    void rejoin() {
        leave();
        back();
    }

    /** Joins again after {@link #leave}. */
    void back() {
        final ServerPlayer before = player;
        final StandIn anew = join(before.serverLevel(), before.getGameProfile().getName(), before.getX(), before.getY(), before.getZ());
        player = anew.player;
        channel = anew.channel;
    }

    /** Dies, and what they carry falls. */
    void dies() {
        player.setHealth(0);
        player.die(player.damageSources().generic());
    }

    /** Comes back after {@link #dies}. */
    void comesBack() {
        player = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
    }

    /** What the player's file on the disk says now. */
    CompoundTag file() {
        final File file = player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat").toFile();
        try {
            return Files.exists(file.toPath()) ? NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap()) : new CompoundTag();
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }

    void leave() {
        player.server.getPlayerList().remove(player);
    }
}
