package dev.acemagex.haftandhelm.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.api.block.MendingBenchBlock;
import dev.acemagex.haftandhelm.api.item.WearingArmor;
import dev.acemagex.haftandhelm.api.item.WearingItem;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.form.HalfSeams;
import dev.acemagex.haftandhelm.form.WorldForms;
import dev.acemagex.haftandhelm.wear.Wearing;
import dev.acemagex.stint.api.RegisterStintEvent;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * {@code -Dhaftandhelm.test=true}: test items, their data ({@code haftandhelm_test/} in the jar) and {@code /haftandhelm test},
 * for the server rows in {@code suite/haftandhelm/testing/}. Off in every other world.
 */
public final class TestMode {

    public static final boolean ON = Boolean.getBoolean("haftandhelm.test");

    /** Each a pickaxe by its speeds; what sets them apart is their tool files. {@code test_plain} has none. */
    private static final List<String> ITEMS = List.of("test_pick", "test_pick_too", "test_axe", "test_blade", "test_cudgel", "test_plain", "test_maul", "test_made", "test_made_long");

    /** Four more than an empty hand's 1. */
    private static final ItemAttributeModifiers HITS = ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE,
            new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();

    /** What the server's files gave as it stood up, before any row's reload. */
    private static volatile Catalog started = Catalog.EMPTY;

    private TestMode() {
    }

    static Catalog started() {
        return started;
    }

    public static void start(final IEventBus modBus, final Wearing wearing, final Catalogs catalogs, final WorldForms forms, final Supplier<DataComponentType<HalfSeams>> seams) {
        final FormRows formRows = new FormRows(forms, seams);
        modBus.addListener(RegisterStintEvent.class, e -> e.tracePath(FormRows.SEAM, formRows));
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> started = catalogs.server());
        final DeferredRegister.Items items = DeferredRegister.createItems(HaftAndHelm.MOD_ID);
        ITEMS.forEach(name -> items.registerItem(name, WearingItem::new,
                new Item.Properties().component(DataComponents.TOOL, Tiers.DIAMOND.createToolProperties(BlockTags.MINEABLE_WITH_PICKAXE)).attributes(HITS)));
        items.registerItem("test_coat", p -> new WearingArmor(ArmorMaterials.IRON, ArmorItem.Type.CHESTPLATE, p));
        items.registerItem("test_made_coat", p -> new WearingArmor(ArmorMaterials.IRON, ArmorItem.Type.CHESTPLATE, p));
        items.registerItem("test_cap", p -> new WearingArmor(ArmorMaterials.IRON, ArmorItem.Type.HELMET, p));
        items.register(modBus);
        final DeferredRegister.Blocks blocks = DeferredRegister.createBlocks(HaftAndHelm.MOD_ID);
        blocks.registerBlock("test_bench", MendingBenchBlock::new, BlockBehaviour.Properties.of().strength(1));
        blocks.register(modBus);
        modBus.addListener(AddPackFindersEvent.class, e -> {
            if (e.getPackType() == PackType.SERVER_DATA) {
                e.addPackFinders(HaftAndHelm.id("haftandhelm_test"), PackType.SERVER_DATA,
                        Component.literal("Haft and Helm's test tools"), PackSource.BUILT_IN, true, Pack.Position.TOP);
            }
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(
                Commands.literal("haftandhelm").then(Commands.literal("test").requires(s -> s.hasPermission(2)).then(new Rows(wearing, formRows).node()))));
        LogUtils.getLogger().warn("Haft and Helm: -Dhaftandhelm.test=true: the test tools and /haftandhelm test are added");
    }
}
