package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.WornCurios;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** One player at one workstation, on the server: what they chose to cut, and what they were last shown. Others at the same one have
 *  theirs. */
final class StationSession {

    final ServerPlayer player;
    final StationEntity station;
    private Optional<ResourceLocation> choice = Optional.empty();

    /** All that the view is worked out from; with the same of everything there is nothing to work out. Stacks by what they are. */
    private record Seen(Optional<StaffData> bench, Optional<StaffData> compare, GemStack considered, Optional<UUID> attuned, WornCurios worn, long generation) { }

    private Seen seen;
    private StationView sent;

    StationSession(final ServerPlayer player, final StationEntity station) {
        this.player = player;
        this.station = station;
    }

    /** The gem in the cut slot: the raw one cut into what was chosen, while that is still one of its cuts and still known. */
    ItemStack cut() {
        if (choice.isEmpty() || !CantripItems.CASTER.get(player).known().contains(choice.get())) return ItemStack.EMPTY;
        return Cutting.cut(Cantrip.definitions(), station.stacks().getItem(StationEntity.RAW), choice.get());
    }

    void choose(final Optional<ResourceLocation> spell) {
        choice = spell;
        if (cut().isEmpty()) choice = Optional.empty();
    }

    private static Optional<StaffData> staff(final ItemStack stack) {
        return stack.getItem() instanceof StaffItem ? Optional.of(stack.getOrDefault(CantripItems.STAFF.get(), StaffData.BARE)) : Optional.empty();
    }

    /** What to send now, if anything has changed. */
    Optional<StationView> look(final AbstractContainerMenu menu) {
        final ItemStack carried = menu.getCarried();
        final GemStack gem = GemStack.of(CantripItems.spellOf(carried).isPresent() ? carried : cut());
        Cantrip.staves().look(player);
        final Seen now = new Seen(staff(station.stacks().getItem(StationEntity.BENCH)), staff(station.stacks().getItem(StationEntity.COMPARE)), gem, CantripItems.CASTER.get(player).staff(),
                Cantrip.staves().wornBy(player.getUUID()), Cantrip.definitions().generation());
        if (now.equals(seen)) return Optional.empty();
        seen = now;
        final StationView v = view(menu.containerId, now);
        if (v.equals(sent)) return Optional.empty();
        sent = v;
        return Optional.of(v);
    }

    private StationView view(final int container, final Seen s) {
        final Definitions defs = Cantrip.definitions();
        return new StationView(container, s.bench().map(d -> Readings.staff(player, d, s.attuned())), s.compare().map(d -> Readings.staff(player, d, s.attuned())),
                s.bench().filter(StaffData::readable).flatMap(d -> CantripItems.spellOf(s.considered().stack()).map(x -> Readings.considered(player, d, s.considered(), x))),
                Curios.worn(defs, new Loadout(0, Optional.empty(), Optional.empty(), Optional.empty(), List.of(), s.worn().sources(), s.worn().results())));
    }
}
