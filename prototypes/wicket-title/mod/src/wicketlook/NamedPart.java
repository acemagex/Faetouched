package wicketlook;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.wicket.client.flight.Air;
import dev.acemagex.wicket.client.flight.View;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.flight.Way;
import dev.acemagex.wicket.room.Building;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.zip.ZipFile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/**
 * A castle with a name and perhaps a picture of its own, in the whole pack: the picture while it is made, both ways in, a look at each
 * of its rooms, its boat, the fall into its clouds, the way back from a world, and the castle built on and saved. What is to be seen
 * where says a file that its generator writes (tour.json): `views`, `way` (free air from the hall to the boat), `boat`, `over`.
 */
final class NamedPart extends FlightPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String NAME = System.getenv("WICKETLOOK_CASTLE");
    /** Only the way in and the views. */
    private static final boolean VIEWS = "yes".equals(System.getenv("WICKETLOOK_VIEWS"));
    private static final BlockPos MARK = new BlockPos(0, 104, 8), FLOOR = new BlockPos(0, 100, 6), DOORWAY = new BlockPos(0, 104, 44);
    /** How far loading must be for a picture of it. What a lent castle does goes unseen from 0.4 on, until it stands: the last is the full light right before the flight. */
    private static final double[] SHOWN = {0.02, 0.3, 1};

    private final Scene s;
    private final JsonObject tour;
    private static final int ROUNDS = 4;
    private int shown, asked;
    /** The times of the pictures at one view, and the views with their usual one. */
    private final List<Double> here = new ArrayList<>();
    private final List<String> slow = new ArrayList<>();
    private long last;
    private double thickest;
    private Vec3 sat;
    private int at;

    NamedPart(Scene s) {
        super(s, false);
        this.s = s;
        try { tour = JsonParser.parseString(Files.readString(WicketLook.shared("tour.json"))).getAsJsonObject(); } catch (IOException x) { throw new IllegalStateException(x); }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> {
            final long now = System.nanoTime();
            if (last != 0) here.add((now - last) / 1e6);
            last = now;
            if (shown < SHOWN.length && (Scene.is("WakingScreen") ? progress(MC.screen) : flies() && List.of("LAND", "LOOKS", "REST").contains(stage()) ? progress(get(MC.screen, "waking")) : -1) >= SHOWN[shown]) Scene.shot("waking-" + SHOWN[shown++]);
        });
    }

    @Override
    void play() {
        s.first();
        s.act("begin", this::clear);
        s.lend();
        s.until("the way in begins", 420, FlightPart::flies);
        ends("the way in", 90);
        s.act("look", () -> {
            Scene.fact("the castle's file is the one that was asked for", castle().mods().size() > 3, castle().mods());
            Scene.fact("the picture was seen on the way", shown == SHOWN.length, shown + " pictures of it");
            Scene.fact("the way in: all of it, in its order", inOrder() && furthest > 9.5, stages + ", up to second " + furthest);
            Scene.fact("the way in: the picture goes only once all of the land is there", missing == 0, missing + " chunks are missing");
            Scene.fact("at its end: the player looks out of their own eyes, on the floor of the hall", isTheirs() && MC.player.onGround() && MC.player.position().distanceTo(castle().arrives()) < 0.6, eyes());
            Scene.fact("at its end: the gate stands open", MC.level.getBlockState(DOORWAY).isAir(), MC.level.getBlockState(DOORWAY));
            whole("the way in");
            times("the way in");
            memory("in the castle");
            Scene.shot("hall");
            MC.player.setYRot(0);
        });
        s.ticks(20);
        s.act("the hall, looking back", () -> { Scene.shot("hall-back"); MC.player.setYRot(180); });
        if (VIEWS) {
            s.section++;
            look();
            s.section++;
            world();
            return;
        }

        s.section++;
        again("sampled", Watch.SAMPLES, "long", LONG);
        s.act("look", () -> {
            Scene.fact("every picture: none is black", darkest > BLACK, "the darkest has " + round(darkest) + " of 255");
            Scene.fact("every picture: no cut, the first of the player's own eyes neither", cut(steps) == null, steps.size() + " steps, the largest " + largest(steps) + (cut(steps) == null ? "" : ", a cut " + told(cut(steps))));
        });
        s.section++;
        again("for its pictures", Watch.PICTURES, "long", new double[] {-1.35, -0.7, 0, 1, 2, 3.8, 5.2, 6.4, 7.5, 8.6, 9.6});
        s.section++;
        again("the short way", Watch.TIMES, "short", SHORT);
        s.act("look", () -> { Scene.fact("the short way: all of it", furthest > 2 && furthest < 2.8 && missing == 0, "up to second " + furthest); times("the short way"); });
        again("the short way, for its pictures", Watch.PICTURES, "short", SHORT);

        s.section++;
        look();
        s.section++;
        water();
        s.section++;
        world();
        s.section++;
        builds();
    }

    /** Whether this run is of a castle with a name. */
    static boolean isAsked() { return NAME != null; }

    /** The same castle on a server of Wicket's own: a world through its door and back, and out of the game by its boat. */
    void start(final DoorPart door) {
        s.act("begin", this::clear);
        door.start();
        s.section++;
        s.act("look", () -> {
            Scene.fact("the castle's file is the one that was asked for", castle().mods().size() > 3, castle().mods());
            Scene.fact("the picture was seen on the way", shown == SHOWN.length, shown + " pictures of it");
            NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, e -> {
                Scene.fact("the boat: the game ends with it, by itself", MC.player != null && MC.player.getVehicle() instanceof Boat, "");
                Scene.line("end");
            });
        });
        aboard();
        s.until("the game ends", 20, () -> false);
    }

    /** From every place that the generator names, by the camera alone: the player stays where they are. */
    private void look() {
        for (final JsonElement e : tour.getAsJsonArray("views")) view(e.getAsJsonObject(), "view-");
        over();
        names("");
        skies("");
        s.act("the shader pack is switched off", () -> { Scene.fact("the views: with a shader pack", DoorPart.packInUse(), ""); DoorPart.shaders(false); });
        s.ticks(160);
        for (final JsonElement e : tour.getAsJsonArray("views")) if (tour.getAsJsonArray("plain").contains(e.getAsJsonObject().get("name"))) view(e.getAsJsonObject(), "plain-");
        skies("plain-");
        names("plain-");
        s.act("free", () -> {
            Scene.fact("the plain views: without one", !DoorPart.packInUse(), "");
            DoorPart.shaders(true);
            View.free();
            slow.sort((a, b) -> Double.compare(Double.parseDouble(b.split(" ")[0]), Double.parseDouble(a.split(" ")[0])));
            Scene.fact("the views: each was seen", slow.size() == asked, slow.size() + " of " + asked + ", the slowest: " + String.join(", ", slow.subList(0, Math.min(12, slow.size()))) + "; the quickest " + slow.getLast());
        });
        s.ticks(80);
    }

    /** Other nights over the same castle, as its generator asks for them, to find the right one in a single run: `skies`, each seen from the views in `under`. */
    private void skies(final String kind) {
        if (!tour.has("skies")) return;
        final Plan.Sky[] own = new Plan.Sky[1];
        s.act("its own sky", () -> own[0] = Air.castle().sky());
        for (final JsonElement e : tour.getAsJsonArray("skies")) {
            final JsonObject o = e.getAsJsonObject();
            if (o.has("only") && !o.get("only").getAsString().equals(kind.isEmpty() ? "shaders" : "plain")) continue;
            s.act("the sky " + o.get("name").getAsString(), () -> Air.tryOut(new Plan.Sky(o.get("clouds").getAsDouble(), Integer.parseInt(o.get("colour").getAsString(), 16), o.get("light").getAsDouble(), Integer.parseInt(o.get("mist").getAsString(), 16))));
            s.ticks(20);
            for (final JsonElement v : tour.getAsJsonArray("views")) if (tour.getAsJsonArray("under").contains(v.getAsJsonObject().get("name"))) view(v.getAsJsonObject(), kind + "sky-" + o.get("name").getAsString() + "-");
        }
        s.act("its own again", () -> Air.tryOut(own[0]));
    }

    /** The castle's own sky lies over the shader pack's: does it stand still, and what does it cost? From where the picture melts into the castle, and with as much sky as there is. */
    private void over() {
        final int had = MC.options.framerateLimit().get();
        s.act("as quick as it goes", () -> MC.options.framerateLimit().set(260));
        for (final String name : List.of("outside front", "outside moon")) {
            JsonObject v = null;
            for (final JsonElement e : tour.getAsJsonArray("views")) if (e.getAsJsonObject().get("name").getAsString().equals(name)) v = e.getAsJsonObject();
            final JsonObject from = v;
            final String file = name.replace(' ', '-');
            final List<Double> with = new ArrayList<>(), without = new ArrayList<>();
            s.act("look at " + name, () -> see(from));
            s.ticks(40);
            for (int n = 1; n <= 6; n++) {
                final int at = n;
                s.act("picture " + n, () -> Scene.shot("row-" + at + "-" + file));
                s.ticks(2);
            }
            for (int n = 0; n < 2 * ROUNDS; n++) {
                final boolean own = n % 2 == 0, shown = n == 1;
                s.act(own ? "its own sky" : "the pack's sky", () -> Air.tryOver(own));
                s.ticks(10);
                if (shown) s.act("picture", () -> Scene.shot("theirs-" + file));
                s.ticks(5);
                s.act("count", here::clear);
                s.ticks(50);
                s.act("counted", () -> (own ? with : without).addAll(here));
            }
            s.act("its own sky", () -> {
                Air.tryOver(true);
                final double a = middle(with), b = middle(without);
                Scene.fact("the castle's sky over the shader pack's, " + name + ": less than a millisecond", a - b < 1, round(a) + " ms with it, " + round(b) + " without, of " + with.size() + " and " + without.size() + " pictures");
            });
        }
        s.act("as it was", () -> MC.options.framerateLimit().set(had));
    }

    /**
     * Two with names before the open sky, one in the dark and one in the light: the castle's sky, painted over a shader pack's, must leave
     * them the dark plates behind their names. Told by plates that are made wholly black, for nothing else in this picture is.
     */
    private void names(final String kind) {
        final BlockPos lamp = new BlockPos(-9, 234, 140);
        final double[] had = {0};
        final boolean[] chat = {false};
        final int[] black = {0};
        s.act("two with names", () -> {
            MC.level.setBlockAndUpdate(lamp, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15));
            for (int n = 0; n < 2; n++) {
                final ArmorStand a = new ArmorStand(MC.level, n == 0 ? 4.5 : -8.5, 233, 139.5);
                a.setId(STAND - n);
                a.setNoGravity(true);
                a.setCustomName(Component.literal(n == 0 ? "Somebody" : "Somebody lit"));
                a.setCustomNameVisible(true);
                MC.level.addEntity(a);
            }
            View.set(new Way.Eye(0.5, 236.62, 130.5, 0, 4), 67.38, 1);
        });
        s.ticks(30);
        s.act("picture", () -> Scene.shot(kind + "names"));
        if (kind.isEmpty()) {
            s.act("the pack's sky", () -> Air.tryOver(false));
            s.ticks(6);
            s.act("picture", () -> Scene.shot("theirs-names"));
            s.act("its own sky", () -> Air.tryOver(true));
        }
        s.act("black plates", () -> {
            had[0] = MC.options.textBackgroundOpacity().get();
            chat[0] = MC.options.backgroundForChatOnly().get();
            MC.options.textBackgroundOpacity().set(1.0);
            MC.options.backgroundForChatOnly().set(false);
        });
        s.ticks(6);
        s.act("count", () -> black[0] = black());
        s.act("nobody any more", () -> {
            MC.options.textBackgroundOpacity().set(had[0]);
            MC.options.backgroundForChatOnly().set(chat[0]);
            for (int n = 0; n < 2; n++) MC.level.removeEntity(STAND - n, Entity.RemovalReason.DISCARDED);
            MC.level.setBlockAndUpdate(lamp, Blocks.AIR.defaultBlockState());
        });
        s.ticks(6);
        s.act("look", () -> {
            final int none = black();
            Scene.fact("names before the open sky" + (kind.isEmpty() ? "" : ", without a shader pack") + ": the plates behind them are there", black[0] - none > 600, black[0] + " black points with them, " + none + " without");
        });
    }

    private static final int STAND = -7100;

    private static int black() {
        int n = 0;
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) {
                final int c = i.getPixelRGBA(x, y);
                if ((c & 255) + (c >> 8 & 255) + (c >> 16 & 255) < 12) n++;
            }
        }
        return n;
    }

    private static double middle(final List<Double> of) {
        return of.isEmpty() ? 0 : of.stream().sorted().toList().get(of.size() / 2);
    }

    private static void see(final JsonObject v) {
        View.set(new Way.Eye(v.get("x").getAsDouble(), v.get("y").getAsDouble(), v.get("z").getAsDouble(), v.get("yaw").getAsDouble(), v.get("pitch").getAsDouble()), v.get("fov").getAsDouble(), 1);
    }

    private void view(final JsonObject v, final String kind) {
        asked++;
        s.act("look at " + v.get("name").getAsString(), () -> see(v));
        s.ticks(22);
        s.act("count", here::clear);
        s.ticks(10);
        s.act("picture", () -> {
            final List<Double> t = here.stream().sorted().toList();
            slow.add(round(t.isEmpty() ? 0 : t.get(t.size() / 2)) + " ms " + (kind.startsWith("plain") ? "plain " : "") + v.get("name").getAsString());
            Scene.shot(kind + v.get("name").getAsString().replaceAll("[^A-Za-z0-9]+", "-"));
            last = 0;
        });
    }

    /** Out of the gate on foot, through the air to the landing, and into the boat. */
    private void aboard() {
        s.act("turn round and walk", () -> { MC.player.setYRot(0); hold(87, true); });
        s.until("out of the gate", 20, () -> MC.player.getZ() > 50);
        s.act("look", () -> { hold(87, false); Scene.fact("the gate can be walked through", MC.player.getY() > 99, MC.player.position()); Scene.shot("outside"); at = 0; });
        go("to the landing", "way");
        s.ticks(20);
        s.act("look at the boat", () -> {
            Scene.fact("one boat lies at the landing", boat().size() == 1, boat());
            light = mean(grid());
            MC.player.lookAt(EntityAnchorArgument.Anchor.EYES, boat().getFirst().getBoundingBox().getCenter());
        });
        s.ticks(5);
        s.act("click it", () -> {
            Scene.shot("landing");
            Scene.fact("the boat: it is under the crosshair", MC.hitResult instanceof EntityHitResult h && h.getEntity() instanceof Boat, MC.hitResult + ", from " + MC.player.position());
            sat = boat().getFirst().position();
            MC.gameMode.interact(MC.player, boat().getFirst(), InteractionHand.MAIN_HAND);
        });
        s.until("in the boat", 3, () -> MC.player.getVehicle() instanceof Boat);
    }

    /** Into the boat and out of it, and over the edge. */
    private void water() {
        aboard();
        // the game ends after 100
        s.ticks(88);
        s.act("look", () -> {
            dark = mean(grid());
            final Boat b = (Boat) MC.player.getVehicle();
            Scene.fact("the boat: it drifts out freely, and it gets dark", dark < light * 0.6 && b.getZ() - sat.z > 5 && Math.abs(b.getX() - sat.x) < 0.5 && !b.horizontalCollision, round(light) + " before, now " + round(dark) + ", from " + sat + " to " + b.position());
            hold(340, true);
        });
        s.until("out of the boat", 2, () -> MC.player.getVehicle() == null);
        s.act("let go", () -> { hold(340, false); at = 0; thickest = 99; });
        go("over the edge", "over");
        s.until("led back", 12, () -> {
            if (MC.player.getZ() > 20) thickest = Math.min(thickest, flat(grid()));
            return MC.player.getZ() < 10;
        });
        s.act("look", () -> Scene.fact("the clouds: whoever falls sees nothing but mist, stands in the hall again, and is told so", thickest < 3 && MC.player.position().distanceTo(castle().arrives()) < 1 && !words().isBlank(),
                "spots differ by " + round(thickest) + " at the least, at " + MC.player.position() + ", \"" + words() + "\""));
        s.ticks(60);
        s.act("look", () -> Scene.fact("the clouds: and sees the hall", MC.player.onGround() && flat(grid()) > 6, round(flat(grid()))));
        s.until("the boat comes back", 20, () -> { final List<Boat> b = boat(); return b.size() == 1 && b.getFirst().position().distanceTo(sat) < 0.7; });
    }

    /** From point to point in steps that the castle's server still takes for somebody who moves fast. */
    private void go(final String name, final String way) {
        final JsonArray to = tour.getAsJsonArray(way);
        s.until(name, 20, () -> {
            if (at >= to.size()) return true;
            final Vec3 aim = point(to.get(at)), now = MC.player.position(), on = aim.subtract(now);
            final Vec3 next = on.length() <= 3 ? aim : now.add(on.normalize().scale(3));
            MC.player.setPos(next);
            MC.player.setDeltaMovement(Vec3.ZERO);
            if (on.length() <= 3) at++;
            return false;
        });
    }

    private static Vec3 point(final JsonElement e) {
        final JsonArray a = e.getAsJsonArray();
        return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    private List<Boat> boat() {
        return MC.level.getEntitiesOfClass(Boat.class, AABB.ofSize(point(tour.get("boat")), 40, 20, 40));
    }

    /** Built on and saved: into its own file, and no other castle comes of it. */
    private void builds() {
        final Path file = Path.of(Building.file(NAME)), own = Path.of(Building.OWN);
        final long[] before = {0};
        s.act("/wicket castle edit, in the castle itself", () -> {
            try { before[0] = Files.getLastModifiedTime(file).toMillis(); } catch (IOException x) { throw new IllegalStateException(x); }
            Scene.fact("no castle of the player's own is there", !Files.exists(own), own);
            MC.player.connection.sendCommand("wicket castle edit");
        });
        inIts();
        s.act("look", () -> {
            Scene.fact("/wicket castle edit: it stands in a creative world, with the player in its hall", MC.gameMode.getPlayerMode() == GameType.CREATIVE && MC.player.position().distanceTo(castle().arrives()) < 1.5, MC.player.position());
            final BlockPos[] frame = BlockPos.betweenClosedStream(-2, 100, -2, 2, 105, -1).map(BlockPos::immutable).toArray(BlockPos[]::new);
            final long air = Arrays.stream(frame).filter(p -> MC.level.getBlockState(p).isAir()).count();
            Scene.fact("the door's frame stands in it", air < frame.length / 2, air + " of " + frame.length + " blocks are air");
            Scene.shot("edit");
            final IntegratedServer server = MC.getSingleplayerServer();
            server.submit(() -> server.overworld().setBlockAndUpdate(MARK, Blocks.GOLD_BLOCK.defaultBlockState())).join();
        });
        s.ticks(20);
        s.act("/wicket castle save", () -> MC.player.connection.sendCommand("wicket castle save"));
        s.until("it is saved", 90, () -> { try { return Files.exists(file) && Files.getLastModifiedTime(file).toMillis() != before[0]; } catch (IOException x) { throw new IllegalStateException(x); } });
        s.ticks(20);
        s.act("a second one, out of that file", () -> {
            try (ZipFile zip = new ZipFile(file.toFile())) {
                Scene.fact("/wicket castle save: into the file it was made from, its picture with it, and into no other", zip.getEntry("picture/picture.json") != null && !Files.exists(own), Files.size(file) / 1024 + " KB, " + zip.size() + " files");
            } catch (IOException x) { throw new IllegalStateException(x); }
            MC.level.disconnect();
            MC.disconnect();
            try { delete(Path.of("saves", "wickets_castle_" + NAME)); } catch (IOException x) { throw new IllegalStateException(x); }
            call("Works", "edit", new Class<?>[0]);
        });
        inIts();
        s.act("look", () -> Scene.fact("the saved castle is the next one: with the block that was put into it", MC.level.getBlockState(MARK).is(Blocks.GOLD_BLOCK), MC.level.getBlockState(MARK)));
    }

    private void inIts() {
        s.until("in its own world", 180, () -> {
            s.repairs();
            return MC.level != null && MC.player != null && MC.screen == null && MC.getSingleplayerServer() != null && Files.exists(Path.of("saves", "wickets_castle_" + NAME, Building.PLAN)) && !MC.level.getBlockState(FLOOR).isAir() && !MC.level.getBlockState(DOORWAY).isAir();
        });
        s.ticks(60);
    }

    private static double progress(Object picture) {
        try {
            final var m = picture.getClass().getDeclaredMethod("shown");
            m.setAccessible(true);
            return ((Number) m.invoke(picture)).doubleValue();
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
