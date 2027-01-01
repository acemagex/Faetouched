package net.faetouched.fixes.fix.worldpreview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        assertNull(read.take(new Object()));
        final OneReading.Taken<Object> taken = read.take(land);
        assertSame(resources, taken.resources());
        assertSame(files, taken.files());
        assertEquals(List.of(), closed);
    }

    /** Equal is not enough: two readings of the same data are equal, and each has holders of its own. */
    @Test
    void anotherReadingOfTheSameDataDoesNot() {
        final OneReading.Read<Object> read = new OneReading.Read<>(new String("land"), new Object(), files("files"));
        assertNull(read.take(new String("land")));
    }

    @Test
    void filesThatSomebodyHasAreTheirs() {
        final Object land = new Object();
        final OneReading.Read<Object> read = new OneReading.Read<>(land, new Object(), files("files"));
        assertNotNull(read.take(land));
        assertNull(read.take(land), "given a second time");
        read.forget();
        assertEquals(List.of(), closed);
    }

    /** What was read is gone from memory: then the files alone are of no use, and whoever asked opens and reads as before. */
    @Test
    void neverTheFilesAlone() {
        final Object land = new Object();
        final OneReading.Read<Object> read = new OneReading.Read<>(land, null, files("files"));
        assertNull(read.take(land));
        assertEquals(List.of("files"), closed);
    }

    /** Its map was put away before a stand-in came. */
    @Test
    void filesThatNobodyTookAreClosedOnce() {
        final Object land = new Object();
        final OneReading.Read<Object> read = new OneReading.Read<>(land, new Object(), files("files"));
        read.forget();
        read.forget();
        assertEquals(List.of("files"), closed);
        assertNull(read.take(land), "closed files are given to nobody");
    }

    @Test
    void beforeAnythingWasReadThereIsNothing() {
        final OneReading.Read<Object> none = new OneReading.Read<>((Object) null, null, null);
        assertNull(none.take(null));
        none.forget();
    }
}
