package dev.acemagex.knack.api;

import net.minecraft.resources.ResourceLocation;

/** One of a knack's named sounds: a sound event, its volume (0 to 4) and pitch (0.5 to 2). Since 0.1.0. */
public record KnackSound(ResourceLocation sound, float volume, float pitch) { }
