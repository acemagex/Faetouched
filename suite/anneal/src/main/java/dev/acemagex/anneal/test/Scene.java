package dev.acemagex.anneal.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.StationEntity;
import dev.acemagex.anneal.station.TroughEntity;
import dev.acemagex.stint.api.StintApi;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

/** One server row's place, players and clock. It ends once, with one line: {@code [anneal-test] <row> ok} or {@code FAIL: <why>}. Test only. */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final ServerLevel level;
    final String row;
    /** The middle of the floor, one block above it: the hearth is one to the west, the anvil one to the east, and the trough here. */
    final BlockPos at;
    private boolean over;

    Scene(final ServerLevel level, final String row, final BlockPos at) {
        this.level = level;
        this.row = row;
        this.at = at;
    }

    static BlockPos slot(final ServerLevel level, final int slot) {
        final BlockPos spawn = level.getSharedSpawnPos();
        return new BlockPos(spawn.getX() - 24 + slot % 4 * 14, 150, spawn.getZ() - 24 + slot / 4 * 14);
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
            LOG.error("Anneal: the row {} threw", row, ex);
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

    void ok(final String note) {
        end("ok" + (note.isEmpty() ? "" : " (" + note + ")"));
    }

    private void end(final String line) {
        over = true;
        LOG.info("[anneal-test] {} {}", row, line);
    }

    void fail(final String why) {
        throw new Failed(why);
    }

    void check(final boolean so, final String why) {
        if (!so) fail(why);
    }

    void near(final double wanted, final double is, final double by, final String what) {
        check(Math.abs(wanted - is) <= by, what + ": " + is + ", not " + wanted);
    }

    // ---- the place ------------------------------------------------------------------------------------------------

    /** A clear floor of stone, its chunks kept loaded. */
    void lay() {
        for (int x = -4; x <= 4; x += 4) for (int z = -4; z <= 4; z += 4) {
            final BlockPos p = at.offset(x, 0, z);
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        }
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-5, 0, -5), at.offset(5, 4, 5))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-5, -1, -5), at.offset(5, -1, 5))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        sweep();
    }

    private AABB box() {
        return new AABB(at).inflate(6);
    }

    BlockPos hearthPos() {
        return at.west();
    }

    BlockPos anvilPos() {
        return at.east();
    }

    /** The hearth, with fuel for half an hour when it is new. */
    HearthEntity hearth() {
        final boolean stands = level.getBlockState(hearthPos()).is(AnnealBlocks.FORGE_HEARTH);
        if (!stands) level.setBlock(hearthPos(), AnnealBlocks.FORGE_HEARTH.get().defaultBlockState(), 3);
        final HearthEntity hearth = (HearthEntity) level.getBlockEntity(hearthPos());
        if (!stands) hearth.setFuel(new ItemStack(Items.CHARCOAL, 64));
        return hearth;
    }

    AnvilEntity anvil() {
        return anvil(anvilPos());
    }

    /** An anvil somewhere on the floor, with the blade's pattern at its foot when it is new, where a pack makes more than a blade of that blank. */
    AnvilEntity anvil(final BlockPos pos) {
        final boolean stands = level.getBlockState(pos).is(AnnealBlocks.SMITHS_ANVIL);
        if (!stands) level.setBlock(pos, AnnealBlocks.SMITHS_ANVIL.get().defaultBlockState(), 3);
        final AnvilEntity anvil = (AnvilEntity) level.getBlockEntity(pos);
        if (!stands && AnnealData.server().forks(AnnealItems.BLADE_BLANK.get())) anvil.setPattern(new ItemStack(AnnealItems.BLADE_PATTERN.get()), Direction.SOUTH);
        return anvil;
    }

    BlockPos troughPos() {
        return at;
    }

    TroughEntity trough() {
        if (!level.getBlockState(troughPos()).is(AnnealBlocks.QUENCH_TROUGH)) level.setBlock(troughPos(), AnnealBlocks.QUENCH_TROUGH.get().defaultBlockState(), 3);
        return (TroughEntity) level.getBlockEntity(troughPos());
    }

    /** How many of an item lie about. */
    int dropped(final Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, box()).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Does something while the game's own rule keeps blocks from dropping anything. */
    void withoutBlockDrops(final Runnable what) {
        final GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        final boolean was = rule.get();
        rule.set(false, level.getServer());
        try {
            what.run();
        } finally {
            rule.set(was, level.getServer());
        }
    }

    void sweep() {
        level.getEntitiesOfClass(ItemEntity.class, box()).forEach(ItemEntity::discard);
    }

    boolean visited(final BlockPos pos) {
        return StintApi.records(level.getServer()).at(level.dimension(), pos).isPresent();
    }

    // ---- the players ----------------------------------------------------------------------------------------------

    /** A stand-in in survival, two blocks before both stations, with a hammer in the main hand and nothing else. */
    FakePlayer smith(final String name) {
        return ready(FakePlayerFactory.get(level, profile(name)));
    }

    static GameProfile profile(final String name) {
        return new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name);
    }

    /** A stand-in of any kind, made ready as {@link #smith} says. */
    <P extends FakePlayer> P ready(final P p) {
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5, 180, 0);
        p.getInventory().clearContent();
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AnnealItems.SMITHS_HAMMER.get()));
        return p;
    }

    /** A press of the use key on a face, as the game's own handler takes it. */
    InteractionResult use(final FakePlayer p, final BlockPos pos, final Direction face) {
        return p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    /** A press of the attack key, as the game's own handler takes it. */
    void attack(final FakePlayer p, final BlockPos pos) {
        p.gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, level.getMaxBuildHeight(), 0);
    }

    /** The player's own tick, by which Heddle sees that they walked off: the game gives a stand-in none. */
    void tick(final FakePlayer p) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
    }

    static String at(final StationEntity station) {
        return dev.acemagex.anneal.command.Describe.station(station);
    }
}
