package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.stint.data.Defs.SessionDef;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What Stint asks Heddle for when a session begins (0.14.0): a target's own idle time and distance, or the kind's. */
class SessionRequestTest {

    private static final SessionDef OWN = new SessionDef(OptionalInt.of(6000), OptionalDouble.of(12));

    private static BeginRequest request(final ResourceLocation kind, final SessionDef own) {
        return Sessions.request(kind, "key", Optional.empty(), own);
    }

    @Test
    void aTargetsOwnLimitsAreAskedFor() {
        final BeginRequest r = request(Sessions.KIND, OWN);
        assertEquals(OptionalInt.of(6000), r.idleTicks());
        assertEquals(OptionalDouble.of(12), r.maxDistance());
    }

    @Test
    void withNoneTheKindsHold() {
        final BeginRequest r = request(Sessions.KIND, SessionDef.DEFAULT);
        assertEquals(OptionalInt.empty(), r.idleTicks());
        assertEquals(OptionalDouble.empty(), r.maxDistance());
    }

    @Test
    void aLiveSessionNeverGetsAnIdleTime() {
        final BeginRequest r = request(Sessions.LIVE, OWN);
        assertEquals(OptionalInt.empty(), r.idleTicks());
        assertEquals(OptionalDouble.of(12), r.maxDistance());
    }
}
