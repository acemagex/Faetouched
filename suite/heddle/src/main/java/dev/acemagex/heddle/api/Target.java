package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a target is, as a kind found it (api-sketch-0.9.md, section 3): its identity; for a blob, its members, lowest
 * first (by y, then x, then z), the first the identity's position; and the kind's own data (a tree's root and species, a
 * fall's direction), empty by default and at most {@link #MAX_DATA_BYTES} as NBT. Immutable: the members are copied and
 * the data is copied in and out.
 *
 * <p>Since 0.9.0.
 */
public record Target(TargetIdentity identity, List<BlockPos> members, CompoundTag data) {

    /** The most members a target holds (a blob's {@code max_size} is at most this). */
    public static final int MAX_MEMBERS = 4096;
    /** The most a target's data takes, written as NBT. */
    public static final int MAX_DATA_BYTES = 1024;

    public Target {
        Objects.requireNonNull(identity, "identity");
        final List<BlockPos> copy = new ArrayList<>(Objects.requireNonNull(members, "members").size());
        for (final BlockPos p : members) copy.add(Objects.requireNonNull(p, "a member").immutable());
        members = List.copyOf(copy);
        data = Objects.requireNonNull(data, "data").copy();
        final String why = problem(identity, members, data);
        if (why != null) throw new IllegalArgumentException(why);
    }

    /** A target with no data. */
    public Target(final TargetIdentity identity, final List<BlockPos> members) {
        this(identity, members, new CompoundTag());
    }

    /** A copy of the kind's data (a change to it does not reach the target). */
    @Override
    public CompoundTag data() {
        return data.copy();
    }

    private static String problem(final TargetIdentity identity, final List<BlockPos> members, final CompoundTag data) {
        if (members.size() > MAX_MEMBERS) return "a target holds at most " + MAX_MEMBERS + " members, not " + members.size();
        if (identity.id() instanceof TargetId.AtBlock at) {
            if (members.isEmpty()) return "a blob's target needs its members";
            if (!members.get(0).equals(at.pos())) return "a blob's first member must be its identity's position " + at.pos().toShortString();
            for (int i = 1; i < members.size(); i++) {
                if (BlobFill.LOWEST_FIRST.compare(members.get(i - 1), members.get(i)) >= 0) return "a blob's members must be lowest first, each once";
            }
        }
        final int bytes = bytes(data);
        if (bytes > MAX_DATA_BYTES) return "a target's data takes at most " + MAX_DATA_BYTES + " bytes as NBT, not " + bytes;
        return null;
    }

    /** The bytes the data takes when written as NBT. */
    static int bytes(final CompoundTag data) {
        try {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.write(data, new DataOutputStream(out));
            return out.size();
        } catch (final IOException e) {
            return Integer.MAX_VALUE;
        }
    }

    private record Raw(TargetIdentity identity, List<BlockPos> members, CompoundTag data) { }

    /** The stored form: {@code { "identity", "members"?: [<long>...], "data"? }}; a target breaking the rules above is refused. */
    public static final Codec<Target> CODEC = RecordCodecBuilder.<Raw>create(i -> i.group(
            TargetIdentity.CODEC.fieldOf("identity").forGetter(Raw::identity),
            Codec.LONG.xmap(BlockPos::of, BlockPos::asLong).listOf().optionalFieldOf("members", List.of()).forGetter(Raw::members),
            CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(Raw::data)).apply(i, Raw::new))
            .flatXmap(r -> {
                final String why = problem(r.identity(), r.members(), r.data());
                return why != null ? DataResult.error(() -> why) : DataResult.success(new Target(r.identity(), r.members(), r.data()));
            }, t -> DataResult.success(new Raw(t.identity(), t.members(), t.data())));

    /** The sent form: the identity, the member count (refused over {@link #MAX_MEMBERS}) and members, then the data. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Target> STREAM_CODEC = StreamCodec.of((buf, t) -> {
        TargetIdentity.STREAM_CODEC.encode(buf, t.identity());
        buf.writeVarInt(t.members().size());
        for (final BlockPos p : t.members()) buf.writeLong(p.asLong());
        buf.writeNbt(t.data);
    }, buf -> {
        final TargetIdentity identity = TargetIdentity.STREAM_CODEC.decode(buf);
        final int n = buf.readVarInt();
        if (n < 0 || n > MAX_MEMBERS) throw new IllegalArgumentException("a target with " + n + " members (at most " + MAX_MEMBERS + ")");
        final List<BlockPos> members = new ArrayList<>(n);
        for (int i = 0; i < n; i++) members.add(BlockPos.of(buf.readLong()));
        final CompoundTag data = buf.readNbt(NbtAccounter.create(MAX_DATA_BYTES * 8L)) instanceof CompoundTag c ? c : new CompoundTag();
        return new Target(identity, members, data);
    });
}
