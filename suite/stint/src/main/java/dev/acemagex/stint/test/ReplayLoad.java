package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.net.Sender;
import dev.acemagex.stint.replay.Recording;
import dev.acemagex.stint.replay.Replay;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.slf4j.Logger;

/**
 * The third golem proof (docs/acts-and-replay.md, "What many cost"): 0, 1, 10 and 50 stand-ins each repeat one carving at a tall piece
 * of their own, at a player's pace, and then 50 at three chips a tick, with one real player near who is sent it all. For each it logs a
 * line {@code [stint-load]}: the server's whole tick, the acts' own part of it, what the player was sent, and what saving the records
 * takes. It judges nothing but that every replay goes on; the figures are for reading. Internal: test only.
 */
final class ReplayLoad {

    private static final Logger LOG = LogUtils.getLogger();
    /** Ticks measured for each number of stand-ins, after as many that are not. */
    private static final int MEASURED = 160;
    private static final int SETTLING = 40;
    private static final int APART = 8;

    /** How many work at once, and how many acts each does in {@code per} ticks. */
    private record Phase(String name, int workers, int acts, int per) { }

    private static final List<Phase> PHASES = List.of(new Phase("warming up", 50, 3, 1), new Phase("nobody", 0, 1, 2), new Phase("a player's pace", 1, 1, 2),
            new Phase("a player's pace", 10, 1, 2), new Phase("a player's pace", 50, 1, 2), new Phase("three chips a tick", 50, 3, 1));

    private static ReplayLoad running;
    private static boolean listening;

    private final ServerLevel level;
    private final Recording carving;
    private final ServerPlayer watcher;
    private final EmbeddedChannel channel;
    private final BlockPos corner;
    private final List<Replay> replays = new ArrayList<>();
    private final List<BlockPos> pieces = new ArrayList<>();
    private final long[] ticks = new long[MEASURED];
    private int phase = -1;
    private int at;
    private long began;
    private long acts;
    private long actsMost;
    private int packets;
    private long bytes;

    private ReplayLoad(final ServerLevel level, final Recording carving) {
        this.level = level;
        this.carving = carving;
        this.corner = level.getSharedSpawnPos().atY(CarveRows.Y).offset(40, 0, -20);
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes("stint-load".getBytes(StandardCharsets.UTF_8)), "stint_watcher"), false);
        this.watcher = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        this.channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, watcher, cookie);
        watcher.setGameMode(GameType.SPECTATOR);
        watcher.teleportTo(level, corner.getX() + 36, corner.getY() + 4, corner.getZ() + 16, 0, 0);
    }

    static void run(final ServerLevel level, final Recording carving) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerTickEvent.Pre.class, e -> {
                if (running != null) running.began = System.nanoTime();
            });
            // before Stint's own part of the tick, which sends what changed; and the end taken after it
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerTickEvent.Post.class, e -> guarded(ReplayLoad::work));
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerTickEvent.Post.class, e -> guarded(ReplayLoad::measure));
        }
        Sender.quietForTest(true);
        running = new ReplayLoad(level, carving);
        LOG.info("[stint-load] one carving of {} acts", carving.acts().size());
    }

    private static void guarded(final java.util.function.Consumer<ReplayLoad> what) {
        final ReplayLoad now = running;
        if (now == null) return;
        try {
            what.accept(now);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the load threw", ex);
            now.over("threw " + ex);
        }
    }

    // ---- a tick ------------------------------------------------------------------------------------------------------

    private void work() {
        if (phase < 0) return;
        final long from = System.nanoTime();
        for (final Replay r : replays) {
            r.tick();
            if (r.over()) throw new IllegalStateException("a replay ended: " + r.stopped().orElse("every act was played, so the carving is too short for this"));
        }
        final long took = System.nanoTime() - from;
        if (at < SETTLING) return;
        acts += took;
        actsMost = Math.max(actsMost, took);
    }

    private void measure() {
        final long took = System.nanoTime() - began;
        final boolean counts = phase >= 0 && at >= SETTLING;
        if (counts) ticks[at - SETTLING] = took;
        // what the player was sent, outside the measured time: the game encodes it on another thread
        for (Object o = channel.readOutbound(); o != null; o = channel.readOutbound()) {
            if (counts && o instanceof ClientboundBlockEntityDataPacket p) {
                packets++;
                bytes += size(p);
            }
        }
        watcher.connection.chunkSender.onChunkBatchReceivedByClient(64);
        watcher.doTick();
        if (phase >= 0 && ++at < SETTLING + MEASURED) return;
        if (phase < 0 && ++at < 60) return;     // the player's land is on its way
        if (phase >= 0) tell();
        next();
    }

    private long size(final ClientboundBlockEntityDataPacket p) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            ClientboundBlockEntityDataPacket.STREAM_CODEC.encode(buf, p);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }

    private void tell() {
        final Phase p = PHASES.get(phase);
        final long[] sorted = ticks.clone();
        Arrays.sort(sorted);
        final double mean = Arrays.stream(ticks).average().orElse(0);
        final var file = Stint.engine().file();
        final long from = System.nanoTime();
        final CompoundTag tag = file.save(new CompoundTag(), level.registryAccess());
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed(tag, out);
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
        final long save = System.nanoTime() - from;
        final double seconds = MEASURED / 20.0;
        LOG.info("[stint-load] {} at work, {}: tick mean {} median {} most {} ms; acts {} ms a tick, most {}, {} us an act; sent {} pieces and {} KB a second; {} records saved in {} ms, {} KB",
                p.workers(), p.name(), ms(mean), ms(sorted[MEASURED / 2]), ms(sorted[MEASURED - 1]), ms((double) acts / MEASURED), ms(actsMost),
                p.workers() == 0 ? "-" : String.format(java.util.Locale.ROOT, "%.1f", acts / 1e3 / ((double) p.workers() * p.acts() * MEASURED / p.per())),
                Math.round(packets / seconds), Math.round(bytes / seconds / 1024), file.size(), ms(save), out.size() / 1024);
    }

    private static String ms(final double nanos) {
        return String.format(java.util.Locale.ROOT, "%.3f", nanos / 1e6);
    }

    // ---- laying out --------------------------------------------------------------------------------------------------

    private void next() {
        replays.clear();
        for (final BlockPos pos : pieces) {
            Stint.engine().file().at(level.dimension(), pos).ifPresent(Stint.engine()::prune);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        pieces.clear();
        at = 0;
        acts = 0;
        actsMost = 0;
        packets = 0;
        bytes = 0;
        if (++phase >= PHASES.size()) {
            over(null);
            return;
        }
        final Phase p = PHASES.get(phase);
        final Recording rec = paced(p);
        for (int i = 0; i < p.workers(); i++) {
            final BlockPos pos = CarveRows.lay(level, corner.offset(i % 10 * APART, 0, i / 10 * APART));
            pieces.add(pos);
            final String wrong = ReplayRows.lay(level, pos, Rotation.NONE);
            if (wrong != null) throw new IllegalStateException(wrong);
            final GameProfile who = new GameProfile(UUID.nameUUIDFromBytes(("stint-load-" + i).getBytes(StandardCharsets.UTF_8)), "stint_load_" + i);
            final Replay.Begun b = Replay.begin(Stint.engine(), ReplayRows.standing(level, who, pos, ReplayRows.NEAR), UUID.randomUUID(), rec, pos, Rotation.NONE, seq -> dev.acemagex.stint.replay.Timing.recorded(rec));
            replays.add(b.replay().orElseThrow(() -> new IllegalStateException("a replay did not begin: " + b.why())));
        }
    }

    /** The carving with its acts spread out evenly. */
    private Recording paced(final Phase p) {
        final List<Recording.Act> spread = new ArrayList<>();
        for (int i = 0; i < carving.acts().size(); i++) {
            final Recording.Act a = carving.acts().get(i);
            spread.add(new Recording.Act(1 + i * p.per() / p.acts(), a.step(), a.kept(), a.refused()));
        }
        return new Recording(carving.file(), carving.sequence(), carving.steps(), carving.start(), carving.luck(), carving.used(), carving.scores(), spread, carving.left(), carving.lacks());
    }

    private void over(final String wrong) {
        running = null;
        Sender.quietForTest(false);
        level.getServer().getPlayerList().remove(watcher);
        if (wrong == null) CarveRows.ok("replay-load");
        else CarveRows.fail("replay-load", wrong);
    }
}
