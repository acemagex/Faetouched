package dev.acemagex.stint.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.Traced;
import dev.acemagex.stint.step.PointsSource;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** {@code stint:test_kept}: {@code stint:points}, and what is traced of them already is what a row last kept, as a mod would on its piece. Test only. */
public final class TestKept implements TracePathSource {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_kept");
    static Traced kept = Traced.NONE;

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        return PointsSource.INSTANCE.settings(json);
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        return PointsSource.INSTANCE.paths(ctx, settings);
    }

    @Override
    public Traced traced(final StepContext<?, ?> ctx, final Object settings) {
        return kept;
    }
}
