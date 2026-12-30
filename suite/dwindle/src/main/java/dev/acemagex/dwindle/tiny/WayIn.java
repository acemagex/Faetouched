package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * Becoming tiny by something one drinks or eats: whatever stands in the item tag {@link #MAKES_TINY}. The draught here is a stand-in with
 * one of the game's own pictures and no recipe, until a pack puts something of its own in the tag (docs/tiny.md).
 */
public final class WayIn {

    public static final TagKey<Item> MAKES_TINY = TagKey.create(Registries.ITEM, Dwindle.id("makes_tiny"));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dwindle.MOD_ID);
    public static final DeferredItem<Draught> DRAUGHT = ITEMS.registerItem("draught", Draught::new,
            new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().alwaysEdible().usingConvertsTo(Items.GLASS_BOTTLE).build()));

    /** Food to the game, and drunk like a potion. */
    static final class Draught extends Item {
        Draught(final Properties properties) {
            super(properties);
        }

        @Override
        public UseAnim getUseAnimation(final ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public SoundEvent getEatingSound() {
            return SoundEvents.GENERIC_DRINK;
        }
    }

    private WayIn() {
    }

    public static void register(final IEventBus modBus, final IEventBus game) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) e.accept(DRAUGHT);
        });
        // on both sides, so that nobody is seen to drink what would do nothing
        game.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickItem.class, e -> {
            final Component why = e.getItemStack().is(MAKES_TINY) ? refuses(e.getEntity()) : null;
            if (why == null) return;
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            if (!e.getLevel().isClientSide) e.getEntity().displayClientMessage(why, true);
        });
        // they sat down in a boat meanwhile: they put it down, on both sides, so nothing is used up and nothing has to be given back
        game.addListener(LivingEntityUseItemEvent.Tick.class, e -> {
            final Component why = e.getEntity() instanceof Player player && e.getItem().is(MAKES_TINY) ? refuses(player) : null;
            if (why == null) return;
            e.getEntity().stopUsingItem();
            if (e.getEntity() instanceof ServerPlayer player) player.displayClientMessage(why, true);
        });
        game.addListener(LivingEntityUseItemEvent.Finish.class, e -> {
            if (e.getEntity() instanceof ServerPlayer player && e.getItem().is(MAKES_TINY)) DwindleApi.shrink(player);
        });
    }

    @Nullable
    private static Component refuses(final Player player) {
        if (SmallBodies.tiny(player)) return Component.translatable("dwindle.drink.already", WayBack.key());
        return player.isPassenger() ? Component.translatable("dwindle.drink.riding") : null;
    }
}
