package dev.acemagex.heddle.api;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A pick, as Heddle's client sends it to the server ({@code heddle:pick}) and the server hands it to the
 * {@link PickHandler} registered under the scene's ID: which scene, target and volume, which button, where in its stroke
 * (interface point 3), the stroke's number (counted per player from the client's start), and up to
 * {@link #MAX_SAMPLES} samples. A {@code CLICK}, {@code PRESS}, {@code RELEASE} or {@code CANCEL} carries one sample;
 * {@code SAMPLES} one or more.
 *
 * <p>The sent form quantises each sample ({@link PickSample}): a flags byte, the face, the part and the time as var-ints,
 * then its anchor, writing the block or entity it is on only when it differs from the sample before. The stored form
 * ({@link #CODEC}, for a mod that keeps a stroke in its record) writes each sample's anchor whole:
 * {@code { "scene", "target", "volume", "button", "phase", "stroke", "samples": [ { "at"?, "face", "part"?, "millis" } ] }}.
 *
 * <p>Since 0.10.0.
 */
public record PickReport(ResourceLocation scene, TargetIdentity target, String volume, PickButton button, PickPhase phase,
                         int stroke, List<PickSample> samples) {

    public static final int MAX_SAMPLES = 16;

    public PickReport {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(target, "target");
        FormCodecs.checkKey("a picked volume's", volume);
        Objects.requireNonNull(button, "button");
        Objects.requireNonNull(phase, "phase");
        samples = List.copyOf(samples);
        if (samples.isEmpty() || samples.size() > MAX_SAMPLES) throw new IllegalArgumentException("a pick report carries 1 to " + MAX_SAMPLES + " samples, not " + samples.size());
        if (phase != PickPhase.SAMPLES && samples.size() != 1) throw new IllegalArgumentException("a click, a press, a release or a cancel carries one sample");
        // 0.13.0: chips ride samples only (a press is sent before its listener hears it; a release or a cancel ends the stroke)
        if (phase != PickPhase.SAMPLES) for (final PickSample s : samples) if (!s.chips().isEmpty()) throw new IllegalArgumentException("only a SAMPLES report carries chips");
    }

    /** The stored form. */
    public static final com.mojang.serialization.Codec<PickReport> CODEC = FormCodecs.refusing(
            com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                    ResourceLocation.CODEC.fieldOf("scene").forGetter(PickReport::scene),
                    TargetIdentity.CODEC.fieldOf("target").forGetter(PickReport::target),
                    FormCodecs.KEY_CODEC.fieldOf("volume").forGetter(PickReport::volume),
                    PickButton.CODEC.fieldOf("button").forGetter(PickReport::button),
                    PickPhase.CODEC.fieldOf("phase").forGetter(PickReport::phase),
                    com.mojang.serialization.Codec.INT.fieldOf("stroke").forGetter(PickReport::stroke),
                    FormCodecs.capped(PickSample.CODEC, MAX_SAMPLES, "samples").fieldOf("samples").forGetter(PickReport::samples))
                    .apply(i, PickReport::new)));

    public static final StreamCodec<ByteBuf, PickReport> STREAM_CODEC = StreamCodec.of(PickReport::write, PickReport::read);

    private static void write(final ByteBuf b, final PickReport r) {
        final FriendlyByteBuf f = new FriendlyByteBuf(b);
        ResourceLocation.STREAM_CODEC.encode(b, r.scene());
        TargetIdentity.STREAM_CODEC.encode(b, r.target());
        FormCodecs.KEY_STREAM.encode(b, r.volume());
        PickButton.STREAM_CODEC.encode(b, r.button());
        PickPhase.STREAM_CODEC.encode(b, r.phase());
        VarInt.write(b, r.stroke());
        VarInt.write(b, r.samples().size());
        Anchor last = null;
        for (final PickSample s : r.samples()) {
            final Anchor a = s.at().orElse(null);
            final boolean same = a != null && last != null && sameBase(last, a);
            int flags = 0;
            if (a != null) flags |= 1;
            if (same) flags |= 2;
            if (a instanceof Anchor.Face) flags |= 4;
            else if (a instanceof Anchor.ZonePoint) flags |= 8;
            else if (a instanceof Anchor.EntityPoint) flags |= 16;
            if (!s.chips().isEmpty()) flags |= 32;   // 0.13.0: chips follow the anchor
            b.writeByte(flags);
            b.writeByte(s.face().get3DDataValue());
            VarInt.write(b, s.part());
            VarInt.write(b, s.millis());
            switch (a) {
                case null -> { }
                case Anchor.Face x -> {
                    if (!same) {
                        b.writeLong(x.pos().asLong());
                        b.writeByte(x.face().get3DDataValue());
                    }
                    b.writeShort(unit16(x.u()));
                    b.writeShort(unit16(x.v()));
                }
                case Anchor.ZonePoint x -> {
                    zoneOffset(b, x.offset());
                    b.writeByte(x.normal().get3DDataValue());
                }
                case Anchor.EntityPoint x -> {
                    if (!same) {
                        f.writeUUID(x.uuid());
                        VarInt.write(b, x.part() + 1);
                    }
                    offset(b, x.local());
                    normal(b, x.normal());
                }
                // never: a sample refuses a free point (PickSample.fits), so the layout keeps its three kinds
                case Anchor.Point x -> throw new IllegalStateException("a pick report never carries a free point");
            }
            if (!s.chips().isEmpty()) FormCodecs.cappedList(CellChip.STREAM_CODEC, PickSample.MAX_CHIPS, "chips").encode(b, s.chips());
            if (a != null) last = a;
        }
    }

    private static PickReport read(final ByteBuf b) {
        final FriendlyByteBuf f = new FriendlyByteBuf(b);
        final ResourceLocation scene = ResourceLocation.STREAM_CODEC.decode(b);
        final TargetIdentity target = TargetIdentity.STREAM_CODEC.decode(b);
        final String volume = FormCodecs.KEY_STREAM.decode(b);
        final PickButton button = PickButton.STREAM_CODEC.decode(b);
        final PickPhase phase = PickPhase.STREAM_CODEC.decode(b);
        final int stroke = VarInt.read(b);
        final int n = VarInt.read(b);
        if (n < 1 || n > MAX_SAMPLES) throw new IllegalArgumentException("a pick report carries 1 to " + MAX_SAMPLES + " samples, not " + n);
        final List<PickSample> samples = new ArrayList<>(n);
        Anchor last = null;
        for (int i = 0; i < n; i++) {
            final int flags = b.readByte();
            final Direction face = Direction.from3DDataValue(b.readByte());
            final int part = VarInt.read(b);
            final int millis = VarInt.read(b);
            Anchor a = null;
            if ((flags & 1) != 0) {
                final boolean same = (flags & 2) != 0;
                if ((flags & 4) != 0) {
                    final BlockPos pos;
                    final Direction side;
                    if (same) {
                        if (!(last instanceof Anchor.Face l)) throw new IllegalArgumentException("a face sample said 'same' after no face sample");
                        pos = l.pos();
                        side = l.face();
                    } else {
                        pos = BlockPos.of(b.readLong());
                        side = Direction.from3DDataValue(b.readByte());
                    }
                    a = new Anchor.Face(pos, side, fromUnit16(b.readShort()), fromUnit16(b.readShort()));
                } else if ((flags & 8) != 0) {
                    a = new Anchor.ZonePoint(readZoneOffset(b), Direction.from3DDataValue(b.readByte()));
                } else if ((flags & 16) != 0) {
                    final UUID uuid;
                    final int ownPart;
                    if (same) {
                        if (!(last instanceof Anchor.EntityPoint l)) throw new IllegalArgumentException("an entity sample said 'same' after no entity sample");
                        uuid = l.uuid();
                        ownPart = l.part();
                    } else {
                        uuid = f.readUUID();
                        ownPart = VarInt.read(b) - 1;
                    }
                    a = new Anchor.EntityPoint(uuid, ownPart, readOffset(b), readNormal(b));
                } else {
                    throw new IllegalArgumentException("a sample of unknown anchor type");
                }
                last = a;
            }
            final List<CellChip> chips = (flags & 32) != 0 ? FormCodecs.cappedList(CellChip.STREAM_CODEC, PickSample.MAX_CHIPS, "chips").decode(b) : List.of();
            samples.add(new PickSample(Optional.ofNullable(a), face, part, millis, chips));
        }
        return new PickReport(scene, target, volume, button, phase, stroke, samples);
    }

    private static boolean sameBase(final Anchor a, final Anchor b) {
        if (a instanceof Anchor.Face x && b instanceof Anchor.Face y) return x.pos().equals(y.pos()) && x.face() == y.face();
        if (a instanceof Anchor.EntityPoint x && b instanceof Anchor.EntityPoint y) return x.uuid().equals(y.uuid()) && x.part() == y.part();
        return false;
    }

    static int unit16(final float u) {
        return Math.round(Math.max(0, Math.min(1, u)) * 65535F);
    }

    static float fromUnit16(final short s) {
        return (s & 0xFFFF) / 65535F;
    }

    private static void offset(final ByteBuf b, final Vec3 v) {
        b.writeShort(q512(v.x));
        b.writeShort(q512(v.y));
        b.writeShort(q512(v.z));
    }

    private static int q512(final double d) {
        return (int) Math.round(Math.max(-PickSample.MAX_OFFSET, Math.min(PickSample.MAX_OFFSET, d)) * 512);
    }

    /** A zone point's offset: unsigned, 1/512 of a block, 0 to 127.998 (twice heddle:zone's largest; a sample past it is refused when made, so only rounding is clamped here). */
    private static void zoneOffset(final ByteBuf b, final Vec3 v) {
        b.writeShort(u512(v.x));
        b.writeShort(u512(v.y));
        b.writeShort(u512(v.z));
    }

    private static int u512(final double d) {
        return (int) Math.round(Math.max(0, Math.min(PickSample.MAX_ZONE_OFFSET, d)) * 512);
    }

    private static Vec3 readZoneOffset(final ByteBuf b) {
        return new Vec3((b.readShort() & 0xFFFF) / 512.0, (b.readShort() & 0xFFFF) / 512.0, (b.readShort() & 0xFFFF) / 512.0);
    }

    private static Vec3 readOffset(final ByteBuf b) {
        return new Vec3(b.readShort() / 512.0, b.readShort() / 512.0, b.readShort() / 512.0);
    }

    private static void normal(final ByteBuf b, final Vec3 n) {
        final double len = n.length();
        final Vec3 u = len < 1e-9 ? new Vec3(0, 1, 0) : n.scale(1 / len);
        b.writeByte((int) Math.round(u.x * 127));
        b.writeByte((int) Math.round(u.y * 127));
        b.writeByte((int) Math.round(u.z * 127));
    }

    private static Vec3 readNormal(final ByteBuf b) {
        return new Vec3(b.readByte() / 127.0, b.readByte() / 127.0, b.readByte() / 127.0);
    }
}
