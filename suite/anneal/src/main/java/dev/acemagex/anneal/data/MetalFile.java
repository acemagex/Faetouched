package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Metal;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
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
            Codec.BOOL.optionalFieldOf("burns", false).forGetter(Metal.Band::burns),
            Codec.BOOL.optionalFieldOf("hardens", false).forGetter(Metal.Band::hardens)
    ).apply(i, Metal.Band::new)), "name", "from", "colour", "glow", "works", "burns", "hardens");

    private static final Codec<Metal.Tint> TINT = Strict.object(RecordCodecBuilder.<Metal.Tint>create(i -> i.group(
            Strict.WORD.fieldOf("name").forGetter(Metal.Tint::name),
            Strict.number(-300, 10000).fieldOf("from").forGetter(Metal.Tint::from),
            Strict.COLOUR.fieldOf("colour").forGetter(Metal.Tint::colour)
    ).apply(i, Metal.Tint::new)), "name", "from", "colour");

    private static final Codec<Metal.Temper> TEMPER = Strict.object(RecordCodecBuilder.<Metal.Temper>create(i -> i.group(
            TINT.listOf(1, 16).fieldOf("colours").forGetter(Metal.Temper::colours),
            Strict.number(-300, 10000).fieldOf("gone").forGetter(Metal.Temper::gone)
    ).apply(i, Metal.Temper::new)), "colours", "gone");

    private static final Codec<Metal.Best> BEST = Strict.object(RecordCodecBuilder.<Metal.Best>create(i -> i.group(
            Strict.number(0, 1).fieldOf("poor").forGetter(Metal.Best::poor),
            Strict.number(0, 1).fieldOf("pure").forGetter(Metal.Best::pure)
    ).apply(i, Metal.Best::new)), "poor", "pure").validate(b -> b.poor() <= b.pure()
            ? DataResult.success(b)
            : DataResult.error(() -> "best: poor: " + b.poor() + " is above pure: " + b.pure() + ", so the cleaner metal would be the worse"));

    public static final Codec<Metal> CODEC = Strict.object(RecordCodecBuilder.<Metal>create(i -> i.group(
            Air.CODEC.fieldOf("air").forGetter(m -> new Air(m.air(), m.slow())),
            Strict.number(0, 500).optionalFieldOf("blend", 20.0).forGetter(Metal::blend),
            BAND.listOf(2, 16).fieldOf("bands").forGetter(Metal::bands),
            TEMPER.optionalFieldOf("temper").forGetter(m -> m.temper().colours().isEmpty() ? Optional.empty() : Optional.of(m.temper())),
            BEST.optionalFieldOf("best", Metal.Best.ANY).forGetter(Metal::best)
    ).apply(i, (air, blend, bands, temper, best) -> new Metal(air.degrees(), air.slow(), blend, bands, temper.orElse(Metal.Temper.NONE), best))), "air", "blend", "bands", "temper", "best")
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
        return checkTemper(m);
    }

    /** What can be hardened can be tempered, and is soft again before it can be hardened again. */
    private static DataResult<Metal> checkTemper(final Metal m) {
        final List<Metal.Band> bands = m.bands();
        final List<Metal.Tint> colours = m.temper().colours();
        if (!m.hardens()) return colours.isEmpty() ? DataResult.success(m) : DataResult.error(() -> "temper: no band has \"hardens\": true, so there would never be a hard piece to temper");
        if (colours.isEmpty()) return DataResult.error(() -> "temper: missing, though a band has \"hardens\": true (give the colours a hard piece runs through)");
        final int first = m.index(m.hardensFrom());
        for (int k = first; k < bands.size(); k++) {
            final Metal.Band b = bands.get(k);
            if (b.hardens() && b.from() >= m.hardensTo()) return DataResult.error(() -> "bands: \"" + b.name() + "\" hardens and a duller band between it and \"" + bands.get(first).name() + "\" does not");
            if (b.hardens() && b.burns()) return DataResult.error(() -> "bands: \"" + b.name() + "\" burns, so it cannot be the colour to quench from");
        }
        if (m.band(m.air()).hardens()) return DataResult.error(() -> "air: at " + m.air() + " degrees the metal would harden with no heat at all");
        final Set<String> names = new HashSet<>();
        double under = m.air();
        for (final Metal.Tint t : colours) {
            final double before = under;
            if (!names.add(t.name())) return DataResult.error(() -> "temper: \"" + t.name() + "\" is there twice");
            if (t.from() <= before) return DataResult.error(() -> "temper: \"" + t.name() + "\" starts at " + t.from() + ", not above " + before + " (list them coldest first, all above the air)");
            under = t.from();
        }
        final double last = under;
        if (m.temper().gone() <= last) return DataResult.error(() -> "temper: gone: " + m.temper().gone() + " is not above the last colour at " + last);
        if (m.temper().gone() > m.hardensFrom()) return DataResult.error(() -> "temper: gone: " + m.temper().gone() + " is above " + m.hardensFrom() + ", where the metal can be hardened again: it must be soft by then");
        return DataResult.success(m);
    }
}
