package net.faetouched.fixes.fix.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Each way an item can be missing gives a report that tells it from the others. */
class ItemAuditTest {

    private static final int COUNT = 60;

    private final List<ItemAudit.Listed> listed = new ArrayList<>();
    private final Map<Object, String> byKey = new HashMap<>();
    private final Map<String, Object> byName = new HashMap<>();

    @BeforeEach
    void registerAll() {
        for (int i = 1; i <= COUNT; i++) {
            Object key = new Object();
            listed.add(new ItemAudit.Listed("create:item_" + i, key));
            byKey.put(key, "item " + i);
            byName.put("create:item_" + i, key);
        }
    }

    private List<ItemAudit.Missing> missing() {
        return ItemAudit.missing(listed, byKey::get, item -> byName.get(item.name()));
    }

    private Object key(int place) {
        return listed.get(place - 1).key();
    }

    private static String hash(Object key) {
        return Integer.toHexString(System.identityHashCode(key));
    }

    @Test
    void nothingMissingFindsNothing() {
        assertTrue(missing().isEmpty());
    }

    @Test
    void sameKeyNotFoundByItsHash() {
        byKey.remove(key(7));
        List<String> report = ItemAudit.report(missing(), COUNT);
        assertEquals(2, report.size());
        assertEquals("1 of 60 items are not found by their key; the first is number 7", report.get(0));
        assertEquals("create:item_7: number 7 of 60, key hash " + hash(key(7)) + ", name in the registry under the same "
                + "key object (hash " + hash(key(7)) + ")", report.get(1));
    }

    @Test
    void nameRegisteredUnderAnotherKey() {
        Object other = new Object();
        byKey.put(other, byKey.remove(key(7)));
        byName.put("create:item_7", other);
        String line = ItemAudit.report(missing(), COUNT).get(1);
        assertTrue(line.contains("under another key object (hash " + hash(other) + ")"), line);
        assertTrue(line.contains("key hash " + hash(key(7))), line);
    }

    @Test
    void oneItemNeverRegistered() {
        byKey.remove(key(7));
        byName.remove("create:item_7");
        List<String> report = ItemAudit.report(missing(), COUNT);
        assertFalse(report.get(0).contains("to the end"), report.get(0));
        assertTrue(report.get(1).endsWith("name not in the registry"), report.get(1));
    }

    @Test
    void everyItemFromOnePlaceOn() {
        for (int i = 11; i <= COUNT; i++) {
            byKey.remove(key(i));
            byName.remove("create:item_" + i);
        }
        List<String> report = ItemAudit.report(missing(), COUNT);
        assertEquals("50 of 60 items are not found by their key; the first is number 11, and every item from there to "
                + "the end is missing", report.get(0));
        assertEquals(1 + ItemAudit.MAX_LINES + 1, report.size());
        assertEquals("and 10 more", report.get(report.size() - 1));
    }

    @Test
    void aLookupThatFailsOnlyOnceIsSaid() {
        int[] asked = {0};
        List<ItemAudit.Missing> missing = ItemAudit.missing(listed,
                key -> key == key(7) && asked[0]++ == 0 ? null : byKey.get(key), item -> byName.get(item.name()));
        assertEquals(1, missing.size());
        String line = ItemAudit.report(missing, COUNT).get(1);
        assertTrue(line.endsWith(", found by a second lookup"), line);
    }
}
