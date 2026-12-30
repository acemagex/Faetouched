package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.Trial;
import dev.acemagex.dwindle.client.TinyModels;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The trial of two sizes of tiny blocks (step 4): the same house of sixteenths and of thirty-seconds, set down by the command, seen from
 * outside and inside by day and night, lived in with the real keys, and then a hundred real blocks full of each to see what they cost.
 */
final class Houses {

    /** Where the player stands as the command is given, on the flat world's own grass, looking north. */
    private static final int X = 300, Y = -60, Z = 300;
    private static final BlockPos LEFT = new BlockPos(X - 1, Y, Z - 1), RIGHT = new BlockPos(X + 1, Y, Z - 1);
    /** The villages' south-west corner, and how many real blocks each way. */
    private static final int VILLAGE_X = 340, VILLAGE_Z = 300, ACROSS = 10;
    private static final int FRAMES_FOR = 100;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<Long> frames = new ArrayList<>();
    private boolean counts;
    private long last;

    Houses(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> {
            final long now = System.nanoTime();
            if (counts && last != 0) frames.add(now - last);
            last = now;
        });
    }

    /** With `rooms` nothing but the way through both houses, at both paces. */
    void script(final boolean rooms) {
        d.section("set down");
        d.command("gamemode survival @s");
        scene.place(X + 0.5, Y, Z + 0.5, 180, 0, false);
        d.ticks(60);
        d.command("dwindle trial");
        d.until(() -> mc.player.getScale() < 0.1 && cells(LEFT).side() == 16 && cells(RIGHT).side() == 32 && cells(RIGHT).states().size() > 5);
        d.ticks(60);
        d.client(() -> {
            final JsonObject o = Driver.part("set down");
            o.addProperty("apart", Driver.round(mc.player.position().distanceTo(new Vec3(X + 0.5, Y + 1 / 16.0, Z + 0.5))));
            o.addProperty("size", mc.player.getScale());
            Driver.say(o);
        });

        if (rooms) {
            d.client(() -> Driver.say(Driver.part("rooms only")));
        } else {
            d.section("pictures by day, unlit");
            pictures("day", false);
        }
        for (final int side : new int[] {16, 32}) {
            lives(side, "brisk");
            lives(side, side == 16 ? "stately" : "snug");
        }
        d.command("dwindle pace brisk");
        if (rooms) return;

        d.section("the lamps of both on");
        for (final BlockPos in : new BlockPos[] {LEFT, RIGHT}) {
            d.server(() -> {
                final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(in);
                final int lamp = here.cells().where(b -> b.getBlock() instanceof RedstoneLampBlock)[0];
                here.put(here.cells().with(Map.of(lamp, here.cells().state(lamp).setValue(RedstoneLampBlock.LIT, true))));
            });
            d.until(() -> state(in, b -> b.getBlock() instanceof RedstoneLampBlock).getValue(RedstoneLampBlock.LIT));
        }
        d.section("pictures by day, lit");
        pictures("lit", false);
        d.section("pictures by night");
        d.command("time set 18000");
        d.ticks(40);
        pictures("night", false);
        d.section("pictures with shaders");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        pictures("night", true);
        d.command("time set 5000");
        d.ticks(40);
        pictures("lit", true);
        d.section("without shaders again");
        d.client(() -> Driver.shaders(false));
        d.ticks(60);

        d.section("seen by a large player");
        d.command("dwindle grow");
        d.ticks(20);
        scene.place(X + 0.5, Y, Z + 2.6, 180, 48, false);
        picture("large", 5);
        scene.place(X + 0.5, Y, Z + 0.5, 180, 0, false);
        d.command("dwindle trial away");
        d.until(() -> !mc.level.getBlockState(LEFT).is(TinyBlockEntity.BLOCK.get()) && !mc.level.getBlockState(RIGHT).is(TinyBlockEntity.BLOCK.get()));

        for (final int side : new int[] {0, 16, 32, 32, 16, 0}) village(side, false);
        d.section("shaders for the villages");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        for (final int side : new int[] {0, 16, 32}) village(side, true);
    }

    // ---- where things are -------------------------------------------------------------------------------------------

    private TinyCells cells(final BlockPos in) {
        return TinyBlock.in(mc.level, in);
    }

    /** A place in a house, in its own blocks: x from the west wall, y from the ground, z from the back wall. */
    private static Vec3 in(final int side, final double x, final double y, final double z) {
        return side == 16 ? Vec3.atLowerCornerOf(LEFT).add((1 + x) / 16, y / 16, (2 + z) / 16) : Vec3.atLowerCornerOf(RIGHT).add((9 + x) / 32, (1 + y) / 32, (15 + z) / 32);
    }

    private void stands(final int side, final double x, final double y, final double z, final float yaw, final float pitch) {
        final Vec3 at = in(side, x, y, z);
        scene.place(at.x, at.y, at.z, yaw, pitch, false);
    }

    // ---- pictures ---------------------------------------------------------------------------------------------------

    private void pictures(final String when, final boolean shaders) {
        final String end = "-" + when + (shaders ? "-shaders" : "");
        final int wait = shaders ? 25 : 5;
        scene.place(X + 0.5, Y + 1 / 16.0, Z + 0.5, 180, -4, false);
        picture("both" + end, wait);
        for (final int side : new int[] {16, 32}) {
            final String of = "-" + side + end;
            stands(side, 9.5, 1, 17, 160, -8);
            picture("front" + of, wait);
            stands(side, 2.5, 1, 9, -140, 2);
            picture("inside" + of, wait);
            stands(side, 9, 1, 2.5, 30, 0);
            picture("back" + of, wait);
            stands(side, 3.5, 6, 1.8, -75, 5);
            picture("loft" + of, wait);
        }
    }

    private void picture(final String name, final int wait) {
        d.ticks(wait);
        d.client(() -> Driver.shot("house-" + name));
    }

    // ---- lived in ---------------------------------------------------------------------------------------------------

    /** Through the door, up the ladder, to the lever and the chest, with the real keys, at one of the paces. */
    private void lives(final int side, final String pace) {
        final String name = "1/" + side + ", " + pace;
        final BlockPos in = side == 16 ? LEFT : RIGHT;
        final JsonObject o = Driver.part("house");
        o.addProperty("side", side);
        o.addProperty("pace", pace);
        final int[] n = {0};

        d.section("the door of " + name);
        d.command("dwindle pace " + pace);
        final Predicate<BlockState> lower = b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
        stands(side, 6.5, 1, 12.2, 180, 0);
        shuts(in, lower);
        aim(in, lower);
        use(o, "door", () -> state(in, lower).getValue(DoorBlock.OPEN));
        look(180, 0);
        d.client(() -> {
            n[0] = 0;
            mc.options.keyUp.setDown(true);
        });
        d.until(() -> ++n[0] > 200 || mc.player.getZ() < in(side, 0, 0, 3).z);
        d.client(() -> {
            mc.options.keyUp.setDown(false);
            o.addProperty("crossing", n[0]);
        });

        d.section("a jump in " + name);
        stands(side, 6.5, 1, 7.5, 180, 0);
        final double[] top = {0};
        d.client(() -> {
            n[0] = 0;
            top[0] = mc.player.getY();
            mc.options.keyJump.setDown(true);
        });
        d.until(() -> {
            if (++n[0] == 2) mc.options.keyJump.setDown(false);
            top[0] = Math.max(top[0], mc.player.getY());
            return n[0] > 60;
        });
        d.client(() -> o.addProperty("jump", Driver.round((top[0] - in(side, 0, 1, 0).y) * side)));

        d.section("the lever of " + name);
        final Predicate<BlockState> lever = b -> b.getBlock() instanceof LeverBlock, lamp = b -> b.getBlock() instanceof RedstoneLampBlock;
        stands(side, 8.5, 1, 7.8, 0, 0);
        final boolean[] was = {false};
        d.client(() -> was[0] = state(in, lamp).getValue(RedstoneLampBlock.LIT));
        aim(in, lever);
        use(o, "lever", () -> state(in, lamp).getValue(RedstoneLampBlock.LIT) != was[0]);

        d.section("the ladder of " + name);
        stands(side, 2.2, 1, 3.5, 90, 0);
        d.client(() -> {
            n[0] = 0;
            mc.options.keyUp.setDown(true);
        });
        d.until(() -> ++n[0] > 300 || mc.player.getY() > in(side, 0, 6.4, 0).y);
        d.client(() -> {
            o.addProperty("climb", n[0]);
            // the key stays down while they turn, as a player does it
            mc.player.setYRot(-90);
            mc.player.yRotO = -90;
        });
        final int[] m = {0};
        d.until(() -> ++m[0] > 100 || mc.player.getX() > in(side, 3, 0, 0).x);
        d.client(() -> mc.options.keyUp.setDown(false));
        d.ticks(20);
        d.client(() -> o.addProperty("loft", Driver.round((mc.player.getY() - in(side, 0, 6, 0).y) * side)));

        d.section("the chest of " + name);
        stands(side, 9.2, 1, 3, 180, 10);
        aim(in, b -> b.getBlock() instanceof ChestBlock);
        use(o, "chest", () -> mc.screen instanceof ContainerScreen);
        d.ticks(12);
        d.client(() -> {
            Driver.shot("house-chest-" + side + "-" + pace);
            if (mc.screen != null) mc.player.closeContainer();
        });
        d.until(() -> mc.screen == null);
        d.section("told of " + name);
        d.client(() -> Driver.say(o));
    }

    private BlockState state(final BlockPos in, final Predicate<BlockState> kind) {
        final TinyCells c = cells(in);
        final int[] all = c.where(kind);
        if (all.length == 0) throw new IllegalStateException("nothing of that kind stands there");
        return c.state(all[0]);
    }

    private void shuts(final BlockPos in, final Predicate<BlockState> lower) {
        d.server(() -> {
            final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(in);
            final int at = here.cells().where(lower)[0];
            final BlockPos above = here.cells().place(at).above();
            final int upper = here.cells().index(above.getX(), above.getY(), above.getZ());
            here.put(here.cells().with(Map.of(at, here.cells().state(at).setValue(DoorBlock.OPEN, false), upper, here.cells().state(upper).setValue(DoorBlock.OPEN, false))));
        });
        d.until(() -> !state(in, lower).getValue(DoorBlock.OPEN));
        d.ticks(5);
    }

    private void look(final float yaw, final float pitch) {
        d.client(() -> {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.yRotO = yaw;
            mc.player.xRotO = pitch;
        });
        d.ticks(3);
    }

    /** Turns to the middle of what is seen of a tiny block. */
    private void aim(final BlockPos in, final Predicate<BlockState> kind) {
        d.client(() -> {
            final TinyCells c = cells(in);
            final int cell = c.where(kind)[0];
            final Vec3 middle = c.state(cell).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds().getCenter();
            final Vec3 to = Vec3.atLowerCornerOf(in).add(Vec3.atLowerCornerOf(c.place(cell)).add(middle).scale(1.0 / c.side())).subtract(mc.player.getEyePosition());
            final float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.player.yRotO = yaw;
            mc.player.xRotO = pitch;
        });
        d.ticks(5);
    }

    /** Presses the button once, and writes down whether that did it, and what was aimed at. */
    private void use(final JsonObject o, final String what, final java.util.function.BooleanSupplier did) {
        final int[] n = {0};
        d.client(() -> {
            String on = "nothing";
            if (mc.hitResult instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).is(TinyBlockEntity.BLOCK.get())) {
                final TinyCells c = cells(hit.getBlockPos());
                final BlockPos at = TinyBlock.at(c, hit);
                on = c.state(at.getX(), at.getY(), at.getZ()).getBlock().getDescriptionId();
            }
            o.addProperty(what + " aimed at", on);
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        d.until(() -> ++n[0] > 40 || did.getAsBoolean());
        d.client(() -> o.addProperty(what, did.getAsBoolean()));
    }

    // ---- what they cost ---------------------------------------------------------------------------------------------

    /** A hundred real blocks full of houses of one size, or bare grass: frames, memory, and what one door's swing costs. */
    private void village(final int side, final boolean shaders) {
        d.section("a village of " + side + (shaders ? " with shaders" : ""));
        final JsonObject o = Driver.part("village");
        o.addProperty("side", side);
        o.addProperty("shaders", shaders);
        final BlockPos from = new BlockPos(VILLAGE_X, Y, VILLAGE_Z);
        final long[] before = new long[3];
        d.command("gamemode creative @s");
        d.command("dwindle grow");
        d.ticks(10);
        // from there all of it is in the picture
        final double middle = VILLAGE_X + ACROSS / 2.0, edge = VILLAGE_Z + ACROSS;
        scene.place(middle, Y + 6, edge + 5, 180, 38, true);
        d.server(() -> {
            final ServerLevel level = Scene.level();
            for (final BlockPos p : BlockPos.betweenClosed(from, from.offset(ACROSS - 1, 0, ACROSS - 1))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        d.ticks(100);
        d.client(() -> System.arraycopy(TinyModels.tally(), 0, before, 0, 3));
        d.client(() -> o.addProperty("heap before", heap()));
        if (side > 0) {
            d.server(() -> Trial.village(Scene.level(), from, side, ACROSS));
            d.until(() -> TinyModels.tally()[0] - before[0] >= ACROSS * ACROSS);
        }
        d.ticks(100);
        d.client(() -> {
            final long[] now = TinyModels.tally();
            o.addProperty("made", now[0] - before[0]);
            o.addProperty("faces", now[1] - before[1]);
            o.addProperty("faces ms", Driver.round((now[2] - before[2]) / 1000.0));
            o.addProperty("heap after", heap());
            o.addProperty("sodium", sodium());
        });
        frames(o, "from above");
        d.client(() -> Driver.shot("village-" + side + "-above" + (shaders ? "-shaders" : "")));
        d.command("dwindle");
        d.ticks(10);
        scene.place(middle + 0.02, Y + (side == 0 ? 0 : 1 / 16.0), edge - 0.04, 180, -4, false);
        d.ticks(20);
        frames(o, "from the street");
        d.client(() -> Driver.shot("village-" + side + "-street" + (shaders ? "-shaders" : "")));
        if (side > 0) {
            // twenty doors, half a second apart
            final long[] then = new long[3];
            d.client(() -> {
                System.arraycopy(TinyModels.tally(), 0, then, 0, 3);
                begin();
            });
            for (int i = 0; i < 20; i++) {
                final BlockPos at = from.offset(i % 5 + 2, 0, ACROSS - 1 - i / 5);
                d.server(() -> {
                    final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(at);
                    final int door = here.cells().where(b -> b.getBlock() instanceof DoorBlock)[0];
                    here.put(here.cells().with(Map.of(door, here.cells().state(door).cycle(DoorBlock.OPEN))));
                });
                d.ticks(10);
            }
            d.client(() -> {
                final long[] now = TinyModels.tally();
                o.addProperty("faces kept", now[3]);
                o.addProperty("doors made", now[0] - then[0]);
                o.addProperty("door us", (now[2] - then[2]) / Math.max(1, now[0] - then[0]));
                end(o, "while doors swing");
            });
            final int[] n = {0};
            d.until(() -> ++n[0] > 1200 || TinyModels.tally()[3] == 0);
            d.client(() -> {
                o.addProperty("ticks until let go", n[0]);
                o.addProperty("heap at rest", heap());
            });
        }
        d.client(() -> Driver.say(o));
    }

    private void frames(final JsonObject o, final String where) {
        d.client(this::begin);
        d.ticks(FRAMES_FOR);
        d.client(() -> end(o, where));
        d.ticks(5);
    }

    private void begin() {
        frames.clear();
        last = 0;
        counts = true;
    }

    /** Milliseconds a frame: the middle one, the slowest of a hundred, the slowest. */
    private void end(final JsonObject o, final String where) {
        counts = false;
        final List<Long> all = new ArrayList<>(frames);
        Collections.sort(all);
        final JsonArray a = new JsonArray();
        a.add(all.size());
        for (final double at : new double[] {0.5, 0.99, 1}) a.add(all.isEmpty() ? -1 : Driver.round(all.get((int) Math.min(all.size() - 1, Math.floor(all.size() * at))) / 1e6));
        o.add(where, a);
    }

    private static long heap() {
        for (int i = 0; i < 3; i++) System.gc();
        final Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / 1024;
    }

    /** What Sodium says of itself in the debug screen, by name, as it is not on the class path. */
    private static String sodium() {
        try {
            final Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
            return String.join(" | ", (Collection<String>) c.getMethod("getDebugStrings").invoke(c.getMethod("instance").invoke(null)));
        } catch (final ReflectiveOperationException e) {
            return "not told: " + e;
        }
    }
}
