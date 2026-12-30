package dev.acemagex.haftandhelm.make;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import dev.acemagex.haftandhelm.TestEnv;
import dev.acemagex.haftandhelm.data.Build;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Stacks put together and taken apart, with the game's own items and no world: an iron pickaxe of an iron ingot, a bone, a clay ball and, if you like, paper. */
class MakingTest {

    private static DataComponentType<Wear> wear;
    private static DataComponentType<MadeOf> madeOf;
    private static DataComponentType<DataComponentPatch> bore;
    private static DataComponentType<DataComponentPatch> given;
    private static DataComponentType<List<ResourceLocation>> off;
    private static HolderLookup.Provider registries;

    /** The game's own items, and our five components: a plain test starts with neither. */
    @BeforeAll
    @SuppressWarnings("deprecation")   // unfreeze: NeoForge keeps it for its own registering, which no mod does here
    static void theGamesItems() {
        // The game's own classes ask NeoForge for the mods found at launch; here there are none.
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final MappedRegistry<DataComponentType<?>> components = (MappedRegistry<DataComponentType<?>>) BuiltInRegistries.DATA_COMPONENT_TYPE;
        components.unfreeze();
        wear = Registry.register(components, "haftandhelm:wear", DataComponentType.<Wear>builder().persistent(Wear.CODEC).build());
        madeOf = Registry.register(components, "haftandhelm:made_of", DataComponentType.<MadeOf>builder().persistent(MadeOf.CODEC).build());
        bore = Registry.register(components, "haftandhelm:bore", DataComponentType.<DataComponentPatch>builder().persistent(DataComponentPatch.CODEC).build());
        given = Registry.register(components, "haftandhelm:given", DataComponentType.<DataComponentPatch>builder().persistent(DataComponentPatch.CODEC).build());
        off = Registry.register(components, "haftandhelm:off", DataComponentType.<List<ResourceLocation>>builder().persistent(ResourceLocation.CODEC.listOf()).build());
        components.freeze();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @AfterEach
    void noTags() {
        BuiltInRegistries.ITEM.resetTags();
    }

    private static final String HEAD = "{'format':1,'items':'minecraft:iron_ingot','place':'head','shape':'pick','parts':{'edge':'my:edge'},'out_with':'minecraft:brick'}";
    private static final String HAFT = "{'format':1,'items':'minecraft:bone','place':'haft','shape':'short','parts':{'haft':'my:haft'},'out_with':'minecraft:stick'}";
    private static final String WEDGE = "{'format':1,'items':'minecraft:clay_ball','place':'joint','shape':'wedge','out_with':'minecraft:brick'}";
    private static final String WRAP = "{'format':1,'items':'minecraft:paper','place':'wrap','shape':'cloth','parts':{'haft':'my:haft'},'out_with':'minecraft:feather'}";
    private static final String MADE = "{'format':1,'of':{'head':'pick','haft':'short','joint':'wedge'},'may_have':{'wrap':'cloth'},'makes':'minecraft:iron_pickaxe'}";

    private final Wearing wearing = new Wearing(new Catalogs(v -> Catalog.EMPTY), () -> wear, () -> madeOf, () -> null);
    private final Making making = new Making(wearing, () -> bore, () -> given, () -> off);

    /** The edge, the haft and the pick of {@link TestEnv}, an iron pickaxe that is a tool of a finish alone, these pieces, and this build. */
    private static Catalog catalog(final String build, final String... more) {
        final Map<String, String> files = new TreeMap<>(Map.of("part/edge", TestEnv.EDGE, "part/haft", TestEnv.HAFT,
                "tool/iron", "{'format':1,'items':'minecraft:iron_pickaxe','parts':{'finish':'my:edge'}}",
                "piece/head", HEAD, "piece/haft", HAFT, "piece/wedge", WEDGE, "piece/wrap", WRAP, "build/made", build));
        for (int i = 0; i < more.length; i += 2) files.put(more[i], more[i + 1]);
        final List<String> log = new ArrayList<>();
        final Catalog out = TestEnv.read(files, TestEnv.env(registries, BuiltInRegistries.ITEM::containsKey), log::add);
        assertEquals(List.of(), log);
        return out;
    }

    /** Laid on a bench one after the other. */
    private List<ItemStack> laid(final Catalog c, final List<ItemStack> pieces) {
        List<ItemStack> lying = making.settled(c, List.of(pieces.getFirst().copy()));
        for (final ItemStack piece : pieces.subList(1, pieces.size())) lying = assertInstanceOf(Making.Join.Fits.class, making.join(c, lying, piece)).pieces();
        return lying;
    }

    private ItemStack made(final Catalog c, final Item... pieces) {
        final List<ItemStack> lying = laid(c, Stream.of(pieces).map(ItemStack::new).toList());
        assertEquals(1, lying.size(), () -> "one tool: " + lying);
        assertTrue(lying.getFirst().has(madeOf));
        return lying.getFirst();
    }

    /** As a save keeps it. */
    private static ItemStack saved(final ItemStack stack) {
        final ItemStack read = ItemStack.parse(registries, stack.save(registries)).orElseThrow();
        assertTrue(ItemStack.matches(stack, read), () -> stack.getComponentsPatch() + " was read as " + read.getComponentsPatch());
        return read;
    }

    // ---- a build's components ----

    private static final String GILT = MADE.replace("'makes'", "'components':{'minecraft:rarity':'epic','minecraft:custom_name':'\\'Old Gilt\\''},'makes'").replace("\\'", "\\\"");

    @Test
    void whatABuildBakesOnGoesAsTheToolComesApart() {
        final Catalog c = catalog(GILT);
        final ItemStack tool = made(c, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        assertEquals(Rarity.EPIC, tool.get(DataComponents.RARITY));
        assertEquals("Old Gilt", tool.getHoverName().getString());
        final List<ItemStack> apart = making.apart(c, tool);
        assertEquals(List.of(Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL), apart.stream().map(ItemStack::getItem).toList());
        for (final ItemStack piece : apart) assertTrue(piece.getComponentsPatch().isEmpty(), () -> "as it went in: " + piece.getComponentsPatch());
    }

    /** A grindstone, or an anvil that wipes a name: baked on again each time, enchantments would be a well of experience. */
    @Test
    void whatWasTakenOffTheToolStaysOff() {
        final Catalog c = catalog(GILT);
        ItemStack tool = made(c, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        tool.set(DataComponents.RARITY, tool.getPrototype().get(DataComponents.RARITY));
        tool.remove(DataComponents.CUSTOM_NAME);
        for (int i = 0; i < 3; i++) {
            final List<ItemStack> apart = making.apart(c, tool).stream().map(MakingTest::saved).toList();
            assertTrue(making.bears(apart.getFirst()));
            final List<ItemStack> again = laid(c, List.of(apart.get(2), apart.get(0), apart.get(1)));
            tool = again.getFirst();
            assertEquals(Rarity.COMMON, tool.get(DataComponents.RARITY));
            assertEquals("Iron Pickaxe", tool.getHoverName().getString());
            assertFalse(tool.has(bore));
        }
    }

    @Test
    void whatWasPutInItsSteadStays() {
        final Catalog c = catalog(GILT);
        final ItemStack tool = made(c, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        tool.set(DataComponents.RARITY, Rarity.RARE);
        tool.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        final ItemStack again = laid(c, making.apart(c, tool)).getFirst();
        assertEquals(Rarity.RARE, again.get(DataComponents.RARITY));
        assertEquals("Mine", again.getHoverName().getString());
    }

    /** What a file says of a tool that was put together by another is no doing of the player's: it holds from the next assembly on. */
    @Test
    void aBuildFileThatChangesIsNotThePlayersDoing() {
        final Catalog plain = catalog(MADE);
        final Catalog gilt = catalog(GILT);
        final Catalog rare = catalog(GILT.replace("epic", "rare"));
        final ItemStack old = saved(made(plain, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL));
        final ItemStack now = saved(laid(gilt, making.apart(gilt, old)).getFirst());
        assertEquals(Rarity.EPIC, now.get(DataComponents.RARITY), "added since");
        assertEquals("Old Gilt", now.getHoverName().getString());
        final ItemStack other = saved(laid(rare, making.apart(rare, now)).getFirst());
        assertEquals(Rarity.RARE, other.get(DataComponents.RARITY), "changed since");
        final List<ItemStack> apart = making.apart(plain, other);
        for (final ItemStack piece : apart) assertTrue(piece.getComponentsPatch().isEmpty(), () -> "left out since: " + piece.getComponentsPatch());
    }

    /** Not even by way of a build that gives nothing of the kind, and then for as long as the player puts nothing there. */
    @Test
    void whatWasTakenOffStaysOffByWayOfAnotherBuild() {
        final Catalog plain = catalog(MADE);
        final Catalog gilt = catalog(GILT);
        ItemStack tool = made(gilt, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        tool.set(DataComponents.RARITY, tool.getPrototype().get(DataComponents.RARITY));
        for (final Catalog c : List.of(plain, plain, gilt)) tool = saved(laid(c, making.apart(c, tool)).getFirst());
        assertEquals(Rarity.COMMON, tool.get(DataComponents.RARITY));
        assertEquals("Old Gilt", tool.getHoverName().getString(), "the rest of what it gives is there");
        tool.set(DataComponents.RARITY, Rarity.RARE);
        for (final Catalog c : List.of(plain, gilt)) tool = saved(laid(c, making.apart(c, tool)).getFirst());
        assertEquals(Rarity.RARE, tool.get(DataComponents.RARITY));
    }

    /** What a player put on a tool of a build that gave nothing is theirs, though the file gives the very same by now. */
    @Test
    void whatThePlayerPutThereIsNotTakenForTheBuilds() {
        final Catalog plain = catalog(MADE);
        final Catalog gilt = catalog(GILT);
        ItemStack tool = saved(made(plain, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL));
        tool.set(DataComponents.RARITY, Rarity.EPIC);
        final List<ItemStack> apart = making.apart(gilt, tool);
        tool = laid(plain, apart).getFirst();
        assertEquals(Rarity.EPIC, tool.get(DataComponents.RARITY));
    }

    /** As a loot table or a command may give one, which does not say what its build gave. */
    @Test
    void aToolThatDoesNotSayLacksWhatItsBuildGivesTillTheNextAssembly() {
        final Catalog c = catalog(GILT);
        final ItemStack tool = made(c, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        final ItemStack loot = new ItemStack(Items.IRON_PICKAXE);
        loot.set(madeOf, tool.get(madeOf));
        loot.set(DataComponents.RARITY, Rarity.EPIC);
        final List<ItemStack> apart = making.apart(c, loot);
        assertTrue(apart.getFirst().getComponentsPatch().isEmpty(), () -> "as its build has it: " + apart.getFirst().getComponentsPatch());
        assertEquals("Old Gilt", laid(c, apart).getFirst().getHoverName().getString());
    }

    // ---- a made tool is no piece ----

    /** Through a tag its item may be a piece all the same, which no file shows as it is read. */
    @Test
    void aMadeToolLaidDownIsNotPutTogetherAgain() {
        final TagKey<Item> heads = TagKey.create(Registries.ITEM, ResourceLocation.parse("my:heads"));
        BuiltInRegistries.ITEM.bindTags(Map.of(heads, List.of(Items.IRON_PICKAXE.builtInRegistryHolder(), Items.IRON_BLOCK.builtInRegistryHolder())));
        final Catalog c = catalog("{'format':1,'of':{'crown':'whole'},'may_have':{'wrap':'cloth'},'makes':'minecraft:iron_pickaxe'}",
                "piece/crown", "{'format':1,'items':'#my:heads','place':'crown','shape':'whole'}");
        final ItemStack tool = made(c, Items.IRON_BLOCK);
        assertEquals(1, making.settled(c, List.of(tool)).size());
        assertTrue(ItemStack.matches(tool, making.settled(c, List.of(tool)).getFirst()), "laid down again it is the same tool");
        assertInstanceOf(Making.Join.Nothing.class, making.join(c, List.of(), tool), "nor does it go into another");
        assertEquals(List.of(), making.builds(c, List.of(tool), Build.Fit.WHOLE));
        // as a tool it still takes what a tool takes
        assertInstanceOf(Making.Join.Fits.class, making.join(c, List.of(tool), new ItemStack(Items.PAPER)));
    }

    // ---- what a place still lacks ----

    /** One of each piece file first, so that a long tag hides no other kind; and none that is a piece of another place by its own file. */
    @Test
    void whatFitsAPlaceIsReadFromThePieceFiles() {
        final TagKey<Item> many = TagKey.create(Registries.ITEM, ResourceLocation.parse("my:many"));
        BuiltInRegistries.ITEM.bindTags(Map.of(many, List.of(Items.BONE.builtInRegistryHolder(), Items.OAK_LOG.builtInRegistryHolder(), Items.BIRCH_LOG.builtInRegistryHolder())));
        final Catalog c = catalog(MADE.replace("'joint':'wedge'", "'joint':['wedge','peg','glue']"),
                "piece/a_peg", "{'format':1,'items':'#my:many','place':'joint','shape':'peg'}",
                "piece/b_glue", "{'format':1,'items':['minecraft:slime_ball','minecraft:honeycomb'],'place':'joint','shape':'glue'}",
                "piece/c_nail", "{'format':1,'items':'minecraft:iron_nugget','place':'joint','shape':'nail'}");
        final Build build = c.builds().values().iterator().next();
        assertEquals(List.of(Items.OAK_LOG, Items.HONEYCOMB, Items.CLAY_BALL, Items.BIRCH_LOG, Items.SLIME_BALL),
                making.fitting(c, List.of(build), "joint").stream().map(ItemStack::getItem).toList());
        assertEquals(List.of(Items.PAPER), making.fitting(c, List.of(build), "wrap").stream().map(ItemStack::getItem).toList(), "a place it may have");
        assertEquals(List.of(), making.fitting(c, List.of(build), "crown"));
    }

    // ---- what is remembered, and how much is read ----

    /** What the pieces come to is worked out once, but anew when the game binds its tags: that comes after the files are read. */
    @Test
    void aPieceFileWithATagIsAskedAgainOnceTheTagsAreBound() {
        final TagKey<Item> heads = TagKey.create(Registries.ITEM, ResourceLocation.parse("my:heads"));
        final Catalog c = catalog(MADE, "piece/crown", "{'format':1,'items':'#my:heads','place':'head','shape':'pick','parts':{'edge':'my:edge'}}");
        final ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.set(madeOf, MadeOf.of(List.of(new MadeOf.In("head", new ItemStack(Items.IRON_BLOCK)))));
        assertEquals(Set.of("finish"), wearing.toolOf(tool, c).orElseThrow().parts().keySet());
        BuiltInRegistries.ITEM.bindTags(Map.of(heads, List.of(Items.IRON_BLOCK.builtInRegistryHolder())));
        MadeOf.tagsBound();
        assertEquals(Set.of("finish", "edge"), wearing.toolOf(tool, c).orElseThrow().parts().keySet());
        assertSame(wearing.toolOf(tool, c).orElseThrow(), wearing.toolOf(tool, c).orElseThrow(), "and once is enough till then");
    }

    /** What is sent holds no more, so a command or a loot table gives no more. */
    @Test
    void aToolIsMadeOfSixtyFourPiecesAtMost() {
        final Dynamic<?> one = new Dynamic<>(JsonOps.INSTANCE, TestEnv.json("{'place':'head','item':{'id':'minecraft:bone','count':1}}"));
        assertEquals(64, MadeOf.CODEC.parse(one.createList(Stream.generate(() -> one).limit(64))).getOrThrow().pieces().size());
        assertTrue(MadeOf.CODEC.parse(one.createList(Stream.generate(() -> one).limit(65))).isError());
    }

    // ---- nothing is lost, nothing doubled ----

    /** Each named piece is there once, and all the wear there is, whatever is laid, knocked out, taken up and laid again. */
    @Test
    void whateverIsDoneEachPieceIsThereOnce() {
        final Catalog c = catalog(GILT);
        final List<Item> with = List.of(Items.BRICK, Items.STICK, Items.FEATHER);
        for (int seed = 0; seed < 40; seed++) {
            final Random random = new Random(seed);
            final List<ItemStack> pack = new ArrayList<>();
            for (final Item item : List.of(Items.IRON_INGOT, Items.IRON_INGOT, Items.BONE, Items.BONE, Items.CLAY_BALL, Items.CLAY_BALL, Items.PAPER, Items.PAPER)) {
                final ItemStack piece = new ItemStack(item);
                piece.set(DataComponents.CUSTOM_NAME, Component.literal("piece " + pack.size()));
                pack.add(piece);
            }
            final List<String> names = names(c, pack);
            double worn = 0;
            List<ItemStack> lying = List.of();
            int tools = 0;
            for (int step = 0; step < 200; step++) {
                switch (random.nextInt(4)) {
                    case 0, 1 -> {
                        final ItemStack held = pack.get(random.nextInt(pack.size()));
                        if (lying.isEmpty()) lying = making.settled(c, List.of(held));
                        else if (making.join(c, lying, held) instanceof Making.Join.Fits fits) lying = fits.pieces();
                        else continue;
                        pack.remove(held);
                    }
                    case 2 -> {
                        final Making.Knocked knocked = making.knocked(c, lying, new ItemStack(with.get(random.nextInt(with.size()))));
                        if (knocked.out().isEmpty()) continue;
                        pack.addAll(knocked.out());
                        lying = knocked.left();
                    }
                    default -> {
                        if (lying.isEmpty()) continue;
                        final ItemStack up = lying.getLast();
                        if (up.has(madeOf)) {
                            tools++;
                            final String part = List.of("edge", "haft", "finish").get(random.nextInt(3));
                            final Wear now = up.getOrDefault(wear, Wear.NONE);
                            up.set(wear, now.with(part, now.part(part).wornTo(now.part(part).wear() + 1)));
                            worn++;
                        }
                        pack.add(up);
                        lying = making.settled(c, lying.subList(0, lying.size() - 1));
                    }
                }
                lying = lying.stream().map(MakingTest::saved).toList();
                pack.replaceAll(MakingTest::saved);
                final List<ItemStack> all = Stream.concat(pack.stream(), lying.stream()).toList();
                assertEquals(names, names(c, all), "seed " + seed + ", step " + step);
                assertEquals(worn, all.stream().mapToDouble(s -> worn(s)).sum(), 1e-9, "wear, seed " + seed + ", step " + step);
            }
            assertTrue(tools > 0, "seed " + seed + " took up no tool");
        }
    }

    private List<String> names(final Catalog c, final List<ItemStack> stacks) {
        return stacks.stream().flatMap(s -> making.apart(c, s).stream()).map(s -> s.get(DataComponents.CUSTOM_NAME).getString()).sorted().toList();
    }

    /** All the wear a stack has, with that of the pieces in it and of what it bears from its last tool. */
    private static double worn(final ItemStack stack) {
        return parts(stack.get(wear)) + stack.getOrDefault(madeOf, MadeOf.NONE).pieces().stream().mapToDouble(in -> worn(in.stack())).sum()
                + (stack.has(bore) && stack.get(bore).get(wear) != null ? stack.get(bore).get(wear).map(MakingTest::parts).orElse(0.0) : 0);
    }

    private static double parts(final Wear of) {
        return of == null ? 0 : of.parts().values().stream().mapToDouble(PartWear::wear).sum();
    }
}
