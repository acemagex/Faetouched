package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a mod draws at one target (H5, H6; suite/heddle/docs/scenes-props-and-drawings.md): its props, its drawings, its bare pick volumes
 * and an optional reach. Heddle never sends a scene: a mod keeps the lines in its own record, sends them in its own
 * message (embedding these forms through their stream codecs), and its client half hands the scene to
 * {@code HeddleClientApi.scenes()}. The target's identity places zone points (from the zone's corner) and names the
 * dimension a block or zone scene is drawn in.
 *
 * <p>Keys are unique within each list. Caps: {@link #MAX_PROPS} props, {@link #MAX_DRAWINGS} drawings,
 * {@link #MAX_PICKS} pick volumes, {@link #MAX_RIBBON_POINTS} ribbon points in all, and {@link #MAX_BYTES} bytes sent,
 * each refused when written or read (a scene past them in a mod's message fails to decode on the client, which then
 * leaves the server as for any malformed message). Stored {@code { "format": 1, "target", "props"?, "drawings"?,
 * "picks"?, "reach"? }}.
 *
 * <p>Since 0.10.0.
 */
public record Scene(TargetIdentity target, List<PropLine> props, List<Drawing> drawings, List<PickVolume> picks, Optional<Reach> reach) {

    public static final int FORMAT = 1;
    public static final int MAX_PROPS = 64;
    public static final int MAX_DRAWINGS = 64;
    public static final int MAX_PICKS = 64;
    public static final int MAX_RIBBON_POINTS = 512;
    /** The most bytes a scene's sent form may take: Heddle's 64 KiB guidance for one message. */
    public static final int MAX_BYTES = 65536;

    public Scene {
        Objects.requireNonNull(target, "target");
        props = FormCodecs.uniqueKeys("props", props, PropLine::key, MAX_PROPS);
        drawings = FormCodecs.uniqueKeys("drawings", drawings, Drawing::key, MAX_DRAWINGS);
        picks = FormCodecs.uniqueKeys("pick volumes", picks, PickVolume::key, MAX_PICKS);
        Objects.requireNonNull(reach, "reach");
        final int points = ribbonPoints(drawings);
        if (points > MAX_RIBBON_POINTS) throw new IllegalArgumentException("a scene's ribbons have at most " + MAX_RIBBON_POINTS + " points in all, not " + points);
        // 0.13.0: bodies, at most MAX_BODIES; a pickable body's key is a pick key too, unique among the pick volumes and pickable props
        int bodies = 0;
        int weaves = 0;
        final java.util.Set<String> pickKeys = new java.util.HashSet<>();
        for (final PickVolume v : picks) pickKeys.add(v.key());
        for (final PropLine p : props) if (p.pick().isPresent()) pickKeys.add(p.key());
        for (final Drawing d : drawings) {
            if (d instanceof Drawing.Weave && ++weaves > MAX_WEAVES) throw new IllegalArgumentException("a scene has at most " + MAX_WEAVES + " weaves");
            if (!(d instanceof Drawing.Body b)) continue;
            if (++bodies > MAX_BODIES) throw new IllegalArgumentException("a scene has at most " + MAX_BODIES + " bodies");
            if (b.pick().isPresent() && !pickKeys.add(b.key())) throw new IllegalArgumentException("a pickable body's key " + b.key() + " is also a pick volume's or a pickable prop's");
        }
    }

    /** Bodies of cells a scene holds at most (since 0.13.0); the scene's {@link #MAX_BYTES} governs their size. */
    public static final int MAX_BODIES = 4;

    /** Weaves a scene holds at most (since 0.35.0): each is a draw or two of its own. */
    public static final int MAX_WEAVES = 8;

    /** An empty scene at a target. */
    public static Scene of(final TargetIdentity target) {
        return new Scene(target, List.of(), List.of(), List.of(), Optional.empty());
    }

    public Scene withProps(final List<PropLine> p) {
        return new Scene(target, p, drawings, picks, reach);
    }

    public Scene withDrawings(final List<Drawing> d) {
        return new Scene(target, props, d, picks, reach);
    }

    public Scene withPicks(final List<PickVolume> p) {
        return new Scene(target, props, drawings, p, reach);
    }

    public Scene withReach(final Optional<Reach> r) {
        return new Scene(target, props, drawings, picks, r);
    }

    public Optional<PropLine> prop(final String key) {
        return props.stream().filter(p -> p.key().equals(key)).findFirst();
    }

    public Optional<Drawing> drawing(final String key) {
        return drawings.stream().filter(d -> d.key().equals(key)).findFirst();
    }

    public Optional<PickVolume> pick(final String key) {
        return picks.stream().filter(p -> p.key().equals(key)).findFirst();
    }

    /**
     * The scene's sent size in bytes, exactly: it is encoded with the registries a message would carry.
     *
     * @throws IllegalArgumentException past {@link #MAX_BYTES}, as sending it would
     */
    public static int encodedSize(final Scene scene, final net.minecraft.core.RegistryAccess registries) {
        final RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries);
        try {
            STREAM_CODEC.encode(b, scene);
            return b.readableBytes();
        } finally {
            b.release();
        }
    }

    static int ribbonPoints(final List<Drawing> drawings) {
        int n = 0;
        for (final Drawing d : drawings) if (d instanceof Drawing.Ribbon r) n += r.points().size();
        return n;
    }

    public static final Codec<Scene> CODEC = FormCodecs.refusing(RecordCodecBuilder.<Scene>create(i -> i.group(
            // an optional field with a default leaves the default out when writing, so the format is read as an Optional and always written
            Codec.intRange(FORMAT, FORMAT).optionalFieldOf("format").forGetter(s -> Optional.of(FORMAT)),
            TargetIdentity.CODEC.fieldOf("target").forGetter(Scene::target),
            FormCodecs.capped(PropLine.CODEC, MAX_PROPS, "props").optionalFieldOf("props", List.of()).forGetter(Scene::props),
            FormCodecs.capped(Drawing.CODEC, MAX_DRAWINGS, "drawings").optionalFieldOf("drawings", List.of()).forGetter(Scene::drawings),
            FormCodecs.capped(PickVolume.CODEC, MAX_PICKS, "pick volumes").optionalFieldOf("picks", List.of()).forGetter(Scene::picks),
            Reach.CODEC.optionalFieldOf("reach").forGetter(Scene::reach)).apply(i, (f, t, p, d, k, r) -> new Scene(t, p, d, k, r))));

    /** The sent form, its size checked when written and read: a format byte, the target, the three lists, the reach. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Scene> STREAM_CODEC = StreamCodec.of((b, s) -> {
        final int start = b.writerIndex();
        b.writeByte(FORMAT);
        TargetIdentity.STREAM_CODEC.encode(b, s.target());
        FormCodecs.cappedList(PropLine.STREAM_CODEC, MAX_PROPS, "props").encode(b, s.props());
        FormCodecs.cappedList(Drawing.STREAM_CODEC, MAX_DRAWINGS, "drawings").encode(b, s.drawings());
        FormCodecs.cappedList(PickVolume.STREAM_CODEC, MAX_PICKS, "pick volumes").encode(b, s.picks());
        ByteBufCodecs.optional(Reach.STREAM_CODEC).encode(b, s.reach());
        if (b.writerIndex() - start > MAX_BYTES) throw new IllegalArgumentException("a scene takes at most " + MAX_BYTES + " bytes sent, not " + (b.writerIndex() - start));
    }, b -> {
        final int start = b.readerIndex();
        final int format = b.readByte();
        if (format != FORMAT) throw new IllegalArgumentException("a scene in format " + format + " (this Heddle reads " + FORMAT + ")");
        final Scene s = new Scene(TargetIdentity.STREAM_CODEC.decode(b), FormCodecs.cappedList(PropLine.STREAM_CODEC, MAX_PROPS, "props").decode(b),
                FormCodecs.cappedList(Drawing.STREAM_CODEC, MAX_DRAWINGS, "drawings").decode(b),
                FormCodecs.cappedList(PickVolume.STREAM_CODEC, MAX_PICKS, "pick volumes").decode(b), ByteBufCodecs.optional(Reach.STREAM_CODEC).decode(b));
        if (b.readerIndex() - start > MAX_BYTES) throw new IllegalArgumentException("a scene takes at most " + MAX_BYTES + " bytes sent, not " + (b.readerIndex() - start));
        return s;
    });
}
