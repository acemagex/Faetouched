package dev.acemagex.nock.test;

import dev.acemagex.nock.Nock;
import dev.acemagex.nock.arrow.Arrows;
import dev.acemagex.nock.arrow.Fittings;
import dev.acemagex.nock.arrow.Made;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Flight;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Shot;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The rows of what a player starts from and reads: the crafting recipes, and the words on a bow and an arrow. Test only. */
final class MakingRows {

    private MakingRows() {
    }

    static void addTo(final Map<String, Consumer<Scene>> rows) {
        rows.put("recipes", MakingRows::recipes);
        rows.put("bow-words", MakingRows::words);
        rows.put("arrow-words", MakingRows::arrowWords);
    }

    private static void recipes(final Scene s) {
        crafts(s, "bow_stave", 1, Items.OAK_LOG, Items.BIRCH_LOG);
        crafts(s, "drawknife", 3, Items.STICK, Items.IRON_INGOT, Items.STICK);
        crafts(s, "tillering_stick", 2, Items.OAK_PLANKS, Items.STICK, Items.OAK_PLANKS, Items.AIR, Items.BIRCH_PLANKS, Items.AIR);
        crafts(s, "bowstring", 3, Items.STRING, Items.STRING, Items.STRING);
        s.ok("");
    }

    /** What the crafting grid gives for these, laid row by row: the recipe and the item have one name. */
    private static void crafts(final Scene s, final String name, final int width, final Item... laid) {
        final CraftingInput grid = CraftingInput.of(width, laid.length / width, Arrays.stream(laid).map(ItemStack::new).toList());
        final var found = s.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, s.level);
        s.check(found.isPresent() && found.get().id().equals(Nock.id(name)), Arrays.toString(laid) + " make a " + name + ", not " + found);
        final ItemStack made = found.get().value().assemble(grid, s.level.registryAccess());
        s.check(made.getCount() == 1 && made.getItemHolder().is(Nock.id(name)), "one " + name + ": " + made);
    }

    private static void words(final Scene s) {
        final FakePlayer p = s.bowyer("nock-words");
        final List<Double> even = List.of(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0);
        final List<Double> stiff = List.of(1.0, 1.0, 1.9, 1.0, 1.0, 1.0, 1.0, 1.0);
        reads(s, p, new ItemStack(NockItems.ROUGH_BOW.get()), "nock.bow.untouched");
        // it does not hold a full draw: how true it is stays for the eye to find
        reads(s, p, NockItems.roughBow(new Bow(new Limbs(stiff), 0, 3)), "nock.bow.strokes 3");
        reads(s, p, NockItems.roughBow(new Bow(new Limbs(even), 0, 9)), "nock.bow.strokes 9", "nock.bow.grade_true");
        reads(s, p, NockItems.longbow(new Shot(1.15, 0.896)), "nock.longbow.weight 115%", "nock.longbow.trueness 89%", "nock.bow.grade_nearly");
        reads(s, p, LongbowItem.withoutString(NockItems.longbow(new Shot(1.15, 0.896))), "nock.longbow.weight 115%", "nock.longbow.trueness 89%", "nock.bow.grade_nearly", "nock.longbow.unstrung");
        s.ok("");
    }

    /** An arrow tells what each of its parts does, by the figures of the data maps, and says nothing of one that does as the game's own. */
    private static void arrowWords(final Scene s) {
        final Item[][] arrows = {{Items.IRON_INGOT, Items.BIRCH_PLANKS, Items.PAPER}, {Items.FLINT, Items.OAK_PLANKS, Items.FEATHER}, {Items.DIRT, Items.DIRT, Items.DIRT}};
        final Set<String> all = new HashSet<>();
        for (final Item[] parts : arrows) {
            final List<ResourceLocation> ids = Arrays.stream(parts).map(BuiltInRegistries.ITEM::getKey).toList();
            final ItemStack arrow = new ItemStack(Arrows.ARROW.get());
            arrow.set(Arrows.MADE.get(), new Made(ids.get(0), ids.get(1), ids.get(2), Flight.TRUE));
            final List<String> does = Stream.of(Fittings.head(ids.get(0)).does(), Fittings.wood(ids.get(1)).does(), Fittings.feathers(ids.get(2)).does()).flatMap(List::stream)
                    .filter(e -> !e.plain()).map(e -> e.key() + " " + e.percent() + "%").toList();
            final List<String> read = arrow.getTooltipLines(Item.TooltipContext.of(s.level), s.bowyer("nock-words"), TooltipFlag.NORMAL).stream().flatMap(c -> c.getSiblings().stream())
                    .filter(c -> c.getContents() instanceof TranslatableContents t && t.getKey().startsWith("nock.part.")).map(MakingRows::said).toList();
            s.check(read.equals(does), "an arrow of " + ids + " reads " + does + ", not " + read);
            all.addAll(read);
        }
        s.check(all.size() > 3, "the shipped parts differ in what they do: " + all);
        s.ok(all.size() + " things said");
    }

    private static String said(final Component line) {
        final TranslatableContents t = (TranslatableContents) line.getContents();
        return t.getKey() + (t.getArgs().length == 0 ? "" : " " + t.getArgs()[0]);
    }

    /** Nock's own lines on an item, each with what is put into it. */
    private static void reads(final Scene s, final FakePlayer p, final ItemStack stack, final String... lines) {
        final List<String> read = stack.getTooltipLines(Item.TooltipContext.of(s.level), p, TooltipFlag.NORMAL).stream()
                .filter(c -> c.getContents() instanceof TranslatableContents t && t.getKey().startsWith("nock."))
                .map(MakingRows::said).toList();
        s.check(read.equals(List.of(lines)), stack + " reads " + Arrays.toString(lines) + ", not " + read);
    }
}
