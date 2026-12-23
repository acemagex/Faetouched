package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server half of {@code set_props}' scene (docs/api-sketch-0.2.md, section 5.1): a click on one of the client's
 * face volumes, keyed {@code f.<member index>.<face index>}, becomes a {@link SetProps.Place} act on the record's open
 * {@code set_props} step, through {@code Stints.act}; the step checks it against the record and the world. Heddle has
 * already checked the report's rate, order, timing and reach. What the client sent is never trusted further than the
 * member it names and the cell its point falls in.
 */
public final class SetPropsPicks implements PickHandler {

    /** The scene's ID, the same on the client (its listener) and here. */
    public static final ResourceLocation SCENE = SetProps.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK || r.samples().isEmpty()) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<Place> place = parse(r.volume(), rec.get().target().members(), r.samples().get(0));
        if (place.isEmpty()) return;
        final Optional<String> step = openStep(rec.get());
        if (step.isEmpty()) return;
        final Place p = place.get();
        // 0.15.0: a tap with no point on its face was never checked for reach, and is no tap
        if (r.button() == PickButton.ATTACK && !pointed(p, r.samples().get(0))) return;
        final ActResult res = StintApi.stints().act(player, rec.get().identity(), step.get(), new SetProps.Place(p.pos, p.face, p.u, p.v, r.button() == PickButton.ATTACK));
        if (res instanceof ActResult.Refused no) player.displayClientMessage(no.reason(), true);
    }

    /** A clicked face: its member, its face and the point's u and v on it (the face's centre when the point is not on it). */
    record Place(BlockPos pos, Direction face, float u, float v) { }

    /** Reads a volume key {@code f.<member>.<face>} against the record's members, and the sample's point. */
    static Optional<Place> parse(final String key, final List<BlockPos> members, final PickSample sample) {
        final String[] parts = key.split("\\.");
        if (parts.length != 3 || !parts[0].equals("f")) return Optional.empty();
        final int m;
        final int f;
        try {
            m = Integer.parseInt(parts[1]);
            f = Integer.parseInt(parts[2]);
        } catch (final NumberFormatException ex) {
            return Optional.empty();
        }
        if (m < 0 || m >= members.size() || f < 0 || f > 5) return Optional.empty();
        final BlockPos pos = members.get(m);
        final Direction face = Direction.from3DDataValue(f);
        if (sample.at().isPresent() && sample.at().get() instanceof Anchor.Face a && a.pos().equals(pos) && a.face() == face) {
            return Optional.of(new Place(pos, face, a.u(), a.v()));
        }
        return Optional.of(new Place(pos, face, 0.5F, 0.5F));
    }

    /** Whether a sample names a point on the face clicked. */
    static boolean pointed(final Place p, final PickSample sample) {
        return sample.at().isPresent() && sample.at().get() instanceof Anchor.Face a && a.pos().equals(p.pos) && a.face() == p.face;
    }

    /** The volume key for a member's face. */
    public static String key(final int member, final Direction face) {
        return "f." + member + "." + face.get3DDataValue();
    }

    private static Optional<String> openStep(final RecordView r) {
        for (final StepView s : r.steps()) {
            if (s.type().equals(SetProps.ID) && s.state() == StepState.PENDING) return Optional.of(s.id());
        }
        return Optional.empty();
    }

}
