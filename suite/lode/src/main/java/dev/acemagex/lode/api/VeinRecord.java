package dev.acemagex.lode.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * One vein as Lode placed it: its ore (the data file's ID), the member block nearest the vein's middle, and its size in
 * blocks. A record of placement only: it does not know what players have mined since.
 */
public record VeinRecord(ResourceLocation ore, BlockPos centre, int size) {
}
