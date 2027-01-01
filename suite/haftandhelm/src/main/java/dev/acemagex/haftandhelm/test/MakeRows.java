package dev.acemagex.haftandhelm.test;

import static dev.acemagex.haftandhelm.test.MendRows.BENCH;
import static dev.acemagex.haftandhelm.test.MendRows.benchData;
import static dev.acemagex.haftandhelm.test.MendRows.click;
import static dev.acemagex.haftandhelm.test.MendRows.digs;
import static dev.acemagex.haftandhelm.test.MendRows.joined;
import static dev.acemagex.haftandhelm.test.MendRows.laid;

import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.heddle.api.HeddleApi;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * The rows about putting a tool together from pieces and taking it apart. The pieces are the game's own items, by the files in
 * {@code haftandhelm_test/}: an iron or gold ingot is a head, a bone or blaze rod a haft (bamboo is one that fits no build), clay
 * a wedge that a brick knocks out, honeycomb glue that holds, any carpet or paper a wrap that a feather takes off, and a prismarine shard a tip
 * for a sugar cane or a breeze rod.
 */
final class MakeRows {

    private final List<String> sounds;

    /** @param sounds what was heard near the bench */
    MakeRows(final List<String> sounds) {
        this.sounds = sounds;
    }

    Map<String, Consumer<Rows.Row>> rows() {
        return Map.ofEntries(
                Map.entry("make-wrong", joined(MakeRows::wrong)),
                Map.entry("make-taken", joined(MakeRows::taken)),
                Map.entry("make", joined(MakeRows::make)),
                Map.entry("make-said", joined(MakeRows::said)),
                Map.entry("make-heard", joined(this::heard)),
                Map.entry("make-parts", joined(MakeRows::parts)),
                Map.entry("make-nested", joined(MakeRows::nested)),
                Map.entry("make-components", joined(MakeRows::components)),
                Map.entry("components-changed", joined(MakeRows::componentsChanged)),
                Map.entry("components-off", joined(MakeRows::componentsOff)),
                Map.entry("make-kept", joined(MakeRows::kept)),
                Map.entry("made-digs", joined(MakeRows::madeDigs)),
                Map.entry("made-hard", joined(MakeRows::madeHard)),
                Map.entry("made-hits", joined(MakeRows::madeHits)),
                Map.entry("trait-lasts", joined(MakeRows::traitLasts)),
                Map.entry("trait-digs", joined(MakeRows::traitDigs)),
                Map.entry("trait-hits", joined(MakeRows::traitHits)),
                Map.entry("made-flies", joined(MakeRows::madeFlies)),
                Map.entry("wrap", joined(MakeRows::wrap)),
                Map.entry("knock", joined(MakeRows::knock)),
                Map.entry("knock-no-room", joined(MakeRows::knockNoRoom)),
                Map.entry("piece-itself", joined(MakeRows::itself)),
                Map.entry("wear-travels", joined(MakeRows::wearTravels)),
                Map.entry("wear-waits", joined(MakeRows::wearWaits)),
                Map.entry("bears", joined(MakeRows::bears)),
                Map.entry("bears-elsewhere", joined(MakeRows::bearsElsewhere)),
                Map.entry("loose-taken", joined(MakeRows::looseTaken)),
                Map.entry("loose-kept", joined(MakeRows::looseKept)),
                Map.entry("loose-others", joined(MakeRows::looseOthers)),
                Map.entry("made-unread", joined(MakeRows::unread)),
                Map.entry("made-heddle", joined(MakeRows::heddle)));
    }

    // ---- together ----

    /** A haft of a shape that no build has with this head: it stays in the hand, and the head where it was. */
    private static void wrong(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT);
        who.told();
        use(r, who, new ItemStack(Items.BAMBOO, 3));
        r.want("told", List.of("Nothing is made with Bamboo like that"), who.told());
        r.want("bamboo left", 3, who.player.getMainHandItem().getCount());
        r.want("lying", List.of("iron_ingot"), lying(r));
        r.want("in their save", 1, laid(who).size());
    }

    private static void taken(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT);
        who.told();
        use(r, who, new ItemStack(Items.GOLD_INGOT));
        r.want("told", List.of("There is something at its head already"), who.told());
        r.want("gold left", 1, who.player.getMainHandItem().getCount());
        r.want("lying", List.of("iron_ingot"), lying(r));
    }

    /** Which tool it comes to is the pieces' doing, whatever order they come in; each costs one of what is held. */
    private static void make(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE);
        r.want("lying loose", List.of("iron_ingot", "bone"), lying(r));
        use(r, who, new ItemStack(Items.CLAY_BALL, 5));
        r.want("clay left", 4, who.player.getMainHandItem().getCount());
        r.want("lying", List.of("test_made"), lying(r));
        takes(r, who);
        r.want("in the hand", "test_made", id(r.stack));
        r.want("its count", 1, r.stack.getCount());
        r.want("the bench then", List.of(), lying(r));

        puts(r, who, Items.CLAY_BALL, Items.BLAZE_ROD, Items.IRON_INGOT);
        r.want("lying with a long haft", List.of("test_made_long"), lying(r));
        takes(r, who);
        r.want("what the long one is made of", List.of("Iron Ingot", "Blaze Rod", "Clay Ball"), List.of(r.tooltip().getFirst().split(", ")));
    }

    private static void said(final Rows.Row r, final StandIn who) {
        final String made = name("test_made");
        r.level.setBlockAndUpdate(BENCH, BuiltInRegistries.BLOCK.get(HaftAndHelm.id("test_bench")).defaultBlockState());
        who.told();
        use(r, who, new ItemStack(Items.IRON_INGOT));
        r.want("told of a head", List.of("This can still become: " + made + ", " + name("test_made_long")), who.told());
        use(r, who, new ItemStack(Items.BONE));
        r.want("told of a haft to it", List.of(made + " still lacks: joint (Honeycomb or Clay Ball)"), who.told());
        use(r, who, new ItemStack(Items.CLAY_BALL));
        r.want("told of a wedge to them", List.of("That makes " + made), who.told());
        puts(r, who, Items.BLAZE_ROD);
        r.want("told of a long haft", List.of(name("test_made_long") + " still lacks: head (Iron Ingot or Gold Ingot), joint (Clay Ball)"), who.told());
        puts(r, who, Items.PRISMARINE_SHARD);
        r.want("told of what two builds of one tool take", List.of(made + " still lacks: shaft (Sugar Cane or Breeze Rod)"), who.told());
    }

    private void heard(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE);
        sounds.clear();
        use(r, who, new ItemStack(Items.CLAY_BALL));
        r.want("heard as it goes in", true, sounds.contains("minecraft:block.bamboo_wood.hit"));
        sounds.clear();
        use(r, who, new ItemStack(Items.BRICK));
        r.want("heard as it comes out", true, sounds.contains("minecraft:block.bamboo_wood.hit"));
    }

    /** The tool file's parts, with what the pieces bring in their stead: a fine edge that is keen till 20, and the wedge's own. */
    private static void parts(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.GOLD_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("tooltip", List.of("Gold Ingot, Bone, Clay Ball", "Fine edge: keen", "Haft: sound", "Haft: sound", "Head: tight"), r.tooltip());
        r.wearTo("edge", 19.5);
        r.want("the edge at 19.5", "keen", r.state("edge"));
        r.give(r.player);
        r.mines(Blocks.STONE);
        r.want("the edge after a block", "worn", r.state("edge"));
        puts(r, who, Items.GOLD_INGOT, Items.BONE, Items.HONEYCOMB);
        takes(r, who);
        r.want("tooltip with glue", List.of("Gold Ingot, Bone, Honeycomb", "Fine edge: keen", "Haft: sound", "Haft: sound"), r.tooltip());
    }

    /** What the build bakes on is there, and goes again with the tool. */
    private static void components(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        r.want("made", Rarity.EPIC, stacks(r).getFirst().get(DataComponents.RARITY));
        use(r, who, new ItemStack(Items.BRICK));
        final ItemStack head = stacks(r).getFirst();
        r.want("the head", true, ItemStack.matches(new ItemStack(Items.IRON_INGOT), head));
    }

    /** What was put in the stead of a build's component since is not baked over, nor lost with the wedge that comes out. */
    private static void componentsChanged(final Rows.Row r, final StandIn who) {
        remade(r, who, Rarity.RARE);
    }

    /** What was taken off, as a grindstone takes a build's enchantment, is not there again with the next wedge. */
    private static void componentsOff(final Rows.Row r, final StandIn who) {
        remade(r, who, Rarity.COMMON);
    }

    private static void remade(final Rows.Row r, final StandIn who, final Rarity since) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("made", Rarity.EPIC, r.stack.get(DataComponents.RARITY));
        r.stack.set(DataComponents.RARITY, since);
        click(r, who);
        use(r, who, new ItemStack(Items.BRICK));
        use(r, who, new ItemStack(Items.CLAY_BALL));
        takes(r, who);
        r.want("made anew", since, r.stack.get(DataComponents.RARITY));
    }

    /** A bone that is made of something, as a command may give one: tools within tools would have no end. */
    private static void nested(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        final ItemStack bone = new ItemStack(Items.BONE);
        bone.copyFrom(r.stack, BuiltInRegistries.DATA_COMPONENT_TYPE.get(HaftAndHelm.id("made_of")));
        puts(r, who, Items.IRON_INGOT);
        use(r, who, bone);
        r.want("in the hand still", 1, who.player.getMainHandItem().getCount());
        r.want("lying", List.of("iron_ingot"), lying(r));
    }

    /** Saved and read, sent and read, the tool is the same, and so are the pieces in it. */
    private static void kept(final Rows.Row r, final StandIn who) {
        final ItemStack head = new ItemStack(Items.IRON_INGOT);
        head.set(DataComponents.CUSTOM_NAME, Component.literal("Grandmother's"));
        puts(r, who, Items.CLAY_BALL, Items.BONE);
        use(r, who, head);
        takes(r, who);
        r.wearTo("edge", 7);
        final ItemStack saved = ItemStack.parse(r.level.registryAccess(), r.stack.save(r.level.registryAccess())).orElse(ItemStack.EMPTY);
        r.want("saved and read", true, ItemStack.matches(r.stack, saved));
        r.want("sent and read", true, ItemStack.matches(r.stack, sent(r, r.stack)));
        r.want("what it is made of", "Grandmother's, Bone, Clay Ball", r.tooltip().getFirst());
        r.stack = saved;
        r.want("what it is made of once read", "Grandmother's, Bone, Clay Ball", r.tooltip().getFirst());
    }

    // ---- what the pieces do for it ----

    /** Eight is the test item's own speed on stone; the iron head's file says half as much again, the golden one's nothing. */
    private static void madeDigs(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("speed", 12F, digs(who, Blocks.STONE));
        r.want("speed on what it is no tool for", 1F, digs(who, Blocks.DIRT));
        r.wearTo("edge", 20);
        r.want("speed once dull", 6F, digs(who, Blocks.STONE));
        puts(r, who, Items.GOLD_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("speed of the golden one", 8F, digs(who, Blocks.STONE));
    }

    private static void madeHard(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("stone gives its drop", true, r.stack.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()));
        r.want("obsidian does", false, r.stack.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()));
        puts(r, who, Items.GOLD_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.want("obsidian does for the golden one", true, r.stack.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()));
    }

    /** Three more damage than the item's 4 over a hand's 1, as one number with it; and a reach that the item says nothing of. */
    private static void madeHits(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        who.tick(1);
        r.want("damage", 8.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        r.want("reach", 6.5, who.player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE));
        r.want("the item's own number", List.of(7.0), r.stack.getAttributeModifiers().modifiers().stream()
                .filter(m -> m.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID)).map(m -> m.modifier().amount()).toList());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        who.tick(1);
        r.want("reach with an empty hand", 4.5, who.player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE));
    }

    // ---- what a piece has about it does for the tool ----

    /** An iron head digs half as fast again and hits for 3 more by its piece file; no wrap does anything by its own, and a lime one has a trait. */
    private static Rows.Row wrapped(final Rows.Row r, final Item wrap) {
        return r.hold("test_made").madeOf(Map.of("head", Items.IRON_INGOT, "haft", Items.BONE, "joint", Items.CLAY_BALL, "wrap", wrap));
    }

    /** Twice the life is half the wear, whatever wears it. */
    private static void traitLasts(final Rows.Row r, final StandIn who) {
        wrapped(r, Items.BLUE_CARPET).mines(Blocks.STONE);
        r.want("edge of a plain one that broke a block", 1.0, r.wear().part("edge").wear());
        wrapped(r, Items.LIME_CARPET).mines(Blocks.STONE);
        r.want("edge that broke a block", 0.5, r.wear().part("edge").wear());
        r.hits();
        r.want("edge that hit as well", 1.5, r.wear().part("edge").wear());
        r.stack.hurtAndBreak(4, r.level, r.player, item -> { });
        r.want("edge that took damage as well", 2.0, r.wear().part("edge").wear());
    }

    private static void traitDigs(final Rows.Row r, final StandIn who) {
        wrapped(r, Items.BLUE_CARPET).give(who.player);
        r.want("speed of a plain one", 12F, digs(who, Blocks.STONE));
        wrapped(r, Items.LIME_CARPET).give(who.player);
        r.want("speed", 15F, digs(who, Blocks.STONE));
        r.want("speed on what it is no tool for", 1F, digs(who, Blocks.DIRT));
        r.wearTo("edge", 20);
        r.want("speed once dull", 7.5F, digs(who, Blocks.STONE));
    }

    /** Half as much again of the whole blow, a hand's 1, the item's 4 and the head's 3; and none of it stays on the hand. */
    private static void traitHits(final Rows.Row r, final StandIn who) {
        wrapped(r, Items.BLUE_CARPET).give(who.player);
        who.tick(1);
        r.want("damage of a plain one", 8.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        wrapped(r, Items.LIME_CARPET).give(who.player);
        who.tick(1);
        r.want("damage", 12.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        who.tick(1);
        r.want("damage of an empty hand", 1.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    /** The wedge lets go, and what is seen to fly is this tool's own head, not the one its part file names. */
    private static void madeFlies(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.GOLD_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.wearTo("joint", 2);
        r.level.setBlockAndUpdate(Rows.SPOT, Blocks.STONE.defaultBlockState());
        who.player.gameMode.destroyBlock(Rows.SPOT);
        r.want("the joint", "off", r.state("joint"));
        r.want("what flies", List.of("gold_ingot"), MendRows.heads(r).stream().map(h -> id(h.getItem())).toList());
        r.want("what it is made of still", "Gold Ingot, Bone, Clay Ball", r.tooltip().getFirst());
    }

    // ---- apart ----

    /** A piece it can do without goes on a finished tool, and off again; what is left is still that tool. */
    private static void wrap(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.wearTo("edge", 7);
        click(r, who);
        use(r, who, new ItemStack(Items.RED_CARPET));
        r.want("lying", List.of("test_made"), lying(r));
        r.want("made of", List.of("iron_ingot", "bone", "clay_ball", "red_carpet"), madeOf(r));
        use(r, who, new ItemStack(Items.FEATHER));
        r.want("lying then", List.of("test_made"), lying(r));
        r.want("made of then", List.of("iron_ingot", "bone", "clay_ball"), madeOf(r));
        r.want("in the pack", 1, who.player.getInventory().countItem(Items.RED_CARPET));
        takes(r, who);
        r.want("its edge", 7.0, r.wear().part("edge").wear());
    }

    /** Only what knocks a piece out does, and only a piece that comes out: glue holds. */
    private static void knock(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        who.told();
        use(r, who, new ItemStack(Items.DIRT));
        r.want("told of dirt", List.of("Take it with an empty hand"), who.told());
        r.want("lying", List.of("test_made"), lying(r));
        use(r, who, new ItemStack(Items.BRICK));
        r.want("told of a brick", List.of("Out came Clay Ball"), who.told());
        r.want("lying then", List.of("iron_ingot", "bone"), lying(r));
        r.want("in the pack", 1, who.player.getInventory().countItem(Items.CLAY_BALL));
        r.want("the brick", 1, who.player.getMainHandItem().getCount());

        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.HONEYCOMB);
        use(r, who, new ItemStack(Items.BRICK));
        r.want("lying glued", List.of("test_made"), lying(r));
    }

    private static void knockNoRoom(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        for (int slot = 0; slot < who.player.getInventory().items.size(); slot++) who.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        who.told();
        use(r, who, new ItemStack(Items.BRICK));
        r.want("told", List.of("There is no room in your pack for what would come out"), who.told());
        r.want("lying", List.of("test_made"), lying(r));
        r.want("dirt", 35 * 64, who.player.getInventory().countItem(Items.DIRT));
    }

    /** A piece is the very stack that went in: here one with a name of its own. */
    private static void itself(final Rows.Row r, final StandIn who) {
        final ItemStack wedge = new ItemStack(Items.CLAY_BALL);
        wedge.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky"));
        puts(r, who, Items.IRON_INGOT, Items.BONE);
        use(r, who, wedge.copy());
        use(r, who, new ItemStack(Items.BRICK));
        r.want("in the pack", true, who.player.getInventory().items.stream().anyMatch(s -> ItemStack.matches(s, wedge)));
    }

    /** Wear, metal ground away and marks go out with their piece and into the next tool with it, and no other piece has them. */
    private static void wearTravels(final Rows.Row r, final StandIn who) {
        final PartWear edge = new PartWear(7, 0.1, Map.of("seam", 1));
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.setPart("edge", edge).wearTo("haft", 3).wearTo("socket", 4);
        click(r, who);
        use(r, who, new ItemStack(Items.BRICK));
        takes(r, who);
        r.want("in the hand first", "bone", id(r.stack));
        r.want("its haft", 3.0, r.wear().part("haft").wear());
        final ItemStack haft = r.stack;
        takes(r, who);
        r.want("in the hand then", "iron_ingot", id(r.stack));
        r.want("its edge", edge, r.wear().part("edge"));
        final CompoundTag saved = (CompoundTag) r.stack.save(r.level.registryAccess());
        r.want("what waits on it", Set.of("socket"), saved.getCompound("components").getCompound("haftandhelm:bore").getCompound("haftandhelm:wear").getAllKeys());
        final ItemStack head = r.stack;

        puts(r, who, Items.GOLD_INGOT, Items.CLAY_BALL);
        use(r, who, haft);
        takes(r, who);
        r.want("the old haft in a new tool", 3.0, r.wear().part("haft").wear());
        r.want("that tool's edge", PartWear.NONE, r.wear().part("edge"));

        puts(r, who, Items.BONE, Items.CLAY_BALL);
        use(r, who, head);
        takes(r, who);
        r.want("the old head in a new tool", edge, r.wear().part("edge"));
        r.want("what no piece brings", 4.0, r.wear().part("socket").wear());
        r.want("that tool's haft", 0.0, r.wear().part("haft").wear());
    }

    /** A wrap of paper has a socket of its own: the tool's waits under it, and each has its own again once it is off. */
    private static void wearWaits(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.wearTo("socket", 4);
        click(r, who);
        use(r, who, new ItemStack(Items.PAPER));
        takes(r, who);
        r.want("the socket under the wrap", 0.0, r.wear().part("socket").wear());
        r.wearTo("socket", 2);
        click(r, who);
        use(r, who, new ItemStack(Items.FEATHER));
        takes(r, who);
        r.want("the socket without it", 4.0, r.wear().part("socket").wear());
        r.stack = who.player.getInventory().items.stream().filter(s -> s.is(Items.PAPER)).findFirst().orElse(ItemStack.EMPTY);
        r.want("the wrap's own", 2.0, r.wear().part("socket").wear());
    }

    /** A shard is the first of the pieces on a sugar cane, and the second on a breeze rod: the tool there has its last one's name too. */
    private static void bearsElsewhere(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.PRISMARINE_SHARD, Items.SUGAR_CANE);
        takes(r, who);
        r.stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        click(r, who);
        use(r, who, new ItemStack(Items.BRICK));
        r.want("lying", List.of("prismarine_shard"), lying(r));
        use(r, who, new ItemStack(Items.BREEZE_ROD));
        takes(r, who);
        r.want("the next tool", "Breeze Rod, Prismarine Shard", r.tooltip().getFirst());
        r.want("its name", "Old Faithful", r.stack.getHoverName().getString());
    }

    /** The tool's name and enchantments wait on its head, whose own name stays, and are the next tool's with that head. */
    private static void bears(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        r.stack.enchant(r.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 2);
        final Object enchantments = r.stack.get(DataComponents.ENCHANTMENTS);
        click(r, who);
        use(r, who, new ItemStack(Items.BRICK));
        r.want("the loose head's name", "Iron Ingot", stacks(r).getFirst().getHoverName().getString());
        takes(r, who);
        use(r, who, new ItemStack(Items.BLAZE_ROD));
        use(r, who, new ItemStack(Items.CLAY_BALL));
        takes(r, who);
        r.want("the next tool", "test_made_long", id(r.stack));
        r.want("its name", "Old Faithful", r.stack.getHoverName().getString());
        r.want("its enchantments", enchantments, r.stack.getOrDefault(DataComponents.ENCHANTMENTS, "none"));
    }

    // ---- loose pieces on a bench ----

    /** An empty hand takes the last one laid, and the rest are what they are without it. */
    private static void looseTaken(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE);
        who.told();
        takes(r, who);
        r.want("in the hand", "bone", id(r.stack));
        r.want("told", List.of("This can still become: " + name("test_made") + ", " + name("test_made_long")), who.told());
        r.want("lying", List.of("iron_ingot"), lying(r));
        takes(r, who);
        r.want("in the hand then", "iron_ingot", id(r.stack));
        r.want("in their save", 0, laid(who).size());
    }

    /** Through a logout, a chunk saved and an older one read, all of them lie there; and with the bench gone each comes back as there is room. */
    private static void looseKept(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT);
        final CompoundTag older = r.level.getBlockEntity(BENCH).saveWithoutMetadata(r.level.registryAccess());
        use(r, who, new ItemStack(Items.BONE));
        final BlockEntity read = BlockEntity.loadStatic(BENCH, r.level.getBlockState(BENCH), r.level.getBlockEntity(BENCH).saveWithFullMetadata(r.level.registryAccess()), r.level.registryAccess());
        r.level.setBlockEntity(read);
        r.want("lying once the chunk is read", List.of("iron_ingot", "bone"), lying(r));
        who.rejoin();
        r.level.getBlockEntity(BENCH).loadWithComponents(older, r.level.registryAccess());
        who.looks();
        r.want("lying once its owner looks", List.of("iron_ingot", "bone"), lying(r));

        for (int slot = 0; slot < who.player.getInventory().items.size(); slot++) who.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        who.player.getInventory().setItem(20, ItemStack.EMPTY);
        r.level.destroyBlock(BENCH, false);
        who.looks();
        r.want("in the one free slot", "bone", id(who.player.getInventory().getItem(20)));
        r.want("in their save still", 1, laid(who).size());
        who.player.getInventory().setItem(20, ItemStack.EMPTY);
        who.looks();
        r.want("in the slot that came free", "iron_ingot", id(who.player.getInventory().getItem(20)));
        r.want("in their save then", 0, laid(who).size());
        r.want("on the ground", 0, r.level.getEntitiesOfClass(ItemEntity.class, new AABB(BENCH).inflate(3)).size());
    }

    /** Another adds nothing to what is not theirs, and knocks nothing out of it. */
    private static void looseOthers(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE);
        final StandIn other = StandIn.join(r.level, "HaftOther", Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
        try {
            other.told();
            use(r, other, new ItemStack(Items.CLAY_BALL));
            r.want("told", List.of("That is HaftTester's"), other.told());
            r.want("the other's clay", 1, other.player.getMainHandItem().getCount());
            r.want("lying", List.of("iron_ingot", "bone"), lying(r));
            use(r, who, new ItemStack(Items.CLAY_BALL));
            use(r, other, new ItemStack(Items.BRICK));
            r.want("told of the tool", List.of("That is HaftTester's"), other.told());
            r.want("lying then", List.of("test_made"), lying(r));
            r.want("in the other's save", 0, laid(other).size());
        } finally {
            other.leave();
        }
    }

    // ---- others who look ----

    /** A piece whose mod is away stays in the tool as it was written, which is not taken apart then, and works as it did; so does one at a place of no name. */
    private static void unread(final Rows.Row r, final StandIn who) {
        unread(r, who, haft -> haft.getCompound("item").putString("id", "gone:haft"));
        unread(r, who, haft -> haft.putString("place", "No Name"));
    }

    private static void unread(final Rows.Row r, final StandIn who, final Consumer<CompoundTag> spoils) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        final CompoundTag tool = (CompoundTag) r.stack.save(r.level.registryAccess());
        final ListTag pieces = tool.getCompound("components").getList("haftandhelm:made_of", Tag.TAG_COMPOUND);
        spoils.accept(pieces.getCompound(1));

        r.stack = ItemStack.parse(r.level.registryAccess(), tool).orElse(ItemStack.EMPTY);
        r.give(who.player);
        r.want("speed", 12F, digs(who, Blocks.STONE));
        click(r, who);
        use(r, who, new ItemStack(Items.BRICK));
        r.want("lying after a brick", List.of("test_made"), lying(r));
        use(r, who, new ItemStack(Items.RED_CARPET));
        r.want("the carpet", 1, who.player.getMainHandItem().getCount());
        takes(r, who);
        for (final ItemStack stack : List.of(r.stack, sent(r, r.stack))) {
            final CompoundTag again = (CompoundTag) stack.save(r.level.registryAccess());
            r.want("the pieces as they are written", pieces, again.getCompound("components").getList("haftandhelm:made_of", Tag.TAG_COMPOUND));
        }
    }

    /** Any mod may look into it through Heddle: each piece by its place, as worn as it is. */
    private static void heddle(final Rows.Row r, final StandIn who) {
        puts(r, who, Items.IRON_INGOT, Items.BONE, Items.CLAY_BALL);
        takes(r, who);
        r.wearTo("haft", 3);
        final var parts = HeddleApi.parts().of(r.stack);
        r.want("its parts", List.of("head iron_ingot", "haft bone", "joint clay_ball"), parts.stream().map(p -> p.name() + " " + id(p.stack())).toList());
        r.stack = parts.get(1).stack();
        r.want("its haft", 3.0, r.wear().part("haft").wear());
        r.hold("test_pick");
        r.want("parts of a tool that was never put together", List.of(), HeddleApi.parts().of(r.stack));
    }

    // ---- hands ----

    /** Lays one of each on the bench, in a new place for them. */
    static void puts(final Rows.Row r, final StandIn who, final Item... pieces) {
        MendRows.forget(who);
        r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
        final Block bench = BuiltInRegistries.BLOCK.get(HaftAndHelm.id("test_bench"));
        r.level.setBlockAndUpdate(BENCH, bench.defaultBlockState());
        for (final Item piece : pieces) use(r, who, new ItemStack(piece));
    }

    private static void use(final Rows.Row r, final StandIn who, final ItemStack held) {
        who.player.setItemInHand(InteractionHand.MAIN_HAND, held);
        click(r, who);
    }

    /** Takes up with an empty hand, to be looked at as the row's stack. */
    static void takes(final Rows.Row r, final StandIn who) {
        use(r, who, ItemStack.EMPTY);
        r.stack = who.player.getMainHandItem();
    }

    /** What the bench shows. */
    private static List<ItemStack> stacks(final Rows.Row r) {
        final CompoundTag data = benchData(r);
        final List<Tag> all = new ArrayList<>();
        if (data.contains("tool")) all.add(data.get("tool"));
        all.addAll(data.getList("more", Tag.TAG_COMPOUND));
        return all.stream().flatMap(t -> ItemStack.parse(r.level.registryAccess(), t).stream()).toList();
    }

    private static List<String> lying(final Rows.Row r) {
        return stacks(r).stream().map(MakeRows::id).toList();
    }

    /** The items the tool on the bench is made of. */
    private static List<String> madeOf(final Rows.Row r) {
        return Stream.of(benchData(r).getCompound("tool").getCompound("components").getList("haftandhelm:made_of", Tag.TAG_COMPOUND)).flatMap(ListTag::stream)
                .map(t -> ((CompoundTag) t).getCompound("item").getString("id").replace("minecraft:", "")).toList();
    }

    private static ItemStack sent(final Rows.Row r, final ItemStack stack) {
        final RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), r.level.registryAccess(), ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, stack);
        final ItemStack read = ItemStack.STREAM_CODEC.decode(wire);
        wire.release();
        return read;
    }

    static String id(final ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static String name(final String item) {
        return new ItemStack(BuiltInRegistries.ITEM.get(HaftAndHelm.id(item))).getHoverName().getString();
    }
}
