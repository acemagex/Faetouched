package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.client.door.Beside;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.door.Choosing;
import dev.acemagex.wicket.client.door.Leaving;
import dev.acemagex.wicket.client.door.Sessions;
import dev.acemagex.wicket.client.doorway.Doorstep;
import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Memory;
import dev.acemagex.wicket.start.Progress;
import dev.acemagex.wicket.start.Terms;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/**
 * Wicket on a player's own computer. The game begins in the castle: its server starts while the game is still loading, and
 * whatever would open the title opens the castle instead. The ordinary title is there only when there is no castle, and says
 * why, or when the player asked for it with Escape. With the switch off none of this does more than read that switch.
 */
@Mod(value = Wicket.MOD_ID, dist = Dist.CLIENT)
public final class WicketClient {

    private static final Logger LOG = LogUtils.getLogger();
    /** A first start has everything to copy and may meet a slow disk. */
    private static final long LONGEST_START_MS = 5 * 60_000;
    /** How often a resting castle's room is looked at. The first time is late enough for it to have given its memory back. */
    private static final int LOOKS_EVERY_TICKS = 200;

    private final Castle castle = new Castle(LONGEST_START_MS);
    private final Path game = Minecraft.getInstance().gameDirectory.toPath();
    /** The game's own numbers, there as soon as every mod has registered what it has. */
    private CompletableFuture<Numbers.Game> numbers = new CompletableFuture<>();
    /** Looked at once more after loading. */
    private boolean settled;
    /** The first title of this run of the game was opened, and is out of the way. */
    private boolean met;
    /** When the castle was begun last, and how far it is. */
    private long begun;
    private Progress progress;
    /** The page with the terms comes once in a run of the game. */
    private boolean asked;
    private boolean hooked;
    /** This castle has put its guest out once, and they went in again. */
    private boolean knockedAgain;
    /** From the moment the castle can take the player until they are somewhere else. */
    private ServerData visiting;
    /** They have stood in it: from here on the game's own screens are those of another place. */
    private boolean arrived;
    private int restedTicks;
    /** The player asked for the ordinary title. It stays theirs until they press its castle button or have been in a world. */
    private boolean ordinary;
    private final Component gate = Component.translatable("wicket.waking.gate");
    private final List<Component> steps = Arrays.stream(Progress.Step.values()).<Component>map(s -> Component.translatable("wicket.waking." + s.name().toLowerCase(Locale.ROOT))).toList();
    /** The picture of the last way in. */
    private WakingScreen waking;
    private final LastSight lastSight = new LastSight();
    /** What breaks off the way in, on the screen that is hidden behind Wicket's. */
    private Button cancel;

    public WicketClient(final IEventBus modBus, final ModContainer container) {
        // of this kind it is read here and now, which the early start needs. The file keeps the name it always had
        container.registerConfig(ModConfig.Type.STARTUP, WicketConfig.SPEC, "wicket-client.toml");
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // while it stands behind a world the player has that one's hearts and hands
        new Bare(modBus, () -> visiting != null && !Beside.staysBehind());
        // before the doorway listens: both do it first of all, and the door's picture is drawn from where the eye is set here
        Arrival.listen(this::inside);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ScreenEvent.Opening.class, this::opening);
        // last, so that the buttons of other mods are there already
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Init.Post.class, e -> {
            if (e.getScreen() instanceof TitleScreen t) title(t, e);
            cancel = null;
            if (!onTheWayIn(e.getScreen())) return;
            for (final GuiEventListener l : List.copyOf(e.getListenersList())) {
                if (l instanceof Button b) cancel = b;
                e.removeListener(l);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ScreenEvent.Render.Pre.class, e -> {
            if (onTheWayIn(e.getScreen())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Render.Post.class, e -> {
            if (onTheWayIn(e.getScreen())) waking.paint(e.getGuiGraphics(), e.getScreen().width, e.getScreen().height, cancel != null);
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.KeyPressed.Pre.class, e -> {
            if (e.getKeyCode() != InputConstants.KEY_ESCAPE || !onTheWayIn(e.getScreen()) || cancel == null) return;
            e.setCanceled(true);
            ordinary = true;
            cancel.onPress();
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            // should another mod keep the pause menu from opening. A screen that Escape closes keeps the key to itself
            if (e.getKey() == InputConstants.KEY_ESCAPE && e.getAction() == InputConstants.PRESS && inside() && Minecraft.getInstance().screen == null) Minecraft.getInstance().setScreen(new CastleMenu());
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        // a frame and not a tick: some frames have no tick before them
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (met || !WicketConfig.on() || !(Minecraft.getInstance().screen instanceof TitleScreen)) return;
            met = true;
            Minecraft.getInstance().setScreen(new TitleScreen());
        });
        // whatever world it is, the castle rests or ends. A server that a mod only draws with is none. One that opens beside it comes to the next listener when the player goes there
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> {
            if (!Sessions.isBeside(e.getServer()) && !Sessions.standsIn(e.getServer())) left(Memory.aWorldTakesMb());
        });
        // the game's own way into a world expects nobody to be on a server: the line would stay open until the castle is ended, and
        // its end be noted as a fault, with a report in the game's folder each time
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            if (visiting != null && !Beside.staysBehind() && e.getConnection() != null && !e.getConnection().isMemoryConnection()) e.getConnection().disconnect(Component.translatable("multiplayer.status.quitting"));
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            if (visiting != null && Minecraft.getInstance().getCurrentServer() == visiting) return;
            ordinary = false;
            // it waits behind its door, and is told of when that goes
            if (Beside.staysBehind()) return;
            visiting = null;
            left(0);
        });
        Beside.whenTheCastleGoes(() -> {
            visiting = null;
            left(0);
        });
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, e -> castle.end());
        final Beyond beyond = Beside.listen(modBus, this::inside);
        Works.listen(beyond, castle::end);
        // it must stand already: a world is left faster than a castle is built
        Leaving.listen(() -> WicketConfig.on() && !ordinary && castle.rests(), lastSight);
        Choosing.rushesBy(Passage::in);
        Leaving.leadsBy(Passage::out);
        // without a doorway that shows it no world opens beside the castle, and each opens as it always did
        if (WicketConfig.on() && Doorstep.listen(modBus, beyond)) Beside.openFromNowOn(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, e -> {
            if (!WicketConfig.on()) return;
            try {
                numbers.complete(Numbers.ofTheGame());
            } catch (final RuntimeException x) {
                numbers.completeExceptionally(x);
            }
        });
        // The earliest moment at which all is known that the castle's server is made of: the player's mods, the switch and
        // the yes to the terms. The game has most of its memory yet to take, so with little room it waits for the title
        if (WicketConfig.on() && Terms.accepted(Folder.of(game))) {
            final long free = Memory.freeMb(), wanted = Memory.toComeMb() + WicketConfig.FREE_MB.get();
            if (free >= wanted) begin();
            LOG.info("Wicket: {} MB are free and an early start wants {}, so the castle starts {}", free, wanted, free >= wanted ? "now" : "once the game is loaded");
        }
    }

    /** The page to make a new world, or the one before it that says the data is being read. */
    private static boolean makesAWorld(final Screen s) {
        return s instanceof CreateWorldScreen || s instanceof GenericMessageScreen && s.getTitle().getContents() instanceof TranslatableContents t && t.getKey().equals("createWorld.preparing");
    }

    private void opening(final ScreenEvent.Opening e) {
        final Screen next = e.getNewScreen();
        if (makesAWorld(next) && inside()) Beside.giveUpNow();
        if (visiting != null && !Beside.staysBehind()) {
            if (next instanceof PauseScreen && inside()) {
                e.setNewScreen(new CastleMenu());
                return;
            }
            if (next instanceof DisconnectedScreen) {
                visiting = null;
                Leaving.giveUp();
                if (castle.rests() || castle.state() == Castle.State.NONE) {
                    // it stood once: a new one is worth the wait, and that one may fail with a reason
                    LOG.warn("Wicket: the castle that had rested didn't let the player in, so it starts anew");
                    castle.end();
                    final Screen again = insteadOfTheTitle();
                    e.setNewScreen(again == null ? new TitleScreen() : again);
                    return;
                }
                // a server's first guest can be put out over a mod's packet that came before its server half listened (Do a
                // Barrel Roll under Forgified Fabric API); whoever comes after them never is
                if (castle.state() == Castle.State.STANDS && !knockedAgain) {
                    knockedAgain = true;
                    LOG.warn("Wicket: the castle put the player out, so they knock once more: {}", next.getNarrationMessage().getString());
                    final Screen again = insteadOfTheTitle();
                    e.setNewScreen(again == null ? new TitleScreen() : again);
                    return;
                }
                if (castle.state() != Castle.State.FAILED) castle.refuse(Castle.Why.NOT_ENTERED);
                LOG.warn("Wicket: the way to the castle is gone: {}", castle.why());
                e.setNewScreen(new TitleScreen());
                return;
            }
        }
        if (!(next instanceof TitleScreen)) return;
        visiting = null;
        // Some mods do a part of their own start with the first title (Cupboard, Fzzy Config, Twilight Forest, Iris), and KubeJS
        // may put its page of errors there. So that one is opened and set up, and gone before a frame is drawn
        if (WicketConfig.on() && !met) return;
        final Screen ours = insteadOfTheTitle();
        if (ours != null) e.setNewScreen(ours);
        // a castle that has to start anew takes too long to look at a still picture meanwhile
        if (!(ours instanceof WakingScreen) || !castle.rests() && castle.state() != Castle.State.STANDS) Leaving.giveUp();
    }

    /** Null where the ordinary title has its place: without a castle, or because the player wants it. */
    private Screen insteadOfTheTitle() {
        if (!WicketConfig.on()) {
            castle.end();
            return null;
        }
        if (!settled) settle();
        if (ordinary) return null;
        // these two may have changed since
        if (castle.why() == Castle.Why.MEMORY || castle.why() == Castle.Why.TERMS) castle.end();
        if (castle.state() == Castle.State.NONE) {
            if (Memory.freeMb() < WicketConfig.FREE_MB.get()) {
                castle.refuse(Castle.Why.MEMORY);
            } else if (Terms.accepted(Folder.of(game))) {
                begin();
            } else if (asked) {
                castle.refuse(Castle.Why.TERMS);
            } else {
                asked = true;
                return new TermsScreen(this::accept, WicketConfig::off);
            }
        }
        if (castle.state() == Castle.State.FAILED) return null;
        waking = new WakingScreen(() -> progress.at(Util.getMillis()), () -> visiting == null ? steps.get(progress.step().ordinal()) : gate, () -> {
            ordinary = true;
            Minecraft.getInstance().setScreen(new TitleScreen());
        });
        return waking;
    }

    /** What a mod registered after all others would be missing in the castle, and it could not stand. */
    private void settle() {
        settled = true;
        final Numbers.Game now = Numbers.ofTheGame();
        // with the switch turned on only now, nobody has asked for them yet
        numbers.complete(now);
        if (!numbers.isCompletedExceptionally() && now.equals(numbers.join())) return;
        if (castle.state() != Castle.State.NONE) {
            LOG.warn("Wicket: the game's numbers have changed since the castle was begun, so it starts once more");
            castle.end();
        }
        numbers = CompletableFuture.completedFuture(now);
    }

    private void accept() {
        try {
            Terms.accept(Folder.of(game));
        } catch (final IOException x) {
            LOG.error("Wicket: the player's yes could not be written down", x);
            castle.refuse(Castle.Why.NOT_STARTED);
        }
    }

    /** The ordinary title: the button that leads to the castle, or tries again when there is none, with the line that says why. */
    private void title(final TitleScreen t, final ScreenEvent.Init.Post e) {
        final Castle.Why why = castle.why();
        if (!WicketConfig.on() || why == null && !ordinary) return;
        final int top = t.height / 4 + 32, wide = Math.min(100, t.width / 2 - 108);
        final Button to = Button.builder(Component.translatable(why == null ? "wicket.button.to" : "wicket.button.again"), b -> {
            if (castle.state() == Castle.State.FAILED) castle.end();
            asked = false;
            ordinary = false;
            Minecraft.getInstance().setScreen(new TitleScreen());
        }).size(wide, 20).build();
        place(to, t, top, wide, e.getListenersList());
        e.addListener(to);
        if (why == null) return;
        to.setTooltip(Tooltip.create(Component.translatable("wicket.button.again.tip")));
        final Component words = why == Castle.Why.MEMORY ? Component.translatable("wicket.why.memory", gb(Memory.freeMb()), gb(WicketConfig.FREE_MB.get()))
                : Component.translatable("wicket.why." + why.name().toLowerCase(Locale.ROOT));
        final MultiLineTextWidget reason = new MultiLineTextWidget(words, Minecraft.getInstance().font).setMaxWidth(t.width - 20).setCentered(true);
        // between the last row of buttons and "Options": above the rows the title's yellow words run across it
        reason.setPosition((t.width - reason.getWidth()) / 2, top + 95);
        e.addListener(reason);
    }

    /**
     * The first free place beside the title's four rows, from "Singleplayer" down, on the right and then on the left: the rows
     * leave no room below them, and other mods put their buttons there too. With no place free it stays on the first.
     */
    private static void place(final Button button, final TitleScreen t, final int top, final int wide, final List<? extends GuiEventListener> there) {
        for (final int x : new int[] {t.width / 2 + 104, t.width / 2 - 104 - wide}) {
            for (int row = 0; row < 4; row++) {
                button.setPosition(x, top + 24 * row);
                if (there.stream().noneMatch(o -> o instanceof AbstractWidget w && w.visible && w.getX() < button.getRight() && button.getX() < w.getRight() && w.getY() < button.getBottom() && button.getY() < w.getBottom())) return;
            }
        }
        button.setPosition(t.width / 2 + 104, top);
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
        final Server server = new Server(game, numbers);
        progress = server.progress();
        begun = Util.getMillis();
        knockedAgain = false;
        castle.begin(server);
    }

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        // the game's own loading screen lies over the waking one until it has faded away
        if (mc.screen != null && mc.screen == waking && mc.getOverlay() == null) goIn();
        if (visiting == null) {
            // some other page stands where the way into the castle should begin
            if (Leaving.isOn() && mc.screen != waking) Leaving.giveUp();
            look();
            return;
        }
        if (!arrived) {
            arrived = inside() && mc.screen == null;
            if (arrived) {
                castle.visited();
                if (Leaving.isOn()) {
                    Arrival.back();
                    Leaving.arrived();
                } else {
                    Arrival.begin(waking);
                }
            }
        } else if (!inside() && !Beside.staysBehind()) {
            visiting = null;
        }
    }

    /** The player is in a world, or about to be: the castle rests if it may. {@code toCome} is what the game will yet take for that, in MB. */
    private void left(final long toCome) {
        restedTicks = 0;
        final WicketConfig.Keep keep = WicketConfig.KEEP.get();
        final long free = Memory.freeMb();
        if (WicketConfig.on() && (keep == WicketConfig.Keep.ALWAYS || keep == WicketConfig.Keep.AUTOMATIC && Memory.roomForRest(free, toCome)) && castle.rest()) {
            LOG.info("Wicket: the castle rests while the player is away; {} MB are free", free);
            return;
        }
        castle.end();
    }

    private void look() {
        if (!castle.rests() || ++restedTicks % LOOKS_EVERY_TICKS != 0) return;
        final WicketConfig.Keep keep = WicketConfig.KEEP.get();
        final long free = Memory.freeMb();
        if (WicketConfig.on() && (keep == WicketConfig.Keep.ALWAYS || keep == WicketConfig.Keep.AUTOMATIC && Memory.roomForRest(free, 0))) return;
        LOG.info("Wicket: the resting castle ends; {} MB are free", free);
        castle.end();
    }

    private void goIn() {
        final Minecraft mc = Minecraft.getInstance();
        if (castle.state() == Castle.State.STARTING) return;
        if (castle.state() != Castle.State.STANDS) {
            mc.setScreen(new TitleScreen());
            return;
        }
        final String at = "127.0.0.1:" + castle.port();
        LOG.info("Wicket: the player goes in, {} ms after the castle was begun", Util.getMillis() - begun);
        arrived = false;
        visiting = new ServerData(I18n.get("wicket.castle.name"), at, ServerData.Type.OTHER);
        Beside.enter(visiting, () -> ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(at), visiting, false, null));
    }

    /** One of the game's own screens between the waking screen and the castle: Wicket's picture goes on over it. */
    private boolean onTheWayIn(final Screen s) {
        return visiting != null && !arrived && (s instanceof ConnectScreen || s instanceof ReceivingLevelScreen || s instanceof ProgressScreen || s instanceof GenericMessageScreen);
    }

    private boolean inside() {
        final Minecraft mc = Minecraft.getInstance();
        return visiting != null && mc.level != null && mc.getCurrentServer() == visiting;
    }
}
