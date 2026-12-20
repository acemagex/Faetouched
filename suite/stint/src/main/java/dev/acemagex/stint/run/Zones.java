package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.DisturbanceCause;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.WatchRequest;
import dev.acemagex.heddle.api.ZoneDisturbance;
import dev.acemagex.heddle.api.ZoneWatch;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.data.Defs.TargetFile;
import dev.acemagex.stint.record.Expected;
import dev.acemagex.stint.record.Rec;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Each held zone, watched through Heddle's zone watch from the stint's begin to its end, held or not (the author,
 * 2026-12-11: "if the zone is broken or intruded on, it stops the stint as a failure"). Stint's own changes go through
 * {@code place} and {@code setExpected} and are written into the record's expected blocks, so after a restart the
 * watch starts again and the world is compared with what was expected while the server was down. Heddle's watches are
 * not saved. Server thread only.
 */
public final class Zones {

    public static final ResourceLocation OWNER = ResourceLocation.fromNamespaceAndPath("stint", "held_zone");

    private final Engine engine;
    private final Map<String, ZoneWatch> watches = new HashMap<>();
    /** Zone records to watch again once their box is loaded (after a restart). */
    private final Map<String, Rec> later = new LinkedHashMap<>();

    Zones(final Engine engine) {
        this.engine = engine;
    }

    /** The box watched: the zone's box and its target file's layers above. */
    static BoundingBox watched(final TargetId.Zone z, final int above) {
        return BoundingBox.fromCorners(z.corner(), z.corner().offset(z.size().getX() - 1, z.size().getY() - 1 + above, z.size().getZ() - 1));
    }

    /** A zone stint begins: its expected blocks are the box as it is now, and the watch starts. */
    void watch(final Rec r, final TargetFile tf) {
        if (!(r.identity().id() instanceof TargetId.Zone z)) return;
        final Optional<ServerLevel> level = engine.level(r);
        if (level.isEmpty()) return;
        final BoundingBox box = watched(z, tf.watchAbove());
        r.expected = Expected.capture(box, level.get()::getBlockState);
        start(r, level.get(), box);
        engine.file().setDirty();
    }

    /** One of the zone's chunks unloaded: the watch stops (a watch over unloaded positions takes them as found), and starts again when all is back. */
    void unloaded(final Rec r) {
        final ZoneWatch w = watches.remove(r.identity().asKey());
        if (w != null) w.stop();
        later.put(r.identity().asKey(), r);
    }

    void rewatchLater(final Rec r) {
        later.put(r.identity().asKey(), r);
    }

    private void start(final Rec r, final ServerLevel level, final BoundingBox box) {
        // the watch alone: why a live record is to fail (failing) outlives an unload, until it has
        final ZoneWatch was = watches.remove(r.identity().asKey());
        if (was != null) was.stop();
        later.remove(r.identity().asKey());
        final ZoneWatch w = HeddleApi.zoneWatches().watch(new WatchRequest(OWNER, level, box, d -> disturbed(r, d)));
        watches.put(r.identity().asKey(), w);
    }

    /**
     * The author's C12 rule, which Stint applies itself: "intruded on" means the zone's blocks changing; the blocks the
     * holder expects are compared, and "in the air above the plot only changes with a cause count". So a change at a
     * position expected to be air counts only when Heddle names its cause (a player, an explosion, a fluid, a piston, a
     * mob); an unnamed one (snow forming, a vine growing) does not, and becomes the expected block there. And since the
     * rule compares the block the holder expects, an unnamed change that keeps the block and its fluid and changes only
     * the block's properties (grass turning snowy under that snow) does not count either (proposed in B-142, accepted by the author 2026-12-12: "A change can count only if a known cause made it. That's fine for now."). Any
     * other change counts: a block replaced, a fluid coming in, anything Heddle names a cause for.
     */
    static boolean counts(final BlockState expected, final BlockState found, final DisturbanceCause cause) {
        if (cause != DisturbanceCause.UNKNOWN) return true;
        if (expected.isAir()) return false;
        return expected.getBlock() != found.getBlock() || !expected.getFluidState().getType().isSame(found.getFluidState().getType());
    }

    private void disturbed(final Rec r, final ZoneDisturbance d) {
        // 0.9.0: found inside a live mechanic's own call: the stint never ends there, but once it returns
        engine.lives().afterCalls(r, () -> disturbedNow(r, d));
    }

    /**
     * Live records disturbed while part of their zone was not loaded: why they fail, once all of it is (0.9.0). Kept
     * through an unload, since what counted only by its cause (water, a player's block in the air above) is nothing the
     * comparison finds again; not saved, so one waiting when the server stops is judged by that comparison alone.
     */
    private final Map<String, Component> failing = new LinkedHashMap<>();

    private void disturbedNow(final Rec r, final ZoneDisturbance d) {
        if (!engine.alive(r) || r.released) return;
        if (!counts(d.expected(), d.found(), d.cause())) {
            // told after the mechanic's call (0.9.0), which may have expected another block there since: that one stands
            if (r.expected != null && d.expected().equals(r.expected.at(d.pos()))) r.expected.set(d.pos(), d.found());
            engine.file().setDirty();
            return;
        }
        final Component cause = Component.translatable("stint.zone.disturbed." + causeKey(d.cause()), d.pos().toShortString());
        if (engine.lives().live(r) && !watched(r)) {
            // its mechanic is told of the end, and puts the place in order, only with the whole of it loaded
            failing.putIfAbsent(r.identity().asKey(), cause);
            return;
        }
        engine.end(r, StintEndReason.FAILED, Optional.of(cause), Optional.empty());
    }

    private static String causeKey(final DisturbanceCause c) {
        return switch (c) {
            case PLAYER -> "player";
            case EXPLOSION -> "explosion";
            case FLUID -> "fluid";
            case PISTON -> "piston";
            case MOB -> "mob";
            default -> "unknown";
        };
    }

    void stop(final Rec r) {
        final ZoneWatch w = watches.remove(r.identity().asKey());
        if (w != null) w.stop();
        later.remove(r.identity().asKey());
        failing.remove(r.identity().asKey());
    }

    /**
     * Whether the zone is watched now: every chunk of its box loaded, and compared with its expected blocks since (0.9.0).
     * The chunks are asked too: one stops counting as loaded some ticks before its unload is told.
     */
    boolean watched(final Rec r) {
        if (!watches.containsKey(r.identity().asKey()) || r.expected == null) return false;
        final Optional<ServerLevel> level = engine.level(r);
        return level.isPresent() && loaded(level.get(), r.expected.box());
    }

    /** Whether a position is in the record's watched box (0.9.0). */
    boolean inside(final Rec r, final BlockPos pos) {
        return r.expected != null && r.expected.box().isInside(pos);
    }

    /** A live mechanic's own block (0.9.0): expected, then set with clients told and no neighbour or shape updates, so nothing beside it pops. */
    void placeQuietly(final Rec r, final ServerLevel level, final BlockPos pos, final BlockState state) {
        setExpected(r, pos, state);
        level.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
    }

    void setExpected(final Rec r, final BlockPos pos, final BlockState state) {
        if (r.expected != null) r.expected.set(pos, state);
        final ZoneWatch w = watches.get(r.identity().asKey());
        if (w != null) w.setExpected(pos, state);
        engine.file().setDirty();
    }

    void place(final Rec r, final ServerLevel level, final BlockPos pos, final BlockState state) {
        if (r.expected != null) r.expected.set(pos, state);
        final ZoneWatch w = watches.get(r.identity().asKey());
        if (w != null) w.place(pos, state);
        else if (level.isLoaded(pos)) level.setBlockAndUpdate(pos, state);
        engine.file().setDirty();
    }

    /** Each tick: a zone waiting to be watched again whose box is loaded is compared with its expected blocks, then watched. */
    void tick() {
        for (final Map.Entry<String, Component> f : List.copyOf(failing.entrySet())) {
            final Optional<Rec> r = engine.recordByKey(f.getKey());
            if (r.isPresent() && !watched(r.get())) continue;
            failing.remove(f.getKey());
            r.ifPresent(x -> engine.end(x, StintEndReason.FAILED, Optional.of(f.getValue()), Optional.empty()));
        }
        if (later.isEmpty()) return;
        for (final Rec r : later.values().toArray(Rec[]::new)) {
            if (!engine.alive(r) || r.expected == null) {
                later.remove(r.identity().asKey());
                continue;
            }
            final Optional<ServerLevel> level = engine.level(r);
            if (level.isEmpty() || !loaded(level.get(), r.expected.box())) continue;
            later.remove(r.identity().asKey());
            final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            BlockPos changed = null;
            for (int i = 0; i < r.expected.size(); i++) {
                r.expected.pos(i, p);
                final BlockState found = level.get().getBlockState(p);
                if (found.equals(r.expected.at(i))) continue;
                // nothing names a cause for what changed while unwatched: at an expected-air position it does not count (C12)
                if (!counts(r.expected.at(i), found, DisturbanceCause.UNKNOWN)) {
                    r.expected.set(p, found);
                    engine.file().setDirty();
                    continue;
                }
                changed = p.immutable();
                break;
            }
            final Component waiting = failing.remove(r.identity().asKey());
            if (changed != null || waiting != null) {
                // 0.9.0: watched again and its state read in first, so a live mechanic hears the end and can clear the place
                if (engine.lives().live(r)) {
                    start(r, level.get(), r.expected.box());
                    engine.lives().readIn(r);
                }
                engine.end(r, StintEndReason.FAILED, Optional.of(waiting != null ? waiting
                        : Component.translatable("stint.zone.changed_while_down", changed.toShortString())), Optional.empty());
                continue;
            }
            start(r, level.get(), r.expected.box());
            // 0.9.0: the whole zone is back and compared: a live session's state is read in, and its mechanic told
            engine.lives().loaded(r);
            // and a deadline that passed meanwhile is met before anything else: a session whose data did not load for a
            // while has none waiting in the queue any more
            if (engine.lives().live(r)) engine.resolveDue(r);
        }
    }

    static boolean loaded(final ServerLevel level, final BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    /** At server stop: every watch ends with the server. */
    public void stopAll() {
        watches.values().forEach(ZoneWatch::stop);
        watches.clear();
        later.clear();
        failing.clear();
    }
}
