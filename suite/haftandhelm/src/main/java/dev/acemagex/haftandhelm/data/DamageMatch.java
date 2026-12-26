package dev.acemagex.haftandhelm.data;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** Any of these kinds of damage, or any in these tags. */
public record DamageMatch(Set<ResourceLocation> types, Set<TagKey<DamageType>> tags) {

    public DamageMatch {
        types = Set.copyOf(types);
        tags = Set.copyOf(tags);
    }

    public boolean test(final DamageSource source) {
        return tags.stream().anyMatch(source::is) || source.typeHolder().unwrapKey().filter(k -> types.contains(k.location())).isPresent();
    }
}
