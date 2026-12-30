package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.Effects;
import dev.acemagex.heddle.api.TargetId;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The effect slot's server side (H7): {@code heddle:effect} to every player tracking the anchor's place: the players
 * the chunk holding the point is sent to; for an entity point the entity's trackers and itself (with one player left
 * out, the players its chunk is sent to). Internal.
 */
public final class EffectService implements Effects {

    /** 0.11.0: the pairs of dimensions an effect's free point was played across, each logged once. */
    private static final java.util.Set<String> WRONG_DIMENSION = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public void play(final ServerLevel level, final EffectCall call) {
        send(level, call, null);
    }

    @Override
    public void play(final ServerLevel level, final EffectCall call, final ServerPlayer except) {
        send(level, call, Objects.requireNonNull(except, "except"));
    }

    @Override
    public void play(final ServerPlayer player, final EffectCall call) {
        PacketDistributor.sendToPlayer(Objects.requireNonNull(player, "player"), new ScenePayloads.Effect(Objects.requireNonNull(call, "call")));
    }

    private static void send(final ServerLevel level, final EffectCall call, final ServerPlayer except) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(call, "call");
        sendTo(level, call, except, new ScenePayloads.Effect(call));
    }

    /** 0.10.0's recipients for a call's anchor, for any payload (0.11.0: an effect run's too). False when nobody can be. */
    static boolean sendTo(final ServerLevel level, final EffectCall call, final ServerPlayer except, final net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        final Set<ServerPlayer> to = new LinkedHashSet<>();
        switch (call.at()) {
            case Anchor.Face f -> to.addAll(level.getChunkSource().chunkMap.getPlayers(new ChunkPos(f.pos()), false));
            case Anchor.ZonePoint z -> {
                if (!(call.target().id() instanceof TargetId.Zone zone)) return false;
                final BlockPos at = BlockPos.containing(Vec3.atLowerCornerOf(zone.corner()).add(z.offset()));
                to.addAll(level.getChunkSource().chunkMap.getPlayers(new ChunkPos(at), false));
            }
            case Anchor.EntityPoint p -> {
                final Entity e = level.getEntity(p.uuid());
                if (e == null || e.isRemoved()) return false;
                if (except == null) {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, payload);
                    return true;
                }
                to.addAll(level.getChunkSource().chunkMap.getPlayers(e.chunkPosition(), false));
                if (e instanceof ServerPlayer sp) to.add(sp);
            }
            // 0.11.0: a free point, in this level's dimension only, to the players its chunk is sent to
            case Anchor.Point p -> {
                if (!level.dimension().equals(p.dimension())) {
                    if (WRONG_DIMENSION.add(level.dimension().location() + ">" + p.dimension().location())) {
                        org.slf4j.LoggerFactory.getLogger(EffectService.class).warn("Heddle: an effect at a free point in {} played in {}; nothing sent",
                                p.dimension().location(), level.dimension().location());
                    }
                    return false;
                }
                to.addAll(level.getChunkSource().chunkMap.getPlayers(new ChunkPos(BlockPos.containing(p.pos())), false));
            }
        }
        if (except != null) to.remove(except);
        for (final ServerPlayer p : to) PacketDistributor.sendToPlayer(p, payload);
        return true;
    }

    // ---------- 0.11.0: effect runs (suite/heddle/docs/scenes-picking-and-effects.md) ----------

    private final java.util.Map<ServerLevel, RunBook> books = new java.util.HashMap<>();
    private final java.util.concurrent.atomic.AtomicLong ids = new java.util.concurrent.atomic.AtomicLong();

    private RunBook book(final ServerLevel level) {
        return books.computeIfAbsent(level, l -> new RunBook());
    }

    @Override
    public void play(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run) {
        once(level, run, null);
    }

    @Override
    public void play(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run, final ServerPlayer except) {
        once(level, run, Objects.requireNonNull(except, "except"));
    }

    private static void once(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run, final ServerPlayer except) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(run, "run");
        if (run.ticks() != 0) throw new IllegalArgumentException("play takes a run played once (ticks 0); start a timed one");
        if (elsewhere(level, run)) return;
        sendTo(level, run.call(), except, new ScenePayloads.EffectRunMsg(0, run, 0));
    }

    /**
     * Whether either of a run's anchors is a free point in another dimension than this level's: such a run is never sent
     * (no client here could draw it), and the pair of dimensions is logged once.
     */
    private static boolean elsewhere(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run) {
        Anchor.Point off = null;
        if (run.call().at() instanceof Anchor.Point p && !p.dimension().equals(level.dimension())) off = p;
        else if (run.to().isPresent() && run.to().get() instanceof Anchor.Point q && !q.dimension().equals(level.dimension())) off = q;
        if (off == null) return false;
        if (WRONG_DIMENSION.add(level.dimension().location() + ">" + off.dimension().location())) {
            org.slf4j.LoggerFactory.getLogger(EffectService.class).warn("Heddle: an effect run with a free point in {} played in {}; nothing sent",
                    off.dimension().location(), level.dimension().location());
        }
        return true;
    }

    @Override
    public dev.acemagex.heddle.api.EffectHandle start(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run) {
        return begin(level, run, null);
    }

    @Override
    public dev.acemagex.heddle.api.EffectHandle start(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run, final ServerPlayer except) {
        return begin(level, run, Objects.requireNonNull(except, "except"));
    }

    private dev.acemagex.heddle.api.EffectHandle begin(final ServerLevel level, final dev.acemagex.heddle.api.EffectRun run, final ServerPlayer except) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(run, "run");
        if (run.ticks() < 1) throw new IllegalArgumentException("start takes a timed run (ticks 1 or more); play one played once");
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Heddle: an effect run is started on the server thread only");
        // a run with a free point in another dimension is never played here: nothing sent, no book, a handle already ended
        final long id = ids.incrementAndGet();
        if (elsewhere(level, run)) return new RunHandle(level, id, run);
        final long now = level.getGameTime();
        final RunBook.Live live = new RunBook.Live(id, run, now + run.ticks(), except == null ? null : except.getUUID());
        book(level).add(live);
        sendTo(level, run.call(), except, new ScenePayloads.EffectRunMsg(id, run, run.ticks()));
        return new RunHandle(level, id, run);
    }

    private final class RunHandle implements dev.acemagex.heddle.api.EffectHandle {
        private final ServerLevel level;
        private final long id;
        private final dev.acemagex.heddle.api.EffectRun run;

        RunHandle(final ServerLevel level, final long id, final dev.acemagex.heddle.api.EffectRun run) {
            this.level = level;
            this.id = id;
            this.run = run;
        }

        @Override
        public dev.acemagex.heddle.api.EffectRun run() {
            return run;
        }

        private void serverThread() {
            if (!level.getServer().isSameThread()) throw new IllegalStateException("Heddle: an effect run's handle is used on the server thread only");
        }

        @Override
        public boolean live() {
            serverThread();
            final RunBook b = books.get(level);
            final RunBook.Live l = b == null ? null : b.get(id);
            return l != null && l.end() > level.getGameTime();
        }

        @Override
        public int ticksLeft() {
            serverThread();
            final RunBook b = books.get(level);
            final RunBook.Live l = b == null ? null : b.get(id);
            return l == null ? 0 : l.ticksLeft(level.getGameTime());
        }

        @Override
        public void stop() {
            serverThread();
            final RunBook b = books.get(level);
            if (b != null && b.remove(id)) PacketDistributor.sendToPlayersInDimension(level, new ScenePayloads.EffectStop(id));
        }
    }

    /** Each server tick (post): runs over are forgotten (clients end them by their own count), and runs on a removed entity end. */
    public void onServerTick() {
        for (final java.util.Map.Entry<ServerLevel, RunBook> e : books.entrySet()) {
            final ServerLevel level = e.getKey();
            e.getValue().expire(level.getGameTime());
        }
    }

    /** An entity left its level for good: its runs end everywhere. */
    public void onEntityRemoved(final Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        final RunBook b = books.get(level);
        if (b == null) return;
        for (final long id : b.onEntityAny(entity.getUUID())) if (b.remove(id)) PacketDistributor.sendToPlayersInDimension(level, new ScenePayloads.EffectStop(id));
    }

    /** A player respawned or changed dimension: the runs on them end (a player never tracks their own entity). */
    public void onPlayerMoved(final ServerPlayer player) {
        for (final java.util.Map.Entry<ServerLevel, RunBook> e : books.entrySet()) {
            for (final long id : e.getValue().onEntityAny(player.getUUID())) {
                if (e.getValue().remove(id)) {
                    PacketDistributor.sendToPlayersInDimension(e.getKey(), new ScenePayloads.EffectStop(id));
                    PacketDistributor.sendToPlayer(player, new ScenePayloads.EffectStop(id));
                }
            }
        }
    }

    /** A chunk was sent to a player: the live runs anchored in it, with the ticks left (ChunkWatchEvent.Sent). */
    public void onChunkSent(final ServerPlayer player, final ServerLevel level, final ChunkPos chunk) {
        final RunBook b = books.get(level);
        if (b == null) return;
        final long now = level.getGameTime();
        for (final RunBook.Live l : b.inChunk(chunk, player.getUUID(), now)) {
            PacketDistributor.sendToPlayer(player, new ScenePayloads.EffectRunMsg(l.id(), l.run(), l.ticksLeft(now)));
        }
    }

    /** A player started tracking an entity: the live runs on it, with the ticks left (PlayerEvent.StartTracking). */
    public void onStartTracking(final ServerPlayer player, final Entity target) {
        if (!(target.level() instanceof ServerLevel level)) return;
        final RunBook b = books.get(level);
        if (b == null) return;
        final long now = level.getGameTime();
        for (final RunBook.Live l : b.onEntity(target.getUUID(), player.getUUID(), now)) {
            PacketDistributor.sendToPlayer(player, new ScenePayloads.EffectRunMsg(l.id(), l.run(), l.ticksLeft(now)));
        }
    }

    public void onLevelUnload(final ServerLevel level) {
        books.remove(level);
    }

    public void onServerStopped() {
        books.clear();
    }
}
