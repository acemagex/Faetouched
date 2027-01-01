package dev.acemagex.wicket.client.newworld;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.doorway.mixin.CreateWorldScreenInvoker;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * A world in the making. Behind it stands the game's own page for a new world, with everything on it and never shown: what the
 * player picks is written into that page, and its own button makes the world. Other mods hang on this page and on what its
 * button calls (the usual difficulty, their settings, their marks for a new world), and all of them go on working.
 * Making the world without the page would be shorter, and would leave them out without a word.
 */
public final class Making {

    public enum Stage {
        NOTHING,
        /** The world that waited behind the door is being saved and closed: {@link Reading} allows none. */
        CLOSING,
        READING,
        READY,
        /** The game's own page is still there to be opened, and says what is wrong. */
        FAILED
    }

    private static final Logger LOG = LogUtils.getLogger();

    private static boolean unseen;

    /** Whether no other world is open or closing. */
    private final BooleanSupplier alone;
    private Stage stage = Stage.NOTHING;
    private @Nullable Reading reading;
    private @Nullable CreateWorldScreen page;
    private @Nullable Runnable after;
    /** The player went on to the game's own page. */
    private boolean shown;
    private long since;

    public Making(final BooleanSupplier alone) {
        this.alone = alone;
    }

    /** The game is making the world, and none of its pages is wanted for it. */
    public static boolean unseen() {
        return unseen;
    }

    public Stage stage() {
        return stage;
    }

    /** What the player has picked so far, as the game keeps it. Only when {@link Stage#READY}. */
    public WorldCreationUiState picked() {
        if (page == null) throw new IllegalStateException("the data is not read yet");
        return page.getUiState();
    }

    /** The game's own page, which nobody sees. Null while there is none. */
    public @Nullable CreateWorldScreen page() {
        return page;
    }

    /** Whether something waits for the reading to end, see {@link #letGo}. */
    public boolean holdsUp() {
        return after != null;
    }

    /** The player wants a new world. Whatever waited behind the door has been given up already. */
    public void begin() {
        after = null;
        if (page != null) stage = Stage.READY;
        else if (reading != null) stage = Stage.READING;
        else {
            stage = Stage.CLOSING;
            since = System.nanoTime();
        }
    }

    /** Before each picture. */
    public void step(final Minecraft mc) {
        // "no" to a question that the game has about it leads to that page too
        if (page != null && mc.screen == page) shown = true;
        // it is made, and opens like any other; or the game's page was closed, which throws away what was picked there
        if (page != null && (!alone.getAsBoolean() || shown && mc.screen == null)) forget();
        if (stage == Stage.CLOSING && alone.getAsBoolean()) {
            LOG.info("Wicket: the data for a new world is being read, {} ms after it was asked for", sinceMs());
            stage = Stage.READING;
            reading = new Reading(mc);
        }
        if (reading == null) return;
        reading.step();
        if (!reading.done()) return;
        final Reading r = reading;
        reading = null;
        final Runnable then = after;
        after = null;
        if (then != null) {
            then.run();
            return;
        }
        try {
            final CreateWorldScreen p = CreateWorldScreenInvoker.wicket$page(mc, null, r.get(), Optional.of(WorldPresets.NORMAL), OptionalLong.empty());
            // gives it the game, and other mods their say, before the player sees what is picked
            p.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            page = p;
            if (stage == Stage.READING) stage = Stage.READY;
            LOG.info("Wicket: a new world can be made, {} ms after it was asked for. The longest wait of one picture was {} ms", sinceMs(), r.longestMs());
        } catch (final Throwable t) {
            failed(t);
        }
    }

    /** The player turned back to the wheel. What was read is kept for the next time, until {@link #letGo}. */
    public void leave() {
        stage = Stage.NOTHING;
    }

    /** Before any other world or server opens: what was read is forgotten, and {@code then} is done once nothing is read any more. */
    public void letGo(final Runnable then) {
        final CreateWorldScreen p = page;
        stage = Stage.NOTHING;
        page = null;
        // other mods tidy up as the page is closed
        if (p != null && Minecraft.getInstance().screen == null) p.onClose();
        if (reading == null) then.run();
        else after = then;
    }

    /** The world is made, or the castle is over. */
    public void forget() {
        stage = Stage.NOTHING;
        page = null;
        shown = false;
        reading = null;
        after = null;
    }

    /** Makes the world. The game may still put a question on the screen first. */
    public void make() {
        if (page == null || stage != Stage.READY) return;
        unseen = true;
        try {
            ((CreateWorldScreenInvoker) page).wicket$make();
        } catch (final Throwable t) {
            failed(t);
        } finally {
            unseen = false;
        }
    }

    /** The game's own page with what is picked so far, for all that is not in the wheel. Going back from it leads to the wheel. */
    public void show(final Minecraft mc) {
        if (page == null) {
            CreateWorldScreen.openFresh(mc, null);
            return;
        }
        shown = true;
        fill(page);
        mc.setScreen(page);
    }

    /** The page writes its two lines once, when it is built, and that was before anything was picked. Its buttons follow by themselves. */
    private static void fill(final CreateWorldScreen page) {
        final String name = page.getUiState().getName(), seed = page.getUiState().getSeed();
        for (final GuiEventListener bar : page.children()) {
            if (!(bar instanceof final TabNavigationBar tabs)) continue;
            for (final GuiEventListener tab : tabs.children()) {
                if (tab instanceof final TabButton b) b.tab().visitChildren(w -> {
                    if (!(w instanceof final EditBox line)) return;
                    if (line.getMessage().equals(Component.translatable("selectWorld.enterName"))) line.setValue(name);
                    else if (line.getMessage().equals(Component.translatable("selectWorld.enterSeed"))) line.setValue(seed);
                });
            }
        }
    }

    private void failed(final Throwable t) {
        LOG.error("Wicket: no new world can be made in the castle, only on the game's own page", t);
        page = null;
        stage = Stage.FAILED;
    }

    private long sinceMs() {
        return (System.nanoTime() - since) / 1_000_000;
    }
}
