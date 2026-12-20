package dev.acemagex.lode.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One {@code lode:rod} file: what a dowsing rod attuned to it is drawn to (B-173; docs/data-formats.md). Generic over how
 * the vein files are read, so the plain tests read names where the game reads a holder set of {@code lode:vein} entries.
 *
 * @param <S>    the vein files ({@code HolderSet<VeinSpec>} in the game)
 * @param veins  the {@code lode:vein} files whose veins draw the rod
 * @param range  how far a vein still draws it, in blocks, measured across: from the player's column to the column of the
 *               vein's centre block, depth not counted
 * @param over   how many columns from the player's own a vein's centre may be, on each axis, for the rods to cross
 * @param worked how far round a vein's centre the rod looks for one of the vein's blocks; with none left, the vein is
 *               worked out and no longer draws it; 0: every placed vein draws it, mined or not
 * @param close  over how many blocks, measured across, the rods close from pointing at a vein below the player to fully
 *               crossed, which they are within {@code over} columns of its centre (B-191); 0: they cross at once there,
 *               as before 0.2.2
 * @param blend  how close, in blocks across, the distances of the vein the rod is drawn to and the nearest other drawing
 *               vein must be for the rods to point
 *               between them (B-193): a 50-50 blend at a tie, the nearer alone once the other is this much farther; 0:
 *               the server's chosen vein alone, as before 0.2.3
 */
public record RodFile<S>(S veins, int range, int over, int worked, int close, int blend) {

    /** The keys a file may hold; any other is refused. */
    public static final Set<String> KEYS = Set.of("veins", "range", "over", "worked", "close", "blend");

    /**
     * The file's codec, refusing unknown keys, values out of range and an empty list of vein files (as the schema does).
     *
     * @param empty true for a value of {@code veins} that names no vein file (an empty list; a tag is never empty here,
     *              since its contents are not known when the file is read)
     */
    public static <S> Codec<RodFile<S>> codec(final Codec<S> veins, final Predicate<S> empty) {
        final Codec<S> listed = veins.validate(v -> empty.test(v)
                ? DataResult.error(() -> "veins: names no vein file")
                : DataResult.success(v));
        return VeinFile.strict(RecordCodecBuilder.<RodFile<S>>create(i -> i.group(
                listed.fieldOf("veins").forGetter(RodFile::veins),
                Codec.intRange(8, 128).optionalFieldOf("range", 64).forGetter(RodFile::range),
                Codec.intRange(0, 4).optionalFieldOf("over", 1).forGetter(RodFile::over),
                Codec.intRange(0, 8).optionalFieldOf("worked", 3).forGetter(RodFile::worked),
                Codec.intRange(0, 32).optionalFieldOf("close", 8).forGetter(RodFile::close),
                Codec.intRange(0, 32).optionalFieldOf("blend", 6).forGetter(RodFile::blend)
        ).apply(i, RodFile::new)), KEYS);
    }
}
