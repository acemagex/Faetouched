package dev.acemagex.stint.pattern;

import com.mojang.logging.LogUtils;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.step.CarveStep;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * The pattern editor's server half (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 6): registers its pieces, and takes a
 * client's messages after checking who sent them, from where, how often and over which cells. Every message that reaches an editor
 * is answered with the editor as it stands, refused or not, changed or not, so the sender's screen is put right; one that
 * reaches none (too far, no permission) is not, and the client's own time limit ends its wait.
 */
public final class PatternServer {

    private static final Logger LOG = LogUtils.getLogger();
    /** Who may edit: the owner's level. A save writes on the server's disk, and level 2 is what command blocks run at. */
    public static final int LEVEL = 4;
    /** How far an editor may be from who works it, in blocks. */
    public static final double REACH = 16;
    /**
     * Messages a player may have waiting in their bucket, and how many it empties by each tick. A client sends one edit a
     * tick and an undo beside it, and after a stall seconds' worth arrive in one drain: none of those may be dropped.
     */
    public static final int BUCKET = 200;
    private static final int PER_TICK = 2;
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    private PatternServer() {
    }

    /** The one line {@code Stint} calls. */
    public static void register(final IEventBus modBus, final ModContainer container) {
        PatternEditor.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, PatternConfig.SPEC, PatternConfig.FILE);
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            final var reg = e.registrar(PatternPayloads.VERSION);
            reg.playToServer(PatternPayloads.Edit.TYPE, PatternPayloads.Edit.CODEC, (p, c) -> {
                if (c.player() instanceof ServerPlayer s) edit(s, p);
            });
            reg.playToServer(PatternPayloads.Step.TYPE, PatternPayloads.Step.CODEC, (p, c) -> {
                if (c.player() instanceof ServerPlayer s) step(s, p);
            });
            reg.playToClient(PatternPayloads.Open.TYPE, PatternPayloads.Open.CODEC, (p, c) -> {
                final Consumer<BlockPos> open = PatternEditor.clientOpen;
                if (open != null) open.accept(p.pos());
            });
        });
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new Patterns.Loader()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> PatternCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class, e -> warnUnknown());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.OnDatapackSyncEvent.class, e -> {
            if (e.getPlayer() == null) warnUnknown();
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            SENT.replaceAll((u, n) -> n - PER_TICK);
            SENT.values().removeIf(n -> n <= 0);
        });
    }

    /** After a data load: each carve step that names a pattern nobody has. Not refused, since a pattern can be saved later. */
    private static void warnUnknown() {
        Stint.data().sequences().values().forEach(s -> s.steps().forEach(d -> {
            if (d.settings() instanceof CarveStep.Settings c && c.pattern().isPresent() && Patterns.get(c.pattern().get()).isEmpty()) {
                LOG.warn("Stint: sequence {}'s step {} carves the pattern {}, which does not exist: it cannot begin until it is saved", s.id(), d.id(), c.pattern().get());
            }
        }));
    }

    public static boolean may(final Player player) {
        return player.hasPermissions(LEVEL);
    }

    /** An edit from a client. True when it was taken (it may still have changed nothing). */
    public static boolean edit(final ServerPlayer player, final PatternPayloads.Edit p) {
        final Optional<PatternEditor.Entity> e = checked(player, p.pos(), p.seq());
        if (e.isEmpty()) return false;
        if (!inside(p.off()) || !inside(p.on())) {
            refuse(player, e.get(), p.seq(), "stint.pattern.refused.cells");
            return false;
        }
        e.get().took(player.getUUID(), p.seq());
        e.get().edit((long) player.getId() << 32 | p.stroke() & 0xFFFFFFFFL, p.off(), p.on());
        return true;
    }

    /** An undo or redo from a client. */
    public static boolean step(final ServerPlayer player, final PatternPayloads.Step p) {
        final Optional<PatternEditor.Entity> e = checked(player, p.pos(), p.seq());
        if (e.isEmpty()) return false;
        e.get().took(player.getUUID(), p.seq());
        e.get().step(p.redo());
        return true;
    }

    private static boolean inside(final IntList cells) {
        for (int i = 0; i < cells.size(); i++) if (cells.getInt(i) < 0 || cells.getInt(i) >= Size.LOG.cells()) return false;
        return true;
    }

    private static Optional<PatternEditor.Entity> checked(final ServerPlayer player, final BlockPos pos, final int seq) {
        if (!may(player)) {
            // said, and nothing else: a player with no say hears nothing of what is there
            player.displayClientMessage(Component.translatable("stint.pattern.refused.level"), true);
            if (Stint.TEST) LOG.info("Stint: {} may not edit a pattern", player.getScoreboardName());
            return Optional.empty();
        }
        final boolean near = player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH;
        final Optional<PatternEditor.Entity> e = near ? PatternEditor.at(player.serverLevel(), pos) : Optional.empty();
        if (e.isEmpty()) {
            player.displayClientMessage(Component.translatable("stint.pattern.refused.far"), true);
            return Optional.empty();
        }
        if (SENT.getOrDefault(player.getUUID(), 0) >= BUCKET) {
            refuse(player, e.get(), seq, "stint.pattern.refused.many");
            return Optional.empty();
        }
        SENT.merge(player.getUUID(), 1, Integer::sum);
        return e;
    }

    private static void refuse(final ServerPlayer player, final PatternEditor.Entity e, final int seq, final String why) {
        e.took(player.getUUID(), seq);
        e.send();
        player.displayClientMessage(Component.translatable(why), true);
    }

    /** The editor nearest a place, within {@link #REACH}; only loaded chunks are looked at. */
    public static Optional<PatternEditor.Entity> nearest(final ServerLevel level, final Vec3 at) {
        final ChunkPos c = new ChunkPos(BlockPos.containing(at));
        PatternEditor.Entity best = null;
        double least = REACH * REACH;
        for (int x = c.x - 1; x <= c.x + 1; x++) {
            for (int z = c.z - 1; z <= c.z + 1; z++) {
                final LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (final BlockEntity b : chunk.getBlockEntities().values()) {
                    final double d = Vec3.atCenterOf(b.getBlockPos()).distanceToSqr(at);
                    if (b instanceof PatternEditor.Entity e && d <= least) {
                        least = d;
                        best = e;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
