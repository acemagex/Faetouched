package dev.acemagex.knack.api;

import net.minecraft.world.item.ItemStack;

/** A knack on a carrier: which tool type and slot, from which source. Since 0.1.0. */
public record Carried(CarrierKind kind, ItemStack stack, ToolType toolType, SlotSpec slot, KnackSource source) { }
