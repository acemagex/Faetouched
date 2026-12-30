package dev.acemagex.stint.replay;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.RecordedAt;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.step.TraceStep;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** What a held button drew along a path: each sample's point, the press, the misses and how the stroke ended. Internal. */
final class TraceForm implements ActForm<TraceStep.Settings, TraceStep.Act> {

    private static final Codec<StrokeEnd> END = Codec.STRING.comapFlatMap(s -> {
        for (final StrokeEnd e : StrokeEnd.values()) if (e.name().toLowerCase(Locale.ROOT).equals(s)) return DataResult.success(e);
        return DataResult.error(() -> "no way for a stroke to end: " + s);
    }, e -> e.name().toLowerCase(Locale.ROOT));

    /** {@code at} or {@code cell}: a sample; {@code how}: the end; {@code press}: the button went down; none of them: a miss. */
    private record Kept(int stroke, Optional<Vec3> at, Optional<Integer> cell, boolean again, Optional<StrokeEnd> how, boolean press) {
        static final Codec<Kept> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("stroke").forGetter(Kept::stroke),
                Vec3.CODEC.optionalFieldOf("at").forGetter(Kept::at),
                Codec.INT.optionalFieldOf("cell").forGetter(Kept::cell),
                Codec.BOOL.optionalFieldOf("again", false).forGetter(Kept::again),
                END.optionalFieldOf("how").forGetter(Kept::how),
                Codec.BOOL.optionalFieldOf("press", false).forGetter(Kept::press)).apply(i, Kept::new));

        static Kept bare(final int stroke, final Optional<StrokeEnd> how, final boolean press) {
            return new Kept(stroke, Optional.empty(), Optional.empty(), false, how, press);
        }
    }

    @Override
    public Optional<CompoundTag> save(final TraceStep.Settings settings, final TraceStep.Act act, final RecordedAt here) {
        final Kept kept = switch (act) {
            case TraceStep.Sample s when s.cell().isPresent() -> {
                // the cells of a surface are counted along it, and which way it lies is its source's to say: kept only unturned
                if (here.turn() != Rotation.NONE) yield null;
                yield new Kept(s.stroke(), Optional.empty(), Optional.of(s.cell().getAsInt()), s.again(), Optional.empty(), false);
            }
            case TraceStep.Sample s -> new Kept(s.stroke(), Optional.of(here.in(s.point())), Optional.empty(), s.again(), Optional.empty(), false);
            case TraceStep.Pressed p -> Kept.bare(p.stroke(), Optional.empty(), true);
            case TraceStep.Missed m -> Kept.bare(m.stroke(), Optional.empty(), false);
            case TraceStep.Over o -> Kept.bare(o.stroke(), Optional.of(o.how()), false);
        };
        return Optional.ofNullable(kept).flatMap(k -> Kept.CODEC.encodeStart(NbtOps.INSTANCE, k).result()).map(CompoundTag.class::cast);
    }

    @Override
    public DataResult<TraceStep.Act> load(final CompoundTag kept, final RecordedAt there) {
        return Kept.CODEC.parse(NbtOps.INSTANCE, kept).flatMap(k -> {
            if (k.cell().isPresent()) {
                if (there.turn() != Rotation.NONE) return DataResult.error(() -> "a surface's cells are played unturned only");
                return DataResult.success(new TraceStep.Sample(k.stroke(), Vec3.ZERO, OptionalInt.of(k.cell().get()), k.again()));
            }
            if (k.at().isPresent()) return DataResult.success(new TraceStep.Sample(k.stroke(), there.out(k.at().get()), OptionalInt.empty(), k.again()));
            if (k.how().isPresent()) return DataResult.success(new TraceStep.Over(k.stroke(), k.how().get()));
            return DataResult.success(k.press() ? new TraceStep.Pressed(k.stroke()) : new TraceStep.Missed(k.stroke()));
        });
    }
}
