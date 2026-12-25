package dev.acemagex.pollard.tree;

import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.pollard.rules.Soundness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Wood of a tree that was well felled, told to whoever grades things by Heddle's made notice before it is given. Pollard puts
 * nothing on it: the files under {@code data/pollard/qualia/} have Qualia do that, where Qualia is there.
 */
public final class Graded {

    public static final ResourceLocation SOUND = ResourceLocation.fromNamespaceAndPath("pollard", "sound_wood");
    public static final ResourceLocation CLEAR = ResourceLocation.fromNamespaceAndPath("pollard", "clear_wood");

    private Graded() {
    }

    /** These stacks, as whoever hears of them leaves them: as many, in this order. Nobody is told of plain wood. */
    public static List<ItemStack> wood(final ServerLevel level, final BlockPos at, final Soundness soundness, final List<ItemStack> stacks) {
        if (soundness == Soundness.PLAIN || stacks.isEmpty()) return stacks;
        return MadeEvent.post(soundness == Soundness.CLEAR ? CLEAR : SOUND, List.of(), List.of(), Outputs.ofItems(stacks), RuleContext.of(level).position(at).build()).items();
    }
}
