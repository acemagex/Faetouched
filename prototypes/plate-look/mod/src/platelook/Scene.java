package platelook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.StationEntity;
import dev.acemagex.heddle.api.client.SheetMesh;
import dev.acemagex.stint.api.client.MarkRings;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** The pack's knee plate from the flat sheet to the finished piece, struck and turned with the game's own mouse handler. */
final class Scene {

    private static final int FLOOR = -60;
    private static final BlockPos ANVIL = new BlockPos(0, FLOOR, 0), HEARTH = new BlockPos(3, FLOOR, 0);
    private static final int USE = GLFW.GLFW_MOUSE_BUTTON_RIGHT, ATTACK = GLFW.GLFW_MOUSE_BUTTON_LEFT;
    private static final ResourceLocation KNEE = ResourceLocation.parse("faetouched:armour_knee");
    private static final int FIELD = 16;

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();
    private float yaw;

    Scene(final Driver d) {
        this.d = d;
    }

    void script() {
        d.command("fill -9 -61 -9 12 -61 9 minecraft:smooth_stone");
        d.command("setblock 0 -60 0 anneal:smiths_anvil[facing=south]");
        d.command("setblock 3 -60 0 anneal:forge_hearth[facing=south]");
        d.ticks(20);
        there("the pack's work file loads", () -> AnnealData.server().works().containsKey(KNEE));
        layAndLift();
        order();
        dent();
        turning();
        finish();
        cold();
        west();
        elsewhere();
        shaded();
        cost();
    }

    // ---- by hand ----------------------------------------------------------------------------------------------------

    private void layAndLift() {
        hold("faetouched:armour_knee_flat");
        before(1.35);
        aim(() -> Vec3.atBottomCenterOf(ANVIL).add(0.2, 1, 0.2));
        // held on well past the laying, as a finger does
        d.client(() -> Driver.button(USE, true));
        d.ticks(12);
        d.client(() -> Driver.button(USE, false));
        d.ticks(5);
        there("the flat sheet is laid on the anvil, and stays while the key is held on", () -> !anvil().held().isEmpty());
        shoot("01-cold-and-flat");
        aim(this::due);
        click(USE);
        there("a short press lifts it off, and unworked it is a plain sheet again", () -> anvil().held().isEmpty() && Driver.player().getInventory().contains(s -> s.is(item("faetouched:armour_knee_flat"))));
    }

    private void order() {
        hold("anneal:smiths_hammer");
        lay(1080, () -> MarkState.START, 0);
        d.ticks(5);
        aim(this::due);
        d.ticks(5);
        shoot("02-hot-and-flat");
        good(3);
        there("three blows on the middle do it", () -> blows() == 3 && dueNow() == 1);
        shoot("03-middle-done");
        good(3);
        there("six blows", () -> blows() == 6 && marks().dents().isEmpty());
        aim(() -> at(anvilHere(), new Vec3(0, 0, 0)));
        d.ticks(5);
        shoot("04-half-done");
        aim(this::due);
        click(USE);
        there("half done, it is lifted with its blows", () -> anvil().held().isEmpty() && Driver.player().getInventory().contains(s -> s.is(AnnealItems.PIECE.get()) && s.get(AnnealItems.PIECE_STATE.get()).piece().blows() == 6));
        hold("anneal:smiths_hammer");
        lay(1080, Scene::half, 0);
    }

    private void dent() {
        aim(() -> onSheet(0.08, 0.05));
        click(ATTACK);
        there("a blow beside the marks leaves a dent", () -> marks().dents().size() == 1 && blows() == 6);
        shoot("05-dent");
    }

    private void turning() {
        good(1);
        aim(() -> at(anvilHere(), new Vec3(0, 0, 0)));
        d.ticks(5);
        shoot("06-due-on-the-far-side");
        d.client(() -> {
            Driver.note("the due mark, seen from here", side().toString());
            Driver.check("no arrow sends the smith the long way round: " + side(), side() != MarkPlan.Side.TURN_LEFT);
        });
        d.client(() -> {
            yaw = mc.player.getYRot();
            Driver.button(USE, true);
        });
        d.ticks(2);
        for (int i = 0; i < 25; i++) {
            d.client(() -> Driver.move(15, 1));
            d.ticks(1);
            if (i == 12) shoot("07-while-turning");
        }
        d.client(() -> Driver.check("the view stands still while it turns: " + yaw + " and " + mc.player.getYRot(), Math.abs(mc.player.getYRot() - yaw) < 0.01));
        d.client(() -> Driver.button(USE, false));
        d.ticks(6);
        d.server(() -> Driver.check("the hand turned it by about 140 degrees: " + anvil().turn(), Math.abs(anvil().turn() - 140) < 6));
        there("and did not lift it", () -> !anvil().held().isEmpty());
        d.client(() -> Driver.check("and the mark can be seen now: " + side(), side() == MarkPlan.Side.SEEN));
        shoot("08-turned");
        d.client(() -> Driver.move(40, 0));
        d.ticks(3);
        d.client(() -> Driver.check("the look is free again", Math.abs(mc.player.getYRot() - yaw) > 3));
    }

    private void finish() {
        for (int i = 0; i < 5; i++) {
            near();
            good(1);
        }
        there("the marks are done and the dent is left: " + "due 6", () -> blows() == 12 && dueNow() == 6);
        near();
        aim(this::due);
        d.ticks(5);
        shoot("09-the-dent-is-left");
        click(ATTACK);
        d.ticks(4);
        there("raising it finishes the knee", () -> anvil().held().is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(KNEE)));
        aim(() -> Vec3.atBottomCenterOf(ANVIL).add(0, 1.1, 0));
        shoot("10-finished");
        close(35);
        shoot("11-finished-from-above");
    }

    private void cold() {
        before(1.35);
        lay(500, Scene::half, 0);
        d.ticks(5);
        near();
        aim(this::due);
        d.ticks(4);
        shoot("12-too-cold-no-rings");
        click(ATTACK);
        there("cold metal cracks", () -> piece().cracks() == 1 && blows() == 6);
    }

    /** An anvil that looks another way: what is drawn, met and struck must turn with it. */
    private void west() {
        d.command("setblock 0 -60 0 anneal:smiths_anvil[facing=west]");
        d.ticks(5);
        lay(1080, Scene::half, 0);
        aim(() -> at(anvilHere(), Vec3.ZERO));
        d.ticks(4);
        shoot("12b-facing-west");
        near();
        good(1);
        there("on an anvil that faces west a blow counts too", () -> blows() == 7 && marks().dents().isEmpty());
        d.command("setblock 0 -60 0 anneal:smiths_anvil[facing=south]");
        d.ticks(5);
    }

    private void elsewhere() {
        lay(1080, Scene::half, 0);
        d.command("time set midnight");
        d.ticks(10);
        aim(this::due);
        shoot("13-at-night");
        d.command("time set 5000");
        close(50);
        shoot("14-half-done-from-above");
        d.server(() -> ((StationEntity) Driver.player().serverLevel().getBlockEntity(HEARTH)).lay(knee(1080, half())));
        d.command("tp @s 3.5 -60 1.9 180 35");
        d.ticks(10);
        shoot("15-in-the-hearth");
        d.server(() -> {
            Driver.player().getInventory().setItem(0, knee(1080, half()));
            Driver.player().getInventory().setItem(1, knee(20, MarkState.START));
            Driver.player().getInventory().setItem(2, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(KNEE)));
        });
        d.ticks(10);
        shoot("16-in-the-hand");
        d.client(() -> mc.player.getInventory().selected = 2);
        d.ticks(15);
        shoot("17-finished-in-the-hand");
        d.client(() -> mc.player.getInventory().selected = 3);
    }

    private void shaded() {
        d.client(() -> Driver.shaders(true));
        d.ticks(100);
        hold("anneal:smiths_hammer");
        before(1.35);
        lay(1080, Scene::half, 0);
        d.ticks(10);
        aim(this::due);
        d.ticks(5);
        shoot("18-shaders-hot");
        lay(700, Scene::half, 0);
        d.ticks(10);
        shoot("19-shaders-cherry");
        d.client(() -> Driver.shaders(false));
        d.ticks(60);
    }

    // ---- what it costs -----------------------------------------------------------------------------------------------

    /** Sixteen anvils in view, bare and with a hot plate each, from flat to all but done, in turns. And what one blow's new sheet and rings take to make. */
    private void cost() {
        d.command("fill -8 -60 -8 8 -60 -5 minecraft:air");
        for (int i = 0; i < FIELD; i++) d.command("setblock " + (i % 8 - 4) + " -60 " + (-2 - 2 * (i / 8)) + " anneal:smiths_anvil[facing=south]");
        d.command("tp @s 0.0 -60 2.6 180 20");
        d.ticks(40);
        final double[] bare = new double[4], full = new double[4];
        for (int round = 0; round < 4; round++) {
            final int n = round;
            for (final boolean with : round % 2 == 0 ? new boolean[] {false, true} : new boolean[] {true, false}) {
                d.server(() -> field(with));
                d.ticks(30);
                d.client(d::watchFrames);
                d.until(() -> d.frames() >= 400);
                d.client(() -> (with ? full : bare)[n] = d.medianFrame());
            }
        }
        d.client(() -> {
            Driver.note("frames, ms, sixteen bare anvils", Arrays.toString(bare));
            Driver.note("frames, ms, sixteen plates with rings", Arrays.toString(full));
            Driver.note("one plate, ms a frame", String.format("%.4f", (median(full) - median(bare)) / FIELD));
            final var plate = AnnealData.client().works().get(KNEE).plate().orElseThrow();
            final MarkPlan plan = plate.plan();
            final MarkRings.Look look = new MarkRings.Look(plate.textures().ring(), plate.textures().dent(), plate.textures().arrow());
            final double[] made = new double[300];
            for (int i = 0; i < made.length; i++) {
                final MarkState s = half();
                final long from = System.nanoTime();
                final SheetMesh mesh = SheetMesh.of(plan.sheet(s));
                // the rings are laid when they are first drawn
                MarkRings.of(plan, s, mesh).draw(new PoseStack().last(), type -> NOWHERE, look, new Vec3(0, 0.8, 1.35), 0);
                made[i] = (System.nanoTime() - from) / 1e6;
            }
            Driver.note("a blow's new sheet and rings, ms", String.format("first %.3f, median %.3f", made[0], median(made)));
        });
    }

    private static void field(final boolean with) {
        for (int i = 0; i < FIELD; i++) {
            final AnvilEntity a = (AnvilEntity) Driver.player().serverLevel().getBlockEntity(new BlockPos(i % 8 - 4, FLOOR, -2 - 2 * (i / 8)));
            a.lay(with ? knee(1140, after(i % 12)) : ItemStack.EMPTY);
        }
    }

    /** Takes what is drawn and keeps nothing. */
    private static final VertexConsumer NOWHERE = new VertexConsumer() {
        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }
    };

    private static double median(final double[] of) {
        final double[] s = of.clone();
        Arrays.sort(s);
        return s[s.length / 2];
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------

    private static Plate plate() {
        return AnnealData.server().works().get(KNEE).plate().orElseThrow();
    }

    /** Six good blows on. */
    private static MarkState half() {
        return after(6);
    }

    private static MarkState after(final int blows) {
        final MarkPlan plan = AnnealData.client().works().get(KNEE).plate().orElseThrow().plan();
        MarkState s = MarkState.START;
        for (int i = 0; i < blows; i++) s = plan.strike(s, plan.place(s, plan.due(s).orElseThrow())).after();
        return s;
    }

    private static ItemStack knee(final double degrees, final MarkState marks) {
        int blows = 0;
        for (int k = 0; k < 6; k++) blows += marks.hits(k);
        return AnnealItems.piece(new PieceState(KNEE, new Piece(degrees, Driver.player().level().getGameTime(), 0, 1, false, blows, 0, Piece.UNTOLD, Quenched.NEVER), marks));
    }

    /** The marks are asked for when the step runs: the script is written while the mods load, before any data is read. */
    private void lay(final double degrees, final Supplier<MarkState> marks, final float turn) {
        d.server(() -> {
            anvil().lay(knee(degrees, marks.get()));
            anvil().turn(turn);
        });
        d.ticks(4);
    }

    private static AnvilEntity anvil() {
        return (AnvilEntity) Driver.player().serverLevel().getBlockEntity(ANVIL);
    }

    private AnvilEntity anvilHere() {
        return (AnvilEntity) mc.level.getBlockEntity(ANVIL);
    }

    private static PieceState state(final AnvilEntity a) {
        return a.held().get(AnnealItems.PIECE_STATE.get());
    }

    private static Piece piece() {
        return state(anvil()).piece();
    }

    private static MarkState marks() {
        return state(anvil()).marks();
    }

    private static int blows() {
        return piece().blows();
    }

    private static int dueNow() {
        return plate().plan().due(marks()).orElse(-1);
    }

    /** The due mark, as the client has it. */
    private Vec3 due() {
        final AnvilEntity a = anvilHere();
        final MarkPlan plan = a.plate().orElseThrow().plan();
        return at(a, plan.place(state(a).marks(), plan.due(state(a).marks()).orElseThrow()));
    }

    private MarkPlan.Side side() {
        final AnvilEntity a = anvilHere();
        final Plate p = a.plate().orElseThrow();
        final MarkState s = state(a).marks();
        return p.plan().side(p.plan().sheet(s), s, p.plan().due(s).orElseThrow(), a.onPlate(p, mc.player.getEyePosition(), a.turn()));
    }

    private static net.minecraft.world.item.Item item(final String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private Vec3 onSheet(final double x, final double z) {
        final AnvilEntity a = anvilHere();
        return at(a, a.plate().orElseThrow().plan().bent(state(a).marks(), x, z));
    }

    private static Vec3 at(final AnvilEntity a, final Vec3 local) {
        return a.rest(a.plate().orElseThrow()).add(local.yRot((float) Math.toRadians(a.heading(a.turn()))));
    }

    /** Turns the due mark to the player's side, as a smith would. */
    private void near() {
        d.server(() -> {
            final Vec3 m = plate().plan().place(marks(), dueNow());
            anvil().turn((float) Math.toDegrees(Math.atan2(-m.x, m.z)) - anvil().heading(0));
        });
        d.ticks(12);
    }

    private void good(final int n) {
        for (int i = 0; i < n; i++) {
            aim(this::due);
            click(ATTACK);
            d.ticks(3);
        }
    }

    private void hold(final String item) {
        d.server(() -> Driver.player().getInventory().clearContent());
        d.client(() -> mc.player.getInventory().selected = 0);
        d.command("give @s " + item);
        d.ticks(5);
    }

    private void before(final double far) {
        d.command("tp @s 0.5 -60 " + (0.5 + far) + " 180 30");
        d.ticks(6);
    }

    /** From a step up, close and looking down: for the eye alone. */
    private void close(final int pitch) {
        d.command("setblock 0 -60 1 minecraft:smooth_stone_slab");
        d.command("tp @s 0.5 -59.5 " + (pitch > 40 ? "1.3" : "1.5") + " 180 " + pitch);
        d.ticks(8);
        aim(() -> Vec3.atBottomCenterOf(ANVIL).add(0, 1.15, 0));
        d.ticks(2);
        d.command("setblock 0 -60 1 minecraft:air");
    }

    private void aim(final Supplier<Vec3> at) {
        d.client(() -> {
            final Vec3 way = at.get().subtract(mc.player.getEyePosition());
            final float y = (float) Math.toDegrees(Math.atan2(-way.x, way.z)), p = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
            mc.player.setYRot(y);
            mc.player.setXRot(p);
            mc.player.yRotO = y;
            mc.player.xRotO = p;
            mc.player.setYHeadRot(y);
        });
        d.ticks(2);
    }

    private void click(final int button) {
        d.client(() -> Driver.button(button, true));
        d.ticks(2);
        d.client(() -> Driver.button(button, false));
        d.ticks(3);
    }

    private void shoot(final String name) {
        d.client(() -> Driver.shot(name));
    }

    private void there(final String what, final BooleanSupplier holds) {
        d.server(() -> Driver.check(what, holds.getAsBoolean()));
    }
}
