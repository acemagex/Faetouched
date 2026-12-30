package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * Stints recorded as players work them, and played again by a worker (0.25.0, docs/acts-and-replay.md). Stint records nobody by
 * itself: a mod says whom, and what becomes of the recording. Reached through {@link StintApi#recordings()}; server thread only.
 */
public interface Recordings {

    /**
     * Registered once, as the mod is made: {@code whom} is asked as a player begins a stint, and {@code to} is given the recording as
     * that stint completes. One that failed, was cut short or cannot be recorded whole gives none, and says why in the debug log.
     */
    void record(Predicate<ServerPlayer> whom, BiConsumer<ServerPlayer, StintRecording> to);

    /** A recording's stored form: for the server's own files. It is large, so never on an item, and never read from a client. */
    Codec<StintRecording> codec();

    /** What beginning a replay did: one under way, or why not; then nothing was begun or drawn. */
    record Begun(Optional<StintReplay> replay, String why) {
        public Begun {
            Objects.requireNonNull(replay, "replay");
            Objects.requireNonNull(why, "why");
        }
    }

    /**
     * Begins the recorded stint on the target at a block. The worker stands near enough to hold it and carries what it uses; its luck
     * is the recorded stint's, and a step that passes has the recorded score. {@code id}: the recording's own, for {@link #resume}.
     */
    Begun begin(ServerPlayer worker, UUID id, StintRecording recording, BlockPos at);

    /** Goes on with a replay begun before a restart or left; not when somebody else acted on the stint since. */
    Begun resume(ServerPlayer worker, UUID id, StintRecording recording, BlockPos at);
}
