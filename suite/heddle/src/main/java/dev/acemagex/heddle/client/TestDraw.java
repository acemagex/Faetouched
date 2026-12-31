package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.SceneLook;
import dev.acemagex.heddle.api.client.TextSize;
import dev.acemagex.heddle.scene.ScenePayloads;
import dev.acemagex.heddle.scene.TestSceneCommand;
import dev.acemagex.heddle.scene.TestScenes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /heddle test draw}, the client test command (suite/heddle/docs/testing.md, 0.10.0), only under
 * the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}): the test scenes on this client alone, their picks answered here at once (a drive, a
 * pull-out, a growing stroke) and sent to the server's test handler; the watched scene {@code /heddle test scene} sends; the
 * hooks switched on and off. Client thread only. Internal.
 */
final class TestDraw {

    static final ResourceLocation LOCAL = TestSceneCommand.LOCAL;
    static final ResourceLocation WATCHED = TestSceneCommand.WATCHED;
    private static final double DRIVE_STEP = 0.1;
    private static final double DEEPEST = -0.3;

    private final SceneService scenes;
    private final EffectPlayer effects;
    private final Hooks hooks;
    private final OutlineService outlines;
    /** 0.27.0: what scenes in front of the world, and among the blocks, took of the last frames. */
    private final FrameCost inFront;
    private final FrameCost among;
    /** 0.15.0: the test face outline, or null. */
    private dev.acemagex.heddle.api.client.FaceOutlineHandle facesShown;
    /** 0.18.2: the block outline {@code faces over} lays on top, or null. */
    private dev.acemagex.heddle.api.client.OutlineHandle flashShown;
    private TargetIdentity shown;
    private boolean reportPicks = true;
    /** The samples of the trace being drawn, and the guide's points in the world. */
    private final List<Vec3> traced = new ArrayList<>();
    private List<Vec3> guide = List.of();
    private long meterStart;

    TestDraw(final SceneService scenes, final EffectPlayer effects, final Hooks hooks, final OutlineService outlines, final FrameCost inFront, final FrameCost among) {
        this.scenes = scenes;
        this.effects = effects;
        this.hooks = hooks;
        this.outlines = outlines;
        this.inFront = inFront;
        this.among = among;
    }

    void register(final CommandDispatcher<CommandSourceStack> d) {
        dev.acemagex.heddle.command.CommandPaths.underTest(d, 0, Commands.literal("draw")
                .then(Commands.literal("here").executes(c -> here(c, false, true)))
                .then(Commands.literal("trace").executes(c -> here(c, true, true)))
                .then(Commands.literal("entity").executes(this::entity))
                .then(Commands.literal("geo").executes(c -> geo(c, SceneLook.USUAL)).then(Commands.literal("tint").executes(c -> geo(c, SceneLook.USUAL.withTint(TINT_ARGB)))))
                .then(Commands.literal("effect").executes(this::effect))
                // 0.11.0: a free point, a line between two points and a timed run on the player (suite/heddle/docs/testing.md)
                .then(Commands.literal("point").executes(c -> point(c, 0)).then(Commands.literal("colour").executes(c -> point(c, TEST_COLOUR)))
                        .then(Commands.literal("photon").executes(this::pointPhoton)))
                .then(Commands.literal("beam").executes(this::beam))
                .then(Commands.literal("line").executes(c -> line(c, 0)).then(Commands.literal("colour").executes(c -> line(c, TEST_COLOUR))))
                .then(Commands.literal("timed").executes(c -> timed(c, 0)).then(Commands.literal("colour").executes(c -> timed(c, TEST_COLOUR)))
                        .then(Commands.literal("stop").executes(this::timedStop)))
                .then(Commands.literal("hooks")
                        .executes(c -> ok(c, "Hooks: " + hooks.describe() + "."))
                        .then(Commands.literal("on").executes(c -> setHooks(c, true)))
                        .then(Commands.literal("off").executes(c -> setHooks(c, false))))
                .then(Commands.literal("pick").executes(c -> {
                    reportPicks = !reportPicks;
                    return ok(c, "Pick reports in chat " + (reportPicks ? "on" : "off") + ".");
                }))
                // 0.19.0 (B-219): darkening beside a plain tint
                .then(Commands.literal("dark").executes(this::dark))
                // 0.25.0: words on the face, on nothing and in the air
                .then(Commands.literal("text").executes(this::text))
                // 0.27.0: a small ring in front of the world, and the same among the blocks beside it
                .then(Commands.literal("front").executes(c -> front(c, SceneLook.FRONT, false))
                        .then(Commands.literal("usual").executes(c -> front(c, SceneLook.USUAL, false)))
                        .then(Commands.literal("nine").executes(c -> front(c, SceneLook.FRONT, true))
                                .then(Commands.literal("usual").executes(c -> front(c, SceneLook.USUAL, true))))
                        // 0.33.0: the same ring under a blue tint, solid and at half its alpha
                        .then(Commands.literal("tint").executes(c -> front(c, SceneLook.FRONT.withTint(TINT_ARGB), false))
                                .then(Commands.literal("half").executes(c -> front(c, SceneLook.FRONT.withTint(TINT_ARGB).withAlpha(0.5F), false)))
                                .then(Commands.literal("usual").executes(c -> front(c, SceneLook.USUAL.withTint(TINT_ARGB), false))))
                        .then(Commands.literal("cost").executes(c -> ok(c, String.format(Locale.ROOT,
                                "Scenes took, in the middle one of the last frames: in front %.3f ms (%d frames), among the blocks %.3f ms (%d frames). The processor's part only.",
                                inFront.middle(), inFront.frames(), among.middle(), among.frames())))))
                // 0.17.1 (B-200): the HUD row's test bar, off until asked for (testing.md, section 4)
                .then(Commands.literal("hud")
                        .executes(c -> ok(c, "HUD test bar: " + (TestHudPieces.barShown ? "on" : "off") + "."))
                        .then(Commands.literal("on").executes(c -> hudBar(c, true)))
                        .then(Commands.literal("off").executes(c -> hudBar(c, false))))
                // 0.15.0 (B-185): a face-set outline on the blocks like the one looked at (an ore vein shows the real look)
                .then(edgeWords(Commands.literal("faces").executes(c -> faces(c, false, NEAR)), false)
                        .then(edgeWords(Commands.literal("grid").executes(c -> faces(c, true, NEAR)), true))
                        // 0.18.2 (B-207): what must lie over the outline, on it
                        .then(Commands.literal("over").executes(this::facesOver))
                        .then(Commands.literal("off").executes(c -> {
                            if (flashShown != null) clear();
                            removeFaces();
                            return ok(c, "Face outline taken away.");
                        })))
                .then(Commands.literal("clear").executes(c -> {
                    clear();
                    removeFaces();
                    return ok(c, "Test scenes cleared.");
                })));
    }

    private static int hudBar(final CommandContext<CommandSourceStack> c, final boolean on) {
        TestHudPieces.barShown = on;
        return ok(c, "HUD test bar " + (on ? "on (until the game closes, or /heddle test draw hud off)." : "off."));
    }

    /** The colour of the test face outline: a warm gold, thin, seen through blocks. */
    static final int FACES_ARGB = 0xFFFFC040;
    /** How many connected blocks the test outline takes at most, and how far from the block looked at. */
    static final int FACES_MEMBERS = 64;
    static final int FACES_RADIUS = 8;

    private static final dev.acemagex.heddle.api.client.FaceOutline.Edges NEAR = dev.acemagex.heddle.api.client.FaceOutline.Edges.NEAR;

    /** 0.17.0: {@code near}, {@code facing} and {@code all} after {@code faces} or {@code faces grid}: which edges are drawn. */
    private com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> edgeWords(
            final com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> node, final boolean grid) {
        for (final dev.acemagex.heddle.api.client.FaceOutline.Edges e : dev.acemagex.heddle.api.client.FaceOutline.Edges.values()) {
            node.then(Commands.literal(e.name().toLowerCase(Locale.ROOT)).executes(c -> faces(c, grid, e)));
        }
        return node;
    }

    /**
     * {@code /heddle test draw faces [grid] [near|facing|all]}: the blocks connected (by faces) to the one looked at and the same
     * block, at most 64 within 8 blocks of it, and of them every face whose neighbour is air, outlined through blocks;
     * {@code grid} draws the joins between flat faces too; {@code near} (the default since 0.17.0) only the frontmost
     * edges, {@code facing} every edge of a face turned to you, {@code all} every edge. Says how many blocks, faces and
     * edges, so a miss is not silent.
     */
    private int faces(final CommandContext<CommandSourceStack> c, final boolean grid, final dev.acemagex.heddle.api.client.FaceOutline.Edges which) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null) return fail(c, "Look at a block first.");
        final net.minecraft.core.BlockPos start = b.getBlockPos();
        final net.minecraft.world.level.block.Block kind = mc.level.getBlockState(start).getBlock();
        final java.util.Set<net.minecraft.core.BlockPos> members = new java.util.LinkedHashSet<>();
        final java.util.ArrayDeque<net.minecraft.core.BlockPos> open = new java.util.ArrayDeque<>();
        open.add(start);
        members.add(start);
        while (!open.isEmpty() && members.size() < FACES_MEMBERS) {
            final net.minecraft.core.BlockPos p = open.poll();
            for (final net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                final net.minecraft.core.BlockPos n = p.relative(d);
                if (members.size() >= FACES_MEMBERS || members.contains(n) || !n.closerThan(start, FACES_RADIUS)) continue;
                if (mc.level.getBlockState(n).getBlock() != kind) continue;
                members.add(n);
                open.add(n);
            }
        }
        final java.util.Set<dev.acemagex.heddle.api.BlockFace> faces = new java.util.LinkedHashSet<>();
        for (final net.minecraft.core.BlockPos p : members) {
            for (final net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                if (mc.level.getBlockState(p.relative(d)).isAir()) faces.add(new dev.acemagex.heddle.api.BlockFace(p, d));
            }
        }
        final dev.acemagex.heddle.api.client.FaceOutline outline = new dev.acemagex.heddle.api.client.FaceOutline(faces, FACES_ARGB,
                dev.acemagex.heddle.api.client.OutlineWidth.THIN, true, grid, which);
        removeFaces();
        facesShown = outlines.showFaces(outline);
        final int edges = FaceEdges.edges(faces, grid).size();
        final String shown = switch (which) {
            case NEAR -> "the frontmost";
            case FACING -> "those of faces turned to you";
            case ALL -> "all";
        };
        return ok(c, String.format(Locale.ROOT, "Face outline (%s, %s edges) on %d %s: %d open faces, %d edges in all.%s",
                grid ? "every face's edges" : "where the surface turns", shown,
                members.size(), kind.getName().getString(), faces.size(), edges, faces.isEmpty() ? " No face is open to air: dig one open." : ""));
    }

    /**
     * 0.18.2 (B-207): {@code /heddle test draw faces over}: the outline of {@code faces}, with the test scene (a spike, a
     * ribbon, a crack, a meter) on the face looked at and a blue block outline round its block: none may have a gold
     * line over it.
     */
    private int facesOver(final CommandContext<CommandSourceStack> c) {
        if (here(c, false, false) == 0 || faces(c, false, NEAR) == 0) return 0;
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult b)) return 0;
        // the spike without its pick: hovered, it would wear the pick's own yellow box, too like the gold lines to judge
        scenes.get(LOCAL, shown).ifPresent(h -> scenes.put(LOCAL, h.scene().withProps(h.scene().props().stream()
                .map(p -> new PropLine(p.key(), p.model(), p.geo(), p.at(), p.pose(), p.move(), p.state(), p.alpha(), Optional.empty(), p.entity())).toList())));
        flashShown = outlines.show(new dev.acemagex.heddle.api.client.BlockOutline(b.getBlockPos(), FLASH_ARGB, dev.acemagex.heddle.api.client.OutlineWidth.MEDIUM, true));
        return ok(c, "The spike, the pink ribbon and the blue block outline should each lie over the gold lines. /heddle test draw faces off takes it all away.");
    }

    /** The tint of {@code front tint}: blue, a little over half its strength. */
    static final int TINT_ARGB = 0x9040A0FF;

    /** The colour of the block outline {@code faces over} lays on top: blue, unlike the gold. */
    static final int FLASH_ARGB = 0xFF40C0FF;

    private void removeFaces() {
        if (flashShown != null) flashShown.remove();
        flashShown = null;
        if (facesShown != null) facesShown.remove();
        facesShown = null;
    }

    /**
     * 0.19.0 (B-219): {@code /heddle test draw dark}: {@link TestScenes#dark} at the face looked at; one for each block,
     * so two kinds of rock can be seen side by side.
     */
    private int dark(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null || mc.player == null) {
            return fail(c, "Look at a block face first.");
        }
        final Anchor.Face at = AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation());
        scenes.put(LOCAL, TestScenes.dark(TestScenes.atBlock(mc.level.dimension(), b.getBlockPos()), TestScenes.surface(mc.level), at,
                TestScenes.heading(mc.player.getLookAngle(), b.getDirection())));
        return ok(c, "Side by side: a crack, a plain brown tint, darkened by 25%, 45% and 65%, darkened toward the brown, a pale line darkened in its middle over a plain crack; a gold line across them all."
                + " Run it on another block too and both stay; /heddle test draw clear takes them away.");
    }

    /**
     * 0.25.0: {@code /heddle test draw text}: {@link TestScenes#text} at the face looked at, and under its label and to the right
     * of it two more, placed by {@code Scenes.size}: their sheets should meet with a thin gap between them.
     */
    private int text(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null || mc.player == null) {
            return fail(c, "Look at a block face first.");
        }
        final Anchor.Face at = AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation());
        final Vec3 air = at.world().add(Vec3.atLowerCornerOf(b.getDirection().getNormal()).scale(0.9)).add(0, 0.4, 0);
        final Vec3 way = mc.player.getEyePosition().subtract(air);
        final float yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z));
        final Drawing.Text label = TestScenes.label("label", mc.level.dimension(), air, yaw, Component.literal("A label too long for one row"));
        final TextSize size = scenes.size(label);
        final Scene scene = TestScenes.text(TestScenes.atBlock(mc.level.dimension(), b.getBlockPos()), TestScenes.surface(mc.level), at, label);
        final List<Drawing> all = new ArrayList<>(scene.drawings());
        all.add(TestScenes.label("under", mc.level.dimension(), air.subtract(0, size.height() + 0.01, 0), yaw, Component.literal("Right under it")));
        final Drawing.Text beside = TestScenes.label("beside", mc.level.dimension(), air, yaw, Component.literal("4 mana")).withCentred(false);
        final double right = size.right() + 0.01 - scenes.size(beside).left();
        all.add(beside.withPose(beside.pose().withOffset(TestScenes.turned(beside, new Vec3(right, 0, 0)))));
        scenes.put(LOCAL, scene.withDrawings(all));
        return ok(c, String.format(Locale.ROOT, "A page on the face over a gold line, two see-through lines above it, and in the air a label of %d rows (%.2f by %.2f blocks), one right under it, one right beside it and one behind it."
                + " /heddle test draw clear takes them away.", size.rows(), size.width(), size.height()));
    }

    /**
     * 0.27.0: {@code /heddle test draw front [nine] [usual]}: {@link TestScenes#ring} two and a half blocks ahead, in front of the
     * world and in full light, or as any scene is drawn. It stays there: put a wall, water or a creature before it.
     */
    private int front(final CommandContext<CommandSourceStack> c, final SceneLook look, final boolean nine) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        clear();
        inFront.clear();
        among.clear();
        final Vec3 way = mc.player.getLookAngle();
        final float yaw = (float) Math.toDegrees(Math.atan2(-way.x, -way.z));
        scenes.put(LOCAL, TestScenes.ring(mc.level.dimension(), mc.player.getEyePosition().add(way.scale(2.5)), yaw, nine), look);
        return ok(c, "A ring of " + (nine ? "nine enchanted swords" : "an enchanted sword, a block and a grey apple, each before a dark sheet and over its price")
                + (look.front() ? ": nothing in the world covers it, not a wall either." : ", drawn as any scene is.") + " /heddle test draw front cost says what it takes, /heddle test draw clear takes it away.");
    }

    /** {@code clicks}: whether the prop takes clicks, so the answer says so ({@code faces over} takes them away). */
    private int here(final CommandContext<CommandSourceStack> c, final boolean trace, final boolean clicks) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null || mc.player == null) {
            return fail(c, "Look at a block face first.");
        }
        clear();
        final Anchor.Face at = AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation());
        final TargetIdentity target = TestScenes.atBlock(mc.level.dimension(), b.getBlockPos());
        final Scene scene = trace ? TestScenes.trace(target, TestScenes.surface(mc.level), at, TestScenes.heading(mc.player.getLookAngle(), b.getDirection()))
                : TestScenes.here(target, TestScenes.surface(mc.level), at, TestScenes.heading(mc.player.getLookAngle(), b.getDirection()), mc.level.getGameTime());
        scenes.put(LOCAL, scene);
        shown = target;
        meterStart = mc.level.getGameTime();
        if (trace) {
            guide = scene.drawing("guide").map(d -> worldPoints(((Drawing.Ribbon) d).points())).orElse(List.of());
            return ok(c, "Trace: hold the attack key on the face and follow the blue guide (" + guide.size() + " points); let go to be scored.");
        }
        effects.play(new EffectCall(TestScenes.BURST, target, at, 0xFF40C0FF, 1F));
        final int corners = corners(((Drawing.Ribbon) scene.drawing("ribbon").orElseThrow()).points());
        return ok(c, "Test scene at " + b.getBlockPos().toShortString() + " " + b.getDirection().getName() + ": a prop (" + (clicks ? "left-click drives it, right-click pulls it out" : "it takes no clicks here") + "),"
                + " a crack, a ribbon with " + corners + " corners, a meter, the test effect. Hooks: " + hooks.describe() + ".");
    }

    private int entity(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof EntityHitResult e) || mc.level == null) return fail(c, "Look at an entity first (a minecart or a mob).");
        clear();
        final Entity entity = e.getEntity();
        final TargetIdentity target = TestScenes.onEntity(entity.getUUID());
        scenes.put(LOCAL, TestScenes.onTop(target, entity.getUUID(), entity.getBbHeight(), mc.level.getGameTime()));
        shown = target;
        meterStart = mc.level.getGameTime();
        return ok(c, "Test scene riding " + entity.getName().getString() + ": push it or ride it, the prop, crack, ribbon and meter should stay on its top.");
    }

    private int geo(final CommandContext<CommandSourceStack> c, final SceneLook look) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null) return fail(c, "Look at a block face first.");
        clear();
        final TargetIdentity target = TestScenes.atBlock(mc.level.dimension(), b.getBlockPos());
        scenes.put(LOCAL, TestScenes.geo(target, AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation())), look);
        shown = target;
        return ok(c, "GeckoLib test prop: " + (hooks.geo().isPresent() ? "drawn by GeckoLib (a spinning placeholder cube)" : "GeckoLib absent or hooks off: the block model") + ".");
    }

    private int effect(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null) return fail(c, "Look at a block face first.");
        final TargetIdentity target = TestScenes.atBlock(mc.level.dimension(), b.getBlockPos());
        effects.play(new EffectCall(TestScenes.PHOTON, target, AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation()), 0xFF40C0FF, 1F));
        return ok(c, "Played " + TestScenes.PHOTON + " here (" + (hooks.effects().isPresent() ? "Photon, if it has the effect file" : "particles: Photon absent or hooks off") + ").");
    }

    // ---------- 0.11.0: effect runs ----------

    /** A colour unlike the test burst's own (a warm orange), so a coloured run is told from an uncoloured one. */
    static final int TEST_COLOUR = 0xFFFF8020;
    private dev.acemagex.heddle.api.client.ClientEffectHandle timedRun;

    private static String colourWord(final int argb) {
        return argb == 0 ? "in its own colours" : "in orange (its dust: the test burst names no Photon effect)";
    }

    /** A free point in mid-air, two blocks in front of the eye. */
    private int point(final CommandContext<CommandSourceStack> c, final int argb) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        final Vec3 at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(2));
        effects.play(dev.acemagex.heddle.api.EffectRun.once(EffectCall.at(TestScenes.BURST, new Anchor.Point(mc.level.dimension(), at)).withColour(argb)));
        return ok(c, String.format(Locale.ROOT, "Played %s at a free point (%.1f %.1f %.1f), %s.", TestScenes.BURST, at.x, at.y, at.z, colourWord(argb)));
    }

    /** The Photon test effect (heddle:test_photon) in orange at a free point: what photon_colour changes. */
    private int pointPhoton(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        final Vec3 at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(3));
        effects.play(dev.acemagex.heddle.api.EffectRun.once(EffectCall.at(TestScenes.PHOTON, new Anchor.Point(mc.level.dimension(), at)).withColour(TEST_COLOUR)));
        return ok(c, "Played " + TestScenes.PHOTON + " in orange at a free point: " + (ClientConfig.photonTint() && hooks.effects().isPresent()
                ? "photon_colour on, so Photon's effect, tinted, if it plays" : "photon_colour off or Photon absent, so its vanilla particles (crit: no colour)") + ".");
    }

    /** A timed run from you to the point the crosshair hits, for 10 seconds: it follows you (what photon_beams changes). */
    private int beam(final CommandContext<CommandSourceStack> c) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        if (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS) return fail(c, "Look at a block a few blocks away first.");
        if (timedRun != null) timedRun.stop();
        final Anchor.EntityPoint you = new Anchor.EntityPoint(mc.player.getUUID(), -1, new Vec3(0, 1.2, 0), new Vec3(0, 1, 0));
        final EffectCall call = EffectCall.at(TestScenes.BURST, you).withColour(TEST_COLOUR);
        timedRun = effects.start(new dev.acemagex.heddle.api.EffectRun(call, java.util.Optional.of(new Anchor.Point(mc.level.dimension(), mc.hitResult.getLocation())), 200));
        return ok(c, "Started a run from you to that point for 10 seconds (" + (ClientConfig.photonBeam() && hooks.effects().isPresent()
                ? "photon_beams on: a Photon beam built in code" : "photon_beams off or Photon absent: a line of particles, redrawn as you move")
                + "); walk about: its near end should follow you. /heddle test draw timed stop ends it.");
    }

    /** A line from just below the eye to what the crosshair hits (or 8 blocks out). */
    private int line(final CommandContext<CommandSourceStack> c, final int argb) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        final Vec3 from = mc.player.getEyePosition().add(0, -0.4, 0).add(mc.player.getLookAngle().scale(0.8));
        final Vec3 to = mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS ? mc.hitResult.getLocation()
                : mc.player.getEyePosition().add(mc.player.getLookAngle().scale(8));
        final EffectCall call = EffectCall.at(TestScenes.BURST, new Anchor.Point(mc.level.dimension(), from)).withColour(argb);
        effects.play(dev.acemagex.heddle.api.EffectRun.between(call, new Anchor.Point(mc.level.dimension(), to)));
        return ok(c, String.format(Locale.ROOT, "Played a line of %s, %.1f blocks, %s (%s).", TestScenes.BURST, from.distanceTo(to), colourWord(argb),
                ClientConfig.photonBeam() ? "photon_beams on: a Photon beam for a quarter second, if Photon is installed; /heddle test draw beam holds one" : "particles along it"));
    }

    /** A timed run on the player for 10 seconds, following them. */
    private int timed(final CommandContext<CommandSourceStack> c, final int argb) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return fail(c, "No world.");
        if (timedRun != null) timedRun.stop();
        final Anchor.EntityPoint on = new Anchor.EntityPoint(mc.player.getUUID(), -1, new Vec3(0, 1, 0), new Vec3(0, 1, 0));
        timedRun = effects.start(dev.acemagex.heddle.api.EffectRun.timed(EffectCall.at(TestScenes.BURST, on).withColour(argb), 200));
        return ok(c, "Started " + TestScenes.BURST + " on you for 10 seconds, " + colourWord(argb) + "; walk about: it should follow you. /heddle test draw timed stop ends it.");
    }

    private int timedStop(final CommandContext<CommandSourceStack> c) {
        if (timedRun == null || !timedRun.live()) return fail(c, "No timed run playing.");
        timedRun.stop();
        return ok(c, "Stopped the timed run.");
    }

    private int setHooks(final CommandContext<CommandSourceStack> c, final boolean on) {
        hooks.setOn(on);
        return ok(c, "Hooks " + (on ? "on" : "off") + ": " + hooks.describe() + ".");
    }

    void clear() {
        scenes.removeAll(LOCAL);
        shown = null;
        traced.clear();
        guide = List.of();
    }

    /** Each client tick: the meter starts again every 3 s. */
    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (shown == null || mc.level == null) return;
        final long now = mc.level.getGameTime();
        if (now - meterStart < 60) return;
        meterStart = now;
        scenes.get(LOCAL, shown).ifPresent(h -> h.meterFill("meter", new Drawing.MeterFill.Timed(now, 60, 0F, 1F)));
    }

    /** The watched scene from the server: shown, or taken away. */
    void watched(final ScenePayloads.TestScene s) {
        if (s.scene().isPresent()) {
            scenes.removeAll(WATCHED);
            scenes.put(WATCHED, s.scene().get());
            final Optional<Drawing> g = s.scene().get().drawing("guide");
            if (g.isPresent()) guide = worldPoints(((Drawing.Ribbon) g.get()).points());
        } else {
            scenes.removeAll(WATCHED);
        }
    }

    SceneListener listener() {
        return new SceneListener() {
            @Override
            public void picked(final ClientPick p) {
                onPick(LOCAL, p, true);
            }
        };
    }

    SceneListener watchedListener() {
        return new SceneListener() {
            @Override
            public void hover(final ClientHover h) {
                // nothing: the watched round is judged by the server's chat lines
            }

            @Override
            public void picked(final ClientPick p) {
                onPick(WATCHED, p, false);
            }
        };
    }

    private void onPick(final ResourceLocation id, final ClientPick p, final boolean local) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final Optional<SceneHandle> h = scenes.get(id, p.target());
        if (h.isEmpty()) return;
        if (p.volume().equals("prop") && p.phase() == PickPhase.CLICK && local) {
            final PropLine prop = h.get().scene().prop("prop").orElseThrow();
            final long now = mc.level.getGameTime();
            final double out = prop.move().map(m -> m.at(prop.pose(), now).offset().y).orElse(prop.pose().offset().y);
            final PropLine moved = p.button() == PickButton.ATTACK
                    ? prop.changeTo("driven", TestScenes.REST.withOffset(new Vec3(0, Math.max(DEEPEST, out - DRIVE_STEP), 0)), now, 4, Ease.OUT_CUBIC)
                    : prop.withMove(new dev.acemagex.heddle.api.PropMove(TestScenes.REST.withOffset(new Vec3(0, 0.6, 0)), now, 8, Ease.OUT_CUBIC))
                            .changeTo("set", TestScenes.REST, now, 8, Ease.OUT_CUBIC);
            scenes.put(LOCAL, h.get().scene().withProps(List.of(moved)));
        }
        if (p.volume().startsWith("surface/")) {
            if (p.phase() == PickPhase.PRESS) traced.clear();
            final List<RibbonPoint> on = new ArrayList<>();
            for (final PickSample s : p.samples()) {
                if (s.at().isEmpty()) continue;
                on.add(new RibbonPoint(s.at().get()));
                if (s.at().get() instanceof Anchor.Face f) traced.add(f.world());
            }
            h.get().ribbon("stroke").ifPresent(r -> r.append(on));
            if (p.phase() == PickPhase.RELEASE || p.phase() == PickPhase.CANCEL) score(p.phase());
        }
        if (reportPicks && local) {
            final PickSample last = p.samples().get(p.samples().size() - 1);
            say(String.format(Locale.ROOT, "[heddledraw] %s %s %s, stroke %d, %d sample%s, last %s", p.volume(), p.button().getSerializedName(),
                    p.phase().getSerializedName(), p.stroke(), p.samples().size(), p.samples().size() == 1 ? "" : "s",
                    last.at().map(TestDraw::describe).orElse("off the volume")));
        }
    }

    private void score(final PickPhase how) {
        if (guide.size() < 2 || traced.isEmpty()) {
            say("[heddledraw] trace " + how.getSerializedName() + ": no samples on the surface.");
            return;
        }
        int near = 0;
        double worst = 0;
        for (final Vec3 p : traced) {
            final double d = distanceToPath(p, guide);
            if (d <= 0.15) near++;
            worst = Math.max(worst, d);
        }
        say(String.format(Locale.ROOT, "[heddledraw] trace %s: %d of %d samples within 0.15 of the guide; the furthest %.2f blocks off.",
                how.getSerializedName(), near, traced.size(), worst));
    }

    private static double distanceToPath(final Vec3 p, final List<Vec3> path) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < path.size(); i++) {
            final Vec3 a = path.get(i - 1);
            final Vec3 b = path.get(i);
            final Vec3 ab = b.subtract(a);
            final double len2 = ab.lengthSqr();
            final double t = len2 < 1e-12 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len2));
            best = Math.min(best, p.distanceTo(a.add(ab.scale(t))));
        }
        return best;
    }

    private static List<Vec3> worldPoints(final List<RibbonPoint> points) {
        final List<Vec3> out = new ArrayList<>();
        for (final RibbonPoint p : points) if (p.at() instanceof Anchor.Face f) out.add(f.world());
        return out;
    }

    private static int corners(final List<RibbonPoint> points) {
        int n = 0;
        for (int i = 1; i < points.size(); i++) {
            if (points.get(i - 1).at() instanceof Anchor.Face a && points.get(i).at() instanceof Anchor.Face b && a.face() != b.face()) n++;
        }
        return n;
    }

    private static String describe(final Anchor a) {
        return switch (a) {
            case Anchor.Face f -> String.format(Locale.ROOT, "%s %s u %.3f v %.3f", f.pos().toShortString(), f.face().getName(), f.u(), f.v());
            case Anchor.ZonePoint z -> String.format(Locale.ROOT, "zone %.2f %.2f %.2f", z.offset().x, z.offset().y, z.offset().z);
            case Anchor.EntityPoint e -> String.format(Locale.ROOT, "entity-local %.2f %.2f %.2f", e.local().x, e.local().y, e.local().z);
            case Anchor.Point p -> String.format(Locale.ROOT, "point %.2f %.2f %.2f", p.pos().x, p.pos().y, p.pos().z);
        };
    }

    private static void say(final String text) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), false);
    }

    private static int ok(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
