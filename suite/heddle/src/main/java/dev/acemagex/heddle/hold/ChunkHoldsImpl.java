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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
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
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The chunk holds on the running server (0.22.0): keeps the line ({@link HoldBook}, saved by {@link HoldFile}), and at the
 * end of each tick makes NeoForge's forced chunks match what the held places want ({@link HoldPlan}).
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
    /** How often the plan is worked out again although nothing is known to have changed, and the unconfirmed are looked at. */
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

    private record Notice(HoldView hold, NoticeKind kind) { }

    private enum NoticeKind { THAWED, FROZEN, DROPPED }

    private final TicketController controller = new TicketController(ResourceLocation.fromNamespaceAndPath("heddle", "holds"),
            (level, tickets) -> List.copyOf(tickets.getBlockTickets().keySet()).forEach(tickets::removeAllTickets));
    private final Map<ResourceLocation, HoldListener> services = new LinkedHashMap<>();
    private final IntSupplier perPlayer;
    private final IntSupplier perServer;
    private final IntSupplier maxMargin;
    private boolean fixed;

    private final Map<ResourceKey<Level>, Place> places = new HashMap<>();
    private final Deque<Notice> notices = new ArrayDeque<>();
    @Nullable private HoldFile file;
    private HoldBook.Caps caps = new HoldBook.Caps(0, 0, 0);
    private boolean changed;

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
        tell(f.book.request(key, Math.min(r.margin(), MOST_MARGIN), r.player(), caps, server.overworld().getGameTime()));
        touched(f);
        return f.book.get(key).view(caps);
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
        return Optional.ofNullable(file(serverOf(level)).book.get(key(service, level, at))).map(h -> h.view(caps));
    }

    @Override
    public List<HoldView> all() {
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return List.of();
        return file(sameThread(server)).book.all().stream().map(h -> h.view(caps)).toList();
    }

    /** How many chunks are forced now, in every level. */
    public int forcedChunks() {
        return places.values().stream().mapToInt(p -> p.forced.size()).sum();
    }

    private static HoldBook.Key key(final ResourceLocation service, final ServerLevel level, final BlockPos at) {
        return new HoldBook.Key(service, level.dimension(), at);
    }

    private static MinecraftServer serverOf(final ServerLevel level) {
        return sameThread(level.getServer());
    }

    private static MinecraftServer sameThread(final MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Heddle: chunk holds are used on the server's thread only");
        return server;
    }

    // ---------- the line ----------

    /** The saved line, read at its first use on this server: holds nobody can answer for go at once. */
    private HoldFile file(final MinecraftServer server) {
        if (file != null) return file;
        caps = settings();
        final HoldFile f = server.overworld().getDataStorage().computeIfAbsent(HoldFile.factory(), HoldFile.NAME);
        file = f;
        final List<HoldBook.Key> gone = new ArrayList<>();
        for (final HoldBook.Hold h : f.book.all()) {
            if (services.containsKey(h.key.service()) && server.getLevel(h.key.dimension()) != null) continue;
            gone.add(h.key);
            LOG.warn("Heddle: the chunk hold of {} at {} in {} is dropped: {}", h.key.service(), h.key.at().toShortString(), h.key.dimension().location(),
                    services.containsKey(h.key.service()) ? "that dimension is gone" : "no such service is registered now");
        }
        gone.forEach(f.book::remove);
        settle(server, f);
        return f;
    }

    private void settle(final MinecraftServer server, final HoldFile f) {
        tell(f.book.settle(caps, server.overworld().getGameTime()));
        touched(f);
    }

    private void touched(final HoldFile f) {
        changed = true;
        f.setDirty();
    }

    private void tell(final List<HoldBook.Hold> moved) {
        for (final HoldBook.Hold h : moved) {
            final HoldView v = h.view(caps);
            notices.add(new Notice(v, v.held() ? NoticeKind.THAWED : NoticeKind.FROZEN));
        }
    }

    // ---------- the tick ----------

    public void onServerTick(final MinecraftServer server) {
        final HoldFile f = file(server);
        final HoldBook.Caps now = settings();
        if (!now.equals(caps)) {
            caps = now;
            settle(server, f);
        }
        final int tick = server.getTickCount();
        for (final Place p : places.values()) changed |= p.explored.tick(tick);
        final boolean round = tick % ROUND == 0;
        if (round) lookForUnconfirmed(server, f);
        if (changed || round && !f.book.all().isEmpty()) plan(server, f);
        force(server);
        deliver(server, f);
    }

    /** A saved hold whose chunk was loaded long enough for its block to ask again, or is not in the world, goes. */
    private void lookForUnconfirmed(final MinecraftServer server, final HoldFile f) {
        final List<HoldBook.Hold> gone = new ArrayList<>();
        for (final HoldBook.Hold h : f.book.all()) {
            if (h.confirmed) continue;
            final ServerLevel level = server.getLevel(h.key.dimension());
            if (level == null) continue;
            final ChunkPos chunk = new ChunkPos(h.key.at());
            final boolean loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
            if (loaded) h.waited += ROUND;
            final boolean absent = !loaded && place(level).explored.absent(chunk.toLong());
            if (h.waited < CONFIRM_TICKS && !absent) continue;
            gone.add(h);
            LOG.info("Heddle: the chunk hold of {} at {} in {} is dropped: {}", h.key.service(), h.key.at().toShortString(), h.key.dimension().location(),
                    absent ? "its chunk is not in the world" : "nothing asked for it again since the restart");
        }
        if (gone.isEmpty()) return;
        for (final HoldBook.Hold h : gone) {
            f.book.remove(h.key);
            notices.add(new Notice(h.view(caps), NoticeKind.DROPPED));
        }
        settle(server, f);
    }

    private Place place(final ServerLevel level) {
        return places.computeIfAbsent(level.dimension(), d -> new Place(new Explored(
                c -> level.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c)) != null, c -> savedFull(level, new ChunkPos(c)))));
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
        final Map<ResourceKey<Level>, List<HoldView>> byLevel = new HashMap<>();
        for (final HoldBook.Hold h : f.book.all()) byLevel.computeIfAbsent(h.key.dimension(), d -> new ArrayList<>()).add(h.view(caps));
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
        }
    }

    /**
     * Forces what is listed: every chunk that is loaded already, and at most one a tick, over all levels, that has to be
     * read from the save first, since NeoForge reads it at once on this thread.
     */
    private void force(final MinecraftServer server) {
        boolean read = false;
        for (final ServerLevel level : server.getAllLevels()) {
            final Place p = places.get(level.dimension());
            if (p == null || p.waiting.isEmpty()) continue;
            for (final LongIterator it = p.waiting.iterator(); it.hasNext();) {
                final long c = it.nextLong();
                if (level.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c)) == null) {
                    if (read) continue;
                    read = true;
                }
                it.remove();
                p.forced.add(c);
                ticket(level, c, true);
            }
        }
    }

    /** A ticking ticket: the chunk gets random ticks and block ticks with no player near. */
    private void ticket(final ServerLevel level, final long chunk, final boolean add) {
        final ChunkPos c = new ChunkPos(chunk);
        controller.forceChunk(level, new BlockPos(c.getMinBlockX(), 0, c.getMinBlockZ()), c.x, c.z, add, true);
    }

    /**
     * Notices are told after the line and the tickets are settled, so a listener may ask for and release holds. One that is
     * no longer true (the hold was released, or changed back in the same tick) is not told.
     */
    private void deliver(final MinecraftServer server, final HoldFile f) {
        for (int left = notices.size(); left > 0; left--) {
            final Notice n = notices.remove();
            if (n.kind() != NoticeKind.DROPPED) {
                final HoldBook.Hold h = f.book.get(new HoldBook.Key(n.hold().service(), n.hold().dimension(), n.hold().at()));
                if (h == null || h.state != n.hold().state()) continue;
            }
            final HoldListener to = services.get(n.hold().service());
            final ServerLevel level = server.getLevel(n.hold().dimension());
            if (to == null || level == null) continue;
            final Consumer<HoldListener> call = switch (n.kind()) {
                case THAWED -> l -> l.thawed(level, n.hold());
                case FROZEN -> l -> l.frozen(level, n.hold());
                case DROPPED -> l -> l.dropped(level, n.hold());
            };
            try {
                call.accept(to);
            } catch (final RuntimeException ex) {
                LOG.error("Heddle: the chunk hold service {} threw when told of its hold at {}", n.hold().service(), n.hold().at().toShortString(), ex);
            }
        }
    }

    /** A level that goes while the server runs (or at its stop) takes what is known of it along. */
    public void onLevelUnload(final ServerLevel level) {
        places.remove(level.dimension());
    }

    public void onServerStopped() {
        file = null;
        places.clear();
        notices.clear();
        changed = false;
    }
}
