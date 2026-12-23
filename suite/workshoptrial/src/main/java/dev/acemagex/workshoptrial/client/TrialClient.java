package dev.acemagex.workshoptrial.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropMove;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.workshoptrial.TrialBlock;
import dev.acemagex.workshoptrial.TrialEntity;
import dev.acemagex.workshoptrial.TrialHooks;
import dev.acemagex.workshoptrial.WorkshopTrial;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** What each client draws of the trial, what it looks at, and its holds. */
@Mod(value = WorkshopTrial.MOD_ID, dist = Dist.CLIENT)
public final class TrialClient {

    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final ResourceLocation KIND = WorkshopTrial.id("block");
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);
    private static final int PAUSE = 3;            // ticks of looking before a caption shows
    private static final int ASK_EVERY = 5;        // ticks between questions, so a changed hand is answered
    static final int HOLD = 20;                    // ticks a hold lasts

    /** How big the parts are, and where the words go: the author changes both while playing (/workshopview). */
    private static float size = 1;
    static boolean tag;

    private static final Set<TargetIdentity> placed = new HashSet<>();
    static BlockPos lookedAt;
    static String part = "";
    private static int looking;
    static int held;                               // 0: no hold runs
    static List<Component> lines = List.of();

    /** Where each cutting block's arrow points for this player, and how often they stepped it on. */
    private static final Map<BlockPos, WorkshopTrial.SendsTo> arrows = new HashMap<>();
    private static final Map<BlockPos, Integer> steps = new HashMap<>();
    private static final int KEEP_STEP = 60;       // ticks of looking elsewhere before the arrow points at the first place again
    private static int away;
    private static int ticks;

    public TrialClient(final IEventBus modBus) {
        TrialHooks.captions(TrialClient::said);
        TrialHooks.arrows(s -> arrows.put(s.pos(), s));
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(WorkshopTrial.SCENE, new SceneListener() {
            @Override
            public void picked(final ClientPick pick) {
                clicked(pick);
            }
        }));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(WorkshopTrial.id("caption"), TrialClient::hud));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(WorkshopTrial.ENTITY.get(), c -> new TagRenderer(c.getFont())));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("workshopview")
                .then(Commands.literal("words")
                        .then(Commands.literal("crosshair").executes(c -> words(false)))
                        .then(Commands.literal("part").executes(c -> words(true))))
                .then(Commands.literal("state").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(state()), false);
                    return 1;
                }))
                .then(Commands.literal("size").then(Commands.argument("times", FloatArgumentType.floatArg(0.5F, 2)).executes(c -> {
                    size = FloatArgumentType.getFloat(c, "times");
                    return 1;
                })))));
    }

    private static int words(final boolean atPart) {
        tag = atPart;
        return 1;
    }

    /** For a miss nobody can explain: what this client believes. */
    private static String state() {
        final StringBuilder b = new StringBuilder("looking at " + (lookedAt == null ? "nothing" : part + " of " + lookedAt.toShortString()) + " for " + looking + " ticks; hold " + held + "/" + HOLD
                + "; caption lines " + lines.size() + "; words at the " + (tag ? "part" : "crosshair") + "; size " + size + "; scenes " + placed.size());
        for (final TrialEntity be : TrialHooks.onClient()) b.append("\n").append(be.kind()).append(" ").append(be.getBlockPos().toShortString()).append(" rev ").append(be.revision())
                .append(": ").append(be.stack()).append(", tray ").append(be.tray()).append(", cuts ").append(be.cuts().size());
        arrows.values().forEach(a -> b.append("\narrow at ").append(a.pos().toShortString()).append(" -> ").append(a.face() < 0 ? "nowhere" : "g" + a.face() + " of " + a.to().toShortString())
                .append(", step ").append(steps.getOrDefault(a.pos(), 0)));
        return b.toString();
    }

    // ---- what is looked at --------------------------------------------------------------------------------------------------

    private static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            placed.clear();
            arrows.clear();
            steps.clear();
            forget();
            return;
        }
        look(mc);
        point(mc);
        final Set<TargetIdentity> now = new HashSet<>();
        for (final TrialEntity be : TrialHooks.onClient()) {
            if (be.isRemoved() || be.getLevel() != mc.level) continue;
            final Scene s = scene(mc, be);
            now.add(s.target());
            if (!HeddleClientApi.scenes().get(WorkshopTrial.SCENE, s.target()).map(h -> h.scene().equals(s)).orElse(false)) HeddleClientApi.scenes().put(WorkshopTrial.SCENE, s);
        }
        placed.removeAll(now);
        placed.forEach(t -> HeddleClientApi.scenes().remove(WorkshopTrial.SCENE, t));
        placed.clear();
        placed.addAll(now);
    }

    /** Asks where each tray's gem would go, twice a second. */
    private static void point(final Minecraft mc) {
        away = part.equals("send") ? 0 : away + 1;
        if (away > KEEP_STEP) steps.clear();
        if (++ticks % 10 != 0) return;
        final Set<BlockPos> live = new HashSet<>();
        for (final TrialEntity be : TrialHooks.onClient()) {
            if (be.isRemoved() || be.getLevel() != mc.level || be.tray().isEmpty() || be.getBlockPos().distToCenterSqr(mc.player.position()) > 100) continue;
            live.add(be.getBlockPos());
            ask(be.getBlockPos());
        }
        arrows.keySet().retainAll(live);
    }

    private static void ask(final BlockPos pos) {
        PacketDistributor.sendToServer(new WorkshopTrial.AskSend(pos, steps.getOrDefault(pos, 0)));
    }

    /** The left button points the arrow at the next place. Sneaking would do it badly: it lowers the eye, and the crosshair falls off the arrow. */
    private static void sent(final Minecraft mc, final boolean next) {
        final WorkshopTrial.SendsTo a = arrows.get(lookedAt);
        if (a == null || mc.level == null || mc.player == null) return;
        if (next) {
            steps.merge(lookedAt, 1, Integer::sum);
            ask(lookedAt);
        } else if (a.face() >= 0 && mc.level.getBlockEntity(lookedAt) instanceof TrialEntity be && mc.level.getBlockEntity(a.to()) instanceof TrialEntity stand) {
            PacketDistributor.sendToServer(new WorkshopTrial.Send(lookedAt, be.revision(), a.to(), a.face(), stand.revision()));
        }
    }

    private static void forget() {
        lookedAt = null;
        part = "";
        looking = 0;
        held = 0;
        lines = List.of();
    }

    private static void look(final Minecraft mc) {
        final Optional<ClientHover> h = HeddleClientApi.picks().hovered().filter(x -> x.scene().equals(WorkshopTrial.SCENE));
        if (h.isEmpty() || !(h.get().target().id() instanceof TargetId.AtBlock at)) {
            forget();
            return;
        }
        if (!at.pos().equals(lookedAt) || !h.get().volume().equals(part)) {
            forget();
            lookedAt = at.pos();
            part = h.get().volume();
        }
        looking++;
        if (part.equals("send")) lines = arrows.containsKey(lookedAt) ? arrows.get(lookedAt).lines() : List.of();
        else if (looking >= PAUSE && (looking - PAUSE) % ASK_EVERY == 0) PacketDistributor.sendToServer(new WorkshopTrial.Ask(lookedAt, part));
        // A hold belongs to one part: looking away forgot it above, and letting go ends it here.
        if (held == 0) return;
        if (!mc.options.keyUse.isDown() || mc.screen != null) held = 0;
        else if (++held > HOLD) {
            held = 0;
            send(true);
        }
    }

    private static void said(final WorkshopTrial.Says s) {
        if (s.pos().equals(lookedAt) && s.part().equals(part)) lines = s.lines();
    }

    private static void clicked(final ClientPick pick) {
        if (pick.phase() != PickPhase.CLICK || !(pick.target().id() instanceof TargetId.AtBlock at)) return;
        if (!at.pos().equals(lookedAt) || !pick.volume().equals(part)) {
            forget();
            lookedAt = at.pos();
            part = pick.volume();
        }
        final Minecraft mc = Minecraft.getInstance();
        if (part.equals("send")) sent(mc, pick.button() == PickButton.ATTACK);
        else send(false);
        if (part.equals("stone") || mayCut(mc)) held = 1;
        if (mc.player != null) mc.player.swing(InteractionHand.MAIN_HAND);
    }

    /** A cut the tray has no room for is not begun. */
    private static boolean mayCut(final Minecraft mc) {
        if (!part.startsWith("c") || mc.level == null || !(mc.level.getBlockEntity(lookedAt) instanceof TrialEntity be)) return false;
        final int i = Integer.parseInt(part.substring(1));
        return i < be.cuts().size() && TrialHooks.trayTakes(be, be.cuts().get(i));
    }

    private static void send(final boolean hold) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(lookedAt) instanceof TrialEntity be) PacketDistributor.sendToServer(new WorkshopTrial.Act(lookedAt, part, hold, be.revision()));
    }

    // ---- what is drawn ------------------------------------------------------------------------------------------------------

    private static PropPose pose(final Vec3 at, final float yaw, final float pitch, final float roll, final double scale) {
        return new PropPose(at, new Vector3f(pitch, yaw, roll), (float) scale, MIDDLE);
    }

    private static PickVolume box(final String key, final Anchor on, final Vec3 at, final double wide, final double high) {
        return new PickVolume(key, on, new PropPose(at, new Vector3f(), 1, Vec3.ZERO), new PickShape.Box(new AABB(-wide, -high, -wide, wide, high, wide)), PickInput.click(PickButton.USE));
    }

    private static PropLine item(final String key, final ItemStack stack, final Anchor on, final PropPose pose, final float alpha) {
        return PropLine.of(key, new PropModel.Item(stack), on, pose, "").withAlpha(alpha);
    }

    private static Scene scene(final Minecraft mc, final TrialEntity be) {
        final BlockPos pos = be.getBlockPos();
        final Anchor on = new Anchor.Face(pos, Direction.UP, 0.5F, 0.5F);
        final List<PropLine> props = new ArrayList<>();
        final List<PickVolume> picks = new ArrayList<>();
        final double top = be.kind().top();
        final String here = pos.equals(lookedAt) ? part : "";
        final ItemStack hand = mc.player.getMainHandItem();
        switch (be.kind()) {
            case STAND -> stand(be, on, top, here, hand, props, picks);
            case CUTTER -> cutter(mc, be, on, top, here, props, picks);
            case STONE -> {
                props.add(PropLine.of("stone", new PropModel.Block(Blocks.AMETHYST_BLOCK.defaultBlockState()), on, pose(new Vec3(0, top + 0.2, 0), 45, 0, 0, 0.4), ""));
                picks.add(box("stone", on, new Vec3(0, top + 0.21, 0), 0.3, 0.2));
            }
        }
        return Scene.of(TargetIdentity.of(KIND, be.getLevel().dimension(), new TargetId.AtBlock(pos))).withProps(props).withPicks(picks);
    }

    private static void stand(final TrialEntity be, final Anchor on, final double top, final String here, final ItemStack hand, final List<PropLine> props, final List<PickVolume> picks) {
        // The staff's picture runs from corner to corner, so a turn of 45 degrees stands it up, as tall as the picture's diagonal.
        final double scale = 1.5 * size;
        final double half = scale * Math.sqrt(2) / 2;
        final Vec3 centre = new Vec3(0, top + half, 0);
        final PropPose upright = pose(centre, 0, 0, 45, scale);
        picks.add(box("shaft", on, centre, 0.1, half));
        if (be.stack().isEmpty()) {
            if (here.equals("shaft") && TrialHooks.isStaff(hand)) props.add(item("staff", hand, on, upright, 0.4F));
            return;
        }
        props.add(item("staff", be.stack(), on, upright, 1));
        for (int i = 0; i < SIDES.length; i++) {
            final int index = i;
            final String key = "g" + i;
            final Vec3 at = new Vec3(SIDES[i].getStepX() * 0.24 * size, top + half * 1.4, SIDES[i].getStepZ() * 0.24 * size);
            final float yaw = SIDES[i].getAxis() == Direction.Axis.X ? 90 : 0;
            picks.add(box(key, on, at, 0.13 * size, 0.16 * size));
            final ItemStack gem = TrialHooks.gem(be.stack(), i);
            final Optional<ItemStack> coming = part.equals("send") && lookedAt != null ? Optional.ofNullable(arrows.get(lookedAt)).filter(a -> a.face() == index && a.to().equals(be.getBlockPos()))
                    .flatMap(a -> be.getLevel().getBlockEntity(a.pos()) instanceof TrialEntity c && !c.tray().isEmpty() ? Optional.of(c.tray()) : Optional.empty()) : Optional.empty();
            if (coming.isPresent()) props.add(item(key, coming.get(), on, pose(at, yaw, 0, 0, 0.5 * size), 0.6F));
            else if (be.flownTo().equals(key) && !gem.isEmpty()) props.add(item(key, gem, on, pose(at, yaw, 0, 0, 0.3 * size), 1).withMove(new PropMove(pose(flight(be), yaw, 0, 0, 0.3 * size), be.flownAt(), FLIGHT, Ease.IN_OUT_CUBIC)));
            else if (here.equals(key) && CantripItems.spellOf(hand).isPresent()) props.add(item(key, hand, on, pose(at, yaw, 0, 0, 0.34 * size), 0.6F));
            else if (!gem.isEmpty()) props.add(item(key, gem, on, pose(at, yaw, 0, 0, 0.3 * size), 1));
            else props.add(PropLine.of(key, new PropModel.Block(Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState()), on, pose(at, 0, 0, 0, 0.12 * size), "").withAlpha(0.6F));
        }
    }

    private static final int FLIGHT = 10;          // ticks a sent gem is seen flying

    /** Above the block the gem came from, as this block's anchor measures it. */
    private static Vec3 flight(final TrialEntity be) {
        return Vec3.atLowerCornerOf(be.flownFrom().subtract(be.getBlockPos())).add(0, TrialBlock.Kind.CUTTER.top() + 0.3, 0);
    }

    private static void cutter(final Minecraft mc, final TrialEntity be, final Anchor on, final double top, final String here, final List<PropLine> props, final List<PickVolume> picks) {
        final Set<ResourceLocation> known = CantripItems.CASTER.get(mc.player).known();
        final List<Integer> mine = new ArrayList<>();
        for (int i = 0; i < be.cuts().size(); i++) if (CantripItems.spellOf(be.cuts().get(i)).filter(known::contains).isPresent()) mine.add(i);
        // The arc faces the side of the block this player stands at; each player sees their own.
        final Vec3 to = mc.player.position().subtract(Vec3.atCenterOf(be.getBlockPos()));
        final Direction side = Direction.getNearest(to.x, 0, to.z);
        final Direction along = side.getAxis().isHorizontal() ? side.getClockWise() : Direction.EAST;
        final float yaw = along.getAxis() == Direction.Axis.Z ? 90 : 0;
        final Direction near = along.getCounterClockWise();
        final Vec3 back = new Vec3(near.getStepX(), 0, near.getStepZ()).scale(-0.18);
        picks.add(box("raw", on, back.add(0, top + 0.07, 0), 0.22, 0.06));
        if (!be.stack().isEmpty()) props.add(item("raw", be.stack(), on, pose(back.add(0, top + 0.03, 0), 0, 90, 0, 0.45), 1));
        if (!be.tray().isEmpty()) {
            final Vec3 left = new Vec3(near.getStepX() * 0.34 - along.getStepX() * 0.24, top + 0.15, near.getStepZ() * 0.34 - along.getStepZ() * 0.24);
            props.add(item("tray", be.tray(), on, pose(left, yaw, 0, 0, 0.26), 1));
            picks.add(box("tray", on, left, 0.13, 0.13));
            final WorkshopTrial.SendsTo aim = arrows.get(be.getBlockPos());
            if (aim != null && !aim.lines().isEmpty()) {
                final Vec3 right = left.add(along.getStepX() * 0.48, 0, along.getStepZ() * 0.48);
                final float turn = aim.face() < 0 ? 0 : (float) Math.toDegrees(Math.atan2(aim.to().getX() - be.getBlockPos().getX(), aim.to().getZ() - be.getBlockPos().getZ()));
                // The arrow's picture points at its upper right corner: rolled upright, laid flat, then turned towards the target.
                props.add(item("send", new ItemStack(Items.ARROW), on, pose(right, turn, 90, 45, 0.4), aim.face() < 0 ? 0.35F : 1));
                picks.add(new PickVolume("send", on, new PropPose(right, new Vector3f(), 1, Vec3.ZERO), new PickShape.Box(new AABB(-0.15, -0.13, -0.15, 0.15, 0.13, 0.15)), PickInput.click(PickButton.USE, PickButton.ATTACK)));
            }
        }
        if (be.stack().isEmpty()) return;
        for (int k = 0; k < mine.size(); k++) {
            final String key = "c" + mine.get(k);
            final double t = k - (mine.size() - 1) / 2.0;
            final Vec3 at = new Vec3(along.getStepX() * t * 0.34 * size, top + 0.6 - 0.03 * t * t, along.getStepZ() * t * 0.34 * size);
            props.add(item(key, be.cuts().get(mine.get(k)), on, pose(at, yaw, 0, 0, 0.3 * size), here.equals(key) ? 1 : 0.55F));
            picks.add(box(key, on, at, 0.15 * size, 0.15 * size));
        }
    }

    /** Where a part is, from its block's corner, for the tag beside it. */
    static Optional<Vec3> partOf(final TrialEntity be) {
        if (be.getLevel() == null) return Optional.empty();
        return HeddleClientApi.scenes().get(WorkshopTrial.SCENE, TargetIdentity.of(KIND, be.getLevel().dimension(), new TargetId.AtBlock(be.getBlockPos())))
                .flatMap(h -> h.scene().picks().stream().filter(v -> v.key().equals(part)).findFirst()).map(v -> v.pose().offset().add(0.5, 1, 0.5));
    }

    /** The shaft is as tall as the staff, so its words hang at the player's eye rather than at its middle. */
    static boolean tallPart() {
        return part.equals("shaft");
    }

    private static void hud(final GuiGraphics g, final DeltaTracker delta) {
        final Minecraft mc = Minecraft.getInstance();
        if (lookedAt == null || mc.options.hideGui || mc.screen != null) return;
        final int x = g.guiWidth() / 2;
        final int y = g.guiHeight() / 2;
        if (held > 0) {
            g.fill(x - 16, y + 10, x + 16, y + 13, 0xA0000000);
            g.fill(x - 15, y + 11, x - 15 + 30 * held / HOLD, y + 12, 0xFFFFFFFF);
        }
        if (tag || lines.isEmpty()) return;
        final int wide = lines.stream().mapToInt(mc.font::width).max().orElse(0);
        final int high = lines.size() * 10;
        g.fill(x + 11, y - high / 2 - 2, x + 17 + wide, y - high / 2 + high, 0x90000000);
        for (int i = 0; i < lines.size(); i++) g.drawString(mc.font, lines.get(i), x + 14, y - high / 2 + i * 10, 0xFFFFFFFF);
    }
}
