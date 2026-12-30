package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.api.SizeChange;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Growing back by oneself: by a key, or by {@code /dwindle grow}, which needs no permission. It costs nothing, and it works wherever they
 * are and whatever they do (docs/growing.md).
 */
public final class WayBack {

    /** The name of the key in the game's own list of controls. */
    public static final String KEY = "key.dwindle.grow";

    /** Ticks between two answers to one player's key. */
    private static final int BETWEEN = 10;
    private static final Map<ServerPlayer, Integer> ANSWERED = new WeakHashMap<>();

    private WayBack() {
    }

    /** The key as this player has set it, for a text. */
    public static Component key() {
        return Component.keybind(KEY);
    }

    /** The key was pressed. Somebody of normal size presses it for nothing. */
    public static void pressed(final ServerPlayer player) {
        final Integer last = ANSWERED.get(player);
        if (last != null && player.tickCount >= last && player.tickCount - last < BETWEEN) return;
        ANSWERED.put(player, player.tickCount);
        final SizeChange came = DwindleApi.grow(player);
        if (came == SizeChange.BACK) player.displayClientMessage(Component.translatable("dwindle.grown.back"), false);
        else if (came == SizeChange.HOME) player.displayClientMessage(Component.translatable("dwindle.grown.home"), false);
        else if (came == SizeChange.STILL_SMALL) player.displayClientMessage(Component.translatable("dwindle.grown.still_small"), false);
    }

    /** Says how to come back, to one who has just become tiny or comes in tiny. */
    public static void tells(final ServerPlayer player) {
        player.displayClientMessage(Component.translatable("dwindle.way_back", key()), false);
    }
}
