package dev.acemagex.anneal.quench;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.station.TroughEntity;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;

/**
 * {@code anneal:quench}: the smith stands at the trough with a piece over the bath. It holds the trough for them beside an
 * optional {@code stint:trace}, the plunge, and passes once that is drawn, the piece is lifted off or the smith leaves; a
 * trace not drawn by then is skipped, and the piece is as it was. It has no settings and no score.
 */
public final class QuenchStep implements StepType<Unit, Unit, QuenchStep.Act> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("anneal", "quench");

    /** The server's own: never sent by a client. */
    public enum Act {
        /** The smith is done here. */
        DONE
    }

    private static final StepFormat<Unit> STATE = StepFormat.of(Codec.unit(Unit.INSTANCE), () -> Unit.INSTANCE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Act> NO_WIRE = StreamCodec.of(
            (buf, a) -> { throw new UnsupportedOperationException("anneal:quench's acts are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("anneal:quench takes no act from a client"); });

    @Override
    public DataResult<Unit> settings(final StepSettings in) {
        return in.json().isEmpty() ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "anneal:quench: it has no settings, not " + in.json().keySet());
    }

    @Override
    public StepFormat<Unit> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Act> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Act> actType() {
        return Act.class;
    }

    /** Taken up on a trough with nothing to plunge (Stint's own mark was used on it): over at once, so it holds nobody's trough. */
    @Override
    public void begin(final StepContext<Unit, Unit> ctx) {
        if (trough(ctx.level(), ctx.record()).filter(t -> Plunges.missing(ctx.level(), t).isEmpty()).isEmpty()) ctx.passUnscored();
    }

    @Override
    public void act(final StepAct<Unit, Unit, Act> act) {
        act.ctx().passUnscored();
    }

    /** The smith walked off, stood idle, died or left the world: the piece lies there as it is. {@link Plunges#drawn} has judged a stroke under way before this. */
    @Override
    public void left(final StepContext<Unit, Unit> ctx) {
        ctx.passUnscored();
    }

    /** The trough of a visit, when that is in this level: a smith who has just changed dimension is in another, and one at the same place there is not theirs. */
    static Optional<TroughEntity> trough(final ServerLevel level, final RecordView record) {
        if (!record.identity().dimension().equals(Optional.of(level.dimension()))) return Optional.empty();
        return record.identity().id() instanceof TargetId.AtBlock at && level.getBlockEntity(at.pos()) instanceof TroughEntity trough ? Optional.of(trough) : Optional.empty();
    }
}
