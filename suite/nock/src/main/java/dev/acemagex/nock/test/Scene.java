package dev.acemagex.nock.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.nock.command.Describe;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickPicks;
import dev.acemagex.nock.stick.Word;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/** One server row's place, players and clock. It ends once, with one line: {@code [nock-test] <row> ok} or {@code FAIL: <why>}. Test only. */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();
    /** The rows in which a hand holds a string: as Heddle does, they say so while it is held. */
    private static final Set<Scene> HOLDING = new LinkedHashSet<>();

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final ServerLevel level;
    final String row;
    /** The foot of the stick, in the middle of the floor. */
    final BlockPos at;
    private boolean over;
    private int strokes;
    private final Set<FakePlayer> hands = new LinkedHashSet<>();

    Scene(final ServerLevel level, final String row, final BlockPos at) {
        this.level = level;
        this.row = row;
        this.at = at;
    }

    static BlockPos slot(final ServerLevel level, final int slot) {
        final BlockPos spawn = level.getSharedSpawnPos();
        return new BlockPos(spawn.getX() - 24 + slot % 4 * 14, 170, spawn.getZ() - 24 + slot / 4 * 14);
    }

    // ---- the clock ------------------------------------------------------------------------------------------------

    static void tick(final ServerLevel overworld) {
        final long now = overworld.getGameTime();
        HOLDING.removeIf(s -> s.over || s.hands.isEmpty());
        for (final Scene s : HOLDING) for (final FakePlayer p : s.hands) s.pick(p, StickPicks.STRING, PickButton.USE, PickPhase.SAMPLES);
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
            LOG.error("Nock: the row {} threw", row, ex);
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
            else if (ticks <= 0) fail("waited in vain for " + what + (level.getBlockEntity(at) instanceof StickEntity stick ? ": " + Describe.stick(stick) : ""));
            else until(ticks - 1, so, what, then);
        });
    }

    void ok(final String note) {
        end("ok" + (note.isEmpty() ? "" : " (" + note + ")"));
    }

    private void end(final String line) {
        over = true;
        LOG.info("[nock-test] {} {}", row, line);
    }

    void fail(final String why) {
        throw new Failed(why);
    }

    void check(final boolean so, final String why) {
        if (!so) fail(why);
    }

    // ---- the place ------------------------------------------------------------------------------------------------

    /** A clear floor of stone with a stick on it, facing south, its chunks kept loaded. */
    void lay() {
        for (int x = -4; x <= 4; x += 4) for (int z = -4; z <= 4; z += 4) {
            final BlockPos p = at.offset(x, 0, z);
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        }
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-5, 0, -5), at.offset(5, 4, 5))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-5, -1, -5), at.offset(5, -1, 5))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, box()).forEach(ItemEntity::discard);
        final BlockState state = NockBlocks.TILLERING_STICK.get().defaultBlockState().setValue(StickBlock.FACING, Direction.SOUTH);
        level.setBlock(at, state, 3);
        level.setBlock(at.above(), state.setValue(StickBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private AABB box() {
        return new AABB(at).inflate(6);
    }

    StickEntity stick() {
        if (level.getBlockEntity(at) instanceof StickEntity stick) return stick;
        fail("the stick is gone");
        return null;
    }

    Bow bow() {
        return stick().bow().orElseGet(() -> {
            fail("no bow on the stick");
            return null;
        });
    }

    /** Puts a bow with these limbs on the stick, its string slack. */
    StickEntity with(final Double... stiffness) {
        final StickEntity stick = stick();
        stick.lay(NockItems.roughBow(new Bow(new Limbs(Arrays.asList(stiffness)), 0, 0)));
        return stick;
    }

    /** Limbs that bear a full draw. */
    StickEntity withEven() {
        return with(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0);
    }

    /** Limbs with a stiff part (the third of the first limb) that crack between the third notch and the fourth. */
    StickEntity withStiff() {
        return with(1.0, 1.0, 1.9, 1.0, 1.0, 1.0, 1.0, 1.0);
    }

    /** How many of an item lie about. */
    int dropped(final Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, box()).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    // ---- the players ----------------------------------------------------------------------------------------------

    /**
     * A stand-in in survival, two blocks before the stick, with a knife in the main hand and nothing else. The game sends no player's name of more than
     * 16 letters: a bare server never asks for it, a pack's other mods do. So a longer one is cut, and the whole of it tells two players apart.
     */
    FakePlayer bowyer(final String name) {
        final String shown = name.substring(0, Math.min(16, name.length()));
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), shown));
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5, 180, 0);
        p.getInventory().clearContent();
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.DRAWKNIFE.get()));
        return p;
    }

    /** A press of the use key on the stick itself, as the game's own handler takes it. */
    void use(final FakePlayer p, final BlockPos pos) {
        p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.2), Direction.SOUTH, pos, false));
    }

    /** A press of the attack key on the stick itself. */
    void attack(final FakePlayer p, final BlockPos pos) {
        p.gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.SOUTH, level.getMaxBuildHeight(), 0);
    }

    void press(final FakePlayer p) {
        strokes++;
        hands.add(p);
        HOLDING.add(this);
        pick(p, StickPicks.STRING, PickButton.USE, PickPhase.PRESS);
    }

    /** From now on what they are told and what they tell takes so long to come and go, in milliseconds. Nothing is sent to them. */
    void late(final FakePlayer p, final int latency) {
        // it takes the place of the stand-in's own, over the same connection to nobody
        new ServerGamePacketListenerImpl(level.getServer(), p.connection.getConnection(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override
            public int latency() {
                return latency;
            }

            @Override
            public void send(final Packet<?> packet) {
            }

            @Override
            public void send(final Packet<?> packet, final PacketSendListener then) {
            }
        };
    }

    /** The words this player is sent from now on. */
    List<Word> told(final FakePlayer p) {
        final List<Word> out = new ArrayList<>();
        new ServerGamePacketListenerImpl(level.getServer(), p.connection.getConnection(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override
            public void send(final Packet<?> packet) {
                if (packet instanceof ClientboundBlockEventPacket e && e.getPos().equals(at)) out.add(Word.values()[e.getB0()]);
            }

            @Override
            public void send(final Packet<?> packet, final PacketSendListener then) {
                send(packet);
            }
        };
        return out;
    }

    /** The hand is heard from no more, and its letting go is lost on the way. */
    void goesSilent(final FakePlayer p) {
        hands.remove(p);
    }

    void letGo(final FakePlayer p) {
        hands.remove(p);
        pick(p, StickPicks.STRING, PickButton.USE, PickPhase.RELEASE);
    }

    /** The client takes the hand off without a letting go, as when it loses sight of the stick. */
    void loses(final FakePlayer p) {
        hands.remove(p);
        pick(p, StickPicks.STRING, PickButton.USE, PickPhase.CANCEL);
    }

    void scrape(final FakePlayer p, final int part) {
        strokes++;
        pick(p, StickPicks.PART + part, PickButton.ATTACK, PickPhase.CLICK);
    }

    /** What Heddle hands over once it has checked a client's pick. */
    private void pick(final FakePlayer p, final String volume, final PickButton button, final PickPhase phase) {
        pick(p, level.dimension(), volume, button, phase);
    }

    /** The same, naming a stick in any dimension, as a changed client may. */
    void pick(final FakePlayer p, final ResourceKey<Level> dimension, final String volume, final PickButton button, final PickPhase phase) {
        final PickSample sample = PickSample.hit(new Anchor.Face(at, Direction.UP, 0.5F, 0.5F), Direction.SOUTH, 0, 0);
        new StickPicks().picked(new PickEvent(p, new PickReport(StickPicks.SCENE, StickPicks.target(dimension, at), volume, button, phase, strokes, List.of(sample))));
    }
}
