package dev.acemagex.effluvia.test;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

/**
 * {@code /effluvia test ...}: the server rows. Each prints {@code [effluvia-test] <row> ok: ...} or
 * {@code [effluvia-test] <row> FAIL: ...}, which the lists in suite/effluvia/testing/ wait for.
 */
final class TestCommand {

    private static final Logger LOG = LogUtils.getLogger();

    /** Work that goes on over several ticks: true once it is finished. */
    private final List<Predicate<MinecraftServer>> running = new ArrayList<>();

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("effluvia").requires(s -> s.hasPermission(2)).then(Commands.literal("test")
                .then(Commands.literal("cloud").executes(c -> row("cloud", c.getSource(), CloudRows::cloud)))
                .then(Commands.literal("wakes").executes(c -> row("wakes", c.getSource(), CloudRows::wakes)))
                .then(Commands.literal("liquid").executes(c -> row("liquid", c.getSource(), CloudRows::liquid)))
                .then(Commands.literal("blast").executes(c -> row("blast", c.getSource(), CloudRows::blast)))
                .then(Commands.literal("data").executes(c -> row("data", c.getSource(), TestData::row)))
                .then(Commands.literal("blocks").executes(c -> row("blocks", c.getSource(), ReactionRows::blocks)))
                .then(Commands.literal("ticks").executes(c -> row("ticks", c.getSource(), ReactionRows::ticks)))
                .then(Commands.literal("bleach").executes(c -> row("bleach", c.getSource(), ReactionRows::bleach)))
                .then(Commands.literal("bursts").executes(c -> row("bursts", c.getSource(), ReactionRows::bursts)))
                .then(Commands.literal("conditions").executes(c -> row("conditions", c.getSource(), ReactionRows::conditions)))
                .then(Commands.literal("making").executes(c -> start(new ReactionRows.Making())))
                .then(Commands.literal("throwing").executes(c -> row("throwing", c.getSource(), CloudRows::throwing)))
                .then(Commands.literal("runs").executes(c -> start(LiveRows.runs())))
                .then(Commands.literal("hands").executes(c -> start(LiveRows.hands())))
                .then(Commands.literal("inside").executes(c -> start(LiveRows.inside())))
                .then(Commands.literal("collector").executes(c -> start(GearRows.collector())))
                .then(Commands.literal("filter").executes(c -> start(GearRows.filter())))
                .then(Commands.literal("mask").executes(c -> start(GearRows.mask())))
                .then(Commands.literal("lamp").executes(c -> start(GearRows.lamp())))
                .then(Commands.literal("sensor").executes(c -> start(GearRows.sensor())))
                .then(Commands.literal("giving").executes(c -> start(LandRows.giving())))
                .then(Commands.literal("pocket").executes(c -> start(LandRows.pocket())))
                .then(Commands.literal("values").executes(c -> start(ValueRow.values())))
                .then(Commands.literal("chain").executes(c -> start(LiveRows.chain())))
                .then(Commands.literal("keep").executes(c -> start(LiveRows.keep())))
                .then(Commands.literal("medium").executes(c -> start(LiveRows.medium())))
                .then(Commands.literal("api").executes(c -> start(LiveRows.api())))
                .then(Commands.literal("fan").executes(c -> start(FanRow.fan())))
                .then(Commands.literal("rig").executes(c -> start(LiveRows.rig())))
                .then(Commands.literal("between").executes(c -> start(LiveRows.between())))
                .then(Commands.literal("cells").executes(c -> row("cells", c.getSource(), CloudRows::cells)))
                .then(Commands.literal("cost").then(Commands.argument("block", ResourceLocationArgument.id()).executes(c -> row("cost", c.getSource(),
                        s -> CostRows.moves(s, BuiltInRegistries.BLOCK.get(ResourceLocationArgument.getId(c, "block")))))))
                .then(Commands.literal("ticktime").then(Commands.argument("ticks", IntegerArgumentType.integer(20, 2000)).then(Commands.argument("command", StringArgumentType.greedyString())
                        .executes(c -> start(new CostRows.TickTime(IntegerArgumentType.getInteger(c, "ticks"), StringArgumentType.getString(c, "command")))))))
                .then(Commands.literal("tablecost").executes(c -> row("tablecost", c.getSource(), CostRows::tables)))
                .then(Commands.literal("save").executes(c -> start(new SaveRow())))
                .then(Commands.literal("reload").executes(c -> row("reload", c.getSource(), SaveRow::afterRestart)))));
    }

    /** A row's check: what it saw, or an exception whose message says what is wrong. */
    interface Check {
        String run(MinecraftServer server);
    }

    private int row(final String name, final CommandSourceStack source, final Check check) {
        CloudRows.hold(source.getServer().overworld());
        running.add(new Predicate<>() {
            private int waited;

            @Override
            public boolean test(final MinecraftServer server) {
                if (!CloudRows.ready(server.overworld()) && waited++ < 600) {
                    return false;
                }
                say(name, check, server);
                return true;
            }
        });
        return 1;
    }

    private int start(final Predicate<MinecraftServer> work) {
        running.add(work);
        return 1;
    }

    static void say(final String name, final Check check, final MinecraftServer server) {
        try {
            LOG.info("[effluvia-test] {} ok: {}", name, check.run(server));
        } catch (final RuntimeException e) {
            LOG.error("[effluvia-test] {} FAIL: {}", name, e.getMessage(), e);
        }
    }

    static void require(final boolean good, final String otherwise) {
        if (!good) {
            throw new IllegalStateException(otherwise);
        }
    }

    void tick(final MinecraftServer server) {
        for (final Predicate<MinecraftServer> work : List.copyOf(running)) {
            if (work.test(server)) {
                running.remove(work);
            }
        }
    }

    void stopped() {
        running.clear();
    }
}
