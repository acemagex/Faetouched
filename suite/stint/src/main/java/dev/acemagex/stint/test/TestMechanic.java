package dev.acemagex.stint.test;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.Acts;
import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * {@code stint:test_mechanic}, registered only under {@code -Dstint.test=true}: a live mechanic with a counter for a
 * checkpoint and no acts, whose deadline is the default (the stint fails), for the live session stub's row.
 */
public final class TestMechanic implements LiveMechanic<Unit, Integer, Unit, Unit> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_mechanic");
    public static final TestMechanic INSTANCE = new TestMechanic();
    private static final StepFormat<Integer> CHECKPOINT = StepFormat.of(Codec.INT, () -> 0);

    private TestMechanic() {
    }

    @Override
    public DataResult<Unit> settings(final StepSettings in) {
        return in.json().keySet().isEmpty() ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "stint:test_mechanic has no settings");
    }

    @Override
    public StepFormat<Integer> checkpoint() {
        return CHECKPOINT;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Unit> acts() {
        return Acts.none();
    }

    @Override
    public Class<Unit> actType() {
        return Unit.class;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Unit> changes() {
        return Acts.none();
    }
}
