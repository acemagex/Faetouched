package dev.acemagex.nock.arrow;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.nock.Nock;
import dev.acemagex.stint.api.RegisterStintEvent;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** All that Nock registers for its arrows: the item, what flies, what a part does, and the step and the outcome of the stint that makes them. */
public final class Arrows {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nock.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nock.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Nock.MOD_ID);

    /** {@code nock:made}: what an arrow is made of, and how true. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Made>> MADE =
            COMPONENTS.registerComponentType("made", b -> b.persistent(Made.CODEC).networkSynchronized(Made.STREAM_CODEC).cacheEncoding());

    public static final DeferredItem<MadeArrowItem> ARROW = ITEMS.registerItem("arrow", MadeArrowItem::new, new Item.Properties());

    /** As large, as far seen and as often told of as the game's own arrow. */
    public static final DeferredHolder<EntityType<?>, EntityType<FlyingArrow>> FLYING = ENTITIES.register("arrow", () ->
            EntityType.Builder.<FlyingArrow>of(FlyingArrow::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build(Nock.id("arrow").toString()));

    private Arrows() {
    }

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(RegisterDataMapTypesEvent.class, Fittings::register);
        modBus.addListener(RegisterStintEvent.class, e -> e.stepType(TrueStep.ID, new TrueStep()));
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.outcome(Fletch.ID, Fletch::parse);
            e.pickHandler(ArrowPicks.SCENE, new ArrowPicks());
        });
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> DispenserBlock.registerProjectileBehavior(ARROW.get())));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(ARROW);
        });
    }
}
