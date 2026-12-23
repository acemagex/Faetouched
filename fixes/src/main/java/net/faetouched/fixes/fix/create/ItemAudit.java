package net.faetouched.fixes.fix.create;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Fix {@code create_item_rescue}: compares a list of registered names with the registry that should hold them,
 * and describes each one the registry cannot find by its key. It only reads. The four causes it tells apart are
 * in {@code fixes/docs/runtime-and-ui.md}.
 */
public final class ItemAudit {

    /** At most this many missing items get a line of their own. */
    static final int MAX_LINES = 40;

    private ItemAudit() {
    }

    /** An item on the list: its name, and the key its holder looks it up by. */
    public record Listed(String name, Object key) {
    }

    /**
     * An item the registry did not find by its key.
     *
     * @param place         its place in the list, from 1
     * @param registeredKey the key the registry holds under the item's name, or null if it lacks the name
     * @param foundOnRetry  whether a second lookup by the same key found it
     */
    public record Missing(int place, Listed item, Object registeredKey, boolean foundOnRetry) {
    }

    /**
     * The listed items that {@code findByKey} does not find, in list order.
     *
     * @param findByKey    the lookup that {@code DeferredHolder.value} makes: null when there is no such key
     * @param keyUnderName the key the registry holds under a listed item's name, or null
     */
    public static List<Missing> missing(List<Listed> listed, Function<Object, ?> findByKey,
            Function<Listed, ?> keyUnderName) {
        List<Missing> missing = new ArrayList<>(0);
        for (int i = 0; i < listed.size(); i++) {
            Listed item = listed.get(i);
            if (findByKey.apply(item.key()) == null) {
                Object registered = keyUnderName.apply(item);
                missing.add(new Missing(i + 1, item, registered, findByKey.apply(item.key()) != null));
            }
        }
        return missing;
    }

    /** The log lines for a list with missing items: a summary, then one line for each. */
    public static List<String> report(List<Missing> missing, int listed) {
        List<String> lines = new ArrayList<>();
        int first = missing.get(0).place();
        boolean toTheEnd = missing.size() == listed - first + 1;
        lines.add(missing.size() + " of " + listed + " items are not found by their key; the first is number " + first
                + (toTheEnd ? ", and every item from there to the end is missing" : ""));
        for (Missing m : missing.subList(0, Math.min(missing.size(), MAX_LINES))) {
            lines.add(describe(m, listed));
        }
        if (missing.size() > MAX_LINES) {
            lines.add("and " + (missing.size() - MAX_LINES) + " more");
        }
        return lines;
    }

    private static String describe(Missing m, int listed) {
        Object held = m.item().key();
        Object registered = m.registeredKey();
        String registry;
        if (registered == null) {
            registry = "name not in the registry";
        } else {
            registry = "name in the registry under " + (registered == held ? "the same key object" : "another key object")
                    + " (hash " + hash(registered) + ")";
        }
        return m.item().name() + ": number " + m.place() + " of " + listed + ", key hash " + hash(held) + ", " + registry
                + (m.foundOnRetry() ? ", found by a second lookup" : "");
    }

    private static String hash(Object key) {
        return Integer.toHexString(System.identityHashCode(key));
    }
}
