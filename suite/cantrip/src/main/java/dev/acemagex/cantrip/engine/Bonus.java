package dev.acemagex.cantrip.engine;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * A bonus to one stat [contract 2.3]: a scope (this spell, every spell carrying a tag, every spell), a percent and a
 * flat amount. Every source adds into the same two sums; no bonus multiplies another.
 */
public record Bonus(Scope scope, @Nullable ResourceLocation key, ResourceLocation stat, Amount percent, Amount flat) {

    public enum Scope { SPELL, TAG, GLOBAL }

    public Bonus {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(stat, "stat");
        Objects.requireNonNull(percent, "percent");
        Objects.requireNonNull(flat, "flat");
        if ((scope == Scope.GLOBAL) != (key == null)) throw new IllegalArgumentException("a " + scope + " bonus " + (key == null ? "needs" : "takes no") + " key");
    }

    /** Whether this bonus applies to a spell with this ID and these tags (after the pair's stage). */
    public boolean appliesTo(final ResourceLocation spell, final java.util.Set<ResourceLocation> tags) {
        return switch (scope) {
            case SPELL -> spell.equals(key);
            case TAG -> tags.contains(key);
            case GLOBAL -> true;
        };
    }
}
