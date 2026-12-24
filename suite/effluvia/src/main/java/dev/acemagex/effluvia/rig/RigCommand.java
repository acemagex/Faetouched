package dev.acemagex.effluvia.rig;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.rig.RigPlan.Focus;
import dev.acemagex.effluvia.rig.RigPlan.Section;
import dev.acemagex.effluvia.world.GasService;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** {@code /effluvia rig ...}, the test rig, and {@code /effluvia put}, gas in the air. For operators. */
public final class RigCommand {

    /** What one cell, the one ahead of it and its four sides hold. */
    private static final int MOST_LAYERS = 48;
    /** {@code /effluvia put}: this far over the one who asks. */
    private static final int OVER = 3;

    private RigCommand() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> rig = Commands.literal("rig");
        rig.then(Commands.literal("all").executes(c -> build(c.getSource(), EnumSet.allOf(Section.class), Focus.ALL)));
        for (final Section s : Section.values()) {
            rig.then(Commands.literal(s.key()).executes(c -> build(c.getSource(), EnumSet.of(s), Focus.ALL)));
        }
        rig.then(Commands.literal("gas").then(id("gas", d -> d.gases().stream().map(GasFile::id))
                .executes(c -> focus(c.getSource(), new Focus(ResourceLocationArgument.getId(c, "gas").toString(), "")))));
        rig.then(Commands.literal("rule").then(id("rule", d -> d.reactions().stream().map(Reaction::id))
                .executes(c -> focus(c.getSource(), new Focus("", ResourceLocationArgument.getId(c, "rule").toString())))));
        rig.then(Commands.literal("clear").executes(c -> clear(c.getSource(), false))
                .then(Commands.literal("force").executes(c -> clear(c.getSource(), true))));
        dispatcher.register(Commands.literal("effluvia").requires(s -> s.hasPermission(2)).then(rig)
                .then(Commands.literal("put").then(id("gas", d -> d.gases().stream().map(GasFile::id))
                        .then(Commands.argument("layers", IntegerArgumentType.integer(1, MOST_LAYERS))
                                .executes(c -> put(c.getSource(), ResourceLocationArgument.getId(c, "gas"), IntegerArgumentType.getInteger(c, "layers")))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> id(final String name, final Function<Definitions, Stream<String>> ids) {
        return Commands.argument(name, ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ids.apply(GasService.INSTANCE.definitions()).map(ResourceLocation::parse), b));
    }

    private static int focus(final CommandSourceStack to, final Focus on) {
        final Definitions d = GasService.INSTANCE.definitions();
        if (!on.gas().isEmpty() && d.gasIndex(on.gas()) < 0) {
            return refuse(to, "Effluvia runs no gas " + on.gas());
        }
        if (!on.rule().isEmpty() && d.reactions().stream().noneMatch(r -> r.id().equals(on.rule()))) {
            return refuse(to, "Effluvia runs no reaction " + on.rule());
        }
        return build(to, EnumSet.allOf(Section.class), on);
    }

    private static int refuse(final CommandSourceStack to, final String why) {
        to.sendFailure(Component.literal(why));
        return 0;
    }

    private static int build(final CommandSourceStack to, final Set<Section> sections, final Focus on) {
        final Rig.Outcome done = new Rig(to.getLevel()).build(BlockPos.containing(to.getPosition()), sections, on);
        final StringBuilder text = new StringBuilder();
        if (done.refused() != null) {
            text.append("The gas rig was not built: ").append(done.refused());
        } else {
            text.append("Gas rig: ").append(done.plan().chambers().size()).append(" chambers at ").append(done.box())
                    .append(". What stood there is gone. The gas sleeps until you break a chamber's red block, or a random tick finds it")
                    .append(" (/gamerule randomTickSpeed 0 stops those). /effluvia rig clear takes the rig away.");
            if (done.plan().chambers().stream().anyMatch(c -> c.reach > 0)) {
                text.append("\nSome chambers explode, up to ").append(done.plan().blastGap).append(" blocks away: test in creative, on cleared ground.");
            }
            if (done.left() != null) {
                text.append("\nThe rig before it, at ").append(done.left()).append(", had lost its first corner. What is left of it stays.");
            }
        }
        done.plan().missing.forEach(m -> text.append("\nNo chamber for ").append(m));
        if (done.refused() != null) {
            return refuse(to, text.toString());
        }
        to.sendSuccess(() -> Component.literal(text.toString()), true);
        return done.plan().chambers().size();
    }

    private static int clear(final CommandSourceStack to, final boolean force) {
        final Rig.Outcome done = new Rig(to.getLevel()).clear(force);
        if (done.refused() != null) {
            return refuse(to, "Nothing was cleared: " + done.refused());
        }
        to.sendSuccess(() -> Component.literal("The gas rig at " + done.box() + " is cleared."), true);
        return 1;
    }

    private static int put(final CommandSourceStack to, final ResourceLocation gas, final int layers) {
        final int number = GasService.INSTANCE.definitions().gasIndex(gas.toString());
        if (number < 0) {
            return refuse(to, "Effluvia runs no gas " + gas);
        }
        final BlockPos at = BlockPos.containing(to.getPosition()).above(OVER);
        final int left = GasService.INSTANCE.of(to.getLevel()).add(at.getX(), at.getY(), at.getZ(), number, layers, to.getLevel().getGameTime());
        if (left == layers) {
            return refuse(to, "There is no room for gas at " + at.toShortString());
        }
        to.sendSuccess(() -> Component.literal((layers - left) + " layers of " + gas + " at " + at.toShortString() + (left > 0 ? "; " + left + " found no room" : "")), true);
        return layers - left;
    }
}
