package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Piece;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.client.TinyModels;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The same small scenes built twice, of real blocks and of tiny ones, and a picture of each from the same place in them: whoever stands
 * among the real blocks is half a block tall too, so that nothing but the light may differ. Pairs.java lays them side by side.
 */
final class Lights {

    private static final int Y = -60;
    /** So far apart that no scene is seen from another. */
    private static final int APART = 112;
    private static final BlockPos REAL = new BlockPos(400, Y, 400), TINY = new BlockPos(400, Y, 720);
    private static final int DAY = 5000, LOW_SUN = 2500, NIGHT = 18000;
    private static final int SIDE = TinyCells.SIDE;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState CANDLE = Blocks.CANDLE.defaultBlockState();
    private static final BlockPos LAMP_CLOSED = new BlockPos(4, 4, 6), LAMP_OPEN = new BlockPos(11, 4, 6), CANDLE_AT = new BlockPos(5, 1, 2);

    /** What stands where, in blocks from the scene's corner. What was carved is stone in which only the holes are named. */
    private record Stage(String name, int nth, boolean carved, Map<BlockPos, BlockState> blocks) {
        BlockPos at(final boolean tiny) {
            return (tiny ? TINY : REAL).east(APART * nth);
        }
    }

    /** Where one stands, in blocks from the scene's corner, and looks. */
    private record View(String name, Stage at, Vec3 stands, float yaw, float pitch, int time, boolean lamps, boolean candle, boolean torch, boolean behind) {
        View(final String name, final Stage at, final double x, final double y, final double z, final float yaw, final float pitch, final int time) {
            this(name, at, new Vec3(x, y, z), yaw, pitch, time, false, false, false, false);
        }

        View lit() {
            return new View(name, at, stands, yaw, pitch, time, true, candle, torch, behind);
        }

        View byCandle() {
            return new View(name, at, stands, yaw, pitch, time, lamps, true, torch, behind);
        }

        View byTorch() {
            return new View(name, at, stands, yaw, pitch, time, lamps, candle, true, behind);
        }

        View fromBehind() {
            return new View(name, at, stands, yaw, pitch, time, lamps, candle, torch, true);
        }
    }

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private final Stage things = new Stage("things", 0, false, things()), hole = new Stage("hole", 1, true, hole()), hall = new Stage("hall", 2, false, hall()), house = new Stage("house", 3, false, house());
    private final List<View> views = List.of(
            new View("front-day", house, 8, 0, 24, 180, -6, DAY),
            new View("front-night-lamps", house, 8, 0, 24, 180, -6, NIGHT).lit(),
            new View("room-day", house, 9.7, 1, 11.2, -150, 2, DAY),
            new View("room-sun", house, 9.7, 1, 11.2, -125, 14, LOW_SUN),
            new View("room-night-lamps", house, 9.7, 1, 11.2, -150, 2, NIGHT).lit(),
            new View("closed-day-dark", house, 6.9, 1, 11.2, 155, 2, DAY),
            new View("closed-day-lamps", house, 6.9, 1, 11.2, 155, 2, DAY).lit(),
            new View("closed-night-lamps", house, 6.9, 1, 11.2, 155, 2, NIGHT).lit(),
            new View("closed-night-candle", house, 5.4, 1, 5.6, 160, 12, NIGHT).byCandle(),
            new View("closed-night-torch", house, 6.9, 1, 11.2, 155, 2, NIGHT).byTorch(),
            new View("body-dark", house, 4.5, 1, 7, 0, 5, DAY).fromBehind(),
            new View("body-lamps", house, 4.5, 1, 7, 0, 5, NIGHT).lit().fromBehind(),
            new View("ground-night-torch", house, 8, 0, 24, 90, 5, NIGHT).byTorch(),
            new View("things-day", things, 8, 1, 12.5, 180, 4, DAY),
            new View("things-low-sun", things, 8, 1, 12.5, 180, 4, LOW_SUN),
            new View("things-night", things, 8, 1, 12.5, 180, 4, NIGHT),
            new View("hole-front", hole, 8, 0, 26, 180, -8, DAY),
            new View("hole-within", hole, 9.5, 1, 15, 165, 4, DAY),
            new View("hall-toward-the-dark", hall, 10, 1, 7.5, -90, 2, NIGHT),
            new View("hall-toward-the-lamp", hall, 26, 1, 7.5, 90, 2, NIGHT));

    Lights(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        d.section("the scenes are built");
        d.server(() -> {
            for (final Stage s : List.of(things, hole, hall, house)) {
                for (final boolean tiny : new boolean[] {false, true}) {
                    final BlockPos at = s.at(tiny);
                    for (int x = -1; x <= 2; x++) for (int z = -1; z <= 1; z++) Scene.level().setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
                }
                real(s);
                tiny(s);
            }
        });
        d.ticks(100);
        for (final boolean shaders : new boolean[] {false, true}) {
            final String end = shaders ? "-shaders" : "";
            final int wait = shaders ? 40 : 15;
            d.section("shaders " + (shaders ? "on" : "off"));
            if (shaders) {
                d.client(() -> Driver.shaders(true));
                d.ticks(80);
            }
            for (final boolean tiny : new boolean[] {false, true}) {
                d.section("another size");
                d.command("dwindle size @s " + Scene.SIZE * (tiny ? 1 : SIDE));
                d.ticks(20);
                for (final View v : views) picture(v, tiny, end, wait);
            }
            d.section("carried" + end);
            d.command("item replace entity @s weapon.mainhand with air");
            d.command("dwindle size @s 1");
            d.ticks(20);
            carried(end, wait);
        }
        for (final boolean tiny : new boolean[] {false, true}) {
            d.command("dwindle size @s " + Scene.SIZE * (tiny ? 1 : SIDE));
            torch(tiny);
        }
        d.section("standing still");
        d.command("item replace entity @s weapon.mainhand with air");
        d.ticks(40);
        final long[] before = new long[3];
        final int[] frame = new int[1];
        d.client(() -> {
            System.arraycopy(TinyModels.tally(), 0, before, 0, 3);
            frame[0] = mc.levelRenderer.getTicks();
        });
        d.ticks(100);
        d.client(() -> {
            final long[] t = TinyModels.tally();
            final JsonObject o = Driver.part("still");
            o.addProperty("ticks", mc.levelRenderer.getTicks() - frame[0]);
            o.addProperty("times", t[0] - before[0]);
            o.addProperty("micros", t[2] - before[2]);
            Driver.say(o);
        });
        d.section("what the faces cost");
        d.client(() -> {
            final long[] t = TinyModels.tally();
            final JsonObject o = Driver.part("faces");
            o.addProperty("times", t[0]);
            o.addProperty("faces", t[1]);
            o.addProperty("micros", t[2]);
            Driver.say(o);
        });
    }

    /** What LambDynamicLights gives to the blocks of the large world about a torch in the hand, from one's own to the eighth. */
    private void torch(final boolean tiny) {
        d.section("the torch outside");
        d.command("item replace entity @s weapon.mainhand with torch");
        scene.place(things.at(true).getX() + 8.5, Y, things.at(true).getZ() + 24.5, 180, 0, false);
        d.ticks(20);
        d.client(() -> {
            final JsonObject o = Driver.part("torch");
            o.addProperty("tiny", tiny);
            final JsonArray levels = new JsonArray();
            try {
                final Object theirs = Class.forName("dev.lambdaurora.lambdynlights.LambDynLights").getMethod("get").invoke(null);
                final var asks = theirs.getClass().getMethod("getDynamicLightLevel", BlockPos.class);
                for (int i = 0; i <= 8; i++) levels.add(Driver.round((double) asks.invoke(theirs, mc.player.blockPosition().east(i))));
            } catch (final ReflectiveOperationException e) {
                o.addProperty("why", e.toString());
            }
            o.add("levels", levels);
            Driver.say(o);
        });
    }

    private void picture(final View v, final boolean tiny, final String end, final int wait) {
        d.section(v.name + (tiny ? ", tiny" : ", real") + end);
        d.command("time set " + v.time);
        d.command("item replace entity @s weapon.mainhand with " + (v.torch ? "torch" : "air"));
        d.server(() -> lights(v.at, tiny, v.lamps, v.candle));
        final double by = tiny ? 1.0 / SIDE : 1;
        final Vec3 to = Vec3.atLowerCornerOf(v.at.at(tiny)).add(v.stands.scale(by));
        scene.place(to.x, to.y, to.z, v.yaw, v.pitch, false);
        d.client(() -> mc.options.setCameraType(v.behind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
        drawn();
        d.ticks(wait);
        d.client(() -> {
            final JsonObject o = Driver.part("pair");
            o.addProperty("name", v.name + end);
            o.addProperty("tiny", tiny);
            o.addProperty("size", mc.player.getScale());
            // how far from where they should stand, in blocks of the scene
            o.addProperty("off", Driver.round(mc.player.position().distanceTo(to) / by));
            Driver.say(o);
            Driver.shot(v.name + end + (tiny ? "-tiny" : "-real"));
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
    }

    /** Until every part of the terrain in sight is built, or ten seconds. */
    private void drawn() {
        final int[] n = {0};
        d.ticks(5);
        d.until(() -> mc.levelRenderer.hasRenderedAllSections() || ++n[0] > 200);
    }

    /** The house in a large hand beside plain planks in the other, from outside, and in the bag. */
    private void carried(final String end, final int wait) {
        d.server(() -> {
            lights(house, true, true, false);
            final BlockPos at = house.at(true);
            final BlockState s = Scene.level().getBlockState(at);
            Driver.player().setItemInHand(InteractionHand.MAIN_HAND, s.getBlock().getCloneItemStack(Scene.level(), at, s));
            Driver.player().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.OAK_PLANKS));
        });
        for (final int time : new int[] {DAY, NIGHT}) {
            final String when = (time == DAY ? "day" : "night") + end;
            d.command("time set " + time);
            scene.place(house.at(true).getX() + 0.5, Y, house.at(true).getZ() + 2.4, 180, 30, false);
            d.client(() -> mc.options.hideGui = false);
            drawn();
            d.ticks(wait);
            d.client(() -> {
                Driver.shot("carried-hand-" + when);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });
            d.ticks(wait);
            d.client(() -> {
                Driver.shot("carried-others-" + when);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.guiScale().set(3);
                mc.resizeDisplay();
                mc.setScreen(new InventoryScreen(mc.player));
            });
            d.ticks(wait);
            d.client(() -> {
                Driver.shot("carried-bag-" + when);
                mc.setScreen(null);
                mc.options.guiScale().set(1);
                mc.resizeDisplay();
                mc.options.hideGui = true;
            });
            d.ticks(5);
        }
        d.command("clear @s");
    }

    // ---- built twice ------------------------------------------------------------------------------------------------

    private static void real(final Stage s) {
        final BlockPos at = s.at(false);
        if (s.carved) for (final BlockPos p : BlockPos.betweenClosed(0, 0, 0, SIDE - 1, SIDE - 1, SIDE - 1)) if (!s.blocks.containsKey(p)) Scene.level().setBlock(at.offset(p), Blocks.STONE.defaultBlockState(), 2 | 16);
        s.blocks.forEach((p, b) -> Scene.level().setBlock(at.offset(p), b, 2 | 16));
    }

    private static void tiny(final Stage s) {
        final Map<BlockPos, Map<Integer, BlockState>> all = new HashMap<>();
        s.blocks.forEach((p, b) -> all.computeIfAbsent(block(s, p), k -> new HashMap<>()).put(cell(p), b));
        all.forEach((at, cells) -> {
            if (!s.carved) {
                House.set(Scene.level(), at, TinyCells.of(cells));
                return;
            }
            final BlockState stone = Blocks.STONE.defaultBlockState();
            final TinyCells uncut = TinyCells.uncut(Piece.of(stone));
            Scene.level().setBlock(at, stone, 2);
            TinyBlockEntity.begins(Scene.level(), at, uncut).put(uncut.with(cells));
        });
    }

    private static BlockPos block(final Stage s, final BlockPos p) {
        return s.at(true).offset(p.getX() / SIDE, p.getY() / SIDE, p.getZ() / SIDE);
    }

    private static int cell(final BlockPos p) {
        return Spot.whole(p.getX() % SIDE, p.getY() % SIDE, p.getZ() % SIDE);
    }

    /** The house's two lanterns and its candle, in the real one or in the tiny one. */
    private static void lights(final Stage s, final boolean tiny, final boolean lamps, final boolean candle) {
        if (!s.name.equals("house")) return;
        final BlockState lamp = lamps ? LANTERN : AIR;
        final Map<BlockPos, BlockState> all = Map.of(LAMP_CLOSED, lamp, LAMP_OPEN, lamp, CANDLE_AT, CANDLE.setValue(CandleBlock.LIT, candle));
        if (!tiny) {
            all.forEach((p, b) -> Scene.level().setBlock(s.at(false).offset(p), b, 2 | 16));
            return;
        }
        final Map<Integer, BlockState> cells = new HashMap<>();
        all.forEach((p, b) -> cells.put(cell(p), b));
        final TinyBlockEntity here = (TinyBlockEntity) Scene.level().getBlockEntity(s.at(true));
        if (cells.entrySet().stream().anyMatch(e -> here.cells().state(e.getKey()) != e.getValue())) here.put(here.cells().with(cells));
    }

    // ---- what is built ----------------------------------------------------------------------------------------------

    private static void fill(final Map<BlockPos, BlockState> in, final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final Block b) {
        for (final BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) in.put(p.immutable(), b.defaultBlockState());
    }

    /** Two rooms, four high: the western one shut on all sides, the eastern one with a doorway to the south and two windows to the east, one of them of glass. */
    private static Map<BlockPos, BlockState> house() {
        final Map<BlockPos, BlockState> m = new HashMap<>();
        fill(m, 0, 0, 0, 15, 0, 15, Blocks.GRASS_BLOCK);
        fill(m, 1, 0, 1, 14, 0, 12, Blocks.SPRUCE_PLANKS);
        fill(m, 1, 1, 1, 14, 5, 12, Blocks.OAK_PLANKS);
        fill(m, 2, 1, 2, 7, 4, 11, Blocks.AIR);
        fill(m, 9, 1, 2, 13, 4, 11, Blocks.AIR);
        fill(m, 11, 1, 12, 11, 2, 12, Blocks.AIR);
        fill(m, 14, 2, 3, 14, 3, 4, Blocks.AIR);
        fill(m, 14, 2, 7, 14, 3, 8, Blocks.GLASS);
        fill(m, 13, 1, 2, 13, 2, 2, Blocks.BOOKSHELF);
        fill(m, 9, 1, 2, 9, 1, 2, Blocks.CRAFTING_TABLE);
        fill(m, 7, 1, 2, 7, 1, 2, Blocks.BOOKSHELF);
        m.put(new BlockPos(3, 1, 2), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        m.put(CANDLE_AT, CANDLE);
        m.values().removeIf(BlockState::isAir);
        return m;
    }

    /** Side by side under the open sky: what shines, what is seen through, what sways and what gleams. */
    private static Map<BlockPos, BlockState> things() {
        final Map<BlockPos, BlockState> m = new HashMap<>();
        fill(m, 0, 0, 0, 15, 0, 15, Blocks.SMOOTH_STONE);
        final BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        final BlockState[] front = {leaves, Blocks.GLASS.defaultBlockState(), Blocks.LANTERN.defaultBlockState(), Blocks.DIAMOND_ORE.defaultBlockState(), Blocks.IRON_BLOCK.defaultBlockState(), Blocks.GLOWSTONE.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState()};
        final BlockState[] back = {Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), Blocks.OBSIDIAN.defaultBlockState(), Blocks.WHITE_CONCRETE.defaultBlockState(), Blocks.EMERALD_BLOCK.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState(), Blocks.LAPIS_ORE.defaultBlockState()};
        for (int i = 0; i < front.length; i++) {
            m.put(new BlockPos(2 + 2 * i, 1, 7), front[i]);
            m.put(new BlockPos(2 + 2 * i, 1, 4), back[i]);
            m.put(new BlockPos(2 + 2 * i, 2, 4), back[i]);
        }
        m.put(new BlockPos(2, 2, 7), leaves);
        m.put(new BlockPos(14, 2, 7), Blocks.POPPY.defaultBlockState());
        return m;
    }

    /** What is taken out of the stone: a niche from the south with a step at its back, and a side chamber that no daylight reaches straight. */
    private static Map<BlockPos, BlockState> hole() {
        final Map<BlockPos, BlockState> m = new HashMap<>();
        fill(m, 6, 1, 5, 11, 5, 15, Blocks.AIR);
        fill(m, 1, 1, 5, 5, 3, 8, Blocks.AIR);
        fill(m, 7, 2, 3, 10, 5, 4, Blocks.AIR);
        return m;
    }

    /** Shut on all sides, with one lantern in the western block; the middle lies between two real blocks. */
    private static Map<BlockPos, BlockState> hall() {
        final Map<BlockPos, BlockState> m = new HashMap<>();
        fill(m, 1, 0, 4, 30, 5, 11, Blocks.STONE_BRICKS);
        fill(m, 2, 1, 5, 29, 4, 10, Blocks.AIR);
        m.values().removeIf(BlockState::isAir);
        m.put(new BlockPos(22, 1, 5), Blocks.OAK_PLANKS.defaultBlockState());
        m.put(new BlockPos(6, 4, 7), LANTERN);
        return m;
    }
}
