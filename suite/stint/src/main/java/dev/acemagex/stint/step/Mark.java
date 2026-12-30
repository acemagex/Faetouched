package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.Acts;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * {@code stint:mark}: the click that began the stint is the mark, so the step passes at once, scored 1, when it
 * begins. No settings. (The click itself, the fill and the drawn numbers are the engine's: docs/data-formats-targets-and-sequences.md.)
 */
public final class Mark implements StepType<Unit, Unit, Unit> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "mark");
    public static final Mark INSTANCE = new Mark();
    private static final StepFormat<Unit> STATE = StepFormat.of(Codec.unit(Unit.INSTANCE), () -> Unit.INSTANCE);

    private Mark() {
    }

    @Override
    public DataResult<Unit> settings(final StepSettings in) {
        return in.json().keySet().isEmpty() ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "stint:mark has no settings, not " + in.json().keySet());
    }

    @Override
    public StepFormat<Unit> state() {
        return STATE;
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
    public void begin(final StepContext<Unit, Unit> ctx) {
        ctx.pass(1);
    }
}
