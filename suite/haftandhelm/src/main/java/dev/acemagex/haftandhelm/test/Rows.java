package dev.acemagex.haftandhelm.test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.api.item.WearingItem;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * {@code /haftandhelm test <row>}: each row uses a test tool the way the game does, through a stand-in player or a machine,
 * and prints {@code [haftandhelm-test] <row> ok} or {@code FAIL} and what was wrong. The numbers wanted are written here by
 * hand from the files in {@code haftandhelm_test/}.
 */
final class Rows {

    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("5e1f0b1e-0000-4000-8000-000000000122"), "[haft-test]");
    static final BlockPos SPOT = new BlockPos(8, 100, 8);
    /** Where the machine of a row stands; what it works is two below. */
    private static final BlockPos MACHINE = new BlockPos(8, 112, 8);

    private final Wearing wearing;
    private final Map<String, Consumer<Row>> rows;
    /** A row still going: asked every tick until it says it is done. */
    private BooleanSupplier going = () -> true;

    Rows(final Wearing wearing, final Catalogs catalogs) {
        this.wearing = wearing;
        rows = new HashMap<>(Map.ofEntries(
                Map.entry("break", r -> {
                    r.hold("test_pick").mines(Blocks.STONE).worn(1, 0);
                    r.want("count", 1, r.stack.getCount());
                }),
                Map.entry("touch", r -> r.hold("test_pick").mines(Blocks.SHORT_GRASS).worn(0, 0)),
                Map.entry("when", r -> r.hold("test_pick").mines(Blocks.OBSIDIAN).worn(5, 0)),
                Map.entry("rules", r -> {
                    r.hold("test_axe").mines(Blocks.STONE).worn(1.5, 1.5);
                    r.hold("test_axe").mines(Blocks.OAK_LOG).worn(1, 2);
                }),
                Map.entry("hit", r -> r.hold("test_pick").hits().worn(2, 0)),
                Map.entry("tools", r -> r.hold("test_blade").hits().worn(5, 0)),
                Map.entry("wear", r -> r.hold("test_axe").hits().worn(2.5, 2)),
                Map.entry("use", Rows::use),
                Map.entry("axe-uses", Rows::axeUses),
                Map.entry("enchants", Rows::enchants),
                Map.entry("shields", Rows::shields),
                Map.entry("reads-unworn", Rows::readsUnworn),
                Map.entry("damage", Rows::damage),
                Map.entry("never-lost", Rows::neverLost),
                Map.entry("states", Rows::states),
                Map.entry("items", r -> {
                    r.hold("test_pick_too").mines(Blocks.STONE).worn(1, 0);
                    r.hold("test_plain").mines(Blocks.STONE).worn(0, 0);
                }),
                Map.entry("parts", r -> {
                    r.hold("test_cudgel");
                    for (int i = 0; i < 10; i++) r.mines(Blocks.STONE);
                    r.worn(8, 0);
                }),
                Map.entry("kept", Rows::kept),
                Map.entry("spared", Rows::spared),
                Map.entry("whole", Rows::whole),
                Map.entry("inline-tag", r -> inlineTag(r, TestMode.started())),
                Map.entry("inline-tag-now", r -> inlineTag(r, catalogs.server())),
                Map.entry("deployer-breaks", r -> deployer(r, "test_pick", true)),
                Map.entry("deployer-hits", r -> deployer(r, "test_pick", false))));
        final MendRows mends = new MendRows();
        rows.putAll(mends.rows());
        rows.putAll(new MakeRows(mends.sounds).rows());
        rows.putAll(new WornRows(mends.sounds).rows());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (going.getAsBoolean()) going = () -> true;
        });
    }

    ArgumentBuilder<CommandSourceStack, ?> node() {
        return Commands.argument("row", StringArgumentType.word()).executes(c -> {
            final Row row = new Row(c);
            try {
                rows.getOrDefault(row.name, r -> r.bad.add("no such row; there are " + rows.keySet())).accept(row);
            } catch (final RuntimeException e) {
                LogUtils.getLogger().error("The row {} stopped", row.name, e);
                row.bad.add("it stopped: " + e);
            }
            if (!row.later) row.report();
            return 1;
        });
    }

    // ---- the rows of more than a line or two ----

    /**
     * A tag named in a file's own predicate is known when the server first starts, before the game fills its tags. Asked of what
     * loaded then: at a reload the tags of the load before are there.
     */
    private static void inlineTag(final Row r, final Catalog loaded) {
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("haftandhelm_test", "inline_tag");
        final Condition when = loaded.causes(Cause.On.BREAK_BLOCK).stream().filter(c -> c.id().equals(file)).findFirst().flatMap(Cause::when).orElse(null);
        if (when == null) {
            r.bad.add("its file was refused: " + loaded.refused().get("cause " + file));
            return;
        }
        r.want("an item in the tag", true, when.test(RuleContext.of(r.level).item(new ItemStack(Items.STICK)).build()).passed());
        r.want("an item outside it", false, when.test(RuleContext.of(r.level).item(new ItemStack(Items.STONE)).build()).passed());
    }

    private static void use(final Row r) {
        r.hold("test_axe").uses(Blocks.OAK_LOG);
        r.want("the log", Blocks.STRIPPED_OAK_LOG, r.level.getBlockState(SPOT).getBlock());
        r.worn(1.5, 0);
        r.hold("test_pick").uses(Blocks.OAK_LOG);
        r.want("a log under a pick", Blocks.OAK_LOG, r.level.getBlockState(SPOT).getBlock());
        r.worn(0, 0);
    }

    /** The axe's other uses, and the game's rule for a shield in the other hand. */
    private static void axeUses(final Row r) {
        r.hold("test_axe").uses(Blocks.EXPOSED_COPPER);
        r.want("scraped", Blocks.COPPER_BLOCK, r.level.getBlockState(SPOT).getBlock());
        r.uses(Blocks.WAXED_COPPER_BLOCK);
        r.want("wax off", Blocks.COPPER_BLOCK, r.level.getBlockState(SPOT).getBlock());
        r.worn(3, 0);
        r.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        r.uses(Blocks.OAK_LOG);
        r.want("a log with a shield raised", Blocks.OAK_LOG, r.level.getBlockState(SPOT).getBlock());
        r.player.setShiftKeyDown(true);
        r.uses(Blocks.OAK_LOG);
        r.want("a log with a shield, sneaking", Blocks.STRIPPED_OAK_LOG, r.level.getBlockState(SPOT).getBlock());
        r.player.setShiftKeyDown(false);
        r.player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    private static void shields(final Row r) {
        r.hold("test_axe");
        r.want("an axe against a shield", true, r.stack.canDisableShield(new ItemStack(Items.SHIELD), r.player, r.player));
        r.want("an axe sweeps", false, r.stack.canPerformAction(ItemAbilities.SWORD_SWEEP));
        r.hold("test_blade");
        r.want("a blade against a shield", false, r.stack.canDisableShield(new ItemStack(Items.SHIELD), r.player, r.player));
        r.want("a blade sweeps", true, r.stack.canPerformAction(ItemAbilities.SWORD_SWEEP));
    }

    /** What an enchanting table with fifteen shelves asks for its last slot: nothing at all for an item it takes to not at all. */
    private static void enchants(final Row r) {
        r.hold("test_pick");
        r.want("enchantable", true, r.stack.isEnchantable());
        r.want("offered", true, EnchantmentHelper.getEnchantmentCost(r.level.getRandom(), 2, 15, r.stack) >= 30);
    }

    /** Durability taken by the game's own call, and by a mod that sets the damage itself. */
    private static void damage(final Row r) {
        r.hold("test_pick").stack.hurtAndBreak(6, r.player, EquipmentSlot.MAINHAND);
        r.worn(1.5, 0);
        r.want("damage", 0, r.stack.getDamageValue());
        r.stack.setDamageValue(r.stack.getDamageValue() + 4);
        r.worn(2.5, 0);
        r.want("damage", 0, r.stack.getDamageValue());
    }

    private static void neverLost(final Row r) {
        r.hold("test_pick");
        for (int i = 0; i < 3; i++) r.stack.hurtAndBreak(1_000_000, r.player, EquipmentSlot.MAINHAND);
        r.stack.hurtAndBreak(1_000_000, r.level, null, item -> r.bad.add("it broke"));
        r.stack.setDamageValue(1_000_000);
        r.want("what is held", r.stack, r.player.getMainHandItem());
        r.want("count", 1, r.stack.getCount());
        r.worn(30, 0);
    }

    /** A stack given a full damage component outright, past everything the item is asked. */
    private static void readsUnworn(final Row r) {
        r.hold("test_pick");
        r.stack.set(DataComponents.DAMAGE, WearingItem.HIDDEN_POINTS);
        r.stack.hurtAndBreak(1, r.player, EquipmentSlot.MAINHAND);
        r.want("count with its damage component full", 1, r.stack.getCount());
        r.mines(Blocks.STONE);
        r.want("count after one more block", 1, r.player.getMainHandItem().getCount());
    }

    /** The edge is dull from 20, and from then on each block shakes the haft too. */
    private static void states(final Row r) {
        r.hold("test_pick");
        for (int i = 0; i < 20; i++) r.mines(Blocks.STONE);
        r.worn(20, 0);
        r.want("tooltip", List.of("Edge: dull", "Haft: sound"), r.tooltip());
        r.mines(Blocks.STONE).worn(21, 1);
    }

    /** Written with a player and with a chunk, and sent to a client: the same wear comes back. */
    private static void kept(final Row r) {
        r.hold("test_pick").mines(Blocks.OBSIDIAN).worn(5, 0);
        final ItemStack saved = ItemStack.parse(r.level.registryAccess(), r.stack.save(r.level.registryAccess())).orElse(ItemStack.EMPTY);
        r.want("saved and read", true, ItemStack.matches(r.stack, saved));
        final RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), r.level.registryAccess(), ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, r.stack);
        r.want("sent and read", true, ItemStack.matches(r.stack, ItemStack.STREAM_CODEC.decode(wire)));
        wire.release();
    }

    private static void spared(final Row r) {
        r.hold("test_pick").stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        r.mines(Blocks.STONE).worn(0, 0);
        r.player.setGameMode(GameType.CREATIVE);
        r.hold("test_axe").uses(Blocks.OAK_LOG);
        r.want("the log", Blocks.STRIPPED_OAK_LOG, r.level.getBlockState(SPOT).getBlock());
        r.worn(0, 0);
        r.stack.hurtAndBreak(50, r.player, EquipmentSlot.MAINHAND);
        r.worn(0, 0);
        r.player.setGameMode(GameType.SURVIVAL);
    }

    /** Nothing the game mends a tool with finds anything to mend, and a hand holding it does not start over at each wear. */
    private static void whole(final Row r) {
        final ItemStack fresh = r.hold("test_pick").stack.copy();
        r.mines(Blocks.STONE).worn(1, 0);
        r.want("damaged", false, r.stack.isDamaged());
        r.want("a bar", false, r.stack.isBarVisible());
        r.want("combined in a grid", false, r.stack.isRepairable());
        r.want("mended with a diamond", false, r.stack.getItem().isValidRepairItem(r.stack, new ItemStack(Items.DIAMOND)));
        r.want("wear starts the block over", false, r.stack.getItem().shouldCauseBlockBreakReset(fresh, r.stack));
        r.want("wear dips the hand", false, r.stack.getItem().shouldCauseReequipAnimation(fresh, r.stack, false));
        final ItemStack named = r.stack.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        r.want("a name starts the block over", true, r.stack.getItem().shouldCauseBlockBreakReset(r.stack, named));
    }

    /**
     * Create's Deployer holding the tool: it breaks three panes of glass (which drops nothing, so it never waits to be
     * emptied), or hits a pig once. Only where Create is loaded.
     */
    private void deployer(final Row r, final String tool, final boolean breaks) {
        r.later = true;
        final BlockPos target = MACHINE.below(2);
        r.level.getEntitiesOfClass(Pig.class, new AABB(target).inflate(3)).forEach(Pig::discard);
        r.console("setblock " + at(MACHINE) + " minecraft:air");
        r.console("setblock " + at(MACHINE) + " create:deployer[facing=down,axis_along_first=true]{Mode:\"PUNCH\",Inventory:[{Slot:0b,id:\"haftandhelm:" + tool + "\",count:1}]}");
        r.console("setblock " + at(MACHINE.east()) + " create:creative_motor[facing=west]");
        r.level.setBlockAndUpdate(target, breaks ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        if (!breaks) r.pig(target);
        final int[] broken = {0};
        final int[] ticks = {0};
        going = () -> {
            final BlockEntity machine = r.level.getBlockEntity(MACHINE);
            r.stack = machine == null ? ItemStack.EMPTY : inSlotOf(machine, r.level);
            if (breaks && r.level.getBlockState(target).isAir()) {
                broken[0]++;
                if (broken[0] < 3) r.level.setBlockAndUpdate(target, Blocks.GLASS.defaultBlockState());
            }
            final boolean done = breaks ? broken[0] == 3 : r.wear().part("edge").wear() > 0;
            if (!done && ticks[0]++ < 1200) return false;
            if (!done) r.bad.add("nothing happened in 1200 ticks (" + broken[0] + " broken; machine " + machine + ")");
            r.want("the tool's count", 1, r.stack.getCount());
            r.worn(breaks ? 3 : 2, 0);
            r.console("setblock " + at(MACHINE) + " minecraft:air");
            r.report();
            return true;
        };
    }

    private static ItemStack inSlotOf(final BlockEntity machine, final ServerLevel level) {
        final ListTag inventory = machine.saveWithoutMetadata(level.registryAccess()).getList("Inventory", Tag.TAG_COMPOUND);
        return inventory.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(level.registryAccess(), inventory.getCompound(0));
    }

    private static String at(final BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** One row being run: the stand-in player, what they hold, and what has been wrong so far. */
    final class Row {
        final String name;
        final CommandSourceStack source;
        final ServerLevel level;
        final FakePlayer player;
        final List<String> bad = new ArrayList<>();
        ItemStack stack = ItemStack.EMPTY;
        boolean later;

        Row(final CommandContext<CommandSourceStack> c) {
            name = StringArgumentType.getString(c, "row");
            source = c.getSource();
            level = source.getServer().overworld();
            level.getChunk(SPOT);
            player = FakePlayerFactory.get(level, PROFILE);
            player.setGameMode(GameType.SURVIVAL);
            player.moveTo(SPOT.getX() + 0.5, SPOT.getY() + 1, SPOT.getZ() + 0.5);
        }

        /** A new one of this test item, in the player's hand. */
        Row hold(final String item) {
            stack = new ItemStack(BuiltInRegistries.ITEM.get(HaftAndHelm.id(item)));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            return this;
        }

        Row mines(final Block block) {
            level.setBlockAndUpdate(SPOT.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(SPOT, block.defaultBlockState());
            player.gameMode.destroyBlock(SPOT);
            want("what is left of " + block, Blocks.AIR, level.getBlockState(SPOT).getBlock());
            return this;
        }

        Row hits() {
            final Pig pig = pig(SPOT);
            player.attack(pig);
            want("the pig was hurt", true, pig.getHealth() < pig.getMaxHealth());
            pig.discard();
            return this;
        }

        Pig pig(final BlockPos pos) {
            final Pig pig = EntityType.PIG.create(level);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            pig.setNoAi(true);
            pig.setNoGravity(true);
            level.addFreshEntity(pig);
            return pig;
        }

        void uses(final Block block) {
            level.setBlockAndUpdate(SPOT, block.defaultBlockState());
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(SPOT), Direction.UP, SPOT, false)));
        }

        Wear wear() {
            return wearing.wearOf(stack);
        }

        /** Gives it to another to hold. */
        Row give(final Player who) {
            who.setItemInHand(InteractionHand.MAIN_HAND, stack);
            return this;
        }

        Row wearTo(final String place, final double wear) {
            return setPart(place, wear().part(place).wornTo(wear));
        }

        /** Makes it of these, as a loot table may: each item by the place it goes. */
        Row madeOf(final Map<String, Item> pieces) {
            wearing.setMadeOf(stack, MadeOf.of(pieces.entrySet().stream().map(e -> new MadeOf.In(e.getKey(), new ItemStack(e.getValue()))).toList()));
            return this;
        }

        /** This row goes on after its turn: it is asked every tick, till it says that it is done or a minute has gone by. */
        void later(final String what, final BooleanSupplier done, final Runnable then) {
            later = true;
            final int[] ticks = {0};
            going = () -> {
                final boolean now = done.getAsBoolean();
                if (!now && ticks[0]++ < 1200) return false;
                if (!now) bad.add(what + " did not happen in 1200 ticks");
                then.run();
                report();
                return true;
            };
        }

        Row setPart(final String place, final PartWear own) {
            wearing.setWear(stack, wear().with(place, own));
            return this;
        }

        /** The ID of the state that part is in. */
        String state(final String place) {
            return wear().state(wearing.toolOf(stack, level).orElseThrow(), place).id();
        }

        void worn(final double edge, final double haft) {
            want("edge", edge, wear().part("edge").wear());
            want("haft", haft, wear().part("haft").wear());
        }

        List<String> tooltip() {
            return hover().stream().map(Component::getString).toList();
        }

        /** The tooltip with its colours. */
        List<Component> hover() {
            final List<Component> lines = new ArrayList<>();
            stack.getItem().appendHoverText(stack, Item.TooltipContext.of(level), lines, TooltipFlag.NORMAL);
            return lines;
        }

        /** What the tooltip of a loose piece says of it. */
        List<String> loose(final ItemStack piece) {
            return wearing.pieceLines(piece).stream().map(Component::getString).toList();
        }

        void want(final String what, final Object wanted, final Object got) {
            if (!wanted.equals(got)) bad.add(what + ": wanted " + wanted + ", got " + got);
        }

        void console(final String command) {
            source.getServer().getCommands().performPrefixedCommand(source, command);
        }

        void report() {
            source.sendSuccess(() -> Component.literal("[haftandhelm-test] " + name + (bad.isEmpty() ? " ok" : " FAIL: " + String.join("; ", bad))), false);
        }
    }
}
