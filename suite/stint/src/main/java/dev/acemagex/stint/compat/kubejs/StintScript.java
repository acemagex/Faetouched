package dev.acemagex.stint.compat.kubejs;

import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;

/** The global {@code Stint} in server scripts: read-only records. Each answers null when there is none, or no server runs. */
public final class StintScript {

    StintScript() {
    }

    /** The record a blob's member or a position inside a zone belongs to. */
    public Record recordAt(final Level level, final BlockPos pos) {
        try {
            return StintApi.records(level.getServer()).at(level.dimension(), pos).map(Record::new).orElse(null);
        } catch (final IllegalStateException noServer) {
            return null;
        }
    }

    /** The record of an entity target. */
    public Record recordOf(final Entity entity) {
        try {
            return StintApi.records(entity.getServer()).of(entity).map(Record::new).orElse(null);
        } catch (final IllegalStateException noServer) {
            return null;
        }
    }

    /** The record by its identity key (a record's {@code target}). */
    public Record byKey(final Level level, final String identityKey) {
        try {
            return StintApi.records(level.getServer()).byKey(identityKey).map(Record::new).orElse(null);
        } catch (final IllegalStateException noServer) {
            return null;
        }
    }

    /** How many records the world holds. */
    public int count(final Level level) {
        try {
            return StintApi.records(level.getServer()).size();
        } catch (final IllegalStateException noServer) {
            return 0;
        }
    }

    /** A record, read only, for scripts. */
    public static final class Record {
        private final RecordView view;

        Record(final RecordView view) {
            this.view = view;
        }

        public String getTarget() {
            return view.identity().asKey();
        }

        public String getFile() {
            return view.targetFile().toString();
        }

        public String getSequence() {
            return view.sequence().map(Object::toString).orElse(null);
        }

        public boolean isReleased() {
            return view.released();
        }

        public Map<String, Double> getNumbers() {
            return view.numbers();
        }

        public int getMemberCount() {
            return view.target().members().size();
        }

        public int getHolderCount() {
            return view.holders().size();
        }

        public int getInputCount() {
            return view.inputs().size();
        }

        /** Each step as "id state" (with ":score" when scored), in order. */
        public List<String> getSteps() {
            return view.steps().stream().map((StepView s) -> s.id() + " " + s.state().name() + (s.score().isPresent() ? ":" + s.score().getAsDouble() : "")).toList();
        }

        /** A step's state (PENDING, PASSED, FAILED, SKIPPED), or null. */
        public String stepState(final String id) {
            return view.steps().stream().filter(s -> s.id().equals(id)).findFirst().map(s -> s.state().name()).orElse(null);
        }

        /** A time-gated step's deadline in game time, or -1. */
        public long stepDeadline(final String id) {
            return view.steps().stream().filter(s -> s.id().equals(id)).findFirst().map(s -> s.deadline().orElse(-1)).orElse(-1L);
        }

        public long getBegun() {
            return view.begun();
        }
    }
}
