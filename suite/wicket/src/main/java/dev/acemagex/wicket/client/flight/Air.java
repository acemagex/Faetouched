package dev.acemagex.wicket.client.flight;

import dev.acemagex.wicket.flight.Plan;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * How the castle's land is seen, whatever the player's settings are for a world: all of it, and in the colours of the picture's
 * night. A shader pack makes an air of its own and doesn't ask for these colours. The world beyond the doorway keeps its own.
 *
 * <p>A castle that says what its sky is like ({@link Plan.Sky}) has it in the world where it is built on too: there its builder sees
 * it as its guests will.
 */
public final class Air {

    /** In chunks: from the eye of the picture to the hills behind the castle. There is nothing behind them, so it costs no more than they do. */
    private static final int RANGE = 25;
    /** Where the haze begins and where nothing would be left, in blocks: the moon stands in it, and is still clear. */
    private static final float NEAR = 170, FAR = 900;
    /** The horizon of Wicket's own picture. */
    private static final int MIST = 0x3C3C76;

    private static BooleanSupplier inside = () -> false, night = () -> true;
    /** Whether its sky is painted over a shader pack's. Off only for whoever compares the two. */
    private static boolean over = true;
    /** The castle the player has come into, and the one they build on. Told by a server's thread too. */
    private static volatile Seen guest, builder;
    /** The castle's land as the game's own thread has last seen it. Weakly held: once the castle is left, nobody else holds it. */
    private static volatile WeakReference<Level> lands = new WeakReference<>(null);

    /** @param heaven null without a sky of its own */
    private record Seen(Plan plan, Heaven.Painter painter, Heaven heaven, Vec3 colour) {
    }

    private Air() {
    }

    /**
     * @param castle whether the player stands in it. Not whether they are on the way there or just gone: how far the game draws must be
     *               a world's own from its first picture on, or all of its land is built twice
     * @param own    whether a castle may have a night of its own: the player's choice
     */
    public static void listen(final BooleanSupplier castle, final BooleanSupplier own) {
        inside = castle;
        night = own;
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, e -> {
            final Seen seen = seen(Minecraft.getInstance().level);
            if (seen == null && !isHere() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
            final int mist = mist(seen);
            e.setRed((mist >> 16 & 255) / 255F);
            e.setGreen((mist >> 8 & 255) / 255F);
            e.setBlue((mist & 255) / 255F);
        });
        // before all else that is drawn on the finished picture
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderLevelStageEvent.class, e -> {
            if (!over || e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
            final Seen seen = seen(Minecraft.getInstance().level);
            if (hasNight(seen)) seen.heaven.over(e.getModelViewMatrix(), e.getProjectionMatrix(), e.getCamera());
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, e -> {
            // the sky's own stays: it runs from the horizon's colour up into the dark
            if (!isHere() && seen(Minecraft.getInstance().level) == null || e.getType() != FogType.NONE || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
            e.setNearPlaneDistance(NEAR);
            e.setFarPlaneDistance(FAR);
            // only a cancelled one counts
            e.setCanceled(true);
        });
    }

    /**
     * @param castle  the one that the player has come into; null if it doesn't say what it is like
     * @param painter null without a picture to paint a sky from: then it has the game's
     */
    public static void enter(final Plan castle, final Heaven.Painter painter) {
        guest = castle == null ? null : seen(castle, painter);
    }

    /** The castle that stands in the world of this game, where somebody builds on it. Without a sky of its own that world looks as any other. */
    public static void build(final Plan castle, final Heaven.Painter painter) {
        builder = castle.sky() == null || painter == null ? null : seen(castle, painter);
    }

    /** That world is closed. */
    public static void builtOn() {
        builder = null;
    }

    /** Another sky over the castle that is seen, for whoever looks for the right one. */
    public static void tryOut(final Plan.Sky sky) {
        final Seen b = builder;
        if (b == null) guest = under(guest, sky);
        else builder = under(b, sky);
    }

    /** The same with a shader pack's own sky, or with the castle's over it again. */
    public static void tryOver(final boolean itsOwn) {
        over = itsOwn;
    }

    private static Seen under(final Seen s, final Plan.Sky sky) {
        final Plan p = s.plan;
        return seen(new Plan(p.reach(), p.arrives(), p.roam(), p.deep(), p.moon(), sky, p.gate(), p.full(), p.brief(), p.mods()), s.painter);
    }

    private static Seen seen(final Plan castle, final Heaven.Painter painter) {
        final Plan.Sky s = castle.sky();
        return s == null || painter == null ? new Seen(castle, painter, null, null) : new Seen(castle, painter, new Heaven(s, painter), Vec3.fromRGB24(s.colour()));
    }

    /**
     * What is drawn or asked for just now is the castle, also where it is looked into from a world: with another distance or another
     * air the game would build all of its land anew.
     */
    public static boolean isHere() {
        return inside.getAsBoolean();
    }

    /** How far the game draws, in chunks, if its own answer is {@code own}. */
    public static int range(final int own) {
        return isHere() ? RANGE : own;
    }

    /** The castle that is seen in this land, as its guest or as its builder, or null. */
    private static Seen seen(final Level land) {
        final Seen g = guest, b = builder;
        if (g != null && isTheCastles(land)) return g;
        return b != null && night.getAsBoolean() && land != null && land.dimension() == Level.OVERWORLD && Minecraft.getInstance().hasSingleplayerServer() ? b : null;
    }

    /**
     * With a world beside the castle both are built at once, and whoever builds asks for each face, on a thread of its own: so that one
     * takes no lock and goes by the land alone. By the player it would shade the Nether behind the door as the castle.
     */
    private static boolean isTheCastles(final Level land) {
        final Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) return land != null && land == lands.get();
        if (land == null || land != mc.level || !isHere()) return false;
        if (land != lands.get()) lands = new WeakReference<>(land);
        return true;
    }

    private static boolean hasNight(final Seen s) {
        return s != null && s.heaven != null && night.getAsBoolean();
    }

    /** The plan of the castle that is seen just now, or null. */
    public static Plan castle() {
        final Seen s = seen(Minecraft.getInstance().level);
        return s == null ? null : s.plan;
    }

    /** The colour in which all far things and all mist end. */
    public static int mist() {
        return mist(seen(Minecraft.getInstance().level));
    }

    private static int mist(final Seen s) {
        return hasNight(s) ? s.plan.sky().mist() : MIST;
    }

    /** For the hook: null leaves this land its own. */
    public static DimensionSpecialEffects heaven(final Level land) {
        final Seen s = seen(land);
        return hasNight(s) ? s.heaven : null;
    }

    /** For the hook: whether the plates behind the names in this land must be laid on again. */
    public static boolean keepsPlates(final Level land) {
        final Seen s = over ? seen(land) : null;
        return hasNight(s) && s.heaven.keepsPlates();
    }

    /** For the hook: a name is about to be drawn there, so many of its own units wide. */
    public static void plate(final Matrix4f at, final int wide) {
        Plates.keep(at, wide, (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.25F) * 255) << 24);
    }

    /** For the hook: the colour of the night over the castle, or null. A shader pack makes its haze of it. */
    public static Vec3 colour(final Level land) {
        final Seen s = seen(land);
        return hasNight(s) ? s.colour : null;
    }

    /** For the hook: the least light that a shader pack shall give, 0 to 1. */
    public static double light(final Level land) {
        final Seen s = seen(land);
        return hasNight(s) ? s.plan.sky().light() : 0;
    }
}
