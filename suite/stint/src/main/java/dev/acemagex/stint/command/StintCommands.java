package dev.acemagex.stint.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * {@code /stint} (permission level 2): {@code inspect}, {@code reset}, {@code complete} and {@code prune} at a position
 * or an entity, {@code prune unloadable}, and under the test switch ({@code -Dstint.test=true}, or Heddle's) {@code test bulk <n>} and
 * {@code test save}. Each returns a number (1 done, 0 nothing there; {@code prune unloadable} and the tests a count).
 */
public final class StintCommands {

    private StintCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> d, final Supplier<Engine> engine) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("stint").requires(s -> s.hasPermission(2));
        for (final String verb : List.of("inspect", "reset", "complete", "prune")) {
            root.then(Commands.literal(verb)
                    .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> at(c, engine, verb, BlockPosArgument.getLoadedBlockPos(c, "pos"), null)))
                    .then(Commands.literal("entity").then(Commands.argument("entity", EntityArgument.entity())
                            .executes(c -> at(c, engine, verb, null, EntityArgument.getEntity(c, "entity"))))));
        }
        root.then(Commands.literal("prune").then(Commands.literal("unloadable").executes(c -> pruneUnloadable(c, engine.get()))));
        if (Stint.TEST) {
            root.then(Commands.literal("test")
                    .then(Commands.literal("bulk").then(Commands.argument("n", IntegerArgumentType.integer(1, 100000)).executes(c -> bulk(c, engine.get(), IntegerArgumentType.getInteger(c, "n")))))
                    .then(Commands.literal("save").executes(c -> save(c, engine.get())))
                    .then(Commands.literal("clear_bulk").executes(c -> clearBulk(c, engine.get())))
                    .then(Commands.literal("reload").executes(c -> {
                        final int n = Stint.reloadForTest();
                        c.getSource().sendSuccess(() -> Component.literal("stint test: data read again, " + n + " target files"), true);
                        return n;
                    }))
                    // 0.7.0: the carving and tracing rows, and the author's setup
                    .then(Commands.literal("row").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                        final String name = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name");
                        final boolean known = dev.acemagex.stint.test.LiveRows.run(c.getSource().getServer().overworld(), name)
                                || dev.acemagex.stint.test.CarveRows.run(c.getSource().getServer().overworld(), name);
                        if (!known) c.getSource().sendFailure(Component.literal("stint test: no row " + name));
                        return known ? 1 : 0;
                    })))
                    .then(Commands.literal("carve").executes(c -> dev.acemagex.stint.test.CarveSetup.run(c.getSource())))
                    .then(Commands.literal("restart").executes(c -> {
                        final int n = Stint.restartForTest();
                        c.getSource().sendSuccess(() -> Component.literal("stint test: restarted on " + n + " records read back"), true);
                        return n;
                    })));
        }
        d.register(root);
    }

    private static int at(final CommandContext<CommandSourceStack> c, final Supplier<Engine> engines, final String verb, final BlockPos pos, final Entity entity)
            throws CommandSyntaxException {
        final Engine e = engines.get();
        if (e == null) return 0;
        final Optional<Rec> r = entity != null ? e.file().of(entity.getUUID()) : e.file().at(c.getSource().getLevel().dimension(), pos);
        if (r.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("stint.command.none"));
            return 0;
        }
        final Optional<ServerPlayer> player = Optional.ofNullable(c.getSource().getPlayer());
        // 0.9.0: a live session ends only with its zone loaded, so its mechanic can put the place in order
        if ((verb.equals("reset") || verb.equals("complete")) && e.unreachable(r.get())) {
            c.getSource().sendFailure(Component.translatable("stint.command.load_first"));
            return 0;
        }
        switch (verb) {
            case "inspect" -> describe(c.getSource(), e.view(r.get()));
            case "reset" -> {
                e.end(r.get(), StintEndReason.RESET_BY_COMMAND, Optional.empty(), player);
                c.getSource().sendSuccess(() -> Component.translatable("stint.command.reset", r.get().identity().asKey()), true);
            }
            case "complete" -> {
                e.completeByCommand(r.get(), player);
                c.getSource().sendSuccess(() -> Component.translatable("stint.command.complete", r.get().identity().asKey()), true);
            }
            case "prune" -> {
                e.prune(r.get());
                c.getSource().sendSuccess(() -> Component.translatable("stint.command.prune", r.get().identity().asKey()), true);
            }
            default -> {
                return 0;
            }
        }
        return 1;
    }

    private static void describe(final CommandSourceStack src, final RecordView v) {
        final Function<String, Component> line = Component::literal;
        src.sendSuccess(() -> line.apply(v.identity().asKey() + " from " + v.targetFile() + (v.released() ? " (released)" : " playing " + v.sequence().map(ResourceLocation::toString).orElse("?"))), false);
        src.sendSuccess(() -> line.apply("  numbers " + v.numbers() + ", members " + v.target().members().size() + ", holders " + v.holders().size()
                + ", inputs " + v.inputs().size() + ", begun at " + v.begun()), false);
        for (final StepView s : v.steps()) {
            src.sendSuccess(() -> line.apply("  " + s.id() + " (" + s.type() + (s.optional() ? ", optional" : "") + "): " + s.state()
                    + (s.score().isPresent() ? " " + s.score().getAsDouble() : "") + (s.deadline().isPresent() ? " deadline " + s.deadline().getAsLong() : "")
                    + s.reason().map(x -> " (" + x + ")").orElse("")), false);
        }
    }

    private static int pruneUnloadable(final CommandContext<CommandSourceStack> c, final Engine e) {
        if (e == null) return 0;
        final List<Rec> gone = e.file().all().stream().filter(r -> e.data().target(r.file).isEmpty()).toList();
        gone.forEach(e::prune);
        c.getSource().sendSuccess(() -> Component.translatable("stint.command.prune_unloadable", gone.size()), true);
        return gone.size();
    }

    /** Test only: {@code n} released records of a test kind spread far from anything, so the file can be timed with 5,000. */
    private static int bulk(final CommandContext<CommandSourceStack> c, final Engine e, final int n) {
        if (e == null) return 0;
        final ResourceLocation kind = ResourceLocation.fromNamespaceAndPath("stint", "test_bulk");
        for (int i = 0; i < n; i++) {
            final BlockPos p = new BlockPos(100000 + (i % 100) * 3, -60, 100000 + (i / 100) * 3);
            final Rec r = new Rec(new Target(TargetIdentity.of(kind, c.getSource().getLevel().dimension(), new TargetId.AtBlock(p)), List.of(p)),
                    ResourceLocation.fromNamespaceAndPath("stint", "test_bulk"), e.now());
            r.released = true;
            r.numbers.put("richness", (double) (i % 101));
            e.file().put(r);
        }
        c.getSource().sendSuccess(() -> Component.literal("stint test: " + n + " records added; the file holds " + e.file().size()), true);
        return e.file().size();
    }

    /** Test only: writes the overworld's data storage now and says how long it took, in milliseconds. */
    private static int save(final CommandContext<CommandSourceStack> c, final Engine e) {
        if (e == null) return 0;
        e.file().setDirty();
        final long t0 = System.nanoTime();
        e.server().overworld().getDataStorage().save();
        final long ms = (System.nanoTime() - t0) / 1_000_000;
        c.getSource().sendSuccess(() -> Component.literal("stint test: saved " + e.file().size() + " records in " + ms + " ms"), true);
        return (int) Math.min(Integer.MAX_VALUE, ms);
    }

    private static int clearBulk(final CommandContext<CommandSourceStack> c, final Engine e) {
        if (e == null) return 0;
        final List<Rec> bulk = e.file().all().stream().filter(r -> r.file.equals(ResourceLocation.fromNamespaceAndPath("stint", "test_bulk"))).toList();
        bulk.forEach(e::prune);
        return bulk.size();
    }
}
