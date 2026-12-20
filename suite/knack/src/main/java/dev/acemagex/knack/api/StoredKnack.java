package dev.acemagex.knack.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A conferred knack stored on a stack but not in effect: its slot is gone, it is no longer allowed there, or its file
 *  is not loaded. Kept, shown greyed in the tooltip, never acting. Since 0.1.0. */
public record StoredKnack(String slot, ResourceLocation knack, boolean fixed, Component why) { }
