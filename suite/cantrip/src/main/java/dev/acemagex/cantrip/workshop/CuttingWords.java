package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.StationView.Would;
import dev.acemagex.cantrip.station.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** What the cutting block says of each part and each mark, in at most three lines. Works out nothing itself. */
final class CuttingWords {

    private CuttingWords() {
    }

    private static MutableComponent hint(final String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    // ---- what lies on it -----------------------------------------------------------------------------------------------------

    static List<Component> empty(final Component block, final boolean gemInHand) {
        return List.of(block, hint(gemInHand ? "cantrip.workshop.lay_raw" : "cantrip.workshop.no_raw"));
    }

    /** @param act what a click does, by the end of its key: {@code take_raw}, {@code add_raw} or {@code trade_raw}; nothing if it does nothing */
    static List<Component> raw(final Component name, final int count, final int known, final int of, final Optional<String> act) {
        final List<Component> out = new ArrayList<>();
        out.add(Component.translatable("cantrip.workshop.many", count, name));
        out.add(Component.translatable("cantrip.known", known, of));
        act.ifPresent(a -> out.add(hint("cantrip.workshop." + a)));
        return out;
    }

    static List<Component> tray(final Component name, final int count) {
        return count == 0 ? List.of(hint("cantrip.workshop.no_cut")) : List.of(Component.translatable("cantrip.workshop.many", count, name), hint("cantrip.workshop.take_cut"));
    }

    // ---- the arc -------------------------------------------------------------------------------------------------------------

    static List<Component> unknown(final int count) {
        return List.of(Component.translatable("cantrip.codex.unknown", count).withStyle(ChatFormatting.GRAY));
    }

    static List<Component> page(final int now, final int of) {
        return List.of(Component.translatable("cantrip.workshop.page", now + 1, of));
    }

    /**
     * @param staff what the cut would be on the staff that is read, if one is
     * @param shut  faces of that staff with a gem the game can't read, which nothing replaces
     * @param hand  whether that staff is in the reader's hand, not on the marked stand
     * @param no    why it can't be cut now
     */
    static List<Component> cut(final ResourceLocation spell, final Optional<StationView.Considered> staff, final Set<Integer> shut, final boolean hand, final Optional<Component> no) {
        final List<Component> out = new ArrayList<>();
        out.add(Words.name("spell", spell));
        staff.ifPresent(s -> out.add(on(s, shut, hand)));
        out.add(no.<Component>map(why -> Component.literal("✖ ").append(why).withStyle(ChatFormatting.RED)).orElseGet(() -> hint("cantrip.workshop.hold_to_cut")));
        return out;
    }

    /** Which faces of a staff a cut would work on: a cut is final, so this is said before it. */
    private static Component on(final StationView.Considered staff, final Set<Integer> shut, final boolean hand) {
        final List<Component> works = new ArrayList<>();
        int own = -1;
        for (int i = 0; i < staff.faces().size(); i++) {
            if (staff.faces().get(i).would() == Would.WORKS && !shut.contains(i)) works.add(Component.literal(String.valueOf(i + 1)));
            // The face that has the spell is the only one that is not refused for it.
            if (staff.faces().get(i).would() != Would.ELSEWHERE && staff.faces().stream().filter(f -> f.would() == Would.ELSEWHERE).count() == staff.faces().size() - 1) own = i;
        }
        if (own >= 0) return Component.literal("– ").append(Component.translatable(hand ? "cantrip.workshop.has_it_hand" : "cantrip.workshop.has_it_stand", own + 1)).withStyle(ChatFormatting.GRAY);
        if (works.isEmpty()) return Component.literal("○ ").append(Component.translatable(hand ? "cantrip.workshop.works_nowhere_hand" : "cantrip.workshop.works_nowhere_stand")).withStyle(ChatFormatting.YELLOW);
        return Component.literal("✔ ").append(Component.translatable(hand ? "cantrip.workshop.works_on_hand" : "cantrip.workshop.works_on_stand", Words.joined(works, ", "))).withStyle(ChatFormatting.GREEN);
    }
}
