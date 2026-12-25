package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.engine.Sight;
import dev.acemagex.effluvia.world.GasService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;

/** A filter that takes on the gas its holder clicks at, and becomes the item for that. */
public final class BlankFilterItem extends Item {

    private final ResourceLocation imprinted;

    /** @param imprinted the item it becomes, by id: that one may be registered after this */
    public BlankFilterItem(final Item.Properties properties, final ResourceLocation imprinted) {
        super(properties);
        this.imprinted = imprinted;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack held = player.getItemInHand(hand);
        // The hand anew: the last blank one makes room there, and the game puts what is handed back here into it.
        return player instanceof final ServerPlayer p && imprint(p, held)
                ? InteractionResultHolder.success(player.getItemInHand(hand)) : InteractionResultHolder.pass(held);
    }

    /** The click is used up on the client whether or not a gas is there, or it would send a second one for the item itself. */
    @Override
    public InteractionResult useOn(final UseOnContext context) {
        if (!(context.getPlayer() instanceof final ServerPlayer player)) {
            return InteractionResult.CONSUME;
        }
        // NeoForge takes what changes during a click for blocks placed, and gives it back if a mod forbids placing here.
        final Level level = context.getLevel();
        final boolean captures = level.captureBlockSnapshots;
        level.captureBlockSnapshots = false;
        try {
            return imprint(player, context.getItemInHand()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        } finally {
            level.captureBlockSnapshots = captures;
        }
    }

    @Override
    public boolean doesSneakBypassUse(final ItemStack stack, final LevelReader level, final BlockPos pos, final Player player) {
        return level.getBlockState(pos).getBlock() instanceof CollectorBlock;
    }

    /** Imprints one of these with the gas in the player's sight, which gives up a layer for it. */
    static boolean imprint(final ServerPlayer player, final ItemStack held) {
        if (!(held.getItem() instanceof final BlankFilterItem blank) || !BuiltInRegistries.ITEM.containsKey(blank.imprinted)) {
            return false;
        }
        final Gear gear = GasService.INSTANCE.gear();
        final GasLevel gas = GasService.INSTANCE.of(player.serverLevel());
        final Vec3 eye = player.getEyePosition();
        final Vec3 look = player.getLookAngle();
        final Sight sight = Sight.along(gas::cellAt, new double[] {eye.x, eye.y, eye.z}, new double[] {look.x, look.y, look.z}, player.blockInteractionRange());
        if (sight == null || gas.take(sight.x(), sight.y(), sight.z(), 1, player.serverLevel().getGameTime()) == 0) {
            return false;
        }
        final Fluid fluid = gear.fluids().get(CellAccess.gasOf(sight.cell()));
        final ItemStack made = new ItemStack(BuiltInRegistries.ITEM.get(blank.imprinted));
        made.set(GearTypes.FILTERS, BuiltInRegistries.FLUID.getKey(fluid));
        held.consume(1, player);
        CollectorBlock.give(player, made);
        player.displayClientMessage(Component.translatable("effluvia.filter.imprinted", fluid.getFluidType().getDescription()), true);
        return true;
    }
}
