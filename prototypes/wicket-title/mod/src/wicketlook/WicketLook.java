package wicketlook;

import dev.acemagex.wicket.start.Folder;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Trial of Wicket: in the game it plays the scene, on the lent server it only says who it is. See README.md. */
@Mod("wicketlook")
public final class WicketLook {
    static final Logger LOG = LoggerFactory.getLogger("WICKETLOOK");

    public WicketLook(Dist dist) {
        if (System.getenv("WICKETLOOK_DIR") == null) return;
        if (dist == Dist.CLIENT) { Scene.listen(); return; }
        // the castle that Wicket started by itself is left as it is
        if (System.getProperty("wicket.game") != null) return;
        put("pid.txt", String.valueOf(ProcessHandle.current().pid()));
        settings();
        // the test client has an offline name, and headless-test.js binds this server to 127.0.0.1
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> e.getServer().setUsesAuthentication(false));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerStartedEvent e) -> {
            e.getServer().getPlayerList().setUsingWhiteList(false);
            put("stands.txt", String.valueOf(System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime()));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            int t = e.getServer().getTickCount();
            if (t % 20 == 0 && Files.exists(shared("stop.txt"))) LOG.info("CASTLE OVER");
            Runtime r = Runtime.getRuntime();
            if (t % 100 == 0) LOG.info("tick {} players {} heap used {} MB of {}", t, e.getServer().getPlayerCount(), (r.totalMemory() - r.freeMemory()) >> 20, r.maxMemory() >> 20);
        });
    }

    /** The settings of Wicket's own castle, an empty world above all. The server reads them after its mods are there. The port stays the lender's. */
    private static void settings() {
        Path here = Path.of("").toAbsolutePath();
        try {
            String port = Files.readAllLines(here.resolve("server.properties")).stream().filter(l -> l.startsWith("server-port=")).findFirst().orElseThrow();
            Folder.settings(here, Integer.parseInt(port.substring(port.indexOf('=') + 1).trim()));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    static Path shared(String file) { return Path.of(System.getenv("WICKETLOOK_DIR"), file); }

    static void put(String file, String text) {
        try {
            Files.writeString(shared(file + ".part"), text);
            Files.move(shared(file + ".part"), shared(file), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
