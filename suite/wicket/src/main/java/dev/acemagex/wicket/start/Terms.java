package dev.acemagex.wicket.start;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/**
 * Minecraft's terms for running its server. Its server reads the player's yes from {@code eula.txt} in its folder and stops
 * without one, so that file is the only place the yes is kept. Nobody but the player gives it: {@link #accept} is called by
 * their click on the page and by nothing else.
 */
public final class Terms {

    private Terms() {
    }

    public static boolean accepted(final Path castle) {
        final Properties p = new Properties();
        try (InputStream in = Files.newInputStream(castle.resolve("eula.txt"))) {
            p.load(in);
        } catch (final IOException | IllegalArgumentException e) {
            return false;
        }
        return Boolean.parseBoolean(p.getProperty("eula", "false"));
    }

    public static void accept(final Path castle) throws IOException {
        Files.createDirectories(castle);
        Files.write(castle.resolve("eula.txt"), List.of("# Accepted by the player in the game, on Wicket's page with Minecraft's terms (https://aka.ms/MinecraftEULA)", "eula=true"));
    }
}
