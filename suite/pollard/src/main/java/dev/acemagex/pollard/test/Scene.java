package dev.acemagex.pollard.test;

import com.dtteam.dynamictrees.api.worldgen.LevelContext;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.branch.TrunkShellBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import com.dtteam.dynamictrees.tree.species.Species;
import com.dtteam.dynamictrees.worldgen.DynamicTreeGenerationContext;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.rules.Lean;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/**
 * One server row's place, tree and clock. The rows run one after another and share the place. A row ends once, with one
 * line: {@code [pollard-test] <row> ok} or {@code FAIL: <why>}. Test only.
 */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final int HALF = 13;

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final ServerLevel level;
    final String row;
    /** The lowest trunk block of the row's tree: one block above the middle of the floor. */
    BlockPos base;
    private boolean over;

    Scene(final ServerLevel level, final String row) {
        this.level = level;
        this.row = row;
        this.base = level.getSharedSpawnPos().atY(150);
    }

    // ---- the clock ------------------------------------------------------------------------------------------------

    static void tick(final ServerLevel overworld) {
        final long now = overworld.getGameTime();
        for (final Pending p : List.copyOf(PENDING)) {
            if (now < p.at()) continue;
            PENDING.remove(p);
            p.scene().guard(p.what());
        }
    }

    /** Runs a part of the row; anything it throws fails the row, once. */
    void guard(final Runnable what) {
        if (over) return;
        try {
            what.run();
        } catch (final Failed f) {
            end("FAIL: " + f.getMessage());
        } catch (final RuntimeException ex) {
            LOG.error("Pollard: the row {} threw", row, ex);
            end("FAIL: it threw " + ex);
        }
    }

    void later(final int ticks, final Runnable what) {
        PENDING.add(new Pending(this, level.getGameTime() + ticks, what));
    }

    /** Goes on once something is so, or fails after this many ticks. */
    void until(final int ticks, final BooleanSupplier so, final String what, final Runnable then) {
        later(1, () -> {
            if (so.getAsBoolean()) then.run();
            else if (ticks <= 0) fail("waited in vain for " + what);
            else until(ticks - 1, so, what, then);
        });
    }

    void ok() {
        end("ok");
    }

    private void end(final String line) {
        over = true;
        LOG.info("[pollard-test] {} {}", row, line);
    }

    void fail(final String why) {
        throw new Failed(why);
    }

    void check(final boolean so, final String why) {
        if (!so) fail(why);
    }

    // ---- the place ------------------------------------------------------------------------------------------------

    /** Moves the row to a spot near by whose tree leans as it needs: a lean follows from the place alone. To be laid anew. */
    void move(final Predicate<Lean> leans) {
        final BlockPos middle = level.getSharedSpawnPos();
        for (int up = 150; up < 190; up++) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            final BlockPos spot = middle.offset(x, 0, z).atY(up);
            if (leans.test(Lean.at(spot))) {
                base = spot;
                return;
            }
        }
        fail("no tree near by leans as this row needs");
    }

    /** Empty air over a floor of stone, its chunks kept loaded, and no random tick, by which a tree without leaves would rot. */
    void lay(final Runnable then) {
        level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0, level.getServer());
        for (int x = -HALF - 3; x <= HALF + 3; x += 8) for (int z = -HALF - 3; z <= HALF + 3; z += 8) {
            level.setChunkForced(base.getX() + x >> 4, base.getZ() + z >> 4, true);
        }
        for (final BlockPos p : BlockPos.betweenClosed(base.offset(-HALF, -1, -HALF), base.offset(HALF, 24, HALF))) {
            level.setBlock(p, (p.getY() < base.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // a branch taken away by hand lets the rest of its tree fall: sweep once that has happened
        later(3, () -> {
            sweep();
            then.run();
        });
    }

    private AABB box() {
        return new AABB(base).inflate(HALF + 4);
    }

    private void sweep() {
        level.getEntities((Entity) null, box(), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
    }

    // ---- the tree -------------------------------------------------------------------------------------------------

    static Species species(final String name) {
        return Species.findSpecies(ResourceLocation.fromNamespaceAndPath("dynamictrees", name));
    }

    /** A bare trunk of one thickness, on its own soil, that will not grow. */
    void trunk(final String species, final int radius, final int height) {
        level.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(species(species).placeRootyDirtBlock(level, base.below(), 0), "no soil was laid for " + species);
        for (int up = 0; up < height; up++) wood(species, base.above(up), radius);
    }

    /** A straight limb off the trunk. */
    void limb(final String species, final int up, final Direction out, final int length, final int radius) {
        for (int i = 1; i <= length; i++) wood(species, base.above(up).relative(out, i), radius);
    }

    /** A grown tree with its leaves, of the shape Dynamic Trees writes this way: the same tree each time. */
    void grown(final String species, final String shape) {
        final BlockPos soil = base.below();
        level.setBlock(soil, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        species(species).getJoCode(shape).setCareful(true).generate(new DynamicTreeGenerationContext(
                LevelContext.create(level), species(species), soil, soil.mutable(), level.getBiome(soil), Direction.SOUTH, 8, false));
        check(level.getBlockState(base).getBlock() instanceof BranchBlock, "no " + species + " grew");
    }

    /** The logs and the sticks the one falling tree will give for its wood. */
    int[] wood() {
        final List<FallingTreeEntity> all = falling();
        check(all.size() == 1, all.size() + " trees are falling, not one");
        final int[] out = new int[2];
        for (final ItemStack stack : all.get(0).getPayload()) {
            if (stack.is(ItemTags.LOGS)) out[0] += stack.getCount();
            else if (stack.is(Items.STICK)) out[1] += stack.getCount();
            else fail("its wood holds " + stack);
        }
        return out;
    }

    private void wood(final String species, final BlockPos pos, final int radius) {
        final BranchBlock block = species(species).getFamily().getBranch().orElseThrow();
        block.setRadius(level, pos, radius, null);
        check(level.getBlockState(pos).getBlock() instanceof BranchBlock b && b.getRadius(level.getBlockState(pos)) == radius,
                "a branch of radius " + radius + " did not take at " + pos.toShortString());
    }

    /** The trees falling now. */
    List<FallingTreeEntity> falling() {
        return level.getEntitiesOfClass(FallingTreeEntity.class, box());
    }

    /** The way the one falling tree falls. */
    Direction way() {
        final List<FallingTreeEntity> all = falling();
        check(all.size() == 1, all.size() + " trees are falling, not one");
        return all.get(0).getDestroyData().toolDir.getOpposite();
    }

    /** Goes on once the fallen tree has given its wood. */
    void fallen(final Runnable then) {
        until(600, () -> falling().isEmpty(), "the tree to be down", then);
    }

    /** Whether any of the tree still stands: trunk, bark or soil. */
    boolean stands() {
        for (final BlockPos p : BlockPos.betweenClosed(base.offset(-4, -1, -4), base.offset(4, 10, 4))) {
            final Block b = level.getBlockState(p).getBlock();
            if (b instanceof BranchBlock || b instanceof TrunkShellBlock || b instanceof SoilBlock) return true;
        }
        return false;
    }

    /** The felled logs that lie here. */
    List<FelledLog> logs() {
        return level.getEntitiesOfClass(FelledLog.class, box());
    }

    FelledLog log() {
        final List<FelledLog> all = logs();
        check(all.size() == 1, all.size() + " logs lie here, not one");
        return all.get(0);
    }

    /** How many of an item lie about. */
    int dropped(final Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, box()).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    void gave(final Item log, final int logs, final int sticks) {
        final int l = dropped(log);
        final int s = dropped(Items.STICK);
        check(l == logs && s == sticks, "the tree gave " + l + " logs and " + s + " sticks, not " + logs + " and " + sticks);
    }

    // ---- who is there ---------------------------------------------------------------------------------------------

    /** A pig that stays where it is put. */
    Pig pig(final BlockPos at) {
        final Pig pig = EntityType.PIG.create(level);
        pig.setNoAi(true);
        pig.setPersistenceRequired();
        pig.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(pig);
        return pig;
    }

    static boolean hurt(final Pig pig) {
        return pig.isRemoved() || pig.getHealth() < pig.getMaxHealth();
    }

    /** A stand-in beside the trunk with an axe, facing this way. */
    FakePlayer feller(final GameType mode, final Direction facing) {
        return feller("pollard_a", mode, facing);
    }

    FakePlayer feller(final String name, final GameType mode, final Direction facing) {
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        p.setGameMode(mode);
        p.moveTo(base.getX() + 0.5 - 2 * facing.getStepX(), base.getY(), base.getZ() + 0.5 - 2 * facing.getStepZ(), facing.toYRot(), 0);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        return p;
    }
}
