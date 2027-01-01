package dev.acemagex.wicket.client.newworld;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.client.doorway.Sight;
import dev.acemagex.wicket.client.doorway.mixin.MouseHandlerAccessor;
import dev.acemagex.wicket.doorway.Line;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationThunk;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/**
 * The map of the mod World Preview, taken from the page for a new world that nobody sees and drawn into a picture for the room.
 * The mod hangs a tab of the game's kind on that page, and on the tab a map that is a widget of the game's kind. So all but two
 * names here is the game's own: the tab is chosen as a click would, and the map draws itself, says what lies under the pointer
 * and is dragged as on its page.
 *
 * <p>Its maps are wrong for any land but the first one unless another mod mends it. So there is a map only where a mod vouches
 * for it, see {@link #vouch}.
 */
public final class Land {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String TAB = "com.caeruleusTait.world.preview.client.gui.screens.PreviewTab";
    private static final String MAP = "com.caeruleusTait.world.preview.client.gui.widgets.PreviewDisplay";
    private static final ResourceLocation AT = ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "land");
    /** The picture's side, in its own points. At World Preview's usual scale each of them is four blocks. */
    private static final int SIDE = 384;
    /** So long a picture stays, unless somebody drags the map. */
    private static final long STAYS_NS = 40_000_000;
    private static final int LEFT = 0;
    /** The game's number for smooth points between the picture's own. */
    private static final int SMOOTH = 9729;

    private static boolean vouched;
    private static BooleanSupplier reads = () -> false;

    private final TabNavigationBar bar;
    private final int tab;
    private final AbstractWidget map;
    private final Ear ear = new Ear();
    private @Nullable RenderTarget picture;
    private long painted;
    private boolean dragged, broken;
    private double x, y;
    private float low, high;
    private String name = "";

    private Land(final TabNavigationBar bar, final int tab, final AbstractWidget map) {
        this.bar = bar;
        this.tab = tab;
        this.map = map;
    }

    /**
     * A mod says, for this run of the game, that World Preview's map shows the land that a world of the same seed gets.
     *
     * @param word a {@link BooleanSupplier} that says whether the game's data is being read for a map now. With anything else nobody waits for that.
     */
    public static void vouch(final String by, final Object word) {
        vouched = true;
        if (word instanceof final BooleanSupplier now) reads = now;
        LOG.info("Wicket: {} vouches for World Preview's map, so a new world is seen before it is made", by);
    }

    public static boolean mayBeShown() {
        return vouched;
    }

    /** Whether the game's data is being read for a map, be it one that was put away since. */
    public static boolean reads() {
        return reads.getAsBoolean();
    }

    /** Null if there is none to be shown. */
    public static @Nullable Land of(final CreateWorldScreen page) {
        if (!vouched) return null;
        for (final GuiEventListener e : page.children()) {
            if (!(e instanceof TabNavigationBar bar)) continue;
            for (int i = 0; i < bar.children().size(); i++) {
                if (!(bar.children().get(i) instanceof TabButton b) || !b.tab().getClass().getName().equals(TAB)) continue;
                final AbstractWidget map = map(b.tab());
                if (map != null) return new Land(bar, i, map);
            }
        }
        LOG.warn("Wicket: World Preview's map is not on the page for a new world, so there is none in the castle either");
        return null;
    }

    private static @Nullable AbstractWidget map(final Tab t) {
        final AbstractWidget[] found = {null};
        t.visitChildren(w -> {
            if (w.getClass().getName().equals(MAP)) found[0] = w;
        });
        return found[0];
    }

    /** The land is worked out from now on, and anew after each change on the page. */
    public void start() {
        choose(tab);
    }

    /** Before anything but the seed is changed on the page: each change there would have all of the game's data read anew. */
    public void stop() {
        choose(0);
        if (picture == null) return;
        Minecraft.getInstance().getTextureManager().release(AT);
        picture = null;
    }

    private void choose(final int which) {
        tried(() -> bar.selectTab(which, false));
    }

    private void tried(final Runnable with) {
        try {
            with.run();
        } catch (final RuntimeException | LinkageError e) {
            broken(e);
        }
    }

    /** From the first thing on that went wrong there is no map. */
    public boolean isBroken() {
        return broken;
    }

    private void broken(final Throwable t) {
        broken = true;
        LOG.error("Wicket: World Preview's map can't be shown in the castle", t);
    }

    /** Null while there is no picture yet. */
    public @Nullable ResourceLocation at() {
        return picture == null ? null : AT;
    }

    /** Where in that picture the map's lower and upper edge are, as shares of its height. */
    public float low() {
        return low;
    }

    public float high() {
        return high;
    }

    /** The name of what was looked at when the picture was drawn last, in the player's language. May be empty. */
    public String name() {
        return name;
    }

    /**
     * Draws it anew, if that is due. Before a picture of the game, never in the middle of one.
     *
     * @param right where it is looked at, 0 to 1 from its left edge, or not a number if it isn't
     * @param down  0 to 1 from its upper edge
     */
    public void paint(final Minecraft mc, final double right, final double down) {
        final long now = System.nanoTime();
        if (broken || !dragged && now - painted < STAYS_NS) return;
        if (!(mc.mouseHandler instanceof final MouseHandlerAccessor mouse)) {
            broken(new IllegalStateException("the pointer can't be moved"));
            return;
        }
        painted = now;
        final Window w = mc.getWindow();
        final int scale = Math.max(1, (int) w.getGuiScale()), side = Math.max(1, Math.min(SIDE, Math.min(w.getWidth(), w.getHeight()) - scale) / scale);
        // it draws as for the window, and cuts off by the window's own points. In the corner where those begin both are the picture's too
        final int top = w.getHeight() / scale - side, under = w.getHeight() - (top + side) * scale;
        if (map.getWidth() != side || map.getHeight() != side) map.setSize(side, side);
        map.setPosition(0, top);
        if (picture == null || picture.width != side * scale || picture.height != (side + 1) * scale) picture(mc, side * scale, (side + 1) * scale);
        low = (float) under / picture.height;
        high = (float) (under + side * scale) / picture.height;

        x = right * side;
        y = top + down * side;
        final boolean looked = right >= 0 && right < 1 && down >= 0 && down < 1;
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        final float far = ClientHooks.getGuiFarPlane();
        picture.setClearColor(0, 0, 0, 1);
        picture.clear(Minecraft.ON_OSX);
        picture.bindWrite(false);
        RenderSystem.viewport(0, 0, w.getWidth(), w.getHeight());
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, (float) w.getWidth() / scale, (float) w.getHeight() / scale, 0, 1000, far), VertexSorting.ORTHOGRAPHIC_Z);
        stack.pushMatrix();
        stack.translation(0, 0, 10000 - far);
        RenderSystem.applyModelViewMatrix();
        final Screen before = mc.screen;
        final double mouseX = mc.mouseHandler.xpos(), mouseY = mc.mouseHandler.ypos();
        try {
            ear.said = null;
            if (looked) {
                // it asks the game where the pointer is, and tells the open screen what lies there
                mc.screen = ear;
                mouse.wicket$x(x * w.getScreenWidth() / w.getGuiScaledWidth());
                mouse.wicket$y(y * w.getScreenHeight() / w.getGuiScaledHeight());
            }
            final GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            map.render(g, looked ? (int) x : -1, looked ? (int) y : -1, 0);
            g.flush();
            name = ear.said == null ? "" : Line.name(words(ear.said));
        } catch (final RuntimeException | LinkageError e) {
            broken(e);
        } finally {
            mc.screen = before;
            mouse.wicket$x(mouseX);
            mouse.wicket$y(mouseY);
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            // left on by a map that broke off within its own edges
            RenderSystem.disableScissor();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private void picture(final Minecraft mc, final int wide, final int high) {
        final RenderTarget t = new TextureTarget(wide, high, true, Minecraft.ON_OSX);
        t.setFilterMode(SMOOTH);
        picture = t;
        mc.getTextureManager().register(AT, new Picture(t));
    }

    /** A hand takes hold of it where it was looked at last. */
    public void grab() {
        tried(() -> dragged = map.mouseClicked(x, y, LEFT));
    }

    /** The hand has moved to there; also beyond the edge. */
    public void drag(final double right, final double down) {
        if (!dragged) return;
        final double nowX = right * map.getWidth(), nowY = map.getY() + down * map.getHeight();
        tried(() -> map.mouseDragged(nowX, nowY, LEFT, nowX - x, nowY - y));
        x = nowX;
        y = nowY;
    }

    /** One that was hardly moved was a click, and brings out the biome under it, as on its page. */
    public void letGo() {
        if (dragged) tried(() -> map.mouseReleased(x, y, LEFT));
        dragged = false;
    }

    private static String words(final Tooltip t) {
        final StringBuilder b = new StringBuilder();
        t.updateNarration(new NarrationElementOutput() {
            @Override
            public void add(final NarratedElementType type, final NarrationThunk<?> text) {
                text.getText(b::append);
            }

            @Override
            public NarrationElementOutput nest() {
                return this;
            }
        });
        return b.toString();
    }

    /** Stands where the map looks for the open screen, and hears what it says of the place under the pointer. */
    private static final class Ear extends Screen {

        private @Nullable Tooltip said;

        Ear() {
            super(Component.empty());
        }

        @Override
        public void setTooltipForNextRenderPass(final Tooltip t, final ClientTooltipPositioner where, final boolean over) {
            said = t;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    /** What a render target holds, under a name as any other picture. */
    private static final class Picture extends AbstractTexture {

        private final RenderTarget of;

        Picture(final RenderTarget of) {
            this.of = of;
        }

        @Override
        public int getId() {
            return of.getColorTextureId();
        }

        @Override
        public void setFilter(final boolean smooth, final boolean smaller) {
        }

        @Override
        public void load(final ResourceManager resources) {
        }

        @Override
        public void releaseId() {
        }

        @Override
        public void close() {
            Sight.free(of);
        }
    }
}
