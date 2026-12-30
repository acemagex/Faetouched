package dev.acemagex.stint.replay;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.Recordings;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

/** {@link Recordings}, over the running server's engine. Internal. */
public final class RecordingsImpl implements Recordings {

    public static final RecordingsImpl INSTANCE = new RecordingsImpl();
    private static final Logger LOG = LogUtils.getLogger();
    private static final Codec<StintRecording> CODEC = Recording.CODEC.flatComapMap(r -> r,
            r -> r instanceof Recording own ? DataResult.success(own) : DataResult.error(() -> "no recording of Stint's: " + r));

    private record Asker(Predicate<ServerPlayer> whom, BiConsumer<ServerPlayer, StintRecording> to) { }

    private final List<Asker> askers = new ArrayList<>();

    private RecordingsImpl() {
    }

    @Override
    public synchronized void record(final Predicate<ServerPlayer> whom, final BiConsumer<ServerPlayer, StintRecording> to) {
        askers.add(new Asker(java.util.Objects.requireNonNull(whom, "whom"), java.util.Objects.requireNonNull(to, "to")));
    }

    @Override
    public Codec<StintRecording> codec() {
        return CODEC;
    }

    /** Who wants this player's stint, asked as it begins. */
    List<BiConsumer<ServerPlayer, StintRecording>> wanted(final ServerPlayer player) {
        final List<BiConsumer<ServerPlayer, StintRecording>> out = new ArrayList<>();
        for (final Asker a : askers) {
            try {
                if (a.whom().test(player)) out.add(a.to());
            } catch (final RuntimeException ex) {
                LOG.error("Stint: who asks whom to record threw: {}", ex.toString(), ex);
            }
        }
        return out;
    }

    /** How a target is turned from north: by its block's own front. One that has none stands unturned. */
    static Rotation turn(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return Rotation.NONE;
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** A workpiece has no front: the first turn in which it starts as the recorded one did. */
    private static Rotation turn(final Engine engine, final ServerLevel level, final Recording rec, final BlockPos at) {
        final Optional<Workpiece.Entity> piece = Workpiece.at(level, at);
        final Optional<SequenceFile> seq = engine.data().sequence(rec.sequence());
        if (piece.isEmpty() || seq.isEmpty()) return turn(level.getBlockState(at));
        for (final Rotation r : Rotation.values()) if (rec.start().equals(Recording.Start.of(piece, seq.get(), r))) return r;
        return Rotation.NONE;
    }

    @Override
    public Begun begin(final ServerPlayer worker, final UUID id, final StintRecording recording, final BlockPos at) {
        final Engine engine = Stint.engine();
        if (engine == null || !(recording instanceof Recording rec)) return new Begun(Optional.empty(), "no server is running");
        final Replay.Begun b = Replay.begin(engine, worker, id, rec, at, turn(engine, worker.serverLevel(), rec, at));
        return new Begun(b.replay().map(r -> r), b.why());
    }

    @Override
    public Begun resume(final ServerPlayer worker, final UUID id, final StintRecording recording, final BlockPos at) {
        final Engine engine = Stint.engine();
        if (engine == null || !(recording instanceof Recording rec)) return new Begun(Optional.empty(), "no server is running");
        final Replay.Begun b = Replay.resume(engine, worker, id, rec, at);
        return new Begun(b.replay().map(r -> r), b.why());
    }
}
