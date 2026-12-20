package dev.acemagex.cantrip.api;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Which spells a restore reaches: one spell, every spell carrying a tag, or (both empty) every spell. */
public record ChargeSelector(Optional<ResourceLocation> spell, Optional<ResourceLocation> tag) {

    public static final ChargeSelector ALL = new ChargeSelector(Optional.empty(), Optional.empty());

    public ChargeSelector {
        if (spell.isPresent() && tag.isPresent()) throw new IllegalArgumentException("a selector names a spell or a tag, not both");
    }
}
