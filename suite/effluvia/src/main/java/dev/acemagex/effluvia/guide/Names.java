package dev.acemagex.effluvia.guide;

import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

/** What the pages call things. A reference is an id, or a tag with its {@code #}. */
public interface Names {

    Component block(String ref);

    Component fluid(String ref);

    Component item(String id);

    Component effect(String id);

    /** The names the game shows. */
    Names GAME = new Names() {
        @Override
        public Component block(final String ref) {
            return ref.startsWith("#") ? tag("block", ref) : BuiltInRegistries.BLOCK.get(ResourceLocation.parse(ref)).getName();
        }

        @Override
        public Component fluid(final String ref) {
            return ref.startsWith("#") ? tag("fluid", ref) : BuiltInRegistries.FLUID.get(ResourceLocation.parse(ref)).getFluidType().getDescription();
        }

        @Override
        public Component item(final String id) {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDescription();
        }

        @Override
        public Component effect(final String id) {
            final MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(ResourceLocation.parse(id));
            return effect == null ? Component.literal(id) : effect.getDisplayName();
        }
    };

    /** A tag's name by the key other mods use for it too, or its last part in plain words. */
    static Component tag(final String registry, final String ref) {
        final ResourceLocation id = ResourceLocation.parse(ref.substring(1));
        final String words = Arrays.stream(id.getPath().substring(id.getPath().lastIndexOf('/') + 1).split("_")).filter(w -> !w.isEmpty())
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining(" "));
        return Component.translatableWithFallback("tag." + registry + "." + id.getNamespace() + "." + id.getPath().replace('/', '.'), words);
    }
}
