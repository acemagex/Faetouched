package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /heddle look}, a client command (0.13.0, api-sketch-0.13.md, section 10.1; a branch of {@code /heddle} since 0.18.0, as
 * {@code /heddle timing}; was {@code /heddlelook}): the carving settings of {@code heddle-client.toml} set and saved from the game, with no restart,
 * so the author can compare them where he stands (his answer 92: "Let me toggle between all three"). With no word it shows
 * them. Registered always: they are the player's settings, not a test.
 */
final class LookCommand {

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("look").executes(this::show);
        words(root, "outline", "chip_outline", ClientConfig.CHIP_OUTLINE_WORDS);
        words(root, "guide", "guide_mode", ClientConfig.GUIDE_MODE_WORDS);
        words(root, "layer", "xray_layer", ClientConfig.XRAY_LAYER_WORDS);
        words(root, "draw", "body_draw", ClientConfig.BODY_DRAW_WORDS);
        words(root, "wireframe", "guide_wireframe", new String[] {"on", "off"});   // 0.16.1
        words(root, "edges", "guide_wireframe_edges", ClientConfig.WIREFRAME_EDGES_WORDS);   // 0.16.2
        root.then(Commands.literal("alpha").then(Commands.argument("alpha", DoubleArgumentType.doubleArg(0.1, 1.0))
                .executes(c -> set(c, "xray_alpha", String.format(Locale.ROOT, "%.2f", DoubleArgumentType.getDouble(c, "alpha"))))));
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, "heddlelook", root);
    }

    private void words(final LiteralArgumentBuilder<CommandSourceStack> root, final String word, final String key, final String[] values) {
        final LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(word);
        for (final String v : values) node.then(Commands.literal(v).executes(c -> set(c, key, v)));
        root.then(node);
    }

    private int set(final CommandContext<CommandSourceStack> ctx, final String key, final String value) {
        if (!ClientConfig.setCarving(key, value)) {
            ctx.getSource().sendFailure(Component.literal("[heddlelook] " + key + " cannot be " + value));
            return 0;
        }
        ctx.getSource().sendSystemMessage(Component.literal("[heddlelook] " + key + " = " + value + " (saved to config/heddle-client.toml)"));
        return 1;
    }

    private int show(final CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSystemMessage(Component.literal(String.format(Locale.ROOT,
                "[heddlelook] chip_outline %s, guide_mode %s, xray_layer %s, xray_alpha %.2f, guide_wireframe %s (%s edges), body_draw %s",
                ClientConfig.chipOutline(), ClientConfig.guideXray() ? "xray" : "tint", ClientConfig.xrayTarget() ? "target" : "cull",
                ClientConfig.xrayAlpha(), ClientConfig.guideWireframe() ? "on" : "off", ClientConfig.wireframeNearOnly() ? "near" : "all", ClientConfig.bodyBuffered() ? "buffer" : "immediate")));
        return 1;
    }
}
