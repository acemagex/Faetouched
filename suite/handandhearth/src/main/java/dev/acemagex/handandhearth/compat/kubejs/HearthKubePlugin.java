package dev.acemagex.handandhearth.compat.kubejs;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.registry.BuilderTypeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;

/**
 * Hand and Hearth's KubeJS plugin, named in {@code kubejs.plugins.txt} alone, which KubeJS reads: the four kinds of station a
 * startup script can make a block of (docs/scripts-and-viewers.md). What happens in one is for data files, never for a script.
 */
public final class HearthKubePlugin implements KubeJSPlugin {

    @Override
    public void registerBuilderTypes(final BuilderTypeRegistry registry) {
        registry.of(Registries.BLOCK, kinds -> {
            kinds.add(kind("stack"), StackBuilder.class, StackBuilder::new);
            kinds.add(kind("surface"), SurfaceBuilder.class, SurfaceBuilder::new);
            kinds.add(kind("vessel"), VesselBuilder.class, VesselBuilder::new);
            kinds.add(kind("site"), SiteBuilder.class, SiteBuilder::new);
        });
    }

    private static ResourceLocation kind(final String name) {
        return ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, name);
    }
}
