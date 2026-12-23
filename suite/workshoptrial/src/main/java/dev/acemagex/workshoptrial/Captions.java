package dev.acemagex.workshoptrial;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.station.Cutting;
import dev.acemagex.cantrip.station.Words;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The caption of each part, for what this player holds: at most three lines. Made on the server, which alone can work a spell out. */
final class Captions {

    private static final int MOST_STATS = 4;
    /** The sockets by the side they sit on, in the staff's order. */
    static final String[] SIDES = {"North", "East", "South", "West"};

    private Captions() {
    }

    private static MutableComponent text(final String s) {
        return Component.literal(s);
    }

    private static Component hint(final String s) {
        return text(s).withStyle(ChatFormatting.GRAY);
    }

    static List<Component> of(final ServerPlayer p, final TrialEntity be, final String part) {
        return switch (be.kind()) {
            case STAND -> part.equals("shaft") ? shaft(p, be) : socket(p, be, WorkshopTrial.number(part, 'g'));
            case CUTTER -> part.equals("raw") ? raw(p, be) : part.equals("tray") ? tray(p, be) : cut(p, be, WorkshopTrial.number(part, 'c'));
            case STONE -> stone(p);
        };
    }

    // ---- the stand ----------------------------------------------------------------------------------------------------------

    private static List<Component> shaft(final ServerPlayer p, final TrialEntity be) {
        final ItemStack hand = p.getMainHandItem();
        if (be.stack().isEmpty()) return List.of(text("Staff stand"), hint(WorkshopTrial.isStaff(hand) ? "Click to set your staff down" : "Empty"));
        final StaffData d = WorkshopTrial.staff(be.stack());
        final MutableComponent made = d.frame().map(f -> Words.name("frame", f)).orElse(text("No frame"));
        d.wood().ifPresent(w -> made.append(", ").append(Words.name("wood", w)));
        return List.of(be.stack().getHoverName().copy().append(WorkshopTrial.mine(p, be.stack()) ? " (yours)" : " (not yours)"), made,
                hint(WorkshopTrial.isStaff(hand) ? "Click to trade it for the one in your hand" : hand.isEmpty() ? "Click to take it" : "Empty your hand to take it"));
    }

    private static List<Component> socket(final ServerPlayer p, final TrialEntity be, final int i) {
        if (i < 0 || i > 3 || !WorkshopTrial.isStaff(be.stack())) return List.of();
        final ItemStack hand = p.getMainHandItem();
        final StaffData d = WorkshopTrial.staff(be.stack());
        final Optional<ResolvedSpell> now = resolved(p, d, i);
        final Optional<ResourceLocation> tried = CantripItems.spellOf(hand);
        if (tried.isPresent()) return tried(p, d, i, hand, tried.get(), now);

        final List<Component> out = new ArrayList<>();
        final Optional<ResourceLocation> spell = CantripItems.spellOf(d.faces().get(i).gem().stack());
        out.add(text(SIDES[i] + " face: ").append(spell.map(s -> Words.name("spell", s)).orElse(text("no gem"))).append(glyph(d, i)));
        if (now.isPresent()) out.add(state(now.get()));
        else if (d.faces().get(i).glyph().isPresent()) out.add(hint("The glyph waits for a gem"));
        if (WorkshopTrial.isStaff(hand)) {
            final Optional<ResolvedSpell> other = resolved(p, WorkshopTrial.staff(hand), i);
            now.ifPresent(r -> out.add(stats(r, other, "than yours in hand")));
        } else {
            now.ifPresent(r -> out.add(stats(r, Optional.empty(), "")));
        }
        return out;
    }

    /** What this face would be with the gem in hand. */
    private static List<Component> tried(final ServerPlayer p, final StaffData d, final int i, final ItemStack gem, final ResourceLocation spell, final Optional<ResolvedSpell> now) {
        final MutableComponent title = text(SIDES[i] + " face with ").append(Words.name("spell", spell)).append(glyph(d, i));
        if (elsewhere(d, i, spell)) return List.of(title, text("✖ This spell is already on the staff").withStyle(ChatFormatting.RED));
        final Optional<ResolvedSpell> then = resolved(p, d.withFace(i, d.faces().get(i).withGem(GemStack.of(gem))), i);
        return then.<List<Component>>map(r -> List.of(title, state(r), stats(r, now, "than now"))).orElseGet(() -> List.of(title, hint("Nothing is known of it")));
    }

    private static Component glyph(final StaffData d, final int i) {
        return d.faces().get(i).glyph().<Component>map(g -> text(" + ").append(Words.name("glyph", g))).orElse(text(" (no glyph)"));
    }

    private static boolean elsewhere(final StaffData d, final int i, final ResourceLocation spell) {
        for (int o = 0; o < 4; o++) if (o != i && CantripItems.spellOf(d.faces().get(o).gem().stack()).filter(spell::equals).isPresent()) return true;
        return false;
    }

    static Optional<ResolvedSpell> resolved(final ServerPlayer p, final StaffData d, final int i) {
        if (!d.readable()) return Optional.empty();
        return Cantrip.worlds().at(p.serverLevel()).battle().previewed(p.getUUID(), Cantrip.staves().preview(p, d), i);
    }

    /** A mark, a word and a colour: never the colour alone. */
    private static Component state(final ResolvedSpell r) {
        return switch (r.design()) {
            case DESIGNED -> text("✔ The glyph works with it").withStyle(ChatFormatting.GREEN);
            case NOTHING_DESIGNED -> text("○ The glyph sleeps with it").withStyle(ChatFormatting.YELLOW);
            case NO_GLYPH -> text("– Plain: no glyph here").withStyle(ChatFormatting.GRAY);
        };
    }

    private static String plain(final BigDecimal n) {
        return n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString();
    }

    /** "damage 7 (+2), range 12": the first few numbers, each with its difference from the other's, changed ones first. */
    private static Component stats(final ResolvedSpell r, final Optional<ResolvedSpell> other, final String than) {
        final Map<ResourceLocation, BigDecimal> theirs = other.map(ResolvedSpell::stats).orElse(Map.of());
        final List<Map.Entry<ResourceLocation, BigDecimal>> all = new ArrayList<>(new TreeMap<>(r.stats()).entrySet());
        all.sort(java.util.Comparator.comparing(e -> !theirs.containsKey(e.getKey()) || theirs.get(e.getKey()).compareTo(e.getValue()) == 0));
        final MutableComponent out = text("");
        boolean differs = false;
        for (int i = 0; i < Math.min(MOST_STATS, all.size()); i++) {
            final ResourceLocation id = all.get(i).getKey();
            final BigDecimal n = all.get(i).getValue();
            if (i > 0) out.append(", ");
            out.append(Words.stat(id)).append(" " + plain(n));
            final BigDecimal d = theirs.containsKey(id) ? n.subtract(theirs.get(id)) : BigDecimal.ZERO;
            if (d.signum() == 0) continue;
            differs = true;
            out.append(text(" (" + (d.signum() > 0 ? "+" : "") + plain(d) + ")").withStyle(ChatFormatting.AQUA));
        }
        return differs ? out.append(" " + than) : out;
    }

    // ---- the cutting block --------------------------------------------------------------------------------------------------

    private static List<Component> raw(final ServerPlayer p, final TrialEntity be) {
        if (be.stack().isEmpty()) {
            final boolean fits = Cutting.type(Cantrip.definitions(), p.getMainHandItem()).isPresent();
            return List.of(text("Cutting block"), hint(fits ? "Click to set the raw gems down" : "Click with raw gems"));
        }
        final Set<ResourceLocation> known = CantripItems.CASTER.get(p).known();
        final long mine = be.cuts().stream().filter(c -> CantripItems.spellOf(c).filter(known::contains).isPresent()).count();
        return List.of(text(be.stack().getCount() + " ").append(be.stack().getHoverName()), text(mine + " cuts known, " + (be.cuts().size() - mine) + " not found yet"),
                hint(p.getMainHandItem().isEmpty() ? "Click to take them back" : "Hold a cut above to make it"));
    }

    private static List<Component> tray(final ServerPlayer p, final TrialEntity be) {
        if (be.tray().isEmpty()) return List.of();
        return List.of(text(be.tray().getCount() + " ").append(CantripItems.spellOf(be.tray()).map(s -> Words.name("spell", s)).orElse(text("cut gem"))), hint(p.getMainHandItem().isEmpty() ? "Click to take it" : "Empty your hand to take it"));
    }

    private static List<Component> cut(final ServerPlayer p, final TrialEntity be, final int c) {
        if (c < 0 || c >= be.cuts().size()) return List.of();
        final ItemStack gem = be.cuts().get(c);
        final ResourceLocation spell = CantripItems.spellOf(gem).orElse(null);
        if (spell == null || !CantripItems.CASTER.get(p).known().contains(spell)) return List.of();
        final ItemStack staff = WorkshopTrial.isStaff(p.getMainHandItem()) ? p.getMainHandItem() : p.getOffhandItem();
        final Component fits;
        if (WorkshopTrial.isStaff(staff)) {
            final StaffData d = WorkshopTrial.staff(staff);
            final List<String> works = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                if (elsewhere(d, i, spell)) continue;
                if (resolved(p, d.withFace(i, d.faces().get(i).withGem(GemStack.of(gem))), i).filter(r -> r.design() == ResolvedSpell.Design.DESIGNED).isPresent()) works.add(SIDES[i].toLowerCase(java.util.Locale.ROOT));
            }
            fits = works.isEmpty() ? text("✖ Works with no glyph on your staff").withStyle(ChatFormatting.YELLOW) : text("✔ Works on your staff: " + String.join(", ", works)).withStyle(ChatFormatting.GREEN);
        } else {
            fits = hint("Hold your staff to see where it would work");
        }
        return List.of(Words.name("spell", spell), fits, WorkshopTrial.trayTakes(be, gem) ? hint("Hold to cut. A cut is final") : text("✖ Clear the tray first").withStyle(ChatFormatting.RED));
    }

    // ---- the attuning stone -------------------------------------------------------------------------------------------------

    private static List<Component> stone(final ServerPlayer p) {
        final ItemStack s = WorkshopTrial.atStone(p);
        if (s.isEmpty()) return List.of(text("Attuning stone"), hint("Bring a staff in your hand"));
        if (WorkshopTrial.mine(p, s)) return List.of(text("✔ This staff is yours").withStyle(ChatFormatting.GREEN), hint("Click to recharge it"));
        return List.of(text("This staff is not yours"), CantripItems.CASTER.get(p).staff().isEmpty() ? hint("You have none yet") : hint(carried(p) ? "Yours is with you" : "Yours is elsewhere"),
                hint("Hold to make it yours"));
    }

    private static boolean carried(final ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (WorkshopTrial.mine(p, p.getInventory().getItem(i))) return true;
        return false;
    }
}
