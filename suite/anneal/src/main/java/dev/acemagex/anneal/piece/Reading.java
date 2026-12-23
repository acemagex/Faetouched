package dev.acemagex.anneal.piece;

import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A piece as it is at one moment: worked out from its last stored reading, on either side, and never written back by being
 * asked for. {@code now} is the piece read again at that moment.
 */
public record Reading(PieceState state, WorkFile<Item> work, Metal metal, Piece now) {

    /** Works a piece out at a time, on the course it is on; empty when the stack is no piece or its data has gone. */
    public static Optional<Reading> of(final Definitions<Item> defs, final ItemStack stack, final long time, final BiFunction<Metal, Piece, Course> course) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        if (state == null) return Optional.empty();
        final WorkFile<Item> work = defs.works().get(state.work());
        if (work == null) return Optional.empty();
        return defs.metalOf(work).map(metal -> new Reading(state, work, metal,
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
        return new Reading(state, work, metal, now.warned(metal, work.shaping()));
    }

    /** Burnt so far that the player is told how close the end is. */
    public boolean burningAway() {
        return now.burnt() >= work.shaping().burn().warn();
    }

    public boolean crackingApart() {
        return now.cracks() >= work.shaping().crack().warn();
    }

    /** The colour's name, in the colour, and what it means: the piece's glow in words. */
    public Component colourLine() {
        final Metal.Band b = band();
        final MutableComponent name = Component.translatableWithFallback("anneal.band." + b.name(), b.name().replace('_', ' ')).withColor(b.colour());
        final Component means = b.burns() ? Component.translatable("anneal.means.burns") : b.works() ? Component.translatable("anneal.means.works")
                : Component.translatable(metal.tooHot(now.degrees()) ? "anneal.means.hot" : "anneal.means.cold");
        return Component.translatable("anneal.colour", name, means.copy().withStyle(b.burns() ? ChatFormatting.RED : ChatFormatting.GRAY));
    }

    /** What the piece has lost already and how close it is to being lost; empty while it is sound. */
    public Optional<Component> danger() {
        if (doomed()) return Optional.of(Component.translatable("anneal.danger.doomed").withStyle(ChatFormatting.RED));
        if (now.spent(work.shaping())) return Optional.of(Component.translatable("anneal.danger.spent").withStyle(ChatFormatting.RED));
        if (burningAway()) return Optional.of(Component.translatable(band().burns() ? "anneal.danger.burning" : "anneal.danger.burnt", burntShare()).withStyle(ChatFormatting.RED));
        if (crackingApart()) return Optional.of(Component.translatable("anneal.danger.cracking", now.cracks(), work.shaping().crack().most()).withStyle(ChatFormatting.RED));
        return Optional.empty();
    }

    /** The danger of burning in a few words, where saying it counts as telling the smith ({@link Piece#warned}); it goes after a line about something else. */
    public Optional<Component> burnWord() {
        final boolean burns = band().burns();
        final boolean spent = now.spent(work.shaping());
        if (!burningAway() || !burns && !spent) return Optional.empty();
        final String key = !spent ? "anneal.danger.burning.short" : burns ? "anneal.danger.doomed.short" : "anneal.danger.spent.short";
        return Optional.of(Component.translatable(key).withStyle(ChatFormatting.RED));
    }

    /** How much of what it can burn is burnt, in percent. */
    public int burntShare() {
        return now.burnt() * 100 / work.shaping().burn().most();
    }
}
