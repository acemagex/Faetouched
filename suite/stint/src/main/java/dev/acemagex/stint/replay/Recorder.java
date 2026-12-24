package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintBegunEvent;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.ActNotice;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;

/**
 * Records stints as players work them, one for each asking (0.20.0, the first of the two golem proofs). It hears the acts from the
 * engine, and a stint's start and end from Stint's own events. In memory only: a restart loses what is under way. Internal;
 * only the server rows make one.
 */
public final class Recorder implements ActNotice {

    private final Engine engine;
    /** Whose next stint to record, and how its piece is turned: a workpiece has no front of its own, so whoever asks says it. */
    private final Map<UUID, Rotation> asked = new HashMap<>();
    private final Map<String, ActLog> running = new HashMap<>();
    private final Map<UUID, Recording> done = new HashMap<>();

    public Recorder(final Engine engine) {
        this.engine = Objects.requireNonNull(engine, "engine");
    }

    /** Records the next stint this player begins. */
    public void next(final ServerPlayer player, final Rotation turn) {
        asked.put(player.getUUID(), turn);
        done.remove(player.getUUID());
    }

    /** The last stint recorded for them, once it has ended. */
    public Optional<Recording> last(final ServerPlayer player) {
        return Optional.ofNullable(done.get(player.getUUID()));
    }

    public void begun(final StintBegunEvent e) {
        final Optional<ServerPlayer> player = e.player();
        if (player.isEmpty() || !asked.containsKey(player.get().getUUID())) return;
        final RecordView r = e.record();
        final Optional<SequenceFile> seq = r.sequence().flatMap(id -> engine.data().sequence(id));
        final Target target = r.target();
        if (seq.isEmpty() || target.members().isEmpty()) return;
        final Rotation turn = asked.remove(player.get().getUUID());
        final BlockPos at = target.members().get(0);
        final ActLog log = new ActLog(r.targetFile(), seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(Workpiece.whole(player.get().serverLevel(), target.members()), seq.get(), turn),
                new Frame(at, turn), r.begun(), player.get().getUUID());
        // a click that ends the step before it is asked for twice, and the first of the two is refused: it is in no log
        if (seq.get().steps().stream().anyMatch(d -> d.endedBy().isPresent())) log.lack("a step of its sequence is ended by an act of another");
        running.put(r.identity().asKey(), log);
    }

    @Override
    public void taken(final Rec r, final StepDef step, final Optional<ServerPlayer> player, final Object act) {
        final ActLog log = running.get(r.identity().asKey());
        if (log != null) log.taken(player.map(ServerPlayer::getUUID), step.id(), step.typeId(), step.settings(), act, engine.now());
    }

    /** However it ended: a ruined carving is a recording too. */
    public void ended(final StintEndedEvent e) {
        final ActLog log = running.remove(e.record().identity().asKey());
        if (log != null) done.put(log.player(), log.recording());
    }
}
