package net.faetouched.fixes.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Decides which fixes apply, from plain inputs (side, loaded mod versions, toggles), so the
 * rules are testable without the game.
 */
public final class FixGate {

    /** Whether a fix applies, and why not when it doesn't. */
    public record Decision(Fix fix, boolean active, String reason) {
    }

    private FixGate() {
    }

    public static Decision decide(Fix fix, boolean isClient, Function<String, Optional<String>> modVersion, FixesConfig config) {
        if (!config.isEnabled(fix.id())) {
            return new Decision(fix, false, config.offReason(fix.id()));
        }
        if (!fix.side().appliesTo(isClient)) {
            return new Decision(fix, false, fix.side() == Fix.Side.CLIENT ? "client-only" : "server-only");
        }
        // Sorted, so the reason names the same mod first on every run.
        for (Map.Entry<String, List<String>> e : new TreeMap<>(fix.testedVersions()).entrySet()) {
            final String modId = e.getKey();
            final Optional<String> loaded = modVersion.apply(modId);
            if (loaded.isEmpty()) {
                return new Decision(fix, false, modId + " is not loaded");
            }
            if (!e.getValue().contains(loaded.get())) {
                return new Decision(fix, false, modId + " " + loaded.get() + " is not a tested version (tested: "
                        + String.join(", ", e.getValue()) + "); re-test the fix and add the version");
            }
        }
        return new Decision(fix, true, "armed");
    }

    public static List<Decision> decideAll(List<Fix> fixes, boolean isClient, Function<String, Optional<String>> modVersion, FixesConfig config) {
        final List<Decision> out = new ArrayList<>();
        for (Fix fix : fixes) {
            out.add(decide(fix, isClient, modVersion, config));
        }
        return out;
    }

    /** The ids of the active fixes whose verify switch is on: a fix that is off, skipped or parked verifies nothing. */
    public static List<String> verifying(List<Decision> decisions, Predicate<String> verifyOn) {
        final List<String> out = new ArrayList<>();
        for (Decision d : decisions) {
            if (d.active() && verifyOn.test(d.fix().id())) {
                out.add(d.fix().id());
            }
        }
        return out;
    }

    /** The mixin classes of the active fixes, in list order, verify-only mixins included. */
    public static List<String> activeMixins(List<Decision> decisions) {
        return activeMixins(decisions, fixId -> true);
    }

    /**
     * The mixin classes of the active fixes, in list order. A mixin whose class name ends in
     * {@code VerifyMixin} is listed only when its fix's verify mode is on ({@code verifyOn}), so a
     * fix's comparison code costs nothing in a normal run.
     */
    public static List<String> activeMixins(List<Decision> decisions, Predicate<String> verifyOn) {
        final List<String> out = new ArrayList<>();
        for (Decision d : decisions) {
            if (d.active()) {
                for (String mixin : d.fix().mixins()) {
                    if (!mixin.endsWith("VerifyMixin") || verifyOn.test(d.fix().id())) {
                        out.add(mixin);
                    }
                }
            }
        }
        return out;
    }
}
