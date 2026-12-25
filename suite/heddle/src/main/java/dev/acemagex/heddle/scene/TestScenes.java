package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.FacePath;
import dev.acemagex.heddle.api.GeoRef;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickSpec;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropMove;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The test scenes of {@code /heddle test draw} (client) and {@code /heddle test scene} (server, the watched round), built the same
 * way on both sides from the place looked at (suite/heddle/docs/testing.md, 0.10.0; api-sketch-0.10.md, section 12).
 * Only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}); every model, texture and particle named is vanilla's or Heddle's own test
 * placeholder. Internal.
 */
public final class TestScenes {

    public static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("heddle", "test");
    public static final ResourceLocation CRACK = ResourceLocation.withDefaultNamespace("textures/block/destroy_stage_6.png");
    public static final ResourceLocation BURST = ResourceLocation.fromNamespaceAndPath("heddle", "test_burst");
    public static final ResourceLocation PHOTON = ResourceLocation.fromNamespaceAndPath("heddle", "test_photon");
    public static final GeoRef GEO = new GeoRef(ResourceLocation.fromNamespaceAndPath("heddle", "geo/test_prop.geo.json"),
            ResourceLocation.fromNamespaceAndPath("heddle", "textures/test_prop.png"),
            Optional.of(ResourceLocation.fromNamespaceAndPath("heddle", "animations/test_prop.animation.json")));
    /** The test GeckoLib model's animation: its name in the animation file. */
    public static final String SPIN = "animation.test_prop.spin";

    /** The placeholder spike: a pointed dripstone tip, pointing down in its model, so into the face (the trial's). */
    public static BlockState spike() {
        return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP);
    }

    /** The spike resting with its tip on the anchor: its drawn part starts 5/16 up its model (the trial's reading). */
    public static final PropPose REST = new PropPose(Vec3.ZERO, new Vector3f(), 0.55F, new Vec3(0.5, 5 / 16.0, 0.5));
    /** Its pick: 0.3 of a block wide (the trial's width) along its drawn length, a little past each end. */
    public static final PickShape SPIKE_BOX = new PickShape.Box(new AABB(0.5 - 0.273, 5 / 16.0 - 0.09, 0.5 - 0.273, 0.5 + 0.273, 1.09, 0.5 + 0.273));

    private TestScenes() {
    }

    public static TargetIdentity atBlock(final ResourceKey<Level> dimension, final BlockPos pos) {
        return TargetIdentity.of(KIND, dimension, new TargetId.AtBlock(pos));
    }

    public static TargetIdentity onEntity(final UUID uuid) {
        return TargetIdentity.ofEntity(KIND, uuid);
    }

    /** A surface of the world: a block that hides the face beside it. */
    public static FacePath.Surface surface(final BlockGetter level) {
        return p -> level.getBlockState(p).isSolidRender(level, p);
    }

    /** The prop, the crack, a 5-block ribbon, a meter filling every 3 s: at a face point, the ribbon heading as the player looks. */
    public static Scene here(final TargetIdentity target, final FacePath.Surface surface, final Anchor.Face at, final Direction heading, final long now) {
        final PropLine prop = PropLine.of("prop", new PropModel.Block(spike()), at, REST, "set")
                .withMove(new PropMove(REST.withOffset(new Vec3(0, 0.6, 0)), now, 8, Ease.OUT_CUBIC))
                .withPick(new PickSpec(SPIKE_BOX, PickInput.click(PickButton.ATTACK, PickButton.USE)));
        final List<RibbonPoint> ribbon = FacePath.walk(surface, at, heading, 5);
        final List<Drawing> drawings = List.of(
                new Drawing.Decal("crack", at, CRACK, 0.5F, 0F, 0xFFFFFFFF, Layer.DECAL),
                new Drawing.Ribbon("ribbon", ribbon, 0.12F, 0xD8FF5AC8, List.of(new Drawing.Mark(1F, 0.15F, 0xFFFFD000)), Layer.RIBBON),
                new Drawing.Meter("meter", new Anchor.Face(at.pos(), at.face(), 0.5F, 0.85F), 0.6F, 0.07F, new Vector2f(1, 0),
                        new Drawing.MeterFill.Timed(now, 60, 0F, 1F), 0xA0202020, 0xE040E070, Layer.METER));
        return new Scene(target, List.of(prop), drawings, List.of(), Optional.empty());
    }

    /** The colour {@link #dark}'s plain tint lays over the rock and its brown strip darkens toward: a dark brown. */
    private static final int BROWN = 0xB0503C28;

    /**
     * 0.19.0 (B-219): darkening beside a plain tint, as six strips side by side, two blocks long, the first at the point
     * looked at: the plain brown tint, darkened by 25, 45 and 65 in 100, darkened toward the same brown, and a pale web
     * line with its middle darkened (the web left out under it); before the first, the game's crack, darkening. For the
     * order between kinds of drawing: a gold line on a higher layer across them all, and a plain crack under the pale line.
     */
    public static Scene dark(final TargetIdentity target, final FacePath.Surface surface, final Anchor.Face at, final Direction heading) {
        final Direction across = across(at.face(), heading);
        final float width = 0.12F;
        final List<Drawing> drawings = new ArrayList<>();
        drawings.add(new Drawing.Ribbon("tint", beside(surface, at, heading, across, 0), width, BROWN, List.of(), Layer.RIBBON));
        final float[] strengths = {0.25F, 0.45F, 0.65F};
        for (int i = 0; i < strengths.length; i++) {
            drawings.add(new Drawing.Ribbon("dark." + i, beside(surface, at, heading, across, 0.2 * (i + 1)), width, Blend.dark(strengths[i]), List.of(),
                    Layer.RIBBON, Blend.DARKEN));
        }
        drawings.add(new Drawing.Ribbon("brown", beside(surface, at, heading, across, 0.8), width, BROWN, List.of(), Layer.RIBBON, Blend.DARKEN));
        drawings.add(new Drawing.Ribbon("web", beside(surface, at, heading, across, 1.0), width, 0, List.of(new Drawing.Mark(0, 0.7F, 0x90E6D7B0),
                new Drawing.Mark(0.7F, 0.6F, Blend.dark(0.45F), Blend.DARKEN), new Drawing.Mark(1.3F, 0.7F, 0x90E6D7B0)), Layer.RIBBON));
        final List<RibbonPoint> line = FacePath.walk(surface, at, heading, 1.6);
        drawings.add(new Drawing.Ribbon("gold", FacePath.walk(surface, (Anchor.Face) line.get(line.size() - 1).at(), across, 1.1), 0.05F, 0xFFFFC040, List.of(), Layer.METER));
        final List<RibbonPoint> web = FacePath.walk(surface, (Anchor.Face) beside(surface, at, heading, across, 1.0).get(0).at(), heading, 0.35);
        drawings.add(new Drawing.Decal("under", web.get(web.size() - 1).at(), CRACK, 0.4F, 0F, 0xFFFFFFFF, Layer.DECAL));
        final List<RibbonPoint> back = FacePath.walk(surface, at, across.getOpposite(), 0.4);
        drawings.add(new Drawing.Decal("crack", back.get(back.size() - 1).at(), CRACK, 0.5F, 0F, 0xFFFFFFFF, Layer.DECAL, Blend.DARKEN));
        return Scene.of(target).withDrawings(drawings);
    }

    /** The sheet behind the test texts: nearly black, and see-through. */
    private static final int SHEET = 0xB0101014;

    /**
     * 0.25.0: words. On the face looked at a page on a sheet, with a gold line under it, and above the page two lines on
     * nothing; in front of the face {@code label} and, a little behind and beside it, a second one that shows through its sheet.
     */
    public static Scene text(final TargetIdentity target, final FacePath.Surface surface, final Anchor.Face at, final Drawing.Text label) {
        final Direction along = at.face().getAxis().isHorizontal() ? at.face().getClockWise() : Direction.EAST;
        final Drawing.Text page = Drawing.Text.of("page", at, List.of(
                Component.literal("A test page").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.empty(),
                Component.literal("This line is too long for its page, so it goes on in the next row, and in the one after that."),
                Component.translatable("block.minecraft.oak_log").withStyle(ChatFormatting.AQUA).append(Component.literal(" x4").withStyle(ChatFormatting.GREEN))), 1.4F, 0.1F)
                .withCentred(true).withBacking(SHEET);
        final Drawing.Text bare = Drawing.Text.of("bare", at, List.of(Component.literal("On nothing, from the left"), Component.literal("and see-through")), 1.4F, 0.1F)
                .withPose(PropPose.DEFAULT.withOffset(new Vec3(0, 0, -0.3))).withArgb(0x90FFFFFF);
        final Drawing.Text behind = new Drawing.Text("behind", label.at(), label.pose().withOffset(turned(label, new Vec3(0.2, -0.05, -0.4))), List.of(Component.literal("Behind the other")),
                label.width(), label.row(), true, 0xFFFF8080, SHEET);
        return Scene.of(target).withDrawings(List.of(
                new Drawing.Ribbon("gold", FacePath.walk(surface, at, along, 0.6), 0.05F, 0xFFFFC040, List.of(), Layer.METER), page, bare, label, behind));
    }

    /** A label upright in the air, turned to {@code yaw}: the middle of its top edge is at {@code pos}. */
    public static Drawing.Text label(final String key, final ResourceKey<Level> dimension, final Vec3 pos, final float yaw, final Component words) {
        return Drawing.Text.of(key, new Anchor.Point(dimension, pos), List.of(words), 0.5F, 0.08F).withPose(PropPose.DEFAULT.withTurn(new Vector3f(90, yaw, 0))).withCentred(true).withBacking(SHEET);
    }

    /**
     * 0.27.0: a ring of choices in the air round {@code middle}, turned to {@code yaw}: each an item before a thin dark sheet with
     * a price under it. Three of them, an enchanted sword, a block and a grey apple; or, for the cost, {@code nine} enchanted swords.
     */
    public static Scene ring(final ResourceKey<Level> dimension, final Vec3 middle, final float yaw, final boolean nine) {
        final Anchor.Point at = new Anchor.Point(dimension, middle);
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        final int n = nine ? 9 : 3;
        final double radius = nine ? 0.75 : 0.35;
        final List<PropLine> props = new ArrayList<>();
        final List<Drawing> prices = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final double angle = 2 * Math.PI * i / n;
            final Vec3 place = new Vec3(radius * Math.sin(angle), radius * Math.cos(angle), 0);
            final PropModel model = nine || i == 0 ? new PropModel.Item(sword)
                    : i == 1 ? new PropModel.Block(Blocks.GRASS_BLOCK.defaultBlockState()) : new PropModel.Item(new ItemStack(Items.APPLE));
            props.add(PropLine.of("sheet" + i, new PropModel.Model(RING_SHEET), at, ringPose(place.add(0, 0, -0.14), yaw, 0.34F), "").withAlpha(0.75F));
            props.add(PropLine.of("choice" + i, model, at, ringPose(place, yaw, i == 1 && !nine ? 0.18F : 0.28F), "").withAlpha(i == 2 && !nine ? 0.35F : 1));
            final Drawing.Text price = label("price" + i, dimension, middle, yaw, Component.literal(i + 1 + " mana")).withBacking(0xC0101010);
            prices.add(price.withPose(price.pose().withOffset(turned(price, place.add(0, -0.19, 0.02)))));
        }
        return Scene.of(atBlock(dimension, BlockPos.containing(middle))).withProps(props).withDrawings(prices);
    }

    /** The thin plate behind a choice of the test ring: a placeholder model. */
    private static final ResourceLocation RING_SHEET = ResourceLocation.fromNamespaceAndPath("heddle", "heddle_prop/test_sheet");

    /** A model standing with its middle at {@code step} from the ring's, right, up and toward the reader. */
    private static PropPose ringPose(final Vec3 step, final float yaw, final float scale) {
        return new PropPose(step.yRot((float) Math.toRadians(yaw)), new Vector3f(0, yaw, 0), scale, new Vec3(0.5, 0.5, 0.5));
    }

    /** A step right, up and toward the reader of an upright label, in the world's directions. */
    public static Vec3 turned(final Drawing.Text label, final Vec3 step) {
        return step.yRot((float) Math.toRadians(label.pose().turn().y));
    }

    /** Two blocks of line in {@code heading}, starting {@code off} blocks across the surface. */
    private static List<RibbonPoint> beside(final FacePath.Surface surface, final Anchor.Face at, final Direction heading, final Direction across, final double off) {
        if (off <= 0) return FacePath.walk(surface, at, heading, 2);
        final List<RibbonPoint> way = FacePath.walk(surface, at, across, off);
        // the way across may turn over an edge; a heading lies across both faces, since it is square to the way and to the first face
        return FacePath.walk(surface, (Anchor.Face) way.get(way.size() - 1).at(), heading, 2);
    }

    /** The same on an entity: the prop, the crack and the meter on its top, a ribbon along its top from back to front. */
    public static Scene onTop(final TargetIdentity target, final UUID uuid, final double height, final long now) {
        final Vec3 up = new Vec3(0, 1, 0);
        final Anchor.EntityPoint top = new Anchor.EntityPoint(uuid, -1, new Vec3(0, height, 0), up);
        final PropLine prop = PropLine.of("prop", new PropModel.Block(spike()), top, REST, "set")
                .withMove(new PropMove(REST.withOffset(new Vec3(0, 0.6, 0)), now, 8, Ease.OUT_CUBIC))
                .withPick(new PickSpec(SPIKE_BOX, PickInput.click(PickButton.ATTACK, PickButton.USE)));
        final List<RibbonPoint> ribbon = new ArrayList<>();
        for (int i = 0; i <= 4; i++) ribbon.add(new RibbonPoint(new Anchor.EntityPoint(uuid, -1, new Vec3(0, height, -0.6 + 0.3 * i), up)));
        final List<Drawing> drawings = List.of(
                new Drawing.Decal("crack", new Anchor.EntityPoint(uuid, -1, new Vec3(0.25, height, 0.25), up), CRACK, 0.4F, 0F, 0xFFFFFFFF, Layer.DECAL),
                new Drawing.Ribbon("ribbon", ribbon, 0.1F, 0xD8FF5AC8, List.of(), Layer.RIBBON),
                new Drawing.Meter("meter", new Anchor.EntityPoint(uuid, -1, new Vec3(0, height, -0.35), up), 0.5F, 0.07F, new Vector2f(1, 0),
                        new Drawing.MeterFill.Timed(now, 60, 0F, 1F), 0xA0202020, 0xE040E070, Layer.METER));
        return new Scene(target, List.of(prop), drawings, List.of(), Optional.empty());
    }

    /** The trace: a guide along an L (1.5 blocks one way, then 1.5 across), a surface to hold attack on, and an empty stroke ribbon. */
    public static Scene trace(final TargetIdentity target, final FacePath.Surface surface, final Anchor.Face at, final Direction heading) {
        final List<RibbonPoint> guide = new ArrayList<>(FacePath.walk(surface, at, heading, 1.5));
        final Anchor.Face corner = (Anchor.Face) guide.get(guide.size() - 1).at();
        final Direction across = across(corner.face(), heading);
        final List<RibbonPoint> second = FacePath.walk(surface, corner, across, 1.5);
        guide.addAll(second.subList(1, second.size()));
        final Set<String> faces = new LinkedHashSet<>();
        final List<PickVolume> volumes = new ArrayList<>();
        for (final RibbonPoint p : guide) {
            final Anchor.Face f = (Anchor.Face) p.at();
            final String key = "surface/" + f.pos().getX() + "." + f.pos().getY() + "." + f.pos().getZ() + "." + f.face().getName();
            if (!faces.add(key)) continue;
            volumes.add(new PickVolume(key, new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F), PropPose.DEFAULT,
                    new PickShape.Box(new AABB(0, 0, 0, 1, 1 / 64.0, 1)), PickInput.hold(PickButton.ATTACK)));
        }
        final List<Drawing> drawings = List.of(
                new Drawing.Ribbon("guide", guide, 0.1F, 0x9060C0FF, List.of(), Layer.RIBBON),
                new Drawing.Ribbon("stroke", List.of(), 0.06F, 0xE0FFE040, List.of(), Layer.MARK));
        return new Scene(target, List.of(), drawings, volumes.size() > Scene.MAX_PICKS ? volumes.subList(0, Scene.MAX_PICKS) : volumes, Optional.empty());
    }

    /** The GeckoLib test prop at a face point, its block model a dripstone tip where GeckoLib is absent. */
    public static Scene geo(final TargetIdentity target, final Anchor.Face at) {
        final PropLine prop = PropLine.of("geo", new PropModel.Block(spike()), at, new PropPose(Vec3.ZERO, new Vector3f(), 0.5F, new Vec3(0.5, 0, 0.5)), SPIN)
                .withGeo(GEO);
        return new Scene(target, List.of(prop), List.of(), List.of(), Optional.empty());
    }

    /** A direction across a face, at right angles to {@code heading} (for the L's second leg). */
    static Direction across(final Direction face, final Direction heading) {
        for (final Direction d : Direction.values()) {
            if (d.getAxis() != face.getAxis() && d.getAxis() != heading.getAxis()) return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? d : d.getOpposite();
        }
        return heading;
    }

    /** Where the player's look lies along a face: the direction across it nearest the look; straight at a wall, up. */
    public static Direction heading(final Vec3 look, final Direction face) {
        final Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        final Vec3 onPlane = look.subtract(n.scale(look.dot(n)));
        if (onPlane.lengthSqr() < 0.04) return face.getAxis().isHorizontal() ? Direction.UP : Direction.NORTH;
        Direction best = Direction.UP;
        double bestDot = -2;
        for (final Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis()) continue;
            final double dot = onPlane.normalize().dot(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()));
            if (dot > bestDot) {
                bestDot = dot;
                best = d;
            }
        }
        return best;
    }
}
