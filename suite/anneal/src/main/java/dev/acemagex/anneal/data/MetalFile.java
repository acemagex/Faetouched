package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Metal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@code data/<namespace>/anneal/metal/<path>.json}: how a metal cools and the colours it shows (docs/data-formats.md). */
public final class MetalFile {

    private record Air(double degrees, double slow) {
        static final Codec<Air> CODEC = Strict.object(RecordCodecBuilder.<Air>create(i -> i.group(
                Strict.number(-300, 2000).optionalFieldOf("degrees", 20.0).forGetter(Air::degrees),
                Strict.number(1, 72000).fieldOf("slow").forGetter(Air::slow)
        ).apply(i, Air::new)), "degrees", "slow");
    }

    private static final Codec<Metal.Band> BAND = Strict.object(RecordCodecBuilder.<Metal.Band>create(i -> i.group(
            Strict.WORD.fieldOf("name").forGetter(Metal.Band::name),
            Strict.number(-300, 10000).fieldOf("from").forGetter(Metal.Band::from),
            Strict.COLOUR.fieldOf("colour").forGetter(Metal.Band::colour),
            Strict.number(0, 1).optionalFieldOf("glow", 0.0).forGetter(Metal.Band::glow),
            Codec.BOOL.optionalFieldOf("works", false).forGetter(Metal.Band::works),
            Codec.BOOL.optionalFieldOf("burns", false).forGetter(Metal.Band::burns)
    ).apply(i, Metal.Band::new)), "name", "from", "colour", "glow", "works", "burns");

    public static final Codec<Metal> CODEC = Strict.object(RecordCodecBuilder.<Metal>create(i -> i.group(
            Air.CODEC.fieldOf("air").forGetter(m -> new Air(m.air(), m.slow())),
            Strict.number(0, 500).optionalFieldOf("blend", 20.0).forGetter(Metal::blend),
            BAND.listOf(2, 16).fieldOf("bands").forGetter(Metal::bands)
    ).apply(i, (air, blend, bands) -> new Metal(air.degrees(), air.slow(), blend, bands))), "air", "blend", "bands")
            .validate(MetalFile::check);

    private MetalFile() {
    }

    private static DataResult<Metal> check(final Metal m) {
        final List<Metal.Band> bands = m.bands();
        final Set<String> names = new HashSet<>();
        boolean burning = false;
        for (int k = 0; k < bands.size(); k++) {
            final Metal.Band b = bands.get(k);
            if (!names.add(b.name())) return DataResult.error(() -> "bands: \"" + b.name() + "\" is there twice");
            if (k > 0) {
                final Metal.Band under = bands.get(k - 1);
                if (b.from() <= under.from()) {
                    return DataResult.error(() -> "bands: \"" + b.name() + "\" starts at " + b.from() + ", not above \"" + under.name() + "\" at " + under.from() + " (list them coldest first)");
                }
                if (k > 1 && b.from() - under.from() < 2 * m.blend()) {
                    return DataResult.error(() -> "blend: " + m.blend() + " on each side of an edge is more than half of \"" + under.name() + "\"");
                }
            }
            if (burning && !b.burns()) return DataResult.error(() -> "bands: \"" + b.name() + "\" is hotter than a band that burns, and does not burn");
            burning = b.burns();
        }
        if (bands.stream().noneMatch(Metal.Band::works)) return DataResult.error(() -> "bands: none has \"works\": true, so the metal could never be shaped");
        if (m.band(m.air()).burns() || m.band(m.air()).works()) {
            return DataResult.error(() -> "air: at " + m.air() + " degrees the metal is \"" + m.band(m.air()).name() + "\", which must be a band that neither works nor burns");
        }
        return DataResult.success(m);
    }
}
