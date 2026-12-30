package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import dev.acemagex.cantrip.staff.MadeParts;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.StationView;
import dev.acemagex.cantrip.station.StationView.Would;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.helve.api.Place;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What the staff stand says of each part, in at most three lines: what it is, how it stands, and its numbers. A state has a mark as
 * well as a colour. Works out nothing itself.
 */
final class StandWords {

    /** The numbers of a face in one line; the others are for a page of its own. */
    static final int MOST_STATS = 4;
    private static final int MOST_GEMS = 3;

    static final String THAN_HAND = "cantrip.workshop.than_hand";
    static final String THAN_STAND = "cantrip.workshop.than_stand";
    static final String THAN_NOW = "cantrip.workshop.than_now";

    /** What the player holds, as far as the stand cares. */
    enum Held { NOTHING, STAFF, GEM, OTHER }

    /** The staff that this one is compared with. {@code inHand}: it is in the reader's hand, not on another stand. */
    record Against(StationView.Staff staff, boolean inHand) { }

    private StandWords() {
    }

    private static MutableComponent hint(final String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    static MutableComponent marked(final String mark, final ChatFormatting colour, final Component text) {
        return Component.literal(mark + " ").append(text).withStyle(colour);
    }

    // ---- the staff as a whole ------------------------------------------------------------------------------------------------

    static List<Component> empty(final Component stand, final Held held) {
        return List.of(stand, hint(held == Held.STAFF ? "cantrip.workshop.set_down" : "cantrip.workshop.no_staff"));
    }

    /** What an old workstation held beside its staff: another staff and raw gems, at most. */
    static List<Component> remains(final List<ItemStack> what) {
        final List<Component> out = new ArrayList<>();
        what.stream().limit(2).forEach(s -> out.add(s.getCount() == 1 ? s.getHoverName() : Component.translatable("cantrip.workshop.many", s.getCount(), s.getHoverName())));
        out.add(hint("cantrip.workshop.remains"));
        return out;
    }

    private static Optional<Component> act(final Held held) {
        return switch (held) {
            case NOTHING -> Optional.of(hint("cantrip.workshop.take"));
            case STAFF -> Optional.of(hint("cantrip.workshop.trade"));
            case GEM, OTHER -> Optional.empty();
        };
    }

    /** A staff that a later version wrote: nothing of it can be told. */
    static List<Component> newer(final Component name, final Held held) {
        final List<Component> out = new ArrayList<>(List.of(name, Component.translatable("cantrip.staff.newer").withStyle(ChatFormatting.RED)));
        act(held).ifPresent(out::add);
        return out;
    }

    /**
     * @param made   what its wood gives and resists; empty without one, or if its file is gone
     * @param secret the cuts that its reader has not found
     */
    static List<Component> shaft(final Component name, final StationView.Staff here, final Optional<MadeParts.Part> made, final Predicate<ResourceLocation> secret, final Held held) {
        final MutableComponent wood = here.wood().map(w -> Component.translatable("cantrip.staff.wood", Words.name("wood", w))).orElseGet(() -> Component.translatable("cantrip.workshop.no_wood"));
        final List<Component> gives = gives(here, true, made, secret);
        if (gives.isEmpty() && here.wood().isPresent()) gives.add(Component.translatable("cantrip.station.no_wood").withStyle(ChatFormatting.GRAY));
        gives.addFirst(wood);
        final List<Component> out = new ArrayList<>();
        out.add(here.yours() ? Component.translatable("cantrip.workshop.yours", name) : name);
        out.add(Words.joined(gives, "; "));
        act(held).ifPresent(out::add);
        return out;
    }

    /** The same of its frame. */
    static List<Component> head(final StationView.Staff here, final Optional<MadeParts.Part> made, final Predicate<ResourceLocation> secret) {
        if (here.frame().isEmpty()) return List.of(Component.translatable("cantrip.workshop.no_frame"));
        final List<Component> gives = gives(here, false, made, secret);
        final List<Component> out = new ArrayList<>();
        out.add(Component.translatable("cantrip.staff.frame", Words.name("frame", here.frame().get())));
        if (gives.isEmpty()) out.add(hint("cantrip.workshop.frame_gives_nothing"));
        else out.add(gives.getFirst());
        if (gives.size() > 1) out.add(Words.joined(gives.subList(1, gives.size()), "; "));
        return out;
    }

    /** Each bonus of the wood or the frame with how many faces it reaches, and a warning for one that reaches none; then what it resists. */
    private static List<Component> gives(final StationView.Staff here, final boolean wood, final Optional<MadeParts.Part> made, final Predicate<ResourceLocation> secret) {
        final List<Component> out = new ArrayList<>();
        for (final StationView.Reached r : here.bonuses()) {
            if (r.wood() != wood) continue;
            final MutableComponent line = Component.translatable("cantrip.station.reach_line", Words.bonus(r, secret), r.faces(), Loadout.FACES);
            out.add(r.faces() > 0 ? line : marked("!", ChatFormatting.YELLOW, line));
        }
        made.ifPresent(m -> out.addAll(Words.resists(m)));
        return out;
    }

    /** @param does what the staff's enchantment does; empty if its file is gone */
    static List<Component> grip(final StationView.Staff here, final Optional<MadeParts.Enchantment> does) {
        if (here.enchantment().isEmpty()) return List.of(Component.translatable("cantrip.workshop.no_enchantment"));
        final ResourceLocation id = here.enchantment().get();
        final List<Component> out = new ArrayList<>();
        out.add(Component.translatable("cantrip.staff.enchantment", Words.name("enchantment", id)));
        does.ifPresent(e -> {
            out.add(Component.translatable("cantrip.page.on_break").append(" ").append(Words.enchantmentLine(id, e)));
            if (e.cooldown() > 0) out.add(Component.translatable("cantrip.page.once_in", Words.seconds(e.cooldown())).withStyle(ChatFormatting.GRAY));
        });
        return out;
    }

    // ---- a face --------------------------------------------------------------------------------------------------------------

    /** "S1 + L1", or as much of it as there is. */
    private static MutableComponent pair(final Component gem, final Optional<ResourceLocation> glyph) {
        return glyph.map(g -> Component.translatable("cantrip.workshop.pair", gem, Words.name("glyph", g))).orElseGet(() -> Component.empty().append(gem));
    }

    static MutableComponent pair(final StationView.Face f) {
        return pair(f.spell().<Component>map(s -> Words.name("spell", s)).orElseGet(() -> Component.translatable("cantrip.staff.no_gem")), f.glyph());
    }

    static Component state(final Would would, final Optional<ResourceLocation> glyph) {
        final Component name = glyph.<Component>map(g -> Words.name("glyph", g)).orElseGet(Component::empty);
        return switch (would) {
            case WORKS -> marked("✔", ChatFormatting.GREEN, Component.translatable("cantrip.station.works", name));
            case SLEEPS -> marked("○", ChatFormatting.YELLOW, Component.translatable("cantrip.station.sleeps", name));
            case PLAIN, ELSEWHERE -> marked("–", ChatFormatting.GRAY, Component.translatable("cantrip.workshop.plain"));
        };
    }

    /** A glyph on a face with no gem. */
    static Component waits(final ResourceLocation glyph) {
        return marked("○", ChatFormatting.YELLOW, Component.translatable("cantrip.station.waits", Words.name("glyph", glyph)));
    }

    static Would would(final ResolvedSpell.Design design) {
        return switch (design) {
            case DESIGNED -> Would.WORKS;
            case NOTHING_DESIGNED -> Would.SLEEPS;
            case NO_GLYPH -> Would.PLAIN;
        };
    }

    /** Only the mark of {@link #state}, before a pair's names. */
    private static MutableComponent marked(final StationView.Face f) {
        if (f.spell().isEmpty()) return pair(f);
        return switch (would(f.design())) {
            case WORKS -> marked("✔", ChatFormatting.GREEN, pair(f));
            case SLEEPS -> marked("○", ChatFormatting.YELLOW, pair(f));
            case PLAIN, ELSEWHERE -> marked("–", ChatFormatting.WHITE, pair(f));
        };
    }

    static Component title(final int face, final Component what) {
        return Component.translatable("cantrip.station.face", face + 1, what);
    }

    /**
     * What a face is now.
     *
     * @param strange whether its gem is one the game can't read
     * @param works   what its glyph works with, if it has one
     */
    static List<Component> face(final int face, final StationView.Staff here, final boolean strange, final Optional<Against> against, final List<Codex.GlyphLine> works) {
        final StationView.Face f = here.faces().get(face);
        if (strange) return strange(face, f);
        final Optional<StationView.Face> other = against.map(a -> a.staff().faces().get(face));
        final Optional<Component> numbers = f.stats().isEmpty() ? Optional.empty()
                : Optional.of(numbers(f.stats(), other.map(StationView.Face::stats).orElse(Map.of()), against.filter(Against::inHand).isPresent() ? THAN_HAND : THAN_STAND));
        final List<Component> out = new ArrayList<>();
        if (against.filter(Against::inHand).isPresent()) {
            out.add(title(face, marked(f)));
            out.add(Component.translatable("cantrip.workshop.in_hand", marked(other.orElseThrow())));
        } else {
            out.add(title(face, pair(f)));
            if (f.spell().isPresent()) out.add(state(would(f.design()), f.glyph()));
            else if (f.glyph().isPresent()) out.add(waits(f.glyph().get()));
            else out.add(hint("cantrip.workshop.no_glyph"));
            if (f.spell().isEmpty() && !works.isEmpty()) out.add(works(works));
        }
        numbers.ifPresent(out::add);
        return out;
    }

    static List<Component> strange(final int face, final StationView.Face f) {
        return List.of(title(face, pair(Component.translatable("cantrip.staff.strange_gem"), f.glyph())), hint("cantrip.workshop.strange"));
    }

    /** Each gem type a glyph works with, and with how many of its cuts. */
    private static Component works(final List<Codex.GlyphLine> of) {
        final List<Component> out = new ArrayList<>();
        of.stream().limit(MOST_GEMS).forEach(l -> out.add(Component.translatable("cantrip.station.of", Words.name("gem", l.gem()), l.works(), l.of())));
        if (of.size() > MOST_GEMS) out.add(Component.translatable("cantrip.station.more", of.size() - MOST_GEMS));
        return Component.translatable("cantrip.workshop.works_with", Words.joined(out, ", ")).withStyle(ChatFormatting.GRAY);
    }

    /** Why this gem can't be set on that face; empty if it can. */
    static Optional<Component> refusal(final int face, final StationView.Staff here, final boolean strange, final ResourceLocation gem) {
        if (strange) return Optional.of(Component.translatable("cantrip.workshop.strange"));
        final OptionalInt at = elsewhere(face, here, gem);
        return at.isEmpty() ? Optional.empty() : Optional.of(Component.translatable("cantrip.workshop.elsewhere", Words.name("spell", gem), at.getAsInt() + 1));
    }

    private static OptionalInt elsewhere(final int face, final StationView.Staff here, final ResourceLocation gem) {
        for (int i = 0; i < here.faces().size(); i++) if (i != face && here.faces().get(i).spell().filter(gem::equals).isPresent()) return OptionalInt.of(i);
        return OptionalInt.empty();
    }

    /** Why no face of the staff takes a gem that is sent to it: another holds its spell. */
    static Optional<Component> has(final StationView.Staff here, final ResourceLocation gem) {
        return elsewhere(-1, here, gem).isPresent() ? Optional.of(Component.translatable("cantrip.workshop.has_spell", Words.name("spell", gem))) : Optional.empty();
    }

    /** A face as the place a gem is sent to: the staff there, which face, and what comes of it. */
    static Place place(final String part, final int face, final Component name, final StationView.Staff here, final StationView.Considered gem) {
        final StationView.Face now = here.faces().get(face);
        final Component where = Component.translatable("cantrip.workshop.face_of", name, face + 1);
        final Component comes = state(gem.faces().get(face).would(), now.glyph());
        final Place place = now.spell().map(s -> Place.full(part, where, Component.translatable("cantrip.workshop.replaces", Words.name("spell", s), comes)))
                .orElseGet(() -> Place.empty(part, where, comes));
        return here.yours() ? place.first() : place;
    }

    /** What a face would be with the gem in the reader's hand, in place of the one that is there. */
    static List<Component> tried(final int face, final StationView.Staff here, final boolean strange, final StationView.Considered gem, final Optional<Against> against) {
        final StationView.Face now = here.faces().get(face);
        if (strange) return strange(face, now);
        final MutableComponent pair = pair(Words.name("spell", gem.spell()), now.glyph());
        final Component title = title(face, now.spell().filter(s -> !s.equals(gem.spell())).map(s -> Component.translatable("cantrip.workshop.instead", pair, Words.name("spell", s))).orElse(pair));
        final Optional<Component> no = refusal(face, here, false, gem.spell());
        if (no.isPresent()) return List.of(title, marked("✖", ChatFormatting.RED, no.get()));
        final StationView.If then = gem.faces().get(face);
        return List.of(title, state(then.would(), now.glyph()),
                against.map(a -> numbers(then.stats(), a.staff().faces().get(face).stats(), THAN_STAND)).orElseGet(() -> numbers(then.stats(), now.stats(), THAN_NOW)));
    }

    // ---- numbers -------------------------------------------------------------------------------------------------------------

    private static String plain(final BigDecimal n) {
        return n.signum() == 0 ? "0" : n.stripTrailingZeros().toPlainString();
    }

    /**
     * "damage 7 (+2), range 12, compared with now": the ones that differ first, then in the order every spell's are told in.
     *
     * @param than the line that says what the others are: one of the three keys above
     */
    static Component numbers(final Map<ResourceLocation, BigDecimal> of, final Map<ResourceLocation, BigDecimal> others, final String than) {
        final Comparator<ResourceLocation> differing = Comparator.comparing(s -> difference(of, others, s).signum() == 0);
        final List<Component> out = new ArrayList<>();
        boolean differs = false;
        for (final ResourceLocation stat : of.keySet().stream().sorted(differing.thenComparing(Words.STATS)).limit(MOST_STATS).toList()) {
            final MutableComponent one = Component.translatable("cantrip.station.number", Words.stat(stat), plain(of.get(stat)));
            differs |= difference(of, others, stat).signum() != 0;
            out.add(bracket(one, difference(of, others, stat)));
        }
        final Component line = Words.joined(out, ", ");
        return differs ? Component.translatable(than, line) : line;
    }

    private static MutableComponent bracket(final MutableComponent one, final BigDecimal d) {
        return d.signum() == 0 ? one : one.append(Component.literal(" (" + (d.signum() > 0 ? "+" : "") + plain(d) + ")").withStyle(ChatFormatting.AQUA));
    }

    /** "7 (+2)": one number alone, with its difference to the other's. */
    static MutableComponent number(final Map<ResourceLocation, BigDecimal> of, final Map<ResourceLocation, BigDecimal> others, final ResourceLocation stat) {
        return bracket(Component.literal(plain(of.get(stat))), difference(of, others, stat));
    }

    private static BigDecimal difference(final Map<ResourceLocation, BigDecimal> of, final Map<ResourceLocation, BigDecimal> others, final ResourceLocation stat) {
        return others.containsKey(stat) ? of.get(stat).subtract(others.get(stat)) : BigDecimal.ZERO;
    }
}
