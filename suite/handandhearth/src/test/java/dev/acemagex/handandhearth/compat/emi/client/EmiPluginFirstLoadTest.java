package dev.acemagex.handandhearth.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.handandhearth.data.Definitions;
import dev.emi.emi.api.EmiRegistry;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** EMI loads the plugin through its annotation and calls it; here with a stand-in for its registry and no game. */
class EmiPluginFirstLoadTest {

    private static final Supplier<Definitions<Item>> FILES = HearthEmiPlugin.files;

    private final List<String> calls = new ArrayList<>();

    private EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? 0 : null;
        });
    }

    @AfterEach
    void restore() {
        HearthEmiPlugin.files = FILES;
    }

    @Test
    void withNothingToShowItAddsNothing() {
        HearthEmiPlugin.files = Definitions::empty;
        final HearthEmiPlugin plugin = assertDoesNotThrow(HearthEmiPlugin::new);
        assertDoesNotThrow(() -> plugin.register(registry()));
        assertEquals(List.of(), calls);
    }

    @Test
    void aFaultInsideIsNotPassedOn() {
        HearthEmiPlugin.files = () -> {
            throw new IllegalStateException("a stand-in fault");
        };
        assertDoesNotThrow(() -> new HearthEmiPlugin().register(registry()));
        assertEquals(List.of(), calls);
    }
}
