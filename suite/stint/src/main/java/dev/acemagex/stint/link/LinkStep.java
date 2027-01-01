package dev.acemagex.stint.link;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import dev.acemagex.heddle.api.Spelling;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.Measure;
import dev.acemagex.stint.api.RecordedAt;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code stint:link} (0.29.0, docs/linking.md): links that take in a set order, on the sheet that lies on a
 * {@link dev.acemagex.stint.api.block.LinkBoardBlock}. The player holds the use button and looks along the lit path; their client says how
 * far they have come, at most once a tick, and the sheet, not the step, holds that number. So one visit is one stint: it passes with
 * the last link or when the player leaves, and whoever comes next goes on from the same link. Nothing is lost and nothing scored
 * on the way.
 */
public final class LinkStep implements StepType<LinkPlan, LinkStep.State, LinkStep.To> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "link");
    /** The most gaps one act may close: a client says it each tick, and nobody looks along more rows in one. */
    public static final int GAPS = 3;

    /** The step keeps nothing: the sheet does. */
    public record State() {
        static final Codec<State> CODEC = MapCodec.unit(new State()).codec();
    }

    /** The sheet has so many links now. */
    public record To(int links) {
        static final Codec<To> CODEC = Codec.INT.xmap(To::new, To::links);
        static final StreamCodec<RegistryFriendlyByteBuf, To> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(To::new, To::links).cast();
    }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, State::new);

    @Override
    public DataResult<LinkPlan> settings(final StepSettings in) {
        return Spelling.settle(in.json(), LinkPlan.KEYS).flatMap(LinkStep::read).mapError(why -> ID + ": " + why);
    }

    private static DataResult<LinkPlan> read(final JsonObject json) {
        for (final String key : json.keySet()) if (!LinkPlan.KEYS.contains(key)) return DataResult.error(() -> "no setting is named \"" + key + "\"");
        return LinkPlan.CODEC.parse(JsonOps.INSTANCE, (JsonElement) json);
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, To> acts() {
        return To.STREAM_CODEC;
    }

    @Override
    public Class<To> actType() {
        return To.class;
    }

    @Override
    public boolean clientActs() {
        return true;
    }

    @Override
    public Optional<ActForm<LinkPlan, To>> recorded() {
        return Optional.of(FORM);
    }

    /** The links closed: each act says how many there are by then. */
    private static final ActForm<LinkPlan, To> FORM = new ActForm<>() {
        private final ActForm<LinkPlan, To> plain = ActForm.of(To.CODEC);

        @Override
        public Optional<CompoundTag> save(final LinkPlan settings, final To act, final RecordedAt here) {
            return plain.save(settings, act, here);
        }

        @Override
        public DataResult<To> load(final CompoundTag kept, final RecordedAt there) {
            return plain.load(kept, there);
        }

        @Override
        public List<Measure> measure(final LinkPlan settings, final List<To> acts) {
            final List<Measure> out = new ArrayList<>(acts.size());
            int most = 0;
            for (final To to : acts) {
                out.add(new Measure(Math.max(0, to.links() - most), out.isEmpty(), 0));
                most = Math.max(most, to.links());
            }
            return out;
        }
    };

    /** Taken up where there is nothing to link: over at once, so it holds nobody's board. */
    @Override
    public void begin(final StepContext<LinkPlan, State> ctx) {
        if (board(ctx).filter(LinkBoardEntity::unfinished).isEmpty()) ctx.passUnscored();
    }

    @Override
    public void act(final StepAct<LinkPlan, State, To> act) {
        final StepContext<LinkPlan, State> ctx = act.ctx();
        final LinkBoardEntity board = board(ctx).filter(LinkBoardEntity::unfinished).orElse(null);
        if (board == null) {
            ctx.passUnscored();
            return;
        }
        final int total = board.path().total();
        final int now = act.act().links();
        ctx.touch();
        if (now <= board.done() || now > total || now - board.done() > GAPS * board.path().perGap()) {
            board.tell();   // what it is really at, for a client that thinks otherwise
            return;
        }
        board.link(now);
        if (now == total) ctx.pass(1);
    }

    /** The player went away, stood idle or left the world: the visit is over, and the sheet lies there as it is. */
    @Override
    public void left(final StepContext<LinkPlan, State> ctx) {
        ctx.passUnscored();
    }

    @Override
    public void endNow(final StepContext<LinkPlan, State> ctx) {
        ctx.passUnscored();
    }

    private static Optional<LinkBoardEntity> board(final StepContext<LinkPlan, State> ctx) {
        return ctx.record().identity().id() instanceof TargetId.AtBlock at && ctx.level().getBlockEntity(at.pos()) instanceof LinkBoardEntity board
                ? Optional.of(board) : Optional.empty();
    }
}
