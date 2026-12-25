package dev.acemagex.anneal.station;

import com.mojang.serialization.MapCodec;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Bloomery;
import dev.acemagex.anneal.rules.Burn;
import dev.acemagex.anneal.rules.Burn.Pull;
import dev.acemagex.anneal.rules.Burn.Zone;
import dev.acemagex.anneal.station.BloomeryEntity.Key;
import dev.acemagex.anneal.station.BloomeryEntity.Laid;
import dev.acemagex.anneal.station.BloomeryEntity.Rules;
import dev.acemagex.heddle.api.TouchKind;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * The bloomery: lay in fuel and ore, light it, and keep its flame at the last colour before the metal burns with the bellows. What
 * the main hand holds says what a click does; with nothing for it in the hand the click is a pull, or lifts the pieces out once they are done.
 */
public final class BloomeryBlock extends FacingBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final MapCodec<BloomeryBlock> CODEC = simpleCodec(BloomeryBlock::new);

    public BloomeryBlock(final Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new BloomeryEntity(pos, state);
    }

    /** Only while it is lit. */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        return state.getValue(LIT) ? createTickerHelper(type, AnnealBlocks.BLOOMERY_ENTITY.get(), BloomeryEntity::tick) : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BloomeryEntity furnace)) return ItemInteractionResult.sidedSuccess(level.isClientSide());
        final boolean lifts = StationBlock.lifting(player) && furnace.liftable();
        if (level.isClientSide() || !(player instanceof ServerPlayer server)) {
            // the client knows a press that lifts for as long as the server does, or the key held on would go over to a block in either hand
            furnace.keys.goesOn(player.getUUID(), lifts || !furnace.pieces().isEmpty() ? Key.LIFT : Key.PULL, level.getGameTime());
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (StationBlock.machine(server)) feeds(server, furnace, server.getMainHandItem());
        else if (lifts) lift(server, furnace);
        else used(server, furnace, server.getMainHandItem());
        return ItemInteractionResult.SUCCESS;
    }

    /** A machine that clicks as a player does feeds the fire, as a hopper may, one fuel a click, and does nothing else. No key is noted for it: it may carry its owner's ID, and theirs may be down. */
    private static void feeds(final ServerPlayer machine, final BloomeryEntity furnace, final ItemStack stack) {
        furnace.advance();
        if (BloomeryEntity.ofOre(AnnealData.server(), stack).isEmpty() && furnace.fuelByHand(stack) && may(machine, furnace, TouchKind.INSERT)) laid(machine, furnace, furnace.layFuel(stack, machine), AnnealSounds.FUEL);
    }

    private static void used(final ServerPlayer player, final BloomeryEntity furnace, final ItemStack stack) {
        final Definitions<Item> defs = AnnealData.server();
        furnace.advance();
        if (furnace.unlit() && stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT)) {
            if (goesOn(player, furnace, Key.LIGHT) && may(player, furnace, TouchKind.INTERACT)) light(player, furnace, stack);
        } else if (stack.has(AnnealItems.CHARGE_STATE.get())) {
            if (goesOn(player, furnace, Key.CHARGE) && may(player, furnace, TouchKind.INSERT)) laid(player, furnace, furnace.layCharge(stack), AnnealSounds.LAID);
        } else if (BloomeryEntity.ofOre(defs, stack).isPresent()) {
            if (goesOn(player, furnace, Key.ORE) && may(player, furnace, TouchKind.INSERT)) laid(player, furnace, furnace.layOre(stack), AnnealSounds.LAID);
        } else if (furnace.fuelByHand(stack)) {
            if (goesOn(player, furnace, Key.FUEL) && may(player, furnace, TouchKind.INSERT)) fuelled(player, furnace, stack);
        } else if (!furnace.pieces().isEmpty()) {
            lift(player, furnace);
        } else if (goesOn(player, furnace, Key.PULL)) {
            if (furnace.burn().isEmpty()) StationBlock.say(player, hint(furnace));
            else if (may(player, furnace, TouchKind.INTERACT)) pull(player, furnace);
        }
    }

    /** Lays one fuel in. Where the flame drifts less or more on it than on most, the smith is told. */
    private static void fuelled(final ServerPlayer player, final BloomeryEntity furnace, final ItemStack stack) {
        final double most = furnace.furnace().map(Bloomery::drift).orElse(0.0);
        final double drift = furnace.drift(stack);
        final Laid came = furnace.layFuel(stack, player);
        laid(player, furnace, came, AnnealSounds.FUEL);
        if (came == Laid.LAID && drift != most) StationBlock.say(player, Component.translatable(drift < most ? "anneal.bloomery.fuel.steady" : "anneal.bloomery.fuel.wild"));
    }

    private static boolean goesOn(final ServerPlayer player, final BloomeryEntity furnace, final Key key) {
        return furnace.keys.goesOn(player.getUUID(), key, player.level().getGameTime());
    }

    private static boolean may(final ServerPlayer player, final BloomeryEntity furnace, final TouchKind kind) {
        return StationBlock.may(player, furnace.getBlockPos(), kind);
    }

    /** What is missing before there is a fire. */
    private static Component hint(final BloomeryEntity furnace) {
        return Component.translatable(furnace.unlit() ? "anneal.bloomery.light_it" : furnace.fuel().isEmpty() ? "anneal.bloomery.empty" : "anneal.bloomery.wants_ore");
    }

    private static void laid(final ServerPlayer player, final BloomeryEntity furnace, final Laid came, final Supplier<SoundEvent> sound) {
        if (came != Laid.LAID) {
            StationBlock.say(player, came == Laid.TOO_FEW ? Component.translatable(came.key, wants(player, furnace)) : Component.translatable(came.key));
            return;
        }
        AnnealSounds.play(player.level(), furnace.getBlockPos(), sound, 0.6f, 0.8f);
        if (!furnace.ore().isEmpty()) StationBlock.say(player, Component.translatable("anneal.bloomery.layers", furnace.ore().size(), furnace.furnace().map(f -> f.layers()).orElse(0)));
    }

    /** How many of the ore in the hand make a layer. */
    private static int wants(final ServerPlayer player, final BloomeryEntity furnace) {
        final Definitions<Item> defs = AnnealData.server();
        return BloomeryEntity.ofOre(defs, player.getMainHandItem()).map(id -> defs.charges().get(id).count()).orElse(1);
    }

    private static void light(final ServerPlayer player, final BloomeryEntity furnace, final ItemStack stack) {
        final Laid came = furnace.light(player.getRandom().nextLong());
        if (came != Laid.LAID) {
            StationBlock.say(player, Component.translatable(came.key));
            return;
        }
        // a fire charge is used up; a tool wears, and one that cannot wear stays as it is
        if (stack.getMaxStackSize() > 1) stack.consume(1, player);
        else stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
        AnnealSounds.play(player.level(), furnace.getBlockPos(), AnnealSounds.BLOOMERY_LIT, 1, 1);
        furnace.rules().ifPresent(rules -> StationBlock.say(player,
                Component.translatable("anneal.bloomery.lit", Reading.name(rules.metal().band(rules.smelt().from())))));
    }

    private static void pull(final ServerPlayer player, final BloomeryEntity furnace) {
        final ServerLevel level = player.serverLevel();
        final BlockPos pos = furnace.getBlockPos();
        final Optional<Pull> came = furnace.pull(player.getUUID());
        if (came.isEmpty()) {
            StationBlock.say(player, Component.translatable(Laid.UNKNOWN.key).withStyle(ChatFormatting.RED));
            return;
        }
        switch (came.get()) {
            case NOTHING -> { }
            case STARVED -> StationBlock.say(player, Component.translatable("anneal.bloomery.starved"));
            case PULLED, TOLD -> {
                AnnealSounds.play(level, pos, AnnealSounds.BELLOWS, 0.8f, 0.9f);
                level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.25, 0.05, 0.25, 0.02);
                furnace.rules().ifPresent(rules -> furnace.burn().ifPresent(burn -> StationBlock.say(player, line(rules, burn))));
            }
            case BURNT_AWAY -> {
                AnnealSounds.play(level, pos, AnnealSounds.RUINED, 1, 1);
                level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.2, 0.05, 0.2, 0);
                StationBlock.say(player, Component.translatable("anneal.bloomery.burnt_away").withStyle(ChatFormatting.RED));
            }
        }
    }

    /** What a smith is told at a pull: the flame's colour, and how far the charge is or what threatens it. */
    static Component line(final Rules rules, final Burn burn) {
        final Component colour = Reading.name(rules.metal().band(burn.flame(rules.furnace(), rules.smelt())));
        final Zone zone = burn.zone(rules.furnace(), rules.smelt());
        if (burn.told() != Burn.UNTOLD) return Component.translatable("anneal.bloomery.limit", colour).withStyle(ChatFormatting.RED);
        if (zone == Zone.WHITE && burn.burning(rules.smelt())) return Component.translatable("anneal.bloomery.burning", colour).withStyle(ChatFormatting.RED);
        final String means = switch (zone) {
            case DULL -> "anneal.bloomery.flame.dull";
            case RIGHT -> "anneal.bloomery.flame.right";
            case WHITE -> "anneal.bloomery.flame.white";
        };
        return Component.translatable(means, colour, burn.charge().made(), burn.charge().layers());
    }

    /** Lifts out what comes next into free hands and the pack. With no room it stays, and the player is told. */
    private static void lift(final ServerPlayer player, final BloomeryEntity furnace) {
        final UUID who = player.getUUID();
        if (!furnace.keys.begins(who, Key.LIFT, player.level().getGameTime()) || !may(player, furnace, TouchKind.EXTRACT)) return;
        final List<ItemStack> next = furnace.next();
        final boolean pieces = !furnace.pieces().isEmpty();
        final int room = Hands.places(player);
        // pieces come out as far as there is room; everything else as a whole or not at all
        if (room == 0 || !pieces && room < next.size()) {
            StationBlock.say(player, Component.translatable("anneal.no_room"));
            return;
        }
        final Supplier<SoundEvent> sound = furnace.onlyFuel() ? AnnealSounds.FUEL : AnnealSounds.LAID;
        final List<ItemStack> out = furnace.lift(player, pieces ? room : next.size());
        AnnealSounds.play(player.level(), furnace.getBlockPos(), sound, 0.6f, 1.2f);
        if (pieces) {
            final Integer purity = out.stream().map(s -> s.get(AnnealItems.PURITY.get())).filter(p -> p != null).findFirst().orElse(null);
            if (!furnace.pieces().isEmpty()) StationBlock.say(player, Component.translatable("anneal.no_room"));
            else if (purity != null) StationBlock.say(player, Component.translatable("anneal.bloomery.lifted", purity));
        }
        for (final ItemStack stack : out) {
            if (Hands.room(player)) Hands.give(player, stack);
            else player.drop(stack, false);
        }
    }

    /** Whatever takes the block away, what is in it falls once, as it is now. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof BloomeryEntity furnace) {
            final List<ItemStack> all = furnace.contents();
            furnace.clearContent();
            all.forEach(stack -> StationEntity.fall(level, pos, stack));
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
