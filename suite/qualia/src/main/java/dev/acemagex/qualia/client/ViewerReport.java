package dev.acemagex.qualia.client;

import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * What the recipe viewer plugin knows of one recipe, for {@code /qualia look recipe <id>} (0.8.1). The plugin sets the
 * hook at each reload and clears it when it does not run, so this package names no viewer's classes.
 */
public final class ViewerReport {

    /** Lines about one recipe; null while no viewer plugin of Qualia's has run. */
    public static volatile Function<ResourceLocation, List<String>> hook;

    private ViewerReport() {
    }
}
