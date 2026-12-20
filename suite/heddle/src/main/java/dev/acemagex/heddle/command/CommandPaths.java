package dev.acemagex.heddle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Where Heddle's commands live (0.18.0, B-201): every one under the single root {@code /heddle}, the client commands and
 * the test commands among them. A client command and a server command may share the root: NeoForge's client command
 * handler runs a typed line on the client first and passes it on to the server when the client's tree has no such word,
 * and merges both trees for suggestions. So a client root must never have a command of its own (a bare {@code /heddle}
 * would be answered, and swallowed, by the client).
 *
 * <p>{@link #under} registers a command beneath {@code /heddle} (through the words in {@code above}, such as
 * {@code test}) and registers the command's old root, from before 0.18.0, as an alias that only says what the command is
 * now called. The aliases go in the release after this one. Internal.
 */
public final class CommandPaths {

    /** The one root of every Heddle command. */
    public static final String ROOT = "heddle";

    private CommandPaths() {
    }

    /**
     * Registers {@code leaf} under {@code /heddle <above...>}.
     *
     * @param level the permission level the root asks for: 2 for a server command, 0 for a client command (a client
     *              command source has every level, but a root asking for none keeps the client's tree free of a check)
     * @param oldRoot the root this command had before 0.18.0, registered as an alias that names the new command
     * @param leaf the command's own node, named by its last word
     * @param above the words between {@code /heddle} and the command's own, in order (none for {@code /heddle cue})
     */
    public static void under(final CommandDispatcher<CommandSourceStack> dispatcher, final int level, final String oldRoot,
            final LiteralArgumentBuilder<CommandSourceStack> leaf, final String... above) {
        LiteralArgumentBuilder<CommandSourceStack> node = leaf;
        final StringBuilder now = new StringBuilder("/").append(ROOT);
        for (final String word : above) {
            now.append(' ').append(word);
        }
        now.append(' ').append(leaf.getLiteral());
        for (int i = above.length - 1; i >= 0; i--) {
            node = Commands.literal(above[i]).then(node);
        }
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(ROOT);
        if (level > 0) {
            root.requires(s -> s.hasPermission(level));
        }
        dispatcher.register(root.then(node));
        alias(dispatcher, level, oldRoot, now.toString());
    }

    /** {@link #under} with the one word {@code test} above the command: the author's checks, {@code /heddle test <leaf>}. */
    public static void underTest(final CommandDispatcher<CommandSourceStack> dispatcher, final int level, final String oldRoot,
            final LiteralArgumentBuilder<CommandSourceStack> leaf) {
        under(dispatcher, level, oldRoot, leaf, "test");
    }

    /** An old root that answers any line with the new name of the command, and does nothing else. */
    private static void alias(final CommandDispatcher<CommandSourceStack> dispatcher, final int level, final String oldRoot, final String now) {
        final String text = "[heddle] /" + oldRoot + " is now " + now + " (the old name is going away in the next release)";
        final int asked = "heddletest".equals(oldRoot) ? 4 : level;   // /heddletest asked for level 4
        dispatcher.register(Commands.literal(oldRoot).requires(s -> asked <= 0 || s.hasPermission(asked))
                .executes(c -> said(c.getSource(), text))
                .then(Commands.argument("rest", StringArgumentType.greedyString()).executes(c -> said(c.getSource(), text))));
    }

    private static int said(final CommandSourceStack source, final String text) {
        source.sendFailure(Component.literal(text));
        return 0;
    }
}
