package dev.acemagex.qualia.display;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** What Qualia tells Heddle of a holder's values (0.10.0): which it names, and that the words are the tooltip's. */
class QualiaDescriberTest {

    private static final Quale VISCOSITY = TestQualia.quale("p:viscosity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":\"weighted\",\"name\":\"Viscosity\"}");
    private static final Quale TEMPER = TestQualia.quale("p:temper", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"name\":\"Temper\"}");
    private static final QualeSet SET = new QualeSet(List.of(LinesTest.PURITY, LinesTest.CUT, VISCOSITY, TEMPER));

    private static List<String> lines(final boolean item, final Map<String, Integer> stored) {
        final Map<net.minecraft.resources.ResourceLocation, Integer> values = new java.util.HashMap<>();
        stored.forEach((id, n) -> values.put(TestQualia.id(id), n));
        return QualiaCore.lines(QualiaValues.of(values), QualiaDescriber.here(item), SET).stream().map(Component::getString).toList();
    }

    @Test
    void aStackSaysWhatItsTooltipSays() {
        assertEquals(List.of("Cut: fair", "Purity: 90% ▲"), lines(true, Map.of("p:purity", 90, "p:cut", 2)));
    }

    @Test
    void whatDoesNotBelongOnAnItemIsShownAsUnknown() {
        assertEquals(List.of("Purity: 90% ▲", "p:gone: 3", "p:temper: 5", "p:viscosity: 40"),
                lines(true, Map.of("p:purity", 90, "p:viscosity", 40, "p:temper", 5, "p:gone", 3)));
    }

    @Test
    void bareComponentsMayBeAnItemsOrAFluids() {
        assertEquals(List.of("Cut: fair", "Purity: 90% ▲", "Viscosity: 40%", "p:temper: 5"),
                lines(false, Map.of("p:purity", 90, "p:cut", 2, "p:viscosity", 40, "p:temper", 5)));
    }

    @Test
    void aDefaultHasNoLine() {
        assertEquals(List.of(), lines(true, Map.of("p:purity", 0)));
        assertEquals(List.of(), lines(true, Map.of()));
    }
}
