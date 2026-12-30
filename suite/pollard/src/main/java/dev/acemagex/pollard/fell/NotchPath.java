package dev.acemagex.pollard.fell;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Keys;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.TraceSurface;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * {@code pollard:notch}: the two cuts of a felling notch, for {@code stint:trace}: a level one right across the side of the
 * trunk the player stands before, and a sloping one down to meet it. The tree should fall to that side, so whoever takes the
 * tree up before anything is cut aims it anew by where they stand.
 */
public final class NotchPath implements TracePathSource {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "notch");

    /** How far before the bark the lines lie, so that the bark hides nothing of them. */
    static final double PROUD = 1 / 32.0;
    /** How far past the cuts a stroke may stray and still be a stroke. */
    private static final double STRAY = 0.2;

    private record Aimed(Bark bark, Direction side) { }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        return Keys.read(json, Set.of(), Codec.unit((Object) "none"));
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        return aimed(ctx).map(a -> List.of(
                line(a, -1, Bark.FLOOR, 1, Bark.FLOOR),
                line(a, -1, Bark.TOP, 1, Bark.FLOOR))).orElse(List.of());
    }

    @Override
    public Optional<TraceSurface> surface(final StepContext<?, ?> ctx, final Object settings) {
        return aimed(ctx).map(a -> new TraceSurface(a.bark().at(a.side(), 0, (Bark.FLOOR + Bark.TOP) / 2, PROUD), a.side(),
                a.bark().wide() + 2 * STRAY, Bark.TOP - Bark.FLOOR + 2 * STRAY));
    }

    @Override
    public boolean againUntilTraced(final Object settings) {
        return true;
    }

    private static Optional<Aimed> aimed(final StepContext<?, ?> ctx) {
        return ctx.player().flatMap(player -> Trunk.of(ctx.level(), ctx.record()).map(Trunk::bark).map(bark -> new Aimed(bark, bark.before(player.position()))));
    }

    /** From one edge of the bark (-1 the left one, 1 the right one) to another. */
    private static List<TracePoint> line(final Aimed a, final int from, final double fromUp, final int to, final double toUp) {
        final Vec3 out = Vec3.atLowerCornerOf(a.side().getNormal());
        final double half = a.bark().half();
        return List.of(new TracePoint(a.bark().at(a.side(), from * half, fromUp, PROUD), out), new TracePoint(a.bark().at(a.side(), to * half, toUp, PROUD), out));
    }
}
