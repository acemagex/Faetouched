package dev.acemagex.qualia.recipe;

import com.mojang.serialization.MapCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.qualia.Qualia;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

/**
 * {@code qualia:quale} (0.8.0): an item ingredient that takes the items it names and requires a grade of each.
 *
 * <pre>{"type": "qualia:quale", "items": "minecraft:iron_ingot", "require": [{"quale": "mypack:purity", "at_least": 90}]}</pre>
 *
 * Not simple, so no shortcut looks at the item alone. Its examples carry the {@code qualia:demand} marker, the
 * requirements as written, which the item tooltip draws as "Purity: 90 or more"; an empty tag gives NeoForge's own
 * empty-tag stand-in, so KubeJS drops such a recipe as it drops a vanilla one.
 */
public final class QualeIngredient implements ICustomIngredient {

    public static final MapCodec<QualeIngredient> CODEC = StrictMap.of(RecordCodecBuilder.mapCodec(i -> i.group(
            Members.codec(BuiltInRegistries.ITEM).fieldOf("items").forGetter(QualeIngredient::items),
            Demands.CODEC.fieldOf("require").forGetter(QualeIngredient::require)
    ).apply(i, QualeIngredient::new)), Set.of("type", "items", "require", "count"), "a qualia:quale ingredient");

    /** On the network: the items as written and the requirements, each as JSON text (no NBT, which has no booleans). */
    public static final StreamCodec<ByteBuf, QualeIngredient> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), i -> i.items().written(),
            Demands.STREAM_CODEC, QualeIngredient::require,
            (items, require) -> new QualeIngredient(Members.read(BuiltInRegistries.ITEM, items).getOrThrow(IllegalStateException::new), require));

    private final Members<Item> items;
    private final Demands require;
    private final DemandCheck check;

    public QualeIngredient(final Members<Item> items, final Demands require) {
        this.items = Objects.requireNonNull(items, "items");
        this.require = Objects.requireNonNull(require, "require");
        this.check = new DemandCheck(require);
    }

    public Members<Item> items() {
        return items;
    }

    public Demands require() {
        return require;
    }

    @Override
    public boolean test(final ItemStack stack) {
        if (stack == null || stack.isEmpty() || !items.contains(stack.getItemHolder())) return false;
        return check.passes(Qualia.core(), stack);
    }

    /** One example per item now, each carrying the marker; NeoForge's empty-tag stand-in when there is none. */
    @Override
    public Stream<ItemStack> getItems() {
        final List<Holder<Item>> now = items.now();
        if (now.isEmpty()) {
            final ItemStack empty = new ItemStack(Items.BARRIER);
            empty.set(DataComponents.CUSTOM_NAME, Component.literal("Empty Tag: " + items.firstTag().map(t -> t.location().toString()).orElse("?")));
            return Stream.of(empty);
        }
        return now.stream().map(h -> {
            final ItemStack s = new ItemStack(h);
            s.set(Qualia.demandType(), require);
            return s;
        });
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return QualiaRecipes.QUALE.get();
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof QualeIngredient q && q.items.equals(items) && q.require.equals(require);
    }

    @Override
    public int hashCode() {
        return Objects.hash(items, require);
    }
}
