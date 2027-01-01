package net.faetouched.fixes.fix.worldpreview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.packs.resources.CloseableResourceManager;
import org.junit.jupiter.api.Test;

class OneReadingTest {

    private final List<String> closed = new ArrayList<>();

    private CloseableResourceManager files(String name) {
        return (CloseableResourceManager) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {CloseableResourceManager.class}, (self, method, args) -> {
            if (method.getName().equals("close")) {
                closed.add(name);
            }
            return null;
        });
    }

    @Test
    void onlyTheLandItWasReadWithGetsIt() {
        final Object land = new Object();
        final Object resources = new Object();
        final CloseableResourceManager files = files("files");
        final OneReading.Read<Object> read = new OneReading.Read<>(land, resources, files);
        assertNull(read.of(new Object()));
        assertNull(read.filesOf(new Object()));
        assertSame(resources, read.of(land));
        assertSame(files, read.filesOf(land));
    }

    /** Equal is not enough: two readings of the same data are equal, and each has holders of its own. */
    @Test
    void anotherReadingOfTheSameDataDoesNot() {
        final String land = new String("land");
        final OneReading.Read<Object> read = new OneReading.Read<>(land, new Object(), files("files"));
        assertNull(read.of(new String("land")));
        assertNull(read.filesOf(new String("land")));
    }

    @Test
    void filesThatSomebodyHasAreTheirs() {
        final Object land = new Object();
        final OneReading.Read<Object> read = new OneReading.Read<>(land, new Object(), files("files"));
        read.filesOf(land);
        assertNull(read.filesOf(land), "given a second time");
        read.forget();
        assertEquals(List.of(), closed);
    }

    @Test
    void filesThatNobodyTookAreClosedOnce() {
        final OneReading.Read<Object> read = new OneReading.Read<>(new Object(), new Object(), files("files"));
        read.forget();
        read.forget();
        assertEquals(List.of("files"), closed);
    }

    @Test
    void beforeAnythingWasReadThereIsNothing() {
        final OneReading.Read<Object> none = new OneReading.Read<>((Object) null, null, null);
        assertNull(none.of(null));
        assertNull(none.filesOf(null));
        none.forget();
    }
}
