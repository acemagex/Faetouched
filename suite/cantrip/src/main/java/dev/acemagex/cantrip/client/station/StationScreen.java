package dev.acemagex.cantrip.client.station;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.WornCurios;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.StationRequest;
import dev.acemagex.cantrip.station.StationRequest.Act;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.Stations;
import dev.acemagex.cantrip.station.Words;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** The workstation's screen [contract 3.8], laid out as the author chose it ("170 - A", 2026-12-16; docs/station-mockup.html). It
 *  draws what the server worked out and works out nothing of a staff itself. */
public final class StationScreen {

    /** The order stats are listed in; any other follows by its ID. */
    private static final List<ResourceLocation> ORDER = List.of(StatDef.DAMAGE, StatDef.NUM_PROJECTILES, StatDef.NUM_TARGETS, StatDef.NUM_SUMMONS, StatDef.MINION_DAMAGE, StatDef.MINION_HEALTH,
            StatDef.MINION_DURATION, StatDef.HEAL, StatDef.WARD, StatDef.RANGE, StatDef.RADIUS, StatDef.DURATION, StatDef.PULSE, StatDef.CAST_TIME, StatDef.MAX_CHARGES, StatDef.COOLDOWN,
            StatDef.RECOVERY, StatDef.SPEED, StatDef.KNOCKBACK);
    private static final int PANEL = 0xFF23272E;

    /** What the server last sent, of whatever menu. */
    private static StationView told;

    private Board board;
    private final CodexView codex = new CodexView();
    private boolean reading;
    private int face;
    private int cutsScroll;
    private int cutsMost;
    private int faceScroll;
    private int faceMost;

    private StationScreen() {
    }

    /** The server's word came in. */
    public static void told(final StationView v) {
        told = v;
    }

    public static void loggedOut() {
        told = null;
    }

    /** The root of a screen being made; the slots are put on it after this. */
    public static UIElement root() {
        final StationScreen s = new StationScreen();
        s.board = new Board(Stations.WIDTH, Stations.HEIGHT, (pen, b) -> s.draw(pen), s::wheel);
        return s.board;
    }

    /** The resources were loaded anew. */
    public static void forgetIcons() {
        Pen.forgetIcons();
    }

    /** The spellbook's. */
    public static void read() {
        CodexView.open();
    }

    private static AbstractContainerMenu menu() {
        return Minecraft.getInstance().player.containerMenu;
    }

    private static void ask(final Act act, final Optional<ResourceLocation> spell) {
        PacketDistributor.sendToServer(new StationRequest(menu().containerId, act, spell));
    }

    private int mouseX;
    private int mouseY;

    private void wheel(final double by) {
        if (reading && mouseX >= 104) {
            codex.wheel(by);
            return;
        }
        final int step = (int) (by * 12);
        if (mouseX < 104 && mouseY < 148) cutsScroll = Math.max(0, Math.min(cutsMost, cutsScroll - step));
        else if (mouseX >= 265 && mouseY < 148) faceScroll = Math.max(0, Math.min(faceMost, faceScroll - step));
    }

    private void read(final boolean on) {
        reading = on;
        // The faces' slots lie under the codex: hidden, they take no click, and keep their places in the menu.
        final List<UIElement> all = board.getChildren();
        for (int i = 0; i < Loadout.FACES; i++) if (all.get(Stations.SLOT_FACES + i) instanceof ItemSlot slot) slot.setDisplay(!on);
    }

    private void draw(final Pen pen) {
        mouseX = pen.mouseX;
        mouseY = pen.mouseY;
        final Optional<StationView> view = Optional.ofNullable(told).filter(v -> v.container() == menu().containerId);
        final Optional<StationView.Staff> bench = view.flatMap(StationView::bench);
        final Optional<StationView.Staff> compare = view.flatMap(StationView::compare);
        pen.box(0, 0, Stations.WIDTH, Stations.HEIGHT, 0xFF6B7380);
        pen.box(1, 1, Stations.WIDTH - 2, Stations.HEIGHT - 2, 0xFF2B3038);
        pen.box(5, 5, 96, 142, PANEL);
        pen.box(5, 150, 202, 81, PANEL);
        pen.box(210, 150, 169, 81, PANEL);
        pen.done();
        staves(pen, bench, compare);
        cutting(pen);
        staff(pen, bench, view.map(StationView::worn).orElse(List.of()));
        pen.button(Component.translatable("cantrip.codex"), 164, 217, 39, 12, reading, () -> read(!reading));
        if (reading) {
            codex.draw(pen, 104, 5, 275, 142);
            return;
        }
        pen.box(104, 5, 158, 142, PANEL);
        pen.box(265, 5, 114, 142, PANEL);
        pen.done();
        faces(pen, bench, compare, view.flatMap(StationView::considered));
        detail(pen, bench, compare);
    }

    // ---- left: the two staves, and cutting ----------------------------------------------------------------------------------

    private static void staves(final Pen pen, final Optional<StationView.Staff> bench, final Optional<StationView.Staff> compare) {
        pen.line(Component.translatable("cantrip.station.staves"), 9, 9, 80, Pen.HEAD);
        pen.line(Component.translatable("cantrip.station.bench"), 30, 20, 68, Pen.WHITE);
        if (bench.isPresent()) {
            if (bench.get().yours()) pen.line(Component.translatable("cantrip.station.yours"), 30, 28, 68, Pen.GOOD);
            else pen.button(Component.translatable("cantrip.station.attune"), 48, 25, 50, 11, false, () -> ask(Act.ATTUNE, Optional.empty()));
        }
        pen.line(Component.translatable("cantrip.station.compare"), 30, 41, 68, Pen.WHITE);
        if (compare.filter(StationView.Staff::yours).isPresent()) pen.line(Component.translatable("cantrip.station.yours"), 30, 49, 30, Pen.GOOD);
        if (bench.isPresent() || compare.isPresent()) pen.button(Component.translatable("cantrip.station.trade"), 64, 47, 34, 11, false, () -> ask(Act.TRADE, Optional.empty()));
        pen.box(9, 62, 88, 1, 0xFF454C58);
        pen.done();
    }

    private void cutting(final Pen pen) {
        pen.line(Component.translatable("cantrip.station.cut"), 9, 66, 88, Pen.HEAD);
        pen.line("->", 30, 81, Pen.DIM);
        pen.line(Component.translatable("cantrip.station.take"), 41, 81, 36, Pen.DIM);
        pen.box(9, 96, 88, 48, 0xFF1A1D23);
        pen.done();
        final PartsValue parts = CantripItems.sentParts();
        final ItemStack raw = slot(Stations.SLOT_RAW);
        final Optional<ResourceLocation> gem = raw.isEmpty() ? Optional.empty()
                : parts.gems().entrySet().stream().filter(e -> WornCurios.names(e.getValue().raw(), raw)).map(Map.Entry::getKey).findFirst();
        if (gem.isEmpty()) {
            pen.wrap(Component.translatable("cantrip.station.put_raw"), 12, 100, 82, Pen.DIM);
            cutsScroll = 0;
            return;
        }
        final Set<ResourceLocation> known = CantripItems.CASTER.get(Minecraft.getInstance().player).known();
        final List<ResourceLocation> cuts = parts.cuts(gem.get());
        final Optional<ResourceLocation> chosen = CantripItems.spellOf(slot(Stations.SLOT_CUT));
        cutsMost = pen.window(9, 96, 88, 48, cutsScroll, from -> {
            int y = from + 1;
            for (final ResourceLocation s : cuts) {
                if (!known.contains(s)) continue;
                pen.button(Words.name("spell", s), 10, y, 83, 11, chosen.filter(s::equals).isPresent(), () -> ask(Act.CHOOSE, Optional.of(s)));
                y += 12;
            }
            final int unknown = (int) cuts.stream().filter(s -> !known.contains(s)).count();
            return unknown == 0 ? y : pen.wrap(Component.translatable("cantrip.codex.unknown", unknown), 12, y + 2, 80, Pen.DIM);
        });
        cutsScroll = Math.min(cutsScroll, cutsMost);
    }

    private static ItemStack slot(final int i) {
        return menu().slots.size() > i ? menu().slots.get(i).getItem() : ItemStack.EMPTY;
    }

    // ---- middle: the four faces ---------------------------------------------------------------------------------------------

    private void faces(final Pen pen, final Optional<StationView.Staff> bench, final Optional<StationView.Staff> compare, final Optional<StationView.Considered> considered) {
        pen.line(Component.translatable("cantrip.station.faces"), 108, 9, 30, Pen.HEAD);
        if (bench.isEmpty()) {
            pen.wrap(Component.translatable("cantrip.station.put_staff"), 130, 70, 120, Pen.DIM);
        } else pen.line(parts(bench.get()), 138, 9, 122, Pen.DIM);
        for (int i = 0; i < Loadout.FACES; i++) {
            final int y = Stations.FACES_Y + Stations.FACE_HEIGHT * i;
            if (pen.over(Stations.FACES_X, y, 154, 31)) {
                if (face != i) faceScroll = 0;
                face = i;
            }
            if (face == i) pen.box(Stations.FACES_X, y, 154, 31, 0xFF8FA0BB);
            pen.box(Stations.FACES_X + (face == i ? 1 : 0), y + (face == i ? 1 : 0), face == i ? 152 : 154, face == i ? 29 : 31, face == i ? 0xFF353C48 : 0xFF2C323C);
        }
        pen.done();
        for (int i = 0; i < Loadout.FACES; i++) {
            final int y = Stations.FACES_Y + Stations.FACE_HEIGHT * i;
            pen.line(Integer.toString(i + 1), Stations.FACES_X + 2, y + 12, Pen.DIM);
            if (bench.isEmpty()) continue;
            final int at = i;
            row(pen, i, y, bench.get().faces().get(i), compare.map(c -> c.faces().get(at)), considered.map(c -> c.faces().get(at)), considered.map(StationView.Considered::spell));
        }
    }

    private static Component parts(final StationView.Staff s) {
        final MutableComponent out = Component.empty();
        final List<Component> all = new ArrayList<>();
        s.frame().ifPresent(x -> all.add(Words.name("frame", x)));
        s.wood().ifPresent(x -> all.add(Words.name("wood", x)));
        s.enchantment().ifPresent(x -> all.add(Words.name("enchantment", x)));
        for (int i = 0; i < all.size(); i++) out.append(i == 0 ? "" : ", ").append(all.get(i));
        return out;
    }

    private static void row(final Pen pen, final int i, final int y, final StationView.Face f, final Optional<StationView.Face> other, final Optional<StationView.If> would,
            final Optional<ResourceLocation> gem) {
        final int x = Stations.FACES_X + 41;
        final int w = 110;
        final boolean works = f.design() == ResolvedSpell.Design.DESIGNED;
        f.glyph().ifPresent(g -> pen.icon(g, "glyph", 0x55C8C8, Stations.FACES_X + 28, y + 11, 9, f.spell().isPresent() && !works));
        pen.done();
        pen.line(f.spell().map(s -> (Component) Words.name("spell", s)).orElseGet(() -> Component.translatable("cantrip.staff.no_gem")), x, y + 4, w,
                f.spell().map(s -> 0xFF000000 | CantripItems.sentParts().colour(s)).orElse(Pen.DIM));
        if (f.glyph().isPresent()) {
            final String says = f.spell().isEmpty() ? "cantrip.station.waits" : works ? "cantrip.station.works" : "cantrip.station.sleeps";
            pen.line(Component.translatable(says, Words.name("glyph", f.glyph().get())), x, y + 13, w, f.spell().isEmpty() ? Pen.WHITE : works ? Pen.GOOD : Pen.WARN);
        }
        // While a gem is about to be set the last line says what it would be here.
        if (would.isPresent() && gem.isPresent() && !f.spell().equals(gem)) {
            final Component name = Words.name("spell", gem.get());
            switch (would.get().would()) {
                case WORKS -> pen.line(Component.translatable("cantrip.station.would_work", name), x, y + 22, w, Pen.GOOD);
                case SLEEPS -> pen.line(Component.translatable("cantrip.station.would_sleep", name), x, y + 22, w, Pen.WARN);
                case PLAIN -> pen.line(Component.translatable("cantrip.station.would_fit", name), x, y + 22, w, Pen.WHITE);
                case ELSEWHERE -> pen.line(Component.translatable("cantrip.station.elsewhere", name), x, y + 22, w, Pen.WARN);
            }
            return;
        }
        if (f.stats().isEmpty()) return;
        final Optional<ResourceLocation> main = ORDER.stream().limit(9).filter(f.stats()::containsKey).findFirst();
        final MutableComponent line = Component.empty();
        main.ifPresent(m -> line.append(Component.translatable("cantrip.station.number", Words.stat(m), number(f.stats().get(m)))).append("  "));
        line.append(Component.translatable("cantrip.station.number", Words.stat(StatDef.MAX_CHARGES), number(f.stats().getOrDefault(StatDef.MAX_CHARGES, BigDecimal.ZERO))));
        pen.line(line, x, y + 22, other.isPresent() ? 84 : w, Pen.WHITE);
        if (main.isEmpty() || other.isEmpty() || !other.get().stats().containsKey(main.get())) return;
        final BigDecimal by = f.stats().get(main.get()).subtract(other.get().stats().get(main.get()));
        pen.line("(" + (by.signum() > 0 ? "+" : by.signum() == 0 ? "=" : "") + (by.signum() == 0 ? "" : number(by)) + ")", x + 88, y + 22, by.signum() > 0 ? Pen.UP : by.signum() < 0 ? Pen.DOWN : Pen.DIM);
    }

    private static String number(final BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }

    // ---- right: the face pointed at, and its glyph --------------------------------------------------------------------------

    private void detail(final Pen pen, final Optional<StationView.Staff> bench, final Optional<StationView.Staff> compare) {
        if (bench.isEmpty()) return;
        final StationView.Face f = bench.get().faces().get(face);
        final Optional<StationView.Face> other = compare.map(c -> c.faces().get(face));
        pen.line(Component.translatable("cantrip.station.face", face + 1, f.spell().map(s -> (Component) Words.name("spell", s)).orElseGet(() -> Component.translatable("cantrip.staff.no_gem"))), 269, 9, 106, Pen.HEAD);
        faceMost = pen.window(267, 17, 111, 128, faceScroll, from -> {
            int y = from + 1;
            if (!f.tags().isEmpty()) y = pen.wrap(Words.all("tag", f.tags()), 269, y, 102, Pen.DIM) + 2;
            final Set<ResourceLocation> stats = new TreeSet<>(java.util.Comparator.<ResourceLocation>comparingInt(s -> ORDER.contains(s) ? ORDER.indexOf(s) : ORDER.size()).thenComparing(s -> s));
            stats.addAll(f.stats().keySet());
            other.ifPresent(o -> stats.addAll(o.stats().keySet()));
            if (other.isPresent() && !stats.isEmpty()) {
                pen.line(Component.translatable("cantrip.station.here"), 324, y, 24, Pen.DIM);
                pen.line(Component.translatable("cantrip.station.there"), 350, y, 24, Pen.DIM);
                y += Pen.LINE;
            }
            for (final ResourceLocation s : stats) {
                final BigDecimal mine = f.stats().get(s);
                final BigDecimal theirs = other.map(o -> o.stats().get(s)).orElse(null);
                final int order = mine == null || theirs == null ? 0 : mine.compareTo(theirs);
                pen.line(Words.stat(s), 269, y, 54, Pen.WHITE);
                if (mine != null) pen.line(number(mine), 326, y, order > 0 ? Pen.UP : Pen.WHITE);
                if (theirs != null) pen.line(number(theirs), 352, y, order < 0 ? Pen.UP : Pen.WHITE);
                y += Pen.LINE;
            }
            return f.glyph().isEmpty() ? y : glyph(pen, bench.get(), f.glyph().get(), y + 3);
        });
        faceScroll = Math.min(faceScroll, faceMost);
    }

    /** Every gem type the glyph works with, and how many of its cuts ("148 - A"). */
    private static int glyph(final Pen pen, final StationView.Staff staff, final ResourceLocation glyph, final int from) {
        int y = from;
        pen.box(269, y, 104, 1, 0xFF454C58);
        y = pen.wrap(Component.translatable("cantrip.station.glyph", Words.name("glyph", glyph)), 269, y + 4, 102, Pen.HEAD);
        final PairWords words = CantripItems.sentPairs();
        final Set<ResourceLocation> known = CantripItems.CASTER.get(Minecraft.getInstance().player).known();
        for (final Codex.GlyphLine l : Codex.glyph(CantripItems.sentParts(), known, glyph)) {
            y = pen.wrap(Component.translatable("cantrip.station.of", Words.name("gem", l.gem()), l.works(), l.of()), 269, y, 102, Pen.GOOD);
            for (final Optional<ResourceLocation> cut : l.cuts()) {
                if (cut.isEmpty()) {
                    y = pen.wrap(Component.translatable("cantrip.station.not_found"), 274, y, 97, Pen.DIM);
                    continue;
                }
                final MutableComponent does = Component.empty();
                words.of(cut.get(), glyph).map(Words::pair).orElse(List.of()).forEach(p -> does.append(does.getSiblings().isEmpty() ? "" : "; ").append(p));
                y = pen.wrap(Component.translatable("cantrip.station.does", Words.name("spell", cut.get()), does), 274, y, 97, Pen.WHITE);
            }
        }
        final MutableComponent faces = Component.empty();
        for (int i = 0; i < staff.faces().size(); i++) {
            final Optional<ResourceLocation> s = staff.faces().get(i).spell();
            final String state = s.isEmpty() ? "empty" : CantripItems.sentParts().designed(s.get(), glyph) ? "works" : "sleeps";
            faces.append(i == 0 ? "" : ", ").append(Component.translatable("cantrip.station.on_face." + state, i + 1));
        }
        return pen.wrap(faces, 269, y + 2, 102, Pen.DIM);
    }

    // ---- below: what the frame and the wood reach, and what is worn ----------------------------------------------------------

    private static void staff(final Pen pen, final Optional<StationView.Staff> bench, final List<dev.acemagex.cantrip.engine.Curios.Worn> worn) {
        pen.line(Component.translatable("cantrip.station.this_staff"), 9, 154, 190, Pen.HEAD);
        int y = 163;
        if (bench.isPresent()) {
            final List<StationView.Reached> all = bench.get().bonuses();
            final int room = 4;
            for (int i = 0; i < Math.min(all.size(), all.size() > room ? room - 1 : room); i++) {
                final StationView.Reached r = all.get(i);
                final int colour = r.faces() == 0 ? Pen.BAD : Pen.WHITE;
                pen.line(Words.bonus(r), 9, y, 128, colour);
                pen.line(r.faces() == 0 ? Component.translatable("cantrip.station.no_face") : Component.translatable("cantrip.station.reaches", r.faces(), Loadout.FACES), 140, y, 62, colour);
                y += Pen.LINE;
            }
            if (all.size() > room) {
                final List<Component> rest = new ArrayList<>();
                for (final StationView.Reached r : all.subList(room - 1, all.size())) rest.add(Component.translatable("cantrip.station.reach_line", Words.bonus(r), r.faces(), Loadout.FACES));
                pen.line(Component.translatable("cantrip.station.more", rest.size()), 9, y, 120, Pen.DIM);
                pen.tip(9, y - 1, 120, Pen.LINE, rest);
            }
            if (bench.get().wood().isEmpty() && all.size() < room) pen.line(Component.translatable("cantrip.station.no_wood"), 9, y, 190, Pen.DIM);
        }
        pen.box(9, 196, 194, 1, 0xFF454C58);
        pen.done();
        pen.line(Component.translatable("cantrip.station.worn"), 9, 200, 150, Pen.HEAD);
        if (worn.isEmpty()) pen.line(Component.translatable("cantrip.station.nothing_worn"), 9, 208, 150, Pen.DIM);
        final List<Component> tips = worn.stream().map(w -> (Component) Words.worn(w)).toList();
        for (int i = 0; i < Math.min(2, worn.size()); i++) pen.line(tips.get(i), 9, 208 + i * Pen.LINE, 150, worn.get(i).whole() ? Pen.GOOD : Pen.WARN);
        if (worn.size() > 2) {
            pen.line(Component.translatable("cantrip.station.more", worn.size() - 2), 9, 224, 60, Pen.DIM);
            pen.tip(9, 223, 60, Pen.LINE, tips.subList(2, tips.size()));
        }
    }
}
