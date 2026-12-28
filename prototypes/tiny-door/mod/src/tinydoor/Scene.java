package tinydoor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.ScaleUtils;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.chunk_loading.ChunkLoader;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.PortalManipulation;

/**
 * A hole of 4 x 5 sixteenths in a wall of the overworld, and behind it a full-size room in the End. The hole's foot is at
 * 0.5, 100, 4, and the room's opening at 2040, 101, 2001; both look along +z. "Height" is always above the floor there.
 */
final class Scene {

    private static final double HOLE_X = 0.5, WALL_Z = 4, OPEN_X = 2040, OPEN_Z = 2001;
    private static final int FLOOR_OUT = 100, FLOOR_IN = 101, SIDE = 80, HIGH = 64, CHUNK = 125, CHUNKS = 5, RUNS = 5;
    private static final double TOUCHING = WALL_Z - 0.019;

    private final Driver d;
    private final Minecraft mc = Minecraft.getInstance();

    /** The rows of the crossing under way; null when none is written. */
    private volatile JsonArray clientRows, serverRows, thingRows;
    private volatile UUID thing;
    /** Pushes the thing each tick, or null. */
    private volatile Consumer<Entity> push;
    private RemotePlayer standIn;
    private Entity stand;
    /** A name while the frames around a crossing are photographed. */
    private String film;
    private int filmed, filmedInside, tick, filmedTick;
    private JsonArray filmThrough;
    private long[] frames;
    private int frameCount;
    private long lastFrame;

    Scene(final Driver d) {
        this.d = d;
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, e -> Tiny.follow(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> clientTick());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> serverTick());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> frame());
    }

    void script() {
        build();
        door(HOLE_X, OPEN_X);
        d.ticks(40);
        views("ip");
        d.server(() -> PortalAPI.addChunkLoaderForPlayer(Driver.player(), new ChunkLoader(Level.END, CHUNK + CHUNKS / 2, CHUNK + CHUNKS / 2, CHUNKS / 2 + 1)));
        d.ticks(100);
        views("ours");
        for (int i = 0; i < RUNS; i++) thereAndBack("fit-" + i, true, (i - 2) * 0.035);
        for (int i = 0; i < RUNS; i++) thereAndBack("full-" + i, false, (i - 2) * 0.035);
        lookOut();
        filmed("film-plain", false);
        filmed("film-mend", true);
        trap();
        things();
        atTheWall(false);
        cost(false);
        d.client(() -> Driver.shaders(true));
        d.ticks(120);
        atTheWall(true);
        cost(true);
    }

    // ---- the two places ----------------------------------------------------------------------------------------------

    private static ServerLevel level(final boolean inside) {
        return Driver.server().getLevel(inside ? Level.END : Level.OVERWORLD);
    }

    private static boolean inside(final Level l) {
        return l.dimension() == Level.END;
    }

    private static int floor(final Level l) {
        return inside(l) ? FLOOR_IN : FLOOR_OUT;
    }

    private static void fill(final ServerLevel l, final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final Block b) {
        for (final BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) l.setBlock(p, b.defaultBlockState(), 2 | 16);
    }

    private void build() {
        d.server(() -> {
            final ServerLevel l = level(false);
            for (int x = -2; x <= 1; x++) for (int z = -2; z <= 1; z++) l.setChunkForced(x, z, true);
            fill(l, -14, 97, -15, 14, 97, 8, Blocks.MAGENTA_CONCRETE); // under the floor and behind the wall, to be seen only through them
            fill(l, -14, 99, -15, 14, 99, 4, Blocks.LIGHT_GRAY_CONCRETE);
            fill(l, -14, 100, 4, 14, 106, 4, Blocks.WHITE_CONCRETE);
            fill(l, -14, 98, 8, 14, 106, 8, Blocks.MAGENTA_CONCRETE);
            fill(l, -14, 106, 5, 14, 106, 7, Blocks.MAGENTA_CONCRETE);
            fill(l, -15, 98, 5, -15, 106, 8, Blocks.MAGENTA_CONCRETE);
            fill(l, 15, 98, 5, 15, 106, 8, Blocks.MAGENTA_CONCRETE);
            // light in both gaps, or the magenta would be black
            for (int x = -12; x <= 12; x += 6) {
                l.setBlock(new BlockPos(x, 102, 6), Blocks.LIGHT.defaultBlockState(), 2);
                for (int z = -13; z <= 7; z += 4) l.setBlock(new BlockPos(x, 98, z), Blocks.LIGHT.defaultBlockState(), 2);
            }
            fill(l, -1, 98, -7, 2, 98, -4, Blocks.STONE); // a pool, for the look of water
            fill(l, -1, 99, -7, 2, 99, -4, Blocks.WATER);
        });
        d.server(this::room);
        d.client(() -> mc.player.getAbilities().flying = false);
        place(false, HOLE_X, 0, 0, 0, 0);
        d.ticks(60);
    }

    /** 5 x 5 chunks and 64 high. Each row of chunks has a colour of its own, so that a missing one can be named. */
    private void room() {
        final ServerLevel l = level(true);
        final Block[] rows = {Blocks.WHITE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.ORANGE_CONCRETE};
        final int x0 = CHUNK * 16, z0 = CHUNK * 16, x1 = x0 + SIDE - 1, z1 = z0 + SIDE - 1, y0 = FLOOR_IN - 1, y1 = y0 + HIGH - 1;
        for (int x = CHUNK - 1; x <= CHUNK + CHUNKS; x++) for (int z = CHUNK - 1; z <= CHUNK + CHUNKS; z++) l.setChunkForced(x, z, true);
        for (int i = 0; i < CHUNKS; i++) {
            final int z = z0 + 16 * i;
            fill(l, x0, y0, z, x1, y0, z + 15, rows[i]);
            fill(l, x0, y1, z, x1, y1, z + 15, Blocks.LIGHT_GRAY_CONCRETE);
            fill(l, x0, y0, z, x0, y1, z + 15, rows[i]);
            fill(l, x1, y0, z, x1, y1, z + 15, rows[i]);
        }
        fill(l, x0, y0, z0, x1, y1, z0, Blocks.GRAY_CONCRETE);
        fill(l, x0, y0, z1, x1, y1, z1, Blocks.RED_CONCRETE);
        for (int x = x0 + 8; x < x1; x += 16) for (int z = z0 + 8; z < z1; z += 16) for (int y = y0 + 8; y < y1; y += 14) l.setBlock(new BlockPos(x, y, z), Blocks.LIGHT.defaultBlockState(), 2);
        // a mob and a chest on each side of the way in, ever farther: which are seen from where?
        for (final int z : new int[] {2009, 2017, 2025, 2033, 2049, 2065}) {
            final Pig pig = EntityType.PIG.create(l);
            pig.moveTo(OPEN_X - 3, FLOOR_IN, z + 0.5, 180, 0);
            pig.setNoAi(true);
            pig.setPersistenceRequired();
            l.addFreshEntity(pig);
            l.setBlock(BlockPos.containing(OPEN_X + 3, FLOOR_IN, z), Blocks.CHEST.defaultBlockState(), 2);
        }
    }

    /** A pair of portals: small on the wall, 16 times as large in the room. Whoever goes through changes size with it. */
    private void door(final double x, final double openX) {
        d.server(() -> {
            final ServerLevel l = level(false);
            final Portal p = Portal.ENTITY_TYPE.create(l);
            // just before the wall, so that all of the wall lies behind it and lets a body through
            p.setOriginPos(new Vec3(x, FLOOR_OUT + 2.5 / 16, WALL_Z - 0.002));
            p.setDestinationDimension(Level.END);
            p.setDestination(new Vec3(openX, FLOOR_IN + 2.5, OPEN_Z + 0.032));
            p.setOrientationAndSize(new Vec3(-1, 0, 0), new Vec3(0, 1, 0), 4 / 16.0, 5 / 16.0);
            p.setScaleTransformation(16);
            p.setTeleportChangesScale(true);
            p.setInteractable(false);
            l.addFreshEntity(p);
            final Portal back = PortalManipulation.completeBiWayPortal(p, Portal.ENTITY_TYPE);
            back.setInteractable(false);
            back.reloadAndSyncToClient();
        });
    }

    private void noDoors() {
        d.server(() -> {
            for (final ServerLevel l : Driver.server().getAllLevels()) {
                final List<Entity> doors = new ArrayList<>();
                for (final Entity e : l.getAllEntities()) if (e instanceof Portal) doors.add(e);
                doors.forEach(Entity::discard);
            }
        });
        d.ticks(20);
    }

    // ---- the player ---------------------------------------------------------------------------------------------------

    /** Stands the player there, on both sides, without a loading screen. */
    private void place(final boolean inside, final double x, final double height, final double z, final float yaw, final float pitch) {
        final int[] waited = {0};
        d.client(() -> mc.options.keyUp.setDown(false));
        d.server(() -> {
            final ServerLevel l = level(inside);
            Driver.player().setDeltaMovement(Vec3.ZERO);
            Driver.player().setYRot(yaw); // the game sends these along
            Driver.player().setXRot(pitch);
            PortalAPI.teleportEntity(Driver.player(), l, new Vec3(x, floor(l) + height, z));
        });
        d.ticks(3);
        d.until(() -> inside(mc.level) == inside && Math.abs(mc.player.getX() - x) < 0.5 && Math.abs(mc.player.getZ() - z) < 0.5 || ++waited[0] > 200);
        d.client(() -> {
            if (waited[0] > 200) throw new IllegalStateException("the player did not arrive: " + mc.level.dimension().location() + " " + mc.player.position());
            mc.player.setDeltaMovement(Vec3.ZERO);
        });
        look(yaw, pitch);
        d.ticks(12);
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

    /** Full-size or tiny, and nothing left over from an earlier crossing. */
    private void size(final boolean tiny) {
        d.server(() -> {
            ScaleUtils.setIPortalScaling(Driver.player(), 1);
            Tiny.drink(Driver.player(), tiny);
        });
        d.ticks(8);
    }

    /** Holds the forward key until the player is on the other side, and for {@code more} ticks after. */
    private void walkThrough(final boolean toInside, final int more) {
        final int[] n = {0, 0};
        d.client(() -> mc.options.keyUp.setDown(true));
        d.until(() -> inside(mc.level) == toInside ? n[1]++ >= more : ++n[0] > 100);
        d.client(() -> mc.options.keyUp.setDown(false));
    }

    // ---- 1. the view --------------------------------------------------------------------------------------------------

    private void views(final String loading) {
        size(false);
        for (final int far : new int[] {12, 6, 3, 1}) {
            final float down = (float) Math.toDegrees(Math.atan2(1.62 - 2.5 / 16, far));
            place(false, HOLE_X, 0, WALL_Z - far, 0, down);
            d.ticks(60);
            view(loading, "full-size", far);
        }
        size(true);
        for (final double far : new double[] {2, 0.5, 0.15}) {
            place(false, HOLE_X, 0, WALL_Z - far, 0, 0);
            d.ticks(40);
            view(loading, "tiny", far);
        }
        size(false);
    }

    private void view(final String loading, final String who, final double far) {
        final String name = "view-" + loading + "-" + who + "-" + far;
        d.client(() -> {
            Driver.shot(name);
            mc.options.fov().set(30);
        });
        d.ticks(8);
        d.client(() -> {
            Driver.shot(name + "-zoom");
            mc.options.fov().set(70);
            final ClientLevel room = ClientWorldLoader.getOptionalWorld(Level.END);
            int chunks = 0, mobs = 0;
            for (int x = CHUNK; x < CHUNK + CHUNKS; x++) for (int z = CHUNK; z < CHUNK + CHUNKS; z++) if (room != null && room.getChunkSource().hasChunk(x, z)) chunks++;
            if (room != null) for (final Entity e : room.entitiesForRendering()) if (e instanceof Pig) mobs++;
            final JsonObject o = part("view");
            o.addProperty("loading", loading);
            o.addProperty("who", who);
            o.addProperty("far", far);
            o.addProperty("chunks", chunks);
            o.addProperty("of", CHUNKS * CHUNKS);
            o.addProperty("mobsKnown", mobs);
            Driver.say(o);
        });
    }

    /** Out of the room: a giant at the hole. One is a player that only this client knows, one an armour stand of the server. */
    private void lookOut() {
        size(false);
        d.server(() -> {
            final ServerLevel l = level(false);
            stand = EntityType.ARMOR_STAND.create(l);
            stand.moveTo(HOLE_X + 1, FLOOR_OUT, WALL_Z - 2, 0, 0);
            l.addFreshEntity(stand);
        });
        place(true, OPEN_X, 0, OPEN_Z + 4, 180, -15);
        d.client(() -> {
            final ClientLevel l = ClientWorldLoader.getWorld(Level.OVERWORLD);
            standIn = new RemotePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(new byte[] {1}), "Giant"));
            standIn.setId(1_000_000_007);
            standIn.moveTo(HOLE_X, FLOOR_OUT, WALL_Z - 2, 0, 0);
            standIn.setOldPosAndRot();
            l.addEntity(standIn);
        });
        d.ticks(60);
        d.client(() -> {
            Driver.shot("out-of-the-room");
            final JsonObject o = part("out");
            o.addProperty("playerThere", standIn.level() == ClientWorldLoader.getWorld(Level.OVERWORLD) && !standIn.isRemoved());
            Driver.say(o);
        });
        place(true, OPEN_X, 0, OPEN_Z + 1.5, 180, -40);
        d.ticks(20);
        d.client(() -> {
            Driver.shot("out-of-the-room-close");
            standIn.discard();
        });
        d.server(() -> stand.discard());
        place(false, HOLE_X, 0, 0, 0, 0);
    }

    // ---- 2 and 3. through the hole, tiny ------------------------------------------------------------------------------

    private void thereAndBack(final String name, final boolean inProportion, final double aside) {
        d.client(() -> Tiny.inProportion = inProportion);
        size(true);
        // both begin about a second's walk away or less, each at its own pace
        place(false, HOLE_X + aside, 0, WALL_Z - (inProportion ? 0.3 : 1.2), 0, 0);
        crossing(name, "there", true, inProportion ? 10 : 0);
        place(true, OPEN_X + 16 * aside, 0, OPEN_Z + 3, 180, 0);
        crossing(name, "back", false, inProportion ? 10 : 0);
        place(false, HOLE_X, 0, 0, 0, 0);
        d.client(() -> Tiny.inProportion = true);
    }

    private void crossing(final String name, final String way, final boolean toInside, final int more) {
        rows(true);
        walkThrough(toInside, more);
        d.ticks(40);
        endRows("crossing", o -> {
            o.addProperty("run", name);
            o.addProperty("way", way);
        });
    }

    private void rows(final boolean on) {
        d.client(() -> {
            clientRows = on ? new JsonArray() : null;
            serverRows = on ? new JsonArray() : null;
        });
        d.ticks(2);
    }

    private void endRows(final String part, final Consumer<JsonObject> more) {
        d.client(() -> {
            final JsonObject o = part(part);
            more.accept(o);
            o.add("client", clientRows);
            final JsonArray rows = serverRows;
            clientRows = null;
            serverRows = null;
            Driver.server().execute(() -> { // a row being written now is finished first
                o.add("server", rows);
                Driver.say(o);
            });
        });
        d.ticks(4);
    }

    /** Inside or not, x, height, z, speed, height of the eyes, size; on the client also the camera's height above the feet. */
    private static JsonArray row(final Player p) {
        final JsonArray a = new JsonArray();
        a.add(inside(p.level()) ? 1 : 0);
        final Vec3 v = p.getDeltaMovement();
        for (final double n : new double[] {p.getX(), p.getY() - floor(p.level()), p.getZ(), v.x, v.y, v.z, p.getEyeHeight(), p.getScale()}) a.add(Driver.round(n));
        return a;
    }

    private void clientTick() {
        tick++;
        final JsonArray to = clientRows;
        if (to == null || mc.player == null) return;
        final JsonArray a = row(mc.player);
        a.add(Driver.round(mc.gameRenderer.getMainCamera().getPosition().y - mc.player.getY()));
        to.add(a);
    }

    private void serverTick() {
        final JsonArray to = serverRows;
        if (to != null) to.add(row(Driver.player()));
        final UUID id = thing;
        final JsonArray things = thingRows;
        if (id == null || things == null) return;
        for (final ServerLevel l : Driver.server().getAllLevels()) {
            final Entity e = l.getEntity(id);
            if (e == null) continue;
            final Consumer<Entity> p = push;
            if (p != null) p.accept(e);
            final Vec3 v = e.getDeltaMovement();
            final JsonArray a = new JsonArray();
            a.add(inside(l) ? 1 : 0);
            for (final double n : new double[] {e.getX(), e.getY() - floor(l), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), e instanceof final LivingEntity b ? b.getScale() : 1}) a.add(Driver.round(n));
            a.add(e.isInWall() ? 1 : 0);
            things.add(a);
        }
    }

    // ---- the crossing in pictures: does the hole flicker or show the wall behind it? ----------------------------------

    private void filmed(final String name, final boolean mend) {
        size(true);
        d.client(() -> Tiny.cameraMend = mend);
        place(false, HOLE_X, 0, WALL_Z - 0.3, 0, 0);
        d.client(() -> {
            film = name;
            filmed = 0;
            filmedInside = 0;
            filmThrough = new JsonArray();
        });
        walkThrough(true, 6);
        d.ticks(10);
        d.client(() -> {
            film = null;
            Tiny.cameraMend = false;
            final JsonObject o = part("film");
            o.addProperty("name", name);
            o.addProperty("inside", inside(mc.level));
            o.add("through", filmThrough);
            Driver.say(o);
        });
        size(false);
        place(false, HOLE_X, 0, 0, 0, 0);
    }

    private void frame() {
        final long now = System.nanoTime();
        if (frames != null && lastFrame != 0 && frameCount < frames.length) frames[frameCount++] = now - lastFrame;
        lastFrame = now;
        if (film == null || filmedTick == tick || mc.player == null) return;
        final boolean in = inside(mc.level);
        if (in ? filmedInside >= 5 : mc.player.getZ() < WALL_Z - 0.14) return;
        if (in) filmedInside++;
        filmedTick = tick;
        final JsonArray a = new JsonArray();
        a.add(in ? 1 : 0);
        a.add(Driver.round(mc.gameRenderer.getMainCamera().getPosition().z));
        a.add(Driver.round(Driver.shot(String.format("%s-%02d-%s", film, filmed++, in ? "in" : "out"))));
        filmThrough.add(a);
    }

    // ---- 4. the size ends inside ----------------------------------------------------------------------------------------

    private void trap() {
        size(true);
        place(false, HOLE_X, 0, WALL_Z - 0.3, 0, 0);
        walkThrough(true, 0);
        place(true, OPEN_X, 0, OPEN_Z + 14, 0, 10);
        trapped("inside, still under the potion");
        d.server(() -> Tiny.drink(Driver.player(), false));
        d.ticks(30);
        d.client(() -> Driver.shot("trap-ended-inside"));
        trapped("the potion ends inside");
        d.server(() -> ScaleUtils.setIPortalScaling(Driver.player(), 1));
        d.ticks(20);
        trapped("the portal's own factor taken off");
        place(true, OPEN_X, 0, OPEN_Z + 3, 180, 0);
        walkThrough(false, 0);
        d.ticks(20);
        trapped("then out through the hole, with no potion");
        d.server(() -> ScaleUtils.setIPortalScaling(Driver.player(), 1));
        d.ticks(20);
        trapped("the portal's own factor taken off again");
        size(false);
        place(false, HOLE_X, 0, 0, 0, 0);
    }

    private void trapped(final String when) {
        d.client(() -> {
            final JsonObject o = part("trap");
            o.addProperty("when", when);
            o.addProperty("inside", inside(mc.level));
            o.addProperty("client", Driver.round(mc.player.getScale()));
            o.addProperty("server", Driver.round(Driver.player().getScale()));
            o.addProperty("high", Driver.round(mc.player.getBbHeight()));
            Driver.say(o);
        });
    }

    // ---- 6. an item, an arrow, a pig --------------------------------------------------------------------------------------

    private void things() {
        size(false);
        place(false, HOLE_X + 3, 0, 1, 0, 0);
        thing("item", "there", 40, l -> item(l, new Vec3(HOLE_X, FLOOR_OUT, WALL_Z - 0.5), new Vec3(0, 0, 0.25)), null);
        thing("arrow", "there", 40, l -> arrow(l, new Vec3(HOLE_X, FLOOR_OUT + 0.08, WALL_Z - 1.5), new Vec3(0, 0.02, 0.8)), null);
        thing("pig, full-size", "there", 60, l -> pig(l, WALL_Z - 1.2, 1), e -> e.setDeltaMovement(0, e.getDeltaMovement().y, 0.1));
        thing("pig, tiny", "there", 60, l -> pig(l, WALL_Z - 0.3, Tiny.SIZE), e -> e.setDeltaMovement(0, e.getDeltaMovement().y, inside(e.level()) ? 0 : 0.01));
        place(true, OPEN_X + 6, 0, OPEN_Z + 6, 90, 0);
        thing("item", "back", 40, l -> item(l, new Vec3(OPEN_X, FLOOR_IN, OPEN_Z + 2), new Vec3(0, 0.1, -0.5)), null);
        thing("arrow", "back", 40, l -> arrow(l, new Vec3(OPEN_X, FLOOR_IN + 1.5, OPEN_Z + 8), new Vec3(0, 0.05, -1.5)), null);
        thing("pig, full-size", "back", 60, l -> pig(l, OPEN_Z + 3, 1), e -> e.setDeltaMovement(0, e.getDeltaMovement().y, inside(e.level()) ? -0.15 : 0));
        place(false, HOLE_X, 0, 0, 0, 0);
    }

    private interface Make {
        Entity in(ServerLevel l);
    }

    private void thing(final String what, final String way, final int ticks, final Make make, final Consumer<Entity> pushed) {
        final boolean fromInside = way.equals("back");
        d.server(() -> {
            final ServerLevel l = level(fromInside);
            final Entity e = make.in(l);
            e.setOldPosAndRot(); // Immersive Portals passes over what was never anywhere before
            thingRows = new JsonArray();
            push = pushed;
            thing = e.getUUID();
            l.addFreshEntity(e);
        });
        d.ticks(ticks);
        d.server(() -> {
            final JsonObject o = part("thing");
            o.addProperty("what", what);
            o.addProperty("way", way);
            o.add("server", thingRows);
            Driver.say(o);
            for (final ServerLevel l : Driver.server().getAllLevels()) if (l.getEntity(thing) != null) l.getEntity(thing).discard();
            thing = null;
            thingRows = null;
            push = null;
        });
        d.ticks(5);
    }

    private static Entity item(final ServerLevel l, final Vec3 at, final Vec3 speed) {
        final ItemEntity e = new ItemEntity(l, at.x, at.y, at.z, new ItemStack(Items.STICK), speed.x, speed.y, speed.z);
        e.setPickUpDelay(32767);
        return e;
    }

    private static Entity arrow(final ServerLevel l, final Vec3 at, final Vec3 speed) {
        final Arrow e = new Arrow(l, at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        e.setDeltaMovement(speed);
        return e;
    }

    private static Entity pig(final ServerLevel l, final double z, final double size) {
        final Pig e = EntityType.PIG.create(l);
        ((Mob) e).removeAllGoals(g -> true);
        e.setPersistenceRequired();
        if (size < 1) Tiny.drink(e, true);
        e.refreshDimensions();
        e.moveTo(inside(l) ? OPEN_X : HOLE_X, floor(l), z, inside(l) ? 180 : 0, 0);
        return e;
    }

    // ---- 5. at the wall -------------------------------------------------------------------------------------------------

    private void atTheWall(final boolean shaders) {
        size(true);
        for (final boolean mend : new boolean[] {false, true}) {
            d.client(() -> Tiny.cameraMend = mend);
            place(false, HOLE_X + 0.3, 0, TOUCHING, 0, 0);
            wall("straight", 0, 0, shaders, mend);
            wall("towards the hole", 60, 0, shaders, mend);
            wall("along", -75, 0, shaders, mend);
            wall("foot", 0, 50, shaders, mend);
            wall("away", 180, 5, shaders, mend);
        }
        d.client(() -> Tiny.cameraMend = false);
        size(false);
        place(false, HOLE_X, 0, 0, 0, 0);
    }

    private void wall(final String view, final float yaw, final float pitch, final boolean shaders, final boolean mend) {
        look(yaw, pitch);
        d.ticks(shaders ? 15 : 5); // a shader pack blends several frames
        d.client(() -> {
            final JsonObject o = part("wall");
            o.addProperty("view", view);
            o.addProperty("shaders", shaders);
            o.addProperty("mend", mend);
            o.addProperty("toTheWall", Driver.round(WALL_Z - mc.gameRenderer.getMainCamera().getPosition().z));
            o.addProperty("through", Driver.round(Driver.shot("wall-" + view.replace(' ', '-') + (shaders ? "-shaders" : "") + (mend ? "-mend" : ""))));
            Driver.say(o);
        });
    }

    // ---- frame times ------------------------------------------------------------------------------------------------------

    private void cost(final boolean shaders) {
        final double[][] places = {{HOLE_X, OPEN_X}, {HOLE_X - 1.5, OPEN_X - 10}, {HOLE_X + 1.5, OPEN_X + 10}, {HOLE_X - 3, OPEN_X - 20}, {HOLE_X + 3, OPEN_X + 20}};
        size(false);
        place(false, HOLE_X, 0, WALL_Z - 4, 0, 15);
        for (final int doors : new int[] {0, 1, 3, 5, 5, 3, 1, 0}) {
            noDoors();
            for (int i = 0; i < doors; i++) door(places[i][0], places[i][1]);
            measure(doors, "full-size", shaders);
        }
        noDoors();
        size(true);
        place(false, HOLE_X, 0, WALL_Z - 0.3, 0, 0);
        measure(0, "tiny", shaders);
        door(HOLE_X, OPEN_X);
        measure(1, "tiny", shaders);
        size(false);
    }

    private void measure(final int doors, final String who, final boolean shaders) {
        d.ticks(40);
        d.client(() -> {
            frameCount = 0;
            frames = new long[200_000];
        });
        d.ticks(60);
        d.client(() -> {
            final long[] f = Arrays.copyOf(frames, frameCount);
            frames = null;
            Arrays.sort(f);
            final JsonObject o = part("cost");
            o.addProperty("doors", doors);
            o.addProperty("who", who);
            o.addProperty("shaders", shaders);
            o.addProperty("frames", f.length);
            o.addProperty("mean", Driver.round(Arrays.stream(f).average().orElse(0) / 1e6));
            o.addProperty("middle", Driver.round(f[f.length / 2] / 1e6));
            o.addProperty("slowest1", Driver.round(f[f.length * 99 / 100] / 1e6));
            Driver.say(o);
            Driver.shot("cost-" + doors + "-" + who + (shaders ? "-shaders" : ""));
        });
    }

    private static JsonObject part(final String name) {
        final JsonObject o = new JsonObject();
        o.addProperty("part", name);
        return o;
    }
}
