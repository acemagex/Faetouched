package dev.acemagex.anneal.piece;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A piece being worked. Its look, colour and glow are drawn from its work and its heat (the client package); its tooltip says
 * the colour in words, what has been done and what threatens it.
 */
public final class PieceItem extends Item {

    public PieceItem(final Properties properties) {
        super(properties);
    }

    /** Named after what it is drawn as, once the data is there ({@link #shown}). */
    @Override
    public Component getName(final ItemStack stack) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        if (state == null) return super.getName(stack);
        final Definitions<Item> defs = AnnealData.client().works().containsKey(state.work()) ? AnnealData.client() : AnnealData.server();
        final WorkFile<Item> work = defs.works().get(state.work());
        return work == null ? super.getName(stack) : Component.translatable("item.anneal.piece.of", shown(defs, work, state.piece().blows()).getDescription());
    }

    /** The item a piece is drawn as and named after: its blank for as long as it is open what it becomes, then what its work says. */
    public static Item shown(final Definitions<Item> defs, final WorkFile<Item> work, final int blows) {
        return defs.open(work, blows) ? work.blank() : work.look();
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Level level = context.level();
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        if (level == null || state == null) return;
        final Definitions<Item> defs = AnnealData.of(level);
        final Optional<Reading> read = Reading.inAir(defs, stack, level.getGameTime());
        if (read.isEmpty()) {
            lines.add(Component.translatable("anneal.piece.unknown", state.work().toString()).withStyle(ChatFormatting.RED));
            return;
        }
        final Reading r = read.get();
        lines.add(r.colourLine());
        // how many blows it takes is the picked work's to say
        if (defs.open(r.work(), r.now().blows())) lines.add(byPattern());
        else lines.add(Component.translatable("anneal.piece.blows", r.now().blows(), r.work().shaping().blows()).withStyle(ChatFormatting.GRAY));
        defs.next(r.work()).ifPresent(next -> lines.add(goesOn(r.work())));
        if (r.wantsQuench()) lines.add(Component.translatable("anneal.piece.wants_quench").withStyle(ChatFormatting.GRAY));
        if (r.now().quenched().hard()) lines.add(Component.translatable("anneal.piece.hardness", Math.round(r.now().quenched().hardness() * 100)).withStyle(ChatFormatting.GRAY));
        final long warp = Math.round(r.now().quenched().warp() * 100);
        if (warp > 0) lines.add(Component.translatable("anneal.piece.warp", warp).withStyle(ChatFormatting.GRAY));
        if (r.now().heats() > 0) lines.add(Component.translatable("anneal.piece.heats", r.now().heats()).withStyle(ChatFormatting.GRAY));
        if (r.now().cracks() > 0) lines.add(Component.translatable("anneal.piece.cracks", r.now().cracks(), r.work().shaping().crack().most()).withStyle(ChatFormatting.GRAY));
        if (r.now().burnt() > 0) lines.add(Component.translatable("anneal.piece.burnt", r.burntShare()).withStyle(ChatFormatting.GRAY));
        r.danger().ifPresent(lines::add);
        if (flag.isAdvanced()) lines.add(Component.translatable("anneal.piece.degrees", Math.round(r.now().degrees())).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** What a work's piece becomes under the hammer, where that is the blank of the next one. */
    public static Component goesOn(final WorkFile<Item> work) {
        return Component.translatable("anneal.piece.goes_on", work.result().item().getDescription()).withStyle(ChatFormatting.GRAY);
    }

    /** What stands under a blank, or a piece nothing has shaped yet, that can become several things. */
    public static Component byPattern() {
        return Component.translatable("anneal.piece.by_pattern").withStyle(ChatFormatting.GRAY);
    }

    // the bar under the stack fills with the blows it has taken: a count to see without the tooltip

    @Override
    public boolean isBarVisible(final ItemStack stack) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        return state != null && state.piece().blows() > 0 && AnnealData.client().works().containsKey(state.work());
    }

    @Override
    public int getBarWidth(final ItemStack stack) {
        final PieceState state = stack.get(AnnealItems.PIECE_STATE.get());
        final WorkFile<Item> work = state == null ? null : AnnealData.client().works().get(state.work());
        return work == null ? 0 : Math.clamp(Math.round(13f * state.piece().blows() / work.shaping().blows()), 1, 13);
    }

    @Override
    public int getBarColor(final ItemStack stack) {
        return 0xC8C8D0;
    }
}
