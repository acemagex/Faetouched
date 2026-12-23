package dev.acemagex.heddle.hold;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ChunkHolds;
import dev.acemagex.heddle.api.HoldListener;
import dev.acemagex.heddle.api.HoldRequest;
import dev.acemagex.heddle.api.HoldView;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The chunk holds on the running server (0.22.0): keeps the line ({@link HoldBook}, saved by {@link HoldFile}), and at the
 * end of each tick sets the places' clocks, tells their services what changed, and makes NeoForge's forced chunks match
 * what the held places want ({@link HoldPlan}).
 *
 * <p>NeoForge's ticket controller is used for the tickets because a level with forced chunks known to NeoForge goes on
 * ticking its entities and block entities with no player in it. One ticket per chunk, owned by the chunk's own corner, so
 * two holds that share a chunk never let go of it for each other. The tickets NeoForge saved are thrown away when a level
 * loads: the line is the one record. Internal.
 */
public final class ChunkHoldsImpl implements ChunkHolds {

    private static final Logger LOG = LogUtils.getLogger();
    /** How long a saved hold's chunk may be loaded before its service must have asked for it again. */
    static final int CONFIRM_TICKS = 200;
    /** How often what the save says of the land is taken in, and the unconfirmed are looked at. */
    private static final int ROUND = 20;

    /** What is forced in one level, and what is still to be. */
    private static final class Place {
        final Explored explored;
        final LongSet forced = new LongOpenHashSet();
        final LongList waiting = new LongArrayList();

        Place(final Explored explored) {
            this.explored = explored;
        }
    }

    private final TicketController controller = new TicketController(ResourceLocation.fromNamespaceAndPath("heddle", "holds"),
            (level, tickets) -> List.copyOf(tickets.getBlockTickets().keySet()).forEach(tickets::removeAllTickets));
    private final Map<ResourceLocation, HoldListener> services = new LinkedHashMap<>();
    private final IntSupplier perPlayer;
    private final IntSupplier perServer;
    private final IntSupplier maxMargin;
    private boolean fixed;

    private final Map<ResourceKey<Level>, Place> places = new HashMap<>();
    /** Holds that were forgotten, not told yet. */
    private final List<HoldView> dropped = new ArrayList<>();
    /** The server {@link #file} is of: one world after another may run in one game. */
    @Nullable private MinecraftServer of;
    @Nullable private HoldFile file;
    private HoldBook.Caps caps = new HoldBook.Caps(0, 0, 0);
    /** The line or the caps changed: the plan is worked out this tick. */
    private boolean changed;
    /** Something was learnt of the land: the plan is worked out at the next round. */
    private boolean learnt;
    /** Whether this server has ticked, so all its levels are there. */
    private boolean started;

    /** The three settings, as the config file has them when they are asked for. */
    public ChunkHoldsImpl(final IntSupplier perPlayer, final IntSupplier perServer, final IntSupplier maxMargin) {
        this.perPlayer = perPlayer;
        this.perServer = perServer;
        this.maxMargin = maxMargin;
    }

    private HoldBook.Caps settings() {
        return new HoldBook.Caps(perPlayer.getAsInt(), perServer.getAsInt(), maxMargin.getAsInt());
    }

    // ---------- registration ----------

    public void registerController(final RegisterTicketControllersEvent e) {
        e.register(controller);
    }

    public void registerService(final ResourceLocation id, final HoldListener listener) {
        if (fixed) throw new IllegalStateException("Heddle: a chunk hold service is registered in RegisterHeddleEvent, not later: " + id);
        if (services.putIfAbsent(Objects.requireNonNull(id, "id"), Objects.requireNonNull(listener, "listener")) != null) {
            throw new IllegalArgumentException("Heddle: a second chunk hold service " + id);
        }
    }

    public void fix() {
        fixed = true;
    }

    // ---------- the API ----------

    @Override
    public HoldView request(final HoldRequest r) {
        final MinecraftServer server = serverOf(r.level());
        if (!services.containsKey(r.service())) {
            throw new IllegalArgumentException("Heddle: no chunk hold service " + r.service() + " is registered (RegisterHeddleEvent.chunkHolds)");
        }
        final HoldFile f = file(server);
        final HoldBook.Key key = key(r.service(), r.level(), r.at());
        final long now = time(server);
        final int margin = Math.min(r.margin(), MOST_MARGIN);
        final HoldBook.Hold was = f.book.get(key);
        // a place asks again and again while it runs: that alone gives nobody more or less room
        final boolean same = was != null && was.margin == margin && was.player.equals(r.player());
        final HoldBook.Hold h = f.book.request(key, margin, r.player(), caps, now);
        if (!same) touched(f);
        return h.view(caps, now);
    }

    @Override
    public void release(final ResourceLocation service, final ServerLevel level, final BlockPos at) {
        final MinecraftServer server = serverOf(level);
        final HoldFile f = file(server);
        if (f.book.remove(key(service, level, at)) == null) return;
        settle(server, f);
    }

    @Override
    public Optional<HoldView> get(final ResourceLocation service, final ServerLevel level, final BlockPos at) {
        final MinecraftServer server = serverOf(level);
        return Optional.ofNullable(file(server).book.get(key(service, level, at))).map(h -> h.view(caps, time(server)));
    }

    @Override
    public List<HoldView> all() {
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return List.of();
        final HoldFile f = file(sameThread(server));
        final long now = time(server);
        return f.book.all().stream().map(h -> h.view(caps, now)).toList();
    }

    /** How many chunks are forced now, in every level. */
    public int forcedChunks() {
        return places.values().stream().mapToInt(p -> p.forced.size()).sum();
    }

    private static HoldBook.Key key(final ResourceLocation service, final ServerLevel level, final BlockPos at) {
        return new HoldBook.Key(service, level.dimension(), at);
    }

    /** The game time, one for all levels. */
    private static long time(final MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    private static MinecraftServer serverOf(final ServerLevel level) {
        return sameThread(level.getServer());
    }

    private static MinecraftServer sameThread(final MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Heddle: chunk holds are used on the server's thread only");
        return server;
    }

    // ---------- the line ----------

    /** The saved line, read at its first use on this server. A hold of a service nobody registered goes at once. */
    private HoldFile file(final MinecraftServer server) {
        if (file != null && of == server) return file;
        forget();
        of = server;
        caps = settings();
        final HoldFile f = server.overworld().getDataStorage().computeIfAbsent(HoldFile.factory(), HoldFile.NAME);
        file = f;
        drop(f, h -> services.containsKey(h.key.service()) ? null : "no such service is registered now");
        settle(server, f);
        return f;
    }

    /** Takes the holds out that {@code why} gives a reason for, with a log line; nobody is left to tell. */
    private static void drop(final HoldFile f, final Function<HoldBook.Hold, String> why) {
        for (final HoldBook.Hold h : List.copyOf(f.book.all())) {
            final String reason = why.apply(h);
            if (reason == null) continue;
            f.book.remove(h.key);
            LOG.warn("Heddle: the chunk hold of {} at {} in {} is dropped: {}", h.key.service(), h.key.at().toShortString(), h.key.dimension().location(), reason);
        }
    }

    private void settle(final MinecraftServer server, final HoldFile f) {
        f.book.settle(caps, time(server));
        touched(f);
    }

    private void touched(final HoldFile f) {
        changed = true;
        f.setDirty();
    }

    // ---------- the tick ----------

    public void onServerTick(final MinecraftServer server) {
        final HoldFile f = file(server);
        final HoldBook.Caps now = settings();
        if (!started) {
            // not in file(): a hold can be asked about while the game is still making its levels
            started = true;
            drop(f, h -> server.getLevel(h.key.dimension()) != null ? null : "that dimension is gone");
            settle(server, f);
        }
        if (!now.equals(caps)) {
            caps = now;
            settle(server, f);
        }
        final int tick = server.getTickCount();
        for (final Place p : places.values()) learnt |= p.explored.tick(tick);
        final boolean round = tick % ROUND == 0;
        if (round) lookForUnconfirmed(server, f);
        if (f.book.clocks(k -> server.getLevel(k.dimension()) != null, k -> ticked(server.getLevel(k.dimension()), new ChunkPos(k.at())), time(server))) f.setDirty();
        // before the chunks of a place that lost its room are let go, so its service can still look at it
        deliver(server, f);
        if (changed || round && (learnt || places.values().stream().anyMatch(p -> p.explored.unsure()))) plan(server, f);
        force(server);
    }

    private static boolean loaded(@Nullable final ServerLevel level, final ChunkPos c) {
        return level != null && level.getChunkSource().getChunkNow(c.x, c.z) != null;
    }

    /** Whether the game ticks this chunk's blocks: loaded is not enough, at the edge of what is or in a level at rest. */
    private static boolean ticked(@Nullable final ServerLevel level, final ChunkPos c) {
        return level != null && level.getChunkSource().isPositionTicking(c.toLong()) && awake(level);
    }

    /** Whether the level's block entities tick for certain: with nobody in it and nothing forced they stop after a while, and none can ask then. */
    private static boolean awake(final ServerLevel level) {
        return !level.players().isEmpty() || ForcedChunkManager.hasForcedChunks(level);
    }

    /** A saved hold whose chunk was loaded long enough for its block to ask again, or is not in the world, goes. */
    private void lookForUnconfirmed(final MinecraftServer server, final HoldFile f) {
        final List<HoldBook.Hold> gone = new ArrayList<>();
        for (final HoldBook.Hold h : f.book.all()) {
            if (h.confirmed) continue;
            final ServerLevel level = server.getLevel(h.key.dimension());
            if (level == null) continue;
            final ChunkPos chunk = new ChunkPos(h.key.at());
            final boolean loaded = loaded(level, chunk);
            if (loaded && awake(level)) h.waited += ROUND;
            final boolean absent = !loaded && place(level).explored.absent(chunk.toLong());
            if (h.waited < CONFIRM_TICKS && !absent) continue;
            gone.add(h);
            LOG.info("Heddle: the chunk hold of {} at {} in {} is dropped: {}", h.key.service(), h.key.at().toShortString(), h.key.dimension().location(),
                    absent ? "its chunk is not in the world" : "nothing asked for it again since the restart");
        }
        if (gone.isEmpty()) return;
        for (final HoldBook.Hold h : gone) {
            f.book.remove(h.key);
            dropped.add(h.view(caps, time(server)));
        }
        settle(server, f);
    }

    private Place place(final ServerLevel level) {
        return places.computeIfAbsent(level.dimension(), d -> new Place(new Explored(
                c -> loaded(level, new ChunkPos(c)), c -> savedFull(level, new ChunkPos(c)))));
    }

    /** Whether the save holds this chunk as a full one: its status alone is read, on the game's storage thread. */
    private static CompletableFuture<Boolean> savedFull(final ServerLevel level, final ChunkPos chunk) {
        final CollectFields fields = new CollectFields(new FieldSelector(StringTag.TYPE, "Status"));
        return level.getChunkSource().chunkScanner().scanChunk(chunk, fields)
                .thenApply(done -> fields.getResult() instanceof CompoundTag t && ("minecraft:full".equals(t.getString("Status")) || "full".equals(t.getString("Status"))));
    }

    /** Lets go of what no hold wants, and lists what is to be forced. */
    private void plan(final MinecraftServer server, final HoldFile f) {
        changed = false;
        learnt = false;
        final long now = time(server);
        final Map<ResourceKey<Level>, List<HoldView>> byLevel = new HashMap<>();
        for (final HoldBook.Hold h : f.book.all()) byLevel.computeIfAbsent(h.key.dimension(), d -> new ArrayList<>()).add(h.view(caps, now));
        for (final ServerLevel level : server.getAllLevels()) {
            final List<HoldView> here = byLevel.getOrDefault(level.dimension(), List.of());
            if (here.isEmpty() && !places.containsKey(level.dimension())) continue;
            final Place p = place(level);
            final LongSet wanted = HoldPlan.wanted(here, p.explored::exists);
            for (final LongIterator it = p.forced.iterator(); it.hasNext();) {
                final long c = it.nextLong();
                if (wanted.contains(c)) continue;
                it.remove();
                ticket(level, c, false);
            }
            p.waiting.clear();
            for (final long c : wanted) if (!p.forced.contains(c)) p.waiting.add(c);
            if (here.isEmpty()) places.remove(level.dimension());
        }
    }

    /**
     * Forces what is listed: every chunk that is loaded already, and at most one a tick, over all levels, that is not,
     * since NeoForge loads it at once on this thread.
     */
    private void force(final MinecraftServer server) {
        boolean read = false;
        for (final ServerLevel level : server.getAllLevels()) {
            final Place p = places.get(level.dimension());
            if (p == null || p.waiting.isEmpty()) continue;
            for (final LongIterator it = p.waiting.iterator(); it.hasNext();) {
                final long c = it.nextLong();
                if (!loaded(level, new ChunkPos(c))) {
                    if (read) continue;
                    read = true;
                }
                it.remove();
                p.forced.add(c);
                ticket(level, c, true);
            }
        }
    }

    /** Puts up or takes away a chunk's ticket. */
    private void ticket(final ServerLevel level, final long chunk, final boolean add) {
        final ChunkPos c = new ChunkPos(chunk);
        if (!force(level, c, add) && add) {
            // listed already, by a save read for a level made while the server runs: NeoForge puts none of those up
            force(level, c, false);
            force(level, c, true);
        }
    }

    /** A ticking ticket: the chunk gets random ticks and block ticks with no player near. */
    private boolean force(final ServerLevel level, final ChunkPos c, final boolean add) {
        return controller.forceChunk(level, new BlockPos(c.getMinBlockX(), 0, c.getMinBlockZ()), c.x, c.z, add, true);
    }

    /** For the restart row: a ticket with no hold behind it, as a save has one of a hold that is dropped or frozen at the next start. */
    void strayTicket(final ServerLevel level, final ChunkPos c) {
        force(level, c, true);
    }

    /**
     * Tells each service of its holds that are not as it knows them. A listener may ask for and release holds: what that
     * changes for others is told at the next tick.
     */
    private void deliver(final MinecraftServer server, final HoldFile f) {
        final List<HoldView> lost = List.copyOf(dropped);
        dropped.clear();
        for (final HoldView v : lost) tell(server, v, HoldListener::dropped);
        for (final HoldBook.Hold h : f.book.untold()) {
            // one told before it may have changed or released this one
            if (h.told == h.state || f.book.get(h.key) != h) continue;
            h.told = h.state;
            final HoldView v = h.view(caps, time(server));
            tell(server, v, v.held() ? HoldListener::thawed : HoldListener::frozen);
        }
    }

    private interface Telling {
        void tell(HoldListener to, ServerLevel level, HoldView hold);
    }

    private void tell(final MinecraftServer server, final HoldView hold, final Telling what) {
        final HoldListener to = services.get(hold.service());
        final ServerLevel level = server.getLevel(hold.dimension());
        if (to == null || level == null) return;
        try {
            what.tell(to, level, hold);
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: the chunk hold service {} threw when told of its hold at {}", hold.service(), hold.at().toShortString(), ex);
        }
    }

    /** A level made while the server runs may have holds from before: nothing of it is forced yet. */
    public void onLevelLoad() {
        changed = true;
    }

    /** A level that goes while the server runs (or at its stop) takes what is known of it along. */
    public void onLevelUnload(final ServerLevel level) {
        places.remove(level.dimension());
    }

    public void onServerStopped() {
        forget();
    }

    private void forget() {
        file = null;
        of = null;
        places.clear();
        dropped.clear();
        changed = false;
        learnt = false;
        started = false;
    }
}
