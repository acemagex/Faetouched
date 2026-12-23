package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.regex.Pattern;
import net.minecraft.world.item.ItemStack;

/**
 * One stack in another, by its name there ({@link StackParts}).
 *
 * <p>Since 0.24.0. Documentation: suite/heddle/docs/stack-parts.md.
 *
 * @param name what the holder calls it, {@code head} or {@code binding}: 1 to 32 of {@code a-z 0-9 _}, or several of those
 *             joined by {@code /} for a part of a part
 */
public record StackPart(String name, ItemStack stack) {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,32}(/[a-z0-9_]{1,32})*");

    public StackPart {
        Objects.requireNonNull(stack, "stack");
        if (!NAME.matcher(name).matches()) throw new IllegalArgumentException("a part's name is 1 to 32 of a-z, 0-9 and _, not \"" + name + "\"");
    }
}
