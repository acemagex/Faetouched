package dev.acemagex.handandhearth.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.test.Rows;
import dev.acemagex.heddle.api.TestSwitch;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** {@code /handandhearth}: what the server holds, how a station stands, and places to try one. Operators only. */
public final class HearthCommands {

    private HearthCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("handandhearth").requires(s -> s.hasPermission(2));
        if (TestSwitch.on()) {
            root.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Hand and Hearth has no row " + row));
                        return 0;
                    }))));
        }
        dispatcher.register(root.then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("look").executes(c -> look(c.getSource())))
                .then(Commands.literal("trial").executes(c -> trial(c.getSource()))
                        .then(Commands.literal("site").executes(c -> site(c.getSource())))
                        .then(Commands.literal("surface").executes(c -> surface(c.getSource())))
                        .then(Commands.literal("vessel").executes(c -> vessel(c.getSource())))));
    }

    private static int look(final CommandSourceStack to) throws CommandSyntaxException {
        final List<Component> lines = Trial.look(to.getPlayerOrException()).orElse(null);
        if (lines == null) {
            to.sendFailure(Component.translatable("handandhearth.command.look.nothing"));
            return 0;
        }
        if (lines.isEmpty()) to.sendSuccess(() -> Component.translatable("handandhearth.command.look.empty"), false);
        lines.forEach(line -> to.sendSuccess(() -> line, false));
        return lines.size();
    }

    private static int trial(final CommandSourceStack to) throws CommandSyntaxException {
        if (!Trial.set(to.getPlayerOrException())) {
            to.sendFailure(Component.translatable("handandhearth.command.trial.no_room"));
            return 0;
        }
        to.sendSuccess(() -> Component.translatable("handandhearth.command.trial"), false);
        return 1;
    }

    private static int surface(final CommandSourceStack to) throws CommandSyntaxException {
        if (!Trial.surface(to.getPlayerOrException())) {
            to.sendFailure(Component.translatable("handandhearth.command.trial.surface.no_room"));
            return 0;
        }
        to.sendSuccess(() -> Component.translatable("handandhearth.command.trial.surface"), false);
        return 1;
    }

    private static int vessel(final CommandSourceStack to) throws CommandSyntaxException {
        if (!Trial.vessel(to.getPlayerOrException())) {
            to.sendFailure(Component.translatable("handandhearth.command.trial.vessel.no_room"));
            return 0;
        }
        to.sendSuccess(() -> Component.translatable("handandhearth.command.trial.vessel"), false);
        return 1;
    }

    private static int site(final CommandSourceStack to) throws CommandSyntaxException {
        if (!Trial.site(to.getPlayerOrException())) {
            to.sendFailure(Component.translatable("handandhearth.command.trial.site.no_room"));
            return 0;
        }
        to.sendSuccess(() -> Component.translatable("handandhearth.command.trial.site"), false);
        return 1;
    }

    private static int list(final CommandSourceStack to) {
        final Definitions<Item> data = HearthData.server().definitions();
        to.sendSuccess(() -> Component.translatable("handandhearth.command.list", data.stations().size(), data.processes().size(), HearthData.server().refused()), false);
        data.stations().keySet().stream().sorted().forEach(id -> to.sendSuccess(() -> Component.translatable("handandhearth.command.list.station",
                id.toString(), data.stations().get(id).clock().getSerializedName(), at(data, id)), false));
        return data.stations().size();
    }

    private static Component at(final Definitions<Item> data, final ResourceLocation station) {
        final String names = data.processes().entrySet().stream().filter(e -> e.getValue().at().contains(station)).map(e -> e.getKey().toString()).sorted().collect(Collectors.joining(", "));
        return names.isEmpty() ? Component.translatable("handandhearth.command.list.none") : Component.literal(names);
    }
}
