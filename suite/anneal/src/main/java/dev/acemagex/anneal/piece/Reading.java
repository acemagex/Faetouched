package dev.acemagex.anneal.piece;

import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A piece as it is at one moment: worked out from its last stored reading, on either side, and never written back by being
 * asked for. {@code now} is the piece read again at that moment, {@code purity} what a bloomery made of its metal, 0 to 100.
 */
public record Reading(PieceState state, WorkFile<Item> work, Metal metal, int purity, Piece now) {

    /** Works a piece out at a time, on the course it is on; empty when the stack is no piece or its data has gone. */
    public static Optional<Reading> of(final Definitions<Item> defs, final ItemStack stack, final long time, final BiFunction<Metal, Piece, Course> course) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        if (state == null) return Optional.empty();
        final WorkFile<Item> work = defs.works().get(state.work());
        if (work == null) return Optional.empty();
        return defs.metalOf(work).map(metal -> new Reading(state, work, metal, AnnealItems.purity(stack),
                state.piece().settled(course.apply(metal, state.piece()), metal, work.shaping(), time)));
    }

    /** A piece in the hand, a pack, a chest or on the anvil: it cools in air. */
    public static Optional<Reading> inAir(final Definitions<Item> defs, final ItemStack stack, final long time) {
        return of(defs, stack, time, (metal, piece) -> metal.cooling(piece.degrees()));
    }

    public Metal.Band band() {
        return metal.band(now.degrees());
    }

    public boolean doomed() {
        return now.doomed(metal, work.shaping());
    }

    /** The same moment with its danger said: for whoever has just been shown {@link #danger}. */
    public Reading warned() {
        return with(now.warned(work.shaping()));
    }

    /** The same moment with the piece as something just left it. */
    public Reading with(final Piece after) {
        return new Reading(state, work, metal, purity, after);
    }

    /** The same, and a plate's marks as it left them. */
    public Reading with(final Piece after, final MarkState marks) {
        return new Reading(state.with(marks), work, metal, purity, after);
    }

    /** The same piece at a later moment, in still air since this one. */
    public Reading cooled(final long time) {
        return with(now.settled(metal.cooling(now.degrees()), metal, work.shaping(), time));
    }

    /** How well it is forged, 0 to 1: of the best its metal gives, the share that the smith's faults left. So each fault shows, on poor metal too. */
    public double forging() {
        return work.shaping().score(now) * metal.best().at(purity);
    }

    /** The same in words, beside the best its metal gives where that is not everything. */
    public Component forgingWord() {
        final int best = percent(metal.best().at(purity));
        return best < 100 ? Component.translatable("anneal.forging.best", percent(forging()), best) : Component.translatable("anneal.forging", percent(forging()));
    }

    /** A share in whole percent, rounded down with Qualia's own tolerance (its {@code Landing.floor}), so that what a smith reads is what the blade carries. */
    public static int percent(final double share) {
        final double value = share * 100;
        final double whole = Math.rint(value);
        return (int) (Math.abs(value - whole) <= 4 * Math.ulp(value) ? whole : Math.floor(value));
    }

    /** Burnt so far that the player is told how close the end is. */
    public boolean burningAway() {
        return now.burnt() >= work.shaping().burn().warn();
    }

    public boolean crackingApart() {
        return now.cracks() >= work.shaping().crack().warn();
    }

    /** It has all its blows and is soft: its colour is read for the quench now. */
    public boolean wantsQuench() {
        return now.forged(work.shaping()) && !now.quenched().hard();
    }

    /** Hard, and its edge shows a temper colour: lifted off a station it is done. */
    public boolean tempered() {
        return now.quenched().hard() && temper() >= 0;
    }

    /** The place of its temper colour in its metal's list; -1 while it shows none. */
    public int temper() {
        return now.quenched().hard() ? metal.temper().index(now.quenched().peak()) : -1;
    }

    /** A temper colour's name, in the colour. */
    public Component temperName() {
        final Metal.Tint t = metal.temper().colours().get(temper());
        return Component.translatableWithFallback("anneal.temper." + t.name(), t.name().replace('_', ' ')).withColor(t.colour());
    }

    /** The colour's name, in the colour, and what it means: the piece's glow in words, or its temper once it is hard. */
    public Component colourLine() {
        if (now.quenched().hard()) {
            return (tempered() ? Component.translatable("anneal.temper", temperName()) : Component.translatable("anneal.temper.none")).withStyle(ChatFormatting.GRAY);
        }
        final Metal.Band b = band();
        final MutableComponent name = name(b);
        final Component means = b.burns() ? Component.translatable("anneal.means.burns") : wantsQuench() ? Component.translatable(quenchKey(b)) : b.works() ? Component.translatable("anneal.means.works")
                : Component.translatable(metal.tooHot(now.degrees()) ? "anneal.means.hot" : "anneal.means.cold");
        return Component.translatable("anneal.colour", name, means.copy().withStyle(b.burns() ? ChatFormatting.RED : ChatFormatting.GRAY));
    }

    private String quenchKey(final Metal.Band b) {
        return b.hardens() ? "anneal.means.quench" : now.degrees() < metal.hardensFrom() ? "anneal.means.dull" : "anneal.means.bright";
    }

    /** What the piece has lost already and how close it is to being lost; empty while it is sound. */
    public Optional<Component> danger() {
        if (doomed()) return Optional.of(Component.translatable("anneal.danger.doomed").withStyle(ChatFormatting.RED));
        if (now.spent(work.shaping())) return Optional.of(Component.translatable("anneal.danger.spent").withStyle(ChatFormatting.RED));
        if (burningAway()) return Optional.of(Component.translatable(band().burns() ? "anneal.danger.burning" : "anneal.danger.burnt", burntShare()).withStyle(ChatFormatting.RED));
        if (crackingApart()) return Optional.of(Component.translatable("anneal.danger.cracking", now.cracks(), work.shaping().crack().most()).withStyle(ChatFormatting.RED));
        return Optional.empty();
    }

    /** The name of the colour its metal is quenched at, in the colour; empty where none hardens it. */
    public Component hardening() {
        return metal.bands().stream().filter(Metal.Band::hardens).findFirst().map(Reading::name).orElseGet(Component::empty);
    }

    /** A colour's name, in the colour. */
    public static MutableComponent name(final Metal.Band b) {
        return Component.translatableWithFallback("anneal.band." + b.name(), b.name().replace('_', ' ')).withColor(b.colour());
    }

    /** A line at the trough, and after it the danger the piece is in, where there is one. The cracks come first: there a crack can take it, burning cannot. */
    public Component withDanger(final MutableComponent line) {
        return withDanger(line, false);
    }

    /** The same in fewer words where {@code brief}: after a line that says why a stroke was cut short, or the whole would be wider than the window. */
    public Component withDanger(final MutableComponent line, final boolean brief) {
        crackWord().or(() -> burnWord(brief)).ifPresent(word -> line.append(". ").append(word));
        return line;
    }

    /**
     * A line about a piece that goes on as another, on the anvil, and after it every danger it brings: there both can take it. With
     * both it is the shorter line, or the whole would be wider than the window.
     */
    public Component withDangers(final MutableComponent line, final MutableComponent shorter) {
        final List<Component> dangers = Stream.of(burnWord(), crackWord()).flatMap(Optional::stream).toList();
        final MutableComponent out = dangers.size() > 1 ? shorter : line;
        dangers.forEach(word -> out.append(". ").append(word));
        return out;
    }

    private Optional<Component> crackWord() {
        return crackingApart() ? Optional.of(Component.translatable("anneal.danger.cracking.short", now.cracks(), work.shaping().crack().most()).withStyle(ChatFormatting.RED))
                : Optional.empty();
    }

    /** The danger of burning in a few words: it goes after a line about something else. */
    public Optional<Component> burnWord() {
        return burnWord(false);
    }

    private Optional<Component> burnWord(final boolean brief) {
        final boolean burns = band().burns();
        final boolean spent = now.spent(work.shaping());
        if (!burningAway() || !burns && !spent) return Optional.empty();
        final String key = !spent ? "anneal.danger.burning.short" : brief ? "anneal.danger.spent.cut" : burns ? "anneal.danger.doomed.short" : "anneal.danger.spent.short";
        return Optional.of(Component.translatable(key).withStyle(ChatFormatting.RED));
    }

    /** How much of what it can burn is burnt, in percent. */
    public int burntShare() {
        return now.burnt() * 100 / work.shaping().burn().most();
    }
}
