package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/** What a touch or a begin made of a target. Sealed, and open to new cases in a minor release: a switch needs a default branch. */
public sealed interface StintStart {

    /** A new stint began (on a new target, or on a released record). */
    record Begun(RecordView record) implements StintStart {
        public Begun {
            Objects.requireNonNull(record, "record");
        }
    }

    /** The session was taken on a stint already in play. */
    record Resumed(RecordView record) implements StintStart {
        public Resumed {
            Objects.requireNonNull(record, "record");
        }
    }

    /** Refused, with the reason to show the player (too large, move closer, held by another, inputs lacking). */
    record Refused(Component reason) implements StintStart {
        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }

    /** No target file finds this touch, or the one named is not for this workpiece: the click is not Stint's. */
    record NotThis() implements StintStart { }
}
