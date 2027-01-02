package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.flight.Air;
import dev.acemagex.wicket.client.flight.Cover;
import dev.acemagex.wicket.client.flight.Leaves;
import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.client.flight.View;
import dev.acemagex.wicket.client.flight.Words;
import dev.acemagex.wicket.door.Hooks;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.flight.Way;
import dev.acemagex.wicket.room.Building;
import dev.acemagex.wicket.start.Folder;
import java.io.IOException;
import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * The way from the picture into the castle. The player already stands in the hall. While the picture still covers everything, the
 * castle's land comes and the eye goes the whole way once unseen, so that all of it is built before anybody sees it. Then the
 * picture melts into the real castle, seen from the same place, the gate opens, and the eye flies in until it is the player's own.
 *
 * <p>Any key ends it at once, or as soon as the hall itself is there. If anything it needs is missing, the picture simply goes and the player stands in the hall.
 */
final class Arrival extends Screen {

    private static final Logger LOG = LogUtils.getLogger();
    /** A pause between two pictures counts for so much at most, in seconds: after it the flight goes on from where it was. */
    private static final double LONGEST_STEP = 0.1;
    /** The most that is waited for land, for a single look at it on the unseen way, for all of these, and for the last window, in seconds. */
    private static final double LAND_WAIT = 15, LOOK_WAIT = 2, LOOKS_WAIT = 10, WINDOW_WAIT = 4;
    /** All looks after a world: the land beyond the castle may still come then, and it isn't seen from this way. */
    private static final double BRIEF_LOOKS_WAIT = 2;
    /** And for so many seconds: after a turn of the eye up to 46 ms went by before the first new piece came, and a fast game draws four pictures in 16. */
    private static final double QUIET = 0.1;
    /** The unseen way: how many looks, and how many after a world, for how many pictures all land must be drawn, and how many pictures it rests at the eye itself, where a shader pack's light comes to rest. */
    private static final int LOOKS = 10, BRIEF_LOOKS = 5, PICTURES = 4, REST = 30;
    /** The graphics library's own number for it; the game names only the other two. */
    private static final int CURSOR_HIDDEN = 0x34002;
    /** The hall and what one sees from it, in chunks round the player, and how long it takes until it is surely drawn, in seconds. */
    private static final int HALL = 2;
    private static final double HALL_DRAWN = 0.5;
    private static final double WORDS_GO = 0.5, BRIEF_WORDS_GO = 0.2, HAZE_GOES = 3.5, SKIP = 0.25, SETTLED = 1;
    /** Longer than this between two pictures is seen as a halt. */
    private static final long HALT_NS = 100_000_000;

    private enum Stage { LAND, LOOKS, REST, FLIGHT, SKIPPED }

    /** The flight at the game's start was shown. */
    private static boolean shown;
    /** The gate of the last flight, for as long as it is drawn by us, and until when that is. */
    private static Leaves leaves;
    private static long leavesUntil;

    private final WakingScreen waking;
    private final Plan plan;
    private final Way way;
    private final boolean brief;
    /** The castle as it was drawn, under the picture; and the last sight of the flight, after a key. */
    private final Cover real = new Cover(), last = new Cover();
    private final long begun = Util.getNanos();
    private ClientLevel level;
    private Stage stage = Stage.LAND;
    /** Seconds in this stage; in the flight its own second, below 0 while the picture melts. */
    private double second;
    private long before = begun;
    private int look, pictures;
    private double looked;
    /** How many pieces of land the last picture had, and for how many pictures nothing has changed. */
    private int drawn, same;
    private double quiet;
    /** A key came before the hall did, and for how long the hall has been there since. */
    private boolean hurried;
    private double hall;
    private long land, ready, longest;
    private int flown, halts;

    private Arrival(final WakingScreen waking, final Plan plan, final boolean brief) {
        super(Component.translatable("wicket.waking.gate"));
        this.waking = waking;
        this.plan = plan;
        this.brief = brief;
        this.way = brief ? plan.brief() : plan.full();
    }

    // ---------------------------------------------------------------- from outside

    /** @param inside whether the player stands in the castle */
    static void listen(final BooleanSupplier inside) {
        Air.listen(inside, () -> Hooks.paints() && WicketConfig.night());
        View.listen();
        Outside.listen();
        Passage.listen();
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (Minecraft.getInstance().screen instanceof Arrival a) a.step();
            if (leaves != null && leavesUntil != 0 && Util.getNanos() > leavesUntil) leaves = null;
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> {
            if (leaves != null) leaves.draw(e);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> leaves = null);
    }

    /** The player stands in the hall, and nothing has been drawn of it yet. {@code waking} is the picture they have seen until now. */
    static void begin(final WakingScreen waking) {
        final Minecraft mc = Minecraft.getInstance();
        final boolean brief = shown || WicketConfig.FLIGHT.get() == WicketConfig.Flight.SHORT;
        shown = true;
        final Known castle = know();
        if (castle == null) return;
        if (!castle.alike) LOG.warn("Wicket: the picture is of another castle than the one that stands, so nobody flies into it");
        if (castle.alike && waking != null && WicketConfig.FLIGHT.get() != WicketConfig.Flight.NONE) mc.setScreen(new Arrival(waking, castle.plan, brief));
        else Words.greet();
    }

    /** @param alike whether it is the one in the picture */
    private record Known(Plan plan, boolean alike) {
    }

    /** What the castle says of itself: from now on it has its sky, its mist and the light of its moon. Null if it says nothing, and then it has none. */
    private static Known know() {
        try {
            final String words = Building.words(Folder.of(Minecraft.getInstance().gameDirectory.toPath()));
            final Known castle = new Known(Plan.read(words), Backdrop.get().isOf(words));
            Outside.begin(castle.plan, castle.alike ? Vault.ofTheGuest(castle.plan) : null);
            return castle;
        } catch (final IOException | IllegalArgumentException x) {
            LOG.error("Wicket: the castle doesn't say how one flies into it", x);
            Outside.begin(null, null);
            return null;
        }
    }

    /** The player comes from a world, by the way that stands behind its door. They may never have been in the castle before. */
    static void back() {
        know();
    }

    // ---------------------------------------------------------------- before each picture

    /** Before the land is drawn: everything in one picture is of the same moment. */
    private void step() {
        final LocalPlayer p = minecraft.player;
        if (p == null || minecraft.level == null || level != null && level != minecraft.level) {
            onClose();
            return;
        }
        level = minecraft.level;
        final long now = Util.getNanos();
        // what moves goes on from where it was, what waits goes by the clock
        final double since = Math.min(stage == Stage.FLIGHT || stage == Stage.SKIPPED ? LONGEST_STEP : Double.MAX_VALUE, (now - before) / 1e9);
        if (stage == Stage.FLIGHT && flown++ > 0) {
            longest = Math.max(longest, now - before);
            if (now - before > HALT_NS) halts++;
        }
        before = now;
        second += since;
        pictures++;
        switch (stage) {
            case LAND -> {
                if (hurried) {
                    if (isThere(HALL)) hall += since;
                    if (hall >= HALL_DRAWN || second >= LAND_WAIT) leave();
                    return;
                }
                final boolean all = isThere(way.needs());
                if (!all && second < LAND_WAIT) return;
                if (!all) LOG.warn("Wicket: not all of the castle's land came in {} s, so its far end may be missing", (int) LAND_WAIT);
                land = now;
                leaves = new Leaves(level, plan.gate());
                leavesUntil = 0;
                next(Stage.LOOKS);
                see(way.seconds());
            }
            case LOOKS -> {
                if (waitsForLand(since)) return;
                looked += second;
                if (!View.isObeyed()) {
                    LOG.warn("Wicket: the camera doesn't go where the flight wants it, so there is none");
                    onClose();
                    return;
                }
                final int looks = brief ? BRIEF_LOOKS : LOOKS;
                next(++look > looks ? Stage.REST : Stage.LOOKS);
                // from the hall out to the eye, where the flight begins
                see(way.seconds() * Math.max(0, 1 - (double) look / looks));
            }
            case REST -> {
                if (waitsForLand(since) || pictures < REST || waking.shown() < 1 && second < WINDOW_WAIT) return;
                ready = now;
                next(Stage.FLIGHT);
                second = -way.melts() - wordsGo();
            }
            case FLIGHT -> {
                if (second >= way.seconds()) {
                    end();
                    return;
                }
                leaves.open(way.gate(second));
                see(second);
            }
            case SKIPPED -> {
                if (second >= SKIP) onClose();
            }
        }
    }

    /**
     * All that is seen from here has been built: for {@link #PICTURES} pictures and {@link #QUIET} seconds nothing was left to do, and nothing was added. One yes isn't
     * enough. The game says it before it has looked, and Sodium whenever its queue is empty, though it holds back what would take too long
     * for a single picture. What comes later fades in where the painting has just melted away.
     */
    private boolean isDrawn(final double since) {
        final int seen = minecraft.levelRenderer.countRenderedSections();
        if (!minecraft.levelRenderer.hasRenderedAllSections() || seen != drawn) {
            same = 0;
            quiet = 0;
        } else {
            same++;
            quiet += since;
        }
        drawn = seen;
        return same >= PICTURES && quiet >= QUIET;
    }

    private boolean waitsForLand(final double since) {
        return !isDrawn(since) && second < LOOK_WAIT && looked + second < (brief ? BRIEF_LOOKS_WAIT : LOOKS_WAIT);
    }

    private void next(final Stage s) {
        same = 0;
        quiet = 0;
        stage = s;
        second = 0;
        pictures = 0;
    }

    /** How long the words on the painting take to go, before it melts. After a world there are hardly any. */
    private double wordsGo() {
        return brief ? BRIEF_WORDS_GO : WORDS_GO;
    }

    /** So many chunks around the player, to each side. */
    private boolean isThere(final int n) {
        final int x = minecraft.player.chunkPosition().x, z = minecraft.player.chunkPosition().z;
        for (int i = -n; i < n; i++) for (int k = -n; k < n; k++) if (!level.getChunkSource().hasChunk(x + i, z + k)) return false;
        return true;
    }

    private void see(final double at) {
        final LocalPlayer p = minecraft.player;
        final double wide = minecraft.getWindow().getWidth(), high = minecraft.getWindow().getHeight();
        final Way.Eye own = new Way.Eye(p.getX(), p.getEyeY(), p.getZ(), p.getYRot(), p.getXRot());
        View.set(way.at(at, brief ? Double.NaN : Backdrop.get().pitch(wide, high), own), Backdrop.get().field(wide, high), brief ? 1 : way.passed(at));
    }

    // ---------------------------------------------------------------- the picture

    /** How much there is already of the dark border that the game draws round its picture, 0 to 1. The painting has none. */
    double border() {
        return switch (stage) {
            case FLIGHT -> way.passed(second);
            case SKIPPED -> 1;
            default -> 0;
        };
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        if (stage == Stage.SKIPPED) {
            last.over(g, 1 - second / SKIP);
            return;
        }
        if (stage != Stage.FLIGHT) {
            waking.paint(g, width, height);
            return;
        }
        final double seen = way.seen(second);
        if (seen < 1) {
            if (seen > 0) real.keep(g);
            waking.paint(g, width, height, false, Math.clamp(1 - (second + way.melts() + wordsGo()) / wordsGo(), 0, 1));
            real.over(g, seen);
        }
        // the picture has its own as long as it is there
        final double haze = brief ? 0 : seen * Math.clamp(1 - second / HAZE_GOES, 0, 1);
        if (haze > 0) Backdrop.get().haze(g, haze);
    }

    @Override
    public void renderBackground(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
    }

    // ---------------------------------------------------------------- its end

    private void end() {
        LOG.info("Wicket: the player is in the hall. The land took {} ms, the unseen way {} ms; then {} pictures in {} s, the longest {} ms, {} of them over 100 ms",
                (land - begun) / 1_000_000, (ready - land) / 1_000_000, flown, Math.round((Util.getNanos() - ready) / 1e8) / 10.0, longest / 1_000_000, halts);
        onClose();
    }

    /** Any key and any button. The keys of the row above stay what they are: a picture of the screen can be taken. */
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

    @Override
    public void onClose() {
        super.onClose();
        if (Air.isHere()) Words.greet();
    }

    private void skip() {
        if (stage == Stage.LAND) hurried = true;
        else leave();
    }

    private void leave() {
        if (stage == Stage.SKIPPED) return;
        LOG.info("Wicket: the flight is skipped at {}, second {}", stage, Math.round(second * 10) / 10.0);
        last.keep();
        View.free();
        settle();
        next(Stage.SKIPPED);
    }

    /** The gate stands in the land again, and is drawn in the same place until that is built. */
    private static void settle() {
        if (leaves == null || leavesUntil != 0) return;
        leaves.putBack();
        leavesUntil = Util.getNanos() + (long) (SETTLED * 1e9);
    }

    @Override
    protected void init() {
        // it moves nothing here
        cursor(CURSOR_HIDDEN);
    }

    private void cursor(final int kind) {
        InputConstants.grabOrReleaseMouse(minecraft.getWindow().getWindow(), kind, minecraft.getWindow().getScreenWidth() / 2.0, minecraft.getWindow().getScreenHeight() / 2.0);
    }

    /** Also when another screen takes this one's place, or the line to the castle breaks. */
    @Override
    public void removed() {
        View.free();
        settle();
        real.free();
        last.free();
        cursor(InputConstants.CURSOR_NORMAL);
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
