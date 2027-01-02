package dev.acemagex.dwindle.cells;

import com.mojang.serialization.Codec;
import dev.acemagex.dwindle.Dwindle;
import io.netty.buffer.ByteBuf;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * A real block of tiny ones as its item holds it (docs/tiny-blocks.md): what the block entity saves, chests and all, packed. Packed, since
 * the item goes whole to everybody who sees it, and other mods send items along with theirs. Never changed.
 */
public final class Carried {

    /** An item with more bytes than this takes no chest more. Ninety such, a double chest's and a bag's, stay below the 2 MB that one message may have. */
    static final int MOST = 20_000;
    /** And what it unpacks to, as the game counts it: twice as much is still read. */
    static final int MOST_UNPACKED = 8 << 20;

    private static final Codec<Carried> SAVED = Codec.BYTE_BUFFER.xmap(b -> {
        final byte[] all = new byte[b.remaining()];
        b.duplicate().get(all);
        return new Carried(all);
    }, c -> ByteBuffer.wrap(c.packed));
    private static final StreamCodec<ByteBuf, Carried> SENT = ByteBufCodecs.BYTE_ARRAY.map(Carried::new, c -> c.packed);

    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Dwindle.MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Carried>> TYPE = COMPONENTS.registerComponentType("tiny_blocks", b -> b.persistent(SAVED).networkSynchronized(SENT));

    private final byte[] packed;
    private final int hash;
    // found when somebody first asks, on whichever thread
    @Nullable
    private volatile TinyCells cells;
    @Nullable
    private volatile List<ItemStack> lies;

    private Carried(final byte[] packed) {
        this.packed = packed;
        this.hash = Arrays.hashCode(packed);
    }

    /**
     * @param all   what the block entity saves
     * @param cells the tiny blocks in it
     */
    static Carried of(final CompoundTag all, final TinyCells cells) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed(all, out);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        final Carried c = new Carried(out.toByteArray());
        c.cells = cells;
        return c;
    }

    /** In bytes. */
    public int size() {
        return packed.length;
    }

    /** What the block entity saved; empty where that can't be read. */
    CompoundTag tag() {
        try {
            return NbtIo.readCompressed(new ByteArrayInputStream(packed), NbtAccounter.create(2L * MOST_UNPACKED));
        } catch (final IOException | RuntimeException e) {
            return new CompoundTag();
        }
    }

    public TinyCells cells() {
        TinyCells c = cells;
        if (c == null) cells = c = TinyCells.load(tag().getCompound(TinyBlockEntity.CELLS), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        return c;
    }

    /** What lies in its chests, to look at and not to change. */
    public List<ItemStack> lies(final HolderLookup.Provider registries) {
        List<ItemStack> l = lies;
        if (l == null) lies = l = TinyBlockEntity.lies(tag(), registries);
        return l;
    }

    @Override
    public boolean equals(final Object other) {
        return other == this || other instanceof Carried c && c.hash == hash && Arrays.equals(c.packed, packed);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return "Carried[" + packed.length + " bytes]";
    }
}
