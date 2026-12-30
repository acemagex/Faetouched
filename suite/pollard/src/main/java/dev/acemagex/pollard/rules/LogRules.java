package dev.acemagex.pollard.rules;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.Set;

/** How a target file of the kind {@code pollard:log} has a player touch a lying log: with this in the main hand, and sneaking or not. */
public record LogRules(Optional<Tool> with, boolean sneaking) {

    private static final Set<String> KEYS = Set.of("with", "sneaking");
    private static final Codec<LogRules> CODEC = RecordCodecBuilder.create(i -> i.group(
            Tool.CODEC.optionalFieldOf("with").forGetter(LogRules::with),
            Codec.BOOL.optionalFieldOf("sneaking", false).forGetter(LogRules::sneaking)).apply(i, LogRules::new));

    public static DataResult<LogRules> read(final JsonObject json) {
        return Keys.read(json, KEYS, CODEC);
    }
}
