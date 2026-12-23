package dev.acemagex.workshoptrial.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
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
import java.util.HashSet;
import java.util.List;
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

    public TrialClient(final IEventBus modBus) {
        TrialHooks.captions(TrialClient::said);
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
                .then(Commands.literal("size").then(Commands.argument("times", FloatArgumentType.floatArg(0.5F, 2)).executes(c -> {
                    size = FloatArgumentType.getFloat(c, "times");
                    return 1;
                })))));
    }

    private static int words(final boolean atPart) {
        tag = atPart;
        return 1;
    }

    // ---- what is looked at --------------------------------------------------------------------------------------------------

    private static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            placed.clear();
            forget();
            return;
        }
        look(mc);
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
        if (looking >= PAUSE && (looking - PAUSE) % ASK_EVERY == 0) PacketDistributor.sendToServer(new WorkshopTrial.Ask(lookedAt, part));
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
        if (pick.phase() != PickPhase.CLICK || pick.button() != PickButton.USE || !(pick.target().id() instanceof TargetId.AtBlock at)) return;
        if (!at.pos().equals(lookedAt) || !pick.volume().equals(part)) {
            forget();
            lookedAt = at.pos();
            part = pick.volume();
        }
        send(false);
        if (part.startsWith("c") || part.equals("stone")) held = 1;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.swing(InteractionHand.MAIN_HAND);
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
            final String key = "g" + i;
            final Vec3 at = new Vec3(SIDES[i].getStepX() * 0.24 * size, top + half * 1.4, SIDES[i].getStepZ() * 0.24 * size);
            final float yaw = SIDES[i].getAxis() == Direction.Axis.X ? 90 : 0;
            picks.add(box(key, on, at, 0.13 * size, 0.16 * size));
            final ItemStack gem = TrialHooks.gem(be.stack(), i);
            if (here.equals(key) && CantripItems.spellOf(hand).isPresent()) props.add(item(key, hand, on, pose(at, yaw, 0, 0, 0.34 * size), 0.6F));
            else if (!gem.isEmpty()) props.add(item(key, gem, on, pose(at, yaw, 0, 0, 0.3 * size), 1));
            else props.add(PropLine.of(key, new PropModel.Block(Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState()), on, pose(at, 0, 0, 0, 0.12 * size), "").withAlpha(0.6F));
        }
    }

    private static void cutter(final Minecraft mc, final TrialEntity be, final Anchor on, final double top, final String here, final List<PropLine> props, final List<PickVolume> picks) {
        picks.add(box("raw", on, new Vec3(0, top + 0.07, 0), 0.25, 0.06));
        if (be.stack().isEmpty()) return;
        props.add(item("raw", be.stack(), on, pose(new Vec3(0, top + 0.03, 0), 0, 90, 0, 0.5), 1));
        final Set<ResourceLocation> known = CantripItems.CASTER.get(mc.player).known();
        final List<Integer> mine = new ArrayList<>();
        for (int i = 0; i < be.cuts().size(); i++) if (CantripItems.spellOf(be.cuts().get(i)).filter(known::contains).isPresent()) mine.add(i);
        // The arc faces the side of the block this player stands at; each player sees their own.
        final Vec3 to = mc.player.position().subtract(Vec3.atCenterOf(be.getBlockPos()));
        final Direction side = Direction.getNearest(to.x, 0, to.z);
        final Direction along = side.getAxis().isHorizontal() ? side.getClockWise() : Direction.EAST;
        final float yaw = along.getAxis() == Direction.Axis.Z ? 90 : 0;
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
