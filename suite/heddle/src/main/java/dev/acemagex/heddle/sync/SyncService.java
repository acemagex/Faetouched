package dev.acemagex.heddle.sync;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.SyncChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

/**
 * Sync from server to client: the registered channels, one {@code heddle:sync} payload per channel, sent to a player
 * on join and to everyone after {@code /reload} (both arrive as {@link OnDatapackSyncEvent}), and by a channel's
 * {@code push}. Heddle's own channel, {@code heddle:manifest}, goes last in each round: its arrival is the client's
 * log line that sync works.
 */
public final class SyncService {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation MANIFEST = ResourceLocation.fromNamespaceAndPath("heddle", "manifest");

    /** The manifest: the channels the server has, and the round it was sent in. */
    public record Manifest(List<ResourceLocation> channels, int round) {
        static final StreamCodec<RegistryFriendlyByteBuf, Manifest> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), Manifest::channels,
                ByteBufCodecs.VAR_INT, Manifest::round,
                Manifest::new);
    }

    private final Map<ResourceLocation, Channel<?>> channels = new LinkedHashMap<>();
    private final Set<ResourceLocation> unknownWarned = ConcurrentHashMap.newKeySet();
    private volatile boolean fixed;
    private volatile int round;
    private final Channel<Manifest> manifest;

    public SyncService() {
        manifest = new Channel<>(this, MANIFEST, Manifest.STREAM_CODEC, server -> new Manifest(List.copyOf(channels.keySet()), round));
        channels.put(MANIFEST, manifest);
        manifest.onClientUpdate(m -> LOG.info("Heddle sync: received {} channels, round {}", m.channels().size(), m.round()));
    }

    public synchronized <T> SyncChannel<T> register(final ResourceLocation id, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            final Function<MinecraftServer, T> serverValue) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(codec, "codec");
        Objects.requireNonNull(serverValue, "serverValue");
        if (fixed) throw new IllegalStateException("Heddle: sync channel " + id + " registered after RegisterHeddleEvent");
        if (channels.containsKey(id)) throw new IllegalStateException("Heddle: sync channel " + id + " is already registered");
        final Channel<T> c = new Channel<>(this, id, codec, serverValue);
        channels.put(id, c);
        return c;
    }

    public void fix() {
        fixed = true;
    }

    public List<ResourceLocation> channelIds() {
        return Collections.unmodifiableList(new ArrayList<>(channels.keySet()));
    }

    public int round() {
        return round;
    }

    public void registerPayload(final RegisterPayloadHandlersEvent event) {
        event.registrar(dev.acemagex.heddle.Heddle.NETWORK_VERSION).playToClient(SyncPayload.TYPE, SyncPayload.STREAM_CODEC, this::onClient);
    }

    /** On join (one player) and after /reload (everyone): a round of every channel, the manifest last. */
    public void onDatapackSync(final OnDatapackSyncEvent event) {
        final List<ServerPlayer> players = event.getRelevantPlayers().toList();
        if (players.isEmpty()) return;
        final MinecraftServer server = players.get(0).server;
        round++;
        for (final Channel<?> c : sendOrder()) send(c, server, players);
    }

    /** A round's order: every channel as registered, the manifest last. */
    List<Channel<?>> sendOrder() {
        final List<Channel<?>> out = new ArrayList<>(channels.size());
        for (final Channel<?> c : channels.values()) if (c != manifest) out.add(c);
        out.add(manifest);
        return out;
    }

    /** A channel's registered object, or null. */
    Channel<?> channel(final ResourceLocation id) {
        return channels.get(id);
    }

    void push(final Channel<?> c, final MinecraftServer server) {
        send(c, server, server.getPlayerList().getPlayers());
    }

    private void send(final Channel<?> c, final MinecraftServer server, final List<ServerPlayer> players) {
        if (players.isEmpty()) return;
        final byte[] data;
        try {
            data = c.encode(server);
        } catch (final RuntimeException e) {
            LOG.error("Heddle sync: channel {} could not be encoded; not sent", c.id(), e);
            return;
        }
        final SyncPayload payload = payloadOf(c.id(), data);
        if (payload == null) return;
        for (final ServerPlayer p : players) PacketDistributor.sendToPlayer(p, payload);
    }

    /** The payload for an encoded value, or null (logged) when the value is over {@link SyncPayload#MAX_VALUE_BYTES}. */
    static SyncPayload payloadOf(final ResourceLocation id, final byte[] data) {
        if (data.length > SyncPayload.MAX_VALUE_BYTES) {
            LOG.error("Heddle sync: channel {}'s value is {} bytes, over the limit of {}; not sent (keep a channel's value under 64 KiB)", id, data.length, SyncPayload.MAX_VALUE_BYTES);
            return null;
        }
        return new SyncPayload(id, data);
    }

    /** On the client (single-player's too): decode into the channel, or skip a channel this side does not know. */
    private void onClient(final SyncPayload payload, final IPayloadContext context) {
        context.enqueueWork(() -> receive(payload.channel(), payload.data(), context.player().registryAccess()));
    }

    /** Decodes a received value into its channel, or skips (logged once) a channel this side does not have. */
    void receive(final ResourceLocation channel, final byte[] data, final RegistryAccess registries) {
        final Channel<?> c = channels.get(channel);
        if (c == null) {
            if (unknownWarned.add(channel)) LOG.warn("Heddle sync: the server sent channel {}, which this side does not have; skipped", channel);
            return;
        }
        deliver(c, data, registries);
    }

    private <T> void deliver(final Channel<T> c, final byte[] data, final RegistryAccess registries) {
        final T value;
        try {
            value = c.decode(data, registries);
        } catch (final RuntimeException e) {
            LOG.warn("Heddle sync: channel {} sent a value this side could not read ({}); kept the old value", c.id(), e.toString());
            return;
        }
        c.received(value);
    }

    /**
     * On leaving a server: forget every received value, then tell every channel's cleared listeners (two passes, so
     * every listener sees every channel already empty).
     */
    public void clearClient() {
        for (final Channel<?> c : channels.values()) c.clearClient();
        for (final Channel<?> c : channels.values()) c.tellCleared();
    }
}
