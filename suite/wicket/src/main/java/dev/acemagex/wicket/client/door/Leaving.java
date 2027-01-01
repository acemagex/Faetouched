package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Hooks;
import dev.acemagex.wicket.door.Slots;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.start.Memory;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The way out of a world through the door it was entered by. The game leaves the world as it always does: mods are told, the server
 * saves and ends. Only its last step, letting go of the land, finds the castle's empty things in the game's fields instead. So the
 * land stays as a session beside the castle, without a server and without a line, and nothing in it moves. Once the castle has the
 * player it is seen in the doorway, and when they stand in the hall it is let go.
 */
public final class Leaving {

    /**
     * Where the eye was in the world, as seen from the sill of the door that leads there, through which one would look the way the
     * player looks.
     *
     * @param ahead above 0 beyond the door, below it on the castle's side: there the eye is when it looks at the player from behind
     * @param turn  how far the eye is turned away from the player's own look, in degrees
     */
    public record From(double right, double up, double ahead, float turn, float pitch) {
    }

    /** Who leads the eye out of the world. */
    public interface Way {
        /**
         * @param seen      to be run once the hall is drawn: the still picture of the world melts away from then on
         * @param inTheHall to be run when the player is back in the hall: the land behind the door fades
         */
        void out(From from, Runnable seen, Runnable inTheHall);
    }

    /** The last sight of the world, which covers everything until the hall is there. */
    public interface Picture {
        /** With the picture to be kept in the window's own target, and nothing of the game's menus over it. */
        void keep();

        void melt();

        void drop();
    }

    /** With less than this free the land isn't kept: the castle needs its own. */
    private static final long LEAST_MB = 1500;
    /** Without a leader: when the hall is surely drawn, and how long the land is seen behind the door. And with one the longest it may take. In seconds. */
    private static final double HALL_COMES = 0.5, LAND_GOES = 1.7, LONGEST = 20;

    private static BooleanSupplier castleWaits = () -> false;
    private static Picture picture;
    /** Null: nobody does, and the hall simply comes. */
    private static Way way;

    /** From the first step out of the world until its land is taken aside. */
    private static boolean begun;
    private static String folder;
    private static Slots.Kept last;
    private static From from;
    private static long since;
    /** When the castle had the player back, 0 before; and whether the picture was told to melt. */
    private static long back;
    private static boolean melts;

    private Leaving() {
    }

    /** @param waits whether the castle can take the player at once */
    public static void listen(final BooleanSupplier waits, final Picture shows) {
        castleWaits = waits;
        picture = shows;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (back != 0) look();
        });
    }

    public static void leadsBy(final Way other) {
        way = other;
    }

    private static boolean goesToTheTitle(final Screen s) {
        return s instanceof GenericMessageScreen && s.getTitle().getContents() instanceof TranslatableContents t && t.getKey().equals("menu.savingLevel");
    }

    /** The game is about to leave what it is in. Nothing of it has ended yet. */
    public static void begins(final Screen next) {
        begun = false;
        final Minecraft mc = Minecraft.getInstance();
        if (!Hooks.hold() || !Beside.open || picture == null || Sessions.front != null || !mc.isSameThread() || !goesToTheTitle(next)) return;
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null || !castleWaits.getAsBoolean()) return;
        final long free = Memory.freeMb();
        if (free < LEAST_MB) {
            Sessions.LOG.info("Wicket: only {} MB are free, so the world is left without a look back", free);
            return;
        }
        since = System.nanoTime();
        try {
            last = Sessions.look();
            folder = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
            draw(mc);
            from = from(mc);
            picture.keep();
            begun = true;
            Sessions.LOG.info("Wicket: the player leaves the world through the door; its last picture took {} ms", (System.nanoTime() - since) / 1_000_000);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            Sessions.LOG.error("Wicket: the world's last picture could not be taken, so it is left as it always was", e);
            forget();
            picture.drop();
        }
    }

    /** One more picture of the world, whole, with all that other mods do about one, but without the menu, the hearts and the hand. */
    private static void draw(final Minecraft mc) {
        final Screen open = mc.screen;
        final boolean bare = mc.options.hideGui;
        mc.screen = null;
        mc.options.hideGui = true;
        mc.gameRenderer.setRenderHand(false);
        try {
            mc.getMainRenderTarget().clear(Minecraft.ON_OSX);
            mc.getMainRenderTarget().bindWrite(true);
            mc.gameRenderer.render(mc.getTimer(), true);
        } finally {
            mc.gameRenderer.setRenderHand(true);
            mc.options.hideGui = bare;
            mc.screen = open;
        }
    }

    private static From from(final Minecraft mc) {
        final LocalPlayer p = mc.player;
        final Camera c = mc.gameRenderer.getMainCamera();
        final Doorway.Place at = new Doorway(p.position(), p.getYRot(), 1, 1, 1).place(c.getPosition());
        return new From(at.right(), at.up(), at.ahead(), c.getYRot() - p.getYRot(), c.getXRot());
    }

    /** All is saved, and the game is about to let go of the land. */
    public static void letsGo() {
        if (!begun) return;
        begun = false;
        if (!Sessions.enterFrom(last)) {
            forget();
            picture.drop();
            return;
        }
        Beside.left();
        Choosing.IT.leaves(folder);
        Sessions.LOG.info("Wicket: the world is saved and its land stays behind the door, {} ms after the player left it", (System.nanoTime() - since) / 1_000_000);
    }

    /** Whether a world's land stands behind the door that the player has just come from. */
    public static boolean isOn() {
        return Beside.stage() == Beside.Stage.LEAVING;
    }

    /** They stand in the castle, and nothing of it was seen yet. */
    public static void arrived() {
        Sessions.LOG.info("Wicket: the castle has the player back, {} ms after they left the world", (System.nanoTime() - since) / 1_000_000);
        back = System.nanoTime();
        melts = false;
        if (way != null) way.out(from, Leaving::seen, Leaving::inTheHall);
    }

    private static void seen() {
        if (back == 0 || melts) return;
        melts = true;
        picture.melt();
    }

    private static void inTheHall() {
        if (back == 0) return;
        seen();
        back = 0;
        if (!isOn()) return;
        Sessions.LOG.info("Wicket: the player is back in the hall, {} ms after they left the world", (System.nanoTime() - since) / 1_000_000);
        Choosing.IT.cancel();
    }

    /** Nothing may stay before the player's eyes or behind the door because somebody forgot to say so. */
    private static void look() {
        final double seconds = (System.nanoTime() - back) / 1e9;
        if (seconds > (way == null ? HALL_COMES : LONGEST)) seen();
        if (seconds > (way == null ? LAND_GOES : LONGEST)) inTheHall();
    }

    /** No castle follows after all, or the player wants to be elsewhere: the land goes, and the game gets its own things back. */
    public static void giveUp() {
        begun = false;
        back = 0;
        forget();
        if (picture != null) picture.drop();
        if (isOn()) Choosing.IT.cancel();
        Sessions.neverEntered();
    }

    private static void forget() {
        last = null;
        from = null;
    }
}
