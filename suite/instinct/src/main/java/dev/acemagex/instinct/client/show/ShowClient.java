package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.core.show.Choices;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.world.ShowNet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The debug view on a player's own screen (docs/debug-view.md): what they chose to see, whom they pinned, and what the server
 * told of those. It asks the server whenever that changes, and draws what comes. Client thread only.
 */
@Mod(value = Instinct.MOD_ID, dist = Dist.CLIENT)
public final class ShowClient implements ShowNet.Client {
    private static final Logger LOG = LogUtils.getLogger();
    static final KeyMapping PIN = new KeyMapping("key.instinct.show.pin", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.KEY_F7, "key.categories.instinct");
    /** Blocks from which a creature can be pinned. */
    private static final double REACH = 64;
    /** The cosine of how far off the middle of the screen a pinned creature may be to be the one looked at. */
    private static final double LOOKS_AT = 0.995;
    private static final int MAY = 2;
    /** Outlines kept before those that nothing shown goes by are let go of. */
    private static final int SHEETS = 32;
    /** Ticks between two askings for what could not be read. */
    private static final int AGAIN = 100;

    @Nullable private static ShowClient only;

    private final ShowChoice choice = new ShowChoice();
    private final Set<Integer> pins = new LinkedHashSet<>();
    final Map<Integer, Shot> shots = new LinkedHashMap<>();
    private final Map<Integer, Sheet> sheets = new HashMap<>();
    /** The pinned creature whose choices and ranges are shown: the one last looked at or pinned. */
    private int focus = -1;
    @Nullable private ShowNet.Ask sent;
    /** Counts up whenever something told was thrown away, so that it is told again. */
    private int anew;
    private int unread = -AGAIN;
    private int ticks;
    private boolean might;
    private boolean held;
    @Nullable private ClientLevel level;
    final Moment live = new Live();
    final ShowPast past = new ShowPast(this);
    final ShowCost cost = new ShowCost();
    private final ShowLines lines = new ShowLines(this);
    private final ShowText text = new ShowText(this, lines);

    public ShowClient(final IEventBus bus) {
        ShowNet.client = this;
        only = this;
        bus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.register(PIN);
            ShowPast.register(e);
        });
        bus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, "show"), text::render));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            if (e.getAction() == InputConstants.PRESS) past.press(InputConstants.getKey(e.getKey(), e.getScanCode()));
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Post.class, e -> {
            if (e.getAction() == InputConstants.PRESS) past.press(InputConstants.Type.MOUSE.getOrCreate(e.getButton()));
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> lines.frame());
        // before Heddle, which clears the depth at the same stage
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, RenderLevelStageEvent.class, lines::render);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> forget());
    }

    // ---- for the tuning, which draws beside it ----

    /** What is known of the one looked at, in this moment or in the one they look back at. */
    public record Known(int creature, Sheet sheet, Shot shot, boolean stopped) {
        /** What a fact was when it was last read; null for one that is not known. */
        @Nullable
        public Object is(final String fact) {
            final int i = sheet.names().indexOf(fact);
            return i < 0 || shot.values() == null || i >= shot.values().is().size() ? null : shot.values().is().get(i);
        }
    }

    /** The one looked at, if it is of this kind and its choices are shown. */
    @Nullable
    public static Known known(final String kind) {
        final Shot shot = only == null ? null : only.moment().shots().get(only.focus());
        final Sheet sheet = shot == null ? null : only.sheet(shot);
        return sheet == null || !sheet.creature().equals(kind) ? null : new Known(only.focus(), sheet, shot, only.past.stopped() != null);
    }

    /** A line of the panel of choices: whose it is, where its door stands in the tree, or empty, and every name in its conditions. */
    public record Door(String kind, String at, Set<String> names) {
    }

    /** The line of that panel at a place of the screen, if it is a door. */
    @Nullable
    public static Door door(final double x, final double y) {
        final Shot shot = only == null ? null : only.moment().shots().get(only.focus());
        final Sheet sheet = shot == null ? null : only.sheet(shot);
        final Choices.Line line = sheet == null ? null : only.text.line(x, y);
        return line == null || line.at().isEmpty() ? null : new Door(sheet.creature(), line.at(), line.names());
    }

    // ---- what is shown ----

    boolean shows(final Layer layer) {
        return layer.in(choice.layers);
    }

    int layers() {
        return choice.layers;
    }

    /** What is drawn: now, or the tick that they look back at. */
    Moment moment() {
        final Moment then = past.then();
        return then == null ? live : then;
    }

    /** The one looked at, once something is known of it; else -1. */
    int focus() {
        final Moment is = moment();
        return is.shots().containsKey(focus) && is.pinned(focus) ? focus : -1;
    }

    /** The one last looked at, though it may not be there in this tick. */
    int last() {
        return focus;
    }

    private final class Live implements Moment {
        @Override
        public Map<Integer, Shot> shots() {
            return shots;
        }

        @Override
        public boolean pinned(final int creature) {
            return pins.contains(creature);
        }

        @Override
        @Nullable
        public Pose pose(final int creature, final float part) {
            final Entity e = level == null ? null : level.getEntity(creature);
            return e == null ? null : ShowPast.pose(e, part);
        }

        @Override
        public long time() {
            return level == null ? 0 : level.getGameTime();
        }
    }

    @Nullable
    Sheet sheet(final Shot shot) {
        return shot.values() == null ? null : sheets.get(shot.values().sheet());
    }

    private void forget() {
        pins.clear();
        shots.clear();
        sheets.clear();
        past.clear();
        sent = null;
        focus = -1;
        level = null;
        lines.forget();
    }

    // ---- a tick ----

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;
        if (mc.level != level) { // the server has let go of them too
            forget();
            level = mc.level;
        }
        ticks++;
        boolean pressed = false;
        while (PIN.consumeClick()) pressed = true; // a key held down clicks on and on
        if (pressed && !held) key(mc, me);
        held = PIN.isDown();
        final boolean may = me.hasPermissions(MAY);
        if (may && !might) sent = null; // refused before, or never asked
        might = may;
        if (past.keys() && past.stopped() != null && !past.stopped().knows(focus)) focus = past.stopped().last();
        look(me);
        ask(me);
        past.tick(level);
        text.tick();
    }

    private void ask(final LocalPlayer me) {
        final ShowNet.Ask want = new ShowNet.Ask(choice.layers, choice.near, List.copyOf(pins), anew);
        if (want.equals(sent) || nothing(want) && nothing(sent) || !me.hasPermissions(MAY) || !me.connection.hasChannel(want)) return;
        sent = want;
        PacketDistributor.sendToServer(want);
    }

    private static boolean nothing(@Nullable final ShowNet.Ask ask) {
        return ask == null || !ask.near() && ask.pins().isEmpty();
    }

    /** Whichever pinned creature is nearest the middle of the screen, where it stands or where it stood, is the one looked at, and stays it until another is. */
    private void look(final LocalPlayer me) {
        final Moment is = moment();
        double best = LOOKS_AT;
        final Vec3 eye = me.getEyePosition();
        final Vec3 way = me.getLookAngle();
        for (final int id : is == live ? pins : is.shots().keySet()) {
            final Pose p = is.pose(id, 1);
            final double off = p == null ? -1 : new Vec3(p.x(), p.y() + p.high() / 2, p.z()).subtract(eye).normalize().dot(way);
            if (off <= best) continue;
            best = off;
            focus = id;
        }
        if (is == live && !pins.contains(focus)) focus = pins.isEmpty() ? -1 : List.copyOf(pins).get(pins.size() - 1);
    }

    // ---- pinning ----

    private void key(final Minecraft mc, final LocalPlayer me) {
        if (!me.hasPermissions(MAY)) {
            say(Component.translatable("instinct.show.refused"));
            return;
        }
        if (!me.connection.hasChannel(ShowNet.Ask.TYPE)) {
            say(Component.translatable("instinct.show.deaf"));
            return;
        }
        final Entity at = target(mc, me);
        if (at == null) say(Component.translatable("instinct.show.nobody"));
        else pin(at.getId());
    }

    /** The creature under the crosshair; for want of one, one behind something that is shown already. */
    @Nullable
    private Entity target(final Minecraft mc, final LocalPlayer me) {
        final Vec3 from = me.getEyePosition();
        final Vec3 to = from.add(me.getLookAngle().scale(REACH));
        final double free = mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, me)).getLocation().distanceToSqr(from);
        final EntityHitResult seen = hit(me, from, to, free, false);
        final EntityHitResult hit = seen != null ? seen : hit(me, from, to, REACH * REACH, true);
        return hit == null ? null : hit.getEntity();
    }

    @Nullable
    private EntityHitResult hit(final LocalPlayer me, final Vec3 from, final Vec3 to, final double within, final boolean shown) {
        return ProjectileUtil.getEntityHitResult(me, from, to, me.getBoundingBox().inflate(REACH + 2), e -> e instanceof Mob && (!shown || shots.containsKey(e.getId())), within);
    }

    private void pin(final int creature) {
        final Component name = name(creature);
        if (pins.remove(creature)) {
            shots.remove(creature);
            if (pins.isEmpty()) past.clear(); // nobody looks on any more
            say(Component.translatable("instinct.show.let_go", name));
        } else if (pins.size() >= ShowNet.PINS) say(Component.translatable("instinct.show.full", ShowNet.PINS));
        else {
            pins.add(creature);
            shots.remove(creature); // what is known of it as one near is told anew
            anew++;
            if (past.stopped() == null) focus = creature; // else it was not known of then
            say(Component.translatable("instinct.show.pinned", name));
        }
    }

    private Component name(final int creature) {
        final Entity e = level == null ? null : level.getEntity(creature);
        return e == null ? Component.translatable("instinct.show.someone") : e.getName();
    }

    static void say(final Component what) {
        Minecraft.getInstance().gui.setOverlayMessage(what, false);
    }

    // ---- what the server says ----

    @Override
    public void sheet(final ShowNet.Sheet sheet) {
        try {
            if (sheets.size() >= SHEETS) {
                final Set<Integer> used = new HashSet<>();
                for (final Shot s : shots.values()) if (s.values() != null) used.add(s.values().sheet());
                past.sheets(used);
                sheets.keySet().retainAll(used);
            }
            sheets.put(sheet.number(), Sheet.read(sheet.is()));
        } catch (final IOException ex) {
            LOG.warn("Instinct: a tree's outline could not be read: {}", ex.toString());
        }
    }

    @Override
    public void seen(final ShowNet.Seen seen) {
        final Shot before = seen.whole() ? Shot.NONE : shots.get(seen.creature());
        if (before == null) return; // let go of meanwhile
        try {
            shots.put(seen.creature(), before.then(seen.news()));
        } catch (final IOException | IndexOutOfBoundsException ex) {
            LOG.warn("Instinct: a look at a creature could not be read: {}", ex.toString());
            shots.remove(seen.creature());
            if (ticks - unread < AGAIN) return;
            unread = ticks;
            anew++;
        }
    }

    @Override
    public void gone(final ShowNet.Gone gone) {
        final boolean known = shots.remove(gone.creature()) != null;
        if (!gone.left() || !pins.remove(gone.creature())) return;
        if (known) say(Component.translatable("instinct.show.left", past.name(gone.creature()) == null ? name(gone.creature()) : past.name(gone.creature()), ShowPast.STOP.getTranslatedKeyMessage()));
        else say(Component.translatable("instinct.show.no_mind", name(gone.creature())));
    }

    @Override
    public void told(final ShowNet.Told told) {
        final LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return;
        switch (told.what()) {
            case ShowNet.Told.REFUSED -> {
                pins.clear();
                shots.clear();
                past.clear();
                sent = new ShowNet.Ask(choice.layers, choice.near, List.of(), anew); // it is not asked for again until something else is wanted
                say(Component.translatable("instinct.show.refused"));
            }
            case ShowNet.Told.STATUS -> status(me);
            case ShowNet.Told.OFF -> {
                pins.clear();
                shots.clear();
                past.clear();
                anew++;
                choice.set(choice.layers, false);
                me.displayClientMessage(Component.translatable("instinct.show.all_off"), false);
            }
            case ShowNet.Told.NEAR -> {
                choice.set(choice.layers, !choice.near);
                me.displayClientMessage(Component.translatable("instinct.show.is", Component.translatable("instinct.show.near"), word(choice.near)), false);
            }
            case ShowNet.Told.PIN -> pin(told.creature());
            case ShowNet.Told.COST -> {
                me.displayClientMessage(cost.say("instinct.show.drew"), false);
                me.displayClientMessage(past.say(), false);
            }
            default -> {
                for (final Layer l : Layer.values()) {
                    if (!l.word().equals(told.what())) continue;
                    choice.set(choice.layers ^ l.bit(), choice.near);
                    final MutableComponent is = Component.translatable("instinct.show.is", name(l), word(shows(l)));
                    if (shows(l) && pins.isEmpty()) is.append(". ").append(Component.translatable("instinct.show.pin_one", PIN.getTranslatedKeyMessage()));
                    me.displayClientMessage(is, false);
                }
            }
        }
    }

    private void status(final LocalPlayer me) {
        final List<Component> on = new ArrayList<>();
        for (final Layer l : Layer.values()) on.add(Component.translatable("instinct.show.is", name(l), word(shows(l))));
        on.add(Component.translatable("instinct.show.is", Component.translatable("instinct.show.near"), word(choice.near)));
        final MutableComponent all = Component.empty();
        for (final Component c : on) all.append(c).append("\n");
        me.displayClientMessage(all.append(Component.translatable("instinct.show.status", pins.size(), PIN.getTranslatedKeyMessage(), ShowPast.STOP.getTranslatedKeyMessage())), false);
    }

    private static Component name(final Layer layer) {
        return Component.translatable(switch (layer) {
            case MIND -> "instinct.show.layer.mind";
            case CHOICES -> "instinct.show.layer.choices";
            case SENSES -> "instinct.show.layer.senses";
            case PACK -> "instinct.show.layer.pack";
            case ROUTE -> "instinct.show.layer.route";
            case SEARCH -> "instinct.show.layer.search";
            case GROUND -> "instinct.show.layer.ground";
        });
    }

    private static Component word(final boolean on) {
        return Component.translatable(on ? "instinct.show.on" : "instinct.show.off");
    }
}
