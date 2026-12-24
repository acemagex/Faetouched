package dev.acemagex.handandhearth.host;

import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.handandhearth.data.StationFile.Handle;
import dev.acemagex.handandhearth.data.Stationed;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** The block of a station with things in slots: what a hand does at one of them, the same on a stack and on a surface. */
public abstract class SlotsBlock extends HostBlock implements Stationed {

    @Nullable
    private final TagKey<Item> tool;

    /** @param tool what lifts a finished thing; null for an empty hand */
    protected SlotsBlock(final Properties properties, @Nullable final TagKey<Item> tool) {
        super(properties);
        this.tool = tool;
    }

    public final Optional<TagKey<Item>> tool() {
        return Optional.ofNullable(tool);
    }

    /** Whether a click with this in the main hand is for what lies there: with an empty hand it is if there is no tool, or by the gesture that lifts at every station. */
    protected final boolean lifts(final Player player, final ItemStack held) {
        if (held.isEmpty()) return tool == null || player.isSecondaryUseActive();
        return tool != null && held.is(tool);
    }

    /** Whether this player may change what lies here at all, before any claim is asked: with this in the hand, or with this sent. */
    protected boolean mayWork(final ServerPlayer player, final BlockPos pos, final ItemStack with) {
        return true;
    }

    /**
     * What the use key does at a slot, with this in the main hand; whether it did anything.
     *
     * @param may whether the key may do that now: one held down goes on with what it began
     */
    protected final boolean used(final ServerPlayer player, final SlotsEntity here, final int slot, final ItemStack held, final Predicate<Presses.Act> may) {
        if (lifts(player, held)) return !here.free(slot) && may.test(Presses.Act.LIFT) && lift(player, here, slot, held);
        if (here.fills(held).isPresent()) return fill(player, here, held, may);
        if (here.takes(slot, held)) {
            if (!may.test(Presses.Act.LAY) || !told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.INSERT))) return false;
            lay(player, here, slot, held);
            return true;
        }
        if (held.isEmpty() && !here.free(slot)) say(player, Component.translatable("handandhearth.station.needs_tool"));
        else if (held.has(Pieces.WORK.get()) && here.free(slot)) say(player, Component.translatable("handandhearth.station.not_here"));
        else if (fuel(here.getLevel(), here.getBlockState(), held)) say(player, Component.translatable("handandhearth.station.full"));
        return false;
    }

    /** One turn of a handle by somebody who {@link HostEntity#mayTurn may}; whether it filled anything. Only then what they hold wears. */
    public static boolean turn(final ServerPlayer player, final SlotsEntity here, final String name) {
        final Handle<Item> handle = here.handle(name).orElse(null);
        if (handle == null || !here.turned(handle)) return false;
        if (handle.with().isPresent()) player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getHitSound());
        return true;
    }

    /** Lays one of these down; whoever may not has been told by then. */
    public static void lay(final ServerPlayer player, final SlotsEntity here, final int slot, final ItemStack held) {
        here.lay(slot, held);
        held.consume(1, player);
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getPlaceSound());
    }

    private boolean lift(final ServerPlayer player, final SlotsEntity here, final int slot, final ItemStack held) {
        if (!told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.EXTRACT))) return false;
        // the gesture is for what is half worked: a finished thing still wants its tool
        if (tool != null && held.isEmpty() && here.finished(slot)) {
            say(player, Component.translatable("handandhearth.station.needs_tool"));
            return false;
        }
        final SoundType sound = here.getBlockState().getSoundType();
        final Optional<ItemStack> off = here.lift(slot, player);
        if (off.isEmpty()) {
            say(player, Component.translatable("handandhearth.station.not_yet"));
            return false;
        }
        if (tool != null) held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        sound(here, sound, sound.getBreakSound());
        // into the hand if it is free, else the pack, else at their feet
        ItemHandlerHelper.giveItemToPlayer(player, off.get(), player.getInventory().selected);
        return true;
    }
}
