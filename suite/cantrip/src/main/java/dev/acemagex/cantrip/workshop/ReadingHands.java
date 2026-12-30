package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.cantrip.workshop.ReadingBook.Chapter;
import dev.acemagex.cantrip.workshop.ReadingBook.Leaf;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * A reading stand: a click on a half of the book turns a leaf, one on a bookmark opens its chapter, and one with a gem in the hand opens
 * the leaf of that gem's type. What stands there is read by looking closer.
 */
public final class ReadingHands implements SurfaceOwner {

    private final ReadingEntity here;
    /** Where each reader has it open. Not saved: with the chunk it is forgotten. */
    private final Map<UUID, Leaf> open = new HashMap<>();

    ReadingHands(final ReadingEntity here) {
        this.here = here;
    }

    private static StandPages.Known known(final ServerPlayer player) {
        return new StandPages.Known(Sight.parts(), Sight.pairs(), CantripItems.CASTER.get(player).known());
    }

    /** The first leaf for who has turned none yet, or whose leaf is gone with its gem or glyph. */
    private Leaf now(final ServerPlayer player, final List<Leaf> all) {
        final Leaf last = open.get(player.getUUID());
        return last != null && all.contains(last) ? last : all.getFirst();
    }

    /** The leaf about the gem in a hand, cut or uncut. */
    private static Optional<Leaf> held(final ServerPlayer player, final List<Leaf> all) {
        final ItemStack hand = player.getMainHandItem();
        if (hand.isEmpty()) return Optional.empty();
        final Optional<ResourceLocation> gem = CuttingEntity.type(hand).map(Defs.Gem::id)
                .or(() -> CantripItems.spellOf(hand).flatMap(s -> Optional.ofNullable(Sight.parts().spells().get(s))).flatMap(PartsValue.Spell::gem));
        return gem.map(g -> new Leaf(Chapter.CUTS, Optional.of(g))).filter(all::contains);
    }

    private static Optional<Chapter> chapter(final String part) {
        for (final Chapter c : Chapter.values()) if (part.equals(ReadingEntity.mark(c))) return Optional.of(c);
        return Optional.empty();
    }

    /** Where a click leads; empty if it would change nothing. */
    private Optional<Leaf> leads(final ServerPlayer player, final String part, final List<Leaf> all) {
        final Leaf now = now(player, all);
        final Optional<Chapter> chapter = chapter(part);
        if (chapter.isPresent()) return ReadingBook.first(all, chapter.get()).filter(l -> now.chapter() != l.chapter());
        return held(player, all).filter(l -> !l.equals(now)).or(() -> ReadingBook.turned(all, now, part.equals(ReadingEntity.LEFT) ? -1 : 1));
    }

    // ---- a press -------------------------------------------------------------------------------------------------------------

    @Override
    public Answer mayUse(final Use use) {
        return leads(use.player(), use.part(), ReadingBook.leaves(Sight.parts())).isEmpty() ? Answer.NO : here.mayTouch(use.player(), TouchKind.INTERACT);
    }

    @Override
    public void used(final Use use) {
        if (use.phase() != Use.Phase.PRESS) return;
        leads(use.player(), use.part(), ReadingBook.leaves(Sight.parts())).ifPresent(to -> {
            open.put(use.player().getUUID(), to);
            here.sound(SoundEvents.BOOK_PAGE_TURN);
        });
    }

    // ---- a look --------------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        final List<Leaf> all = ReadingBook.leaves(Sight.parts());
        final Leaf now = now(player, all);
        final Optional<Leaf> to = leads(player, part, all);
        final List<Component> out = new ArrayList<>();
        final Optional<Chapter> chapter = chapter(part);
        if (chapter.isPresent()) {
            out.add(chapter.get().title());
            if (to.isPresent()) out.add(hint(Component.translatable("cantrip.workshop.open_chapter")));
        } else {
            out.add(ReadingBook.title(now, known(player)));
            out.add(hint(Component.translatable("cantrip.workshop.leaf", all.indexOf(now) + 1, all.size(), Component.keybind("key.helve.closer"))));
            to.ifPresent(l -> out.add(hint(does(part, l, held(player, all)))));
        }
        return new Look(out, ItemStack.EMPTY);
    }

    private static Component does(final String part, final Leaf to, final Optional<Leaf> held) {
        if (held.equals(Optional.of(to))) return Component.translatable("cantrip.workshop.find_gem", Words.name("gem", to.of().orElseThrow()));
        return Component.translatable(part.equals(ReadingEntity.LEFT) ? "cantrip.workshop.leaf_back" : "cantrip.workshop.leaf_on");
    }

    private static Component hint(final Component text) {
        return Component.empty().append(text).withStyle(ChatFormatting.GRAY);
    }

    @Override
    public Page page(final ServerPlayer player, final String part) {
        final Optional<Chapter> chapter = chapter(part);
        if (chapter.isPresent()) return ReadingBook.contents(chapter.get(), known(player), Sight.worn(player));
        return ReadingBook.page(now(player, ReadingBook.leaves(Sight.parts())), known(player), Sight.worn(player));
    }
}
