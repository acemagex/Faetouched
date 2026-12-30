package trulytiny;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Flying, jumping and climbing (step 3), with the real keys, at full size and then tiny: where the player is in each tick. A
 * flight begins from rest, so that the tiny one must be the full-size one, a quarter as large. Then one grows in the middle of it.
 */
final class Moves {

    private static final int STAGE = 150, HIGH = 230;
    /** Columns of the stage, each eight blocks high with the front at z 4. */
    private static final int COBBLE = -5, STRIPPED = -3, LADDER = -1, BANNER = 1, SMOOTH = 3, BARK = 5;
    /** Three fences and a gate in the row of blocks at z -5, and a web behind them. */
    private static final int FENCE = 6, GATE = -6, ROW = -5, WEB = -4;
    private static final double GAP = 0.001;

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();

    Moves(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    void script() {
        d.server(Moves::stage);
        d.command("gamerule fallDamage false");
        d.client(Moves::grabbed);
        all(1);
        d.command("gamemode survival");
        home(1);
        d.command("dwindle");
        d.ticks(20);
        d.client(() -> {
            if (Math.abs(mc.player.getScale() - Scene.SIZE) > 1e-4) throw new IllegalStateException("the size is " + mc.player.getScale());
        });
        all(Scene.SIZE);
    }

    private static void stage() {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 1; z++) Scene.level().setChunkForced(x, z, true);
        for (final BlockPos p : BlockPos.betweenClosed(-8, STAGE - 1, -8, 8, STAGE - 1, 8)) put(p, Blocks.SMOOTH_STONE.defaultBlockState());
        final Block[] of = new Block[17];
        of[COBBLE + 8] = Blocks.COBBLESTONE;
        of[STRIPPED + 8] = Blocks.STRIPPED_OAK_LOG;
        of[SMOOTH + 8] = Blocks.WHITE_CONCRETE;
        of[BARK + 8] = Blocks.OAK_LOG;
        for (int x = -8; x <= 8; x++) for (int y = STAGE; y < STAGE + 8; y++) put(new BlockPos(x, y, 4), (of[x + 8] == null ? Blocks.SMOOTH_STONE : of[x + 8]).defaultBlockState());
        for (int y = STAGE; y < STAGE + 8; y++) put(new BlockPos(LADDER, y, 3), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        for (int x = FENCE - 1; x <= FENCE + 1; x++) put(new BlockPos(x, STAGE, ROW), Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true));
        put(new BlockPos(GATE, STAGE, ROW), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
        put(new BlockPos(WEB, STAGE, ROW - 2), Blocks.COBWEB.defaultBlockState());
        put(new BlockPos(BANNER, STAGE, 3), Blocks.WHITE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH));
    }

    private static void put(final BlockPos at, final BlockState what) {
        Scene.level().setBlock(at, what, 2 | 16);
    }

    private void all(final double size) {
        section("creative", size, () -> {
            d.command("gamemode creative");
            creative(size);
            d.command("gamemode survival");
        });
        section("dust", size, () -> dust(size));
        section("what they meet", size, () -> meets(size));
        section("jumps", size, () -> jumps(size));
        section("wall jump", size, () -> wallJump(size));
        section("climbing", size, () -> climbs(size));
        section("elytra", size, () -> elytra(size));
        section("feathered wings", size, () -> wings(size));
        section("hang glider", size, () -> glider(size));
        section("jetpack", size, () -> jetpack(size));
    }

    /** One that broke off may have left them in another size, dressed for something else, or looking from behind. */
    private void section(final String name, final double size, final Runnable plays) {
        d.section(name + (size == 1 ? ", full-size" : ", tiny"));
        d.server(() -> {
            if (!d.broke()) return;
            for (final String c : new String[] {"gamemode survival", size == 1 ? "dwindle grow" : "dwindle", "item replace entity @s armor.chest with minecraft:air", "item replace entity @s weapon.mainhand with minecraft:air",
                "curios clear @s back"}) Driver.say(c);
        });
        d.ticks(10);
        d.client(() -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
        });
        plays.run();
    }

    // ---- through the air --------------------------------------------------------------------------------------------

    private void creative(final double size) {
        final BooleanSupplier flies = () -> mc.player.getAbilities().flying;
        scene.place(0.5, HIGH, 0.5, 0, 0, true);
        keys(() -> mc.options.keyUp.setDown(true));
        record("creative, ahead", size, 60);
        scene.place(0.5, HIGH, 0.5, 0, 0, true);
        keys(() -> mc.options.keyJump.setDown(true));
        record("creative, up", size, 40);
        growsHere("creative", size, flies);
    }

    private void elytra(final double size) {
        d.command("item replace entity @s armor.chest with minecraft:elytra");
        opens();
        record("elytra", size, 100);
        seen("elytra", size);
        growsHere("elytra", size, () -> mc.player.isFallFlying());
        home(size);
        hold(Items.FIREWORK_ROCKET, 3);
        opens();
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        record("elytra with a rocket", size, 25);
        home(size);
        hold(Items.AIR, 0);
        d.command("item replace entity @s armor.chest with minecraft:air");
    }

    private void wings(final double size) {
        d.command("curios replace back 0 @s with icarus:white_feathered_wings");
        d.ticks(10);
        opens();
        keys(() -> mc.options.keyUp.setDown(true));
        record("feathered wings", size, 100);
        seen("wings", size);
        growsHere("feathered wings", size, () -> mc.player.isFallFlying());
        home(size);
        d.command("curios clear @s back");
        d.ticks(10);
    }

    /** Falls, and spreads the wings with the key that jumps; the flight then begins from rest. */
    private void opens() {
        final int[] n = {0};
        scene.hang(0.5, HIGH, 0.5);
        d.client(() -> mc.options.keyJump.setDown(true));
        d.until(() -> {
            if (++n[0] > 40) throw new IllegalStateException("the wings don't open: " + mc.player.getItemBySlot(EquipmentSlot.CHEST));
            return mc.player.isFallFlying();
        });
        d.client(() -> mc.options.keyJump.setDown(false));
        rest();
    }

    private void glider(final double size) {
        final int[] n = {0};
        hold("hangglider:hang_glider");
        scene.hang(0.5, HIGH, 0.5);
        d.client(() -> KeyMapping.click(mc.options.keyUse.getKey()));
        d.until(() -> {
            if (++n[0] > 40) throw new IllegalStateException("the glider doesn't open");
            return glides();
        });
        rest();
        record("hang glider", size, 100);
        seen("glider", size);
        growsHere("hang glider", size, this::glides);
        home(size);
        hold(Items.AIR, 0);
    }

    private void jetpack(final double size) {
        wears("ACCELERATE");
        scene.hang(0.5, HIGH, 0.5);
        rest();
        d.client(() -> mc.options.keyJump.setDown(true));
        record("jetpack, up", size, 40);
        home(size);
        wears("HOVER");
        scene.hang(0.5, HIGH, 0.5);
        rest();
        d.client(() -> mc.options.keyUp.setDown(true));
        record("jetpack, hovering ahead", size, 60);
        d.client(() -> {
            mc.options.keyUp.setDown(false);
            mc.options.keyJump.setDown(true);
        });
        record("jetpack, hovering up", size, 40);
        growsHere("jetpack", size, () -> mc.player.getAbilities().flying);
        home(size);
        d.command("item replace entity @s armor.chest with minecraft:air");
        d.ticks(10);
    }

    // ---- from the ground --------------------------------------------------------------------------------------------

    /** One jump with the key held, which must stay one, and one with a second press in the air. */
    private void jumps(final double size) {
        scene.place(0.5, STAGE, -3.5, 0, 0, false);
        d.client(() -> mc.options.keyJump.setDown(true));
        height("a jump", size, 12);
        scene.place(0.5, STAGE, -3.5, 0, 0, false);
        d.client(() -> mc.options.keyJump.setDown(true));
        d.ticks(1);
        d.client(() -> mc.options.keyJump.setDown(false));
        // before a tiny one is on the ground again: their jump lasts eight ticks
        d.client(() -> mc.options.keyJump.setDown(true));
        height("two jumps", size, 16);
        d.client(() -> mc.options.keyJump.setDown(false));
        d.ticks(20);
    }

    /** How high above the stage they get in the next ticks. */
    private void height(final String what, final double size, final int ticks) {
        final int[] n = {0};
        final double[] top = {0};
        d.until(() -> {
            top[0] = Math.max(top[0], mc.player.getY() - STAGE);
            return ++n[0] > ticks;
        });
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.addProperty("top", top[0]);
            Driver.say(o);
        });
    }

    /** With the back to a smooth wall: jumps, clings, holds on for half a second and leaps away from it. */
    private void wallJump(final double size) {
        final KeyMapping clings = of("com.jahirtrap.walljump.WallJumpClient", "KEY_WALL_JUMP");
        final int[] n = {0};
        final boolean[] clung = {false};
        scene.place(SMOOTH + 0.5, STAGE, 4 - 0.3 * size - GAP, 180, 0, false);
        d.client(() -> mc.options.keyJump.setDown(true));
        d.until(() -> {
            clung[0] = Moves.<Integer>of("com.jahirtrap.walljump.logic.WallJumpLogic", "ticksWallClinged") > 0;
            // the wall jump's key is also the one that sneaks
            if (!clung[0]) shift(clings, n[0] % 6 > 3);
            return clung[0] || ++n[0] > 80;
        });
        d.client(() -> {
            mc.options.keyJump.setDown(false);
            final JsonObject o = part("clings to a wall", size);
            o.addProperty("done", clung[0]);
            Driver.say(o);
        });
        d.ticks(3);
        record("on the wall", size, 10);
        d.client(() -> mc.options.keyUp.setDown(true));
        d.ticks(2);
        d.client(() -> shift(clings, false));
        record("wall jump", size, 14);
        d.client(() -> mc.options.keyUp.setDown(false));
        d.ticks(20);
    }

    private void shift(final KeyMapping clings, final boolean down) {
        clings.setDown(down);
        mc.options.keyShift.setDown(down);
    }

    private void climbs(final double size) {
        climb("ladder", LADDER, 3 + 13 / 16.0, size, 30, true);
        climb("cobblestone", COBBLE, 4, size, 30, true);
        climb("bark", BARK, 4, size, 30, false);
        climb("banner", BANNER, 3 + 14 / 16.0, size, 12, false);
        climb("stripped log", STRIPPED, 4, size, 30, false);
    }

    /** Walks into it; then sneaks without another key, and then lets go of all. */
    private void climb(final String what, final int x, final double front, final double size, final int ticks, final boolean lets) {
        final KeyMapping clings = of("com.jahirtrap.walljump.WallJumpClient", "KEY_WALL_JUMP");
        scene.place(x + 0.5, STAGE, front - 0.3 * size - GAP, 0, 0, false);
        d.client(() -> mc.options.keyUp.setDown(true));
        d.ticks(5);
        record("up a " + what, size, ticks);
        if (lets) {
            d.client(() -> shift(clings, true));
            d.ticks(2);
            d.client(() -> mc.options.keyUp.setDown(false));
            d.ticks(3);
            record("sneaking on a " + what, size, 10);
            d.client(() -> shift(clings, false));
            d.ticks(4);
            record("letting go of a " + what, size, 8);
        }
        d.client(() -> mc.options.keyUp.setDown(false));
        d.ticks(10);
    }

    // ---- what they meet first ---------------------------------------------------------------------------------------

    /** A fence and a closed gate in the way, their own footsteps, and a web between its threads and in them. */
    private void meets(final double size) {
        ahead("under a fence", FENCE + 0.15, ROW - 0.5, 0, size, 60);
        ahead("under a gate", GATE + 0.25, ROW - 0.5, 0, size, 60);
        ahead("between the threads of a web", WEB + 0.3, ROW - 1.9, -90, size, 12);
        ahead("in the threads of a web", WEB + 0.2, ROW - 1.8, -45, size, 12);
        steps(size);
    }

    /** Walks for so long. The server's place is written too: it puts back whoever goes where it sees a wall. */
    private void ahead(final String what, final double x, final double z, final int yaw, final double size, final int ticks) {
        final double[] there = {0};
        scene.place(x, STAGE, z, yaw, 0, false);
        keys(() -> mc.options.keyUp.setDown(true));
        d.ticks(ticks);
        d.client(() -> mc.options.keyUp.setDown(false));
        d.ticks(5);
        d.server(() -> there[0] = Math.hypot(Driver.player().getX() - x, Driver.player().getZ() - z));
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.addProperty("way", Driver.round(Math.hypot(mc.player.getX() - x, mc.player.getZ() - z)));
            o.addProperty("there", Driver.round(there[0]));
            Driver.say(o);
        });
    }

    /** How often their own feet are heard on a straight walk, how loud and how high. */
    private void steps(final double size) {
        final double[] heard = new double[3];
        final Consumer<PlayLevelSoundEvent.AtEntity> ear = e -> {
            if (e.getEntity() != mc.player || e.getSource() != SoundSource.PLAYERS || e.getSound() == null || !e.getSound().value().getLocation().getPath().endsWith(".step")) return;
            heard[0]++;
            heard[1] = e.getNewVolume();
            heard[2] = e.getNewPitch();
        };
        scene.place(0.5, STAGE, -7.5, 0, 0, false);
        d.client(() -> NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtEntity.class, ear));
        keys(() -> mc.options.keyUp.setDown(true));
        d.ticks(45);
        d.client(() -> {
            NeoForge.EVENT_BUS.unregister(ear);
            mc.options.keyUp.setDown(false);
            final JsonObject o = part("footsteps", size);
            o.addProperty("legs", mc.player.walkAnimation.speed());
            o.addProperty("count", heard[0]);
            o.addProperty("loud", heard[1]);
            o.addProperty("pitch", heard[2]);
            Driver.say(o);
        });
        d.ticks(5);
    }

    // ---- dust -------------------------------------------------------------------------------------------------------

    /** What a sprint and a landing kick up, and what falls from an apple they eat. */
    private void dust(final double size) {
        scene.place(0.5, STAGE, -7.5, 0, 0, false);
        keys(() -> {
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        });
        specks("dust of a sprint", "TerrainParticle", size, 30);
        scene.hang(0.5, STAGE + 7, -3.5);
        d.client(() -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        specks("dust of a landing", "TerrainParticle", size, 60);
        d.client(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        home(size);
        hold(Items.GOLDEN_APPLE, 2);
        keys(() -> {
            KeyMapping.click(mc.options.keyUse.getKey());
            mc.options.keyUse.setDown(true);
        });
        specks("crumbs", "BreakingItemParticle", size, 30);
        home(size);
        hold(Items.AIR, 0);
    }

    /** The widest of the new ones, how high above the stage any of them flies, and how far from the eyes the farthest is first seen. */
    private void specks(final String what, final String kind, final double size, final int ticks) {
        final Set<Particle> old = Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Particle> all = Collections.newSetFromMap(new IdentityHashMap<>());
        final double[] of = new double[3];
        final int[] n = {0};
        d.until(() -> {
            for (final Particle p : specks(kind)) {
                if (n[0] == 0) old.add(p);
                if (old.contains(p)) continue;
                final Vec3 at = p.getBoundingBox().getCenter();
                if (all.add(p)) of[2] = Math.max(of[2], at.distanceTo(mc.player.getEyePosition()));
                of[0] = Math.max(of[0], 2 * ((SingleQuadParticle) p).getQuadSize(0));
                of[1] = Math.max(of[1], p.getBoundingBox().minY - STAGE);
            }
            if (all.size() >= 10 && n[0] < 1000 && what.endsWith("landing")) {
                Driver.shot((size == 1 ? "big-" : "") + "landing-behind");
                n[0] += 1000;
            }
            return ++n[0] % 1000 > ticks;
        });
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.addProperty("count", all.size());
            o.addProperty("wide", of[0]);
            o.addProperty("high", of[1]);
            o.addProperty("far", of[2]);
            Driver.say(o);
        });
    }

    static List<Particle> specks(final String kind) {
        final List<Particle> out = new ArrayList<>();
        try {
            final var f = ParticleEngine.class.getDeclaredField("particles");
            f.setAccessible(true);
            for (final Object queue : ((Map<?, ?>) f.get(Minecraft.getInstance().particleEngine)).values()) {
                for (final Object p : (Queue<?>) queue) if (kind == null || p.getClass().getSimpleName().equals(kind)) out.add((Particle) p);
            }
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    // ---- what is written --------------------------------------------------------------------------------------------

    /** Where they are in each of the next ticks, seen from the first of them. */
    private void record(final String what, final double size, final int ticks) {
        final JsonArray rows = new JsonArray();
        final Vec3[] from = {null};
        d.until(() -> {
            final Vec3 at = mc.player.position();
            if (from[0] == null) from[0] = at;
            final JsonArray row = new JsonArray();
            for (final double v : new double[] {at.x - from[0].x, at.y - from[0].y, at.z - from[0].z}) row.add(Math.round(v * 1e6) / 1e6);
            rows.add(row);
            return rows.size() > ticks;
        });
        d.client(() -> {
            final JsonObject o = part(what, size);
            o.add("rows", rows);
            Driver.say(o);
        });
    }

    /** A tiny one grows in the middle of it. Big, the same thing goes on, where they were. */
    private void growsHere(final String what, final double size, final BooleanSupplier goesOn) {
        if (size == 1) return;
        final Vec3[] was = {null};
        final float[] there = new float[3];
        d.server(() -> {
            was[0] = Driver.player().position();
            there[0] = Driver.player().getHealth();
        });
        d.command("dwindle grow");
        d.ticks(4);
        d.server(() -> {
            there[1] = Driver.player().getHealth();
            there[2] = Driver.player().getScale();
        });
        d.client(() -> {
            final JsonObject o = part("grows: " + what, 1);
            o.addProperty("scale", mc.player.getScale());
            o.addProperty("there", there[2]);
            o.addProperty("goesOn", goesOn.getAsBoolean());
            o.addProperty("moved", Driver.round(mc.player.position().distanceTo(was[0])));
            o.addProperty("hurt", there[0] - there[1]);
            Driver.say(o);
        });
        d.command("dwindle");
        d.ticks(5);
    }

    /** Two pictures of a tiny flight for the eye, from behind and through one's own eyes. */
    private void seen(final String name, final double size) {
        if (size == 1) return;
        d.client(() -> {
            mc.options.hideGui = false;
            Driver.shot(name + "-eyes");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        d.ticks(4);
        d.client(() -> {
            Driver.shot(name + "-behind");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = true;
        });
        d.ticks(2);
    }

    private static JsonObject part(final String what, final double size) {
        final JsonObject o = Driver.part("move");
        o.addProperty("what", what);
        o.addProperty("size", size);
        return o;
    }

    // ---- helpers ----------------------------------------------------------------------------------------------------

    /** On the stage, where wings fold and gliders close. */
    private void home(final double size) {
        scene.place(0.5, STAGE, -3.5, 0, 0, false);
    }

    private void rest() {
        d.client(() -> mc.player.setDeltaMovement(Vec3.ZERO));
    }

    private void keys(final Runnable down) {
        d.client(() -> {
            mc.player.setDeltaMovement(Vec3.ZERO);
            down.run();
        });
    }

    private void hold(final Item item, final int count) {
        d.server(() -> Driver.player().getInventory().setItem(Driver.player().getInventory().selected, count == 0 ? ItemStack.EMPTY : new ItemStack(item, count)));
        d.ticks(5);
    }

    private void hold(final String item) {
        d.command("item replace entity @s weapon.mainhand with " + item);
        d.ticks(5);
    }

    /** A jetpack full of lava, which its own code doesn't mind. */
    private void wears(final String mode) {
        d.command("item replace entity @s armor.chest with oilcanister:jetpack");
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            final ItemStack pack = p.getItemBySlot(EquipmentSlot.CHEST).copy();
            try {
                final Object full = Class.forName("com.cdgcanisters.item.StoredFluidComponent").getConstructor(FluidStack.class).newInstance(new FluidStack(Fluids.LAVA, 8000));
                set(pack, "STORED_FLUID", full);
                set(pack, "JETPACK_MODE", of("com.cdgcanisters.jetpack.JetpackMode", mode));
            } catch (final ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            p.setItemSlot(EquipmentSlot.CHEST, pack);
        });
        d.ticks(10);
    }

    private static <T> void set(final ItemStack on, final String part, final T value) {
        final java.util.function.Supplier<DataComponentType<T>> type = of("com.cdgcanisters.init.ModDataComponents", part);
        on.set(type.get(), value);
    }

    private boolean glides() {
        try {
            final Class<?> helper = Class.forName("fuzs.hangglider.helper.PlayerGlidingHelper");
            return !((ItemStack) helper.getMethod("getGliderInHand", Player.class).invoke(null, mc.player)).isEmpty()
                    && (boolean) helper.getMethod("isAllowedToGlide", Player.class).invoke(null, mc.player);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The hidden window never has the mouse, and without it the game uses nothing. */
    private static void grabbed() {
        try {
            final var f = net.minecraft.client.MouseHandler.class.getDeclaredField("mouseGrabbed");
            f.setAccessible(true);
            f.setBoolean(Minecraft.getInstance().mouseHandler, true);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A static field by name: the mods aren't on the compiler's path. */
    @SuppressWarnings("unchecked")
    private static <T> T of(final String type, final String field) {
        try {
            final var f = Class.forName(type).getDeclaredField(field);
            f.setAccessible(true);
            return (T) f.get(null);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
