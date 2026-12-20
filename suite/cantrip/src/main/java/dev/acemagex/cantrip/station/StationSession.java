package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.Reach;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.WornCurios;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
        return new StationView(container, s.bench().map(d -> staff(d, s.attuned())), s.compare().map(d -> staff(d, s.attuned())),
                s.bench().filter(StaffData::readable).flatMap(d -> CantripItems.spellOf(s.considered().stack()).map(x -> considered(d, s.considered(), x))),
                Curios.worn(defs, new Loadout(0, Optional.empty(), Optional.empty(), Optional.empty(), List.of(), s.worn().sources(), s.worn().results())));
    }

    private List<Optional<ResolvedSpell>> resolved(final StaffData d, final Loadout l) {
        final Battle battle = Cantrip.worlds().at(player.serverLevel()).battle();
        final List<Optional<ResolvedSpell>> out = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) out.add(d.readable() ? battle.previewed(player.getUUID(), l, i) : Optional.empty());
        return out;
    }

    private StationView.Staff staff(final StaffData d, final Optional<UUID> attuned) {
        final Loadout l = Cantrip.staves().preview(player, d);
        final List<Optional<ResolvedSpell>> faces = resolved(d, l);
        final List<StationView.Face> shown = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResourceLocation> spell = CantripItems.spellOf(d.faces().get(i).gem().stack());
            final Optional<ResourceLocation> glyph = d.faces().get(i).glyph();
            shown.add(faces.get(i).map(r -> new StationView.Face(Optional.of(r.spell()), glyph, r.design(), r.tags(), r.damageTypes(), r.stats()))
                    .orElseGet(() -> new StationView.Face(spell, glyph, ResolvedSpell.Design.NO_GLYPH, List.of(), List.of(), Map.of())));
        }
        return new StationView.Staff(d.id().isPresent() && d.id().equals(attuned), d.frame(), d.wood(), d.enchantment(), shown,
                Reach.of(Cantrip.definitions(), l, faces).stream().map(StationSession::reached).toList());
    }

    private static StationView.Reached reached(final Reach r) {
        return new StationView.Reached(r.wood(), r.bonus().scope(), Optional.ofNullable(r.bonus().key()), r.bonus().stat(), number(r.bonus().percent()), number(r.bonus().flat()),
                !r.bonus().percent().constant() || !r.bonus().flat().constant(), r.faces());
    }

    private static double number(final Amount a) {
        return a instanceof Amount.Const c ? c.value() : 0;
    }

    /** What this gem would be on each face, in place of what is there. */
    private StationView.Considered considered(final StaffData d, final GemStack gem, final ResourceLocation spell) {
        final Battle battle = Cantrip.worlds().at(player.serverLevel()).battle();
        final List<StationView.If> out = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) {
            boolean elsewhere = false;
            for (int o = 0; o < Loadout.FACES; o++) elsewhere |= o != i && CantripItems.spellOf(d.faces().get(o).gem().stack()).filter(spell::equals).isPresent();
            final Optional<ResolvedSpell> r = elsewhere ? Optional.empty()
                    : battle.previewed(player.getUUID(), Cantrip.staves().preview(player, d.withFace(i, d.faces().get(i).withGem(gem))), i);
            out.add(r.map(x -> new StationView.If(switch (x.design()) {
                case DESIGNED -> StationView.Would.WORKS;
                case NOTHING_DESIGNED -> StationView.Would.SLEEPS;
                case NO_GLYPH -> StationView.Would.PLAIN;
            }, x.stats())).orElseGet(() -> new StationView.If(StationView.Would.ELSEWHERE, Map.of())));
        }
        return new StationView.Considered(spell, out);
    }
}
