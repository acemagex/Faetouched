package dev.acemagex.wicket.boot;

import java.util.List;
import java.util.function.Consumer;
import net.neoforged.fml.loading.LibraryFinder;
import net.neoforged.fml.loading.MavenCoordinate;
import net.neoforged.fml.loading.VersionInfo;
import net.neoforged.fml.loading.moddiscovery.locators.PathBasedLocator;
import net.neoforged.fml.loading.moddiscovery.locators.ProductionClientProvider;
import net.neoforged.fml.loading.targets.CommonServerLaunchHandler;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;

/**
 * NeoForge's server side, started from the files a player's game already has: they have the client's jar and no server's.
 * Minecraft's own start of a server is unchanged, its question about the terms included.
 */
public final class CastleServer extends CommonServerLaunchHandler {

    public CastleServer() {
        endWithTheGame();
    }

    @Override
    public String name() {
        return "wicketcastle";
    }

    @Override
    public void collectAdditionalModFileLocators(final VersionInfo v, final Consumer<IModFileCandidateLocator> out) {
        out.accept(new ProductionClientProvider(List.of(new MavenCoordinate("net.neoforged", "neoforge", "", "client", v.neoForgeVersion()))));
        out.accept(new PathBasedLocator("neoforge", LibraryFinder.findPathForMaven("net.neoforged", "neoforge", "", "universal", v.neoForgeVersion())));
    }

    /** From the first moment on: a game that crashes or is ended by force can't tell its castle, so the castle looks itself. */
    private static void endWithTheGame() {
        final String game = System.getProperty("wicket.game");
        if (game == null) return;
        final ProcessHandle found = ProcessHandle.of(Long.parseLong(game)).orElse(null);
        final Thread t = new Thread(() -> {
            if (found != null) found.onExit().join();
            // nothing in the castle is kept, so nothing has to be saved
            Runtime.getRuntime().halt(0);
        }, "Wicket: ends with the game");
        t.setDaemon(true);
        t.start();
    }
}
