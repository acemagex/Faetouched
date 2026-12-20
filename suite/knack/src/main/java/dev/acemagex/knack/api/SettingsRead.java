package dev.acemagex.knack.api;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.RuleReader;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;

/** What a behaviour's settings reader is handed: the knack's ID, its file's {@code "settings"} (an empty object when the
 *  file has none), Heddle's rule reader for this load, and the side reading. Since 0.1.0. */
public record SettingsRead(ResourceLocation knack, JsonObject settings, RuleReader rules, LogicalSide side) { }
