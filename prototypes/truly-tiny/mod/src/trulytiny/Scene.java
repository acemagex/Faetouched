package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.client.Eyes;
import java.util.Set;
import java.util.function.DoubleSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * One room of the overworld at y 100, with magenta behind its wall, under its floor and above its ceiling; a pool; one
 * overhanging block; and a Create lift beside it. All lengths of the body follow from {@link #SIZE}, which is Dwindle's own as shipped.
 */
public final class Scene {

    static final int LIFT_X = 20, LIFT_Y = 112;
    static final double SIZE = 0.03125;
    private static final int FLOOR = 100, WALL = 4, CEILING = 104;
    private static final double HALF = 0.3 * SIZE, TALL = 1.8 * SIZE, HAIR = 2e-4, WATER = FLOOR - 1 / 9.0;
    /** A block's middle, away from the pool, touching the wall. */
    private static final double X = 0.8, TOUCHING = WALL - HALF - HAIR;

    /** Read by the mixin: the picture begins 0.05 blocks from the eyes, as without the mod. */
    public static volatile boolean unmended;

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();

    /** For the mixins, which live in a package of their own. */
    public static boolean guest() {
        return Flights.guest;
    }

    public static void wasPut() {
        Flights.put++;
    }

    Scene(final Driver d) {
        this.d = d;
    }

    void script() {
        if ("lift".equals(System.getProperty("trulytiny.only"))) {
            new Lift(d, this).script();
            return;
        }
        if ("among".equals(System.getProperty("trulytiny.only"))) {
            new Among(d, this).script();
            return;
        }
        if ("moves".equals(System.getProperty("trulytiny.only"))) {
            new Moves(d, this).script();
            return;
        }
        if ("flight".equals(System.getProperty("trulytiny.only"))) {
            new Flights(d, this).script();
            return;
        }
        if ("numbers".equals(System.getProperty("trulytiny.only"))) {
            new Flights(d, this).numbers();
            return;
        }
        if ("held".equals(System.getProperty("trulytiny.only"))) {
            new Held(d, this).script();
            return;
        }
        if ("golem".equals(System.getProperty("trulytiny.only"))) {
            // by name: it is compiled only with the mods it needs
            try {
                ((Runnable) Class.forName("trulytiny.Golems").getDeclaredConstructor(Driver.class, Scene.class).newInstance(d, this)).run();
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return;
        }
        if ("spells".equals(System.getProperty("trulytiny.only"))) {
            new Spells(d, this).script();
            return;
        }
        if ("carry".equals(System.getProperty("trulytiny.only"))) {
            new Carry(d, this).script();
            return;
        }
        if ("hands".equals(System.getProperty("trulytiny.only"))) {
            new Building(d, this).script();
            return;
        }
        if ("carve".equals(System.getProperty("trulytiny.only"))) {
            new Carves(d, this).script();
            return;
        }
        if ("lights".equals(System.getProperty("trulytiny.only"))) {
            new Lights(d, this).script();
            return;
        }
        if ("small".equals(System.getProperty("trulytiny.only"))) {
            new Smalls(d, this).script();
            return;
        }
        final boolean rooms = "rooms".equals(System.getProperty("trulytiny.only"));
        if (rooms || "houses".equals(System.getProperty("trulytiny.only"))) {
            new Houses(d, this).script(rooms);
            return;
        }
        final Outside outside = new Outside(d, this);
        build();
        outside.build();
        if ("outside".equals(System.getProperty("trulytiny.only"))) {
            outside(outside);
            return;
        }
        cost("full-size");
        tiny(true);
        cost("tiny");
        outside.pixels();
        views(false);
        walk(false);
        walk(true);
        water();
        again();
        d.client(() -> Driver.shaders(true));
        d.ticks(60);
        views(true);
        d.client(() -> Driver.shaders(false));
        outside(outside);
        lift();
    }

    private void outside(final Outside outside) {
        d.client(() -> Driver.shaders(true));
        d.ticks(60);
        outside.hills(true);
        d.client(() -> Driver.shaders(false));
        d.ticks(60);
        outside.hills(false);
    }

    // ---- the stage --------------------------------------------------------------------------------------------------

    static ServerLevel level() {
        return Driver.server().getLevel(Level.OVERWORLD);
    }

    private static void fill(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final Block b) {
        for (final BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) level().setBlock(p, b.defaultBlockState(), 2 | 16);
    }

    void build() {
        d.server(() -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 1; z++) level().setChunkForced(x, z, true);
            fill(-14, 97, -15, 14, 97, 8, Blocks.MAGENTA_CONCRETE);
            fill(-14, 99, -15, 14, 99, 4, Blocks.LIGHT_GRAY_CONCRETE);
            fill(-14, 100, 4, 14, 103, 4, Blocks.WHITE_CONCRETE);
            fill(-14, 98, 8, 14, 106, 8, Blocks.MAGENTA_CONCRETE);
            fill(-14, CEILING, -15, 14, CEILING, 4, Blocks.YELLOW_CONCRETE);
            fill(-14, 106, -15, 14, 106, 8, Blocks.MAGENTA_CONCRETE);
            // light in the room and in the gaps, or the magenta would be black
            for (int x = -12; x <= 12; x += 4) {
                for (final int y : new int[] {98, 101, 105}) for (int z = -13; z <= 7; z += 4) level().setBlock(new BlockPos(x, y, z), Blocks.LIGHT.defaultBlockState(), 2);
                level().setBlock(new BlockPos(x, 102, 6), Blocks.LIGHT.defaultBlockState(), 2);
            }
            // a pool with a full block of stone about it
            fill(-3, 96, -12, 4, 98, -5, Blocks.STONE);
            fill(-1, 97, -10, 2, 99, -7, Blocks.WATER);
            // a ledge: one block overhead, open to three sides
            fill(-9, 101, -3, -9, 101, -3, Blocks.SMOOTH_STONE);
            // the lift
            fill(LIFT_X, LIFT_Y - 1, 0, LIFT_X, LIFT_Y - 1, 0, Blocks.POLISHED_ANDESITE);
        });
        d.command("setblock " + LIFT_X + " " + LIFT_Y + " 0 create:rope_pulley[axis=x]");
        d.command("setblock " + (LIFT_X + 1) + " " + LIFT_Y + " 0 create:creative_motor[facing=west]");
        d.server(() -> motor(0));
        place(X, FLOOR, 0, 0, 0, false);
        d.ticks(80);
    }

    // ---- the player -------------------------------------------------------------------------------------------------

    void place(final double x, final double y, final double z, final float yaw, final float pitch, final boolean flies) {
        final int[] waited = {0};
        d.client(this::noKeys);
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            p.getAbilities().flying = flies;
            p.onUpdateAbilities();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(level(), x, y, z, Set.of(), yaw, pitch);
        });
        d.ticks(3);
        d.until(() -> {
            if (++waited[0] > 200) throw new IllegalStateException("the player did not arrive: " + mc.player.position());
            return mc.player.position().distanceTo(new Vec3(x, y, z)) < 0.5;
        });
        d.client(() -> mc.player.setDeltaMovement(Vec3.ZERO));
        look(yaw, pitch);
        d.ticks(10);
    }

    /** In mid-air: on a block that is taken away once they stand on it. (Taking their gravity doesn't do: the jetpack's mod gives it back every tick.) */
    void hang(final double x, final double y, final double z) {
        final BlockPos under = BlockPos.containing(x, y - 1, z);
        d.server(() -> level().setBlock(under, Blocks.BARRIER.defaultBlockState(), 3));
        d.ticks(5);
        place(x, y, z, 0, 0, false);
        d.server(() -> level().setBlock(under, Blocks.AIR.defaultBlockState(), 3));
        d.until(() -> mc.level.getBlockState(under).isAir() && !mc.player.onGround());
    }

    private void look(final float yaw, final float pitch) {
        d.client(() -> {
            final LocalPlayer p = mc.player;
            p.setYRot(yaw);
            p.setXRot(pitch);
            p.yRotO = yaw;
            p.xRotO = pitch;
            p.setYHeadRot(yaw);
        });
        d.ticks(3);
    }

    private void noKeys() {
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keyShift.setDown(false);
        mc.options.keySprint.setDown(false);
        mc.options.keyUse.setDown(false);
    }

    void tiny(final boolean tiny) {
        d.command(tiny ? "dwindle" : "dwindle grow");
        d.ticks(20);
        d.client(() -> {
            if (Math.abs(mc.player.getScale() - (tiny ? SIZE : 1)) > 1e-4) throw new IllegalStateException("the player's size is " + mc.player.getScale());
        });
    }

    // ---- what one sees ----------------------------------------------------------------------------------------------

    private void views(final boolean shaders) {
        for (final int view : new int[] {70, 110}) {
            d.client(() -> mc.options.fov().set(view));
            for (final boolean control : view == 70 ? new boolean[] {true, false} : new boolean[] {false}) {
                d.client(() -> unmended = control);
                place(X, FLOOR, TOUCHING, 0, 0, false);
                shot("straight", 0, 0, view, shaders, control);
                shot("along", -75, 0, view, shaders, control);
                shot("foot", 0, 50, view, shaders, control);
                shot("away", 180, 5, view, shaders, control);
                place(X, CEILING - TALL - HAIR, 0, 0, -90, true);
                shot("ceiling", 0, -90, view, shaders, control);
                shot("ceiling, ahead", 0, -40, view, shaders, control);
                d.client(() -> unmended = false);
            }
            d.client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            place(X, FLOOR, TOUCHING, 180, 0, false);
            shot("behind, back to the wall", 180, 0, view, shaders, false);
            shot("behind, along the wall", 100, 0, view, shaders, false);
            shot("behind, looking up", 180, -50, view, shaders, false);
            place(X, CEILING - TALL - HAIR, 0, 0, 40, true);
            shot("behind, under the ceiling", 0, 40, view, shaders, false);
            d.client(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }
        d.client(() -> mc.options.fov().set(70));
    }

    private void shot(final String what, final float yaw, final float pitch, final int view, final boolean shaders, final boolean control) {
        look(yaw, pitch);
        d.ticks(shaders ? 15 : 5); // a shader pack blends several frames
        d.client(() -> {
            final JsonObject o = Driver.part("view");
            o.addProperty("what", what);
            o.addProperty("fov", view);
            o.addProperty("shaders", shaders);
            o.addProperty("control", control);
            o.addProperty("near", Eyes.near(view, 0.05));
            if (shaders) o.addProperty("told", told());
            o.addProperty("through", Driver.shot(what.replace(",", "").replace(' ', '-') + "-" + view + (shaders ? "-shaders" : "") + (control ? "-control" : "")));
            Driver.say(o);
        });
    }

    /** What Faetouched Fixes hands to the shaders. By name, so that the scene also compiles without it. */
    private static double told() {
        try {
            return ((DoubleSupplier) Class.forName("net.faetouched.fixes.fix.iris.NearDistance").getField("NOW").get(null)).getAsDouble();
        } catch (final ReflectiveOperationException e) {
            return -1;
        }
    }

    // ---- walking ----------------------------------------------------------------------------------------------------

    /** 20 degrees off the axis: the game used to turn slow steps toward the axes. */
    private void walk(final boolean sneaks) {
        place(-6, FLOOR, 0, 20, 0, false);
        final Vec3[] from = new Vec3[1];
        d.client(() -> {
            mc.options.keyUp.setDown(true);
            mc.options.keyShift.setDown(sneaks);
        });
        d.ticks(20);
        d.client(() -> from[0] = mc.player.position());
        d.ticks(40);
        d.client(() -> {
            final Vec3 way = mc.player.position().subtract(from[0]);
            final JsonObject o = Driver.part("walk");
            o.addProperty("sneaks", sneaks);
            o.addProperty("way", Driver.round(way.horizontalDistance()));
            o.addProperty("angle", Driver.round(Math.toDegrees(Math.atan2(-way.x, way.z))));
            Driver.say(o);
            noKeys();
        });
        d.ticks(10);
    }

    // ---- water ------------------------------------------------------------------------------------------------------

    private void water() {
        // held at the surface, in the middle of the pool
        place(0.9, WATER - 0.4, -8, 0, 0, false);
        d.client(() -> mc.options.keyJump.setDown(true));
        d.ticks(80);
        final double[] at = {9, -9};
        final int[] n = {0};
        d.until(() -> {
            final double feet = mc.player.getY() - WATER;
            at[0] = Math.min(at[0], feet);
            at[1] = Math.max(at[1], feet);
            return ++n[0] >= 60;
        });
        d.client(() -> {
            final JsonObject o = Driver.part("float");
            o.addProperty("low", Driver.round(at[0]));
            o.addProperty("high", Driver.round(at[1]));
            o.addProperty("eyes", Driver.round(mc.player.getEyeHeight()));
            Driver.say(o);
            Driver.shot("float");
        });
        // then ahead, over the rim at z -6
        final int[] took = {0};
        d.client(() -> mc.options.keyUp.setDown(true));
        d.until(() -> ++took[0] > 600 || mc.player.onGround() && mc.player.getY() > FLOOR - 0.01);
        d.client(() -> {
            final JsonObject o = Driver.part("out");
            o.addProperty("ticks", took[0]);
            o.addProperty("height", Driver.round(mc.player.getY() - FLOOR));
            o.addProperty("z", Driver.round(mc.player.getZ()));
            Driver.say(o);
            noKeys();
        });
        d.ticks(10);
    }

    // ---- leaving, joining and growing -------------------------------------------------------------------------------

    private void again() {
        final Vec3[] was = new Vec3[1];
        place(-8.5, FLOOR, -2.3, 30, 0, false);
        d.server(() -> was[0] = Driver.player().position());
        d.leaveAndJoin();
        both("joined", () -> was[0]);
        d.command("dwindle grow");
        d.ticks(20);
        both("grown", () -> was[0]);
        d.client(() -> Driver.shot("grown"));
        tiny(true);
    }

    private interface Where {
        Vec3 is();
    }

    /** Where they are on both sides, and how far from where they were. */
    private void both(final String when, final Where was) {
        final Vec3[] there = new Vec3[1];
        final float[] size = new float[1];
        d.server(() -> {
            there[0] = Driver.player().position();
            size[0] = Driver.player().getScale();
        });
        d.client(() -> {
            final JsonObject o = Driver.part("both");
            o.addProperty("when", when);
            o.addProperty("size", mc.player.getScale());
            o.addProperty("sizeThere", size[0]);
            o.addProperty("apart", Driver.round(mc.player.position().distanceTo(there[0])));
            o.addProperty("moved", Driver.round(mc.player.position().distanceTo(was.is())));
            o.addProperty("free", mc.level.noCollision(mc.player, mc.player.getBoundingBox().deflate(1e-4)));
            Driver.say(o);
        });
    }

    // ---- a lift -----------------------------------------------------------------------------------------------------

    /** By name, as Create isn't on the compiler's path. */
    static void motor(final int speed) {
        try {
            final String to = "com.simibubi.create.foundation.blockEntity.behaviour.";
            final Class<?> value = Class.forName(to + "scrollValue.ScrollValueBehaviour");
            final Object be = level().getBlockEntity(new BlockPos(LIFT_X + 1, LIFT_Y, 0));
            final Object scroll = be.getClass().getMethod("getBehaviour", Class.forName(to + "BehaviourType")).invoke(be, value.getField("TYPE").get(null));
            value.getMethod("setValue", int.class).invoke(scroll, speed);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    Entity platform() {
        for (final Entity e : mc.level.entitiesForRendering()) if (e.getClass().getName().contains("ContraptionEntity")) return e;
        return null;
    }

    private void lift() {
        final int[] down = {16}, waited = {0}, id = {0};
        place(LIFT_X - 6.5, CEILING + 4, 0.5, -90, 0, true);
        d.server(() -> motor(down[0]));
        d.ticks(40);
        // which way is down depends on the motor's side
        d.server(() -> {
            if (level().getBlockState(new BlockPos(LIFT_X, LIFT_Y - 1, 0)).is(Blocks.POLISHED_ANDESITE)) {
                down[0] = -16;
                motor(-16);
            }
        });
        d.until(() -> platform() != null || ++waited[0] > 100);
        d.client(() -> {
            if (platform() == null) throw new IllegalStateException("the lift does not run");
            id[0] = platform().getId();
        });
        d.ticks(80); // until a full-size player stands clear of the pulley's block, out of which the game shoves one
        // Down and then up, each begun anew: as it turns, Create itself moves the lift to a whole block. A full-size player
        // first, to tell what is the lift's own doing.
        for (final boolean up : new boolean[] {false, true}) {
            if (up) d.server(() -> motor(-down[0]));
            for (final double size : new double[] {1, 0.25, SIZE}) ride(id, up, size, size < SIZE * 2 ? up ? 300 : 460 : 60); // it must not come to its top
        }
        d.server(() -> motor(0));
    }

    private void ride(final int[] id, final boolean up, final double size, final int ticks) {
        final double[] most = new double[3];
        final int[] n = {0};
        final JsonArray rows = new JsonArray();
        d.command("dwindle size @s " + size);
        d.ticks(10);
        d.server(() -> {
            final Entity e = level().getEntity(id[0]);
            final ServerPlayer p = Driver.player();
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(level(), e.getX() + 0.6, e.getY() + 1.2, e.getZ() + 0.6, Set.of(), 0, 20);
        });
        d.until(() -> {
            final Entity e = platform();
            if (e == null) return true;
            final double above = mc.player.getY() - e.getY() - 1, aside = Math.hypot(mc.player.getX() - e.getX() - 0.6, mc.player.getZ() - e.getZ() - 0.6);
            if (n[0] < 40) {
                final JsonArray row = new JsonArray();
                for (final double v : new double[] {above, aside, mc.player.getDeltaMovement().y, e.getY() - e.yo, mc.player.onGround() ? 1 : 0}) row.add(Driver.round(v));
                rows.add(row);
            } else {
                most[0] = Math.max(most[0], aside);
                most[1] = Math.max(most[1], Math.abs(above));
                most[2] += Math.abs(e.getY() - e.yo);
                if (Math.abs(above) > 0.5) return true;
            }
            return ++n[0] >= 40 + ticks;
        });
        d.client(() -> {
            final JsonObject o = Driver.part("lift");
            o.addProperty("up", up);
            o.addProperty("size", size);
            o.addProperty("on", n[0] >= 40 + ticks);
            o.addProperty("aside", Driver.round(most[0]));
            o.addProperty("apart", Driver.round(most[1]));
            o.addProperty("travelled", Driver.round(most[2]));
            o.add("first", rows);
            Driver.say(o);
            Driver.shot("lift-" + (up ? "up-" : "down-") + size);
        });
    }

    // ---- what it costs ----------------------------------------------------------------------------------------------

    /** Our own lines, called as often as they are in a tick and in a frame: nanoseconds each. */
    private void cost(final String who) {
        d.client(() -> {
            final double[] sink = {0};
            for (int warm = 0; warm < 3; warm++) {
                final long a = System.nanoTime();
                for (int i = 0; i < 100_000; i++) Body.follow(mc.player);
                final long b = System.nanoTime();
                for (int i = 0; i < 100_000; i++) sink[0] += Eyes.near(70, 0.05) + Eyes.near(110, 0.05) + Eyes.way(i) + Eyes.way(i) + Eyes.strength(0.1F) + Eyes.shift(0.1F);
                final long c = System.nanoTime();
                if (warm < 2) continue;
                final JsonObject o = Driver.part("cost");
                o.addProperty("who", who);
                o.addProperty("tick", (b - a) / 100_000);
                o.addProperty("frame", (c - b) / 100_000);
                o.addProperty("sum", sink[0] > 0);
                Driver.say(o);
            }
        });
    }
}
