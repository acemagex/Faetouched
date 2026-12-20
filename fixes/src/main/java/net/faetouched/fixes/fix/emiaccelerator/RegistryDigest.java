package net.faetouched.fixes.fix.emiaccelerator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Fix {@code emi_accelerator_registry_key}. EMI Accelerator keys its stack cache on the mod list
 * alone, so items and blocks registered without a mod change (KubeJS startup scripts, MBD2
 * machine files) stay out of EMI until {@code /emiacc reload --force}. This appends every item and
 * block id to the text it hashes, so any change to those registries rebuilds the cache once.
 */
public final class RegistryDigest {

    private RegistryDigest() {
    }

    /**
     * The bytes EMI Accelerator would hash, followed by each named section's ids, sorted, one per
     * line. Sorting makes the result independent of registration order.
     */
    public static byte[] append(byte[] original, String firstName, Collection<String> first, String secondName,
            Collection<String> second) {
        StringBuilder text = new StringBuilder();
        section(text, firstName, first);
        section(text, secondName, second);
        byte[] extra = text.toString().getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[original.length + extra.length];
        System.arraycopy(original, 0, out, 0, original.length);
        System.arraycopy(extra, 0, out, original.length, extra.length);
        return out;
    }

    private static void section(StringBuilder text, String name, Collection<String> ids) {
        List<String> sorted = new ArrayList<>(ids);
        sorted.sort(null);
        text.append("\n#faetouched_fixes:").append(name).append('\n');
        for (String id : sorted) {
            text.append(id).append('\n');
        }
    }
}
