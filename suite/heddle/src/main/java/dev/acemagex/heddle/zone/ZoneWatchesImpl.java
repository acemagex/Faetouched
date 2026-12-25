package dev.acemagex.heddle.zone;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.DisturbanceCause;
import dev.acemagex.heddle.api.WatchRequest;
import dev.acemagex.heddle.api.ZoneDisturbance;
import dev.acemagex.heddle.api.ZoneWatch;
import dev.acemagex.heddle.api.ZoneWatches;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's {@link ZoneWatches} (the author's rule of 2026-12-11; api-sketch-0.9.md, section 7, "A held zone's watch"). A
 * change at a watched position is found three ways, never loading a chunk or keeping one loaded ({@link #loadedState}): at once, from NeoForge's
 * {@code BlockEvent.NeighborNotifyEvent}, which the game posts at a block that changed with neighbour updates (a break, a
 * placement, an explosion's blocks, a fluid flowing in, grass spreading); at the end of the tick, at every watched
 * position an event named (a mob's griefing, a piston's blocks: changes with no neighbour updates); and a little later,
 * by a check of the loaded watched positions, one budget shared by all watches. The cause comes from the events posted
 * just before a change (CauseBook). Internal.
 */
public final class ZoneWatchesImpl implements ZoneWatches {

    private static final Logger LOG = LogUtils.getLogger();
    /** Positions checked per server tick, shared by all watches in turn: one 64 x 16 x 64 watch alone is checked through about every 3 seconds. */
    static final int CHECK_PER_TICK = 1024;
    /** How long an event's cause is kept for the change that follows it: the tick of the event and the next. */
    static final int EVENT_TICKS = 1;
    /** How long a piston's cause is kept: until its moved blocks have landed (a piston's move takes 2 ticks). */
    static final int PISTON_TICKS = 4;
    /** How far from a piston its move can reach a block (12 pushed, the one beyond, and the piston's own head). */
    static final int PISTON_REACH = 14;

    private final List<Watch> watches = new ArrayList<>();
    private final Map<ServerLevel, CauseBook> causes = new HashMap<>();
    /** Watched positions an event named this tick, compared at the tick's end (a change with no neighbour updates). */
    private final Map<ServerLevel, Set<Long>> pending = new HashMap<>();
    private final Set<Watch> failedListeners = new java.util.HashSet<>();
    private int nextWatch;
    /** Positions left in the turn of the watch at {@code nextWatch}; -1 for a fresh turn. */
    private int turnLeft = -1;

    @Override
    public ZoneWatch watch(final WatchRequest request) {
        Objects.requireNonNull(request, "request");
        serverThread(request.level());
        final BoundingBox box = request.watched();
        if (box.minY() < request.level().getMinBuildHeight() || box.maxY() >= request.level().getMaxBuildHeight()) {
            throw new IllegalArgumentException("a watched box must lie within the build height");
        }
        final Watch w = new Watch(request, new WatchGrid<>(box));
        // the expected state: the box as it is now, where loaded
        for (int i = 0; i < w.grid.size(); i++) {
            final int[] p = w.grid.at(i);
            final BlockPos pos = new BlockPos(p[0], p[1], p[2]);
            final BlockState now = loadedState(request.level(), pos);
            if (now != null) w.grid.expect(i, now);
        }
        watches.add(w);
        return w;
    }

    @Override
    public void noteCause(final ServerLevel level, final BlockPos pos, final ResourceLocation key, @Nullable final Entity by, final int ticks) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(key, "key");
        if (ticks < 1 || ticks > MAX_NOTE_TICKS) throw new IllegalArgumentException("a noted cause lasts 1 to " + MAX_NOTE_TICKS + " ticks, not " + ticks);
        serverThread(level);
        if (!watched(level, pos)) return;
        book(level).noteKey(pos.asLong(), key, by, level.getGameTime() + ticks);
        pending.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(pos.asLong());
    }

    /** How many watches run (for debug and tests). */
    public int count() {
        return watches.size();
    }

    /** One tick of the shared check: what each watch checks, whose turn it is next, and how much of that turn is left. */
    record Turn(int[] share, int next, int left) { }

    /**
     * The tick's check budget spent in turn: the watch whose turn it is checks until it has been through its whole box once
     * ({@code left} positions remain of its turn; -1 for a fresh turn), then the turn passes to the next; a stopped watch
     * (size 0) is passed over. So every watch is checked through once a round, and a round lasts the watches' total size
     * divided by the budget, in ticks. Pure, for the tests.
     */
    static Turn turn(final int[] sizes, final int start, final int left, final int budget) {
        final int n = sizes.length;
        final int[] share = new int[n];
        if (n == 0) return new Turn(share, 0, -1);
        int i = Math.floorMod(start, n);
        int rem = left < 0 ? sizes[i] : Math.min(left, sizes[i]);
        int b = budget;
        int passed = 0;
        while (b > 0 && passed < n) {
            final int take = Math.min(b, rem);
            share[i] += take;
            b -= take;
            rem -= take;
            if (rem == 0) {
                i = (i + 1) % n;
                rem = sizes[i];
                passed++;
            }
        }
        return new Turn(share, i, rem);
    }

    // ---------- causes, from the events before a change ----------

    private CauseBook book(final ServerLevel level) {
        return causes.computeIfAbsent(level, l -> new CauseBook());
    }

    private boolean watched(final ServerLevel level, final BlockPos pos) {
        for (final Watch w : watches) if (w.level == level && w.grid.contains(pos.getX(), pos.getY(), pos.getZ())) return true;
        return false;
    }

    private boolean near(final ServerLevel level, final BlockPos pos, final int reach) {
        for (final Watch w : watches) {
            final BoundingBox b = w.grid.box();
            if (w.level == level && pos.getX() >= b.minX() - reach && pos.getX() <= b.maxX() + reach && pos.getY() >= b.minY() - reach
                    && pos.getY() <= b.maxY() + reach && pos.getZ() >= b.minZ() - reach && pos.getZ() <= b.maxZ() + reach) return true;
        }
        return false;
    }

    /** Notes a cause at a watched position, and compares it at the end of this tick. */
    private void note(final ServerLevel level, final BlockPos pos, final DisturbanceCause cause, @Nullable final Entity by, final int ticks) {
        if (!watched(level, pos)) return;
        book(level).note(pos.asLong(), cause, by, level.getGameTime() + ticks);
        pending.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(pos.asLong());
    }

    /** BlockEvent.BreakEvent, at the lowest priority, not cancelled: a player's break. */
    public void onBreak(final BlockEvent.BreakEvent e) {
        if (watches.isEmpty() || e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        note(level, e.getPos(), DisturbanceCause.PLAYER, e.getPlayer(), EVENT_TICKS);
    }

    /** BlockEvent.EntityPlaceEvent (and its multi form), at the lowest priority, not cancelled. */
    public void onPlace(final BlockEvent.EntityPlaceEvent e) {
        if (watches.isEmpty() || e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        final Entity who = e.getEntity();
        final DisturbanceCause cause = who instanceof ServerPlayer ? DisturbanceCause.PLAYER : who != null ? DisturbanceCause.MOB : DisturbanceCause.UNKNOWN;
        if (e instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (final BlockSnapshot s : multi.getReplacedBlockSnapshots()) note(level, s.getPos(), cause, who, EVENT_TICKS);
        } else {
            note(level, e.getPos(), cause, who, EVENT_TICKS);
        }
    }

    /** ExplosionEvent.Detonate, at the lowest priority: the blocks it will take, after the guards have spared theirs. */
    public void onDetonate(final ExplosionEvent.Detonate e) {
        if (watches.isEmpty() || !(e.getLevel() instanceof ServerLevel level)) return;
        final Entity by = e.getExplosion().getIndirectSourceEntity();   // whoever caused it (the player who lit it), if anyone
        for (final BlockPos p : e.getAffectedBlocks()) note(level, p, DisturbanceCause.EXPLOSION, by, EVENT_TICKS);
    }

    /**
     * PistonEvent.Pre, at the lowest priority, not cancelled: the blocks it pushes or destroys and where they go. The
     * structure is resolved (a cost NeoForge's event makes anew on each call) only for a piston within reach of a watch.
     */
    public void onPiston(final PistonEvent.Pre e) {
        if (watches.isEmpty() || e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !near(level, e.getPos(), PISTON_REACH)) return;
        note(level, e.getFaceOffsetPos(), DisturbanceCause.PISTON, null, PISTON_TICKS);
        final PistonStructureResolver r = e.getStructureHelper();
        if (r == null || !r.resolve()) return;
        final Direction d = r.getPushDirection();
        for (final BlockPos p : r.getToPush()) {
            note(level, p, DisturbanceCause.PISTON, null, PISTON_TICKS);
            note(level, p.relative(d), DisturbanceCause.PISTON, null, PISTON_TICKS);
        }
        for (final BlockPos p : r.getToDestroy()) note(level, p, DisturbanceCause.PISTON, null, PISTON_TICKS);
    }

    /** BlockEvent.FluidPlaceBlockEvent, at the lowest priority: a block a fluid makes. */
    public void onFluidPlace(final BlockEvent.FluidPlaceBlockEvent e) {
        if (watches.isEmpty() || !(e.getLevel() instanceof ServerLevel level)) return;
        note(level, e.getPos(), DisturbanceCause.FLUID, null, EVENT_TICKS);
    }

    /**
     * EntityMobGriefingEvent: a mob may change a block (a sheep grazing eats the grass under it or in its block, in the same
     * call). The two positions are first compared as they are, so an earlier change is not put on the mob; then noted, and
     * compared again at the tick's end. The game posts this event every tick or two for many mobs whatever they then do (an
     * item-picking mob, a snow golem, an enderman's goals), so the cause lasts only this tick and the next.
     */
    public void onMobGriefing(final EntityMobGriefingEvent e) {
        if (watches.isEmpty() || !(e.getEntity().level() instanceof ServerLevel level)) return;
        final BlockPos at = e.getEntity().blockPosition();
        final BlockPos below = at.below();
        if (!watched(level, at) && !watched(level, below)) return;
        compareNow(level, at);
        compareNow(level, below);
        guessMob(level, at, e.getEntity());
        guessMob(level, below, e.getEntity());
    }

    /**
     * A griefing check at a watched position: noted as MOB, replacing any note there, as in 0.10.0 (the default); with the
     * server setting {@code mob_guess_yields} on (0.11.0), a guess noted only where nothing else is noted and no plant grows
     * this tick. The position is queued for the end-of-tick compare either way, so a change the mob makes in the same call
     * is found.
     */
    private void guessMob(final ServerLevel level, final BlockPos pos, final Entity by) {
        if (!watched(level, pos)) return;
        if (dev.acemagex.heddle.ServerConfig.mobGuessYields()) {
            book(level).guessMob(pos.asLong(), by, level.getGameTime() + EVENT_TICKS, level.getGameTime());
        } else {
            book(level).note(pos.asLong(), DisturbanceCause.MOB, by, level.getGameTime() + EVENT_TICKS);   // as before 0.11.0, the default
        }
        pending.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(pos.asLong());
    }

    /**
     * CropGrowEvent.Pre (0.11.0): a plant may grow this tick (the game's crops, stems, berries, cocoa, nether wart, sugar
     * cane, cactus, bamboo, chorus and growing plants post it). The event's position is not always the one that changes
     * (sugar cane and bamboo grow above it, a cactus's and a chorus flower's event is above the block that changes, a
     * stem's fruit lands beside it, a growing plant's old head is below it, or above it for vines that grow down), so a
     * mob's guess is dropped, and kept out until
     * the tick ends, over the box {@link #growthBox} names. Posted before the plant changes, whatever the result.
     */
    public void onCropGrow(final CropGrowEvent.Pre e) {
        if (!dev.acemagex.heddle.ServerConfig.mobGuessYields()) return;   // off by default: the author kept today's behaviour (2026-12-12)
        if (watches.isEmpty() || !(e.getLevel() instanceof ServerLevel level) || !near(level, e.getPos(), 2)) return;
        final CauseBook book = book(level);
        for (final long p : growthBox(e.getPos().asLong())) {
            if (watched(level, BlockPos.of(p))) book.growing(p, level.getGameTime());
        }
    }

    /** The positions a plant's growth may change around its event's position: x and z -1 to +1, y -2 to +1 (36). */
    static long[] growthBox(final long pos) {
        final BlockPos at = BlockPos.of(pos);
        final long[] out = new long[36];
        int i = 0;
        for (int dy = -2; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            out[i++] = BlockPos.asLong(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
        }
        return out;
    }

    // ---------- finding a change ----------

    /**
     * The state at a position whose chunk is fully loaded now, else null. Never {@code level.getBlockState} on a tick, even
     * after {@code isLoaded}: on a server that read asks for the chunk and takes a ticket for it ({@code TicketType.UNKNOWN})
     * before looking whether it is there. The ticket lasts a tick, so a chunk read again every tick never unloads: with at most
     * {@link #CHECK_PER_TICK} positions watched in all, a zone stayed loaded for as long as its watch lasted (B-202); with more,
     * it depended on the boxes. {@code getChunkNow} takes none.
     */
    @Nullable
    static BlockState loadedState(final ServerLevel level, final BlockPos pos) {
        final LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    /**
     * With no cause noted, whether a change is put down to a fluid coming in: the position holds a fluid now, and not the
     * same fluid as before. Still and flowing water are the same fluid ({@code Fluid.isSame}), so a source forming or water
     * flowing within a watched box is no fluid coming in (0.11.0; in 0.10.0 the two were told apart by identity).
     */
    static boolean fluidCameIn(final boolean holdsFluid, final boolean sameFluid) {
        return holdsFluid && !sameFluid;
    }

    /** Compares one position in every live watch holding it (a listener may stop a watch, so a copy is walked, only on a hit). */
    private void compareNow(final ServerLevel level, final BlockPos pos) {
        boolean hit = false;
        for (final Watch w : watches) {
            if (w.level == level && w.live && w.grid.contains(pos.getX(), pos.getY(), pos.getZ())) {
                hit = true;
                break;
            }
        }
        if (!hit) return;
        for (final Watch w : List.copyOf(watches)) {
            if (w.level == level && w.live && w.grid.contains(pos.getX(), pos.getY(), pos.getZ())) w.compareAt(pos);
        }
    }

    /** BlockEvent.NeighborNotifyEvent: posted at a block that changed with neighbour updates; compared at once. */
    public void onNeighborNotify(final BlockEvent.NeighborNotifyEvent e) {
        if (watches.isEmpty() || !(e.getLevel() instanceof ServerLevel level)) return;
        compareNow(level, e.getPos());
    }

    /** At the end of every server tick: the positions events named are compared; the shared check moves on; old causes expire. */
    public void onServerTick() {
        if (!pending.isEmpty()) {
            final Map<ServerLevel, Set<Long>> now = new HashMap<>(pending);
            pending.clear();
            for (final Map.Entry<ServerLevel, Set<Long>> p : now.entrySet()) {
                for (final long pos : p.getValue()) compareNow(p.getKey(), BlockPos.of(pos));
            }
        }
        if (!watches.isEmpty()) {
            final List<Watch> ws = List.copyOf(watches);
            final int[] sizes = new int[ws.size()];
            for (int i = 0; i < sizes.length; i++) sizes[i] = ws.get(i).live ? ws.get(i).grid.size() : 0;
            final Turn t = turn(sizes, nextWatch, turnLeft, CHECK_PER_TICK);
            for (int k = 0; k < ws.size(); k++) {
                final int i = (nextWatch + k) % ws.size();
                if (t.share()[i] > 0) ws.get(i).checkSome(t.share()[i]);
            }
            nextWatch = t.next();
            turnLeft = t.left();
        }
        for (final Map.Entry<ServerLevel, CauseBook> c : causes.entrySet()) c.getValue().expire(c.getKey().getGameTime());
    }

    /** LevelEvent.Unload: a level taken away while the server runs keeps no watch, and nothing here keeps the level. */
    public void onLevelUnload(final ServerLevel level) {
        for (final Watch w : List.copyOf(watches)) if (w.level == level) w.stop();
        causes.remove(level);
        pending.remove(level);
    }

    public void onServerStopped() {
        for (final Watch w : watches) w.live = false;
        watches.clear();
        causes.clear();
        pending.clear();
        failedListeners.clear();
        nextWatch = 0;
        turnLeft = -1;
    }

    private static void serverThread(final ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Heddle: a zone watch is used on the server thread only");
    }

    private final class Watch implements ZoneWatch {
        final WatchRequest request;
        final ServerLevel level;
        final WatchGrid<BlockState> grid;
        boolean live = true;
        int cursor;

        Watch(final WatchRequest request, final WatchGrid<BlockState> grid) {
            this.request = request;
            this.level = request.level();
            this.grid = grid;
        }

        @Override
        public BoundingBox watched() {
            return grid.box();
        }

        @Override
        public boolean live() {
            return live;
        }

        private int indexOf(final BlockPos pos) {
            if (!grid.contains(pos.getX(), pos.getY(), pos.getZ())) throw new IllegalArgumentException("not a watched position: " + pos.toShortString());
            return grid.index(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public void setExpected(final BlockPos pos, final BlockState state) {
            serverThread(level);
            grid.expect(indexOf(Objects.requireNonNull(pos, "pos")), Objects.requireNonNull(state, "state"));
        }

        @Override
        public void place(final BlockPos pos, final BlockState state) {
            setExpected(pos, state);
            level.setBlock(pos, state, 3);
        }

        @Override
        public void check() {
            serverThread(level);
            checkSome(grid.size());
        }

        @Override
        public void stop() {
            live = false;
            watches.remove(this);
            failedListeners.remove(this);
        }

        void checkSome(final int n) {
            final int count = Math.min(n, grid.size());
            for (int k = 0; k < count && live; k++) {
                final int i = cursor;
                cursor = (cursor + 1) % grid.size();
                final int[] p = grid.at(i);
                final BlockPos pos = new BlockPos(p[0], p[1], p[2]);
                compare(i, pos);
            }
        }

        void compareAt(final BlockPos pos) {
            compare(grid.index(pos.getX(), pos.getY(), pos.getZ()), pos);
        }

        /** Nothing is done at a position whose chunk is not there: what is expected stays, and is compared when it loads again. */
        private void compare(final int index, final BlockPos pos) {
            final BlockState found = loadedState(level, pos);
            if (found == null) return;
            final BlockState was = grid.compare(index, found);
            if (was == null) return;
            final CauseBook.Noted noted = book(level).at(pos.asLong(), level.getGameTime());
            DisturbanceCause cause;
            Entity by = null;
            if (noted != null) {
                cause = noted.cause();
                by = noted.by() instanceof Entity e ? e : null;
            } else if (fluidCameIn(!found.getFluidState().isEmpty(), found.getFluidState().getType().isSame(was.getFluidState().getType()))) {
                cause = DisturbanceCause.FLUID;   // a fluid came in (flowing in from beside); a fluid's level changing is not this
            } else {
                cause = DisturbanceCause.UNKNOWN;
            }
            try {
                final Optional<ResourceLocation> key = noted != null && noted.key() != null ? Optional.of(noted.key()) : Optional.empty();
                request.listener().disturbed(new ZoneDisturbance(this, pos, was, found, cause, Optional.ofNullable(by), key));
            } catch (final RuntimeException ex) {
                if (failedListeners.add(this)) LOG.error("Heddle: the zone watch listener of {} failed; it keeps its watch", request.owner(), ex);
            }
        }
    }

}
