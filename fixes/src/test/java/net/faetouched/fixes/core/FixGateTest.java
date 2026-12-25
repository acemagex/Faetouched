package net.faetouched.fixes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

class FixGateTest {

    private static final Fix CLIENT_FIX = new Fix("demo", Fix.Side.CLIENT,
            Map.of("caelus", List.of("7.0.1+1.21.1"), "other", List.of("1.0", "1.1")),
            List.of("demo.AMixin", "demo.BMixin"), "demo");

    private static Function<String, Optional<String>> mods(Map<String, String> loaded) {
        return id -> Optional.ofNullable(loaded.get(id));
    }

    @Test
    void armedWhenEveryModIsAtATestedVersion() {
        FixGate.Decision d = FixGate.decide(CLIENT_FIX, true,
                mods(Map.of("caelus", "7.0.1+1.21.1", "other", "1.1")), FixesConfig.defaults());
        assertTrue(d.active());
    }

    @Test
    void skippedOnAnUntestedVersionNamingBoth() {
        FixGate.Decision d = FixGate.decide(CLIENT_FIX, true,
                mods(Map.of("caelus", "7.0.2+1.21.1", "other", "1.0")), FixesConfig.defaults());
        assertFalse(d.active());
        assertTrue(d.reason().contains("caelus 7.0.2+1.21.1"), d.reason());
        assertTrue(d.reason().contains("7.0.1+1.21.1"), d.reason());
    }

    @Test
    void theFixesTiedToNeoForgeRunOnTheVersionsReadAndOnNoOther() {
        for (Fix fix : List.of(Fixes.CREATE_ITEM_RESCUE, Fixes.MIXIN_SIGNATURE_REPAIR)) {
            for (String version : List.of("21.1.265", "21.1.266", "21.1.267", "21.1.268")) {
                assertTrue(onNeoForge(fix, version).active(), fix.id() + " on " + version);
            }
            assertFalse(onNeoForge(fix, "21.1.264").active(), fix.id());
            assertFalse(onNeoForge(fix, "21.1.269").active(), fix.id());
        }
    }

    private static FixGate.Decision onNeoForge(Fix fix, String version) {
        return FixGate.decide(fix, false, mods(Map.of("create", "6.0.10", "neoforge", version)), FixesConfig.defaults());
    }

    @Test
    void skippedWhenAModIsMissing() {
        FixGate.Decision d = FixGate.decide(CLIENT_FIX, true, mods(Map.of("caelus", "7.0.1+1.21.1")), FixesConfig.defaults());
        assertFalse(d.active());
        assertEquals("other is not loaded", d.reason());
    }

    @Test
    void clientFixSkippedOnServer() {
        FixGate.Decision d = FixGate.decide(CLIENT_FIX, false,
                mods(Map.of("caelus", "7.0.1+1.21.1", "other", "1.0")), FixesConfig.defaults());
        assertFalse(d.active());
        assertEquals("client-only", d.reason());
    }

    @Test
    void toggleOffWins() {
        FixesConfig config = FixesConfig.parse("demo=false\n", List.of(CLIENT_FIX));
        FixGate.Decision d = FixGate.decide(CLIENT_FIX, true,
                mods(Map.of("caelus", "7.0.1+1.21.1", "other", "1.0")), config);
        assertFalse(d.active());
        assertTrue(d.reason().contains("turned off"), d.reason());
    }

    @Test
    void activeMixinsListsOnlyArmedFixes() {
        Fix serverFix = new Fix("srv", Fix.Side.SERVER, Map.of(), List.of("srv.CMixin"), "srv");
        List<FixGate.Decision> ds = FixGate.decideAll(List.of(CLIENT_FIX, serverFix), true,
                mods(Map.of("caelus", "7.0.1+1.21.1", "other", "1.0")), FixesConfig.defaults());
        assertEquals(List.of("demo.AMixin", "demo.BMixin"), FixGate.activeMixins(ds));
    }

    @Test
    void verifyMixinsAreListedOnlyInTheirFixsVerifyMode() {
        Fix checked = new Fix("checked", Fix.Side.BOTH, Map.of(), List.of("x.OrderMixin", "x.OrderVerifyMixin"), "checked");
        Fix other = new Fix("other_fix", Fix.Side.BOTH, Map.of(), List.of("y.OtherVerifyMixin"), "other");
        List<FixGate.Decision> ds = FixGate.decideAll(List.of(checked, other), false, mods(Map.of()), FixesConfig.defaults());
        assertEquals(List.of("x.OrderMixin"), FixGate.activeMixins(ds, id -> false));
        assertEquals(List.of("x.OrderMixin", "x.OrderVerifyMixin"), FixGate.activeMixins(ds, "checked"::equals));
        assertEquals(List.of("x.OrderMixin", "x.OrderVerifyMixin", "y.OtherVerifyMixin"), FixGate.activeMixins(ds));
    }

    @Test
    void onlyActiveFixesWithTheirSwitchOnAreVerifying() {
        Fix on = new Fix("on_fix", Fix.Side.BOTH, Map.of(), List.of("x.AMixin"), "on");
        Fix skipped = new Fix("skipped_fix", Fix.Side.BOTH, Map.of("target", List.of("1.0")), List.of("y.BMixin"), "skipped");
        List<FixGate.Decision> ds = FixGate.decideAll(List.of(on, skipped), false, mods(Map.of()), FixesConfig.defaults());
        assertEquals(List.of(), FixGate.verifying(ds, id -> false));
        assertEquals(List.of("on_fix"), FixGate.verifying(ds, id -> true));
        assertEquals(List.of(), FixGate.verifying(ds, "parked_fix"::equals));
    }

    @Test
    void badIdsAndEmptyVersionListsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Fix("Bad-Id", Fix.Side.BOTH, Map.of(), List.of(), ""));
        assertThrows(IllegalArgumentException.class, () -> new Fix("x", Fix.Side.BOTH, Map.of("m", List.of()), List.of(), ""));
    }
}
