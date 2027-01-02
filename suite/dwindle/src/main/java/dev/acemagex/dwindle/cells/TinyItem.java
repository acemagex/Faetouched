package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A real block of tiny ones in the hand (docs/tiny-blocks.md): a house with its furniture and all that lies in its chests. Somebody may
 * have built on it for an evening, so nothing ends it that would end a cobblestone.
 */
public final class TinyItem extends BlockItem {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dwindle.MOD_ID);
    public static final DeferredItem<TinyItem> ITEM = ITEMS.register("tiny_blocks", TinyItem::new);

    /** So many kinds of goods are named on it, as on a shulker box. */
    private static final int NAMED = 5;

    TinyItem() {
        super(TinyBlockEntity.BLOCK.get(), new Properties().stacksTo(1).fireResistant());
    }

    static void register(final IEventBus modBus, final IEventBus game) {
        Carried.COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        // in creative the game takes up what the bag has no room for, and throws it away
        game.addListener(ItemEntityPickupEvent.Pre.class, e -> {
            if (e.getItemEntity().getItem().is(ITEM) && e.getPlayer().hasInfiniteMaterials() && e.getPlayer().getInventory().getFreeSlot() < 0) e.setCanPickup(TriState.FALSE);
        });
    }

    /**
     * @param besides what else the block kept of the item it was once placed from, such as a name given to it
     */
    static ItemStack of(final Carried all, final DataComponentMap besides) {
        final ItemStack out = new ItemStack(ITEM.get());
        out.applyComponents(besides);
        out.set(Carried.TYPE.get(), all);
        return out;
    }

    public static Optional<Carried> in(final ItemStack stack) {
        return Optional.ofNullable(stack.get(Carried.TYPE.get()));
    }

    /**
     * The block answers nobody who asks for its item. Create's cannon would else spend a house on every one in a plan, and set an empty one
     * down.
     */
    @Override
    public void registerBlocks(final Map<Block, Item> items, final Item self) {
    }

    /** Onto an empty one that gives as little light: the game sees no change in that, and would say that nothing was set down. */
    @Override
    protected boolean placeBlock(final BlockPlaceContext to, final BlockState state) {
        if (to.getLevel().getBlockState(to.getClickedPos()) == state) to.getLevel().removeBlock(to.getClickedPos(), false);
        return super.placeBlock(to, state);
    }

    /** Nobody may stand where a wall comes to be; a tiny player whom the room fits round may. */
    @Override
    protected boolean canPlace(final BlockPlaceContext to, final BlockState state) {
        final BlockPos pos = to.getClickedPos();
        final VoxelShape body = in(to.getItemInHand()).map(c -> c.cells().turned(House.turn(to.getHorizontalDirection())).body()).orElse(Shapes.empty());
        if (body.isEmpty()) return true;
        for (final Entity e : to.getLevel().getEntities((Entity) null, body.bounds().move(pos), e -> e.blocksBuilding && !e.isRemoved() && !e.isSpectator())) {
            if (Shapes.joinIsNotEmpty(body, Shapes.create(e.getBoundingBox().move(-pos.getX(), -pos.getY(), -pos.getZ())), BooleanOp.AND)) return false;
        }
        return true;
    }

    /** Or houses in boxes in houses would make an item without end. */
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    /** Only the void, and who kills everything by command. */
    @Override
    public boolean canBeHurtBy(final ItemStack stack, final DamageSource by) {
        return by.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public int getEntityLifespan(final ItemStack stack, final Level level) {
        return Integer.MAX_VALUE;
    }

    /** One that was carved is called by what it was. */
    @Override
    public Component getName(final ItemStack stack) {
        final BlockState rest = in(stack).map(c -> c.cells().rest()).orElse(null);
        return rest == null ? super.getName(stack) : Component.translatable("dwindle.carved.name", rest.getBlock().getName());
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        final Carried all = in(stack).orElse(null);
        if (all == null) return;
        final Piece remains = all.cells().remains();
        if (remains != null) lines.addAll(remains.kind().lines(context.level()));
        final int tiny = all.cells().standing() - all.cells().left();
        if (tiny > 0) lines.add(Component.translatable("dwindle.carried.blocks", tiny).withStyle(ChatFormatting.GRAY));
        final List<ItemStack> lies = context.registries() == null ? List.of() : all.lies(context.registries());
        for (final ItemStack s : lies.subList(0, Math.min(NAMED, lies.size()))) lines.add(Component.translatable("container.shulkerBox.itemCount", s.getHoverName(), s.getCount()));
        if (lies.size() > NAMED) lines.add(Component.translatable("container.shulkerBox.more", lies.size() - NAMED).withStyle(ChatFormatting.ITALIC));
    }
}
