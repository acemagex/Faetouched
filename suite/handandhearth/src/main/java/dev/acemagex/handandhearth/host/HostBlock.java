package dev.acemagex.handandhearth.host;

import com.mojang.serialization.MapCodec;
import dev.acemagex.handandhearth.data.Definitions.Filling;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What the block of every station does: it looks now and then, and when something changes beside it; whatever is in it falls
 * with it; and one use key does one thing until it is let go. The station's file has the ID of the block.
 */
public abstract class HostBlock extends BaseEntityBlock {

    /** Each player does one thing at a time, wherever: a heap whose last layer is lifted takes its block with it. */
    private static final Presses PRESSES = new Presses();
    /** The same as this client sees it. In one game both run, each on a thread of its own. */
    private static final Presses SEEN = new Presses();

    protected HostBlock(final Properties properties) {
        super(properties);
    }

    /** Whether something lies in it that a click on the block itself would lift, as both sides can tell. */
    protected abstract boolean holds(BlockState state);

    // ---- the use key ---------------------------------------------------------------------------------------------------

    /**
     * The use key pressed by somebody who sneaks. The game passes a block over then if either hand holds anything, so a torch in
     * the off hand would keep a piece where it is. And it goes on asking while the key is down: what was just lifted is not
     * placed by the same press, wherever the player looks by then.
     */
    public static void usedSneaking(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        if (!player.isSecondaryUseActive() || e.getHand() != InteractionHand.MAIN_HAND) return;
        final Level level = e.getLevel();
        final BlockState state = level.getBlockState(e.getPos());
        if (e.getItemStack().isEmpty()) {
            if (e.getUseBlock().isDefault() && state.getBlock() instanceof HostBlock here && here.holds(state)) e.setUseBlock(TriState.TRUE);
        } else if (presses(level).goesOn(player.getId(), Presses.Act.LIFT, level.getGameTime(), Util.getMillis())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static Presses presses(final Level level) {
        return level.isClientSide() ? SEEN : PRESSES;
    }

    /** Whether the key of this player may do that now. */
    public static boolean pressed(final Player player, final Presses.Act act) {
        return presses(player.level()).may(player.getId(), act, player.level().getGameTime(), Util.getMillis());
    }

    /** Whether the key that lifted something is still down. */
    protected static boolean lifting(final Player player) {
        return presses(player.level()).goesOn(player.getId(), Presses.Act.LIFT, player.level().getGameTime(), Util.getMillis());
    }

    /** Whether the answer was yes; if not, they are told why. */
    public static boolean told(final ServerPlayer player, final Verdict answer) {
        answer.reason().ifPresent(why -> say(player, why));
        return answer.passed();
    }

    /** Above the hotbar, where it does not pile up. */
    protected static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }

    /** Into the hand if it is free, else the pack, else at their feet. */
    protected static void give(final ServerPlayer player, final ItemStack what) {
        stacks(what, s -> ItemHandlerHelper.giveItemToPlayer(player, s, player.getInventory().selected));
    }

    /** Into the pack, else at their feet: what was sent on and found no room was in nobody's hand. */
    public static void stow(final ServerPlayer player, final ItemStack what) {
        stacks(what, s -> ItemHandlerHelper.giveItemToPlayer(player, s));
    }

    /** Never more than the game's own stacks hold, or the rest would be lost as it is saved. */
    private static void stacks(final ItemStack what, final Consumer<ItemStack> to) {
        final ItemStack left = what.copy();
        while (!left.isEmpty()) to.accept(left.split(left.getMaxStackSize()));
    }

    protected static void sound(final HostEntity here, final SoundType type, final SoundEvent sound) {
        here.getLevel().playSound(null, here.getBlockPos(), sound, SoundSource.BLOCKS, (type.getVolume() + 1) / 2, type.getPitch() * 0.8F);
    }

    /** Whether this fills a pool of such a station, as both sides can tell. */
    protected static boolean fuel(final Level level, final BlockState state, final ItemStack stack) {
        return !HostEntity.fillings(level, BuiltInRegistries.BLOCK.getKey(state.getBlock()), stack).isEmpty();
    }

    /**
     * Fills a pool with one of these, if there is one with room for it; whether it did.
     *
     * @param may whether the key may do that now
     */
    protected static boolean fill(final ServerPlayer player, final HostEntity here, final ItemStack held, final Predicate<Presses.Act> may) {
        final Filling<Item> f = here.fills(held).orElse(null);
        if (f == null || !may.test(Presses.Act.LAY) || !told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.INSERT))) return false;
        here.fill(f, 1);
        held.consume(1, player);
        if (!player.hasInfiniteMaterials()) f.fill().leaves().ifPresent(left -> give(player, new ItemStack(left)));
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getPlaceSound());
        return true;
    }

    // ---- time ----------------------------------------------------------------------------------------------------------

    @Override
    protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState before, final boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (!before.is(this)) level.scheduleTick(pos, this, (int) Engine.LOOK);
    }

    @Override
    protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
        int next = (int) Engine.LOOK;
        if (level.getBlockEntity(pos) instanceof HostEntity here) {
            here.look();
            next = here.pace();
        }
        if (level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, next);
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighbour, final BlockPos from, final boolean moving) {
        super.neighborChanged(state, level, pos, neighbour, from, moving);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HostEntity here && !here.isEmpty()) here.look();
    }

    // ---- the block -----------------------------------------------------------------------------------------------------

    /** Whatever takes the block away, each thing falls as it stands. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof HostEntity here) {
            for (final ItemStack s : here.fall()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s);
            // the game tells a comparator behind a solid block only of a block that has a signal itself
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected boolean hasAnalogOutputSignal(final BlockState state) {
        return true;
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    /** Its kinds are made in code or by a startup script, never read. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }
}
