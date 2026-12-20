package dev.acemagex.knack.api;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** One slot of a tool type. knacks: a conferred slot's allowed knacks, in the order {@code knack:swap} cycles; picks: an
 *  innate or derived slot's picks. Since 0.1.0. */
public record SlotSpec(String id, SlotKind kind, KnackSource source, List<ResourceLocation> knacks, List<Pick> picks) {

    public SlotSpec {
        knacks = List.copyOf(knacks);
        picks = List.copyOf(picks);
    }
}
