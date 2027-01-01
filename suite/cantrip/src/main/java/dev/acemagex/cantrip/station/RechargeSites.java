package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.PickButton;
import java.util.OptionalInt;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The filling of a staff at a recharge site [contract 2.7]: a block of a pack's tag, used with one's own staff in a hand. */
public final class RechargeSites {

    private RechargeSites() {
    }

    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, Cantrip.id("recharge_sites"));

    public static void register(final IEventBus bus) {
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, RechargeSites::site);
    }

    private static boolean claimed(final Player player) {
        return HeddleApi.inputClaims().under(player, PickButton.USE).filter(c -> c.outranks(InputClaims.SPELL_BAND)).isPresent();
    }

    /** Whether the player's own staff is in either hand: asked on both sides. */
    private static boolean inHand(final Player player) {
        final var mine = CantripItems.CASTER.get(player).staff();
        if (mine.isEmpty()) return false;
        for (final InteractionHand h : InteractionHand.values()) {
            final StaffData d = player.getItemInHand(h).get(CantripItems.STAFF.get());
            if (d != null && d.id().equals(mine)) return true;
        }
        return false;
    }

    /** The click is used up on both sides, or the staff would cast at the block as well. */
    private static void site(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        if (!e.getLevel().getBlockState(e.getPos()).is(TAG) || player.isSecondaryUseActive() || player.isSpectator() || !inHand(player) || claimed(player)) return;
        if (player instanceof ServerPlayer p && e.getHand() == InteractionHand.MAIN_HAND && refill(p)) p.displayClientMessage(Component.translatable("cantrip.filled"), true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        e.setCanceled(true);
    }

    public static int spent(final ChargeBook book) {
        return book.state().values().stream().mapToInt(ChargeBook.SpellState::spent).sum();
    }

    /** Fills the player's own staff as every recharge site does; whether anything was spent of it. */
    public static boolean refill(final ServerPlayer p) {
        Cantrip.staves().look(p);
        final int before = spent(Cantrip.staves().of(p.getUUID()));
        Cantrip.worlds().at(p.serverLevel()).battle().restore(p.getUUID(), Battle.Avenue.SITE, ChargeSelector.ALL, OptionalInt.empty());
        Cantrip.staves().write(p);
        return spent(Cantrip.staves().of(p.getUUID())) < before;
    }
}
