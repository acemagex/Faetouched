package dev.acemagex.stint.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.stint.net.Payloads;
import dev.acemagex.stint.table.TracingTables;
import dev.acemagex.stint.table.Way;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The keys at a tracing table (0.31.0, docs/tracing-table.md): four that turn the piece as its arrows do, and one for a closer look: the world
 * larger ({@link Closer}) and seen from {@link Above}. Client thread only.
 */
final class TableInput {

    private static final String CATEGORY = "key.categories.stint.table";

    /** Active only at a piece on a table and with no screen open, so these keys are free for anything else. */
    private static final IKeyConflictContext AT_TABLE = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            return TableClient.INSTANCE.subject().isPresent() && Minecraft.getInstance().screen == null;
        }

        /** With the game's own keys too, so that sneak or sprint held beside one of these does not stop it. */
        @Override
        public boolean conflicts(final IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    };

    /** Below {@link #AT_TABLE}, never above it: making this makes the keys, which would take a context not yet there. */
    static final TableInput INSTANCE = new TableInput();

    private final Map<Way, KeyMapping> turns = new EnumMap<>(Map.of(Way.LEFT, key(Way.LEFT, InputConstants.KEY_LEFT), Way.RIGHT, key(Way.RIGHT, InputConstants.KEY_RIGHT),
            Way.UP, key(Way.UP, InputConstants.KEY_UP), Way.DOWN, key(Way.DOWN, InputConstants.KEY_DOWN)));
    private final KeyMapping closer = new KeyMapping("key.stint.table.closer", AT_TABLE, InputConstants.Type.KEYSYM, InputConstants.KEY_M, CATEGORY);
    private final Closer look = new Closer();
    private final Above above = new Above((eye, along) -> TableClient.INSTANCE.meets(eye, along));

    private TableInput() {
    }

    private static KeyMapping key(final Way way, final int code) {
        return new KeyMapping("key.stint.table." + way.name().toLowerCase(Locale.ROOT), AT_TABLE, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static void register(final IEventBus modBus) {
        final TableInput in = INSTANCE;
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            in.turns.values().forEach(e::register);
            e.register(in.closer);
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            if (e.getAction() == InputConstants.PRESS) in.pressed(InputConstants.getKey(e.getKey(), e.getScanCode()));
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Post.class, e -> {
            if (e.getAction() == InputConstants.PRESS) in.pressed(InputConstants.Type.MOUSE.getOrCreate(e.getButton()));
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, InputEvent.MouseScrollingEvent.class, in::scroll);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, in.look::fov);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, in.above::place);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, in.above::angles);
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, in.above::hand);
        NeoForge.EVENT_BUS.addListener(CalculatePlayerTurnEvent.class, in.look::turn);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> in.look.off());
    }

    /** Whether the player looks closer at a piece now. */
    boolean closer() {
        return look.on();
    }

    Component closerKey() {
        return closer.getTranslatedKeyMessage();
    }

    void tick() {
        if (TableClient.INSTANCE.subject().isEmpty()) look.off();
        // the presses were taken as they came: a mapping counts a held key's repeats too, about 30 a second
        turns.values().forEach(TableInput::drain);
        drain(closer);
    }

    private static void drain(final KeyMapping key) {
        while (key.consumeClick()) { }
    }

    private void pressed(final InputConstants.Key with) {
        final BlockPos at = TableClient.INSTANCE.subject().orElse(null);
        final Player player = Minecraft.getInstance().player;
        if (at == null || player == null) return;
        turns.forEach((way, key) -> {
            if (key.isActiveAndMatches(with)) PacketDistributor.sendToServer(new Payloads.TableTurn(at, way.from(TracingTables.from(player, at))));
        });
        if (!closer.isActiveAndMatches(with)) return;
        look.toggle();
        WordsConfig.closerKnown();
    }

    void frame() {
        look.frame(true);
        above.frame(look.on());
    }

    private void scroll(final InputEvent.MouseScrollingEvent e) {
        if (!look.on() || Minecraft.getInstance().screen != null || e.getScrollDeltaY() == 0) return;
        look.step(e.getScrollDeltaY() > 0 ? 1 : -1);
        e.setCanceled(true);
    }
}
