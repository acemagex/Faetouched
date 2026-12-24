package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.engine.GasLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** A collector's screen, on both sides: its filter, the player's things, and what is in the tank. */
public final class CollectorMenu extends AbstractContainerMenu {

    static final int FLUID = 0;
    private static final int AMOUNT = 1;
    static final int SHOWN = 2;

    public static final int FILTER_X = 80;
    public static final int FILTER_Y = 45;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 84;
    private static final int CELL = 18;

    private final ContainerData shown;
    private final ContainerLevelAccess access;
    private final Block block;

    /** The client's: the server fills it in. */
    CollectorMenu(final int id, final Inventory inventory) {
        this(id, inventory, new CollectorEntity.FilterSlot(), new SimpleContainerData(SHOWN), ContainerLevelAccess.NULL, Blocks.AIR);
    }

    CollectorMenu(final int id, final Inventory inventory, final IItemHandler filter, final ContainerData shown, final ContainerLevelAccess access, final Block block) {
        super(GearTypes.COLLECTOR_MENU.get(), id);
        this.shown = shown;
        this.access = access;
        this.block = block;
        addSlot(new SlotItemHandler(filter, 0, FILTER_X, FILTER_Y));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * CELL, INVENTORY_Y + row * CELL));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, INVENTORY_X + column * CELL, INVENTORY_Y + 58));
        }
        addDataSlots(shown);
    }

    // The game sends each number as a short.

    public Fluid fluid() {
        return BuiltInRegistries.FLUID.byId(shown.get(FLUID) & 0xFFFF);
    }

    public int amount() {
        return shown.get(AMOUNT) & 0xFFFF;
    }

    /** How full the tank is, 0 to 1. */
    public float full() {
        return (float) amount() / CollectorEntity.CAPACITY;
    }

    /** The tank in words: its gas, the amount, and how many layers of cloud that is. */
    public Component contents() {
        final int layers = amount() / GasLevel.LAYER_MB;
        final int rest = amount() % GasLevel.LAYER_MB;
        final Component name = fluid().getFluidType().getDescription();
        return amount() == 0 ? Component.translatable("effluvia.collector.empty")
                : rest == 0 ? Component.translatable("effluvia.collector.holds", name, amount(), layers)
                : Component.translatable("effluvia.collector.holds_part", name, amount(), layers, rest);
    }

    @Override
    public boolean stillValid(final Player player) {
        return stillValid(access, player, block);
    }

    /** A filter goes to the collector, and back to the player. Nothing else has anywhere to go. */
    @Override
    public ItemStack quickMoveStack(final Player player, final int index) {
        final Slot slot = slots.get(index);
        final ItemStack moving = slot.getItem();
        final ItemStack was = moving.copy();
        if (moving.isEmpty() || !(index == 0 ? moveItemStackTo(moving, 1, slots.size(), true) : moveItemStackTo(moving, 0, 1, false))) {
            return ItemStack.EMPTY;
        }
        if (moving.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, was);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, moving);
        return was;
    }
}
