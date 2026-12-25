package dev.acemagex.effluvia.rig;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.rig.Chamber.Piece;
import dev.acemagex.effluvia.rig.RigPlan.Box;
import dev.acemagex.effluvia.rig.RigPlan.Focus;
import dev.acemagex.effluvia.rig.RigPlan.Section;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.ReadyBlocks;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/**
 * Builds the test rig in the world and takes it away again. A level holds one rig: a new one takes the last away. Building
 * empties the whole box first; the gas put in sleeps until its red block is broken or a random tick finds it.
 */
final class Rig {

    /** Blocks between the one who asks and the rig, along x. */
    static final int AWAY = 3;
    /** One build stops the server while it runs. */
    static final int MOST_CELLS = 65_536;
    static final String LABEL = "effluvia_rig";

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final SavedData.Factory<Built> SAVED = new SavedData.Factory<>(Built::new, Built::load);

    private final ServerLevel level;

    Rig(final ServerLevel level) {
        this.level = level;
    }

    /**
     * What a command did, or in {@code refused} why it did nothing.
     *
     * @param left the box of an earlier rig that lost its first corner and was left as it is, or null
     */
    record Outcome(RigPlan plan, Box box, String refused, Box left) {
        private static Outcome refused(final RigPlan plan, final Box box, final String why) {
            return new Outcome(plan, box, why, null);
        }
    }

    Outcome build(final BlockPos from, final Set<Section> sections, final Focus focus) {
        final Definitions gases = GasService.INSTANCE.definitions();
        final RigPlan plan = new RigPlan(gases, NAMES, sections, focus);
        if (plan.rows.isEmpty()) {
            return Outcome.refused(plan, null, gases.gases().isEmpty() ? "Effluvia runs no gas here" : "nothing to build");
        }
        final Box box = plan.place(from.getX() + AWAY, from.getY(), from.getZ());
        final String wrong = box.cells() > MOST_CELLS ? "it would fill " + box.size() + ", and the most is " + MOST_CELLS + ": build one section, gas or rule at a time"
                : box.y1() < level.getMinBuildHeight() || box.y2() >= level.getMaxBuildHeight() ? "it would reach out of the world, from " + box.y1() + " to " + box.y2()
                : unready(box);
        if (wrong != null) {
            return Outcome.refused(plan, box, wrong);
        }
        final Built built = level.getDataStorage().computeIfAbsent(SAVED, LABEL);
        final Box before = built.box;
        if (before != null && unready(before) != null) {
            return Outcome.refused(plan, box, "the rig before it, at " + before + ", is not loaded: go there and clear it first");
        }
        final boolean stood = before != null && stands(before);
        if (stood) {
            takeAway(before);
        }
        // First of all, so that one that fails halfway can be cleared.
        built.set(box);
        empty(box);
        plan.chambers().forEach(this::shell);
        plan.chambers().forEach(c -> fill(c, gases.gases()));
        // A cloud wakes as it is placed.
        still(box);
        plan.chambers().forEach(this::label);
        return new Outcome(plan, box, null, stood ? null : before);
    }

    /** Takes away the last rig built here. Without {@code force} only if its first corner still stands. */
    Outcome clear(final boolean force) {
        final Built built = level.getDataStorage().computeIfAbsent(SAVED, LABEL);
        final Box box = built.box;
        if (box == null) {
            return Outcome.refused(null, null, "no rig was built in this dimension");
        }
        final String wrong = unready(box);
        if (wrong != null) {
            return Outcome.refused(null, box, wrong);
        }
        if (!force && !stands(box)) {
            return Outcome.refused(null, box, "the rig at " + box + " is gone; add force to empty that box all the same");
        }
        takeAway(box);
        built.set(null);
        return new Outcome(null, box, null, null);
    }

    /** By the edge of its first chamber, where no window or divider ever is. */
    private boolean stands(final Box box) {
        return level.getBlockState(new BlockPos(box.x1(), box.y1() + 1, box.z1())).is(Blocks.GLASS);
    }

    private void takeAway(final Box box) {
        empty(box);
        still(box);
    }

    /** Asks only for chunks that are there and tick, their entities too: a read elsewhere would wait for one to be made. */
    private String unready(final Box box) {
        for (int x = box.x1() >> 4; x <= box.x2() >> 4; x++) {
            for (int z = box.z1() >> 4; z <= box.z2() >> 4; z++) {
                if (!ReadyBlocks.ticks(level, ChunkPos.asLong(x, z)) || !level.isPositionEntityTicking(new BlockPos(x << 4, box.y1(), z << 4))) {
                    return "part of " + box + " is not loaded: stand nearer";
                }
            }
        }
        return null;
    }

    private void empty(final Box box) {
        for (final BlockPos p : cells(box)) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
            }
        }
        level.getEntities(EntityType.TEXT_DISPLAY, new AABB(box.x1(), box.y1(), box.z1(), box.x2() + 1.0, box.y2() + 1.0, box.z2() + 1.0), e -> e.getTags().contains(LABEL))
                .forEach(Display::discard);
    }

    private void still(final Box box) {
        final GasLevel gas = GasService.INSTANCE.of(level);
        cells(box).forEach(p -> gas.still(p.getX(), p.getY(), p.getZ()));
    }

    private static Iterable<BlockPos> cells(final Box b) {
        return BlockPos.betweenClosed(b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2());
    }

    private static BlockPos at(final Chamber c, final int x, final int y, final int z) {
        return new BlockPos(c.x + 1 + x, c.y + 1 + y, c.z + 1 + z);
    }

    /** From the bottom up, so a floor is there before the fire on it. */
    private void shell(final Chamber c) {
        for (int y = -1; y <= c.height; y++) {
            for (int x = -1; x <= c.width; x++) {
                for (int z = -1; z <= c.depth; z++) {
                    final Piece piece = c.pieceAt(x, y, z);
                    if (piece != null) {
                        level.setBlock(at(c, x, y, z), state(piece), QUIET);
                    }
                }
            }
        }
    }

    private void fill(final Chamber c, final List<GasFile> gases) {
        c.gases.forEach(f -> level.setBlock(at(c, f.x(), f.y(), f.z()),
                block(gases.get(f.gas()).cloud()).defaultBlockState().setValue(CloudBlock.LAYERS, f.layers()), QUIET));
    }

    private static Block block(final String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    static BlockState state(final Piece piece) {
        if (piece.fluid()) {
            return BuiltInRegistries.FLUID.get(ResourceLocation.parse(piece.id())).defaultFluidState().createLegacyBlock();
        }
        BlockState state = block(piece.id()).defaultBlockState();
        for (final Map.Entry<String, String> e : piece.state().entrySet()) {
            final Property<?> p = state.getBlock().getStateDefinition().getProperty(e.getKey());
            if (p != null) {
                state = with(state, p, e.getValue());
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(final BlockState state, final Property<T> p, final String value) {
        return p.getValue(value).map(v -> state.setValue(p, v)).orElse(state);
    }

    private void label(final Chamber c) {
        final CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:text_display");
        final ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(LABEL));
        tag.put("Tags", tags);
        tag.putString("billboard", "center");
        // The game reads this without asking whether it is there, and logs an error where it is not.
        tag.putString("alignment", "center");
        tag.putString("text", Component.Serializer.toJson(Component.literal(String.join("\n", c.sign.lines())), level.registryAccess()));
        final var sign = EntityType.loadEntityRecursive(tag, level, e -> {
            e.moveTo(c.x + (c.width + 2) / 2.0, c.y + c.height + 2.2, c.z + (c.depth + 2) / 2.0, 0, 0);
            return e;
        });
        if (sign != null) {
            level.addFreshEntity(sign);
        }
    }

    private static final RigPlan.Names NAMES = new RigPlan.Names() {
        @Override
        public String gas(final GasFile gas) {
            return fluid(gas.fluid());
        }

        @Override
        public String block(final String id) {
            return named(Rig.block(id).getDescriptionId(), id);
        }

        @Override
        public String fluid(final String id) {
            return named(BuiltInRegistries.FLUID.get(ResourceLocation.parse(id)).getFluidType().getDescriptionId(), id);
        }

        /** A server alone may not know the names a pack gives in its resources. */
        private String named(final String key, final String id) {
            return Language.getInstance().getOrDefault(key, RigPlan.title(id));
        }
    };

    /** The last box built in a level. */
    private static final class Built extends SavedData {
        private Box box;

        static Built load(final CompoundTag tag, final HolderLookup.Provider registries) {
            final Built built = new Built();
            final int[] b = tag.getIntArray("box");
            if (b.length == 6) {
                built.box = new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
            }
            return built;
        }

        void set(final Box to) {
            box = to;
            setDirty();
        }

        @Override
        public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
            if (box != null) {
                tag.putIntArray("box", new int[] {box.x1(), box.y1(), box.z1(), box.x2(), box.y2(), box.z2()});
            }
            return tag;
        }
    }
}
