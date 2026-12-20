package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The real entity behind a prop line (Stint's contract, "Props": "Backed by a real entity where it must be one"): its
 * type, and the UUID the mod gave it when it made it from the line. The client draws nothing for such a line (the
 * entity's renderer does) and still picks it by the line's pick, and the picker ignores the game's own hit on that entity.
 * Heddle neither makes nor removes it. Stored {@code { "type", "uuid" }}.
 *
 * <p>Since 0.10.0.
 */
public record PropBacking(ResourceLocation type, UUID uuid) {
    public PropBacking {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(uuid, "uuid");
    }

    public static final Codec<PropBacking> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(PropBacking::type),
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(PropBacking::uuid)).apply(i, PropBacking::new));

    public static final StreamCodec<ByteBuf, PropBacking> STREAM_CODEC = StreamCodec.of((b, p) -> {
        ResourceLocation.STREAM_CODEC.encode(b, p.type());
        new FriendlyByteBuf(b).writeUUID(p.uuid());
    }, b -> new PropBacking(ResourceLocation.STREAM_CODEC.decode(b), new FriendlyByteBuf(b).readUUID()));
}
