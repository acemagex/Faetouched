package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.cells.Kinds;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.SmallBodies;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What a tiny player can't do yet, each with the words that say so (docs/tiny.md). It is refused on both sides, so that nothing is seen
 * to happen and then taken back; the server has the last word. Work that a block or a mod of the suite offers stays open.
 */
public enum Refused {
    DIG(Component.translatable("dwindle.refused.dig", WayBack.key())),
    PLACE(Component.translatable("dwindle.refused.place", WayBack.key())),
    SHOOT(Component.translatable("dwindle.refused.shoot", WayBack.key())),
    USE(Component.translatable("dwindle.refused.use", WayBack.key())),
    SLEEP(Component.translatable("dwindle.refused.sleep", WayBack.key()));

    /** Items that are refused whatever they are: a pack's boats and building tools. */
    public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, Dwindle.id("not_while_tiny"));
    /** Blocks a tiny player may take away after all: work pieces, which are set down and lifted by hand. */
    public static final TagKey<Block> LIGHT = TagKey.create(Registries.BLOCK, Dwindle.id("light_enough"));

    /** Ticks between two signs to one player, and those a button is held on a block before it counts as digging. */
    private static final int BETWEEN = 30;
    private static final int HELD = 6;

    // one for each side: to the game a player's two bodies on one computer are the same
    private static final Map<Player, Integer> TOLD = new WeakHashMap<>();
    private static final Map<Player, Integer> TOLD_HERE = new WeakHashMap<>();
    /** On the player's own computer: the last tick a block was dug at, and since when without a pause. */
    private static int dug;
    private static int since;

    /** What a suite mod asked for by name for this player: the game's own question about it, right after, is the same work. */
    private record Asked(BlockPos at, long tick) { }

    private static final Map<ServerPlayer, Asked> ASKED = new WeakHashMap<>();

    private final Component says;

    Refused(final Component says) {
        this.says = says;
    }

    public Component says() {
        return says;
    }

    /** The sign: words over the hotbar and a dull knock, at most one in a while. On whichever side this is, to them alone. */
    public void tell(final Player player) {
        tell(player, says);
    }

    /** The same sign with other words. Gives back whether it was seen: soon after another it isn't. */
    public static boolean tell(final Player player, final Component says) {
        final Map<Player, Integer> told = player.level().isClientSide ? TOLD_HERE : TOLD;
        final Integer last = told.get(player);
        if (last != null && player.tickCount >= last && player.tickCount - last < BETWEEN) return false;
        told.put(player, player.tickCount);
        player.displayClientMessage(says, true);
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.4f, 0.7f);
        return true;
    }

    public static void register(final IEventBus game) {
        game.addListener(EventPriority.LOWEST, PlayerEvent.BreakSpeed.class, e -> {
            if (SmallBodies.tiny(e.getEntity())) e.setNewSpeed(0);
        });
        game.addListener(EventPriority.LOWEST, PlayerInteractEvent.LeftClickBlock.class, Refused::digs);
        game.addListener(EventPriority.LOWEST, UseItemOnBlockEvent.class, Refused::usesOn);
        game.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickItem.class, e -> {
            final Refused why = SmallBodies.tiny(e.getEntity()) && !pulls(e.getEntity(), e.getItemStack()) ? of(e.getItemStack(), false) : null;
            if (why == null) return;
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            if (!e.getLevel().isClientSide) why.tell(e.getEntity());
        });
        game.addListener(BlockEvent.BlockToolModificationEvent.class, e -> {
            final Player player = e.getPlayer();
            if (player == null || !SmallBodies.tiny(player)) return;
            e.setCanceled(true);
            if (!e.isSimulated() && !player.level().isClientSide) DIG.tell(player);
        });
        game.addListener(CanPlayerSleepEvent.class, e -> {
            if (!SmallBodies.tiny(e.getEntity())) return;
            e.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM); // which has no words of its own
            SLEEP.tell(e.getEntity());
        });
    }

    /** A rocket lit on open wings isn't thrown: it pulls them on. */
    private static boolean pulls(final Player player, final ItemStack with) {
        return player.isFallFlying() && with.getItem() instanceof FireworkRocketItem;
    }

    /** Why this item can't be used, on a block or for itself; null when it can. */
    @Nullable
    static Refused of(final ItemStack stack, final boolean onBlock) {
        final Item item = stack.getItem();
        if (stack.is(ITEMS)) return USE;
        if (item instanceof ProjectileWeaponItem || item instanceof FishingRodItem || item instanceof EnderpearlItem || item instanceof EnderEyeItem
                || item instanceof ProjectileItem && !(item instanceof ArrowItem)) return SHOOT;
        // a lily pad is laid from afar, past the use on a block
        if (item instanceof PlaceOnWaterBlockItem || item instanceof BucketItem || item instanceof BoatItem || item instanceof MinecartItem || item instanceof HangingEntityItem
                || item instanceof ArmorStandItem || item instanceof EndCrystalItem) return PLACE;
        if (onBlock && item instanceof FlintAndSteelItem) return USE;
        return onBlock && item instanceof BlockItem ? PLACE : null;
    }

    /** What a block does at a click that ends in a blast, by nobody's hand to the game: a bed or an anchor in the wrong world, and TNT lit. */
    @Nullable
    private static Refused setsOff(final UseItemOnBlockEvent e) {
        final BlockState on = e.getLevel().getBlockState(e.getPos());
        if (on.getBlock() instanceof BedBlock) return BedBlock.canSetSpawn(e.getLevel()) ? null : SLEEP;
        if (on.getBlock() instanceof RespawnAnchorBlock) return RespawnAnchorBlock.canSetSpawn(e.getLevel()) || on.getValue(RespawnAnchorBlock.CHARGE) == 0 ? null : USE;
        final Item with = e.getItemStack().getItem();
        return on.getBlock() instanceof TntBlock && (with instanceof FlintAndSteelItem || with instanceof FireChargeItem) ? USE : null;
    }

    /** An item's own use on a block. What the block does with it came before, and so did a mod's work that begins there. */
    private static void usesOn(final UseItemOnBlockEvent e) {
        final Player player = e.getPlayer();
        if (player == null || !SmallBodies.tiny(player)) return;
        final Refused blast = e.getUsePhase() == UseItemOnBlockEvent.UsePhase.BLOCK ? setsOff(e) : null;
        if (blast != null) {
            e.cancelWithResult(ItemInteractionResult.FAIL);
            if (!e.getLevel().isClientSide) blast.tell(player);
            return;
        }
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK && !e.getItemStack().is(ITEMS)) return;
        final Refused why = of(e.getItemStack(), true);
        if (why == null) return;
        // a berry or a carrot is also eaten: that use comes after this one
        final boolean eaten = e.getItemStack().has(DataComponents.FOOD);
        e.cancelWithResult(eaten ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.FAIL);
        if (!eaten && !e.getLevel().isClientSide) why.tell(player);
    }

    /**
     * Digging. In survival it goes on without end, by the speed above: a click alone may be a block's own doing, such as a stroke on an
     * anvil, so the sign comes when the button is held. In creative the first click breaks, so there the click is refused.
     */
    private static void digs(final PlayerInteractEvent.LeftClickBlock e) {
        final Player player = e.getEntity();
        if (!SmallBodies.tiny(player)) return;
        // one of the tiny blocks in it comes off, or one pixel, never all of it
        final BlockState at = e.getLevel().getBlockState(e.getPos());
        final boolean tiny = at.is(TinyBlockEntity.BLOCK.get()) || Kinds.carved(e.getLevel(), e.getPos(), at);
        if (player.isCreative()) {
            if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            e.setCanceled(true);
            if (!e.getLevel().isClientSide && !tiny) DIG.tell(player);
        } else if (!tiny && e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD) {
            if (player.tickCount - dug > 1 || player.tickCount < dug) since = player.tickCount;
            dug = player.tickCount;
            if (dug - since >= HELD) DIG.tell(player);
        }
    }

    /**
     * Heddle's question for every block that a player breaks or places, whoever does it in their name: the last word, for mods that go
     * past the clicks. What the suite asked for itself is work, and stays allowed.
     */
    public static Verdict touches(final TouchQuery q) {
        final ServerPlayer player = q.player().orElse(null);
        if (player == null || !SmallBodies.tiny(player)) return Verdict.yes();
        final long now = q.level().getGameTime();
        if (q.origin() == TouchOrigin.SUITE) {
            ASKED.put(player, new Asked(q.pos(), now));
            return Verdict.yes();
        }
        final Asked asked = ASKED.get(player);
        if (asked != null && asked.tick() == now && asked.at().equals(q.pos())) return Verdict.yes();
        if (q.kind() == TouchKind.BREAK) return q.level().getBlockState(q.pos()).is(LIGHT) ? Verdict.yes() : Verdict.no(DIG.says());
        if (q.kind() != TouchKind.PLACE || !q.asker().equals(GameCauses.PLACE)) return Verdict.yes();
        // what comes from the hand as itself is placed; a pile or a work piece begun with it is work
        final Block block = q.placing().map(s -> s.getBlock()).orElse(null);
        return block != null && (holds(player.getMainHandItem(), block) || holds(player.getOffhandItem(), block)) ? Verdict.no(PLACE.says()) : Verdict.yes();
    }

    private static boolean holds(final ItemStack stack, final Block block) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() == block;
    }

    /** What was begun before they shrank ends: a drawn bow, a line in the water. */
    public static void letGo(final ServerPlayer player) {
        if (player.isUsingItem() && of(player.getUseItem(), false) != null) player.stopUsingItem();
        if (player.fishing != null) player.fishing.discard();
    }
}
