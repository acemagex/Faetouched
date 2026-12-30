package dev.acemagex.nock.arrow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Effect;
import dev.acemagex.nock.rules.Flight;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What an item does as a part of an arrow, told by three data maps ({@code data/nock/data_maps/item/}). An item in a part's tag that no map
 * names does as the game's own arrow does, but that its wood breaks now and then.
 */
public final class Fittings {

    /** A colour as # and six digits. It has a class of its own, so that a part's codec can be made before this class is ready. */
    private static final class Colour {
        static final Codec<Integer> CODEC = Codec.STRING.comapFlatMap(s -> s.matches("#[0-9A-Fa-f]{6}")
                ? DataResult.success(Integer.parseInt(s.substring(1), 16)) : DataResult.error(() -> "a colour is # and six digits, not " + s),
                c -> String.format(Locale.ROOT, "#%06X", c));
    }

    /** @param damage what it hits with, before its speed counts
     *  @param colour what its picture at the table is tinted with, as 0xRRGGBB */
    public record Head(double damage, int colour) {
        static final Head PLAIN = new Head(Effect.PLAIN_DAMAGE, 0xFFFFFF);
        static final Codec<Head> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 100).optionalFieldOf("damage", PLAIN.damage).forGetter(Head::damage),
                Colour.CODEC.optionalFieldOf("colour", PLAIN.colour).forGetter(Head::colour)).apply(i, Head::new));

        public List<Effect> does() {
            return Effect.head(damage);
        }
    }

    /** @param speed a share of the game's own
     *  @param lasts how often the arrow is whole after a shot into a wall */
    public record Wood(double speed, double lasts, int colour) {
        static final Wood PLAIN = new Wood(1, 0.9, 0xFFFFFF);
        static final Codec<Wood> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0.1, 3).optionalFieldOf("speed", PLAIN.speed).forGetter(Wood::speed),
                Codec.doubleRange(0, 1).optionalFieldOf("lasts", PLAIN.lasts).forGetter(Wood::lasts),
                Colour.CODEC.optionalFieldOf("colour", PLAIN.colour).forGetter(Wood::colour)).apply(i, Wood::new));

        public List<Effect> does() {
            return Effect.wood(speed, lasts);
        }
    }

    /** @param spread how far the arrow strays, a share of the game's own */
    public record Feathers(double spread, int colour) {
        static final Feathers PLAIN = new Feathers(1, 0xFFFFFF);
        static final Codec<Feathers> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 20).optionalFieldOf("spread", PLAIN.spread).forGetter(Feathers::spread),
                Colour.CODEC.optionalFieldOf("colour", PLAIN.colour).forGetter(Feathers::colour)).apply(i, Feathers::new));

        public List<Effect> does() {
            return Effect.feathers(spread);
        }
    }

    public static final DataMapType<Item, Head> HEADS = DataMapType.builder(Nock.id("arrowheads"), Registries.ITEM, Head.CODEC).synced(Head.CODEC, false).build();
    public static final DataMapType<Item, Wood> WOODS = DataMapType.builder(Nock.id("arrow_woods"), Registries.ITEM, Wood.CODEC).synced(Wood.CODEC, false).build();
    public static final DataMapType<Item, Feathers> FEATHERS = DataMapType.builder(Nock.id("fletchings"), Registries.ITEM, Feathers.CODEC).synced(Feathers.CODEC, false).build();

    /** What may be each part. */
    public static final TagKey<Item> ARE_HEADS = TagKey.create(Registries.ITEM, Nock.id("arrowheads"));
    public static final TagKey<Item> ARE_WOODS = TagKey.create(Registries.ITEM, Nock.id("arrow_woods"));
    public static final TagKey<Item> ARE_FEATHERS = TagKey.create(Registries.ITEM, Nock.id("fletchings"));

    private Fittings() {
    }

    static void register(final RegisterDataMapTypesEvent e) {
        e.register(HEADS);
        e.register(WOODS);
        e.register(FEATHERS);
    }

    public static Head head(final ResourceLocation item) {
        return of(HEADS, item).orElse(Head.PLAIN);
    }

    public static Wood wood(final ResourceLocation item) {
        return of(WOODS, item).orElse(Wood.PLAIN);
    }

    public static Feathers feathers(final ResourceLocation item) {
        return of(FEATHERS, item).orElse(Feathers.PLAIN);
    }

    private static <T> Optional<T> of(final DataMapType<Item, T> map, final ResourceLocation item) {
        return BuiltInRegistries.ITEM.getHolder(item).map(h -> h.getData(map));
    }

    /** What this arrow does; one that no fletcher made (from a command, say) flies as the game's own. */
    public static Flight flight(final ItemStack arrow) {
        final Made made = arrow.get(Arrows.MADE.get());
        if (made == null) return new Flight(Head.PLAIN.damage, Wood.PLAIN.speed, Feathers.PLAIN.spread, 1);
        final Wood wood = wood(made.wood());
        return new Flight(head(made.head()).damage(), wood.speed(), feathers(made.feathers()).spread(), wood.lasts()).made(made.crooked());
    }
}
