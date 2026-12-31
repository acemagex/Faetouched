package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Memory;
import dev.acemagex.wicket.start.Terms;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Wicket on a player's own computer: when the castle starts and ends, its button on the title, the way in and the way back.
 * With the switch off none of this does more than read that switch when the title opens.
 */
@Mod(value = Wicket.MOD_ID, dist = Dist.CLIENT)
public final class WicketClient {

    private static final Logger LOG = LogUtils.getLogger();
    /** A first start has everything to copy and may meet a slow disk. */
    private static final long LONGEST_START_MS = 5 * 60_000;

    private final Castle castle = new Castle(LONGEST_START_MS);
    private final Path game = Minecraft.getInstance().gameDirectory.toPath();
    /** The page with the terms comes once in a run of the game. */
    private boolean asked;
    private boolean hooked;
    /** From the click on the button until the player is somewhere else. */
    private ServerData visiting;
    private Button button;
    private MultiLineTextWidget reason;
    private Castle.State shown;

    public WicketClient(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, WicketConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        new Bare(modBus, () -> visiting != null);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ScreenEvent.Opening.class, this::opening);
        // last, so that the buttons of other mods are there already
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Init.Post.class, e -> {
            if (e.getScreen() instanceof TitleScreen t) title(t, e);
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            if (button != null) refresh();
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            // a screen that Escape closes keeps the key to itself, so this is Escape with no screen open
            if (e.getKey() == InputConstants.KEY_ESCAPE && e.getAction() == InputConstants.PRESS && inside() && Minecraft.getInstance().screen == null) leave();
        });
        // whatever world it is, the castle's memory is given back
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> castle.end());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            if (visiting != null && Minecraft.getInstance().getCurrentServer() == visiting) return;
            visiting = null;
            castle.end();
        });
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, e -> castle.end());
    }

    private void opening(final ScreenEvent.Opening e) {
        final Screen next = e.getNewScreen();
        if (visiting != null) {
            // losing the window's focus would open it too, and the castle has nothing to pause
            if (next instanceof PauseScreen && inside()) {
                e.setCanceled(true);
                return;
            }
            if (next instanceof DisconnectedScreen) {
                visiting = null;
                if (castle.state() != Castle.State.FAILED) castle.refuse(Castle.Why.NOT_ENTERED);
                LOG.warn("Wicket: the way to the castle is gone: {}", castle.why());
                e.setNewScreen(new TitleScreen());
                return;
            }
        }
        if (!(next instanceof TitleScreen)) {
            button = null;
            return;
        }
        visiting = null;
        if (asked || !WicketConfig.on() || Terms.accepted(Folder.of(game)) || Memory.freeMb() < WicketConfig.FREE_MB.get()) return;
        asked = true;
        e.setNewScreen(new TermsScreen(next, this::accept, WicketConfig::off));
    }

    private void accept() {
        try {
            Terms.accept(Folder.of(game));
        } catch (final IOException x) {
            LOG.error("Wicket: the player's yes could not be written down", x);
            castle.refuse(Castle.Why.NOT_STARTED);
        }
    }

    private void title(final TitleScreen t, final ScreenEvent.Init.Post e) {
        button = null;
        if (!WicketConfig.on()) {
            castle.end();
            return;
        }
        if (castle.state() == Castle.State.NONE) {
            if (Memory.freeMb() < WicketConfig.FREE_MB.get()) castle.refuse(Castle.Why.MEMORY);
            else if (Terms.accepted(Folder.of(game))) begin();
            else return;
        }
        final int top = t.height / 4 + 32, wide = Math.min(100, t.width / 2 - 108);
        button = Button.builder(Component.empty(), b -> pressed()).size(wide, 20).build();
        place(t, top, wide, e.getListenersList());
        reason = new MultiLineTextWidget(Component.empty(), Minecraft.getInstance().font).setMaxWidth(t.width - 20).setCentered(true);
        // between the last row of buttons and "Options": above the rows the title's yellow words run across it
        reason.setY(top + 95);
        shown = null;
        refresh();
        e.addListener(button);
        e.addListener(reason);
    }

    /**
     * The first free place beside the title's four rows, from "Singleplayer" down, on the right and then on the left: the rows
     * leave no room below them, and other mods put their buttons there too. With no place free it stays on the first.
     */
    private void place(final TitleScreen t, final int top, final int wide, final List<? extends GuiEventListener> there) {
        for (final int x : new int[] {t.width / 2 + 104, t.width / 2 - 104 - wide}) {
            for (int row = 0; row < 4; row++) {
                button.setPosition(x, top + 24 * row);
                if (there.stream().noneMatch(o -> o instanceof AbstractWidget w && w.visible && w.getX() < button.getRight() && button.getX() < w.getRight() && w.getY() < button.getBottom() && button.getY() < w.getBottom())) return;
            }
        }
        button.setPosition(t.width / 2 + 104, top);
    }

    private void refresh() {
        final Castle.State now = castle.state();
        if (now == shown) return;
        shown = now;
        button.active = now == Castle.State.STANDS || now == Castle.State.FAILED;
        button.setMessage(Component.translatable("wicket.button." + now.name().toLowerCase(Locale.ROOT)));
        final Castle.Why why = castle.why();
        if (why == null) reason.setMessage(Component.empty());
        else if (why == Castle.Why.MEMORY) reason.setMessage(Component.translatable("wicket.why.memory", gb(Memory.freeMb()), gb(WicketConfig.FREE_MB.get())));
        else reason.setMessage(Component.translatable("wicket.why." + why.name().toLowerCase(Locale.ROOT)));
        reason.setX((Minecraft.getInstance().getWindow().getGuiScaledWidth() - reason.getWidth()) / 2);
        button.setTooltip(why == null ? null : Tooltip.create(Component.translatable("wicket.button.failed.tip")));
    }

    private static String gb(final long mb) {
        return String.format(Locale.ROOT, "%.1f", mb / 1024.0);
    }

    private void begin() {
        if (!hooked) {
            hooked = true;
            // the game's own farewell doesn't come with every end; one by force is seen by the castle itself
            Runtime.getRuntime().addShutdownHook(new Thread(castle::end, "Wicket: ends the castle"));
        }
        castle.begin(new Server(game));
    }

    private void pressed() {
        if (castle.state() == Castle.State.FAILED) {
            // once more, by the player's own wish: a new title looks at the memory again
            castle.end();
            // and asks again, should the yes be what is missing
            asked = false;
            Minecraft.getInstance().setScreen(new TitleScreen());
        } else if (castle.state() == Castle.State.STANDS) {
            final String at = "127.0.0.1:" + castle.port();
            visiting = new ServerData(I18n.get("wicket.castle.name"), at, ServerData.Type.OTHER);
            ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), ServerAddress.parseString(at), visiting, false, null);
        }
    }

    private boolean inside() {
        final Minecraft mc = Minecraft.getInstance();
        return visiting != null && mc.level != null && mc.getCurrentServer() == visiting;
    }

    /** Back to the title. The castle goes on standing, so its button is lit at once. */
    private void leave() {
        final Minecraft mc = Minecraft.getInstance();
        visiting = null;
        mc.level.disconnect();
        mc.disconnect();
        mc.setScreen(new TitleScreen());
    }
}
