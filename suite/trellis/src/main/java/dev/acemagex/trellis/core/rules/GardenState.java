package dev.acemagex.trellis.core.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A session's whole state, for the record (never sent to clients): what {@link GardenSession#checkpoint()} gives and
 * {@link GardenSession#resume} reads, so a resumed board plays on exactly as it would have. Nested records, since DFU's
 * record codec takes at most 16 fields; a UUID as two longs, since Minecraft's UUID codec is a game class.
 */
public record GardenState(Meta meta, Economy economy, List<CellRec> cells, List<PollRec> polls, List<PestRec> pests) {

    public static final int FORMAT = 1;

    public record Meta(int format, int width, int depth, int tier, List<String> four, long rng, long tick, boolean over,
                       int bestRound) {
        static final Codec<Meta> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("format").forGetter(Meta::format),
                Codec.INT.fieldOf("width").forGetter(Meta::width),
                Codec.INT.fieldOf("depth").forGetter(Meta::depth),
                Codec.INT.fieldOf("tier").forGetter(Meta::tier),
                Codec.STRING.listOf().fieldOf("four").forGetter(Meta::four),
                Codec.LONG.fieldOf("rng").forGetter(Meta::rng),
                Codec.LONG.fieldOf("tick").forGetter(Meta::tick),
                Codec.BOOL.fieldOf("over").forGetter(Meta::over),
                Codec.INT.fieldOf("best_round").forGetter(Meta::bestRound)
        ).apply(i, Meta::new));
    }

    public record ChargeRec(int cap, int raises, int spares, List<Long> due) {
        static final Codec<ChargeRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("cap").forGetter(ChargeRec::cap),
                Codec.INT.fieldOf("raises").forGetter(ChargeRec::raises),
                Codec.INT.fieldOf("spares").forGetter(ChargeRec::spares),
                Codec.LONG.listOf().fieldOf("due").forGetter(ChargeRec::due)
        ).apply(i, ChargeRec::new));
    }

    public record SeedRec(String species, boolean bred, int round, int count) {
        static final Codec<SeedRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("species").forGetter(SeedRec::species),
                Codec.BOOL.fieldOf("bred").forGetter(SeedRec::bred),
                Codec.INT.fieldOf("round").forGetter(SeedRec::round),
                Codec.INT.fieldOf("count").forGetter(SeedRec::count)
        ).apply(i, SeedRec::new));
    }

    public record Economy(double mana, int trowelUses, double weedAcc, double pestAcc, List<ChargeRec> charges,
                          List<SeedRec> hand, List<String> grown) {
        static final Codec<Economy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.fieldOf("mana").forGetter(Economy::mana),
                Codec.INT.fieldOf("trowel_uses").forGetter(Economy::trowelUses),
                Codec.DOUBLE.fieldOf("weed_acc").forGetter(Economy::weedAcc),
                Codec.DOUBLE.fieldOf("pest_acc").forGetter(Economy::pestAcc),
                ChargeRec.CODEC.listOf().fieldOf("charges").forGetter(Economy::charges),
                SeedRec.CODEC.listOf().fieldOf("hand").forGetter(Economy::hand),
                Codec.STRING.listOf().fieldOf("grown").forGetter(Economy::grown)
        ).apply(i, Economy::new));
    }

    public record PlantRec(String species, long prog, long water, long dryTicks, boolean dry, boolean enchanted,
                           boolean magical, boolean bred, int round, boolean defended) {
        static final Codec<PlantRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("species").forGetter(PlantRec::species),
                Codec.LONG.fieldOf("prog").forGetter(PlantRec::prog),
                Codec.LONG.fieldOf("water").forGetter(PlantRec::water),
                Codec.LONG.fieldOf("dry_ticks").forGetter(PlantRec::dryTicks),
                Codec.BOOL.fieldOf("dry").forGetter(PlantRec::dry),
                Codec.BOOL.fieldOf("enchanted").forGetter(PlantRec::enchanted),
                Codec.BOOL.fieldOf("magical").forGetter(PlantRec::magical),
                Codec.BOOL.fieldOf("bred").forGetter(PlantRec::bred),
                Codec.INT.fieldOf("round").forGetter(PlantRec::round),
                Codec.BOOL.fieldOf("defended").forGetter(PlantRec::defended)
        ).apply(i, PlantRec::new));
    }

    /** One tile. {@code kind}: 0 nothing, 1 rock, 2 grass, 3 obstacle, 4 weed; {@code n} its size, tallness, variant or health. */
    public record CellRec(boolean edge, boolean tilled, boolean ring, int kind, int n, String type, long weedNext,
                          Optional<PlantRec> plant) {
        static final Codec<CellRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("edge").forGetter(CellRec::edge),
                Codec.BOOL.fieldOf("tilled").forGetter(CellRec::tilled),
                Codec.BOOL.fieldOf("ring").forGetter(CellRec::ring),
                Codec.INT.fieldOf("kind").forGetter(CellRec::kind),
                Codec.INT.fieldOf("n").forGetter(CellRec::n),
                Codec.STRING.optionalFieldOf("type", "").forGetter(CellRec::type),
                Codec.LONG.optionalFieldOf("weed_next", 0L).forGetter(CellRec::weedNext),
                PlantRec.CODEC.optionalFieldOf("plant").forGetter(CellRec::plant)
        ).apply(i, CellRec::new));
    }

    public record PollRec(int ax, int az, int bx, int bz, String child, long left, int round) {
        static final Codec<PollRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("ax").forGetter(PollRec::ax),
                Codec.INT.fieldOf("az").forGetter(PollRec::az),
                Codec.INT.fieldOf("bx").forGetter(PollRec::bx),
                Codec.INT.fieldOf("bz").forGetter(PollRec::bz),
                Codec.STRING.fieldOf("child").forGetter(PollRec::child),
                Codec.LONG.fieldOf("left").forGetter(PollRec::left),
                Codec.INT.fieldOf("round").forGetter(PollRec::round)
        ).apply(i, PollRec::new));
    }

    /** A pest; {@code ex} and {@code ez} the tile it eats, -1 for none. */
    public record PestRec(long most, long least, String type, double x, double z, int health, boolean under, int ex, int ez,
                          double meal) {
        static final Codec<PestRec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("id_most").forGetter(PestRec::most),
                Codec.LONG.fieldOf("id_least").forGetter(PestRec::least),
                Codec.STRING.fieldOf("type").forGetter(PestRec::type),
                Codec.DOUBLE.fieldOf("x").forGetter(PestRec::x),
                Codec.DOUBLE.fieldOf("z").forGetter(PestRec::z),
                Codec.INT.fieldOf("health").forGetter(PestRec::health),
                Codec.BOOL.fieldOf("under").forGetter(PestRec::under),
                Codec.INT.fieldOf("ex").forGetter(PestRec::ex),
                Codec.INT.fieldOf("ez").forGetter(PestRec::ez),
                Codec.DOUBLE.fieldOf("meal").forGetter(PestRec::meal)
        ).apply(i, PestRec::new));

        static PestRec of(final PestState p) {
            return new PestRec(p.id().getMostSignificantBits(), p.id().getLeastSignificantBits(), p.type(), p.x(), p.z(),
                    p.health(), p.under(), p.eating() == null ? -1 : p.eating().x(), p.eating() == null ? -1 : p.eating().z(), p.meal());
        }

        PestState state() {
            return new PestState(new UUID(most, least), type, x, z, health, under, ex < 0 ? null : new Tile(ex, ez), meal);
        }
    }

    public static final Codec<GardenState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Meta.CODEC.fieldOf("meta").forGetter(GardenState::meta),
            Economy.CODEC.fieldOf("economy").forGetter(GardenState::economy),
            CellRec.CODEC.listOf().fieldOf("cells").forGetter(GardenState::cells),
            PollRec.CODEC.listOf().fieldOf("polls").forGetter(GardenState::polls),
            PestRec.CODEC.listOf().fieldOf("pests").forGetter(GardenState::pests)
    ).apply(i, GardenState::new));
}
