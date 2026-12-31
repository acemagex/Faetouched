package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.Heddle;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The network version against the cases of what a scene is made of. A new case adds no message, so nothing but the version turns
 * an older client away, and it would fail as soon as it was sent one (docs/architecture.md). Until 0.34.0's review a bent sheet
 * had come in under the old number, and every test passed.
 */
class SentFormsTest {

    @Test
    void aNewCaseRaisesTheNetworkVersion() {
        assertEquals("12: Anchor 4, Drawing 5, PickShape 5, PropModel 3, TargetId 3", Heddle.NETWORK_VERSION + ": "
                        + Stream.of(Anchor.class, Drawing.class, PickShape.class, PropModel.class, TargetId.class)
                        .map(c -> c.getSimpleName() + " " + c.getPermittedSubclasses().length).collect(Collectors.joining(", ")),
                "a form that is sent has another number of cases: raise Heddle.NETWORK_VERSION, then write both here");
    }
}
