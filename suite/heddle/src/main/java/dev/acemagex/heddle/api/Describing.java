package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * What a {@link Describer} is handed: the value and its type, the holder's whole component map, the stack when the holder
 * is an item (a describer such as Qualia's builds its lines from the whole stack), the tooltip context and flag, and the
 * player looking, if known. The stack is the caller's: a describer must not change it.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 8).
 */
public record Describing<T>(DataComponentType<T> type, T value, DataComponentMap components, Optional<ItemStack> stack, Item.TooltipContext context,
        TooltipFlag flag, Optional<Player> viewer) {
    public Describing {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(components, "components");
        Objects.requireNonNull(stack, "stack");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(viewer, "viewer");
    }
}
