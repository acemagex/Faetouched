package dev.acemagex.cantrip.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cantrip.client.ClientConfig;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Pages;
import dev.emi.emi.api.EmiRegistry;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The EMI plugin's first load, as every client entry point gets one: EMI finds the class and calls {@code register}. A stand-in
 *  registry writes the calls down. What its pages show needs the game's items: the row {@code recipe-pages}, and a client. */
class EmiPluginFirstLoadTest {

    private static final Supplier<Pages.Sent> SENT = CantripEmiPlugin.sent;
    private final List<String> calls = new ArrayList<>();

    private EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? 0 : null;
        });
    }

    @AfterEach
    void restore() {
        CantripEmiPlugin.sent = SENT;
    }

    @Test
    void withNoPartsThereAreNoTabs() {
        CantripEmiPlugin.sent = () -> new Pages.Sent(PartsValue.EMPTY, PairWords.EMPTY, MadeParts.EMPTY);
        final CantripEmiPlugin plugin = assertDoesNotThrow(CantripEmiPlugin::new);
        assertDoesNotThrow(() -> plugin.register(registry()));
        assertEquals(List.of(), calls);
    }

    @Test
    void aFaultStaysInside() {
        final boolean[] asked = new boolean[1];
        CantripEmiPlugin.sent = () -> {
            asked[0] = true;
            throw new IllegalStateException("a stand-in fault");
        };
        assertDoesNotThrow(() -> new CantripEmiPlugin().register(registry()));
        assertEquals(true, asked[0], "the switch is on before its file is read: " + ClientConfig.recipeViewer());
        assertEquals(List.of(), calls);
    }
}
