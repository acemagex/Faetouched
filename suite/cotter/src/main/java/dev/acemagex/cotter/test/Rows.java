package dev.acemagex.cotter.test;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.acemagex.cotter.Cotter;
import dev.acemagex.cotter.grade.GradeRows;
import dev.acemagex.cotter.pipe.PipeRows;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The server's own rows ({@code /cotter test row <name>}, testing/world.json): what only a running world with Create in it
 * shows. Under Heddle's test switch only, and so is the data pack beside them, which makes milk a gas and has recipes.
 */
public final class Rows {

    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();

    private Rows() {
    }

    public static void register(final IEventBus modBus) {
        PipeRows.put(ROWS);
        GradeRows.put(ROWS);
        modBus.addListener(EventPriority.LOWEST, RegisterHeddleEvent.class, PipeRows::registerHeddle);
        modBus.addListener(AddPackFindersEvent.class, e -> {
            if (e.getPackType() != PackType.SERVER_DATA) return;
            e.addPackFinders(Cotter.id("cotter_test"), PackType.SERVER_DATA, Component.literal("Cotter's test data"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        });
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, GradeRows::hear);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer().overworld()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("cotter").requires(s -> s.hasPermission(2))
                .then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ROWS.keySet(), b))
                        .executes(c -> {
                            final String name = StringArgumentType.getString(c, "row");
                            final Consumer<Scene> row = ROWS.get(name);
                            if (row == null) {
                                c.getSource().sendFailure(Component.literal("Cotter has no row " + name));
                                return 0;
                            }
                            final Scene s = new Scene(c.getSource().getServer().overworld(), name);
                            s.guard(() -> {
                                s.lay();
                                s.later(3, () -> row.accept(s));
                            });
                            return 1;
                        }))))));
    }
}
