package dev.acemagex.stint.net;

import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.step.LiveSession;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * A live mechanic's acts and views as bytes, the same on both sides (Stint 0.9.0): the mechanics are registered on the
 * client too, and a live step's shown data names its own. Common code, so a server row can build what a client would.
 */
public final class LiveWire {

    private LiveWire() {
    }

    /** The mechanic a step's shown data names; empty for any other step. */
    public static Optional<ResourceLocation> mechanic(final Optional<CompoundTag> shown) {
        return shown.filter(t -> t.contains(LiveSession.SHOWN_MECHANIC)).map(t -> ResourceLocation.tryParse(t.getString(LiveSession.SHOWN_MECHANIC)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static byte[] act(final LiveMechanic<?, ?, ?, ?> m, final Object act, final RegistryAccess registries) {
        if (!m.actType().isInstance(act)) throw new IllegalArgumentException("an act of " + act.getClass().getName() + ", and the mechanic takes " + m.actType().getName());
        return bytes((StreamCodec) m.acts(), act, registries);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static byte[] view(final LiveMechanic<?, ?, ?, ?> m, final Object view, final RegistryAccess registries) {
        return bytes((StreamCodec) m.changes(), view, registries);
    }

    /** A view read back; throws when it is not the mechanic's, or bytes are left over. */
    public static Object view(final LiveMechanic<?, ?, ?, ?> m, final byte[] bytes, final RegistryAccess registries) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), registries, ConnectionType.NEOFORGE);
        try {
            final Object v = m.changes().decode(buf);
            if (buf.isReadable()) throw new IllegalArgumentException(buf.readableBytes() + " byte(s) left over");
            return v;
        } finally {
            buf.release();
        }
    }

    /** Coded as for a NeoForge connection, the only kind Stint's payloads travel: some codecs write more on one. */
    public static <T> byte[] bytes(final StreamCodec<RegistryFriendlyByteBuf, T> codec, final T value, final RegistryAccess registries) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            codec.encode(buf, value);
            final byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }
}
