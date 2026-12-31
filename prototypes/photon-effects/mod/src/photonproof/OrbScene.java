package photonproof;

import com.google.gson.JsonObject;
import dev.acemagex.gobo.client.SpellProject;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.EffectRun;
import dev.acemagex.heddle.api.client.ClientEffectHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Sheerie's orb, played by Heddle as the pack plays it: close by, from 15 blocks, by brightness, in flight, with shaders, and what twenty cost. */
final class OrbScene {

    private static final Path LIVE = Path.of("kubejs/assets/faetouched/heddle_effects");
    private static final ResourceLocation ORB = ResourceLocation.fromNamespaceAndPath("faetouched", "sheerie/linger");
    /** The colours of startup_scripts/faetouched_sheerie.js: gold, green, blue, violet. */
    private static final int[] COLOURS = {0xFFC45A, 0x86F28C, 0x6DBEFF, 0xB98CFF};
    private static final int BLUE = COLOURS[2];
    private static final List<ClientEffectHandle> held = new ArrayList<>();

    static void add(final Driver d) {
        write(d);
        d.command("fill -12 -60 8 12 -50 8 minecraft:air");
        d.command("fill -12 -61 8 12 -61 8 minecraft:grass_block");
        d.command("heddle effects live on");
        d.ticks(60);
        for (final boolean shaders : new boolean[]{false, true}) {
            final String with = shaders ? "-shaders" : "";
            d.client(() -> Driver.shaders(shaders));
            d.ticks(shaders ? 100 : 20);
            still(d, "8-close" + with, () -> put(new Vec3(0.5, -58.4, 2.7), BLUE, 7));
            still(d, "8-far" + with, () -> put(new Vec3(0.5, -58.2, 15.5), BLUE, 7));
            still(d, "8-colours" + with, () -> {
                for (int i = 0; i < 4; i++) put(new Vec3(2.9 - 1.6 * i, -58.4, 4.5), COLOURS[i], 7);
            });
            // waiting dimly, at rest, leading, beckoning
            still(d, "8-brightness" + with, () -> {
                final int[] glow = {5, 7, 12, 15};
                for (int i = 0; i < 4; i++) put(new Vec3(2.9 - 1.6 * i, -58.4, 4.5), BLUE, glow[i]);
            });
        }
        d.client(() -> Driver.shaders(false));
        d.ticks(20);
        flight(d);
        flicker(d);
    }

    /** What twenty cost a frame and a tick, against none. */
    static void addCost(final Driver d) {
        write(d);
        d.command("fill -12 -60 8 12 -50 8 minecraft:air");
        d.command("heddle effects live on");
        d.ticks(60);
        for (final boolean shaders : new boolean[]{false, true}) {
            d.client(() -> Driver.shaders(shaders));
            d.ticks(shaders ? 100 : 20);
            for (final int n : new int[]{0, 20, 20, 0, 0, 20, 20, 0}) cost(d, n, shaders);
        }
    }

    private static void write(final Driver d) {
        d.client(() -> {
            Files.createDirectories(LIVE);
            Files.createDirectories(Path.of("shots"));
            SpellProject.TYPE.saveProjectToFile(Orb.project(), new File("shots/sheerie.spellfx"));
            Files.copy(Path.of("shots/sheerie.spellfx"), LIVE.resolve("sheerie.spellfx"), StandardCopyOption.REPLACE_EXISTING);
        });
    }

    private static void still(final Driver d, final String shot, final Driver.Step begin) {
        final double[][] before = new double[1][];
        d.client(() -> {
            before[0] = Driver.shot("8-empty");
            begin.run();
        });
        d.ticks(40);
        d.client(() -> {
            final double[] seen = Driver.shot(shot);
            Driver.check(shot + " is seen, " + PlayerScene.sprites() + " sprites", PlayerScene.sprites() > 0 && seen[0] + seen[1] + seen[2] > before[0][0] + before[0][1] + before[0][2]);
            stop();
        });
        d.ticks(1);
        d.until(() -> PlayerScene.runs().isEmpty());
    }

    /** On something that flies as fast as a Sheerie leads, 0.32 blocks a tick: nothing may stay behind it. */
    private static void flight(final Driver d) {
        d.command("summon minecraft:armor_stand 7.5 -58.4 6.5 {Invisible:1b,Marker:1b,NoGravity:1b}");
        d.ticks(10);
        d.client(() -> {
            Entity stand = null;
            for (final Entity e : Minecraft.getInstance().level.entitiesForRendering()) if (e instanceof ArmorStand) stand = e;
            if (stand == null) throw new IllegalStateException("no armour stand to follow");
            held.add(HeddleClientApi.effects().start(EffectRun.timed(coloured(EffectCall.at(ORB, new Anchor.EntityPoint(stand.getUUID(), -1, Vec3.ZERO, new Vec3(0, 1, 0))), BLUE, 12), 1200)));
        });
        d.ticks(30);
        for (int i = 0; i < 40; i++) {
            d.command("execute as @e[type=minecraft:armor_stand] at @s run tp @s ~-0.32 ~ ~");
            if (i == 18 || i == 22) {
                final String shot = "8-flight-" + i;
                d.client(() -> Driver.shot(shot));
            }
        }
        d.command("kill @e[type=minecraft:armor_stand]");
        final int[] waited = {0};
        d.until(() -> PlayerScene.runs().isEmpty() || ++waited[0] > 100);
        d.client(() -> {
            Driver.check("the orb goes with what it was on", PlayerScene.runs().isEmpty());
            held.clear();
        });
    }

    /** While it waits it is dim and bright by turns, eight ticks each: the end of each half, after a few. */
    private static void flicker(final Driver d) {
        for (int half = 0; half < 8; half++) {
            final int glow = half % 2 == 0 ? 5 : 12;
            d.client(() -> {
                stop();
                put(new Vec3(0.5, -58.4, 2.7), BLUE, glow);
            });
            d.ticks(7);
            final String shot = "8-flicker-" + half + (glow == 5 ? "-dim" : "-bright");
            if (half > 4) d.client(() -> Driver.shot(shot));
        }
        d.client(OrbScene::stop);
        d.ticks(1);
        d.until(() -> PlayerScene.runs().isEmpty());
    }

    private static void cost(final Driver d, final int n, final boolean shaders) {
        d.client(() -> {
            for (int i = 0; i < n; i++) put(new Vec3(-5.5 + 3 * (i % 5), -59 + 0.8 * (i % 3), 5 + 2.5 * (i / 5)), COLOURS[i % 4], 7);
        });
        d.ticks(40);
        d.client(() -> {
            d.frameCount = 0;
            d.tickNanos = 0;
            d.tickCount = 0;
            d.frames = new long[200_000];
        });
        d.ticks(80);
        d.client(() -> {
            final long[] f = Arrays.copyOf(d.frames, d.frameCount);
            d.frames = null;
            Arrays.sort(f);
            final JsonObject o = new JsonObject();
            o.addProperty("orbs", n);
            o.addProperty("shaders", shaders);
            o.addProperty("frames", f.length);
            o.addProperty("sprites", PlayerScene.sprites());
            o.add("ms mean, middle, slowest 1%", Driver.rounded(Arrays.stream(f).average().orElse(0) / 1e6, f[f.length / 2] / 1e6, f[f.length * 99 / 100] / 1e6));
            o.add("ms a tick", Driver.rounded(d.tickNanos / 1e6 / d.tickCount));
            Driver.say(o);
            if (n > 0) Driver.shot("8-twenty" + (shaders ? "-shaders" : ""));
            stop();
        });
        d.ticks(1);
        d.until(() -> PlayerScene.runs().isEmpty());
        d.ticks(10);
    }

    private static void put(final Vec3 at, final int colour, final int glow) {
        held.add(HeddleClientApi.effects().start(EffectRun.timed(coloured(EffectCall.at(ORB, new Anchor.Point(Level.OVERWORLD, at, Optional.empty())), colour, glow), 1200)));
    }

    /** As startup_scripts/faetouched_sheerie.js does it: a dimmer one has darker colours and is a little smaller. */
    private static EffectCall coloured(final EffectCall call, final int colour, final int glow) {
        final double by = Math.pow(glow / 15.0, 0.8);
        return call.withColour(dimmed(colour, 0, by)).withSecond(dimmed(colour, 0.7, by)).withScale((float) (0.9 + 0.3 * glow / 15));
    }

    private static int dimmed(final int colour, final double white, final double by) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            final int part = colour >> shift & 0xFF;
            out = out << 8 | (int) Math.round((part + (255 - part) * white) * by);
        }
        return out;
    }

    private static void stop() {
        held.forEach(ClientEffectHandle::stop);
        held.clear();
    }

    private OrbScene() {
    }
}
