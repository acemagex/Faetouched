package dev.acemagex.stint.test;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import io.netty.buffer.ByteBuf;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * {@code stint:test_open}, registered only under {@code -Dstint.test=true}, for the test world: an open step that
 * counts the acts it gets (its state), passes on an act of a score from 0 to 1 and fails on a negative one (its
 * {@code on_fail} deciding what follows); it offers all three consequences. No settings.
 */
public final class TestOpen implements StepType<Unit, Integer, TestOpen.Score> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_open");
    public static final TestOpen INSTANCE = new TestOpen();

    /** An act: a score from 0 to 1 passes, a negative one fails. */
    public record Score(double value) {
        public static final StreamCodec<ByteBuf, Score> CODEC = ByteBufCodecs.DOUBLE.map(Score::new, Score::value);
    }

    private static final StepFormat<Integer> STATE = StepFormat.of(Codec.INT, () -> 0);

    /** The rows' switch: whether its state cannot go along with a lifted piece. */
    static boolean stays;

    private TestOpen() {
    }

    @Override
    public java.util.Optional<Integer> moved(final Unit settings, final Integer state, final net.minecraft.core.Vec3i by) {
        return stays ? java.util.Optional.empty() : java.util.Optional.of(state);
    }

    @Override
    public DataResult<Unit> settings(final StepSettings in) {
        return in.json().keySet().isEmpty() ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "stint:test_open has no settings, not " + in.json().keySet());
    }

    @Override
    public StepFormat<Integer> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Score> acts() {
        return Score.CODEC.cast();
    }

    @Override
    public Class<Score> actType() {
        return Score.class;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.allOf(OnFail.class);
    }

    @Override
    public void begin(final StepContext<Unit, Integer> ctx) {
    }

    @Override
    public void act(final StepAct<Unit, Integer, Score> act) {
        act.ctx().state(act.ctx().state() + 1);
        if (act.act().value() < 0) act.ctx().fail(0.25);
        else act.ctx().pass(act.act().value());
    }
}
