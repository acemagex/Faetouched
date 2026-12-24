package dev.acemagex.trellis.wiring;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecords;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.world.Board;
import dev.acemagex.trellis.core.world.BoardWorld;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A garden of Stint's: a handle that asks Stint, and keeps a garden in play for the rest of the tick, for its pests ask
 * several times in each. What it keeps is Stint's own, not a copy, so an act of the same tick is seen.
 */
final class StintBoard implements Board {

    /** A tick is missed by what runs before Stint in a server tick: the entities. */
    private static final int STILL_AFTER = 2;

    private final TargetIdentity identity;
    private final BoardWorld world;
    private GardenRun kept;
    private long keptAt;

    StintBoard(final TargetIdentity identity, final BoardWorld world) {
        this.identity = identity;
        this.world = world;
    }

    TargetIdentity identity() {
        return identity;
    }

    @Override
    public BoardWorld world() {
        return world;
    }

    /** The garden a position lies in, in play or waiting to be finished. */
    static Optional<Board> at(final ServerLevel level, final BlockPos pos) {
        return records(level).flatMap(r -> r.at(level.dimension(), pos)).flatMap(v -> of(level, v));
    }

    private static Optional<Board> of(final ServerLevel level, final RecordView v) {
        if (v.released() || !v.targetFile().equals(TrellisWiring.PLOT) || !(v.identity().id() instanceof TargetId.Zone z)) return Optional.empty();
        return Optional.of(new StintBoard(v.identity(), new BoardWorld(level, z.corner(), z.size().getX(), z.size().getZ())));
    }

    /** Stint's records; empty between servers, when it has none to give. */
    private static Optional<StintRecords> records(final ServerLevel level) {
        try {
            return Optional.of(StintApi.records(level.getServer()));
        } catch (final IllegalStateException notRunning) {
            return Optional.empty();
        }
    }

    Optional<RecordView> record() {
        return records(world.level()).flatMap(r -> r.get(identity)).filter(v -> !v.released());
    }

    Optional<GardenRun> run() {
        final long now = world.level().getGameTime();
        // one that is over is asked for anew: another garden may have begun on its place
        if (kept != null && keptAt == now && kept.session().filter(s -> !s.over()).isPresent()) return Optional.of(kept);
        final Optional<GardenRun> run = records(world.level()).flatMap(r -> r.live(identity, GardenRun.class));
        kept = run.orElse(null);
        keptAt = now;
        return run;
    }

    @Override
    public Optional<GardenSession> play() {
        return run().flatMap(GardenRun::session).filter(s -> !s.over());
    }

    /** Over as soon as its step is resolved: one completed with nobody there waits for a touch, and its pests do not. */
    @Override
    public boolean gone() {
        return record().map(v -> v.steps().get(0).state() != StepState.PENDING).orElse(true);
    }

    @Override
    public boolean held() {
        return run().map(r -> world.level().getServer().overworld().getGameTime() - r.tickedAt <= STILL_AFTER).orElse(false);
    }

    @Override
    public boolean holds(final Player player) {
        return record().map(v -> v.holders().contains(player.getUUID())).orElse(false);
    }

    /** Asked of Stint too when the player holds it and it is not being played: one won, and waiting for a holder, is finished by it. */
    @Override
    public Optional<Component> join(final ServerPlayer player) {
        if (play().isPresent() && holds(player)) return Optional.empty();
        final BlockPos at = world.origin();
        return switch (StintApi.stints().touch(player, new Touched.Block(at, Direction.UP, Vec3.atCenterOf(at)))) {
            case StintStart.Refused r -> Optional.of(r.reason());
            case StintStart.NotThis n -> Optional.of(Component.translatable("trellis.refuse.not_holder"));
            default -> Optional.empty();
        };
    }

    @Override
    public void act(final ServerPlayer player, final GardenAct act) {
        if (StintApi.stints().act(player, identity, TrellisWiring.STEP, act) instanceof ActResult.Refused r) player.displayClientMessage(r.reason(), true);
    }

    @Override
    public boolean offerSeeds(final ServerPlayer player, final Tile tile) {
        return GardenRings.seeds(player, this, tile);
    }

    @Override
    public void offerPurchases(final ServerPlayer player, final Tile tile) {
        GardenRings.purchases(player, this, tile);
    }

    @Override
    public void report(final UUID pest, final PestState.Report report) {
        StintApi.stints().worldAct(identity, TrellisWiring.STEP, new GardenAct.PestReport(pest, report));
    }
}
