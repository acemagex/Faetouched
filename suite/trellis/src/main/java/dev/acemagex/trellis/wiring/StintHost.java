package dev.acemagex.trellis.wiring;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.trellis.core.rules.GardenHost;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.world.BoardWorld;
import dev.acemagex.trellis.core.world.Names;
import dev.acemagex.trellis.core.world.Unlocks;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The garden's host over Stint: a session keeps one host for life, and Stint hands a context for one call only, so each
 * call binds its own ({@link #during}). Asked anything outside a call, it throws.
 */
final class StintHost implements GardenHost {

    private LiveContext<?, GardenRun, GardenView> ctx;
    /** The call's board, once something asked for it: a begin asks for every tile. */
    private StintBoard board;

    /** Runs {@code what} with the session's host speaking to this call of Stint's. */
    <T> T during(final LiveContext<?, GardenRun, GardenView> call, final Supplier<T> what) {
        final LiveContext<?, GardenRun, GardenView> outer = ctx;
        ctx = call;
        board = null;
        try {
            return what.get();
        } finally {
            ctx = outer;
            board = null;
        }
    }

    private LiveContext<?, GardenRun, GardenView> ctx() {
        if (ctx == null) throw new IllegalStateException("the garden asked its host for something outside a call of Stint's");
        return ctx;
    }

    private StintBoard board() {
        if (board == null) board = board(ctx());
        return board;
    }

    /** The board of the zone a context is on. */
    static StintBoard board(final LiveContext<?, GardenRun, GardenView> ctx) {
        final var id = ctx.record().identity();
        final TargetId.Zone z = (TargetId.Zone) id.id();
        return new StintBoard(id, new BoardWorld(ctx.level(), z.corner(), z.size().getX(), z.size().getZ()));
    }

    @Override
    public Set<UUID> holders() {
        final Set<UUID> out = new LinkedHashSet<>();
        for (final ServerPlayer p : ctx().holders()) out.add(p.getUUID());
        return out;
    }

    @Override
    public void place(final Tile at, final TileState state, final boolean shown) {
        board().world().place(ctx()::place, at, state, shown);
    }

    @Override
    public void spawnPest(final PestState pest) {
        board().world().spawn(board(), pest);
    }

    @Override
    public void removePest(final UUID pest, final boolean shown) {
        board().world().remove(pest, shown);
    }

    @Override
    public void send(final GardenView view) {
        ctx().send(view);
    }

    /** Every holder present unlocks what was bred and defended (C14, C19); then the stint is passed. */
    @Override
    public void win(final Set<String> unlocked) {
        for (final ServerPlayer p : ctx().holders()) {
            Unlocks.add(p, unlocked);
            p.sendSystemMessage(Component.translatable("trellis.end.won", Names.allSpecies(unlocked)));
        }
        ctx().pass(1);
    }

    @Override
    public void fail(final String reasonKey) {
        ctx().failStint(Component.translatable(reasonKey));
    }
}
