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
import net.minecraft.world.level.Level;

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
    /** Whether that came from here, so that the game does not know of it. */
    private boolean ahead;

    private ToolInHand() {
    }

    /** Why what the player holds will not do, as the rule says it; empty when it does, or when nothing is asked. */
    Optional<Component> lacks(final List<String> sent) {
        final Minecraft mc = Minecraft.getInstance();
        if (sent.isEmpty() || mc.player == null || mc.level == null) return Optional.empty();
        return rule(sent, mc.level).lacks(RuleContext.of(mc.level).actor(mc.player).item(mc.player.getMainHandItem()).build());
    }

    private HandRule rule(final List<String> sent, final Level level) {
        return read.computeIfAbsent(sent, s -> HandRule.read(s, HeddleApi.rules(level.registryAccess())));
    }

    /** What the player holds, beside what is asked (0.33.0). A rule this client cannot read asks nothing. */
    WorkWords.Hand hand(final List<String> sent) {
        final Level level = Minecraft.getInstance().level;
        if (sent.isEmpty() || level == null || rule(sent, level).parts().isEmpty()) return WorkWords.Hand.UNASKED;
        return lacks(sent).isPresent() ? WorkWords.Hand.LACKS : WorkWords.Hand.FITS;
    }

    /** A tick begins, in which the game tells the server of the slot chosen by now. */
    void tick() {
        final LocalPlayer p = Minecraft.getInstance().player;
        // back at the slot the game told of last, it sees no change and says nothing: the server would stay at the one told of here
        if (p != null && ahead && p.getInventory().selected != told) p.connection.send(new ServerboundSetCarriedItemPacket(p.getInventory().selected));
        ahead = false;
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
        ahead = true;
        p.connection.send(new ServerboundSetCarriedItemPacket(told));
    }

    void clear() {
        read.clear();
        told = -1;
        ahead = false;
    }
}
