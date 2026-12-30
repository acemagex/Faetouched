package trulytiny;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * What a burning piece of Anneal's gives off in the hand, for a full-size player and for a tiny one: how wide each kind of speck is, and
 * how far from the eyes it begins. They look straight along an axis, where what starts ahead of them lies farthest beside the body.
 */
final class Held {

    /** Sparks, the smoke that each spark leaves behind as it flies, and the puffs of a piece that is about to be lost. */
    private static final String[] KINDS = {"LavaParticle", "SmokeParticle", "LargeSmokeParticle"};
    static final int FLOOR = 150;
    private static final int TICKS = 200;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Held(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        floor(d);
        piece(1);
        d.command("dwindle");
        d.ticks(20);
        d.client(() -> {
            if (Math.abs(mc.player.getScale() - Scene.SIZE) > 1e-4) throw new IllegalStateException("the size is " + mc.player.getScale());
        });
        piece(Scene.SIZE);
    }

    /** A bare floor high above the ground. */
    static void floor(final Driver d) {
        d.server(() -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 1; z++) Scene.level().setChunkForced(x, z, true);
            for (final BlockPos p : BlockPos.betweenClosed(-6, FLOOR - 1, -6, 6, FLOOR - 1, 6)) Scene.level().setBlock(p, Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16);
        });
    }

    private void piece(final double size) {
        final String who = size == 1 ? "full-size" : "tiny";
        d.section("a burning piece, " + who);
        scene.place(0.5, FLOOR, 0.5, 0, 0, false);
        d.command("gamemode survival");
        d.command("clear @s");
        d.client(() -> mc.options.hideGui = false);
        d.command("anneal piece anneal:plain_blade 1400");
        final Set<Particle> all = Collections.newSetFromMap(new IdentityHashMap<>());
        final int[] count = new int[KINDS.length], n = {0};
        final boolean[] shot = new boolean[2];
        final double[] wide = new double[KINDS.length], far = new double[KINDS.length];
        d.until(() -> {
            final Vec3 eyes = mc.player.getEyePosition();
            final int[] now = new int[KINDS.length];
            for (int k = 0; k < KINDS.length; k++) {
                for (final Particle p : Moves.specks(KINDS[k])) {
                    now[k]++;
                    if (all.add(p)) {
                        count[k]++;
                        far[k] = Math.max(far[k], p.getBoundingBox().getCenter().distanceTo(eyes));
                    }
                    wide[k] = Math.max(wide[k], 2 * ((SingleQuadParticle) p).getQuadSize(0));
                }
            }
            // once while it only sparks, and once when it is nearly lost and smokes
            if (!shot[0] && now[0] >= 2 && now[1] >= 8) {
                Driver.shot("held-" + who + "-sparks");
                shot[0] = true;
            } else if (!shot[1] && now[2] >= 2) {
                Driver.shot("held-" + who + "-smokes");
                shot[1] = true;
            }
            return ++n[0] > TICKS;
        });
        d.client(() -> {
            for (int k = 0; k < KINDS.length; k++) {
                final JsonObject o = Driver.part("held");
                o.addProperty("what", KINDS[k]);
                o.addProperty("size", size);
                o.addProperty("count", count[k]);
                o.addProperty("wide", wide[k]);
                o.addProperty("far", far[k]);
                Driver.say(o);
            }
        });
        d.command("clear @s");
        d.ticks(5);
    }
}
