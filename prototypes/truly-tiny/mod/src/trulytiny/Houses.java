package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.client.TinyModels;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The house of tiny blocks and its small furniture (step 4): set down by the command, seen from outside and inside by day and night, lived
 * in with the real keys; small pieces of the game's own beside another mod's; and then a hundred houses to see what they cost.
 */
final class Houses {

    /** Where the player stands as the command is given, on the flat world's own grass, looking north. */
    private static final int X = 300, Y = -60, Z = 300;
    private static final BlockPos HOUSE = new BlockPos(X, Y, Z - 1), SHELF = new BlockPos(X + 8, Y, Z);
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

    /** With `rooms` all but the villages. */
    void script(final boolean rooms) {
        d.section("set down");
        d.command("gamemode survival @s");
        scene.place(X + 0.5, Y, Z + 0.5, 180, 0, false);
        d.ticks(60);
        d.command("dwindle house");
        d.until(() -> mc.player.getScale() < 0.1 && cells(HOUSE).count() > 5);
        d.ticks(60);
        d.client(() -> {
            final JsonObject o = Driver.part("set down");
            o.addProperty("apart", Driver.round(mc.player.position().distanceTo(new Vec3(X + 0.5, Y + 1 / 16.0, Z + 0.5))));
            o.addProperty("size", mc.player.getScale());
            Driver.say(o);
        });
        if (rooms) d.client(() -> Driver.say(Driver.part("rooms only")));

        d.section("pictures by day, unlit");
        pictures("day", false);
        lives();
        steps();
        shelf();

        d.section("pictures by day, lit");
        for (final Predicate<BlockState> lamp : List.<Predicate<BlockState>>of(b -> b.getBlock() instanceof RedstoneLampBlock, b -> b.getBlock() instanceof CandleBlock)) {
            d.server(() -> {
                final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(HOUSE);
                final int at = here.cells().where(lamp)[0];
                here.put(here.cells().with(Map.of(at, here.cells().state(at).setValue(BlockStateProperties.LIT, true))));
            });
            d.until(() -> state(HOUSE, lamp).getValue(BlockStateProperties.LIT));
        }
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
        shelfPictures("-shaders", 25);
        d.section("without shaders again");
        d.client(() -> Driver.shaders(false));
        d.ticks(60);

        d.section("seen by a large player");
        d.command("dwindle grow");
        d.ticks(20);
        scene.place(X + 0.5, Y, Z + 2.2, 180, 48, false);
        picture("large", 5);
        scene.place(X + 0.5, Y + 1 / 16.0, Z + 0.5, 180, 0, false);
        d.command("dwindle house away");
        d.until(() -> !mc.level.getBlockState(HOUSE).is(TinyBlockEntity.BLOCK.get()));

        if (rooms) return;
        village(false, false);
        village(true, false);
        d.section("shaders for the villages");
        d.client(() -> Driver.shaders(true));
        d.ticks(80);
        village(false, true);
        village(true, true);
    }

    // ---- where things are -------------------------------------------------------------------------------------------

    private TinyCells cells(final BlockPos in) {
        return TinyBlock.in(mc.level, in);
    }

    /** A place in the house, in tiny blocks: x from the west wall, y from the ground, z from the back wall. */
    private static Vec3 in(final double x, final double y, final double z) {
        return Vec3.atLowerCornerOf(HOUSE).add((1 + x) / 16, y / 16, (2 + z) / 16);
    }

    private void stands(final double x, final double y, final double z, final float yaw, final float pitch) {
        final Vec3 at = in(x, y, z);
        scene.place(at.x, at.y, at.z, yaw, pitch, false);
    }

    // ---- pictures ---------------------------------------------------------------------------------------------------

    private void pictures(final String when, final boolean shaders) {
        final String end = "-" + when + (shaders ? "-shaders" : "");
        final int wait = shaders ? 25 : 5;
        scene.place(X + 0.5, Y + 1 / 16.0, Z + 0.5, 180, -4, false);
        picture("garden" + end, wait);
        stands(8.8, 1, 15, 160, -8);
        picture("front" + end, wait);
        stands(2.5, 1, 9, -140, 4);
        picture("inside" + end, wait);
        stands(9, 1, 2.8, 30, 2);
        picture("back" + end, wait);
        stands(8.7, 1, 5.6, -90, 30);
        picture("table" + end, wait);
        stands(9, 1, 2.8, -150, 25);
        picture("chest" + end, wait);
        stands(2.6, 1, 8.4, 170, -15);
        picture("ladder" + end, wait);
        stands(3.5, 5, 2.4, -75, 8);
        picture("loft" + end, wait);
    }

    private void picture(final String name, final int wait) {
        d.ticks(wait);
        d.client(() -> Driver.shot("house-" + name));
    }

    // ---- lived in ---------------------------------------------------------------------------------------------------

    /** Through the door, up the ladder, to the lever, the candle and the chest, with the real keys. */
    private void lives() {
        final JsonObject o = Driver.part("house");
        final int[] n = {0};

        d.section("the door");
        final Predicate<BlockState> door = b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
        stands(6.5, 1, 12.2, 180, 0);
        aim(HOUSE, door);
        d.client(() -> Driver.shot("house-aims-at-the-door"));
        use(o, "door", () -> cells(HOUSE).where(b -> b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.OPEN)).length == 4);
        look(180, 0);
        d.client(() -> Driver.shot("house-door-open"));
        walks(o, "crossing", 200, () -> mc.player.getZ() < in(0, 0, 3).z);

        d.section("a jump");
        stands(6.5, 1, 7.5, 180, 0);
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
        d.client(() -> o.addProperty("jump", Driver.round((top[0] - in(0, 1, 0).y) * 16)));

        d.section("the lever");
        final Predicate<BlockState> lever = b -> b.getBlock() instanceof LeverBlock, lamp = b -> b.getBlock() instanceof RedstoneLampBlock;
        stands(8.3, 1, 8.5, 0, 0);
        final boolean[] was = {false};
        d.client(() -> was[0] = state(HOUSE, lamp).getValue(RedstoneLampBlock.LIT));
        aim(HOUSE, lever);
        d.client(() -> Driver.shot("house-aims-at-the-lever"));
        use(o, "lever", () -> state(HOUSE, lamp).getValue(RedstoneLampBlock.LIT) != was[0]);
        // and off again, for the pictures
        d.ticks(5);
        use(o, "lever again", () -> state(HOUSE, lamp).getValue(RedstoneLampBlock.LIT) == was[0]);

        d.section("the candle");
        final Predicate<BlockState> candle = b -> b.getBlock() instanceof CandleBlock;
        stands(9, 1, 5.3, -90, 20);
        aim(HOUSE, candle);
        use(o, "candle", () -> state(HOUSE, candle).getValue(CandleBlock.LIT));
        d.ticks(40);
        d.client(() -> Driver.shot("house-candle"));
        use(o, "candle again", () -> !state(HOUSE, candle).getValue(CandleBlock.LIT));

        d.section("the ladder");
        stands(2.25, 1, 8, 180, 0);
        // nothing but forward: up the ladder, over the edge, a step onto the loft
        walks(o, "climb", 300, () -> mc.player.getZ() < in(0, 0, 4.5).z);
        d.ticks(20);
        d.client(() -> o.addProperty("loft", Driver.round((mc.player.getY() - in(0, 5, 0).y) * 16)));

        d.section("the chest");
        stands(10.2, 1, 3, 180, 10);
        aim(HOUSE, b -> b.getBlock() instanceof ChestBlock);
        use(o, "chest", () -> mc.screen instanceof ContainerScreen);
        d.ticks(12);
        d.client(() -> {
            Driver.shot("house-chest-open");
            if (mc.screen != null) mc.player.closeContainer();
        });
        d.until(() -> mc.screen == null);
        d.section("told of the house");
        d.client(() -> Driver.say(o));
    }

    /** With nothing but forward: what does somebody walk over, with the step that the pack gives them? */
    private void steps() {
        final JsonObject o = Driver.part("steps");
        final Object[][] all = {{"the garden fence", 13.0, 1.0, 17.0, -90f}, {"the table", 8.5, 1.0, 6.2, -90f}, {"the chest", 10.25, 1.0, 3.0, 180f}, {"the bookshelf, two blocks high", 4.5, 1.0, 3.0, 180f}};
        for (final Object[] a : all) {
            final String what = (String) a[0];
            d.section("walking against " + what);
            stands((double) a[1], (double) a[2], (double) a[3], (float) a[4], 0);
            final double[] top = {0};
            final int[] n = {0};
            d.client(() -> mc.options.keyUp.setDown(true));
            d.until(() -> {
                top[0] = Math.max(top[0], (mc.player.getY() - in(0, 1, 0).y) * 16);
                return ++n[0] > 40;
            });
            d.client(() -> {
                mc.options.keyUp.setDown(false);
                o.addProperty(what, Driver.round(top[0]));
            });
        }
        d.section("told of the steps");
        d.client(() -> Driver.say(o));
    }

    private void walks(final JsonObject o, final String what, final int most, final java.util.function.BooleanSupplier there) {
        final int[] n = {0};
        d.client(() -> mc.options.keyUp.setDown(true));
        d.until(() -> ++n[0] > most || there.getAsBoolean());
        d.client(() -> {
            mc.options.keyUp.setDown(false);
            o.addProperty(what, n[0]);
        });
    }

    // ---- the game's own small pieces, and another mod's -------------------------------------------------------------

    private static final String[] DOORS = {"minecraft:oak_door", "mcwdoors:oak_cottage_door"}, LANTERNS = {"minecraft:lantern", "mcwlights:tavern_lantern"};

    /**
     * In a row, from the west: for the game's own and then for the other mod's, a small door that is shut, one that is open, a lantern that
     * stands and one that hangs, each small. Behind them the same as whole tiny blocks. At the east end a small chest and a whole one.
     */
    private void shelf() {
        d.section("the shelf");
        final Map<Integer, BlockState> all = new HashMap<>();
        d.server(() -> {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) all.put(Spot.whole(x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
            for (int x = 0; x < 16; x++) for (int y = 1; y < 5; y++) all.put(Spot.whole(x, y, 0), Blocks.WHITE_TERRACOTTA.defaultBlockState());
            for (int x = 0; x < 16; x++) for (final int z : new int[] {3, 6}) all.put(Spot.whole(x, z == 3 ? 3 : 2, z), Blocks.OAK_PLANKS.defaultBlockState());
            for (int i = 0; i < 2; i++) {
                final int x = 1 + 6 * i;
                for (final boolean open : new boolean[] {false, true}) {
                    for (final DoubleBlockHalf half : DoubleBlockHalf.values()) {
                        final BlockState leaf = block(DOORS[i]).setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, half).setValue(DoorBlock.OPEN, open);
                        final int up = half == DoubleBlockHalf.UPPER ? 1 : 0, at = x + (open ? 2 : 0);
                        all.put(Spot.small(2 * at, 2 + up, 13), leaf.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
                        all.put(Spot.small(2 * at + 1, 2 + up, 13), leaf.setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
                        all.put(Spot.whole(at, 1 + up, 3), leaf.setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
                    }
                }
                for (final boolean hangs : new boolean[] {false, true}) {
                    final BlockState lantern = block(LANTERNS[i]).setValue(BlockStateProperties.HANGING, hangs);
                    all.put(Spot.small(2 * (x + 4), hangs ? 3 : 2, 13), lantern);
                    all.put(Spot.whole(x + 4, hangs ? 2 : 1, 3), lantern);
                    if (!hangs) all.put(Spot.small(2 * (x + 4), 2, 13), lantern);
                }
            }
            all.put(Spot.small(28, 2, 13), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
            all.put(Spot.whole(14, 1, 3), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
            House.set(Scene.level(), SHELF, TinyCells.of(all));
        });
        d.until(() -> cells(SHELF).count() > 5);
        d.ticks(40);
        shelfPictures("", 5);

        final JsonObject o = Driver.part("shelf");
        for (int i = 0; i < 2; i++) {
            d.section("the small door of " + DOORS[i]);
            final int at = 1 + 6 * i;
            final Predicate<BlockState> door = b -> b.is(block(DOORS[at / 6]).getBlock());
            final Vec3 before = Vec3.atLowerCornerOf(SHELF).add((at + 0.5) / 16, 1 / 16.0, 8.6 / 16);
            scene.place(before.x, before.y, before.z, 180, 20, false);
            d.ticks(5);
            use(o, DOORS[i], () -> cells(SHELF).where(b -> door.test(b) && b.getValue(DoorBlock.OPEN)).length == 10);
        }
        d.section("told of the shelf");
        d.client(() -> Driver.say(o));
    }

    private void shelfPictures(final String end, final int wait) {
        for (int i = 0; i < 2; i++) {
            final Vec3 at = Vec3.atLowerCornerOf(SHELF).add((3.5 + 6 * i) / 16, 1 / 16.0, 10.4 / 16);
            scene.place(at.x, at.y, at.z, 180, 6, false);
            picture("shelf-" + (i == 0 ? "game" : "other-mod") + end, wait);
        }
        final Vec3 at = Vec3.atLowerCornerOf(SHELF).add(13.2 / 16, 1 / 16.0, 9 / 16.0);
        scene.place(at.x, at.y, at.z, 190, 12, false);
        picture("shelf-chests" + end, wait);
    }

    private static BlockState block(final String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no " + id)).defaultBlockState();
    }

    // ---- with one's own hands ---------------------------------------------------------------------------------------

    private BlockState state(final BlockPos in, final Predicate<BlockState> kind) {
        final TinyCells c = cells(in);
        final int[] all = c.where(kind);
        if (all.length == 0) throw new IllegalStateException("nothing of that kind stands there");
        return c.state(all[0]);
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
            final int spot = c.where(kind)[0];
            final Vec3 middle = TinyCells.outline(c.state(spot)).bounds().getCenter().scale(Spot.size(spot));
            final Vec3 to = Vec3.atLowerCornerOf(in).add(Spot.corner(spot).add(middle).scale(1.0 / TinyCells.SIDE)).subtract(mc.player.getEyePosition());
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
                on = c.state(TinyBlock.at(c, hit)).getBlock().getDescriptionId();
            }
            o.addProperty(what + " aimed at", on);
            KeyMapping.click(mc.options.keyUse.getKey());
        });
        d.until(() -> ++n[0] > 40 || did.getAsBoolean());
        d.client(() -> o.addProperty(what, did.getAsBoolean()));
    }

    // ---- what they cost ---------------------------------------------------------------------------------------------

    /** A hundred houses, or bare grass: frames, memory, and what one door's swing costs. */
    private void village(final boolean houses, final boolean shaders) {
        final String name = houses ? "houses" : "grass";
        d.section("a field of " + name + (shaders ? " with shaders" : ""));
        final JsonObject o = Driver.part("village");
        o.addProperty("houses", houses);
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
        if (houses) {
            d.server(() -> House.village(Scene.level(), from, ACROSS));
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
        d.client(() -> Driver.shot("village-" + name + "-above" + (shaders ? "-shaders" : "")));
        d.command("dwindle");
        d.ticks(10);
        scene.place(middle + 0.02, Y + (houses ? 1 / 16.0 : 0), edge - 0.04, 180, -4, false);
        d.ticks(20);
        frames(o, "from the street");
        d.client(() -> Driver.shot("village-" + name + "-street" + (shaders ? "-shaders" : "")));
        if (houses) {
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
