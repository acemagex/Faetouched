package dev.acemagex.knack.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** /knack list's stand-in report: a knack whose cost or on_activate names a rule type nobody registered. */
class StandInsTest {

    private static KnackDefinition<?> knack(final String id, final String rest) {
        return KnackReader.read(ResourceLocation.parse(id), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\"" + rest + " }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
    }

    @Test
    void misspeltTypesAreNamed() {
        final KnackDefinition<?> typo = knack("mypack:typo", ", \"cost\": { \"when\": \"block\", \"amount\": { \"type\": \"if\", \"condition\": { \"type\": \"knack:runing\" }, \"then\": 1 } }");
        final KnackDefinition<?> fine = knack("mypack:fine", ", \"cost\": { \"when\": \"activation\", \"amount\": 2 }");
        final KnackDefinition<?> act = knack("mypack:act", ", \"on_activate\": { \"type\": \"mymod:mark\" }");
        final KnackSet set = new KnackSet(Map.of(typo.id(), typo, fine.id(), fine, act.id(), act), List.of(), Map.of(), List.of());
        final List<String> found = set.standIns(t -> t.getNamespace().equals("heddle"));
        assertEquals(List.of("mypack:act: its on_activate names mymod:mark, which nobody registered (it does nothing)",
                "mypack:typo: its block cost names knack:runing, which nobody registered (it costs 0)"), found);
    }
}
