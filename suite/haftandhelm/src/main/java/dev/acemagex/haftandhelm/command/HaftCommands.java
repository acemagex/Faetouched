package dev.acemagex.haftandhelm.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.acemagex.haftandhelm.data.Build;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.data.Trait;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** {@code /haftandhelm}: what is loaded, what the held tool's parts are like, and a way to wear them for a test. */
public final class HaftCommands {

    private static final SimpleCommandExceptionType NOT_ONE = new SimpleCommandExceptionType(Component.literal("Hold a tool that a haftandhelm tool file names"));

    private HaftCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node(final Supplier<Catalog> catalog, final Wearing wearing) {
        return Commands.literal("haftandhelm")
                .then(Commands.literal("list").executes(c -> list(c, catalog.get())))
                .then(Commands.literal("held").executes(c -> held(c, wearing)))
                .then(Commands.literal("wear").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(heldTool(c, wearing).parts().keySet(), b))
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg()).executes(c -> wear(c, wearing)))));
    }

    /** What was read and what was refused. Returns the number of tool files. */
    private static int list(final CommandContext<CommandSourceStack> c, final Catalog catalog) {
        say(c, "parts: " + catalog.parts().keySet());
        for (final Tool t : catalog.tools().values()) say(c, "tool " + t.id() + ": " + t.items() + ", parts " + t.parts().keySet());
        for (final Piece p : catalog.pieces().values()) say(c, "piece " + p.id() + ": " + p.place() + " " + p.shape() + ", parts " + p.parts().keySet());
        for (final Trait t : catalog.traits().values()) say(c, "trait " + t.id() + ": " + t.name() + (t.places().isEmpty() ? "" : ", at " + t.places()));
        for (final Build b : catalog.builds().values()) say(c, "build " + b.id() + ": " + b.of() + (b.mayHave().isEmpty() ? "" : ", may have " + b.mayHave()) + ", makes " + b.makes());
        for (final Mend m : catalog.mends().values()) say(c, "mend " + m.id() + " (" + m.where().key() + "): " + m.parts() + " to " + m.to());
        for (final Cause.On on : Cause.On.values()) say(c, "causes of " + on.key() + ": " + catalog.causes(on).stream().map(Cause::id).toList());
        catalog.refused().forEach((file, why) -> say(c, "refused " + file + ": " + why));
        return catalog.tools().size();
    }

    /** Each part of the held tool, its state and its wear. Returns the number of parts. */
    private static int held(final CommandContext<CommandSourceStack> c, final Wearing wearing) throws CommandSyntaxException {
        final Tool tool = heldTool(c, wearing);
        final ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
        final Wear wear = wearing.wearOf(stack);
        say(c, tool.id().toString());
        final MadeOf made = wearing.madeOf(stack);
        for (final MadeOf.In in : made.pieces()) say(c, "made of " + in.place() + ": " + in.stack());
        for (final Wearing.Has has : wearing.traits(stack, wearing.catalog(c.getSource().getLevel()), c.getSource().getLevel())) say(c, "trait " + has.trait().id() + " at " + has.place());
        wearing.lasts(stack).forEach((place, times) -> say(c, place + " lasts " + times + " times as long"));
        if (made.unread()) say(c, "made of something that cannot be read now: " + made);
        for (final String place : tool.parts().keySet()) say(c, line(tool, wear, place));
        return tool.parts().size();
    }

    /** Wears one part of the held tool; a negative amount mends it. */
    private static int wear(final CommandContext<CommandSourceStack> c, final Wearing wearing) throws CommandSyntaxException {
        final Tool tool = heldTool(c, wearing);
        final String place = StringArgumentType.getString(c, "part");
        if (!tool.parts().containsKey(place)) {
            c.getSource().sendFailure(Component.literal("It has no part " + place + ": " + tool.parts().keySet()));
            return 0;
        }
        final ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
        final Wear now = wearing.wearOf(stack).plus(tool, Map.of(place, DoubleArgumentType.getDouble(c, "amount")));
        wearing.setWear(stack, now);
        say(c, line(tool, now, place));
        return 1;
    }

    private static String line(final Tool tool, final Wear wear, final String place) {
        final PartWear own = wear.part(place);
        return String.format(Locale.ROOT, "%s: %s (%.2f of %.2f)%s", place, wear.state(tool, place).id(), own.wear(), own.of(tool.parts().get(place).most()),
                own.lost() == 0 && own.marks().isEmpty() ? "" : String.format(Locale.ROOT, ", %.1f%% ground away, marks %s", own.lost() * 100, own.marks()));
    }

    /** The tool file of what the player holds, or a refusal. */
    private static Tool heldTool(final CommandContext<CommandSourceStack> c, final Wearing wearing) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        return wearing.toolOf(p.getMainHandItem(), p.level()).orElseThrow(NOT_ONE::create);
    }

    private static void say(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }
}
