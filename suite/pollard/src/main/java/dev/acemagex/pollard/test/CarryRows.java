package dev.acemagex.pollard.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.pollard.log.Carriers;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.log.Grip;
import dev.acemagex.pollard.log.Landing;
import dev.acemagex.pollard.log.LogKind;
import dev.acemagex.pollard.log.Logs;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tow;
import dev.acemagex.stint.api.StintApi;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

/** The rows about a log that somebody carries on a shoulder, 2 blocks long, or pulls by one end, 6 blocks. Test only. */
final class CarryRows {

    private static final int SHORT = 2;
    private static final int LONG = 6;
    /** The radius of these logs in pixels: a block thick. */
    private static final int THICK = 8;
    /** The ticks after which a click is no longer one of a button held down. */
    private static final int ANOTHER_CLICK = 8;
    private static final double NEAR = 1e-3;

    private CarryRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("shouldered", CarryRows::shouldered);
        rows.put("dragged", CarryRows::dragged);
        rows.put("letgo", CarryRows::letGo);
        rows.put("abyss", CarryRows::abyss);
        rows.put("contended", CarryRows::contended);
        rows.put("kept", CarryRows::kept);
    }

    // ---- a log and whoever moves it --------------------------------------------------------------------------------------

    private static Vec3 middle(final Scene s) {
        return Vec3.atBottomCenterOf(s.base);
    }

    private static int[] joins(final int up, final int length, final int east) {
        return new int[] {up > 0 ? THICK : 0, up < length - 1 ? THICK : 0, 0, 0, 0, east};
    }

    /** A bare stem, or one with a stub of a limb on its second block, that fell to the north. */
    private static Timber stem(final int length, final boolean limb) {
        final int thin = THICK / 2;
        final List<Timber.Block> wood = new ArrayList<>();
        for (int up = 0; up < length; up++) wood.add(Timber.Block.grown(BlockPos.ZERO.above(up), THICK, joins(up, length, limb && up == 1 ? thin : 0), 0));
        if (limb) wood.add(Timber.Block.grown(BlockPos.ZERO.above().east(), thin, new int[] {0, 0, 0, 0, thin, 0}, 0));
        return Timber.felled(Scene.species("oak").getRegistryName(), Direction.NORTH, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet());
    }

    /** That log, laid with the middle of its butt here. */
    private static FelledLog lay(final Scene s, final Timber wood, final Vec3 at) {
        final List<FelledLog> before = s.logs();
        s.check(Landing.lay(s.level, wood, at), "a log finds no room at " + at);
        return s.logs().stream().filter(log -> !before.contains(log)).findFirst().orElseThrow();
    }

    /** Where the middle of its stem lies. */
    private static Vec3 middle(final FelledLog log) {
        final Timber wood = log.timber().orElseThrow();
        return log.position().relative(wood.toward(), wood.length() / 2.0);
    }

    /** There is this one log, nobody holds it, and it is this wood, however it lies. */
    private static void whole(final Scene s, final Timber wood, final String when) {
        final FelledLog log = s.log();
        s.check(!log.held(), when + " it is held");
        s.check(log.timber().orElseThrow().turned(wood.toward()).write().equals(wood.write()), when + " it is other wood");
    }

    /** NeoForge's stand-in never mounts anything, so what it rides is told here. */
    private static final class StandIn extends FakePlayer {
        @Nullable
        private Entity rides;

        StandIn(final ServerLevel level, final String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        }

        @Nullable
        @Override
        public Entity getVehicle() {
            return rides;
        }
    }

    /** A stand-in with empty hands, sneaking, new each time: some of them die or go. */
    private static final class Mover {
        private final Scene s;
        private final StandIn player;
        private final double fast;

        Mover(final Scene s, final String name, final Vec3 at, final Direction facing) {
            this.s = s;
            this.player = new StandIn(s.level, name);
            player.setGameMode(GameType.SURVIVAL);
            player.setShiftKeyDown(true);
            player.setYRot(facing.toYRot());
            stand(at);
            this.fast = speed();
        }

        /** Put there, with ground under them. */
        void stand(final Vec3 at) {
            player.moveTo(at);
            player.setOnGround(true);
        }

        double speed() {
            return player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        }

        boolean slowed() {
            return speed() < fast - 1e-6;
        }

        void holds(final ItemStack stack) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        }

        void click(final FelledLog log) {
            log.getParts()[0].interact(player, InteractionHand.MAIN_HAND);
        }

        /** Clicks in the middle of the top of a block, as the game takes such a click. */
        void click(final BlockPos on) {
            player.gameMode.useItemOn(player, s.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(on.above()), Direction.UP, on, false));
        }

        void walk(final Vec3 step, final int ticks, final Runnable then) {
            if (ticks == 0) {
                then.run();
                return;
            }
            player.moveTo(player.position().add(step));
            // the game looks for the block under them again
            player.setOnGround(player.onGround());
            s.later(1, () -> walk(step, ticks - 1, then));
        }
    }

    // ---- moved -----------------------------------------------------------------------------------------------------------

    /** With an empty hand a short one is taken up, over the border of a chunk too, and slows whoever carries it; nobody walks into it. Put down where they click it is the same wood along the way they face, and what they hold is not used. A button held down neither puts it down again nor takes it up again, nor sets down what they hold. */
    private static void shouldered(final Scene s) {
        final Timber wood = stem(SHORT, false);
        final FelledLog log = lay(s, wood, middle(s).add(-10, 0, 0));
        final Mover a = new Mover(s, "pollard_a", middle(s).add(-9, 0, -1), Direction.EAST);
        a.click(log);
        s.check(log.held() && log.grip() == Grip.SHOULDER, "it is not on a shoulder but " + log.grip());
        s.check(a.slowed(), "it weighs nothing");
        s.check(!log.getParts()[0].canBeCollidedWith() && !log.getParts()[0].isPickable(), "it is in the way while it is carried");
        s.later(4, () -> {
            a.click(s.base.below());
            s.check(log.held(), "a button held down puts it down again");
            a.walk(new Vec3(1, 0, 0), 20, () -> {
                s.check(log.held() && log.position().equals(a.player.position()), "it is " + log.position().subtract(a.player.position()) + " from whoever carries it");
                a.holds(new ItemStack(Items.STONE));
                a.click(s.base.offset(8, -1, 3));
                whole(s, wood, "put down");
                s.check(middle(log).distanceTo(middle(s).add(8, 0, 3)) < NEAR && log.timber().orElseThrow().toward() == Direction.EAST,
                        "it lies to the " + log.timber().orElseThrow().toward() + ", its middle " + middle(log).subtract(middle(s)) + " from the middle of the floor");
                s.check(a.player.getMainHandItem().getCount() == 1 && s.level.getBlockState(s.base.offset(8, 0, 3)).isAir(), "the stone in the hand was set down too");
                s.check(!a.slowed(), "with nothing on the shoulder they are slow");
                s.later(4, () -> {
                    a.click(s.base.offset(8, -1, 6));
                    s.check(a.player.getMainHandItem().getCount() == 1 && s.level.getBlockState(s.base.offset(8, 0, 6)).isAir(), "a button held down sets down the stone after the log");
                    a.holds(ItemStack.EMPTY);
                    a.click(log);
                    s.check(!log.held(), "a button held down takes it up again");
                    s.later(ANOTHER_CLICK, () -> {
                        a.click(log);
                        s.check(log.held(), "it can't be taken up again");
                        s.ok();
                    });
                });
            });
        });
    }

    /** A longer one is pulled by the end that is nearer: the other follows on the ground, up a step too, and never comes nearer than it is long. Let go it lies between the two, the same wood, and can be pulled by its other end. */
    private static void dragged(final Scene s) {
        for (final BlockPos p : BlockPos.betweenClosed(s.base.offset(-2, 0, 6), s.base.offset(2, 0, 13))) s.level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        final Timber wood = stem(LONG, false);
        final FelledLog log = lay(s, wood, middle(s));
        final Mover a = new Mover(s, "pollard_a", middle(s).add(0, 0, Tow.BEHIND), Direction.SOUTH);
        a.click(log);
        s.check(log.held() && log.grip() == Grip.BUTT && a.slowed(), "it is not pulled by its butt but " + log.grip());
        s.check(log.position().distanceTo(middle(s).add(0, 0, -LONG)) < NEAR, "taken hold of, its far end jumps to " + log.position().subtract(middle(s)));
        a.walk(new Vec3(0, 0, 0.5), 10, () -> {
            s.check(log.position().distanceTo(middle(s).add(0, 0, 5 - LONG)) < NEAR, "5 blocks on, its far end is at " + log.position().subtract(middle(s)));
            a.stand(a.player.position().add(0, 1, 0));
            a.walk(new Vec3(0, 0, 0.5), 14, () -> {
                s.check(log.position().distanceTo(middle(s).add(0, 1, 12 - LONG)) < NEAR, "up a step, its far end is at " + log.position().subtract(middle(s)));
                timed(log);
                a.click(s.base.below());
                whole(s, wood, "let go");
                s.check(middle(log).distanceTo(middle(s).add(0, 1, 12 - LONG / 2.0)) < NEAR && log.timber().orElseThrow().toward() == Direction.NORTH,
                        "let go it lies to the " + log.timber().orElseThrow().toward() + ", its middle at " + middle(log).subtract(middle(s)));
                s.check(!a.slowed(), "with nothing to pull they are slow");
                s.later(ANOTHER_CLICK, () -> {
                    a.stand(log.position().add(0, 0, -LONG - Tow.BEHIND));
                    a.click(log);
                    s.check(log.held() && log.grip() == Grip.TOP, "it is not pulled by its top but " + log.grip());
                    s.ok();
                });
            });
        });
    }

    /** What a tick costs with this one log pulled, for whoever reads the server's log. */
    private static void timed(final FelledLog log) {
        final int ticks = 20_000;
        for (int n = 0; n < ticks; n++) Carriers.tick(null);
        final long before = System.nanoTime();
        for (int n = 0; n < ticks; n++) Carriers.tick(null);
        LogUtils.getLogger().info("[pollard-test] a tick with a log of {} blocks pulled takes {} ns", log.timber().orElseThrow().length(), (System.nanoTime() - before) / ticks);
    }

    // ---- let go ----------------------------------------------------------------------------------------------------------

    private record Cause(String after, Consumer<Mover> what) { }

    /** Whatever becomes of whoever moves a log, it is there once, all of it, where they were, and they are no longer slow. */
    private static void letGo(final Scene s) {
        final ServerLevel nether = s.level.getServer().getLevel(Level.NETHER);
        s.check(nether != null, "there is no other dimension");
        final List<Cause> causes = List.of(
                new Cause("they died", a -> a.player.setHealth(0)),
                new Cause("they left", a -> a.player.remove(Entity.RemovalReason.UNLOADED_WITH_PLAYER)),
                new Cause("they went to another dimension", a -> a.player.setServerLevel(nether)),
                new Cause("they were put far away", a -> a.player.moveTo(a.player.position().add(12, 0, 0))),
                new Cause("they mounted", a -> a.player.rides = s.pig(s.base.west(3))),
                new Cause("they began to glide", a -> a.player.startFallFlying()),
                new Cause("they only look on", a -> a.player.setGameMode(GameType.SPECTATOR)),
                new Cause("the server stopped", a -> Carriers.stopping(new ServerStoppingEvent(s.level.getServer()))));
        letGo(s, causes.iterator(), () -> letGo(s, causes.iterator(), s::ok, LONG), SHORT);
    }

    private static void letGo(final Scene s, final Iterator<Cause> causes, final Runnable then, final int length) {
        if (!causes.hasNext()) {
            then.run();
            return;
        }
        final Cause cause = causes.next();
        final Timber wood = stem(length, false);
        final FelledLog log = lay(s, wood, middle(s));
        final Mover a = new Mover(s, "pollard_a", middle(s).add(0, 0, Tow.BEHIND), Direction.SOUTH);
        a.click(log);
        a.walk(new Vec3(0, 0, 0.5), 4, () -> {
            s.check(log.held() && a.slowed(), "it was let go before " + cause.after());
            final Vec3 was = a.player.position();
            cause.what().accept(a);
            s.later(2, () -> {
                final String after = "after " + cause.after();
                whole(s, wood, after);
                s.check(!a.slowed(), after + " they are slow");
                final double off = middle(log).distanceTo(was);
                s.check(off < (length > SHORT ? Tow.BEHIND + length / 2.0 : 0) + 0.1, after + " a log of " + length + " lies " + off + " from where they were");
                log.discard();
                letGo(s, causes, then, length);
            });
        });
    }

    /** Beside an abyss with nothing but leaves over it a log is put down on the edge; whoever falls out of the world with one leaves it where they fell from, and one saved in the middle of the fall lies there too. */
    private static void abyss(final Scene s) {
        final int fall = 5;
        final double off = 0.1;
        // wider under the floor, which is one block thick here: nothing on the way down is near enough to lie on
        for (final BlockPos p : BlockPos.betweenClosed(s.base.offset(11, 0, -4).atY(s.level.getMinBuildHeight()), s.base.offset(19, -2, 4))) s.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (final BlockPos p : BlockPos.betweenClosed(s.base.offset(14, -1, -2), s.base.offset(16, -1, 2))) s.level.setBlockAndUpdate(p, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        final Timber wood = stem(SHORT, false);
        final FelledLog log = lay(s, wood, middle(s).add(10, 0, 0));
        final Vec3 stood = middle(s).add(12, 0, 0);
        final Mover a = new Mover(s, "pollard_a", stood, Direction.SOUTH);
        a.click(log);
        s.later(ANOTHER_CLICK, () -> {
            final BlockPos edge = s.base.offset(13, -1, 0);
            a.player.gameMode.useItemOn(a.player, s.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(edge).add(0.5, 0, 0), Direction.EAST, edge, false));
            s.check(!log.held() && middle(log).distanceTo(middle(s).add(13, 0, 0)) < NEAR, "beside the abyss it is put down at " + middle(log).subtract(middle(s)));
        });
        s.later(2 * ANOTHER_CLICK, () -> a.click(log));
        s.later(2 * ANOTHER_CLICK + 1, () -> {
            s.check(log.held(), "from the edge it can't be taken up again");
            a.player.setOnGround(false);
            a.player.moveTo(middle(s).add(15, -fall, 0));
            s.later(2, () -> {
                final FelledLog saved = Logs.FELLED_LOG.get().create(s.level);
                saved.load(log.saveWithoutId(new CompoundTag()));
                s.check(log.held() && middle(saved).distanceTo(stood) < off, "saved in the middle of the fall it lies " + middle(saved).subtract(stood) + " from where they fell from");
                a.walk(new Vec3(0, -fall, 0), (s.base.getY() - s.level.getMinBuildHeight()) / fall, () -> s.later(20, () -> {
                    s.check(a.player.getY() < s.level.getMinBuildHeight(), "they are still in the world");
                    whole(s, wood, "with its carrier fallen out of the world");
                    s.check(middle(log).distanceTo(stood) < off, "it lies " + middle(log).subtract(stood) + " from where they fell from");
                    s.ok();
                }));
            });
        });
    }

    // ---- whose it is -----------------------------------------------------------------------------------------------------

    /** What one carries nobody else takes, cuts or chops to pieces, and nobody carries two: a click on another log puts the first on top of it, and with the button held down that is all. What somebody works on, what has limbs and what a guard keeps is not taken, and a guard is asked before it is put down. */
    private static void contended(final Scene s) {
        final FelledLog one = lay(s, stem(SHORT, false), middle(s));
        final FelledLog two = lay(s, stem(SHORT, false), middle(s).add(4, 0, 0));
        final FelledLog limbed = lay(s, stem(SHORT + 1, true), middle(s).add(-6, 0, 0));
        final Mover a = new Mover(s, "pollard_a", middle(s).add(1, 0, 0), Direction.SOUTH);
        final Mover b = new Mover(s, "pollard_b", middle(s).add(2, 0, 0), Direction.SOUTH);
        steps(s, List.<Runnable>of(() -> {
            a.click(limbed);
            s.check(!limbed.held(), "a log with a limb on it is carried");
        }, () -> {
            a.click(one);
            b.click(one);
            s.check(one.held() && a.slowed() && !b.slowed(), "somebody else took it off their shoulder");
            b.holds(new ItemStack(Items.IRON_AXE));
            b.player.setGameMode(GameType.CREATIVE);
            b.player.attack(one.getParts()[0]);
            b.player.setGameMode(GameType.SURVIVAL);
            s.check(!one.isRemoved(), "somebody chopped to pieces what another carries");
        }, () -> {
            b.click(one);
            s.check(StintApi.records(s.level.getServer()).get(TargetIdentity.ofEntity(LogKind.ID, one.getUUID())).isEmpty(), "somebody cuts up what another carries");
            a.click(two);
            s.check(!one.held() && !two.held() && !a.slowed(), "they carry two, or another than before");
            s.check(Math.abs(one.getY() - two.getY() - 1) < NEAR && s.logs().size() == 3, "put on another it lies " + (one.getY() - two.getY()) + " above it, not 1");
            s.later(4, () -> {
                a.click(two);
                s.check(!two.held(), "a button held down puts one down and takes up the other");
            });
        }, () -> b.click(two), () -> {
            a.click(two);
            s.check(!two.held(), "what somebody works on is carried off");
        }, () -> {
            Rows.guarded(true);
            a.click(one);
            Rows.guarded(false);
            s.check(!one.held(), "it is taken where a guard says no");
        }, () -> {
            a.click(one);
            s.check(one.held(), "it can't be taken once a guard allows it");
        }, () -> {
            Rows.guarded(true);
            a.click(s.base.south(5).below());
            Rows.guarded(false);
            s.check(one.held(), "it is put down where a guard says no");
            s.ok();
        }).iterator());
    }

    /** One after the other, so far apart that a click in the next is a new one, also after one more 4 ticks into the last. */
    private static void steps(final Scene s, final Iterator<Runnable> steps) {
        if (!steps.hasNext()) return;
        steps.next().run();
        s.later(4 + ANOTHER_CLICK, () -> steps(s, steps));
    }

    /** Saved while somebody pulls it, it is a log that lies where they are and that nobody holds; and one that goes with its chunk leaves nobody slow. */
    private static void kept(final Scene s) {
        final Timber wood = stem(LONG, false);
        final FelledLog log = lay(s, wood, middle(s));
        final Mover a = new Mover(s, "pollard_a", middle(s).add(0, 0, Tow.BEHIND), Direction.SOUTH);
        a.click(log);
        // round a corner, so that it no longer points the way it fell
        a.walk(new Vec3(0.5, 0, 0), 24, () -> {
            final CompoundTag saved = log.saveWithoutId(new CompoundTag());
            s.check(log.held(), "saved, it is let go");
            final Vec3 far = log.position();
            log.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            final FelledLog back = Logs.FELLED_LOG.get().create(s.level);
            back.load(saved);
            s.check(s.level.addFreshEntity(back), "read back it can't come into the level");
            s.later(2, () -> {
                whole(s, wood, "read back");
                s.check(back.timber().orElseThrow().toward() == Direction.WEST, "read back it lies to the " + back.timber().orElseThrow().toward());
                final double off = middle(back).distanceTo(far.lerp(a.player.position(), 0.5));
                s.check(off < 1, "read back it lies " + off + " from where it was");
                s.check(!a.slowed(), "its chunk is gone, and they are slow");
                s.ok();
            });
        });
    }
}
