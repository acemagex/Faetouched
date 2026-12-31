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
        // from the first moment on: a game that crashes or is ended by force can't tell its castle
        final String game = System.getProperty("wicket.game");
        if (game != null) Watch.endWith(game);
    }

    @Override
    public String name() {
        // Mixin takes its side from this name: without "server" in it, no mod's mixins for a server apply, and nothing stops
        return "wicketcastleserver";
    }

    @Override
    public void collectAdditionalModFileLocators(final VersionInfo v, final Consumer<IModFileCandidateLocator> out) {
        out.accept(new ProductionClientProvider(List.of(new MavenCoordinate("net.neoforged", "neoforge", "", "client", v.neoForgeVersion()))));
        out.accept(new PathBasedLocator("neoforge", LibraryFinder.findPathForMaven("net.neoforged", "neoforge", "", "universal", v.neoForgeVersion())));
    }
}
