package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * What an item is as a piece of a made tool, from {@code data/<namespace>/haftandhelm/piece/<path>.json}.
 *
 * @param place where on the tool it goes ({@code head}, {@code haft}): one piece at each
 * @param shape a word builds ask for ({@code pick}, {@code long})
 * @param parts the parts it brings, by their place among the tool's: their wear comes and goes with it
 * @param miningSpeed how fast the tool mines with it, against the item's own 1
 * @param tooHard blocks that no tool with it takes
 * @param attributes what the tool in the hand, or the garment on the body, adds to each attribute, by its ID
 * @param against what a garment with it takes off some kinds of damage, after what armour does
 * @param pricks the damage that a garment with it does to whoever strikes its wearer from close by
 * @param outWith what knocks it out again; without it, it is in for good
 * @param sound heard as it goes in or comes out
 */
public record Piece(ResourceLocation id, ItemMatch items, String place, String shape, Map<String, Part> parts, double miningSpeed, Optional<TagKey<Block>> tooHard,
        Map<ResourceLocation, Double> attributes, List<Against> against, double pricks, Optional<ItemMatch> outWith, Optional<ResourceLocation> sound, JsonObject source) {

    /** @param share how much of it, 0 to 1, while the garment is sound */
    public record Against(DamageMatch what, double share) { }

    public Piece {
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
        attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
        against = List.copyOf(against);
    }
}
