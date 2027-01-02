package dev.acemagex.dwindle.cells;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a tiny block carries beyond its kind, such as a grade or a name (docs/tiny-grades.md): all that the item of its real block had of
 * its own. Kept as the game saves it, so nothing here needs to know what it is, and what a mod brought that isn't there for a while stays.
 * Never changed.
 */
public final class Own {

    /** More than this is refused, in bytes as they are saved: a real block may hold a thousand kinds, each with its own. */
    private static final int MOST = 1024;
    /** And no more than this as the game counts it on reading: many small parts weigh far more there, and a house of them couldn't be read again. */
    private static final int MOST_READ = 16 << 10;

    /** Nothing: a block like any other. */
    public static final Own PLAIN = new Own(new CompoundTag());

    public static final Codec<Own> SAVED = CompoundTag.CODEC.xmap(Own::of, Own::tag);
    public static final StreamCodec<ByteBuf, Own> SENT = ByteBufCodecs.COMPOUND_TAG.map(Own::of, Own::tag);

    private final CompoundTag tag;
    private final int hash;
    private int bytes = -1;

    private Own(final CompoundTag tag) {
        this.tag = tag;
        this.hash = tag.hashCode();
    }

    static Own of(final CompoundTag tag) {
        return tag.isEmpty() ? PLAIN : new Own(tag.copy());
    }

    /** Of one in the hand; empty when it is more than a tiny block can carry, or can't be saved. */
    public static Optional<Own> of(final ItemStack stack, final HolderLookup.Provider registries) {
        if (stack.isComponentsPatchEmpty()) return Optional.of(PLAIN);
        return DataComponentPatch.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack.getComponentsPatch()).result()
                .filter(t -> t instanceof CompoundTag c && size(c) <= MOST && c.sizeInBytes() <= MOST_READ).map(t -> of((CompoundTag) t));
    }

    private static int size(final CompoundTag of) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.write(of, new DataOutputStream(out));
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.size();
    }

    /** As it is saved. */
    int bytes() {
        if (bytes < 0) bytes = plain() ? 0 : size(tag);
        return bytes;
    }

    public boolean plain() {
        return tag.isEmpty();
    }

    CompoundTag tag() {
        return tag.copy();
    }

    /** One real item that carries it; empty while something of it can't be read, since its mod is gone: then it waits. */
    public Optional<ItemStack> on(final Item item, final HolderLookup.Provider registries) {
        if (plain()) return Optional.of(new ItemStack(item));
        return DataComponentPatch.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag()).result().map(p -> new ItemStack(item.builtInRegistryHolder(), 1, p));
    }

    @Override
    public boolean equals(final Object other) {
        return other == this || other instanceof Own o && o.hash == hash && o.tag.equals(tag);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return tag.toString();
    }
}
