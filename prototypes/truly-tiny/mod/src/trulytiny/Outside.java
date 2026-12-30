package trulytiny;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.dwindle.client.Eyes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Two things that a closed room doesn't show. Hills 40 to 170 blocks away: the nearer the picture begins, the less exactly the game
 * tells which of two far things is in front. And the body itself beside the pixels of a block, seen from outside.
 */
final class Outside {

    private static final int EAST = 60, MEADOW = 100, FAR = 230, WIDE = 60, STAND = 104;
    /** Only what is above this part of the picture is compared: below it the ground at one's feet is seen, which is not far. */
    private static final double FARAWAY = 0.53;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private final NativeImage[] seen = new NativeImage[3];

    Outside(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    // ---- hills ------------------------------------------------------------------------------------------------------

    void build() {
        d.server(() -> {
            final ServerLevel level = Scene.level();
            for (int x = EAST; x <= FAR; x++) for (int z = -WIDE; z <= WIDE; z++) column(level, x, z);
            put(level, EAST, STAND - 1, 0, Blocks.SMOOTH_STONE.defaultBlockState());
        });
    }

    private static int height(final int x, final int z) {
        if (x < MEADOW) return 99;
        // steep enough that the ridge at 160 blocks stands over the one at 63
        return 97 + (int) Math.round(9 * Math.sin((x - MEADOW) / 15.0) + 6 * Math.cos(z / 9.0) + (x - MEADOW) * 0.45);
    }

    private static void column(final ServerLevel level, final int x, final int z) {
        final int top = height(x, z), dice = Math.floorMod(x * 7919 + z * 104729 + x * z * 31, 100);
        final boolean wet = top < 98;
        for (int y = top - 4; y < top; y++) put(level, x, y, z, Blocks.DIRT.defaultBlockState());
        put(level, x, top, z, (wet ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState());
        if (wet) {
            for (int y = top + 1; y <= 98; y++) put(level, x, y, z, Blocks.WATER.defaultBlockState());
        } else if (dice < 25) {
            put(level, x, top + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
        } else if (dice < 28) {
            put(level, x, top + 1, z, Blocks.POPPY.defaultBlockState());
        } else if (dice == 50 && x > EAST + 10) {
            final BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int dy = 4; dy <= 6; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) + Math.abs(dz) + dy < 9) put(level, x + dx, top + dy, z + dz, leaves);
            for (int dy = 1; dy <= 5; dy++) put(level, x, top + dy, z, Blocks.OAK_LOG.defaultBlockState());
        }
    }

    private static void put(final ServerLevel level, final int x, final int y, final int z, final BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2 | 16);
    }

    /** From the top of one block, at the pack's own view distance: as a big one, then small three times, twice of them with the game's own beginning. */
    void hills(final boolean shaders) {
        view(16);
        for (final int view : new int[] {70, 110}) {
            d.client(() -> mc.options.fov().set(view));
            scene.tiny(false);
            scene.place(EAST + 0.5, STAND, 0.5, -90, 0, false);
            d.ticks(view == 70 ? 300 : 60); // the hills come in and are built
            shot("big", view, shaders, -1);
            scene.tiny(true);
            scene.place(EAST + 0.5, STAND, 0.5, -90, 0, false);
            d.client(() -> Scene.unmended = true);
            d.ticks(40);
            shot("small, begins at 0.05", view, shaders, 0);
            d.ticks(40);
            shot("small, begins at 0.05 again", view, shaders, 1);
            d.client(() -> Scene.unmended = false);
            d.ticks(40);
            shot("small", view, shaders, 2);
            d.client(() -> {
                final JsonObject o = Driver.part("hills");
                o.addProperty("fov", view);
                o.addProperty("shaders", shaders);
                o.addProperty("near", Eyes.near(view, 0.05));
                o.addProperty("apart", other(seen[0], seen[1]));
                o.addProperty("mended", other(seen[1], seen[2]));
                o.addProperty("far", far());
                Driver.say(o);
            });
        }
        d.client(() -> mc.options.fov().set(70));
        view(6);
        d.ticks(40);
    }

    /** The server sends no more land than the client last asked for, which the game does as one closes the options. */
    private void view(final int chunks) {
        d.client(() -> {
            mc.options.renderDistance().set(chunks);
            mc.options.broadcastOptions();
        });
    }

    private void shot(final String what, final int view, final boolean shaders, final int keep) {
        final String name = "hills-" + what.replace(",", "").replace(' ', '-') + "-" + view + (shaders ? "-shaders" : "");
        d.client(() -> {
            final NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            try {
                Files.createDirectories(Path.of("shots"));
                img.writeToFile(Path.of("shots", name + ".png"));
            } catch (final IOException e) {
                throw new IllegalStateException(e);
            }
            if (keep < 0) {
                img.close();
                return;
            }
            if (seen[keep] != null) seen[keep].close();
            seen[keep] = img;
        });
    }

    /** The share of sight lines into the hills that end on a block more than 140 blocks away. */
    private double far() {
        int far = 0, n = 0;
        final Vec3 from = mc.player.getEyePosition();
        for (int yaw = -110; yaw <= -70; yaw++) {
            for (int pitch = -26; pitch <= -2; pitch++) {
                final Vec3 to = from.add(Vec3.directionFromRotation(pitch, yaw).scale(200));
                final BlockHitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceTo(from) > 140) far++;
                n++;
            }
        }
        return Driver.round((double) far / n);
    }

    /** The share of the far picture in which two pictures differ plainly. */
    private static double other(final NativeImage a, final NativeImage b) {
        int differs = 0, n = 0;
        for (int x = 0; x < a.getWidth(); x++) {
            for (int y = 0; y < a.getHeight() * FARAWAY; y++) {
                final int p = a.getPixelRGBA(x, y), q = b.getPixelRGBA(x, y);
                int most = 0;
                for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((p >> shift & 0xFF) - (q >> shift & 0xFF)));
                if (most > 24) differs++;
                n++;
            }
        }
        return Driver.round((double) differs / n);
    }

    // ---- beside pixels ----------------------------------------------------------------------------------------------

    /** Seen by somebody else, from half a block away, before a wall whose pixels are easy to tell apart. */
    void pixels() {
        final double x = 9.5, wall = 1;
        d.server(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(8, 100, 0, 11, 100, 0)) set(p, Blocks.BRICKS);
            for (final BlockPos p : BlockPos.betweenClosed(8, 99, 1, 11, 99, 2)) set(p, Blocks.COBBLESTONE);
        });
        for (final double size : new double[] {0.0625, Scene.SIZE}) {
            d.command("dwindle size @s " + size);
            scene.place(x, 100, wall + 0.04, 0, 0, false);
            d.client(() -> {
                final ArmorStand eyes = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
                eyes.moveTo(x, 100.09 - eyes.getEyeHeight(), wall + 0.5, 180, 8);
                eyes.setYHeadRot(180);
                eyes.yHeadRotO = 180;
                eyes.yBodyRot = eyes.yBodyRotO = 180;
                eyes.setOldPosAndRot();
                mc.setCameraEntity(eyes);
                mc.options.fov().set(40);
            });
            d.ticks(20);
            d.client(() -> {
                Driver.shot("pixels-" + size);
                mc.setCameraEntity(mc.player);
                mc.options.fov().set(70);
                final JsonObject o = Driver.part("pixels");
                o.addProperty("size", mc.player.getScale());
                o.addProperty("tall", Driver.round(mc.player.getBbHeight() * 16));
                o.addProperty("eyes", Driver.round(mc.player.getEyeHeight() * 16));
                o.addProperty("wide", Driver.round(mc.player.getBbWidth() * 16));
                Driver.say(o);
            });
            d.ticks(5);
        }
        d.server(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(8, 100, 0, 11, 100, 0)) set(p, Blocks.AIR);
            for (final BlockPos p : BlockPos.betweenClosed(8, 99, 1, 11, 99, 2)) set(p, Blocks.LIGHT_GRAY_CONCRETE);
        });
    }

    private static void set(final BlockPos at, final Block block) {
        Scene.level().setBlock(at, block.defaultBlockState(), 2);
    }
}
