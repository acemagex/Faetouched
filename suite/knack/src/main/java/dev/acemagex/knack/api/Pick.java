package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Condition;
import net.minecraft.resources.ResourceLocation;

/** An innate or derived slot's pick: the knack when the condition holds on the stack. The condition answers on a
 *  client. Since 0.1.0. */
public record Pick(Condition when, ResourceLocation knack) { }
