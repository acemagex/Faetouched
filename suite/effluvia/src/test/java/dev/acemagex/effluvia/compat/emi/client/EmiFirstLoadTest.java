package dev.acemagex.effluvia.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.world.SharedData;
import dev.emi.emi.api.EmiRegistry;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** EMI loads the plugin and calls it before a server has sent anything. */
class EmiFirstLoadTest {

    @Test
    void withNoGasNothingIsAdded() {
        final List<String> calls = new ArrayList<>();
        new EffluviaEmiPlugin().register((EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            return null;
        }));
        assertEquals(List.of(), calls);
        // The plugin catches what goes wrong, which would add nothing either: so what it asks for must be there.
        assertSame(Definitions.EMPTY, SharedData.client());
    }
}
