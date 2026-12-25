package dev.acemagex.anneal.quench;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.data.Strict;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** The path source {@code anneal:plunge_line}: straight down the middle of the side of the block that faces the smith. */
public final class PlungeLine implements TracePathSource {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("anneal", "plunge_line");

    /**
     * @param from where the line begins, in blocks above the foot of the block
     * @param to   where it ends
     */
    public record Settings(double from, double to) {
        static final Codec<Settings> CODEC = Strict.object(RecordCodecBuilder.<Settings>create(i -> i.group(
                Strict.number(0, 1).optionalFieldOf("from", 0.9).forGetter(Settings::from),
                Strict.number(0, 1).optionalFieldOf("to", 0.2).forGetter(Settings::to)
        ).apply(i, Settings::new)), "from", "to").validate(s -> s.from() > s.to() ? DataResult.success(s)
                : DataResult.error(() -> "the line runs down: from (" + s.from() + ") is above to (" + s.to() + ")"));
    }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        return Settings.CODEC.parse(JsonOps.INSTANCE, json).map(s -> (Object) s).mapError(why -> ID + ": " + why);
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        if (!(ctx.record().identity().id() instanceof TargetId.AtBlock at) || !(settings instanceof Settings s) || ctx.player().isEmpty()) return List.of();
        return side(ctx.level(), at.pos(), ctx.player().get().position()).map(side -> List.of(down(at.pos(), side, s))).orElse(List.of());
    }

    static List<TracePoint> down(final BlockPos pos, final Direction side, final Settings s) {
        final Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
        final Vec3 foot = Vec3.atBottomCenterOf(pos).add(normal.scale(0.5));
        return List.of(new TracePoint(foot.add(0, s.from(), 0), normal), new TracePoint(foot.add(0, s.to(), 0), normal));
    }

    /** The sides nothing stands against. */
    static Stream<Direction> open(final ServerLevel level, final BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream().filter(d -> !level.getBlockState(pos.relative(d)).isFaceSturdy(level, pos.relative(d), d.getOpposite()));
    }

    /** Of those, the one that faces the smith most; empty with none. */
    private static Optional<Direction> side(final ServerLevel level, final BlockPos pos, final Vec3 smith) {
        final Vec3 towards = smith.subtract(Vec3.atBottomCenterOf(pos));
        return open(level, pos)
                .max(Comparator.comparingDouble(d -> towards.x * d.getStepX() + towards.z * d.getStepZ()));
    }
}
