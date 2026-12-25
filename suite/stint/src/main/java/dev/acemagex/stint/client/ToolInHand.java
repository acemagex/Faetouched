package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.stint.data.HandRule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;

/**
 * Whether this player holds what a carving asks for (0.24.0), worked out here from the rules the server sent, which it asks
 * itself of every chip. So no chip is shown as cut that the server would refuse. Client thread.
 */
final class ToolInHand {

    static final ToolInHand INSTANCE = new ToolInHand();

    /** The rules read, by what was sent. */
    private final Map<List<String>, HandRule> read = new HashMap<>();
    /** The hotbar slot the server was last told of; -1 before the first tick. */
    private int told = -1;

    private ToolInHand() {
    }

    /** Why what the player holds will not do, as the rule says it; empty when it does, or when nothing is asked. */
    Optional<Component> lacks(final List<String> sent) {
        final Minecraft mc = Minecraft.getInstance();
        if (sent.isEmpty() || mc.player == null || mc.level == null) return Optional.empty();
        return read.computeIfAbsent(sent, s -> HandRule.read(s, HeddleApi.rules(mc.level.registryAccess())))
                .lacks(RuleContext.of(mc.level).actor(mc.player).item(mc.player.getMainHandItem()).build());
    }

    /** A tick begins, in which the game tells the server of the slot chosen by now. */
    void tick() {
        final LocalPlayer p = Minecraft.getInstance().player;
        told = p == null ? -1 : p.getInventory().selected;
    }

    /**
     * Before a chip goes out: the server hears of the slot it was cut with first. The game itself says so only at its next
     * tick, and the chip could get there before.
     */
    void tell() {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.getInventory().selected == told) return;
        told = p.getInventory().selected;
        p.connection.send(new ServerboundSetCarriedItemPacket(told));
    }

    void clear() {
        read.clear();
        told = -1;
    }
}
