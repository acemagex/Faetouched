package net.faetouched.fixes.fix.unium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** When the preview painter forgets what it decided, and when it paints again after a failure. */
class DtPreviewTreesTest {

    @BeforeAll
    static void listen() {
        NeoForge.EVENT_BUS.start();
        ParityProbe.setup();
    }

    @BeforeEach
    void fresh() {
        DtPreviewTrees.clear();
    }

    /** Asks for one preview, which fails, since Unium is not on the test's classpath; true when the painter tried. */
    private static boolean tries() {
        final long before = DtPreviewTrees.calls.sum();
        assertEquals(DtPreviewTrees.UNIUM, DtPreviewTrees.paint(null, 0, 0, 0L, null, null, null, null, 0));
        return DtPreviewTrees.calls.sum() > before;
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> cache(String name) throws ReflectiveOperationException {
        final Field f = DtPreviewTrees.class.getDeclaredField(name);
        f.setAccessible(true);
        return (Map<Object, Object>) f.get(null);
    }

    @Test
    void aFailureInOneWorldDoesNotReachTheNext() {
        assertTrue(tries());
        assertFalse(tries(), "after a failure Unium paints");
        DtPreviewTrees.clear(); // the server stopped
        assertTrue(tries(), "the next world's previews are painted again");
    }

    /** Dynamic Trees fills its species tables and tree codes anew on /reload: decided trees are of the old ones. */
    @Test
    void aReloadForgetsDecidedTreesAndPaintsAgain() throws ReflectiveOperationException {
        assertTrue(tries());
        for (String name : new String[]{"MEMO", "DECIDED", "SHAPES"}) {
            cache(name).put(ResourceLocation.withDefaultNamespace("overworld"), new Object());
        }
        NeoForge.EVENT_BUS.post(new OnDatapackSyncEvent(null, null));
        for (String name : new String[]{"MEMO", "DECIDED", "SHAPES"}) {
            assertTrue(cache(name).isEmpty(), name);
        }
        assertTrue(tries());
    }
}
