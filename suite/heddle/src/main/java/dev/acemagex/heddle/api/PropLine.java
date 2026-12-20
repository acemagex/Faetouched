package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One prop (H5; Stint's contract, "Props"): a posed model at an anchor, with the mod's word for its state, a move from an
 * earlier pose when its state changed, an opacity (below 1 a ghost; 0 not drawn but still picked), a pick volume of its
 * own, and, where the prop must be a real entity, that entity ({@link PropBacking}): the client then draws nothing for the
 * line (the entity's renderer does) and still picks it. Heddle neither makes nor removes such an entity.
 *
 * <p>Stored {@code { "key", "model": <model>, "geo"?, "at": <anchor>, "pose"?, "move"?, "state"?: "", "alpha"?: 1,
 * "pick"?, "entity"? }}.
 *
 * <p>Since 0.10.0.
 */
public record PropLine(String key, PropModel model, Optional<GeoRef> geo, Anchor at, PropPose pose, Optional<PropMove> move,
                       String state, float alpha, Optional<PickSpec> pick, Optional<PropBacking> entity) {

    public PropLine {
        FormCodecs.checkKey("a prop's", key);
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(geo, "geo");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(move, "move");
        Objects.requireNonNull(state, "state");
        if (state.length() > 32) throw new IllegalArgumentException("a prop's state is at most 32 characters, not " + state.length());
        if (!(alpha >= 0 && alpha <= 1)) throw new IllegalArgumentException("a prop's alpha is 0 to 1, not " + alpha);
        Objects.requireNonNull(pick, "pick");
        Objects.requireNonNull(entity, "entity");
    }

    /** A plain prop: a model at an anchor, posed, in state {@code state}, fully opaque, with no move, pick or entity. */
    public static PropLine of(final String key, final PropModel model, final Anchor at, final PropPose pose, final String state) {
        return new PropLine(key, model, Optional.empty(), at, pose, Optional.empty(), state, 1F, Optional.empty(), Optional.empty());
    }

    public PropLine withMove(final PropMove m) {
        return new PropLine(key, model, geo, at, pose, Optional.of(m), state, alpha, pick, entity);
    }

    public PropLine withPick(final PickSpec p) {
        return new PropLine(key, model, geo, at, pose, move, state, alpha, Optional.of(p), entity);
    }

    public PropLine withGeo(final GeoRef g) {
        return new PropLine(key, model, Optional.of(g), at, pose, move, state, alpha, pick, entity);
    }

    public PropLine withEntity(final PropBacking e) {
        return new PropLine(key, model, geo, at, pose, move, state, alpha, pick, Optional.of(e));
    }

    public PropLine withAlpha(final float a) {
        return new PropLine(key, model, geo, at, pose, move, state, a, pick, entity);
    }

    /** The line in a new state and pose, moving there from where it is at {@code gameTime} over {@code ticks}. */
    public PropLine changeTo(final String newState, final PropPose newPose, final long gameTime, final int ticks, final Ease ease) {
        final PropPose from = move.map(m -> m.moving(gameTime) ? approximate(m.at(pose, gameTime)) : pose).orElse(pose);
        return new PropLine(key, model, geo, at, newPose, Optional.of(new PropMove(from, gameTime, ticks, ease)), newState, alpha, pick, entity);
    }

    /** A pose from a worked-out one (its turn back to angles). */
    private static PropPose approximate(final PropPose.Between b) {
        final org.joml.Vector3f e = b.rotation().getEulerAnglesYXZ(new org.joml.Vector3f());
        return new PropPose(b.offset(), new org.joml.Vector3f((float) Math.toDegrees(e.x), (float) Math.toDegrees(e.y), (float) Math.toDegrees(e.z)),
                b.scale(), b.pivot());
    }

    public static final Codec<PropLine> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(PropLine::key),
            PropModel.CODEC.fieldOf("model").forGetter(PropLine::model),
            GeoRef.CODEC.optionalFieldOf("geo").forGetter(PropLine::geo),
            Anchor.CODEC.fieldOf("at").forGetter(PropLine::at),
            PropPose.CODEC.optionalFieldOf("pose", PropPose.DEFAULT).forGetter(PropLine::pose),
            PropMove.CODEC.optionalFieldOf("move").forGetter(PropLine::move),
            FormCodecs.WORD_CODEC.optionalFieldOf("state", "").forGetter(PropLine::state),
            Codec.floatRange(0F, 1F).optionalFieldOf("alpha", 1F).forGetter(PropLine::alpha),
            PickSpec.CODEC.optionalFieldOf("pick").forGetter(PropLine::pick),
            PropBacking.CODEC.optionalFieldOf("entity").forGetter(PropLine::entity)).apply(i, PropLine::new)));

    public static final StreamCodec<RegistryFriendlyByteBuf, PropLine> STREAM_CODEC = StreamCodec.of((b, p) -> {
        FormCodecs.KEY_STREAM.encode(b, p.key());
        PropModel.STREAM_CODEC.encode(b, p.model());
        ByteBufCodecs.optional(GeoRef.STREAM_CODEC).encode(b, p.geo());
        Anchor.STREAM_CODEC.encode(b, p.at());
        PropPose.STREAM_CODEC.encode(b, p.pose());
        ByteBufCodecs.optional(PropMove.STREAM_CODEC).encode(b, p.move());
        FormCodecs.WORD_STREAM.encode(b, p.state());
        b.writeFloat(p.alpha());
        ByteBufCodecs.optional(PickSpec.STREAM_CODEC).encode(b, p.pick());
        ByteBufCodecs.optional(PropBacking.STREAM_CODEC).encode(b, p.entity());
    }, b -> new PropLine(FormCodecs.KEY_STREAM.decode(b), PropModel.STREAM_CODEC.decode(b), ByteBufCodecs.optional(GeoRef.STREAM_CODEC).decode(b),
            Anchor.STREAM_CODEC.decode(b), PropPose.STREAM_CODEC.decode(b), ByteBufCodecs.optional(PropMove.STREAM_CODEC).decode(b),
            FormCodecs.WORD_STREAM.decode(b), b.readFloat(), ByteBufCodecs.optional(PickSpec.STREAM_CODEC).decode(b),
            ByteBufCodecs.optional(PropBacking.STREAM_CODEC).decode(b)));
}
