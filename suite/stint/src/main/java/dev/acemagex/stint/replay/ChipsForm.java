package dev.acemagex.stint.replay;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellReplay.StrokeTally;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.Measure;
import dev.acemagex.stint.api.RecordedAt;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.work.Workpiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * A held sample's chips, with where the carver's eye was and how far they reached: the server judges a chip by both, so a replay
 * is judged as the player was, a chip refused then refused again. Only on a workpiece, whose cells turn with it. Internal.
 */
final class ChipsForm implements ActForm<CarveStep.Settings, CarveStep.Chips> {

    private static final int N = Workpiece.RESOLUTION;

    private record Kept(int stroke, Vec3 eye, double reach, PickSample sample) {
        static final Codec<Kept> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("stroke").forGetter(Kept::stroke),
                Vec3.CODEC.fieldOf("eye").forGetter(Kept::eye),
                Codec.DOUBLE.fieldOf("reach").forGetter(Kept::reach),
                PickSample.CODEC.fieldOf("sample").forGetter(Kept::sample)).apply(i, Kept::new));
    }

    @Override
    public Optional<CompoundTag> save(final CarveStep.Settings s, final CarveStep.Chips c, final RecordedAt here) {
        if (s.resolution() != N) return Optional.empty();
        // a hit on anything but a block's face is no workpiece's
        if (c.sample().at().filter(a -> !(a instanceof Anchor.Face)).isPresent()) return Optional.empty();
        final BlockPos o = here.origin();
        final PickSample sample = turned(moved(c.sample(), o.multiply(-1)), Turn.back(here.turn()));
        return Kept.CODEC.encodeStart(NbtOps.INSTANCE, new Kept(here.number(c.tally()), here.in(c.eye()), c.reach(), sample)).result().map(CompoundTag.class::cast);
    }

    @Override
    public DataResult<CarveStep.Chips> load(final CompoundTag kept, final RecordedAt there) {
        return Kept.CODEC.parse(NbtOps.INSTANCE, kept).map(k -> new CarveStep.Chips(moved(turned(k.sample(), there.turn()), there.origin()), there.shared(k.stroke(), StrokeTally.class, StrokeTally::new),
                there.out(k.eye()), k.reach(), new ArrayList<>()));
    }

    /** The chips of each report, those refused among them: the hand made them all. */
    @Override
    public List<Measure> measure(final CarveStep.Settings settings, final List<CarveStep.Chips> acts) {
        final List<Measure> out = new ArrayList<>(acts.size());
        CarveStep.Chips before = null;
        for (final CarveStep.Chips c : acts) {
            out.add(new Measure(c.sample().chips().size(), before == null || before.tally() != c.tally(), 0));
            before = c;
        }
        return out;
    }

    @Override
    public int refused(final CarveStep.Chips act) {
        return act.refused().size();
    }

    private static PickSample moved(final PickSample s, final BlockPos by) {
        return new PickSample(s.at().map(a -> a instanceof Anchor.Face f ? new Anchor.Face(f.pos().offset(by), f.face(), f.u(), f.v()) : a), s.face(), s.part(), s.millis(), s.chips());
    }

    /** About the block at the origin. A sample that hit nothing names no cell. */
    private static PickSample turned(final PickSample s, final Rotation r) {
        return new PickSample(s.at().map(a -> a instanceof Anchor.Face f ? Turn.face(f, r) : a), r.rotate(s.face()), s.on() ? Turn.cell(s.part(), N, r) : s.part(), s.millis(),
                s.chips().stream().map(c -> Carving.turned(c, Turn.cell(c.cell(), N, r), r)).toList());
    }
}
