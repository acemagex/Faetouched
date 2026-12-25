package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Bath;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<namespace>/anneal/bath/<path>.json}: a fluid to quench in (docs/data-formats.md).
 *
 * @param fluid the fluid, or the tag of fluids, this is the bath of
 * @param sound what a plunge into it sounds like
 */
public record BathFile(Fluid fluid, ResourceLocation sound, Bath rules) {

    /** A fluid's ID, or with {@code tag} a tag of fluids', written with a {@code #} before it. */
    public record Fluid(ResourceLocation id, boolean tag) {
        static final Codec<Fluid> CODEC = Codec.STRING.comapFlatMap(s -> {
            final boolean tag = s.startsWith("#");
            final ResourceLocation id = s.contains(":") ? ResourceLocation.tryParse(tag ? s.substring(1) : s) : null;
            return id == null ? DataResult.error(() -> "\"" + s + "\" is not a fluid (write \"namespace:path\", or \"#namespace:path\" for a tag)") : DataResult.success(new Fluid(id, tag));
        }, Fluid::toString);

        @Override
        public String toString() {
            return tag ? "#" + id : id.toString();
        }
    }

    public static final Codec<BathFile> CODEC = Strict.object(RecordCodecBuilder.<BathFile>create(i -> i.group(
            Fluid.CODEC.fieldOf("fluid").forGetter(BathFile::fluid),
            ResourceLocation.CODEC.fieldOf("sound").forGetter(BathFile::sound),
            Strict.number(0.01, 1).fieldOf("hardness").forGetter(b -> b.rules().hardness()),
            Strict.number(0, 1000).optionalFieldOf("forgives", 0.0).forGetter(b -> b.rules().forgives()),
            Strict.number(-300, 2000).optionalFieldOf("to", 60.0).forGetter(b -> b.rules().to())
    ).apply(i, (fluid, sound, hardness, forgives, to) -> new BathFile(fluid, sound, new Bath(hardness, forgives, to)))),
            "fluid", "sound", "hardness", "forgives", "to");
}
