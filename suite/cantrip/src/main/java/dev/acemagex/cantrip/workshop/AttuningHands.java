package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.WornCurios;
import dev.acemagex.cantrip.station.Stations;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * An attuning stone: a click with the player's own staff fills it, and another is held to it until it is theirs. The main hand
 * decides; with that empty, their own staff in the off hand is filled.
 */
public final class AttuningHands implements SurfaceOwner {

    /** Ticks another staff is held to the stone, so that nobody changes staves by accident. */
    static final int ATTUNE_TICKS = 20;

    /** What a press comes to: whose staff is held there. */
    private enum Act { FILL, ATTUNE }

    private final AttuningEntity here;
    /** What each player held there as their press began: the hold is for that staff and no other. */
    private final Map<UUID, ItemStack> began = new HashMap<>();

    AttuningHands(final AttuningEntity here) {
        this.here = here;
    }

    private static boolean own(final ServerPlayer player, final ItemStack stack) {
        final Optional<UUID> mine = CantripItems.CASTER.get(player).staff();
        return StandEntity.isStaff(stack) && mine.isPresent() && StandEntity.data(stack).id().equals(mine);
    }

    /** The staff that is held to the stone; empty for none. */
    private static ItemStack held(final ServerPlayer player) {
        final ItemStack main = player.getMainHandItem();
        if (StandEntity.isStaff(main)) return main;
        return main.isEmpty() && own(player, player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    private static Optional<Act> act(final ServerPlayer player) {
        final ItemStack staff = held(player);
        return staff.isEmpty() ? Optional.empty() : Optional.of(own(player, staff) ? Act.FILL : Act.ATTUNE);
    }

    // ---- a press -------------------------------------------------------------------------------------------------------------

    @Override
    public Answer mayUse(final Use use) {
        final Optional<Act> act = act(use.player());
        if (act.isEmpty()) return Answer.NO;
        final Answer door = here.mayTouch(use.player(), TouchKind.INTERACT);
        if (!door.yes()) return door;
        return StandEntity.data(held(use.player())).readable() ? Answer.YES : Answer.no(Component.translatable("cantrip.staff.newer"));
    }

    @Override
    public Hold hold(final Use use) {
        return act(use.player()).equals(Optional.of(Act.ATTUNE)) ? Hold.of(ATTUNE_TICKS) : Hold.NONE;
    }

    @Override
    public void used(final Use use) {
        final ServerPlayer player = use.player();
        final Optional<Act> act = act(player);
        if (use.phase() == Use.Phase.PRESS) began.put(player.getUUID(), held(player).copy());
        final ItemStack first = use.phase() == Use.Phase.END ? began.remove(player.getUUID()) : began.get(player.getUUID());
        if (use.phase() == Use.Phase.PRESS && act.equals(Optional.of(Act.FILL)) && Stations.refill(player)) here.sound(SoundEvents.AMETHYST_BLOCK_CHIME);
        if (use.phase() != Use.Phase.HELD || !act.equals(Optional.of(Act.ATTUNE))) return;
        if (first == null || !ItemStack.matches(first, held(player))) return;
        Cantrip.staves().write(player);                                                       // the staff before keeps what was spent of it this tick
        if (CantripItems.attune(player, held(player))) here.sound(SoundEvents.BEACON_POWER_SELECT);
    }

    // ---- a look --------------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        final ItemStack staff = held(player);
        final List<Component> out = new ArrayList<>();
        if (staff.isEmpty()) {
            out.add(here.getBlockState().getBlock().getName());
            out.add(Component.translatable("cantrip.workshop.hold_a_staff").withStyle(ChatFormatting.GRAY));
        } else if (!StandEntity.data(staff).readable()) {
            return Look.words(staff.getHoverName(), Component.translatable("cantrip.staff.newer").withStyle(ChatFormatting.RED));
        } else if (own(player, staff)) {
            Cantrip.staves().look(player);
            final int spent = Stations.spent(Cantrip.staves().of(player.getUUID()));
            out.add(Component.translatable("cantrip.workshop.yours", staff.getHoverName()));
            out.add(Component.translatable(spent > 0 ? "cantrip.workshop.fill" : "cantrip.workshop.full").withStyle(ChatFormatting.GRAY));
        } else {
            out.add(staff.getHoverName());
            out.add(Component.translatable("cantrip.workshop.hold_to_attune").withStyle(ChatFormatting.GRAY));
            present(player).ifPresent(out::add);
        }
        if (out.size() < Look.MAX_WORDS) alone(player).ifPresent(out::add);
        return new Look(out, ItemStack.EMPTY);
    }

    /** Their staff now, by its name only if they carry it: the game keeps which one it is, not where it lies. */
    private static Optional<Component> present(final ServerPlayer player) {
        final Optional<UUID> mine = CantripItems.CASTER.get(player).staff();
        if (mine.isEmpty()) return Optional.empty();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            final ItemStack s = player.getInventory().getItem(i);
            if (own(player, s)) return Optional.of(Component.translatable("cantrip.workshop.yours_now", s.getHoverName()));
        }
        return Optional.of(Component.translatable("cantrip.workshop.yours_elsewhere"));
    }

    /** The first worn thing that does nothing, since the other half of its effect isn't worn. */
    private static Optional<Component> alone(final ServerPlayer player) {
        Cantrip.staves().look(player);
        final WornCurios worn = Cantrip.staves().wornBy(player.getUUID());
        return Curios.worn(Cantrip.definitions(), new Loadout(0, Optional.empty(), Optional.empty(), Optional.empty(), List.of(), worn.sources(), worn.results())).stream()
                .filter(w -> !w.whole()).findFirst().map(w -> Component.literal("! ").append(Words.worn(w)).withStyle(ChatFormatting.YELLOW));
    }
}
