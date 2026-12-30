package dev.acemagex.gobo.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** {@code /gobo}: the editor as it was left. {@code /gobo open <id>}: a spell file. {@code /gobo new <id>}: a new one, saved nowhere yet. */
final class GoboCommand {

    private GoboCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("gobo")
                .executes(c -> open(c, null, e -> { }))
                .then(Commands.literal("open").then(Commands.argument("spell", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(SpellEditor.places().all(), b))
                        .executes(c -> file(c, false))))
                .then(Commands.literal("new").then(Commands.argument("spell", ResourceLocationArgument.id()).executes(c -> file(c, true)))));
    }

    private static int file(final CommandContext<CommandSourceStack> c, final boolean fresh) {
        final ResourceLocation id = c.getArgument("spell", ResourceLocation.class);
        // the game puts its own namespace where none was typed
        if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return refuse(c, Component.translatable("gobo.command.namespace"));
        if (HeddleClientApi.spellFiles().folders().isEmpty()) return refuse(c, Component.translatable("gobo.command.no_folder"));
        final Path file = SpellEditor.places().file(id);
        if (Files.exists(file) == fresh) return refuse(c, Component.translatable(fresh ? "gobo.command.there" : "gobo.command.not_there", id.toString()));
        return open(c, id.getNamespace(), e -> {
            if (fresh) e.begin(file);
            else e.fileMenu.openProject(file.toFile());
        });
    }

    private static int refuse(final CommandContext<CommandSourceStack> c, final Component why) {
        c.getSource().sendFailure(why);
        return 0;
    }

    /** A moment later: the chat, from which the command came, closes after it and would take the window along. */
    private static int open(final CommandContext<CommandSourceStack> c, @Nullable final String namespace, final Consumer<SpellEditor> then) {
        if (HeddleClientApi.spellFiles().folders().isEmpty()) return refuse(c, Component.translatable("gobo.command.no_folder"));
        Minecraft.getInstance().tell(() -> SpellEditor.open(namespace, then));
        return 1;
    }
}
