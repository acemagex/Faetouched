package dev.acemagex.heddle.sync;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.SyncChannel;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** One sync channel: its codec, its owner's function of the server, and on the client the last value received. */
final class Channel<T> implements SyncChannel<T> {

    private static final Logger LOG = LogUtils.getLogger();

    private final SyncService service;
    private final ResourceLocation id;
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> codec;
    private final Function<MinecraftServer, T> serverValue;
    private final List<Consumer<T>> listeners = new CopyOnWriteArrayList<>();
    private final List<ClearedListener> clearedListeners = new CopyOnWriteArrayList<>();
    @Nullable private volatile T clientValue;

    private record ClearedListener(Runnable listener, AtomicBoolean logged) {
    }

    Channel(final SyncService service, final ResourceLocation id, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            final Function<MinecraftServer, T> serverValue) {
        this.service = service;
        this.id = id;
        this.codec = codec;
        this.serverValue = serverValue;
    }

    @Override
    public ResourceLocation id() {
        return id;
    }

    @Override
    public Optional<T> clientValue() {
        return Optional.ofNullable(clientValue);
    }

    @Override
    public void onClientUpdate(final Consumer<T> listener) {
        listeners.add(listener);
    }

    @Override
    public void onClientCleared(final Runnable listener) {
        clearedListeners.add(new ClearedListener(Objects.requireNonNull(listener, "listener"), new AtomicBoolean()));
    }

    @Override
    public void push(final MinecraftServer server) {
        service.push(this, server);
    }

    /** The current value, encoded. */
    byte[] encode(final MinecraftServer server) {
        return encodeValue(serverValue.apply(server), server.registryAccess());
    }

    /** A value, encoded with the channel's codec. */
    byte[] encodeValue(final T value, final RegistryAccess registries) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            codec.encode(buf, value);
            final byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    /** Decodes a received value; throws when the bytes do not read as one whole value. */
    T decode(final byte[] data, final RegistryAccess registries) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), registries);
        try {
            final T value = codec.decode(buf);
            if (buf.readableBytes() != 0) throw new IllegalStateException(buf.readableBytes() + " bytes were left unread");
            return value;
        } finally {
            buf.release();
        }
    }

    /** On the client: keeps the value and tells the listeners. */
    void received(final T value) {
        clientValue = value;
        for (final Consumer<T> l : listeners) l.accept(value);
    }

    /** Pass 1 of {@link SyncService#clearClient()}: drops the received value. */
    void clearClient() {
        clientValue = null;
    }

    /** Pass 2 of {@link SyncService#clearClient()}: tells every cleared listener in its own try. */
    void tellCleared() {
        for (final ClearedListener l : clearedListeners) {
            try {
                l.listener().run();
            } catch (final RuntimeException e) {
                if (l.logged().compareAndSet(false, true)) {
                    LOG.error("Heddle sync: cleared listener for channel {} failed (logged once)", id, e);
                }
            }
        }
    }
}
