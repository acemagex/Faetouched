package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.flight.Pull;
import dev.acemagex.wicket.flight.Way;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * The eye's two ways at the castle's door: pulled in by force when the one who waits in the world is hurt, and drawn back out into
 * the hall when a world is left. The player's body stays where it is until the end. As a screen it holds back all keys and the
 * mouse meanwhile, and nothing else of it is seen.
 *
 * <p>Both begin with the next picture and may be asked for at any time. If the castle goes meanwhile, nobody is called any more.
 */
public final class Passage extends Screen {

    private static final Logger LOG = LogUtils.getLogger();
    /** A pause between two pictures counts for so much at most, in seconds: a halt in the middle is no cut. */
    private static final double LONGEST_STEP = 0.05;
    /** How long the last picture takes to go where the eye can't go on from it, in seconds: into the pull, and after a key on the way back. */
    private static final double MELTS = 0.15, SKIP = 0.25;
    /** Where the pull begins if walls are in its way: so many blocks before the door, the first of them that is free. */
    private static final double[] BEFORE = {14, 10, 7, 4};
    /** Into how many pieces a way is cut to look for walls, and how much room the eye needs about it, in blocks. */
    private static final int PIECES = 32;
    private static final double ROOM = 0.4;
    /** So far behind the door's plane the player is put, in blocks: past it, as the doorway asks. A camera no farther behind it stood in it. */
    private static final double PAST = 0.05;
    /** From the door to the player's own eyes, in seconds. */
    private static final double BACK = 1.5;
    /** The hall, in chunks round the player; the most that is waited for it, and until it is surely drawn, in seconds. */
    private static final int HALL = 2;
    private static final double LAND_WAIT = 15, LOOK_WAIT = 2, LOOKS = 0.3;
    /** Pictures: until the game knows what there is to build, and at the first eye, where a shader pack's light comes to rest. */
    private static final int PICTURES = 4, REST = 12;
    /** The graphics library's own number for it; the game names only the other two. */
    private static final int CURSOR_HIDDEN = 0x34002;

    private enum Stage { PULLED, LAND, LOOK, REST, BACK, SKIPPED }

    /**
     * Where a camera was in a world, as seen from the feet of the one who stood there and the way they faced.
     *
     * @param yaw   how far it was turned from that way, in degrees
     * @param field how much the picture showed from its top to its bottom, in degrees: whoever runs, flies or swims sees another
     *              piece of the world than somebody in the hall. 0: as much as in the hall
     */
    public record From(Doorway.Place at, float yaw, float pitch, double field) {

        /** As the picture that was drawn last shows it. */
        public static From of(final Vec3 feet, final float faced, final Camera c) {
            final Doorway d = Doorway.CASTLE;
            return new From(new Doorway(feet, faced, d.wide(), d.high(), d.deep()).place(c.getPosition()), c.getYRot() - faced, c.getXRot(), View.shown());
        }
    }

    /** What was asked for and hasn't begun, and what is going on. */
    private static Passage next, now;

    private final Runnable atTheDoor, seen, inTheHall;
    /** Where the way back begins, as the player saw their world last. */
    private final From from;
    private final Cover last = new Cover();
    private ClientLevel level;
    private Stage stage;
    private Pull pull;
    private Way back;
    /** Seconds and pictures in this stage. */
    private double second;
    private int pictures;
    private long before;
    private boolean melts, hurried;

    private Passage(final Stage stage, final Runnable atTheDoor, final From from, final Runnable seen, final Runnable inTheHall) {
        super(Component.empty());
        this.stage = stage;
        this.atTheDoor = atTheDoor;
        this.from = from;
        this.seen = seen;
        this.inTheHall = inTheHall;
    }

    // ---------------------------------------------------------------- from outside

    /** Once, and before the doorway listens: both do it first of all, and the door's picture is drawn from where the eye is by then. */
    public static void listen() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, e -> {
            // what was asked for a moment too late is not for the next visit
            if (next != null && !Air.isHere()) next = null;
            if (next != null) begin();
            if (now != null) now.step();
        });
    }

    /**
     * Pulls the player through the door, from wherever they are in the castle and whatever page is open, in less than half a second.
     *
     * @param atTheDoor they stand on the sill, just past the plane, and look straight ahead; no screen is open. What changes places
     *                  now does it in the same picture. A key that is held counts again from here on
     */
    public static void in(final Runnable atTheDoor) {
        if (isPulling()) return;
        next = new Passage(Stage.PULLED, atTheDoor, null, null, null);
    }

    /**
     * Draws the view back out of the door to the player, who already stands in the castle. Until {@code seen} something must cover
     * the whole picture: the hall is built meanwhile.
     *
     * @param from      how the player saw their world last
     * @param seen      the picture that is about to be drawn is the one from there
     * @param inTheHall the player has control
     */
    public static void out(final From from, final Runnable seen, final Runnable inTheHall) {
        next = new Passage(Stage.LAND, null, from, seen, inTheHall);
    }

    /** Nobody can aim on that way, so nothing helps them to. */
    public static boolean goesBack() {
        return now != null && now.stage != Stage.PULLED;
    }

    /** How much there is already of the dark border that the game draws round its picture, 0 to 1. The world left behind was seen last without it. */
    public static double border() {
        if (now == null || now.stage == Stage.SKIPPED) return 1;
        return now.stage == Stage.BACK ? now.back.passed(now.second) : 0;
    }

    public static boolean isPulling() {
        return now != null && now.stage == Stage.PULLED || next != null && next.stage == Stage.PULLED;
    }

    // ---------------------------------------------------------------- before each picture

    private static void begin() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        if (now != null) now.end();
        now = next;
        next = null;
        now.level = mc.level;
        now.before = Util.getNanos();
        if (now.stage == Stage.PULLED) now.pull(mc, p);
        mc.setScreen(now);
    }

    private void pull(final Minecraft mc, final LocalPlayer p) {
        final Camera c = mc.gameRenderer.getMainCamera();
        final Vec3 at = c.getPosition();
        final Way.Eye door = door(0);
        pull = new Pull(new Way.Eye(at.x, at.y, at.z, c.getYRot(), c.getXRot()), door);
        final boolean free = isFree(pull);
        for (int i = 0; !free && i < BEFORE.length; i++) {
            pull = new Pull(door(BEFORE[i]), door);
            if (isFree(pull)) break;
        }
        // the page that was open goes as softly as the walls
        melts = !free || mc.screen != null;
        if (melts) last.keep();
        if (p.isPassenger()) {
            p.connection.send(new ServerboundPlayerInputPacket(0, 0, false, true));
            p.stopRiding();
        }
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        mc.gui.setOverlayMessage(Component.empty(), false);
        LOG.info("Wicket: the player is pulled through the door, {} blocks in {} s{}", Math.round(pull.blocks()), Math.round(pull.seconds() * 100) / 100.0, free ? "" : ", since walls are in the way from where they were");
    }

    /** As seen by somebody of the usual height who stands so many blocks before the door, or in it, and looks straight ahead. */
    private static Way.Eye door(final double before) {
        final Vec3 v = Doorway.CASTLE.point(0, Minecraft.getInstance().player.getEyeHeight(Pose.STANDING), -before);
        return new Way.Eye(v.x, v.y, v.z, Doorway.CASTLE.yaw(), 0);
    }

    private boolean isFree(final Pull p) {
        Vec3 a = null;
        for (int i = 0; i <= PIECES; i++) {
            final Way.Eye e = p.at(p.seconds() * i / PIECES);
            final Vec3 b = new Vec3(e.x(), e.y(), e.z());
            if (a != null && !isFree(a, b)) return false;
            a = b;
        }
        return true;
    }

    /** No wall between the two, and none that the eye would look into at the second. */
    private boolean isFree(final Vec3 a, final Vec3 b) {
        return level.noBlockCollision(null, AABB.ofSize(b, ROOM, ROOM, ROOM)) && level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player)).getType() == HitResult.Type.MISS;
    }

    private void step() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (p == null || mc.level != level || !Air.isHere()) {
            end();
            return;
        }
        final long t = Util.getNanos();
        // what moves goes on from where it was, what waits goes by the clock
        second += Math.min(stage == Stage.LAND || stage == Stage.LOOK ? Double.MAX_VALUE : LONGEST_STEP, (t - before) / 1e9);
        before = t;
        pictures++;
        // another screen came between: whoever reads it is in the hall already
        if (stage != Stage.PULLED && mc.screen != this) {
            arrive();
            return;
        }
        switch (stage) {
            case PULLED -> {
                if (second >= pull.seconds()) through(p);
                else see(pull.at(second));
            }
            case LAND -> {
                if (!isThere(p) && second < LAND_WAIT) return;
                next(Stage.LOOK);
                // from here one sees all that comes into view on the way
                see(own(p));
            }
            case LOOK -> {
                // the first pictures say yes too early: they haven't seen yet that there is something to build
                if (pictures < PICTURES || second < LOOKS || !mc.levelRenderer.hasRenderedAllSections() && second < LOOK_WAIT) return;
                if (hurried || !View.isObeyed()) {
                    arrive();
                    return;
                }
                back = Way.to(first(p), BACK);
                next(Stage.REST);
                leads(p);
            }
            case REST -> {
                if (hurried) {
                    arrive();
                    return;
                }
                if (pictures < REST) return;
                next(Stage.BACK);
                seen.run();
            }
            case BACK -> {
                if (second >= BACK) arrive();
                else leads(p);
            }
            case SKIPPED -> {
                if (second >= SKIP) arrive();
            }
        }
    }

    /** On the way back. The player's own field of view comes with the hall. */
    private void leads(final LocalPlayer p) {
        View.set(back.at(second, Double.NaN, own(p)), from.field(), from.field() == 0 ? 1 : back.passed(second));
    }

    private void next(final Stage s) {
        stage = s;
        second = 0;
        pictures = 0;
    }

    private static void see(final Way.Eye e) {
        // the player's own field of view counts, whole
        View.set(e, 0, 1);
    }

    private static Way.Eye own(final LocalPlayer p) {
        return new Way.Eye(p.getX(), p.getEyeY(), p.getZ(), p.getYRot(), p.getXRot());
    }

    /** Where the way back begins. A camera before the player's face was behind the door, where the castle's stones are: then it is the door itself. */
    private Way.Eye first(final LocalPlayer p) {
        final Doorway.Place at = from.at();
        final Vec3 v = Doorway.CASTLE.point(at.right(), at.up(), Math.min(0, at.ahead()));
        if (at.ahead() > PAST || !isFree(v, v) || !isFree(v, p.getEyePosition())) return door(0);
        return new Way.Eye(v.x, v.y, v.z, Doorway.CASTLE.yaw() + from.yaw(), from.pitch());
    }

    private boolean isThere(final LocalPlayer p) {
        final int x = p.chunkPosition().x, z = p.chunkPosition().z;
        for (int i = -HALL; i < HALL; i++) for (int k = -HALL; k < HALL; k++) if (!level.getChunkSource().hasChunk(x + i, z + k)) return false;
        return true;
    }

    // ---------------------------------------------------------------- the picture

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        if (stage == Stage.PULLED && melts) last.over(g, 1 - second / MELTS);
        if (stage == Stage.SKIPPED) last.over(g, 1 - second / SKIP);
    }

    @Override
    public void renderBackground(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
    }

    // ---------------------------------------------------------------- its end

    private void through(final LocalPlayer p) {
        final Vec3 sill = Doorway.CASTLE.point(0, 0, PAST);
        final float ahead = (float) pull.at(pull.seconds()).yaw();
        p.moveTo(sill.x, sill.y, sill.z, ahead, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setYHeadRot(ahead);
        p.yHeadRotO = ahead;
        p.yBob = p.yBobO = ahead;
        p.xBob = p.xBobO = 0;
        end();
        if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null);
        atTheDoor.run();
    }

    private void arrive() {
        final boolean covered = stage == Stage.LAND || stage == Stage.LOOK || stage == Stage.REST;
        end();
        if (covered) seen.run();
        Words.greet();
        inTheHall.run();
    }

    /** Whatever comes next, the camera is the player's again. */
    private void end() {
        final Minecraft mc = Minecraft.getInstance();
        if (now == this) now = null;
        View.free();
        last.free();
        if (mc.screen == this) mc.setScreen(null);
    }

    /** Any key and any button end the way back. The keys of the row above stay what they are: a picture of the screen can be taken. */
    @Override
    public boolean keyPressed(final int key, final int scan, final int modifiers) {
        if (key >= InputConstants.KEY_F1 && key <= InputConstants.KEY_F25) return false;
        skip();
        return true;
    }

    @Override
    public boolean mouseClicked(final double x, final double y, final int button) {
        skip();
        return true;
    }

    private void skip() {
        if (stage == Stage.BACK) {
            last.keep();
            View.free();
            next(Stage.SKIPPED);
        } else {
            hurried = true;
        }
    }

    @Override
    protected void init() {
        cursor(CURSOR_HIDDEN);
    }

    @Override
    public void removed() {
        cursor(InputConstants.CURSOR_NORMAL);
    }

    private void cursor(final int kind) {
        InputConstants.grabOrReleaseMouse(minecraft.getWindow().getWindow(), kind, minecraft.getWindow().getScreenWidth() / 2.0, minecraft.getWindow().getScreenHeight() / 2.0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** There is nothing to choose here. */
    @Override
    protected boolean shouldNarrateNavigation() {
        return false;
    }
}
