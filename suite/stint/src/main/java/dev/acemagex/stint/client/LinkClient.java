package dev.acemagex.stint.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickMode;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.stint.link.LinkBoardEntity;
import dev.acemagex.stint.link.LinkBoards;
import dev.acemagex.stint.link.LinkLie;
import dev.acemagex.stint.link.LinkPath;
import dev.acemagex.stint.link.LinkPicks;
import dev.acemagex.stint.link.LinkPlan;
import dev.acemagex.stint.link.LinkStep;
import dev.acemagex.stint.net.Payloads;
import dev.acemagex.stint.work.HalfWorked;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;

/**
 * The sheets on boards, as this client shows them (0.29.0, docs/linking.md): each as one weave, and for a player near an unfinished one the lit
 * path and what the use button is held on. While it is held, each frame closes the links the look has passed since the last one, at
 * once and here; the server is told where that has come to, once a tick, and says it back to everybody. A link this client closed
 * and the server never confirmed opens again. Client thread only.
 */
final class LinkClient implements SceneListener {

    static final LinkClient INSTANCE = new LinkClient();
    static final ResourceLocation SCENE = LinkPicks.SCENE;

    private static final Logger LOG = LogUtils.getLogger();
    private static final PickInput HOLD_USE = new PickInput(Set.of(PickButton.USE), PickMode.HOLD);
    private static final String BOARD = "board";
    private static final String SHEET = "sheet";
    private static final String PATH = "path";
    /** Blocks within which the path is lit and the sheet can be worked. */
    private static final double NEAR = 6;
    /** After this long without a word from the server, what it has not confirmed is taken back. */
    private static final long WAIT_MILLIS = 1_500;
    /** The fewest milliseconds between two links heard. */
    private static final long SOUND_MILLIS = 40;

    private record Place(ResourceKey<Level> dimension, BlockPos pos) { }

    /** One board that is loaded here and holds something. */
    private static final class Sheet {
        final ClientLevel level;
        final BlockPos pos;
        final LinkPlan plan;
        final LinkPath path;
        final LinkLie lie;
        /** What the server says, and what is shown: the same, or more while this player is ahead of it. */
        int confirmed;
        int shown;
        /** Links sent, and when the server was last heard or first left behind. */
        int sent;
        long since;
        SceneHandle scene;
        /** Whether this player can work it now: near, in survival, not about to lift it. */
        boolean open;

        Sheet(final ClientLevel level, final LinkBoardEntity board, final LinkPlan plan) {
            this.level = level;
            this.pos = board.getBlockPos();
            this.plan = plan;
            this.path = plan.path();
            this.lie = board.lie();
            this.confirmed = board.done();
            this.shown = confirmed;
        }

        boolean finished() {
            return shown >= path.total();
        }

        Place place() {
            return new Place(level.dimension(), pos);
        }
    }

    /** Of every level this client holds: with a portals mod that is more than the player's own. */
    private final Map<Place, Sheet> sheets = new HashMap<>();
    /** The sheet the button is held on, and where on it the look was last; null for nowhere. */
    private Sheet held;
    private double[] last;
    private long heard;

    private LinkClient() {
        LinkBoardEntity.clientLife = this::life;
    }

    private void life(final LinkBoardEntity board, final boolean here) {
        // a contraption or a schematic keeps its blocks in a level of its own that also says it is a client's
        if (!(board.getLevel() instanceof ClientLevel level)) return;
        final Place pos = new Place(level.dimension(), board.getBlockPos());
        final LinkPlan plan = here ? board.plan().orElse(null) : null;
        final Sheet old = sheets.get(pos);
        if (plan == null || board.held().isEmpty()) {
            if (old != null) remove(old);
            return;
        }
        final Sheet now = new Sheet(level, board, plan);
        if (old != null) {
            now.open = old.open && !now.finished();
            if (held == old) held = now.finished() ? null : now;
            // the same rings, sent again: what this player is ahead by stays
            if (!now.finished() && old.plan.equals(plan) && old.shown > now.confirmed && old.confirmed <= now.confirmed) {
                now.shown = Math.min(old.shown, now.path.total());
                now.since = old.since;
            }
        }
        sheets.put(pos, now);
        if (level == Minecraft.getInstance().level) put(now);   // any other once the player is there: tick()
    }

    private static TargetIdentity id(final Sheet s) {
        return TargetIdentity.of(SCENE, s.level.dimension(), new TargetId.AtBlock(s.pos));
    }

    private void remove(final Sheet s) {
        sheets.remove(s.place());
        if (held == s) held = null;
        HeddleClientApi.scenes().remove(SCENE, id(s));
    }

    void clear() {
        for (final Sheet s : List.copyOf(sheets.values())) remove(s);
        held = null;
        last = null;
    }

    /** A level is gone, and says nothing of its blocks. */
    void unloaded(final LevelAccessor gone) {
        for (final Sheet s : List.copyOf(sheets.values())) if (s.level == gone) remove(s);
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------

    /** The scene anew: what the button is held on, where there is something to work, then the drawings. */
    private void put(final Sheet s) {
        final List<PickVolume> picks = s.open && !s.finished()
                ? List.of(new PickVolume(BOARD, s.lie.anchor(), new PropPose(Vec3.ZERO, new org.joml.Vector3f(), 1, Vec3.ZERO),
                        new PickShape.Box(new AABB(-0.5, 0, -0.5, 0.5, LinkLie.THICK + LinkLie.LIFT, 0.5)), HOLD_USE))
                : List.of();
        s.scene = HeddleClientApi.scenes().put(SCENE, Scene.of(id(s)).withPicks(picks));
        draw(s);
    }

    /** The rings and the lit path as they are now; the scene and what is held on it stay. */
    private void draw(final Sheet s) {
        s.scene.putDrawing(new Drawing.Weave(SHEET, s.lie.anchor(), s.lie.pose(s.path, s.plan.ring()), s.plan.columns(), 0.5F, s.plan.models(), s.plan.places(s.shown)));
        if (!s.open || s.finished()) {
            s.scene.removeDrawing(PATH);
            return;
        }
        final double ring = s.plan.ring();
        final List<RibbonPoint> points = new ArrayList<>();
        final int end = Math.min(s.path.total(), s.shown + s.plan.ahead());
        points.add(point(s, s.path.x(s.shown) - way(s, s.shown) / 4, s.path.y(s.shown)));
        for (int i = s.shown; i < end; i++) points.add(point(s, s.path.x(i), s.path.y(i)));
        points.add(point(s, s.path.x(end - 1) + way(s, end - 1) / 4, s.path.y(end - 1)));
        s.scene.putDrawing(new Drawing.Ribbon(PATH, points, (float) (ring * 0.35), s.plan.pathColour(),
                List.of(new Drawing.Mark(0, (float) (ring / 2), s.plan.nextColour())), Layer.RIBBON));
    }

    private static double way(final Sheet s, final int link) {
        return s.path.rightward(link) ? 1 : -1;
    }

    private RibbonPoint point(final Sheet s, final double x, final double y) {
        return new RibbonPoint(new Anchor.Point(s.level.dimension(), s.lie.world(x, y, LinkLie.LIFT, s.path, s.plan.ring()), Optional.of(Vec3.atLowerCornerOf(s.lie.front().getNormal()))));
    }

    // ---- linking ---------------------------------------------------------------------------------------------------

    @Override
    public void picked(final ClientPick p) {
        // Heddle stops the scene for the session if this throws, and every sheet with it: never let it
        try {
            if (p.phase() == PickPhase.PRESS) {
                held = p.target().id() instanceof TargetId.AtBlock at && p.target().dimension().isPresent() ? sheets.get(new Place(p.target().dimension().get(), at.pos())) : null;
                last = null;
            } else if (p.phase() == PickPhase.RELEASE || p.phase() == PickPhase.CANCEL) {
                held = null;
            }
        } catch (final RuntimeException ex) {
            held = null;
            LOG.error("Stint: a press on a sheet failed", ex);
        }
    }

    /** Each frame, after Heddle's picker: the links the look has passed since the last one. */
    void frame(final float partial) {
        final Minecraft mc = Minecraft.getInstance();
        if (held == null || mc.player == null || mc.level != held.level || !OwnView.drawn()) return;
        final Vec3 eye = mc.player.getEyePosition(partial);
        final double[] at = held.lie.meets(eye, mc.player.getViewVector(partial), held.path, held.plan.ring());
        if (at == null) {
            last = null;
            return;
        }
        final double[] from = last == null ? at : last;
        last = at;
        final int now = held.path.sweep(held.shown, from[0], from[1], at[0], at[1], held.plan.band() / 2);
        if (now == held.shown) return;
        if (held.shown <= held.confirmed) held.since = System.currentTimeMillis();
        held.shown = now;
        sound(held);
        if (held.finished()) put(held);
        else draw(held);
        if (held.finished()) held = null;
    }

    private void sound(final Sheet s) {
        final long at = System.currentTimeMillis();
        if (s.plan.linkSound().isEmpty() || at - heard < SOUND_MILLIS) return;
        heard = at;
        final int along = (s.shown - 1) % s.path.perGap();
        final Vec3 where = s.lie.middle();
        s.level.playLocalSound(where.x, where.y, where.z, SoundEvent.createVariableRangeEvent(s.plan.linkSound().get()), SoundSource.BLOCKS, 0.5F,
                0.9F + 0.3F * along / s.path.perGap(), false);
    }

    /** What the server says a sheet has come to. */
    void linked(final Payloads.Linked told) {
        final Sheet s = sheets.get(new Place(told.dimension(), told.pos()));
        if (s == null || !(s.level.getBlockEntity(told.pos()) instanceof LinkBoardEntity board)) return;
        board.linked(told.done());
        s.since = System.currentTimeMillis();
        s.confirmed = Math.min(told.done(), s.path.total());
        if (s.confirmed <= s.shown) return;
        s.shown = s.confirmed;
        if (s.level != Minecraft.getInstance().level || s.scene == null) return;
        sound(s);
        draw(s);
    }

    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null || mc.level == null || sheets.isEmpty()) return;
        if (held != null && held.level != mc.level) held = null;
        final boolean works = mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL && !HalfWorked.lifting(player);
        for (final Sheet s : sheets.values()) {
            if (s.level != mc.level) continue;
            // Heddle takes every scene away as a player respawns or comes to another level
            if (s.scene == null || !s.scene.shown()) put(s);
            final boolean open = works && !s.finished() && s.lie.middle().distanceToSqr(player.getEyePosition()) < NEAR * NEAR;
            if (open != s.open) {
                s.open = open;
                if (!open && held == s) held = null;
                put(s);
            }
            if (s.shown > s.confirmed) tell(s, player);
        }
    }

    /** Tells the server how far this player has come, once their stint there is known here; takes it back when nothing comes of it. */
    private void tell(final Sheet s, final LocalPlayer player) {
        if (System.currentTimeMillis() - s.since > WAIT_MILLIS) {
            s.shown = s.confirmed;
            s.sent = 0;
            if (held == s) held = null;
            put(s);
            return;
        }
        final int to = Math.min(s.shown, s.confirmed + LinkStep.GAPS * s.path.perGap());
        if (s.sent == to) return;
        final ClientRecord record = StintClientApi.records().at(s.pos).filter(r -> r.holders().contains(player.getUUID())).orElse(null);
        if (record == null) return;
        for (final ClientStep step : record.steps()) {
            if (!step.type().equals(LinkStep.ID) || step.state() != StepState.PENDING) continue;
            StintClientApi.act(record.identity(), step.id(), new LinkStep.To(to));
            s.sent = to;
            return;
        }
    }

    /** What rings linked in part say of themselves: that they are, and no number. */
    static void tooltip(final ItemTooltipEvent e) {
        if (LinkBoards.links(e.getItemStack()).done() > 0) e.getToolTip().add(1, Component.translatable("stint.link.partly").withStyle(ChatFormatting.GRAY));
    }

    /** For {@code /stint client}: each sheet, what is confirmed and shown of it. */
    List<String> describe() {
        return sheets.values().stream().map(s -> "sheet at " + s.pos.toShortString() + ": " + s.confirmed + " confirmed, " + s.shown + " shown of " + s.path.total()
                + (s.open ? ", open" : "") + (s == held ? ", held" : "")).toList();
    }
}
