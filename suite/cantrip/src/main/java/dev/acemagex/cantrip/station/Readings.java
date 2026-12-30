package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.Reach;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What a staff that a player does not bear would come to for them, worked out by the same code that casts. Server only. */
public final class Readings {

    private Readings() {
    }

    private static List<Optional<ResolvedSpell>> resolved(final ServerPlayer player, final StaffData d, final Loadout l) {
        final Battle battle = Cantrip.worlds().at(player.serverLevel()).battle();
        final List<Optional<ResolvedSpell>> out = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) out.add(d.readable() ? battle.previewed(player.getUUID(), l, i) : Optional.empty());
        return out;
    }

    /** @param attuned the staff that is theirs, if they have one */
    public static StationView.Staff staff(final ServerPlayer player, final StaffData d, final Optional<UUID> attuned) {
        final Loadout l = Cantrip.staves().preview(player, d);
        final List<Optional<ResolvedSpell>> faces = resolved(player, d, l);
        final List<StationView.Face> shown = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResourceLocation> spell = CantripItems.spellOf(d.faces().get(i).gem().stack());
            final Optional<ResourceLocation> glyph = d.faces().get(i).glyph();
            shown.add(faces.get(i).map(r -> new StationView.Face(Optional.of(r.spell()), glyph, r.design(), r.tags(), r.damageTypes(), r.stats()))
                    .orElseGet(() -> new StationView.Face(spell, glyph, ResolvedSpell.Design.NO_GLYPH, List.of(), List.of(), Map.of())));
        }
        return new StationView.Staff(d.id().isPresent() && d.id().equals(attuned), d.frame(), d.wood(), d.enchantment(), shown,
                Reach.of(Cantrip.definitions(), l, faces).stream().map(Readings::reached).toList());
    }

    private static StationView.Reached reached(final Reach r) {
        return new StationView.Reached(r.wood(), r.bonus().scope(), Optional.ofNullable(r.bonus().key()), r.bonus().stat(), number(r.bonus().percent()), number(r.bonus().flat()),
                !r.bonus().percent().constant() || !r.bonus().flat().constant(), r.faces());
    }

    private static double number(final Amount a) {
        return a instanceof Amount.Const c ? c.value() : 0;
    }

    /** What this gem would be on each face, in place of what is there. */
    public static StationView.Considered considered(final ServerPlayer player, final StaffData d, final GemStack gem, final ResourceLocation spell) {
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
