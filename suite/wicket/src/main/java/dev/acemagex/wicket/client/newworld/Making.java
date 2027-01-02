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
    /** Whether a map has the game's data read for itself. Many mods keep what was read last, so nothing else may begin before that is over. */
    private final BooleanSupplier busy;
    private Stage stage = Stage.NOTHING;
    private @Nullable Reading reading;
    private @Nullable CreateWorldScreen page;
    private @Nullable Runnable after;
    /** The world is to be made, as soon as nothing is read any more. */
    private boolean wanted;
    /** The player went on to the game's own page. */
    private boolean shown;
    private long since;

    public Making(final BooleanSupplier alone, final BooleanSupplier busy) {
        this.alone = alone;
        this.busy = busy;
    }

    /** The game is making the world, and none of its pages is wanted for it. So it stays until that is done, also over a question of the game's. */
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

    /** Whether something waits for the reading to end: what came with {@link #letGo}, or the new world itself. */
    public boolean holdsUp() {
        return after != null || wanted;
    }

    /** Whether the new world itself waits for that. */
    public boolean isWanted() {
        return wanted;
    }

    /** Whether anything must be let go before a world is opened in another way. */
    public boolean holds() {
        return page != null || after != null || !free();
    }

    /** Whether the page behind all this may come up now: the player asked for it, or the game does, after a "no" to its question. */
    public boolean mayBeSeen() {
        return shown || unseen;
    }

    private boolean free() {
        return reading == null && !busy.getAsBoolean();
    }

    /** The player wants a new world. Whatever waited behind the door has been given up already. */
    public void begin() {
        after = null;
        wanted = false;
        unseen = false;
        if (page != null) stage = Stage.READY;
        else if (reading != null) stage = Stage.READING;
        else {
            stage = Stage.CLOSING;
            since = System.nanoTime();
        }
    }

    /** Before each picture. */
    public void step(final Minecraft mc) {
        if (page != null && !shown && mc.screen == page) {
            // "no" to a question that the game has about it leads to that page too
            shown = true;
            unseen = false;
            fill(page);
        }
        // it is made, and opens like any other; or the game's page was closed, which throws away what was picked there
        if (page != null && (!alone.getAsBoolean() || shown && mc.screen == null)) forget();
        if (wanted && mc.screen == null && free()) press();
        if (stage == Stage.CLOSING && alone.getAsBoolean() && free()) {
            LOG.info("Wicket: the data for a new world is being read, {} ms after it was asked for", sinceMs());
            stage = Stage.READING;
            reading = new Reading(mc);
        }
        if (reading != null) {
            reading.step();
            if (reading.done()) read(mc, reading);
        }
        if (after != null && free()) {
            final Runnable then = after;
            after = null;
            then.run();
        }
    }

    private void read(final Minecraft mc, final Reading r) {
        reading = null;
        // something else is wanted by now
        if (after != null) return;
        if (!alone.getAsBoolean()) {
            LOG.warn("Wicket: a world was opened while the data for a new one was read, so that is given up");
            stage = Stage.NOTHING;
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
        after = null;
        wanted = false;
        unseen = false;
        // other mods tidy up as the page is closed
        if (p != null && Minecraft.getInstance().screen == null) p.onClose();
        if (free()) then.run();
        else after = then;
    }

    /** The world is made, or the castle is over. */
    public void forget() {
        stage = Stage.NOTHING;
        page = null;
        shown = false;
        unseen = false;
        wanted = false;
        if (reading != null) reading.giveUp();
        reading = null;
        after = null;
    }

    /** Makes the world, as soon as no map has anything read any more. The game may still put a question on the screen first. */
    public void make() {
        if (page == null || stage != Stage.READY) return;
        wanted = true;
        if (free()) press();
    }

    private void press() {
        wanted = false;
        unseen = true;
        try {
            ((CreateWorldScreenInvoker) page).wicket$make();
        } catch (final Throwable t) {
            failed(t);
        }
    }

    /**
     * The game's own page with what is picked so far, for all that is not in the wheel. Going back from it leads to the wheel.
     *
     * @return false if the game can't open it either
     */
    public boolean show(final Minecraft mc) {
        if (page == null) {
            try {
                CreateWorldScreen.openFresh(mc, null);
                stage = Stage.NOTHING;
                return true;
            } catch (final RuntimeException e) {
                LOG.error("Wicket: the game can't open its own page for a new world either", e);
                mc.setScreen(null);
                return false;
            }
        }
        shown = true;
        fill(page);
        mc.setScreen(page);
        return true;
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
        wanted = false;
        unseen = false;
        stage = Stage.FAILED;
    }

    private long sinceMs() {
        return (System.nanoTime() - since) / 1_000_000;
    }
}
