package dev.acemagex.pollard.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.pollard.item.PollardItems;
import dev.acemagex.pollard.log.CutPicks;
import dev.acemagex.pollard.log.CutStep;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.log.Landing;
import dev.acemagex.pollard.log.LogKind;
import dev.acemagex.pollard.log.Logs;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Saw;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.tree.Felling;
import dev.acemagex.pollard.tree.Graded;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintApi;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The rows about the log a felled tree leaves: the whole oak of the wood rows, felled to the north, so three of its four limbs are left. Test only. */
final class LogRows {

    private static final int LONG = 8;
    private static final int LIMBS = 3;
    /** The radius of a stem with not one piece in it. */
    private static final int THIN = 3;
    /** The sticks of the limb that breaks, dropped where the tree came down. */
    private static final int BROKEN = 9;
    /** The ticks to cut through a limb of the oak, 10 pixels thick, and through its stem, 16. */
    private static final int A_LIMB = 50;
    private static final int THE_STEM = 80;
    /** The ticks within which the end of a cut is noticed. */
    private static final int NOTICED = 3;

    private LogRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("lies", LogRows::lies);
        rows.put("whole", LogRows::whole);
        rows.put("room", LogRows::room);
        rows.put("sinks", LogRows::sinks);
        rows.put("lost", LogRows::lost);
        rows.put("hacked", LogRows::hacked);
        rows.put("limbed", LogRows::limbed);
        rows.put("bucked", LogRows::bucked);
        rows.put("shared", LogRows::shared);
        rows.put("forbidden", LogRows::forbidden);
        rows.put("graded", LogRows::graded);
        rows.put("split", LogRows::split);
    }

    // ---- a log and a hand on it ------------------------------------------------------------------------------------------

    /** The oak, felled to the north, and the log it leaves. */
    private static void down(final Scene s, final Consumer<FelledLog> then) {
        Rows.wholeOak(s);
        Rows.fell(s, "north", true, null);
        s.fallen(() -> then.accept(s.log()));
    }

    private static Timber wood(final FelledLog log) {
        return log.timber().orElseThrow();
    }

    /** That log with no limb left, in its place. */
    private static FelledLog trimmed(final Scene s, final FelledLog log) {
        Timber timber = wood(log);
        for (final int limb : timber.limbs()) timber = timber.without(limb);
        final Vec3 at = log.position();
        log.discard();
        s.check(Landing.lay(s.level, timber, at), "a trimmed log finds no room where it lay with its limbs");
        return s.log();
    }

    private static Optional<RecordView> stint(final Scene s, final FelledLog log) {
        return StintApi.records(s.level.getServer()).get(TargetIdentity.ofEntity(LogKind.ID, log.getUUID()));
    }

    private static StepState step(final Scene s, final FelledLog log, final String id) {
        return stint(s, log).orElseThrow(() -> new IllegalStateException("no stint is on the log")).steps().stream().filter(step -> step.id().equals(id)).findFirst().orElseThrow().state();
    }

    /** A stand-in who works on a log as a player's hands would: sneaking, with an axe. */
    private static final class Hand {
        private final Scene s;
        private final FelledLog log;
        private final FakePlayer player;
        private final CutPicks picks = new CutPicks();
        private int stroke;

        Hand(final Scene s, final String name, final FelledLog log) {
            this.s = s;
            this.log = log;
            this.player = s.feller(name, GameType.SURVIVAL, Direction.WEST);
            player.setShiftKeyDown(true);
            player.moveTo(log.position().add(1.5, 0, -LONG / 2.0));
        }

        void click() {
            log.getParts()[1].interact(player, InteractionHand.MAIN_HAND);
        }

        /** A blow, as strong as one that was waited for: a stand-in never ticks, so its arm never rests. */
        void strike() {
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1024);
            player.attack(log.getParts()[1]);
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(4);
        }

        Vec3 limb(final int n) {
            return wood(log).lying(wood(log).limb(n).orElseThrow().at());
        }

        /** A point on the bark so far from the butt. */
        Vec3 stem(final double along) {
            return new Vec3(0, 1, 0).relative(wood(log).toward(), along);
        }

        /** Looks at a point of the log from above it, and off to the side a limb there grows to. */
        void hold(final PickPhase phase, final Vec3 lies) {
            hold(phase, lies, lies.add(Math.abs(lies.x) > 0.1 ? 2 * Math.signum(lies.x) : 0, 3, 0));
        }

        /** Holds on a point of the log and looks at it from another. */
        void hold(final PickPhase phase, final Vec3 lies, final Vec3 eye) {
            player.moveTo(log.position().add(eye).subtract(0, player.getEyeHeight(), 0));
            if (phase == PickPhase.PRESS) stroke++;
            final PickSample on = new PickSample(Optional.of(new Anchor.EntityPoint(log.getUUID(), -1, lies, new Vec3(0, 1, 0))), Direction.UP, 0, 0);
            picks.picked(new PickEvent(player, new PickReport(CutPicks.SCENE, TargetIdentity.ofEntity(LogKind.ID, log.getUUID()), "stem", PickButton.USE, phase, stroke, List.of(on))));
        }

        void walkOff() {
            player.moveTo(s.base.getX() + 70, s.base.getY(), s.base.getZ() + 70, 0, 0);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        }

        void wedge(final boolean held) {
            player.setItemInHand(InteractionHand.OFF_HAND, held ? new ItemStack(PollardItems.FELLING_WEDGE.get()) : ItemStack.EMPTY);
        }

        /** The place it is being cut at, 0 for none. */
        int at() {
            return stint(s, log).orElseThrow(() -> new IllegalStateException("no stint is on the log")).steps().stream().mapToInt(step -> step.numbers().getOrDefault(CutStep.AT, 0.0).intValue()).max().orElseThrow();
        }

        int wear() {
            return player.getMainHandItem().getDamageValue();
        }
    }

    // ---- where it lies ---------------------------------------------------------------------------------------------------

    /** One log lies flat on the floor the way the tree fell, from the foot of it, with the limbs that did not break; it is solid, bears what falls on it, and is the same once saved and read back. */
    private static void lies(final Scene s) {
        down(s, log -> {
            final Timber timber = wood(log);
            s.check(timber.toward() == Direction.NORTH && timber.length() == LONG && timber.limbs().size() == LIMBS,
                    "a log " + timber.length() + " long lies to the " + timber.toward() + " with " + timber.limbs().size() + " limbs");
            final Vec3 foot = log.position().subtract(Vec3.atBottomCenterOf(s.base));
            s.check(Math.abs(foot.x) < 1e-3 && Math.abs(foot.y) < 1e-3 && foot.z <= 0 && foot.z >= -1, "it lies " + foot + " from where the tree stood");
            s.gave(Items.OAK_LOG, 0, BROKEN);
            final Vec3 middle = log.position().add(0, 0, -LONG / 2.0);
            final Pig pig = s.pig(BlockPos.containing(middle));
            s.check(!s.level.noCollision(pig, pig.getBoundingBox()), "a pig stands in the middle of it");
            pig.discard();

            final CompoundTag saved = log.saveWithoutId(new CompoundTag());
            final FelledLog back = Logs.FELLED_LOG.get().create(s.level);
            back.load(saved);
            s.check(back.timber().map(Timber::write).equals(Optional.of(timber.write())) && back.position().equals(log.position()), "saved and read back it is another");

            final ItemEntity apple = new ItemEntity(s.level, middle.x, middle.y + 3, middle.z, new ItemStack(Items.APPLE), 0, 0, 0);
            s.level.addFreshEntity(apple);
            s.later(40, () -> {
                s.check(Math.abs(apple.getY() - log.getY() - 1) < 1e-2, "what falls on it comes to lie " + (apple.getY() - log.getY()) + " above the floor, not 1");
                s.ok();
            });
        });
    }

    /** A grown oak left as a log is worth as much wood as when it is chopped, with the sticks of what broke. */
    private static void whole(final Scene s) {
        s.grown("oak", Rows.GROWN);
        s.feller(GameType.SURVIVAL, Direction.NORTH).gameMode.destroyBlock(s.base);
        s.until(20, () -> !s.falling().isEmpty(), "the chopped tree to fall", () -> {
            final int[] chopped = s.wood();
            s.lay(() -> {
                s.grown("oak", Rows.GROWN);
                Rows.fell(s, "north", true, null);
                final int[] fell = s.wood();
                s.check(fell[0] == 0, "it falls with " + fell[0] + " logs of its own and leaves one besides");
                s.fallen(() -> {
                    final Timber timber = wood(s.log());
                    int worth = fell[1];
                    for (final ItemStack stack : Felling.wood(s.level, Scene.species("oak"), timber.wood(), new ItemStack(Items.IRON_AXE))) worth += stack.getCount() * (stack.is(Items.STICK) ? 1 : 8);
                    s.check(worth == chopped[0] * 8 + chopped[1], "chopped it is worth " + (chopped[0] * 8 + chopped[1]) + " sticks, as a log with what broke " + worth);
                    s.check(!timber.limbs().isEmpty(), "not one limb of a grown oak is left");
                    s.ok();
                });
            });
        });
    }

    /** Something low in its way it lies on, from something high it is drawn back; and where it has no room at all, its wood drops as when it is chopped. */
    private static void room(final Scene s) {
        down(s, log -> {
            final Timber timber = wood(trimmed(s, log));
            final Vec3 at = s.log().position();
            s.log().discard();
            final BlockPos ahead = s.base.north(5);
            s.level.setBlockAndUpdate(ahead, Blocks.STONE.defaultBlockState());
            s.check(Landing.lay(s.level, timber, at) && s.log().position().equals(at.add(0, 1, 0)), "over a stone it lies at " + s.log().position().subtract(at));
            s.log().discard();
            pillar(s, ahead);
            s.check(Landing.lay(s.level, timber, at) && s.log().position().equals(at.add(0, 0, 4)), "before a pillar it lies at " + s.log().position().subtract(at));
            s.log().discard();
            s.lay(() -> {
                pillar(s, ahead);
                pillar(s, s.base.south(3));
                Rows.wholeOak(s);
                Rows.fell(s, "north", true, null);
                s.fallen(() -> {
                    s.check(s.logs().isEmpty(), "it lies where it has no room");
                    s.gave(Items.OAK_LOG, 11, 4 + BROKEN);
                    s.ok();
                });
            });
        });
    }

    private static void pillar(final Scene s, final BlockPos at) {
        for (int up = 0; up < 4; up++) s.level.setBlockAndUpdate(at.above(up), Blocks.STONE.defaultBlockState());
    }

    /** With the floor taken away it sinks to the next one, and a log on top of it sinks with it and stays on top. */
    private static void sinks(final Scene s) {
        down(s, log -> {
            final int deep = 3;
            s.check(Landing.lay(s.level, wood(log), log.position()), "a second log finds no room on the first");
            final FelledLog upper = s.logs().stream().filter(l -> l != log).findFirst().orElseThrow();
            s.check(upper.getY() == log.getY() + 1, "a second log in its place lies " + (upper.getY() - log.getY()) + " above it, not 1");
            // both have come to rest by then, and only look now and then
            s.later(10, () -> {
                for (final BlockPos p : BlockPos.betweenClosed(s.base.offset(-3, -1, -12), s.base.offset(3, -1, 3))) {
                    s.level.setBlockAndUpdate(p.below(deep), Blocks.STONE.defaultBlockState());
                    s.level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                }
                s.later(80, () -> {
                    s.check(Math.abs(log.getY() - s.base.getY() + deep) < 1e-3, "it lies at " + (log.getY() - s.base.getY()) + ", not " + -deep);
                    s.check(Math.abs(upper.getY() - log.getY() - 1) < 1e-3, "the upper one lies " + (upper.getY() - log.getY()) + " above it, not 1");
                    s.ok();
                });
            });
        });
    }

    /** Fallen out under the world it goes on falling and is gone, and does not hang there for ever. */
    private static void lost(final Scene s) {
        down(s, log -> {
            log.setPos(log.getX(), s.level.getMinBuildHeight() - 60, log.getZ());
            s.later(60, () -> {
                s.check(log.isRemoved(), "under the world it hangs at " + log.getY());
                s.ok();
            });
        });
    }

    // ---- chopped to pieces -----------------------------------------------------------------------------------------------

    /** Blow by blow with an axe it comes apart, for the wood chopping gives; with anything else in the hand, or where a guard says no, a blow does nothing. In creative one blow is the end of it, for nothing. */
    private static void hacked(final Scene s) {
        down(s, log -> {
            // 47,168 voxels are eleven logs and a half
            final int blows = 12;
            final Hand a = new Hand(s, "pollard_a", log);
            final ItemStack axe = a.player.getMainHandItem();
            a.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (int n = 0; n < blows; n++) a.strike();
            a.player.setItemInHand(InteractionHand.MAIN_HAND, axe);
            Rows.guarded(true);
            for (int n = 0; n < blows; n++) a.strike();
            Rows.guarded(false);
            s.check(!log.isRemoved() && a.wear() == 0, "a pickaxe took it to pieces, or an axe where a guard says no");
            for (int n = 1; n < blows; n++) a.strike();
            s.check(!log.isRemoved(), "it came apart before its last blow");
            a.strike();
            s.check(log.isRemoved(), "it holds out against " + blows + " blows");
            s.check(a.wear() == blows, blows + " blows wear the axe by " + a.wear());
            s.gave(Items.OAK_LOG, 11, 4 + BROKEN);
            s.lay(() -> down(s, next -> {
                final Hand b = new Hand(s, "pollard_a", next);
                b.player.setGameMode(GameType.CREATIVE);
                b.strike();
                s.check(next.isRemoved(), "a blow in creative did not take it away");
                s.gave(Items.OAK_LOG, 0, BROKEN);
                s.ok();
            }));
        });
    }

    // ---- worked up -------------------------------------------------------------------------------------------------------

    /** It takes an axe and a sneak, and a guard's yes. A limb let go of too early stays on and is gone on with; one after another they come off in one hold along the log, and then its stem is next. */
    private static void limbed(final Scene s) {
        down(s, log -> {
            final Hand a = new Hand(s, "pollard_a", log);
            a.player.setShiftKeyDown(false);
            a.click();
            a.player.setShiftKeyDown(true);
            Rows.guarded(true);
            a.click();
            Rows.guarded(false);
            s.check(stint(s, log).isEmpty(), "work began with no sneaking, or where a guard says no");
            a.click();
            s.check(step(s, log, "limb") == StepState.PENDING, "a sneaking click with an axe began nothing");
            // one limb stands up from the log, the others grow out to its sides
            final int up = wood(log).limbs().stream().filter(n -> Math.abs(a.limb(n).x) < 0.1).findFirst().orElseThrow();
            final List<Integer> sides = wood(log).limbs().stream().filter(n -> n != up).toList();
            final Vec3 first = a.limb(sides.get(0));
            final Vec3 last = a.limb(sides.get(1));
            a.hold(PickPhase.PRESS, first);
            s.later(A_LIMB - 5, () -> {
                a.hold(PickPhase.RELEASE, first);
                s.later(10, () -> {
                    s.check(wood(log).limbs().size() == LIMBS, "a limb came off that was let go of too early");
                    a.hold(PickPhase.PRESS, first);
                    s.later(5 + NOTICED, () -> {
                        s.check(wood(log).limbs().size() == 2 && !wood(log).limbs().contains(sides.get(0)), "with what was cut before, its first limb is not off: " + wood(log).limbs());
                        // the part of the log a hold tells of may be behind the limb that is looked at: here the last one, seen over the one that stands up
                        a.hold(PickPhase.SAMPLES, last, last.add(-4 * last.x, 2.4, 0));
                        s.later(A_LIMB + NOTICED, () -> {
                            s.check(wood(log).limbs().equals(List.of(sides.get(1))), "the hold went on to its second limb, and it has " + wood(log).limbs());
                            a.hold(PickPhase.SAMPLES, last);
                            s.later(A_LIMB + NOTICED, () -> trimmed(s, a));
                        });
                    });
                });
            });
        });
    }

    private static void trimmed(final Scene s, final Hand a) {
        s.check(wood(a.log).limbs().isEmpty(), "it still has " + wood(a.log).limbs());
        s.check(step(s, a.log, "limb") == StepState.PASSED && step(s, a.log, "buck") == StepState.PENDING, "with its limbs off its stem is not next");
        s.check(a.wear() == 2 * LIMBS, "three limbs wear the axe by " + a.wear());
        // 4,800 voxels a limb: a log, a stick and a bit, and the three bits together are one stick more
        s.gave(Items.OAK_LOG, LIMBS, LIMBS + 1 + BROKEN);
        a.hold(PickPhase.SAMPLES, a.stem(4));
        s.later(THE_STEM + NOTICED, () -> {
            s.check(s.logs().size() == 1, "the hold that took its last limb off cut on into its stem");
            s.ok();
        });
    }

    /** Held where it is to come in two it does, and nowhere else in that hold; both pieces lie where the whole lay, with all its wood. Cut down to one block the work on it is over, and a length cut off is a log of its own. */
    private static void bucked(final Scene s) {
        down(s, whole -> {
            final FelledLog log = trimmed(s, whole);
            final int wood = Arrays.stream(wood(log).wood().own()).sum();
            final Vec3 at = log.position();
            final Hand a = new Hand(s, "pollard_a", log);
            a.click();
            s.check(step(s, log, "limb") == StepState.PASSED, "a log with no limbs waits for them to come off");
            a.hold(PickPhase.PRESS, a.stem(3.2));
            // the hold wanders, and the cut stays where it was begun
            s.later(10, () -> a.hold(PickPhase.SAMPLES, a.stem(6)));
            s.later(THE_STEM + NOTICED, () -> {
                final List<FelledLog> pieces = s.logs();
                s.check(pieces.size() == 2 && wood(log).length() == 3, "it is in " + pieces.size() + " pieces, and its butt is " + wood(log).length() + " long");
                final FelledLog top = pieces.stream().filter(l -> l != log).findFirst().orElseThrow();
                s.check(log.position().equals(at) && top.position().distanceTo(at.add(0, 0, -3)) < 1e-3 && wood(top).length() == LONG - 3,
                        "the other piece is " + wood(top).length() + " long and lies " + top.position().subtract(at) + " from the butt");
                s.check(pieces.stream().mapToInt(l -> Arrays.stream(wood(l).wood().own()).sum()).sum() == wood, "cutting it lost wood");
                s.check(Arrays.equals(wood(log).wood().after(), wood(top).wood().before()), "the other piece does not know what was cut off before it");
                s.check(a.wear() == 4, "the cut wears the axe by " + a.wear());
                a.hold(PickPhase.SAMPLES, a.stem(1));
                s.later(THE_STEM + NOTICED, () -> {
                    s.check(s.logs().size() == 2, "the same hold cut it again");
                    a.hold(PickPhase.RELEASE, a.stem(1));
                    // past its end the last block is meant
                    a.hold(PickPhase.PRESS, a.stem(7));
                    s.later(THE_STEM + NOTICED, () -> {
                        s.check(wood(log).length() == 2 && s.logs().size() == 3, "its butt is " + wood(log).length() + " long");
                        a.hold(PickPhase.RELEASE, a.stem(1));
                        a.hold(PickPhase.PRESS, a.stem(1));
                        s.later(THE_STEM + NOTICED, () -> {
                            s.check(wood(log).length() == 1 && stint(s, log).isEmpty(), "it is one block long and the work on it is not over");
                            a.click();
                            s.check(stint(s, log).isEmpty(), "work began on a log with nothing left to cut off");
                            new Hand(s, "pollard_a", top).click();
                            s.check(step(s, top, "buck") == StepState.PENDING, "the length that was cut off cannot be cut up");
                            s.ok();
                        });
                    });
                });
            });
        });
    }

    /** While one works on it nobody else may, nor chop it to pieces; once they are gone, in the middle of a cut, it stays as it is and another goes on with it. Chopped to pieces under the work, the work is over. */
    private static void shared(final Scene s) {
        down(s, log -> {
            final Hand a = new Hand(s, "pollard_a", log);
            final Hand b = new Hand(s, "pollard_b", log);
            a.click();
            a.hold(PickPhase.PRESS, a.limb(1));
            b.click();
            s.check(stint(s, log).orElseThrow().holders().equals(Set.of(a.player.getUUID())), "somebody else took it out of their hands");
            for (int n = 0; n < 20; n++) b.strike();
            s.check(!log.isRemoved() && b.wear() == 0, "somebody chopped to pieces what another works on");
            s.later(A_LIMB - 10, () -> {
                a.walkOff();
                s.later(A_LIMB, () -> {
                    s.check(wood(log).limbs().size() == LIMBS, "a limb came off with nobody at it");
                    b.click();
                    b.hold(PickPhase.PRESS, b.limb(1));
                    s.later(10 + NOTICED, () -> {
                        s.check(wood(log).limbs().equals(List.of(2, 3)), "what the first one cut is forgotten: " + wood(log).limbs());
                        for (int n = 0; n < 20 && !log.isRemoved(); n++) b.strike();
                        s.check(log.isRemoved(), "whoever works on it may not chop it to pieces");
                        s.later(2, () -> {
                            s.check(stint(s, log).isEmpty(), "the log is gone and the work on it is not");
                            s.ok();
                        });
                    });
                });
            });
        });
    }

    /** One who takes up another's work may not cut where a guard forbids them to take the log: the no comes before the cut. */
    private static void forbidden(final Scene s) {
        down(s, log -> {
            final Hand a = new Hand(s, "pollard_a", log);
            a.click();
            a.walkOff();
            s.later(1, () -> {
                final Hand b = new Hand(s, "pollard_b", log);
                b.click();
                s.check(stint(s, log).orElseThrow().holders().equals(Set.of(b.player.getUUID())), "nobody else can go on with it");
                final Vec3 foot = b.limb(1);
                Rows.guarded(true);
                b.hold(PickPhase.PRESS, foot);
                Rows.guarded(false);
                b.hold(PickPhase.SAMPLES, foot);
                s.later(A_LIMB + NOTICED, () -> {
                    s.check(wood(log).limbs().size() == LIMBS, "it is cut by one who may not take it, or by the hold that was refused");
                    b.hold(PickPhase.RELEASE, foot);
                    b.hold(PickPhase.PRESS, foot);
                    s.later(A_LIMB + NOTICED, () -> {
                        s.check(wood(log).limbs().equals(List.of(2, 3)), "once they may, they cannot cut it: " + wood(log).limbs());
                        s.ok();
                    });
                });
            });
        });
    }

    // ---- how well it was felled --------------------------------------------------------------------------------------------

    /** Let down on its hinge a tree leaves sound wood, clear where its notch was true, plain where it was sawn right through. Whoever grades wood is told of all that comes off it but the plain, and there is as much of each. */
    private static void graded(final Scene s) {
        graded(s, false, false, Soundness.SOUND, () -> graded(s, true, false, Soundness.CLEAR, () -> graded(s, true, true, Soundness.PLAIN, s::ok)));
    }

    private static void graded(final Scene s, final boolean true_, final boolean through, final Soundness want, final Runnable then) {
        FellRows.oak(s, FellRows::upright, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.begin();
            a.notch(Direction.NORTH, true_);
            a.goTo(Direction.SOUTH);
            final Runnable down = () -> s.until(Saw.whole(8) + NOTICED, () -> !s.falling().isEmpty(), "the tree to go over", () -> s.fallen(() -> {
                final FelledLog log = s.log();
                s.check(wood(log).soundness() == want, "its wood is " + wood(log).soundness() + ", not " + want);
                Rows.told().clear();
                final Hand b = new Hand(s, "pollard_b", log);
                for (int n = 0; n < 2 * LONG && !log.isRemoved(); n++) b.strike();
                s.gave(Items.OAK_LOG, LONG, 0);
                final Map<ResourceLocation, Integer> told = want == Soundness.PLAIN ? Map.of() : Map.of(want == Soundness.CLEAR ? Graded.CLEAR : Graded.SOUND, LONG);
                s.check(Rows.told().equals(told), "of " + want + " wood was told " + Rows.told() + ", not " + told);
                then.run();
            }));
            if (through) {
                a.press();
                down.run();
            } else {
                a.sawToTheCreak(0, down);
            }
        });
    }

    // ---- split -----------------------------------------------------------------------------------------------------------

    /** With a wedge in the other hand a hold splits the stem along its grain: into so many pieces, with the wood that is left over, all told of as clear wood where the log was. A log too thin for one piece is not split, and nor is one whose wedge is put away. */
    private static void split(final Scene s) {
        down(s, whole -> {
            final CompoundTag clear = wood(trimmed(s, whole)).write();
            clear.putByte("soundness", (byte) Soundness.CLEAR.ordinal());
            final Vec3 at = s.log().position();
            s.log().discard();
            s.check(Landing.lay(s.level, Timber.read(clear).orElseThrow(), at), "the log finds no room where it lay");
            final FelledLog log = s.log();
            final Hand a = new Hand(s, "pollard_a", log);
            a.wedge(true);
            a.click();
            a.hold(PickPhase.PRESS, a.stem(3.2));
            s.check(a.at() == Cuts.ALONG, "with a wedge in the other hand it is being cut at " + a.at());
            s.later(THE_STEM / 2, () -> a.wedge(false));
            s.later(THE_STEM + NOTICED, () -> {
                s.check(s.logs().equals(List.of(log)) && a.at() == 0, "it was split with no wedge");
                a.hold(PickPhase.RELEASE, a.stem(3.2));
                a.wedge(true);
                Rows.told().clear();
                a.hold(PickPhase.PRESS, a.stem(6));
                s.later(NOTICED, () -> {
                    s.check(s.logs().isEmpty(), "a split that was all but through is not gone on with");
                    s.check(stint(s, log).isEmpty(), "the log is split and the work on it is not over");
                    // of 8 blocks 8 pixels thick, 2 pieces of 4 sticks in each 2 blocks, which is half the wood
                    s.gave(Items.OAK_LOG, LONG / 2, BROKEN + 8 * LONG / 2);
                    s.check(Rows.told().equals(Map.of(Graded.CLEAR, LONG / 2 + 8 * LONG / 2)), "of the pieces was told " + Rows.told());
                    s.check(a.wear() == 4, "the split wears the axe by " + a.wear());
                    s.lay(() -> lucky(s, clear));
                });
            });
        });
    }

    /** Split with Fortune a log gives what it gives chopped with Fortune. */
    private static void lucky(final Scene s, final CompoundTag clear) {
        s.check(Landing.lay(s.level, Timber.read(clear).orElseThrow(), Vec3.atBottomCenterOf(s.base)), "the second log finds no room");
        final Hand a = new Hand(s, "pollard_a", s.log());
        a.player.getMainHandItem().enchant(s.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        a.wedge(true);
        a.click();
        a.hold(PickPhase.PRESS, a.stem(3.2));
        s.later(THE_STEM + NOTICED, () -> {
            s.check(s.logs().isEmpty(), "with Fortune it is not split");
            // three quarters more than its 8 logs, and 4 of all those are in the pieces
            s.gave(Items.OAK_LOG, LONG * 7 / 4 - LONG / 2, 8 * LONG / 2);
            s.lay(() -> thin(s));
        });
    }

    private static void thin(final Scene s) {
        final List<Timber.Block> twig = List.of(Timber.Block.grown(BlockPos.ZERO, THIN, new int[] {0, THIN, 0, 0, 0, 0}, 0), Timber.Block.grown(BlockPos.ZERO.above(), THIN, new int[] {THIN, 0, 0, 0, 0, 0}, 0));
        s.check(Landing.lay(s.level, Timber.felled(Scene.species("oak").getRegistryName(), Direction.NORTH, Soundness.PLAIN, twig, Limbs.of(twig), new BitSet()), Vec3.atBottomCenterOf(s.base)), "a thin log finds no room");
        final Hand thin = new Hand(s, "pollard_a", s.log());
        thin.wedge(true);
        thin.click();
        thin.hold(PickPhase.PRESS, thin.stem(1));
        s.check(thin.at() == 0, "a log too thin for one piece is being split");
        s.ok();
    }
}
