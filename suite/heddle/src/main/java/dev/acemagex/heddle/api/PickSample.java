package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * One point of a pick (interface point 1): where it landed as an anchor on the scene's target, of the same type as the
 * volume's anchor ({@code at}; empty while a held ray misses the volume; on a {@link PickShape.Faces} volume, since
 * 0.16.0, always an {@link Anchor.Face} of the face actually hit, whatever the volume's anchor), the face of the shape's box it entered
 * through turned into the world (the nearest direction: on a block face's volume, the face of the cell hit), the box's
 * index ({@code part}), and milliseconds since the stroke's press by the client's clock.
 *
 * <p>Sent quantised ({@link PickReport}): a face point's u and v in 1/65535; a zone point's offset in 1/512 of a block
 * from 0 to {@link #MAX_ZONE_OFFSET}; an entity point's in 1/512 within {@link #MAX_OFFSET} each way; a normal in 1/127
 * of each component; about 9 bytes a sample on one face. A point outside its range ({@link #fits}) is refused when the
 * sample is made, so nothing is sent at a wrong place (Heddle's picker sends such a hit as a miss); a zone offset within
 * 0.001 below 0 (float rounding at a zone's near side) is taken as 0.
 *
 * <p>Since 0.10.0.
 */
public record PickSample(Optional<Anchor> at, Direction face, int part, int millis, List<CellChip> chips) {

    /** The farthest an entity point lies from its entity, each way, in the sent form (signed 16 bits at 1/512). */
    public static final double MAX_OFFSET = 32767 / 512.0;
    /** The farthest a zone point lies from its corner in the sent form (unsigned 16 bits at 1/512). */
    public static final double MAX_ZONE_OFFSET = 65535 / 512.0;
    /** Chips a sample carries at most (since 0.13.0). */
    public static final int MAX_CHIPS = 32;

    /**
     * Since 0.13.0 a sample of a held stroke on a grid of cells may carry the chips the client's step half decided
     * ({@link CellChip}), at most {@link #MAX_CHIPS}; only a {@code SAMPLES} report carries them.
     */
    public PickSample {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(face, "face");
        if (part < 0) throw new IllegalArgumentException("a sample's part is 0 or more, not " + part);
        if (millis < 0) throw new IllegalArgumentException("a sample's time is 0 or more, not " + millis);
        if (at.isPresent() && !fits(at.get())) throw new IllegalArgumentException("a sample's point is outside what a pick report carries: " + at.get());
        chips = List.copyOf(chips);
        if (chips.size() > MAX_CHIPS) throw new IllegalArgumentException("a sample carries at most " + MAX_CHIPS + " chips, not " + chips.size());
    }

    /** A sample with no chips: 0.10.0's constructor, kept. */
    public PickSample(final Optional<Anchor> at, final Direction face, final int part, final int millis) {
        this(at, face, part, millis, List.of());
    }

    /** This sample with chips (since 0.13.0). */
    public PickSample withChips(final List<CellChip> c) {
        return new PickSample(at, face, part, millis, c);
    }

    /** Whether an anchor's point lies within what a pick report carries: a zone offset of 0 to 127.998, an entity point within 63.998. */
    public static boolean fits(final Anchor a) {
        return switch (a) {
            case Anchor.Face f -> true;
            case Anchor.ZonePoint z -> within(z.offset(), -0.001, MAX_ZONE_OFFSET);
            case Anchor.EntityPoint e -> within(e.local(), -MAX_OFFSET, MAX_OFFSET);
            case Anchor.Point p -> false;   // 0.11.0: a pick never reports a free point (api-sketch-0.11.md, section 3)
        };
    }

    private static boolean within(final Vec3 v, final double lo, final double hi) {
        return v.x >= lo && v.x <= hi && v.y >= lo && v.y <= hi && v.z >= lo && v.z <= hi;
    }

    /** Whether the sample landed on its volume. */
    public boolean on() {
        return at.isPresent();
    }

    /** A sample on the volume. */
    public static PickSample hit(final Anchor at, final Direction face, final int part, final int millis) {
        return new PickSample(Optional.of(at), face, part, millis);
    }

    /** A held ray that missed the volume. */
    public static PickSample miss(final int millis) {
        return new PickSample(Optional.empty(), Direction.UP, 0, millis);
    }

    /** The stored form: {@code { "at"?, "face", "part"?: 0, "millis", "chips"?: [ { "cell", "face", "tag"?: 0 } ] }} (chips since 0.13.0). */
    public static final Codec<PickSample> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Anchor.CODEC.optionalFieldOf("at").forGetter(PickSample::at),
            Direction.CODEC.fieldOf("face").forGetter(PickSample::face),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("part", 0).forGetter(PickSample::part),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("millis").forGetter(PickSample::millis),
            FormCodecs.capped(CellChip.CODEC, MAX_CHIPS, "chips").optionalFieldOf("chips", List.of()).forGetter(PickSample::chips))
            .apply(i, (at, face, part, millis, chips) -> new PickSample(at, face, part, millis, chips))));
}
