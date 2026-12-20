package dev.acemagex.heddle.script;

import com.mojang.logging.LogUtils;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** The IDs scripts give: a string {@code namespace:path} or a ResourceLocation, checked against the namespace rule. */
final class ScriptIds {

    private static final Logger LOG = LogUtils.getLogger();

    private ScriptIds() {
    }

    /** The ID, or null after one log line when it is malformed or in a reserved namespace. */
    @Nullable
    static ResourceLocation parse(final String what, @Nullable final Object id, final Predicate<String> reservedNamespace) {
        final ResourceLocation rl;
        if (id instanceof ResourceLocation r) {
            rl = r;
        } else {
            final String text = id == null ? "" : String.valueOf(id);
            rl = text.indexOf(':') > 0 ? ResourceLocation.tryParse(text) : null;
            if (rl == null) {
                LOG.error("Heddle: {} \"{}\" refused: an ID is written namespace:path, in lower case (the pack's own namespace, not a mod's)", what, text);
                return null;
            }
        }
        if (reservedNamespace.test(rl.getNamespace())) {
            LOG.warn("Heddle: {} {} refused: {} is {}, and a script uses a namespace of its own", what, rl, rl.getNamespace(),
                    "minecraft".equals(rl.getNamespace()) ? "Minecraft's" : "a loaded mod's ID");
            return null;
        }
        return rl;
    }
}
