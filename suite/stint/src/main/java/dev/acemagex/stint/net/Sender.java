package dev.acemagex.stint.net;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.data.Defs.TargetFile;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.record.RecordFile;
import dev.acemagex.stint.run.Engine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * Sends records to the players watching them (docs/architecture.md). Per player it counts, for each record, the
 * record's chunks that were sent to the player and not yet unwatched (during {@code ChunkWatchEvent.UnWatch} the player's
 * tracking view is still the old one, so a view test cannot work there); at the first chunk the record's summary goes,
 * at zero a forget. An entity record goes with the entity's tracking. A changed record is sent once per tick, at the
 * tick's end, to every player holding it. Server thread only.
 */
public final class Sender implements Engine.Listener {

    private static final Logger LOG = LogUtils.getLogger();

    private final Engine engine;
    /** player -> identity key -> how many of the record's chunks the player has (1 for an entity record being tracked). */
    private final Map<UUID, Map<String, Integer>> held = new HashMap<>();
    /** Records changed this tick, sent at its end. */
    private final Map<String, Rec> dirty = new LinkedHashMap<>();
    private final Set<String> warned = new HashSet<>();
    /** 0.9.0: live views of this tick, sent after its summaries, so a client holds the record they are of. */
    private final Map<String, Payloads.Live> views = new LinkedHashMap<>();

    public Sender(final Engine engine) {
        this.engine = engine;
    }

    /** For the rows: whether a client is told that a worker plays a recording there. */
    public boolean replayedForTest(final Rec r) {
        return summary(r).filter(Summary::replayed).isPresent();
    }

    // ---- what to send ----------------------------------------------------------------------------------------------

    /** The record's summary, under its cap; empty (logged) when even the smallest form is over it. */
    Optional<Summary> summary(final Rec r) {
        final Optional<TargetFile> tf = engine.data().target(r.file);
        final List<Summary.StepLine> steps = new ArrayList<>();
        for (int i = 0; i < r.steps.size() && i < Summary.MAX_STEPS; i++) {
            final Rec.Step s = r.steps.get(i);
            steps.add(new Summary.StepLine(s.id, s.type, s.state, s.score, engine.deadline(r, i), engine.shown(r, i)));
        }
        final Map<String, Double> numbers = new LinkedHashMap<>();
        final List<Summary.PreviewLine> preview = new ArrayList<>();
        for (final String name : tf.map(TargetFile::shown).orElse(List.of())) {
            final Double v = r.numbers.get(name);
            if (v == null || numbers.size() >= Summary.MAX_NUMBERS) continue;
            numbers.put(name, v);
            if (preview.size() < Summary.MAX_PREVIEW) preview.add(new Summary.PreviewLine("stint.number." + name, v));
        }
        final List<Long> members = new ArrayList<>();
        // 0.7.0: never a carved-away identity place (liveMembers): no client tints or picks what stands there
        if (r.liveMembers().size() <= Summary.MAX_MEMBERS) for (final BlockPos m : r.liveMembers()) members.add(m.asLong());
        final Optional<Summary.Playing> playing = r.playing != null && r.playing.start() + r.playing.ticks() > engine.now()
                ? Optional.of(new Summary.Playing(r.playing.id(), r.playing.start(), r.playing.ticks(), r.playing.params()))
                : Optional.empty();
        // 0.5.0: how the target file shows the members' open faces, the same on every client (B-171)
        final Optional<dev.acemagex.stint.step.Reveal.Look> reveal = tf.flatMap(TargetFile::reveal);
        final Summary s = new Summary(r.identity(), r.file, Optional.ofNullable(r.sequence), r.released, steps, numbers, preview, members, playing, reveal, r.played != null);
        final Summary fit = s.fit(what -> {
            if (warned.add(r.identity().asKey() + what)) LOG.warn("Stint: the summary of {} was over {} bytes; left out {}", r.identity().asKey(), Summary.MAX_BYTES, what);
        });
        if (fit.bytes() > Summary.MAX_BYTES) {
            LOG.error("Stint: the summary of {} is {} bytes even at its smallest, over {}: not sent", r.identity().asKey(), fit.bytes(), Summary.MAX_BYTES);
            return Optional.empty();
        }
        return Optional.of(fit);
    }

    private void send(final ServerPlayer p, final CustomPacketPayload payload) {
        if (dev.acemagex.stint.Stint.TEST && !quiet) logForTest(p, payload);
        if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) return;   // a stand-in has no client (its log is the test's)
        PacketDistributor.sendToPlayer(p, payload);
    }

    // ---- the test switch only (0.2.0, module V): a stand-in as a watcher, and what each player would receive --------

    /** Stand-ins watching under the test switch (a stand-in is in no player list, so holding() finds it here). */
    private final Map<UUID, ServerPlayer> testWatchers = new HashMap<>();
    /** Per player name: each payload sent, encoded with its own codec and read back with the client's decoder, as one line. */
    private static final Map<String, List<String>> TEST_LOG = new java.util.concurrent.ConcurrentHashMap<>();

    /** Test only: a stand-in starts watching a chunk, as ChunkWatchEvent.Sent would make it (nothing without the test switch). */
    public void watchForTest(final ServerPlayer p, final ServerLevel level, final net.minecraft.world.level.ChunkPos pos) {
        if (!dev.acemagex.stint.Stint.TEST) return;
        testWatchers.put(p.getUUID(), p);
        chunkSent(p, level, pos);
    }

    /** Test only: the lines logged for a player (empty without the test switch). */
    public static List<String> sentForTest(final String name) {
        final List<String> l = TEST_LOG.get(name);
        return l == null ? List.of() : List.copyOf(l);
    }

    private static volatile boolean quiet;

    /** Test only: no lines are kept meanwhile, so that a timed row does not time them. */
    public static void quietForTest(final boolean on) {
        quiet = on;
    }

    public static void clearForTest(final String name) {
        TEST_LOG.remove(name);
    }

    private static void logForTest(final ServerPlayer p, final CustomPacketPayload payload) {
        final List<String> log = TEST_LOG.computeIfAbsent(p.getScoreboardName(), k -> java.util.Collections.synchronizedList(new ArrayList<>()));
        try {
            log.add(describe(payload));
        } catch (final RuntimeException ex) {
            log.add("unreadable " + payload.type().id() + ": " + ex);
        }
    }

    /** A payload as the client reads it: encoded with its codec, decoded again, and described. */
    static String describe(final CustomPacketPayload payload) {
        final io.netty.buffer.ByteBuf b = io.netty.buffer.Unpooled.buffer();
        try {
            if (payload instanceof Payloads.SummaryBatch s) {
                Payloads.SummaryBatch.CODEC.encode(b, s);
                final Payloads.SummaryBatch back = Payloads.SummaryBatch.CODEC.decode(b);
                final StringBuilder out = new StringBuilder("summary");
                for (final Summary x : back.summaries()) {
                    out.append(' ').append(x.identity().asKey());
                    int props = 0;
                    final StringBuilder keys = new StringBuilder();
                    int hits = 0;
                    for (final Summary.StepLine l : x.steps()) {
                        out.append(' ').append(l.id()).append('=').append(l.state().name().toLowerCase(java.util.Locale.ROOT));
                        if (l.shown().isEmpty()) continue;
                        // 0.15.0: every key shown, so a row can hold them against the ones it allows
                        keys.append(" keys:").append(l.id()).append('=').append(String.join(",", new java.util.TreeSet<>(l.shown().get().getAllKeys())));
                        props += l.shown().get().getList(dev.acemagex.stint.api.StintProp.SHOWN_KEY, net.minecraft.nbt.Tag.TAG_COMPOUND).size();
                        for (final byte h : l.shown().get().getByteArray("hits")) if (h == 1) hits++;
                        // 0.3.0: a recall's flashes and answers, set_props' ideal places and accuracies
                        if (l.shown().get().contains("seq_pos")) out.append(" flashes=").append(l.shown().get().getLongArray("seq_pos").length)
                                .append(" answers=").append(l.shown().get().getLongArray("ans_pos").length).append(" show=").append(l.shown().get().getLong("show"));
                        // 0.5.0: the flash's outline, as the client reads it
                        // 0.6.0: an outline in each flash's own colour reads "flash"
                        if (l.shown().get().contains("outline_colour")) out.append(" outline=")
                                .append(l.shown().get().getBoolean("outline_flash") ? "flash" : String.format("%08X", l.shown().get().getInt("outline_colour")))
                                .append('/').append(l.shown().get().getString("outline_width")).append('/').append(l.shown().get().getBoolean("outline_through") ? "through" : "tested");
                        if (l.shown().get().contains("accuracy")) out.append(" accuracy=").append(l.shown().get().getList("accuracy", net.minecraft.nbt.Tag.TAG_DOUBLE).size())
                                .append(" ideals=").append(l.shown().get().getList("ideals", net.minecraft.nbt.Tag.TAG_COMPOUND).size());
                    }
                    out.append(" props=").append(props).append(" hits=").append(hits).append(" playing=").append(x.playing().map(pl -> pl.id().toString()).orElse("-"));
                    // 0.5.0: the tint's colour; 0.8.0: an outline's look after it
                    out.append(" reveal=").append(x.reveal().map(l -> String.format("%08X", l.colour()) + (l.style() == dev.acemagex.stint.step.Reveal.Style.TINT ? ""
                            : "/" + l.style() + "/" + l.edges() + "/" + (l.flatJoins() ? "flat" : "shape") + "/" + l.width())).orElse("-"));
                    out.append(keys);
                }
                return out.toString();
            }
            if (payload instanceof Payloads.Choreography c) {
                Payloads.Choreography.CODEC.encode(b, c);
                final Payloads.Choreography back = Payloads.Choreography.CODEC.decode(b);
                return "choreography " + back.id() + " " + back.ticks();
            }
            if (payload instanceof Payloads.Forget f) {
                Payloads.Forget.CODEC.encode(b, f);
                return "forget " + Payloads.Forget.CODEC.decode(b).identities().size();
            }
            if (payload instanceof Payloads.Holders h) {
                Payloads.Holders.CODEC.encode(b, h);
                return "holders " + Payloads.Holders.CODEC.decode(b).holders().size();
            }
            if (payload instanceof Payloads.Live l) {
                // 0.9.0: the view read back with the mechanic the payload names, as a client reads it
                Payloads.Live.CODEC.encode(b, l);
                final Payloads.Live back = Payloads.Live.CODEC.decode(b);
                final var m = dev.acemagex.stint.Stint.registry().mechanic(back.mechanic()).orElseThrow();
                return "live " + back.step() + " " + back.mechanic() + " " + LiveWire.view(m, back.bytes(), dev.acemagex.stint.Stint.engine().server().registryAccess());
            }
            return payload.type().id().toString();
        } finally {
            b.release();
        }
    }

    /** Players holding {@code key} now. */
    private List<ServerPlayer> holding(final String key) {
        final List<ServerPlayer> out = new ArrayList<>();
        for (final Map.Entry<UUID, Map<String, Integer>> e : held.entrySet()) {
            if (!e.getValue().containsKey(key)) continue;
            ServerPlayer p = engine.server().getPlayerList().getPlayer(e.getKey());
            if (p == null) p = testWatchers.get(e.getKey());
            if (p != null) out.add(p);
        }
        return out;
    }

    // ---- the engine's changes --------------------------------------------------------------------------------------

    @Override
    public void changed(final Rec r) {
        if (!dirty.containsKey(r.identity().asKey()) && !anyHolds(r.identity().asKey())) adopt(r);
        dirty.put(r.identity().asKey(), r);
    }

    private boolean anyHolds(final String key) {
        for (final Map<String, Integer> m : held.values()) if (m.containsKey(key)) return true;
        return false;
    }

    /** At the end of each server tick: one summary per changed record to every player holding it. */
    public void flush() {
        if (!dirty.isEmpty()) {
            final List<Rec> now = new ArrayList<>(dirty.values());
            dirty.clear();
            for (final Rec r : now) sendNow(r);
        }
        if (views.isEmpty()) return;
        final Map<String, Payloads.Live> out = new LinkedHashMap<>(views);
        views.clear();
        out.forEach((key, v) -> {
            for (final ServerPlayer p : holding(key)) send(p, v);
        });
    }

    @Override
    public void live(final Rec r, final Payloads.Live view) {
        views.put(r.identity().asKey(), view);
    }

    /**
     * A changed record's summary to every player holding it, then its holders (0.2.0): a new record's session is claimed
     * before anyone holds the record, so the holders message sent then reached nobody, and a client never learnt its
     * own player held the stint (set_props' scene shows only to the holder).
     */
    private void sendNow(final Rec r) {
        if (!engine.file().get(r.identity()).map(x -> x == r).orElse(false)) return;
        final List<ServerPlayer> to = holding(r.identity().asKey());
        if (to.isEmpty()) return;
        final Optional<Summary> sum = summary(r);
        if (sum.isEmpty()) return;
        final Payloads.SummaryBatch batch = new Payloads.SummaryBatch(List.of(sum.get()));
        final Payloads.Holders h = new Payloads.Holders(r.identity(), new ArrayList<>(engine.sessions().holders(r)));
        for (final ServerPlayer p : to) {
            send(p, batch);
            send(p, h);
        }
    }

    /** A record nobody holds yet (a new one): every player already watching one of its chunks (or its entity) starts holding it. */
    private void adopt(final Rec r) {
        if (r.identity().id() instanceof TargetId.OfEntity e) {
            final Optional<Entity> ent = HeddleApi.targets().entity(engine.server(), e.uuid());
            if (ent.isPresent() && ent.get().level() instanceof ServerLevel level) {
                for (final ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(ent.get().chunkPosition(), false)) {
                    held.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).putIfAbsent(r.identity().asKey(), 1);
                }
            }
            return;
        }
        final Optional<ServerLevel> level = engine.level(r);
        if (level.isEmpty()) return;
        final Map<UUID, Integer> counts = new HashMap<>();
        for (final ChunkPos c : RecordFile.chunksOf(r)) {
            for (final ServerPlayer p : level.get().getChunkSource().chunkMap.getPlayers(c, false)) counts.merge(p.getUUID(), 1, Integer::sum);
        }
        counts.forEach((u, n) -> held.computeIfAbsent(u, x -> new HashMap<>()).putIfAbsent(r.identity().asKey(), n));
    }

    @Override
    public void ended(final Rec r) {
        final String key = r.identity().asKey();
        dirty.remove(key);
        // a view still waiting is never sent after the forget
        views.remove(key);
        final Payloads.Forget forget = new Payloads.Forget(List.of(r.identity()));
        for (final Map.Entry<UUID, Map<String, Integer>> e : held.entrySet()) {
            if (e.getValue().remove(key) == null) continue;
            ServerPlayer p = engine.server().getPlayerList().getPlayer(e.getKey());
            if (p == null) p = testWatchers.get(e.getKey());
            if (p != null) send(p, forget);
        }
    }

    @Override
    public void holders(final Rec r) {
        final Payloads.Holders h = new Payloads.Holders(r.identity(), new ArrayList<>(engine.sessions().holders(r)));
        for (final ServerPlayer p : holding(r.identity().asKey())) send(p, h);
    }

    @Override
    public void choreography(final Rec r, final Rec.Playing playing) {
        final Payloads.Choreography c = new Payloads.Choreography(r.identity(), playing.id(), playing.start(), playing.ticks(), playing.params());
        // 0.2.0: the record's changes of this tick go first, so the client holds the step that started it (its shown
        // data, the props' moves) when the choreography arrives, and tells that step's client half
        if (dirty.remove(r.identity().asKey()) != null) sendNow(r);
        else if (!anyHolds(r.identity().asKey())) adopt(r);
        for (final ServerPlayer p : holding(r.identity().asKey())) send(p, c);
    }

    // ---- the game's events -----------------------------------------------------------------------------------------

    /** A chunk was sent to a player: each record in it counts one more chunk; at the first, its summary goes. */
    public void chunkSent(final ServerPlayer p, final ServerLevel level, final ChunkPos pos) {
        final Map<String, Integer> mine = held.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
        final List<Summary> out = new ArrayList<>();
        final List<Rec> fresh = new ArrayList<>();
        for (final Rec r : engine.file().inChunk(level.dimension(), pos)) {
            if (mine.merge(r.identity().asKey(), 1, Integer::sum) != 1) continue;
            summary(r).ifPresent(s -> {
                out.add(s);
                fresh.add(r);
            });
        }
        sendBatched(p, out);
        for (final Rec r : fresh) sendHeldAndLive(p, r);
    }

    /** 0.9.0: what a player who starts watching needs beside the summary: who holds the stint, and a live session's view. */
    private void sendHeldAndLive(final ServerPlayer p, final Rec r) {
        final List<UUID> holders = new ArrayList<>(engine.sessions().holders(r));
        if (!holders.isEmpty()) send(p, new Payloads.Holders(r.identity(), holders));
        engine.lives().viewFor(r).ifPresent(v -> send(p, v));
    }

    /** A player stopped watching a chunk: each record in it counts one fewer; at zero the player is told to forget it. */
    public void chunkUnwatched(final ServerPlayer p, final ServerLevel level, final ChunkPos pos) {
        final Map<String, Integer> mine = held.get(p.getUUID());
        if (mine == null) return;
        final List<TargetIdentity> forget = new ArrayList<>();
        for (final Rec r : engine.file().inChunk(level.dimension(), pos)) {
            final String key = r.identity().asKey();
            final Integer n = mine.get(key);
            if (n == null) continue;
            if (n <= 1) {
                mine.remove(key);
                forget.add(r.identity());
            } else {
                mine.put(key, n - 1);
            }
        }
        if (!forget.isEmpty()) send(p, new Payloads.Forget(forget));
    }

    public void startTracking(final ServerPlayer p, final Entity e) {
        engine.file().of(e.getUUID()).ifPresent(r -> {
            if (held.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).putIfAbsent(r.identity().asKey(), 1) == null) {
                summary(r).ifPresent(s -> {
                    sendBatched(p, List.of(s));
                    sendHeldAndLive(p, r);
                });
            }
        });
    }

    public void stopTracking(final ServerPlayer p, final Entity e) {
        engine.file().of(e.getUUID()).ifPresent(r -> {
            final Map<String, Integer> mine = held.get(p.getUUID());
            if (mine != null && mine.remove(r.identity().asKey()) != null) send(p, new Payloads.Forget(List.of(r.identity())));
        });
    }

    /**
     * A change of dimension (0.16.1): what the player holds is counted anew from the chunks they still have. On an
     * ordinary change that is nothing, since every chunk waits to be sent, and the client emptied its map. A mod that
     * walks a player through without a respawn (Immersive Portals) leaves the client its chunks and its map, and never
     * sends those chunks again: those records stay held, or the client would keep a stint that ended.
     */
    public void moved(final ServerPlayer p) {
        final Map<String, Integer> before = held.getOrDefault(p.getUUID(), Map.of());
        final Map<String, Integer> watched = new HashMap<>();
        final Map<String, Rec> records = new HashMap<>();
        for (final Rec r : engine.file().all()) {
            final String key = r.identity().asKey();
            records.put(key, r);
            final int n = watchedChunks(p, r, before.containsKey(key));
            if (n > 0) watched.put(key, n);
        }
        final Recount c = Recount.of(before, watched);
        if (watched.isEmpty()) held.remove(p.getUUID());
        else held.put(p.getUUID(), watched);
        final List<TargetIdentity> gone = new ArrayList<>();
        for (final String key : c.gone()) if (records.containsKey(key)) gone.add(records.get(key).identity());
        if (!gone.isEmpty()) send(p, new Payloads.Forget(gone));
        for (final String key : c.fresh()) {
            final Rec r = records.get(key);
            summary(r).ifPresent(s -> {
                sendBatched(p, List.of(s));
                sendHeldAndLive(p, r);
            });
        }
    }

    /** How many of a record's chunks the player has now; an entity record counts 1 while held and its chunk is there. */
    private int watchedChunks(final ServerPlayer p, final Rec r, final boolean held) {
        if (r.identity().id() instanceof TargetId.OfEntity e) {
            if (!held) return 0;                       // startTracking tells of an entity that comes into view
            final Optional<Entity> ent = HeddleApi.targets().entity(engine.server(), e.uuid());
            return ent.isPresent() && ent.get().level() instanceof ServerLevel level && has(p, level, ent.get().chunkPosition()) ? 1 : 0;
        }
        final Optional<ServerLevel> level = engine.level(r);
        if (level.isEmpty()) return 0;
        int n = 0;
        for (final ChunkPos c : RecordFile.chunksOf(r)) if (has(p, level.get(), c)) n++;
        return n;
    }

    private static boolean has(final ServerPlayer p, final ServerLevel level, final ChunkPos c) {
        return level.getChunkSource().chunkMap.getPlayers(c, false).contains(p);
    }

    /** Logout: the player holds nothing. */
    public void forgetPlayer(final ServerPlayer p) {
        held.remove(p.getUUID());
    }

    private void sendBatched(final ServerPlayer p, final List<Summary> all) {
        for (int i = 0; i < all.size(); i += Payloads.MAX_BATCH) {
            send(p, new Payloads.SummaryBatch(all.subList(i, Math.min(all.size(), i + Payloads.MAX_BATCH))));
        }
    }
}
