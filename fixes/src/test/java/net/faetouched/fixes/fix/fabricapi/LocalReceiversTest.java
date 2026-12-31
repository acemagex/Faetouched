package net.faetouched.fixes.fix.fabricapi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

class LocalReceiversTest {

    @Test
    void whoLeftIsForgottenInEveryTableAndNobodyElse() {
        Map<Object, String> rolls = LocalReceivers.table();
        Map<Object, String> settings = LocalReceivers.table();
        rolls.put("left", "a");
        rolls.put("stays", "b");
        settings.put("left", "c");
        LocalReceivers.forget("left"::equals);
        assertEquals(Map.of("stays", "b"), rolls);
        assertEquals(Map.of(), settings);
    }
}
