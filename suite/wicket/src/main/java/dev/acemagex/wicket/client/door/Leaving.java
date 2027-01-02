package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.door.Hooks;
import dev.acemagex.wicket.door.Slots;
import dev.acemagex.wicket.start.Memory;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The way out of a world through the door it was entered by. The game leaves the world as it always does: mods are told, the server
 * saves and ends. Only its last step, letting go of the land, finds the castle's empty things in the game's fields instead. So the
 * land stays as a session beside the castle, without a server and without a line, and nothing in it moves. Once the castle has the
 * player it is seen in the doorway, as it was last. It stands for a moment when they are in the hall again, and then it fades.
 *
 * <p>With "Save and Quit" nothing of the world has ended by then: all of it is written down, and it stands still with its server and
 * its player. Until it begins to fade they may step back in. Only then it is closed.
 */
public final class Leaving {

    /** Who leads the eye out of the world. */
    public interface Way {
        /**
         * @param from      how the player saw the world last
         * @param seen      to be run once the hall is drawn: the still picture of the world melts away from then on
         * @param inTheHall to be run when the player is back in the hall: the land behind the door fades
         */
        void out(Passage.From from, Runnable seen, Runnable inTheHall);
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
    /** So long the land stands behind the door once they are in the hall, and so long its fading may take at most. In seconds. */
    private static final double STANDS = 3, FADES = 3;
    /** So far somebody goes who walks, in blocks. */
    private static final double WALKED = 0.2;

    private static BooleanSupplier castleWaits = () -> false;
    private static Picture picture;
    /** Null: nobody does, and the hall simply comes. */
    private static Way way;

    /** From the first step out of the world until its land is taken aside. */
    private static boolean begun;
    private static String folder;
    private static Slots.Kept last;
    private static Passage.From from;
    /** The moment between two ticks at which the last picture stood. */
    private static float at;
    private static long since;
    /** That picture covers the game, and nobody has told it to go. */
    private static boolean covers;
    /** When the castle had the player back, 0 before; and whether the picture was told to melt. */
    private static long back;
    private static boolean melts;
    /** When they stood in the hall again, and where; and when the land began to fade. 0 before. */
    private static long hall;
    private static Vec3 stood;
    private static long fading;
    /** They have walked since, and are near the door: nothing fades before somebody who is on their way in. */
    private static boolean walked, holds;

    private Leaving() {
    }

    /** @param waits whether the castle can take the player at once */
    public static void listen(final BooleanSupplier waits, final Picture shows) {
        castleWaits = waits;
        picture = shows;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (back != 0) look();
            else if (hall != 0) stand();
            else if (covers && !begun && !isOn()) lost();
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
        if (Sessions.front != null || !goesToTheTitle(next) || !isAtHand(mc) || !castleWaits.getAsBoolean()) return;
        begun = looksBack(mc);
    }

    /**
     * The player presses "Save and Quit". True: that is done, and the game has nothing more to do. False: it leaves the world as it
     * always does, and comes to {@link #begins}.
     */
    public static boolean stepsOut() {
        final Minecraft mc = Minecraft.getInstance();
        final boolean behind = Beside.staysBehind();
        if (!isAtHand(mc) || !behind && !castleWaits.getAsBoolean() || !Beside.mayStepOut() || !looksBack(mc)) return false;
        boolean out = false;
        try {
            out = Beside.stepOut();
        } catch (final RuntimeException e) {
            Sessions.LOG.error("Wicket: the world could not be left standing, so it is left as it always was", e);
        }
        // the session has it, or nobody needs it
        last = null;
        if (!out) {
            forget();
            uncover();
            return false;
        }
        Choosing.IT.leaves(folder);
        // the one leads on to the castle, and in the other case they are in it
        mc.setScreen(behind ? null : new TitleScreen());
        if (behind) arrived();
        return true;
    }

    /** There is a world of one's own to look back at, and the memory for it. */
    private static boolean isAtHand(final Minecraft mc) {
        if (!Hooks.hold() || !Beside.open || picture == null || !mc.isSameThread()) return false;
        // nobody leaves when it has ended: the game has crashed or has no memory left, and has ended the server before it goes this way itself
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null || mc.getSingleplayerServer().isShutdown()) return false;
        final long free = Memory.freeMb();
        if (free >= LEAST_MB) return true;
        Sessions.LOG.info("Wicket: only {} MB are free, so the world is left without a look back", free);
        return false;
    }

    /** The world's last picture is taken, and stays before the player's eyes. */
    private static boolean looksBack(final Minecraft mc) {
        over();
        since = System.nanoTime();
        try {
            last = Sessions.look();
            folder = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
            draw(mc);
            // where that picture had the player, between two ticks: the door goes on showing the land from there
            at = mc.getTimer().getGameTimeDeltaPartialTick(true);
            from = Passage.From.of(mc.player.getPosition(at), mc.player.getViewYRot(at), mc.gameRenderer.getMainCamera());
            covers = true;
            picture.keep();
            Sessions.LOG.info("Wicket: the player leaves the world through the door; its last picture took {} ms", (System.nanoTime() - since) / 1_000_000);
            return true;
        } catch (final ReflectiveOperationException | RuntimeException | Error e) {
            // whatever it was, the game has to go on leaving
            Sessions.LOG.error("Wicket: the world's last picture could not be taken, so it is left as it always was", e);
            forget();
            uncover();
            return false;
        }
    }

    /** One more picture of the world, whole, with all that other mods do about one, but without the menu, the hearts and the hand. */
    private static void draw(final Minecraft mc) {
        final Screen open = mc.screen;
        final boolean bare = mc.options.hideGui;
        // the door shows the land without the sway of walking and the tilt after a blow, and nothing may jump when it takes over
        final boolean sways = mc.options.bobView().get();
        final double tilts = mc.options.damageTiltStrength().get();
        mc.options.bobView().set(false);
        mc.options.damageTiltStrength().set(0.0);
        mc.screen = null;
        mc.options.hideGui = true;
        mc.gameRenderer.setRenderHand(false);
        try {
            mc.getMainRenderTarget().clear(Minecraft.ON_OSX);
            mc.getMainRenderTarget().bindWrite(true);
            mc.gameRenderer.render(mc.getTimer(), true);
        } finally {
            mc.gameRenderer.setRenderHand(true);
            mc.options.bobView().set(sways);
            mc.options.damageTiltStrength().set(tilts);
            mc.options.hideGui = bare;
            mc.screen = open;
        }
    }

    /** All is saved, and the game is about to let go of the land. */
    public static void letsGo() {
        if (!begun) return;
        begun = false;
        if (!Sessions.enterFrom(last)) {
            forget();
            uncover();
            return;
        }
        // the session has it now, and lets it go with the land
        last = null;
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
        Beside.steppedOut();
        if (way != null) way.out(from, Leaving::seen, Leaving::inTheHall);
    }

    private static void seen() {
        if (back == 0 || melts) return;
        melts = true;
        covers = false;
        picture.melt();
    }

    private static void uncover() {
        covers = false;
        picture.drop();
    }

    /**
     * The world was closed before the castle had the player: its line broke, or its server ended. Nobody comes out of its door any more, so
     * they see the castle being joined, and come into it as they do from the title.
     */
    private static void lost() {
        Sessions.LOG.warn("Wicket: the world is closed before the castle has the player, so its last picture goes");
        forget();
        uncover();
    }

    private static void inTheHall() {
        if (back == 0) return;
        seen();
        back = 0;
        if (!isOn()) return;
        Sessions.LOG.info("Wicket: the player is back in the hall, {} ms after they left the world", (System.nanoTime() - since) / 1_000_000);
        hall = System.nanoTime();
        stood = Minecraft.getInstance().player.position();
    }

    /** Whether the land that stands behind the door is to fade now. Once it does it goes on. */
    static boolean fades() {
        if (hall == 0) return false;
        if (fading == 0 && (!holds && (System.nanoTime() - hall) / 1e9 >= STANDS || Beside.stands() && Choosing.IT.isShort())) fading = System.nanoTime();
        return fading != 0;
    }

    /** Whether the player may step back into the world that they have come out of. */
    static boolean mayStepBack() {
        return isOn() && hall != 0 && !fades() && Beside.stands();
    }

    /** Whoever only stands where they were put isn't on their way, or it might never close by itself. */
    static void nearTheDoor(final boolean near) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (hall == 0 || p == null) return;
        if (!walked) walked = p.position().subtract(stood).horizontalDistance() > WALKED;
        holds = near && walked;
    }

    /** Nothing stands there any more, or the player is in it again. */
    static void over() {
        back = 0;
        hall = 0;
        fading = 0;
        walked = false;
        holds = false;
    }

    /** At which moment between its last two ticks the land stands. */
    static float at() {
        return at;
    }

    /** The land is let go by whoever sees it fade. Without them it goes by itself. */
    private static void stand() {
        if (!isOn()) over();
        else if (fades() && (System.nanoTime() - fading) / 1e9 > FADES) {
            Sessions.LOG.warn("Wicket: nobody said that the land behind the door has faded, so it goes now");
            over();
            Choosing.IT.cancel();
        }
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
        over();
        forget();
        if (picture != null) uncover();
        // at once: what comes next may be the end of the game
        if (isOn()) Beside.giveUpNow();
        Sessions.neverEntered();
    }

    private static void forget() {
        last = null;
        from = null;
    }
}
