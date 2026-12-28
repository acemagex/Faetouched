package portalcross;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.PortalManipulation;

/**
 * Plays a fixed scene in a hidden client and writes one line "PORTALCROSS {json}" for each part of it: the dimension
 * events that were posted, and where the player ended up on the server and on the client. check.js judges the lines.
 * For a test copy of the game only. -Dportalcross.scenes=events,stint chooses the scenes (default: these two; photon needs its mod).
 */
@Mod(value = "portalcross", dist = Dist.CLIENT)
public final class PortalCross {

    static final Logger LOG = LoggerFactory.getLogger("PORTALCROSS");
    private static final List<String> BEFORE = Collections.synchronizedList(new ArrayList<>());
    private static final List<String> AFTER = Collections.synchronizedList(new ArrayList<>());
    private static final int STEP_LIMIT = 20 * 180;

    /** What a listener of ours refuses: nothing, everything, or only players. */
    private enum Refuse { NOTHING, ALL, PLAYERS }

    private static volatile Refuse refuse = Refuse.NOTHING;
    private static volatile boolean postTwice;
    private static boolean planting;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private int waited;
    private boolean hidden;
    private UUID watched;

    public PortalCross() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, EntityTravelToDimensionEvent.class, e -> {
            final Entity entity = e.getEntity();
            if (refuse == Refuse.ALL || refuse == Refuse.PLAYERS && entity instanceof ServerPlayer) e.setCanceled(true);
            BEFORE.add(EntityType.getKey(entity.getType()).getPath() + ">" + e.getDimension().location().getPath() + (e.isCanceled() ? ":refused" : ""));
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            // after the @: the level the player is in when mods are told
            AFTER.add(e.getFrom().location().getPath() + ">" + e.getTo().location().getPath() + "@" + e.getEntity().level().dimension().location().getPath()
                    + (e.getEntity().isRemoved() ? ":removed" : ""));
            if (postTwice && !planting) {
                planting = true;
                try {
                    EventHooks.firePlayerChangedDimensionEvent(e.getEntity(), e.getFrom(), e.getTo());
                } finally {
                    planting = false;
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(this::tick);
        script();
    }

    // ---- the scene's steps, one after another from the client's tick -----------------------------------------------

    private void tick(final ClientTickEvent.Post e) {
        final Minecraft mc = Minecraft.getInstance();
        if (!hidden) {
            hidden = true;
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
        }
        if (mc.getOverlay() != null || steps.isEmpty()) return;
        boolean done;
        try {
            done = steps.peek().getAsBoolean();
        } catch (final Throwable t) {
            LOG.error("STEP FAILED", t);
            mc.stop();
            steps.clear();
            return;
        }
        if (!done && ++waited > STEP_LIMIT) {
            LOG.error("STEP FAILED: not done after {} ticks, screen {}", STEP_LIMIT, mc.screen);
            mc.stop();
            steps.clear();
            return;
        }
        if (done) {
            steps.poll();
            waited = 0;
        }
    }

    void client(final Runnable r) {
        steps.add(() -> {
            r.run();
            return true;
        });
    }

    void ticks(final int n) {
        final int[] left = {n};
        steps.add(() -> left[0]-- <= 0);
    }

    /** On the server's thread; the next step begins when it is done. */
    void server(final Runnable r) {
        final CompletableFuture<?>[] f = new CompletableFuture<?>[1];
        steps.add(() -> {
            if (f[0] == null) f[0] = server().submit(r);
            if (!f[0].isDone()) return false;
            f[0].join();
            return true;
        });
    }

    void command(final String text) {
        server(() -> server().getCommands().performPrefixedCommand(player().createCommandSourceStack().withPermission(4), text));
    }

    static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    static ServerPlayer player() {
        return server().getPlayerList().getPlayers().getFirst();
    }

    static ServerLevel nether() {
        return server().getLevel(Level.NETHER);
    }

    static String name(final Level level) {
        return level.dimension().location().getPath();
    }

    /** Holds the forward key for {@code n} ticks, facing {@code yaw}, then lets everything settle. */
    void walk(final float yaw, final int n) {
        client(() -> {
            final var p = Minecraft.getInstance().player;
            p.setYRot(yaw);
            p.setXRot(0);
            p.yRotO = yaw;
            p.xRotO = 0;
            p.setYHeadRot(yaw);
        });
        ticks(5);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(true));
        ticks(n);
        client(() -> Minecraft.getInstance().options.keyUp.setDown(false));
        ticks(40);
    }

    void home() {
        command("execute in minecraft:overworld run tp @s 0.5 100 0.5 0 0");
        ticks(60);
    }

    /** One part of the scene: clears the counts, plays, and writes what was counted and where everyone is. */
    private void part(final String name, final Runnable play) {
        client(() -> {
            BEFORE.clear();
            AFTER.clear();
            watched = null;
        });
        ticks(3);
        play.run();
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            final JsonObject o = new JsonObject();
            o.addProperty("part", name);
            o.addProperty("client", name(mc.level));
            o.addProperty("clientRides", mc.player.getVehicle() != null);
            final Vec3 at = mc.player.position();
            server().execute(() -> {
                final ServerPlayer p = player();
                o.add("before", strings(BEFORE));
                o.add("after", strings(AFTER));
                o.addProperty("server", name(p.level()));
                o.addProperty("serverRides", p.getVehicle() != null);
                o.addProperty("apart", Math.round(p.position().distanceTo(at) * 100) / 100.0);
                o.addProperty("z", Math.round(p.getZ() * 10) / 10.0);
                if (watched != null) {
                    String where = "gone";
                    for (final ServerLevel l : server().getAllLevels()) if (l.getEntity(watched) != null) where = name(l);
                    o.addProperty("entity", where);
                }
                line(o);
            });
        });
        ticks(10);
    }

    private static JsonArray strings(final List<String> l) {
        final JsonArray a = new JsonArray();
        synchronized (l) {
            l.forEach(a::add);
        }
        return a;
    }

    static void line(final JsonObject o) {
        LOG.info("PORTALCROSS {}", o);
    }

    // ---- the scene --------------------------------------------------------------------------------------------------

    private void script() {
        final List<String> scenes = List.of(System.getProperty("portalcross.scenes", "events,stint").split(","));
        ticks(40);
        world();
        if (scenes.contains("events")) events();
        if (scenes.contains("stint")) StintScene.add(this);
        if (scenes.contains("photon")) PhotonScene.add(this);
        client(() -> {
            Minecraft.getInstance().level.disconnect();
            Minecraft.getInstance().disconnect();
        });
        ticks(40);
        client(() -> {
            LOG.info("scene over");
            Minecraft.getInstance().stop();
        });
    }

    /** A flat world, a closed stone hall at the same place in the overworld and the nether, a portal between them. */
    private void world() {
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            final LevelSettings s = new LevelSettings("portal_crossing", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("portal_crossing", s, new WorldOptions(4242, false, false),
                    ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        steps.add(() -> {
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null && server() != null && !server().getPlayerList().getPlayers().isEmpty();
        });
        ticks(60);
        for (final String d : List.of("overworld", "the_nether")) {
            command("execute in minecraft:" + d + " run forceload add -8 -8 16 16");
            ticks(100);
            command("execute in minecraft:" + d + " run fill -6 99 -6 6 107 16 minecraft:stone hollow");
            ticks(10);
        }
        home();
    }

    private void portal() {
        server(() -> {
            final ServerLevel from = server().overworld();
            final Portal p = Portal.ENTITY_TYPE.create(from);
            p.setOriginPos(new Vec3(0.5, 101.5, 4.5));
            p.setDestinationDimension(Level.NETHER);
            p.setDestination(new Vec3(0.5, 101.5, 4.5));
            p.setOrientationAndSize(new Vec3(-1, 0, 0), new Vec3(0, 1, 0), 3, 3);
            from.addFreshEntity(p);
            PortalManipulation.completeBiWayPortal(p, Portal.ENTITY_TYPE);
        });
        ticks(60);
    }

    private boolean portalStands;

    void needPortal() {
        if (portalStands) return;
        portalStands = true;
        portal();
    }

    private void refusing(final Refuse what) {
        client(() -> refuse = what);
    }

    private void events() {
        part("command-there", () -> {
            command("execute in minecraft:the_nether run tp @s 0.5 100 8.5 180 0");
            ticks(100);
        });
        part("command-back", () -> {
            command("execute in minecraft:overworld run tp @s 0.5 100 0.5 0 0");
            ticks(100);
        });
        needPortal();
        part("walk-there", () -> walk(0, 60));
        part("walk-back", () -> walk(180, 60));
        home();
        part("api-there", () -> { // another mod's call into the portal mod's own teleport
            server(() -> PortalAPI.teleportEntity(player(), nether(), new Vec3(0.5, 100, 8.5)));
            ticks(100);
        });
        part("api-back", () -> {
            server(() -> PortalAPI.teleportEntity(player(), server().overworld(), new Vec3(0.5, 100, 0.5)));
            ticks(100);
        });
        part("item", this::throwItem);
        part("pearl", this::throwPearl);
        home();
        part("ride", () -> ride(60));
        dismount();

        refusing(Refuse.ALL);
        part("refused-item", this::throwItem);
        part("refused-walk", () -> walk(0, 30));
        refusing(Refuse.PLAYERS);
        part("refused-pearl", this::throwPearl);
        refusing(Refuse.NOTHING);
        home();
        refusing(Refuse.ALL);
        part("refused-ride", () -> ride(60));
        refusing(Refuse.NOTHING);
        // the player still rides and can still steer: nothing is left half done
        part("ride-after-refusal", () -> walk(180, 30));
        dismount();

        client(() -> postTwice = true);
        part("planted-twice", () -> walk(0, 60));
        client(() -> postTwice = false);
        part("last-back", () -> walk(180, 60));
    }

    private void throwItem() {
        server(() -> {
            final ServerLevel l = server().overworld();
            final ItemEntity item = new ItemEntity(l, 0.5, 101, 2.5, new ItemStack(Items.STICK), 0, 0.1, 0.35);
            item.setPickUpDelay(32767);
            l.addFreshEntity(item);
            watched = item.getUUID();
        });
        ticks(60);
    }

    /** The player's own pearl flies through the portal and lands on the far side. */
    private void throwPearl() {
        server(() -> {
            final ThrownEnderpearl pearl = new ThrownEnderpearl(server().overworld(), player());
            pearl.setItem(new ItemStack(Items.ENDER_PEARL));
            pearl.setPos(0.5, 101.8, 2.5);
            pearl.setDeltaMovement(0, 0.1, 0.7);
            server().overworld().addFreshEntity(pearl);
        });
        ticks(100);
    }

    private void ride(final int n) {
        server(() -> {
            final ServerLevel l = server().overworld();
            final Horse horse = EntityType.HORSE.spawn(l, net.minecraft.core.BlockPos.containing(0.5, 100, 0.5), MobSpawnType.COMMAND);
            horse.setAge(0);
            horse.setTamed(true);
            horse.equipSaddle(new ItemStack(Items.SADDLE), null);
            if (!player().startRiding(horse, true)) throw new IllegalStateException("the horse was not mounted");
        });
        ticks(20);
        walk(0, n);
    }

    private void dismount() {
        server(() -> {
            final Entity v = player().getVehicle();
            player().stopRiding();
            if (v != null) v.discard();
            for (final ServerLevel l : server().getAllLevels()) for (final Horse h : l.getEntitiesOfClass(Horse.class, player().getBoundingBox().inflate(64))) h.discard();
        });
        ticks(20);
        home();
    }
}
