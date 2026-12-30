package dev.acemagex.cantrip.workshop;

import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/** What hands do with the raw gems and the tray of a cutting block. The cuts themselves are each player's own ({@link CuttingMarks}). */
public final class CuttingHands implements SurfaceOwner {

    /** What a click comes to. */
    private enum Act {
        LAY(""), ADD("add_raw"), TRADE("trade_raw"), LIFT("take_raw"), TAKE(""), SEND("");

        /** The end of its caption's key. */
        private final String says;

        Act(final String says) {
            this.says = says;
        }
    }

    private final CuttingEntity here;

    CuttingHands(final CuttingEntity here) {
        this.here = here;
    }

    private Optional<Act> act(final ServerPlayer player, final String part) {
        final ItemStack hand = player.getMainHandItem();
        if (part.equals(CuttingShape.TRAY)) return here.tray().isEmpty() ? Optional.empty() : Optional.of(Act.TAKE);
        if (part.equals(CuttingShape.SEND)) return here.sends() ? Optional.of(Act.SEND) : Optional.empty();
        if (!part.equals(CuttingShape.RAW)) return Optional.empty();
        if (hand.isEmpty()) return here.raw().isEmpty() ? Optional.empty() : Optional.of(Act.LIFT);
        if (CuttingEntity.type(hand).isEmpty()) return Optional.empty();
        if (here.raw().isEmpty()) return Optional.of(Act.LAY);
        if (!ItemStack.isSameItemSameComponents(hand, here.raw())) return Optional.of(Act.TRADE);
        return here.raw().getCount() < here.raw().getMaxStackSize() ? Optional.of(Act.ADD) : Optional.empty();
    }

    @Override
    public Answer mayUse(final Use use) {
        return act(use.player(), use.part()).map(a -> may(use.player(), a)).orElse(Answer.NO);
    }

    private Answer may(final ServerPlayer player, final Act act) {
        final List<TouchKind> kinds = switch (act) {
            case LAY, ADD -> List.of(TouchKind.INSERT);
            case LIFT, TAKE, SEND -> List.of(TouchKind.EXTRACT);
            case TRADE -> List.of(TouchKind.EXTRACT, TouchKind.INSERT);
        };
        for (final TouchKind kind : kinds) {
            final Answer door = here.mayTouch(player, kind);
            if (!door.yes()) return door;
        }
        return Answer.YES;
    }

    @Override
    public void used(final Use use) {
        if (use.phase() == Use.Phase.PRESS) act(use.player(), use.part()).filter(a -> a != Act.SEND).ifPresent(act -> does(use.player(), act));
    }

    private void does(final ServerPlayer player, final Act act) {
        final ItemStack hand = player.getMainHandItem();
        final SoundEvent sound = switch (act) {
            case LAY -> {
                here.lay(hand.split(hand.getCount()));
                yield SoundEvents.AMETHYST_BLOCK_PLACE;
            }
            case ADD -> {
                final int more = Math.min(hand.getCount(), here.raw().getMaxStackSize() - here.raw().getCount());
                hand.shrink(more);
                here.lay(here.raw().copyWithCount(here.raw().getCount() + more));
                yield SoundEvents.AMETHYST_BLOCK_PLACE;
            }
            case TRADE -> {
                final ItemStack was = here.raw();
                here.lay(hand.split(hand.getCount()));
                here.give(player, was.copy());
                yield SoundEvents.AMETHYST_BLOCK_PLACE;
            }
            case LIFT -> {
                final ItemStack was = here.raw();
                here.lay(ItemStack.EMPTY);
                here.give(player, was.copy());
                yield SoundEvents.AMETHYST_BLOCK_HIT;
            }
            case TAKE -> {
                here.give(player, here.take().copy());
                yield SoundEvents.AMETHYST_BLOCK_HIT;
            }
            case SEND -> throw new IllegalStateException("what is sent goes through give");
        };
        here.sound(sound);
    }

    // ---- sending: one cut gem at a time, since a socket takes one ----------------------------------------------------------------

    @Override
    public Optional<Offer> offers(final ServerPlayer player, final String arrow) {
        return act(player, arrow).filter(a -> a == Act.SEND).map(a -> new Offer(CuttingShape.TRAY, here.tray().copyWithCount(1)));
    }

    @Override
    public ItemStack give(final ServerPlayer player, final String arrow) {
        return arrow.equals(CuttingShape.SEND) && here.sends() ? here.one() : ItemStack.EMPTY;
    }

    // ---- a look --------------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        if (part.equals(CuttingShape.SEND)) return Look.NOTHING;                              // what an arrow says is Helve's
        final Optional<Act> act = act(player, part);
        if (part.equals(CuttingShape.TRAY)) return new Look(CuttingWords.tray(here.tray().getHoverName(), here.tray().getCount()), ItemStack.EMPTY);
        final ItemStack raw = here.raw();
        final ItemStack hand = player.getMainHandItem();
        if (raw.isEmpty()) return new Look(CuttingWords.empty(here.getBlockState().getBlock().getName(), act.isPresent()), act.isPresent() ? hand.copyWithCount(1) : ItemStack.EMPTY);
        final List<ResourceLocation> all = CuttingEntity.type(raw).map(Defs.Gem::id).map(Sight.parts()::cuts).orElse(List.of());
        final int known = (int) all.stream().filter(CantripItems.CASTER.get(player).known()::contains).count();
        return new Look(CuttingWords.raw(raw.getHoverName(), raw.getCount(), known, all.size(), act.map(a -> a.says)), ItemStack.EMPTY);
    }

    /** Raw gems in the hand go onto the block wherever it is clicked, unless others lie there. */
    Optional<String> beside(final ServerPlayer player) {
        return act(player, CuttingShape.RAW).filter(a -> a == Act.LAY || a == Act.ADD).map(a -> CuttingShape.RAW);
    }
}
