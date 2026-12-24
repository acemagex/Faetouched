package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.pollard.fell.SawPicks;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.rules.Aim;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A tree somebody is felling, as everybody near by sees it: where it would come down, its notch, and the back cut going
 * through. It is drawn anew when Stint tells of a change, and each tick only while somebody saws, since then the time alone
 * says how deep the cut is. With no such tree about it does nothing.
 */
final class FellingView implements StepClient<SawStep.Hold>, SceneListener {

    static final FellingView INSTANCE = new FellingView();

    private static final String CUT = "cut";
    private static final int STRIP = 0x70FFE0A0;
    private static final int PULLED = 0xFF8060;
    private static final int PULLED_MOST = 0x60;
    private static final double STRIP_WIDE = 0.4;
    private static final int GUIDE = 0xC0F2E2B0;
    private static final double LINE = 0.05;
    private static final double KERF = 0.07;
    /** The rows of dark that make up the mouth of the notch. */
    private static final int ROWS = 8;
    private static final float NOTCH_DARK = 0.62F;
    private static final float KERF_DARK = 0.85F;
    /** The share of the trunk a back cut goes through before nothing is left: the notch has taken the rest. */
    private static final double THROUGH = 0.7;
    private static final double AROUND = 0.16;
    private static final double CLEAR = 0.05;
    /** The least ticks between two sounds of an axe or a saw. */
    private static final int STROKE = 6;

    /** One tree being felled, and what was read of the world for it: its bark, how tall it is, and the ground on the sides it may fall to. */
    private static final class Work {
        private final TargetIdentity tree;
        private final Bark bark;
        private final int tall;
        private final Map<Direction, List<Vec3>> ground = new EnumMap<>(Direction.class);
        private int strokes;
        private long sounded;
        /** The back cut while somebody saws, else null. */
        private SawStep.Shown sawn;

        private Work(final TargetIdentity tree, final Bark bark, final int tall, final int strokes) {
            this.tree = tree;
            this.bark = bark;
            this.tall = tall;
            this.strokes = strokes;
        }

        private List<Vec3> ground(final Level level, final Direction way) {
            return ground.computeIfAbsent(way, w -> Lines.ground(level, bark, w, tall));
        }
    }

    private final Map<TargetIdentity, Work> works = new HashMap<>();

    private FellingView() {
    }

    // ---- what Stint tells --------------------------------------------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final Minecraft mc = Minecraft.getInstance();
        final ClientRecord stint = q.record();
        final BlockPos base = stint.members().get(0);
        final Optional<Bark> bark = mc.level == null || !mc.level.isLoaded(base) ? Optional.empty() : Trunk.seen(mc.level, base);
        if (mc.player == null || bark.isEmpty()) {
            forgotten(q);
            return;
        }
        final Optional<Notch> notch = Notch.of(stint);
        // strokes made before this client saw the tree are not heard now
        final Work work = works.compute(stint.identity(), (tree, w) -> w != null && w.bark.equals(bark.get()) ? w
                : new Work(tree, bark.get(), Lines.tall(mc.level, base), notch.map(Notch::strokes).orElse(0)));
        notch.ifPresent(n -> {
            if (n.strokes() > work.strokes) heard(mc.level, work, PollardSounds.CHOP.get(), bark.get().at(n.side(), 0, (Bark.FLOOR + Bark.TOP) / 2, 0), 1F);
            work.strokes = n.strokes();
        });
        final Optional<SawStep.Shown> saw = SawStep.Shown.read(q.step().shown());
        work.sawn = saw.filter(SawStep.Shown::sawing).orElse(null);

        final List<Drawing> lines = new ArrayList<>();
        notch.ifPresent(n -> {
            strips(mc.level, work, n, lines);
            if (n.cut()) mouth(mc.level, work.bark, n.side(), lines);
        });
        saw.ifPresent(s -> {
            if (open(q.step())) lines.add(Lines.across("guide", mc.level, work.bark, s.side(), -work.bark.half(), work.bark.half(), Bark.BACK, LINE, GUIDE, Layer.DECAL, Blend.TINT));
            lines.addAll(kerf(mc.level, work.bark, s, mc.level.getGameTime()));
        });
        final boolean mine = stint.holders().contains(mc.player.getUUID());
        final List<PickVolume> picks = mine && open(q.step()) ? saw.map(s -> List.of(cut(work.bark, s.side()))).orElse(List.of()) : List.of();
        if (lines.isEmpty() && picks.isEmpty()) HeddleClientApi.scenes().remove(SawPicks.SCENE, stint.identity());
        else HeddleClientApi.scenes().put(SawPicks.SCENE, Scene.of(stint.identity()).withDrawings(lines).withPicks(picks));
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        works.remove(q.record().identity());
        HeddleClientApi.scenes().remove(SawPicks.SCENE, q.record().identity());
    }

    void clear() {
        works.clear();
        HeddleClientApi.scenes().removeAll(SawPicks.SCENE);
    }

    private static boolean open(final ClientStep step) {
        return step.state() == StepState.PENDING;
    }

    /** While somebody saws: the cut a little deeper, and its sound and dust. */
    void tick(final Level level) {
        for (final Work work : works.values()) {
            if (work.sawn == null) continue;
            final Direction side = work.sawn.side();
            final Vec3 at = work.bark.at(side, 0, Bark.BACK, 0.05);
            HeddleClientApi.scenes().get(SawPicks.SCENE, work.tree).ifPresent(scene -> kerf(level, work.bark, work.sawn, level.getGameTime()).forEach(scene::putDrawing));
            if (heard(level, work, PollardSounds.SAW.get(), at, 1.1F)) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(work.bark.base())), at.x, at.y, at.z, side.getStepX() * 0.05, 0, side.getStepZ() * 0.05);
            }
        }
    }

    private static boolean heard(final Level level, final Work work, final SoundEvent sound, final Vec3 at, final float pitch) {
        final long now = level.getGameTime();
        if (now - work.sounded < STROKE) return false;
        work.sounded = now;
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, 0.8F, pitch * (0.95F + 0.1F * level.random.nextFloat()), false);
        return true;
    }

    // ---- what is drawn -------------------------------------------------------------------------------------------------

    /** Where it comes down; and, fainter the truer the notch gets, where its lean would pull it round to. */
    private static void strips(final Level level, final Work work, final Notch notch, final List<Drawing> out) {
        final Aim aim = notch.aim(Lean.at(work.bark.base()));
        strip("strip", level, work.ground(level, notch.side()), STRIP, out);
        final double pulled = aim.pulled();
        if (pulled > 0) strip("pulled", level, work.ground(level, aim.round()), (int) Math.ceil(PULLED_MOST * pulled) << 24 | PULLED, out);
    }

    private static void strip(final String key, final Level level, final List<Vec3> ground, final int argb, final List<Drawing> out) {
        if (ground.size() > 1) out.add(Lines.onGround(key, level, ground, STRIP_WIDE, argb));
    }

    /** The mouth of the notch: the wood between its two cuts is gone. */
    private static void mouth(final Level level, final Bark bark, final Direction side, final List<Drawing> out) {
        final double high = (Bark.TOP - Bark.FLOOR) / ROWS;
        for (int row = 0; row < ROWS; row++) {
            final double share = (row + 0.5) / ROWS;
            out.add(Lines.across("mouth." + row, level, bark, side, -bark.half(), bark.half() - bark.wide() * share, Bark.FLOOR + (Bark.TOP - Bark.FLOOR) * share, high,
                    Blend.dark(NOTCH_DARK), Layer.DECAL, Blend.DARKEN));
        }
    }

    /** The back cut: right across the side it is made from, and as deep as it is by now on the two sides beside it. */
    private static List<Drawing> kerf(final Level level, final Bark bark, final SawStep.Shown saw, final long now) {
        final double deep = (1 - saw.hinge(now)) * THROUGH * bark.wide();
        if (deep <= 0) return List.of();
        final int dark = Blend.dark(KERF_DARK);
        final Direction side = saw.side();
        // seen by one who stands before it, the side to the cut's right has the cut at its own left
        return List.of(
                Lines.across("kerf", level, bark, side, -bark.half(), bark.half(), Bark.BACK, KERF, dark, Layer.RIBBON, Blend.DARKEN),
                Lines.across("kerf.right", level, bark, side.getCounterClockWise(), -bark.half(), deep - bark.half(), Bark.BACK, KERF, dark, Layer.RIBBON, Blend.DARKEN),
                Lines.across("kerf.left", level, bark, side.getClockWise(), bark.half() - deep, bark.half(), Bark.BACK, KERF, dark, Layer.RIBBON, Blend.DARKEN));
    }

    /** What the holder holds the button on: a band right across the back of the trunk. */
    private static PickVolume cut(final Bark bark, final Direction side) {
        final Bark.Place at = bark.place(side, 0, Bark.BACK);
        final double half = bark.half() + CLEAR;
        return new PickVolume(CUT, at.on(), PropPose.DEFAULT, new PickShape.Box(new AABB(0.5 - half, -at.behind(), 0.5 - AROUND, 0.5 + half, CLEAR - at.behind(), 0.5 + AROUND)),
                PickInput.hold(PickButton.USE));
    }
}
