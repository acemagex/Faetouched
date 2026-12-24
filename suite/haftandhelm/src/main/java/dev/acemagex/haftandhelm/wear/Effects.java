package dev.acemagex.haftandhelm.wear;

import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The symptoms that happen at a use rather than last: a rattle, a part slipping loose, and what is heard, read and seen as a state begins. */
final class Effects {

    private final Supplier<EntityType<FlyingHead>> head;
    private final FlyingHead.Refit refit;
    private final BiFunction<ItemStack, Symptoms.Flight, ItemStack> flying;

    /** @param flying what is seen to fly off this tool: a picture, never the piece itself */
    Effects(final Supplier<EntityType<FlyingHead>> head, final FlyingHead.Refit refit, final BiFunction<ItemStack, Symptoms.Flight, ItemStack> flying) {
        this.head = head;
        this.refit = refit;
        this.flying = flying;
    }

    /** The wear after a use, with each part that slipped at it: one that could, by the state it was used in. */
    static Wear slipped(final Tool tool, final Wear before, final Wear after, final RandomSource random) {
        Wear out = after;
        for (final String place : tool.parts().keySet()) {
            final Symptoms.Slip slip = before.state(tool, place).symptoms().slips().orElse(null);
            if (slip == null || random.nextDouble() >= slip.chance()) continue;
            final PartWear own = out.part(place);
            out = out.with(place, own.wornTo(Math.max(own.wear(), own.of(tool.parts().get(place).from(slip.to())))));
        }
        return out;
    }

    void rattle(final Tool tool, final Wear wear, final LivingEntity who) {
        for (final String place : tool.parts().keySet()) wear.state(tool, place).symptoms().rattle().ifPresent(s -> play(s, who, 0.6F));
    }

    /** Tells of each part that is in a worse state than it was. */
    void begun(final Tool tool, final ItemStack stack, final Wear before, final Wear after, @Nullable final LivingEntity who, final Function<String, net.minecraft.network.chat.Component> line) {
        if (who == null) return;
        for (final String place : tool.parts().keySet()) {
            if (after.index(tool, place) <= before.index(tool, place)) continue;
            final Part.State now = after.state(tool, place);
            now.symptoms().sound().ifPresent(s -> play(s, who, 1));
            if (now.fault() && who instanceof Player player) player.displayClientMessage(line.apply(place), true);
            now.symptoms().flies().ifPresent(flight -> {
                final FlyingHead lost = new FlyingHead(head.get(), who.level(), refit);
                lost.thrownBy(who, flying.apply(stack, flight), stack.copy(), place);
                who.level().addFreshEntity(lost);
            });
        }
    }

    static void play(final ResourceLocation sound, final LivingEntity who, final float volume) {
        final Level level = who.level();
        level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvent.createVariableRangeEvent(sound), SoundSource.PLAYERS, volume, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }
}
