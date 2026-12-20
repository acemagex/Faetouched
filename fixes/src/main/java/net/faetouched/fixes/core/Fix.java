package net.faetouched.fixes.core;

import java.util.List;
import java.util.Map;

/**
 * One fix: what it patches, where it runs and which versions it was tested against.
 *
 * <p>Core classes never import Minecraft or target-mod classes: they run while Mixin is
 * still choosing what to apply, and loading a game class that early would break it.
 *
 * @param id             the fix's id and its toggle key in {@code config/faetouched_fixes.properties}
 * @param side           where it applies
 * @param testedVersions every mod the fix needs, mapped to the exact versions (as FML reports them)
 *                       it was tested with; any other version and the fix is skipped
 * @param mixins         its mixin classes, relative to {@code net.faetouched.fixes.mixin}
 * @param description    one line for the log and the docs
 */
public record Fix(String id, Side side, Map<String, List<String>> testedVersions, List<String> mixins, String description) {

    public enum Side {
        CLIENT, SERVER, BOTH;

        public boolean appliesTo(boolean isClient) {
            return this == BOTH || (this == CLIENT) == isClient;
        }
    }

    public Fix {
        if (id == null || !id.matches("[a-z][a-z0-9_]*")) {
            throw new IllegalArgumentException("fix id must be lower_snake_case: " + id);
        }
        testedVersions = Map.copyOf(testedVersions);
        mixins = List.copyOf(mixins);
        for (Map.Entry<String, List<String>> e : testedVersions.entrySet()) {
            if (e.getValue().isEmpty()) {
                throw new IllegalArgumentException(id + ": no tested versions for " + e.getKey());
            }
        }
    }
}
