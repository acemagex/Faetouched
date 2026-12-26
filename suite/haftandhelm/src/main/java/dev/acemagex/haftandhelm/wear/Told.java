package dev.acemagex.haftandhelm.wear;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What players are told over the hotbar as parts get worse. A line there takes the place of the one before, and a blow may be the end
 * of several parts, of several garments: so each line has in it all that its player was told in the same tick. On the server only.
 */
final class Told {

    /** Up to so many parts are told of in one line: the game cuts one that is too long. */
    private static final int MOST = 4;

    /**
     * What got worse of one stack.
     *
     * @param whose the stack's name, where the parts' names alone would not say which it is
     * @param parts a line for each, by its place
     */
    record Of(@Nullable Component whose, Map<String, Component> parts) { }

    /** By player, then by the very stack. Empty between ticks: a stack that fell from a body leads to its whole world. */
    private final Map<UUID, Map<ItemStack, Of>> now = new HashMap<>();

    void tell(final Player who, final ItemStack stack, @Nullable final Component whose, final Map<String, Component> parts) {
        final Map<ItemStack, Of> all = now.computeIfAbsent(who.getUUID(), id -> new LinkedHashMap<>());
        all.computeIfAbsent(stack, s -> new Of(whose, new LinkedHashMap<>())).parts().putAll(parts);
        who.displayClientMessage(line(all.values()), true);
    }

    /** The tick is over: the next line starts anew. */
    void ticked() {
        now.clear();
    }

    /** {@code Doublet, Cloth: torn, Lining: packed; Cap, Lining: packed}. */
    static Component line(final Collection<Of> all) {
        final List<Component> out = new ArrayList<>();
        int left = MOST;
        for (final Of of : all) {
            if (left == 0) break;
            final List<Component> parts = of.parts().values().stream().limit(left).toList();
            left -= parts.size();
            out.add(of.whose() == null ? Wearing.listed(parts) : Component.translatable("haftandhelm.worn_line", of.whose(), Wearing.listed(parts)));
        }
        final MutableComponent line = Wearing.listed(out, "; ");
        return all.stream().mapToInt(of -> of.parts().size()).sum() > MOST ? line.append(", ...") : line;
    }
}
