package dev.acemagex.heddle.api;

import java.util.List;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * The describers registered per data component type (H4). Implemented by Heddle only; reached through
 * {@link HeddleApi#describers()}. Either side.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 8). Documentation: suite/heddle/docs/describers.md.
 */
public interface Describers {
    /** Whether a describer is registered for this type. */
    boolean has(DataComponentType<?> type);

    /** Every described type on the stack, in registration order: each describer's lines, one after another. */
    List<Component> describe(ItemStack stack, Item.TooltipContext context, TooltipFlag flag, @Nullable Player viewer);

    /** Every described type in a holder's components (a fluid stack's, a target summary's), in registration order. */
    List<Component> describe(DataComponentMap components, Item.TooltipContext context, TooltipFlag flag, @Nullable Player viewer);
}
