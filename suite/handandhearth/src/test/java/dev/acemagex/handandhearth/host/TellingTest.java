package dev.acemagex.handandhearth.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.handandhearth.rules.Dose;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lift;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.Work;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** What is read of a thing at a station. */
class TellingTest {

    private static final Dose TWIST = new Dose("twist", List.of(), Optional.empty(), new Span(80, Long.MAX_VALUE), 100, false);

    private static String key(final Map<Fit, Lift<String>> lift, final long twist) {
        final Stage<String> stage = new Stage<>("fine", List.of(TWIST), Map.of(), lift);
        return ((TranslatableContents) Telling.of(null, new Work("test:spinning", "fine", Map.of("twist", twist)), Optional.of(stage), Optional.empty(), Optional.empty(), Optional.empty())
                .getFirst().getContents()).getKey();
    }

    @Test
    void whatIsShortOfItsMeasureSaysSo() {
        assertEquals("handandhearth.telling.stands.too_little", key(Map.of(), 10));
        assertEquals("handandhearth.telling.stands.too_little", key(Map.of(Fit.TOO_LITTLE, new Lift.Refused<>()), 10));
        assertEquals("handandhearth.telling.stands.right", key(Map.of(), 80));
    }

    @Test
    void whatWaitsSaysForWhat() {
        final Stage<String> stage = new Stage<>("fine", List.of(TWIST), Map.of(), Map.of());
        final TranslatableContents last = (TranslatableContents) Telling.of(null, new Work("test:spinning", "fine", Map.of("twist", 10L)), Optional.of(stage), Optional.empty(), Optional.empty(), Optional.of("wool"))
                .getLast().getContents();
        assertEquals("handandhearth.telling.waits", last.getKey());
        assertEquals("handandhearth.measure.wool", ((TranslatableContents) ((Component) last.getArgs()[0]).getContents()).getKey());
    }

    /** Going on is what spoils it, so nobody is told that it is not enough. */
    @Test
    void whatMayBeTakenAlreadyIsOnlyNamed() {
        final Map<Fit, Lift<String>> early = Map.of(Fit.TOO_LITTLE, new Lift.Gives<>("thread", Optional.empty()));
        assertEquals("handandhearth.stage.test.spinning.fine", key(early, 10));
        assertEquals("handandhearth.telling.stands.right", key(early, 80));
    }
}
