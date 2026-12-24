package dev.acemagex.pollard.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wood of a tree that lies on the ground: its stem, flat along the way it fell, and the limbs that did not break. It
 * keeps every block where it grew, counted from the lowest one, and works out from that where each lies: places on the
 * lying log are counted from the middle of its butt, at the height of its underside. Never changed: what is cut off makes
 * another.
 */
public final class Timber {

    /**
     * One block of its wood.
     *
     * @param at     where it grew, from the lowest trunk block
     * @param radius half its thickness, in pixels
     * @param joins  the thickness of what it grows on into at each face, five bits a face, as Dynamic Trees keeps them
     * @param kind   which of its family's kinds of branch it is (a stripped one is another)
     * @param limb   0 in the stem, else the number of its limb
     */
    public record Block(BlockPos at, int radius, int joins, int kind, int limb) {

        public Block {
            at = at.immutable();
        }

        public int joined(final Direction face) {
            return joins >> A_FACE * face.get3DDataValue() & THICK;
        }

        /** A block of a grown tree, not yet sorted to its stem or to a limb; the joins one thickness a face. */
        public static Block grown(final BlockPos at, final int radius, final int[] joins, final int kind) {
            int all = 0;
            for (int face = 0; face < joins.length; face++) all |= joins[face] << A_FACE * face;
            return new Block(at, radius, all, kind, 0);
        }

        private Block joined(final Direction face, final int thick) {
            final int shift = A_FACE * face.get3DDataValue();
            return new Block(at, radius, joins & ~(THICK << shift) | thick << shift, kind, limb);
        }
    }

    /**
     * A place where it may be cut through: the limb off the stem, or the stem in two.
     *
     * @param at     the middle of the cut, on the standing tree, from the middle of its foot
     * @param grows  the way the wood grows there
     * @param radius half the thickness to cut through, in pixels
     */
    public record Cut(Vec3 at, Direction grows, int radius) {

        /** The ticks it takes to cut through. A placeholder until the author has played it. */
        public int ticks() {
            return Math.max(LEAST, 2 * radius * A_PIXEL);
        }
    }

    private static final int LEAST = 10;
    private static final int A_PIXEL = 5;
    private static final int A_FACE = 5;
    private static final int THICK = 0x1F;
    private static final double PIXELS = 16;
    /** How far out of the bark a limb is cut off. */
    private static final double COLLAR = 0.06;

    private static final String SPECIES = "species";
    private static final String TOWARD = "toward";
    private static final String WOOD = "wood";
    private static final String SPARE = "spare";
    private static final int[] NONE = {};
    private static final int INTS = 3;
    private static final int MIDDLE = 128;

    private final ResourceLocation species;
    private final Direction toward;
    private final List<Block> blocks;
    private final List<Block> stem;
    private final double rests;
    /** What its wood is reckoned at beyond its blocks, by kind, in voxels: what was left over of wood that came off. Less than nothing where another piece has some of it. */
    private final int[] spare;

    private Timber(final ResourceLocation species, final Direction toward, final List<Block> blocks) {
        this(species, toward, blocks, NONE);
    }

    private Timber(final ResourceLocation species, final Direction toward, final List<Block> blocks, final int[] spare) {
        this.species = species;
        this.toward = toward;
        this.blocks = List.copyOf(blocks);
        this.spare = spare.clone();
        this.stem = this.blocks.stream().filter(b -> b.limb() == 0).toList();
        if (stem.isEmpty() || !stem.get(0).at().equals(BlockPos.ZERO)) throw new IllegalArgumentException("a log begins with its lowest block, at 0 0 0");
        if (toward.getAxis().isVertical()) throw new IllegalArgumentException("a log lies along the ground, not " + toward);
        this.rests = stem.stream().mapToDouble(b -> along(b.at()) + b.radius() / PIXELS).max().orElseThrow();
    }

    /**
     * What is left of a tree that has fallen this way.
     *
     * @param wood   all its blocks, each with limb 0
     * @param limbs  the same blocks taken apart
     * @param broken which of them broke, whole limbs only
     */
    public static Timber felled(final ResourceLocation species, final Direction toward, final List<Block> wood, final Limbs limbs, final BitSet broken) {
        final List<Block> all = new ArrayList<>(wood.size());
        for (final int at : limbs.stem()) all.add(wood.get(at));
        final Set<BlockPos> gone = new HashSet<>();
        int n = 0;
        for (final Limbs.Limb limb : limbs.limbs()) {
            final boolean breaks = broken.get(limb.blocks().get(0));
            if (!breaks) n++;
            for (final int at : limb.blocks()) {
                final Block b = wood.get(at);
                if (breaks) gone.add(b.at());
                else all.add(new Block(b.at(), b.radius(), b.joins(), b.kind(), n));
            }
        }
        return new Timber(species, toward, parted(all, gone));
    }

    /** The blocks, none of them growing on into what is gone. */
    private static List<Block> parted(final Collection<Block> blocks, final Set<BlockPos> gone) {
        final List<Block> out = new ArrayList<>(blocks.size());
        for (Block b : blocks) {
            for (final Direction d : Direction.values()) if (b.joined(d) > 0 && gone.contains(b.at().relative(d))) b = b.joined(d, 0);
            out.add(b);
        }
        return out;
    }

    // ---- what it is ------------------------------------------------------------------------------------------------------

    public ResourceLocation species() {
        return species;
    }

    /** The way it lies, from the butt to the top. */
    public Direction toward() {
        return toward;
    }

    /** Its wood: the stem from the butt up, then the limbs, each from its foot out. */
    public List<Block> blocks() {
        return blocks;
    }

    /** How long the stem is, in blocks. */
    public int length() {
        return stem.get(stem.size() - 1).at().getY() + 1;
    }

    /** Half the thickness of the stem this far up it, in pixels. */
    public int radius(final int up) {
        return stem.stream().filter(b -> b.at().getY() == up).mapToInt(Block::radius).max().orElse(0);
    }

    /** The numbers of the limbs it still has. */
    public List<Integer> limbs() {
        return blocks.stream().map(Block::limb).filter(n -> n > 0).distinct().sorted().toList();
    }

    /** The wood in some of it by kind, in voxels: what Dynamic Trees reckons logs and sticks from. */
    public int[] voxels(final Predicate<Block> of) {
        final int[] out = new int[blocks.stream().mapToInt(Block::kind).max().orElseThrow() + 1];
        blocks.stream().filter(of).forEach(b -> out[b.kind()] += WoodShare.voxels(b.radius()));
        return out;
    }

    /** All the wood it gives, by kind, in voxels: its blocks, and what was left over of what came off. */
    public int[] wood() {
        return WoodShare.sum(voxels(b -> true), spare);
    }

    /** The wood that comes off with a limb: its own, and what was left over before. */
    public int[] off(final int limb) {
        return WoodShare.sum(voxels(b -> b.limb() == limb), spare);
    }

    /** The same log with so much wood left over. */
    public Timber sparing(final int[] left) {
        return new Timber(species, toward, blocks, left);
    }

    // ---- where it lies ---------------------------------------------------------------------------------------------------

    private int along(final BlockPos at) {
        return at.getX() * toward.getStepX() + at.getZ() * toward.getStepZ();
    }

    /** How high the middle of the stem's foot lies above its underside. */
    public double rests() {
        return rests;
    }

    /** Where a point of the standing tree lies; the point counts from the middle of the tree's foot. */
    public Vec3 lying(final Vec3 grew) {
        final double out = grew.x * toward.getStepX() + grew.z * toward.getStepZ();
        return new Vec3(grew.x + (grew.y - out) * toward.getStepX(), rests - out, grew.z + (grew.y - out) * toward.getStepZ());
    }

    /** Which way something lies that pointed this way on the standing tree. */
    public Direction lying(final Direction grew) {
        if (grew.getAxis().isVertical()) return grew == Direction.UP ? toward : toward.getOpposite();
        if (grew.getAxis() != toward.getAxis()) return grew;
        return grew == toward ? Direction.DOWN : Direction.UP;
    }

    private AABB box(final Block b) {
        final double half = b.radius() / PIXELS;
        final Vec3 foot = Vec3.atLowerCornerOf(b.at());
        return new AABB(lying(foot.add(-half, 0, -half)), lying(foot.add(half, 1, half)));
    }

    /** The stem as it lies, in no more than so many boxes from the butt to the top. */
    public List<AABB> boxes(final int most) {
        final int count = Math.min(most, stem.size());
        final List<AABB> out = new ArrayList<>(count);
        for (int n = 0; n < count; n++) {
            out.add(stem.subList(n * stem.size() / count, (n + 1) * stem.size() / count).stream().map(this::box).reduce(AABB::minmax).orElseThrow());
        }
        return out;
    }

    /** All of it, limbs too. */
    public AABB whole() {
        return blocks.stream().map(this::box).reduce(AABB::minmax).orElseThrow();
    }

    // ---- cutting ---------------------------------------------------------------------------------------------------------

    /** Where a limb is cut off: at its foot, just out of the stem's bark. None when it has no such limb. */
    public Optional<Cut> limb(final int n) {
        final Map<BlockPos, Block> trunk = new HashMap<>();
        stem.forEach(b -> trunk.put(b.at(), b));
        for (final Block foot : blocks) {
            if (n < 1 || foot.limb() != n) continue;
            for (final Direction grows : Direction.values()) {
                final Block joint = trunk.get(foot.at().relative(grows.getOpposite()));
                if (joint == null || joint.joined(grows) == 0 && foot.joined(grows.getOpposite()) == 0) continue;
                final Vec3 middle = Vec3.atLowerCornerOf(joint.at()).add(0, 0.5, 0);
                return Optional.of(new Cut(middle.relative(grows, joint.radius() / PIXELS + COLLAR), grows, foot.radius()));
            }
        }
        return Optional.empty();
    }

    /** Where the stem is cut in two this many blocks from the butt. */
    public Optional<Cut> across(final int up) {
        return stem.stream().filter(b -> b.at().getY() == up && up > 0).findFirst().map(b -> new Cut(Vec3.atLowerCornerOf(b.at()), Direction.UP, Math.max(b.radius(), radius(up - 1))));
    }

    /** The line round a cut, where it lies. */
    public Girth girth(final Cut cut) {
        return new Girth(lying(cut.at()), lying(cut.grows()), cut.radius() / PIXELS);
    }

    /** This log with a limb off. */
    public Timber without(final int limb) {
        if (limb < 1) throw new IllegalArgumentException("a limb's number is 1 or more, not " + limb);
        final Set<BlockPos> gone = new HashSet<>();
        blocks.stream().filter(b -> b.limb() == limb).forEach(b -> gone.add(b.at()));
        return new Timber(species, toward, parted(blocks.stream().filter(b -> b.limb() != limb).toList(), gone));
    }

    /**
     * A trimmed log cut in two this many blocks up: the butt, then the other piece. The butt's wood comes to whole sticks and
     * the other piece has the rest, so however often a log is cut its pieces give what it would have given.
     *
     * @param least the voxels of the smallest thing its wood gives
     */
    public List<Timber> cut(final int up, final int least) {
        final Timber butt = below(up);
        final Timber top = above(up);
        final int[] own = butt.voxels(b -> true);
        final int[] reckoned = WoodShare.sum(own, spare);
        final int[] keeps = new int[reckoned.length];
        final int[] over = new int[reckoned.length];
        for (int i = 0; i < reckoned.length; i++) {
            final int whole = Math.max(0, reckoned[i]) / least * least;
            keeps[i] = whole - (i < own.length ? own[i] : 0);
            over[i] = reckoned[i] - whole;
        }
        return List.of(butt.sparing(keeps), top.sparing(over));
    }

    /** The butt of a trimmed log cut in two this many blocks up. */
    public Timber below(final int up) {
        final List<Block> kept = share(up, true);
        final Set<BlockPos> gone = new HashSet<>();
        share(up, false).forEach(b -> gone.add(b.at()));
        return new Timber(species, toward, parted(kept, gone));
    }

    /** The other piece: its lowest block is 0 0 0 again, and its butt shows the cut. */
    public Timber above(final int up) {
        final List<Block> kept = share(up, false);
        final Set<BlockPos> gone = new HashSet<>();
        share(up, true).forEach(b -> gone.add(b.at()));
        final BlockPos foot = kept.get(0).at();
        final List<Block> moved = new ArrayList<>(kept.size());
        for (final Block b : parted(kept, gone)) moved.add(new Block(b.at().subtract(foot), b.radius(), b.joins(), b.kind(), 0));
        moved.set(0, moved.get(0).joined(Direction.DOWN, Math.min(THICK, moved.get(0).radius())));
        return new Timber(species, toward, moved);
    }

    /** Where the other piece lies, from where this log does. */
    public Vec3 offset(final int up) {
        final Vec3 foot = lying(Vec3.atLowerCornerOf(share(up, false).get(0).at()));
        return foot.subtract(0, above(up).rests, 0);
    }

    private List<Block> share(final int up, final boolean butt) {
        if (up < 1 || up >= length()) throw new IllegalArgumentException("a log of " + length() + " blocks is not cut in two at " + up);
        if (stem.size() != blocks.size()) throw new IllegalArgumentException("a log is trimmed before it is cut in two");
        return blocks.stream().filter(b -> b.at().getY() < up == butt).toList();
    }

    // ---- kept and sent ---------------------------------------------------------------------------------------------------

    public CompoundTag write() {
        final int[] wood = new int[blocks.size() * INTS];
        for (int i = 0; i < blocks.size(); i++) {
            final Block b = blocks.get(i);
            wood[i * INTS] = b.radius() << 24 | b.at().getX() + MIDDLE << 16 | b.at().getY() + MIDDLE << 8 | b.at().getZ() + MIDDLE;
            wood[i * INTS + 1] = b.joins();
            wood[i * INTS + 2] = b.limb() << 8 | b.kind();
        }
        final CompoundTag out = new CompoundTag();
        out.putString(SPECIES, species.toString());
        out.putString(TOWARD, toward.getSerializedName());
        out.putIntArray(WOOD, wood);
        if (Arrays.stream(spare).anyMatch(v -> v != 0)) out.putIntArray(SPARE, spare);
        return out;
    }

    /** A log read back; none from a tag that holds no log. */
    public static Optional<Timber> read(final CompoundTag tag) {
        final ResourceLocation species = ResourceLocation.tryParse(tag.getString(SPECIES));
        final Direction toward = Direction.byName(tag.getString(TOWARD));
        final int[] wood = tag.getIntArray(WOOD);
        if (species == null || toward == null || toward.getAxis().isVertical() || wood.length == 0 || wood.length % INTS != 0) return Optional.empty();
        final List<Block> blocks = new ArrayList<>(wood.length / INTS);
        for (int i = 0; i < wood.length; i += INTS) {
            final BlockPos at = new BlockPos((wood[i] >> 16 & 0xFF) - MIDDLE, (wood[i] >> 8 & 0xFF) - MIDDLE, (wood[i] & 0xFF) - MIDDLE);
            blocks.add(new Block(at, wood[i] >>> 24, wood[i + 1], wood[i + 2] & 0xFF, wood[i + 2] >>> 8));
        }
        final Block foot = blocks.get(0);
        return foot.limb() == 0 && foot.at().equals(BlockPos.ZERO) ? Optional.of(new Timber(species, toward, blocks, tag.getIntArray(SPARE))) : Optional.empty();
    }
}
