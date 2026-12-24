package dev.acemagex.heddle.scene;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code /heddle test scene}, the watched round's server half (suite/heddle/docs/testing.md, 0.10.0), only under
 * the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}): the test scenes sent through {@code heddle:test_scene} to every player tracking the place,
 * and the test effect played through {@link HeddleApi#effects()}, the real {@code heddle:effect} path. Picks on the
 * scenes reach a {@link Handler}, which tells the picking player (and, for the watched scene, every player in the level)
 * in chat what was clicked, pressed, released or cancelled, by whom, where; a held stroke's samples are not told. Internal.
 */
public final class TestSceneCommand {

    /** The watched scene's ID, on both sides; also the server's pick handler's. */
    public static final ResourceLocation WATCHED = ResourceLocation.fromNamespaceAndPath("heddle", "test_scene");
    /** The client's own test scene's ID; its picks reach the same kind of handler, which tells only the picker. */
    public static final ResourceLocation LOCAL = ResourceLocation.fromNamespaceAndPath("heddle", "test_draw");

    private TargetIdentity shown;
    private ServerLevel shownIn;

    public void register(final CommandDispatcher<CommandSourceStack> d) {
        dev.acemagex.heddle.command.CommandPaths.underTest(d, 2, Commands.literal("scene").requires(s -> s.hasPermission(2))
                .then(Commands.literal("here").executes(c -> place(c, "here")))
                .then(Commands.literal("trace").executes(c -> place(c, "trace")))
                .then(Commands.literal("entity").executes(this::entity))
                .then(Commands.literal("effect").executes(this::effect)
                        // 0.26.0: any effect, by the same way a spell's goes: once, or for so many ticks
                        .then(Commands.argument("effect", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                .executes(c -> effect(c, net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "effect"), 0))
                                .then(Commands.argument("ticks", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1200))
                                        .executes(c -> effect(c, net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "effect"),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "ticks"))))))
                .then(Commands.literal("clear").executes(this::clear)));
    }

    private int place(final CommandContext<CommandSourceStack> c, final String what) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return fail(c, "Look at a block face first.");
        final ServerLevel level = player.serverLevel();
        final Anchor.Face at = AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation());
        final TargetIdentity target = TestScenes.atBlock(level.dimension(), b.getBlockPos());
        final Scene scene = what.equals("trace")
                ? TestScenes.trace(target, TestScenes.surface(level), at, TestScenes.heading(player.getLookAngle(), b.getDirection()))
                : TestScenes.here(target, TestScenes.surface(level), at, TestScenes.heading(player.getLookAngle(), b.getDirection()), level.getGameTime());
        clearShown();
        send(level, new ChunkPos(b.getBlockPos()), null, new ScenePayloads.TestScene(WATCHED, Optional.of(scene)));
        shown = target;
        shownIn = level;
        return ok(c, "Watched test scene (" + what + ") at " + b.getBlockPos().toShortString() + " " + b.getDirection().getName() + ", sent to every player tracking it.");
    }

    private int entity(final CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final Vec3 eye = player.getEyePosition();
        final Vec3 look = player.getLookAngle();
        final Optional<Entity> found = player.serverLevel().getEntities(player, new AABB(eye, eye).inflate(8), e -> !e.isSpectator()).stream()
                .filter(e -> e.getBoundingBox().inflate(0.3).clip(eye, eye.add(look.scale(8))).isPresent())
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
        if (found.isEmpty()) return fail(c, "Look at an entity within 8 blocks first.");
        final Entity e = found.get();
        final TargetIdentity target = TestScenes.onEntity(e.getUUID());
        clearShown();
        send(player.serverLevel(), e.chunkPosition(), e, new ScenePayloads.TestScene(WATCHED, Optional.of(TestScenes.onTop(target, e.getUUID(), e.getBbHeight(),
                player.serverLevel().getGameTime()))));
        shown = target;
        shownIn = player.serverLevel();
        return ok(c, "Watched test scene on " + e.getName().getString() + ", sent to every player tracking it.");
    }

    private int effect(final CommandContext<CommandSourceStack> c, final net.minecraft.resources.ResourceLocation id, final int ticks) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return fail(c, "Look at a block face first.");
        final EffectCall call = new EffectCall(id, TestScenes.atBlock(player.serverLevel().dimension(), b.getBlockPos()),
                AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation()), 0xFF9B4DFF, 1F).withSecond(0xFFC98A4B);
        final var run = ticks > 0 ? dev.acemagex.heddle.api.EffectRun.timed(call, ticks) : dev.acemagex.heddle.api.EffectRun.once(call);
        if (ticks > 0) HeddleApi.effects().start(player.serverLevel(), run);
        else HeddleApi.effects().play(player.serverLevel(), run);
        return ok(c, "Played " + id + " through heddle:effect_run" + (ticks > 0 ? " for " + ticks + " ticks." : "."));
    }

    private int effect(final CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return fail(c, "Look at a block face first.");
        final Anchor.Face at = AnchorFrames.faceAnchor(b.getBlockPos(), b.getDirection(), b.getLocation());
        final TargetIdentity target = TestScenes.atBlock(player.serverLevel().dimension(), b.getBlockPos());
        HeddleApi.effects().play(player.serverLevel(), new EffectCall(TestScenes.PHOTON, target, at, 0xFF40C0FF, 1F));
        return ok(c, "Played " + TestScenes.PHOTON + " through heddle:effect to every player tracking that block.");
    }

    private int clear(final CommandContext<CommandSourceStack> c) {
        clearShown();
        return ok(c, "Watched test scene cleared.");
    }

    private void clearShown() {
        if (shown == null || shownIn == null) return;
        final ScenePayloads.TestScene gone = new ScenePayloads.TestScene(WATCHED, Optional.empty());
        for (final ServerPlayer p : shownIn.players()) PacketDistributor.sendToPlayer(p, gone);
        shown = null;
        shownIn = null;
    }

    private static void send(final ServerLevel level, final ChunkPos chunk, final Entity entity, final ScenePayloads.TestScene payload) {
        final Set<ServerPlayer> to = new LinkedHashSet<>(level.getChunkSource().chunkMap.getPlayers(chunk, false));
        if (entity instanceof ServerPlayer sp) to.add(sp);
        for (final ServerPlayer p : to) PacketDistributor.sendToPlayer(p, payload);
    }

    private static int ok(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    /** The test scenes' pick handler: tells the picker (and for the watched scene, every player in the level) what was picked. */
    public static final class Handler implements PickHandler {
        private final boolean watched;

        public Handler(final boolean watched) {
            this.watched = watched;
        }

        @Override
        public void picked(final PickEvent event) {
            final PickReport r = event.report();
            if (r.phase() == dev.acemagex.heddle.api.PickPhase.SAMPLES) return;   // about ten a second while held: only clicks, presses, releases and cancels are told
            final PickSample s = r.samples().get(r.samples().size() - 1);
            final String where = s.at().map(TestSceneCommand::describe).orElse("off the volume");
            final Component line = Component.literal(String.format(Locale.ROOT, "[heddle] %s: %s %s %s, stroke %d, %d sample%s, last at %s (%s face, part %d, %d ms)",
                    event.player().getScoreboardName(), r.volume(), r.button().getSerializedName(), r.phase().getSerializedName(), r.stroke(),
                    r.samples().size(), r.samples().size() == 1 ? "" : "s", where, s.face().getName(), s.part(), s.millis()));
            if (watched) {
                for (final ServerPlayer p : event.player().serverLevel().players()) p.sendSystemMessage(line);
            } else {
                event.player().sendSystemMessage(line);
            }
        }
    }

    static String describe(final Anchor a) {
        return switch (a) {
            case Anchor.Face f -> String.format(Locale.ROOT, "%s %s u %.3f v %.3f", f.pos().toShortString(), f.face().getName(), f.u(), f.v());
            case Anchor.ZonePoint z -> String.format(Locale.ROOT, "zone offset %.2f %.2f %.2f", z.offset().x, z.offset().y, z.offset().z);
            case Anchor.EntityPoint e -> String.format(Locale.ROOT, "entity-local %.2f %.2f %.2f", e.local().x, e.local().y, e.local().z);
            case Anchor.Point p -> String.format(Locale.ROOT, "point %.2f %.2f %.2f", p.pos().x, p.pos().y, p.pos().z);
        };
    }

    /** Unused by the server; a target's ID for logs. */
    static String id(final TargetIdentity t) {
        return t.id() instanceof TargetId.OfEntity e ? e.uuid().toString() : t.asKey();
    }
}
