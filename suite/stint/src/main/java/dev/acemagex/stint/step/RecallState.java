package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/**
 * The memory step's state as stored and shown (docs/api-sketch-0.3.md, section 4), read the same way on the server and
 * on every client: the sequence, the showing's timetable, the answers and whether each was right, the web when the
 * notches flash. Face points are packed (a long position, a face byte, u and v as 16 bits each), as the web's are.
 */
public record RecallState(List<Anchor.Face> seq, List<Anchor.Face> answers, List<Boolean> rights, Recall.Judge judge, long show, int flash, int gap,
                          double radius, Recall.OnMiss onMiss, Optional<Web> web, int loopGap) {

    public RecallState {
        seq = List.copyOf(seq);
        answers = List.copyOf(answers);
        rights = List.copyOf(rights);
    }

    /** The game time answers are taken from. */
    public long showEnd() {
        return Recall.showEnd(show, seq.size(), flash, gap);
    }

    /** Whether the attempt is over. */
    public boolean over() {
        return Recall.over(rights, seq.size(), onMiss);
    }

    public static RecallState of(final CompoundTag t) {
        final List<Anchor.Face> answers = readFaces(t, "ans");
        final byte[] marks = t.getByteArray("right");
        final List<Boolean> rights = new ArrayList<>();
        for (int i = 0; i < Math.min(marks.length, answers.size()); i++) rights.add(marks[i] == 1);
        Recall.Judge judge = Recall.Judge.POINT;
        Recall.OnMiss onMiss = Recall.OnMiss.END;
        try {
            if (t.contains("judge")) judge = Recall.Judge.valueOf(t.getString("judge").toUpperCase(Locale.ROOT));
            if (t.contains("on_miss")) onMiss = Recall.OnMiss.valueOf(t.getString("on_miss").toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException ex) {
            // a value this version does not know: the defaults
        }
        final Optional<Web> web = t.contains("web") ? Web.read(t.getCompound("web")) : Optional.empty();
        return new RecallState(readFaces(t, "seq"), answers, rights, judge, t.getLong("show"), Math.max(1, t.getInt("flash")), Math.max(0, t.getInt("gap")),
                t.getDouble("radius"), onMiss, web, t.contains("loop_gap") ? Math.max(0, t.getInt("loop_gap")) : -1);
    }

    /** Writes face points under {@code <key>_pos}, {@code <key>_face}, {@code <key>_uv}. */
    public static void writeFaces(final CompoundTag t, final String key, final List<Anchor.Face> faces) {
        final long[] pos = new long[faces.size()];
        final byte[] face = new byte[faces.size()];
        final int[] uv = new int[faces.size()];
        for (int i = 0; i < faces.size(); i++) {
            final Anchor.Face f = faces.get(i);
            pos[i] = f.pos().asLong();
            face[i] = (byte) f.face().get3DDataValue();
            uv[i] = (Web.unit16(f.u()) << 16) | Web.unit16(f.v());
        }
        t.putLongArray(key + "_pos", pos);
        t.putByteArray(key + "_face", face);
        t.putIntArray(key + "_uv", uv);
    }

    /** Reads face points written by {@link #writeFaces}; the readable ones only (a broken entry ends the list). */
    public static List<Anchor.Face> readFaces(final CompoundTag t, final String key) {
        final long[] pos = t.getLongArray(key + "_pos");
        final byte[] face = t.getByteArray(key + "_face");
        final int[] uv = t.getIntArray(key + "_uv");
        final List<Anchor.Face> out = new ArrayList<>();
        for (int i = 0; i < Math.min(pos.length, Math.min(face.length, uv.length)); i++) {
            if (face[i] < 0 || face[i] > 5) break;
            out.add(new Anchor.Face(BlockPos.of(pos[i]), Direction.from3DDataValue(face[i]), Web.fromUnit16(uv[i] >>> 16), Web.fromUnit16(uv[i] & 0xFFFF)));
        }
        return out;
    }
}
