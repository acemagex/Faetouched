package dev.acemagex.trellis.wiring;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.LiveAct;
import dev.acemagex.stint.api.LiveBegin;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.stint.api.LiveEnd;
import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.Party;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds.EndKind;
import dev.acemagex.trellis.core.world.BoardWorld;
import dev.acemagex.trellis.core.world.GardeningTool;
import dev.acemagex.trellis.core.world.TrellisData;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import org.slf4j.Logger;

/**
 * {@code trellis:garden}, the live mechanic Stint runs on a staked plot: each of its calls handed to the garden's own
 * rules ({@link GardenSession}) through a host bound to that call ({@link StintHost}). No rule of the garden is here.
 */
public final class GardenMechanic implements LiveMechanic<Unit, GardenRun, GardenAct, GardenView> {

    public static final ResourceLocation ID = Trellis.id("garden");
    static final GardenMechanic INSTANCE = new GardenMechanic();
    private static final Logger LOG = LogUtils.getLogger();
    private static final StepFormat<GardenRun> CHECKPOINT = StepFormat.of(GardenRun.CODEC, GardenRun::new);
    /** How far past their reach a client's planting may be, as Heddle allows a break. */
    private static final double REACH_SLACK = 1;

    /** How long the last garden took to begin, for the rows. */
    static long begunNanos;

    private GardenMechanic() {
    }

    // ---- what it is -------------------------------------------------------------------------------------------------

    @Override
    public DataResult<Unit> settings(final StepSettings in) {
        final JsonObject json = in.json();
        return json.size() == 0 ? DataResult.success(Unit.INSTANCE)
                : DataResult.error(() -> "trellis:garden has no settings of its own (a garden's are Trellis's data), and found " + json.keySet());
    }

    /** The party is Trellis's own setting, read as the data has it now. */
    @Override
    public Party party(final Unit settings) {
        return Party.upTo(TrellisData.get().settings().party());
    }

    @Override
    public StepFormat<GardenRun> checkpoint() {
        return CHECKPOINT;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, GardenAct> acts() {
        return GardenCodecs.ACTS.cast();
    }

    @Override
    public Class<GardenAct> actType() {
        return GardenAct.class;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, GardenView> changes() {
        return GardenCodecs.VIEW.cast();
    }

    @Override
    public Class<?> beginArgs() {
        return GardenBegin.class;
    }

    /** A friend joins with the gardening tool; an empty hand joins nothing. */
    @Override
    public boolean mayJoin(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        return ctx.player().map(p -> p.getMainHandItem().getItem() instanceof GardeningTool || p.getOffhandItem().getItem() instanceof GardeningTool).orElse(false);
    }

    // ---- what it hears ----------------------------------------------------------------------------------------------

    /** The board made, and the tier's timer set. Refusals were {@link GardenBegins}' to find: one here fails the stint. */
    @Override
    public void begun(final LiveBegin<Unit, GardenRun, GardenView> begin) {
        final long from = System.nanoTime();
        final LiveContext<Unit, GardenRun, GardenView> ctx = begin.ctx();
        final GardenBegin b = begin.args(GardenBegin.class).orElseThrow(() -> new IllegalStateException("a garden begun with no seeds"));
        final GardenRun run = ctx.state();
        final StintBoard board = StintHost.board(ctx);
        board.world().clearAbove(ctx::place);
        final GardenSession.Begun made = run.host.during(ctx, () ->
                GardenSession.begin(b.four(), board.world().width(), board.world().depth(), b.seed(), TrellisData.get(), run.host));
        if (!made.ok()) throw new IllegalStateException("a garden that may not begin: " + made.refused());
        run.begun(made.session());
        ctx.setLength(Math.round(made.session().tierTimer() * GardenSession.TPS));
        begunNanos = System.nanoTime() - from;
    }

    @Override
    public void tick(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        final GardenRun run = ctx.state();
        run.tickedAt = ctx.now();
        final boolean second = ctx.now() % GardenSession.TPS == 0;
        // one whose data was gone as it loaded is tried again now and then: a reload may have mended it
        if (run.session().isEmpty() && (!second || resumed(ctx).isEmpty())) return;
        final GardenSession s = run.session().orElseThrow();
        run.host.during(ctx, () -> {
            s.tick();
            if (run.testNext != null) {
                final var what = run.testNext;
                run.testNext = null;
                what.accept(s);
            }
            return null;
        });
        if (run.testCall != null) {
            final var what = run.testCall;
            run.testCall = null;
            what.accept(ctx);
        }
        final StintBoard board = StintHost.board(ctx);
        board.world().hide(s);
        if (second) board.world().respawnMissing(board, s);
    }

    @Override
    public void act(final LiveAct<Unit, GardenRun, GardenAct, GardenView> act) {
        final LiveContext<Unit, GardenRun, GardenView> ctx = act.ctx();
        final GardenRun run = ctx.state();
        final Optional<GardenSession> s = resumed(ctx);
        if (act.source() == ActSource.WORLD) {
            if (s.isPresent() && act.act() instanceof GardenAct.PestReport r) {
                run.host.during(ctx, () -> {
                    s.get().pestReport(r.pest(), r.report());
                    return null;
                });
            }
            return;
        }
        final ServerPlayer player = ctx.player().orElseThrow();
        final String why = s.isEmpty() ? "trellis.refuse.data"
                : act.source() == ActSource.CLIENT && !withinReach(StintHost.board(ctx).world(), player, act.act()) ? "trellis.refuse.far"
                : run.host.during(ctx, () -> s.get().act(player.getUUID(), act.act())).reason();
        run.lastRefusal = why;
        if (why != null) ctx.refuse(Component.translatable(why));
    }

    /** A client names the tile it plants, where a click on one is the server's own: its player must reach it. */
    private static boolean withinReach(final BoardWorld world, final ServerPlayer player, final GardenAct act) {
        if (!(act instanceof GardenAct.Plant p)) return true;
        return player.canInteractWithBlock(world.ground(p.tile()), REACH_SLACK);
    }

    /** The plot is back: the session made again from its state, and the pests no entity carries (they never save). */
    @Override
    public void loaded(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        resumed(ctx).ifPresent(s -> {
            final StintBoard board = StintHost.board(ctx);
            board.world().respawn(board, s);
        });
    }

    /** The tier's timer ran out: the loss. */
    @Override
    public void deadline(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        final Optional<GardenSession> s = resumed(ctx);
        if (s.isEmpty()) {
            ctx.failStint(Component.translatable("trellis.end.timer"));
            return;
        }
        ctx.state().host.during(ctx, () -> {
            s.get().timerRanOut();
            return null;
        });
    }

    /** Won, lost, disturbed or reset: the plot afterwards, whatever is known of the session. */
    @Override
    public void ended(final LiveEnd<Unit, GardenRun, GardenView> end) {
        final LiveContext<Unit, GardenRun, GardenView> ctx = end.ctx();
        final GardenRun run = ctx.state();
        try {
            run.session().ifPresent(s -> run.host.during(ctx, () -> {
                s.end(end.reason() == StintEndReason.COMPLETED ? EndKind.WON : EndKind.FAILED);
                return null;
            }));
        } finally {
            // a pest the session could not remove, its data gone, goes by itself: its garden is over
            StintHost.board(ctx).world().ordinary(ctx::place);
        }
    }

    @Override
    public Optional<GardenView> view(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        return ctx.state().session().map(GardenSession::view);
    }

    /** The running session, made from its state if it must be; empty when the data loaded now cannot carry it. */
    private static Optional<GardenSession> resumed(final LiveContext<Unit, GardenRun, GardenView> ctx) {
        final GardenRun run = ctx.state();
        try {
            return Optional.of(run.resume(TrellisData.get()));
        } catch (final RuntimeException ex) {
            if (!run.told) {
                run.told = true;
                LOG.error("Trellis: the garden {} cannot be played with the data loaded now ({}): it stands still, and its timer runs on",
                        ctx.record().identity().asKey(), ex.getMessage());
            }
            return Optional.empty();
        }
    }
}
