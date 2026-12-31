package net.faetouched.fixes.fix.worldpreview;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class OneReadingTest {

    @Test
    void onlyTheLandItWasReadWithGetsIt() {
        final Object land = new Object();
        final Object resources = new Object();
        final OneReading.Read<Object> read = new OneReading.Read<>(land, resources);
        assertSame(resources, read.of(land));
        assertNull(read.of(new Object()));
    }

    /** Equal is not enough: two readings of the same data are equal, and each has holders of its own. */
    @Test
    void anotherReadingOfTheSameDataDoesNot() {
        final String land = new String("land");
        final OneReading.Read<Object> read = new OneReading.Read<>(land, new Object());
        assertNull(read.of(new String("land")));
    }

    @Test
    void beforeAnythingWasReadThereIsNothing() {
        assertNull(new OneReading.Read<>((Object) null, null).of(null));
    }
}
