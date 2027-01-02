package doorlook;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.wicket.others.DoorSeen;
import dev.acemagex.wicket.others.Doors;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Trial of the castle's doorway: in the game it plays the scene, on the lent server it says who it is. See README.md. */
@Mod("doorlook")
public final class DoorLook {
    static final Logger LOG = LoggerFactory.getLogger("DOORLOOK");

    public DoorLook(IEventBus bus, Dist dist) {
        if (Boolean.getBoolean("doorlook.rows")) Rows.listen();
        if (System.getenv("DOORLOOK_DIR") == null) return;
        if (dist == Dist.CLIENT) {
            // in the pack Faetouched Fixes says so. Here not all of the mods that it names are there
            if ("land".equals(System.getenv("DOORLOOK_PART"))) bus.addListener((InterModEnqueueEvent e) -> InterModComms.sendTo("wicket", "true_map", () -> "world_preview"));
            Scene.listen(bus);
            return;
        }
        put("pid.txt", String.valueOf(ProcessHandle.current().pid()));
        // the test client has an offline name, and headless-test.js binds this server to 127.0.0.1
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> e.getServer().setUsesAuthentication(false));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStartedEvent e) -> e.getServer().getPlayerList().setUsingWhiteList(false));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("doorspot")
                .then(number("x").then(number("z").then(number("yaw").then(number("pitch").executes(c -> {
                    c.getSource().getPlayerOrException().teleportTo(c.getSource().getLevel(), of(c, "x"), 101, of(c, "z"), (float) of(c, "yaw"), (float) of(c, "pitch"));
                    return 1;
                })))))));
        others(bus);
        // it goes the way of the creatures on the screen, and not that of the blocks
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("doorthing").then(number("x").then(number("y").then(number("z").executes(c -> {
            var server = c.getSource().getServer();
            var at = server.createCommandSourceStack().withLevel(c.getSource().getLevel());
            server.getCommands().performPrefixedCommand(at, "kill @e[type=block_display]");
            server.getCommands().performPrefixedCommand(at, String.format(Locale.ROOT, "summon block_display %.1f %.1f %.1f {block_state:{Name:gold_block},brightness:{sky:15,block:15}}", of(c, "x"), of(c, "y"), of(c, "z")));
            return 1;
        }))))));
        // on a thread of its own: a castle that rests has no ticks, and hears no console
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> Thread.ofPlatform().daemon().name("the trial's end").start(() -> {
            try {
                while (!Files.exists(shared("stop.txt"))) Thread.sleep(500);
                LOG.info("CASTLE OVER");
                Thread.sleep(3000);
                e.getServer().halt(false);
            } catch (InterruptedException x) {
                LOG.info("the trial's end is not awaited any more");
            }
        }));
    }

    private static Guest watcher;

    /** Somebody else on this server, which the castle's own says nothing to of doors: here it is a server like any other. */
    private static void others(IEventBus bus) {
        Doors.listen(bus);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("doorwatch").then(number("x").then(number("z").then(number("yaw").executes(c -> {
            if (watcher == null) watcher = Guest.join(c.getSource().getServer(), "Watcher", true);
            watcher.stands(new Vec3(of(c, "x"), 101, of(c, "z")), (float) of(c, "yaw"));
            return 1;
        }))))));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("doorcomes").executes(c -> {
            watcher.comesByDoor();
            return 1;
        })));
        StringBuilder heard = new StringBuilder();
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
            List<DoorSeen> l = watcher == null ? List.of() : watcher.heard();
            if (l.isEmpty()) return;
            l.forEach(m -> heard.append(m.turn()).append(' ').append(m.sill()).append('\n'));
            put("heard.txt", heard.toString());
        });
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> number(String name) { return Commands.argument(name, DoubleArgumentType.doubleArg()); }
    private static double of(CommandContext<CommandSourceStack> c, String name) { return DoubleArgumentType.getDouble(c, name); }

    static Path shared(String f) { return Path.of(System.getenv("DOORLOOK_DIR")).resolve(f); }

    static void put(String f, String text) {
        try {
            Path part = shared(f + ".part");
            Files.writeString(part, text);
            Files.move(part, shared(f), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
