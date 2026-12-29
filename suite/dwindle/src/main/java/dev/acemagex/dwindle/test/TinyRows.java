package dev.acemagex.dwindle.test;

import com.mojang.datafixers.util.Either;
import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.body.Small;
import dev.acemagex.dwindle.tiny.Refused;
import dev.acemagex.dwindle.tiny.WayBack;
import dev.acemagex.dwindle.tiny.WayIn;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForgeMod;

/** What is different for a tiny player among the large, in a running world. Beside each thing refused stands the same thing done at full size. */
final class TinyRows {

    private static final double TINY = Scene.TINY;

    private TinyRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("unnoticed", TinyRows::unnoticed);
        rows.put("bosses", TinyRows::bosses);
        rows.put("harmless", TinyRows::harmless);
        rows.put("bystanders", TinyRows::bystanders);
        rows.put("no-breaking", TinyRows::noBreaking);
        rows.put("snowball", TinyRows::snowball);
        rows.put("no-digging", TinyRows::noDigging);
        rows.put("no-placing", TinyRows::noPlacing);
        rows.put("no-shooting", TinyRows::noShooting);
        rows.put("no-bed", TinyRows::noBed);
        rows.put("no-blasts", TinyRows::noBlasts);
        rows.put("drink", TinyRows::drink);
        rows.put("grow-alone", TinyRows::growAlone);
        rows.put("buried", TinyRows::buried);
        rows.put("shallow", TinyRows::shallow);
        rows.put("let-go", TinyRows::letGo);
    }

    private static <T extends Mob> T mob(final Scene s, final EntityType<T> type, final double dx) {
        final T m = put(s, type, dx, 0);
        m.setPersistenceRequired();
        return m;
    }

    private static <T extends Entity> T put(final Scene s, final EntityType<T> type, final double dx, final double dz) {
        final T e = type.create(s.level);
        e.moveTo(s.at.getX() + 0.5 + dx, s.at.getY(), s.at.getZ() + 0.5 + dz, 90, 0);
        s.level.addFreshEntity(e);
        return e;
    }

    // ---- the others ---------------------------------------------------------------------------------------------------

    /** A zombie goes for a player, forgets them as they shrink beside it, and goes for them again once they are big. */
    private static void unnoticed(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Zombie z = mob(s, EntityType.ZOMBIE, 5);
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); // the sun is up
        s.until(200, () -> z.getTarget() == p, "the zombie to go for them at full size", () -> {
            s.check(s.types("dwindle @") == 1, "they shrink");
            s.until(20, () -> z.getTarget() == null, "the zombie to forget them", () -> {
                s.near(p.getVisibilityPercent(z), 0, 1e-9, "how well the zombie sees a tiny one");
                z.setTarget(p);
                s.check(z.getTarget() == null, "it is not set on a tiny one either");
                final EnderMan man = put(s, EntityType.ENDERMAN, -5, 0);
                s.check(CommonHooks.shouldSuppressEnderManAnger(man, p, ItemStack.EMPTY), "an enderman minds the look of a tiny one");
                man.discard();
                s.later(60, () -> {
                    s.check(z.getTarget() == null, "it goes for a tiny one " + z.distanceTo(p) + " blocks off");
                    s.check(p.getHealth() == p.getMaxHealth(), "somebody hurt them");
                    s.types("dwindle grow @");
                    s.until(200, () -> z.getTarget() == p, "the zombie to go for them again", () -> {
                        z.discard();
                        s.ok();
                    });
                });
            });
        });
    }

    /** The dragon and the side heads of a wither pick a player by themselves. Neither thinks here, so whatever changes is Dwindle's doing. */
    private static void bosses(final Scene s) {
        final ServerPlayer p = s.who.player();
        final EnderDragon dragon = EntityType.ENDER_DRAGON.create(s.level);
        dragon.setNoAi(true);
        dragon.moveTo(s.at.getX(), s.at.getY() + 30, s.at.getZ(), 0, 0);
        s.level.addFreshEntity(dragon);
        final WitherBoss wither = EntityType.WITHER.create(s.level);
        wither.setNoAi(true);
        wither.moveTo(s.at.getX() + 5.5, s.at.getY(), s.at.getZ() + 0.5, 0, 0);
        s.level.addFreshEntity(wither);
        dragon.getPhaseManager().setPhase(EnderDragonPhase.STRAFE_PLAYER);
        for (int head = 1; head < 3; head++) wither.setAlternativeTarget(head, p.getId());
        s.later(12, () -> {
            s.check(spits(dragon) && wither.getAlternativeTarget(1) == p.getId(), "at full size both stay after them");
            s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
            s.later(3, () -> {
                s.check(!spits(dragon), "the dragon goes on after a tiny one");
                s.later(10, () -> {
                    s.check(wither.getAlternativeTarget(1) == 0 && wither.getAlternativeTarget(2) == 0, "a wither's head goes on after a tiny one");
                    dragon.discard();
                    wither.discard();
                    s.ok();
                });
            });
        });
    }

    private static boolean spits(final EnderDragon dragon) {
        return dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.STRAFE_PLAYER;
    }

    private static void harmless(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Cow cow = mob(s, EntityType.COW, 1.5);
        cow.setNoAi(true);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(3, () -> {
            final Arrow arrow = new Arrow(s.level, p, new ItemStack(Items.ARROW), null);
            p.attack(cow);
            s.check(!cow.hurt(s.level.damageSources().playerAttack(p), 5) && !cow.hurt(s.level.damageSources().arrow(arrow, p), 5)
                    && !cow.hurt(s.level.damageSources().indirectMagic(p, p), 5), "a blow, an arrow or a spell of a tiny player's counts");
            s.check(!cow.addEffect(new MobEffectInstance(MobEffects.POISON, 100), p), "their poison takes");
            final AreaEffectCloud cloud = new AreaEffectCloud(s.level, cow.getX(), cow.getY(), cow.getZ());
            cloud.setOwner(p);
            s.check(!cow.addEffect(new MobEffectInstance(MobEffects.POISON, 100), cloud), "the cloud of a potion they threw takes");
            s.level.explode(p, cow.getX() + 1, cow.getY(), cow.getZ(), 2, Level.ExplosionInteraction.NONE);
            s.check(cow.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100), p), "what helps is not refused");
            s.check(cow.getHealth() == cow.getMaxHealth() && cow.getLastHurtByMob() == null && !cow.isOnFire(), "the cow felt something: " + cow.getHealth());
            s.near(cow.getDeltaMovement().horizontalDistance(), 0, 1e-6, "how fast the cow was pushed");
            s.types("dwindle grow @");
            s.later(3, () -> {
                p.attack(cow);
                s.check(cow.getHealth() < cow.getMaxHealth(), "at full size the same blow hurts");
                cow.discard();
                s.ok();
            });
        });
    }

    /** A tiny player's blow at another tiny creature: it hurts that one, and leaves a cow beside them where it stands. */
    private static void bystanders(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Cow cow = mob(s, EntityType.COW, 2);
        cow.setNoAi(true);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(3, () -> {
            cow.setDeltaMovement(Vec3.ZERO);
            smash(s, true);
            s.near(cow.getDeltaMovement().length(), 0, 1e-6, "how fast the smash of a tiny one's mace throws the cow");
            s.check(!CommonHooks.fireSweepAttack(p, cow, true).isSweeping(), "a tiny one's sword sweeps");
            s.types("dwindle grow @");
            s.later(3, () -> {
                smash(s, false);
                s.check(cow.getDeltaMovement().y > 0.5, "at full size the same smash throws the cow: " + cow.getDeltaMovement());
                s.check(CommonHooks.fireSweepAttack(p, cow, true).isSweeping(), "at full size a sword sweeps");
                cow.discard();
                s.ok();
            });
        });
    }

    /** Out of a fall of five blocks, with a mace, onto a tiny pig. */
    private static void smash(final Scene s, final boolean tiny) {
        final ServerPlayer p = s.who.player();
        final Pig pig = mob(s, EntityType.PIG, 0.2);
        pig.setNoAi(true);
        pig.getAttribute(Attributes.SCALE).setBaseValue(TINY);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        p.fallDistance = 5;
        p.attack(pig);
        s.check(pig.getHealth() < pig.getMaxHealth(), "the blow at a tiny pig hurts it, " + (tiny ? "tiny" : "at full size"));
        p.fallDistance = 0;
        pig.discard();
    }

    /** What a blow breaks although it is no living body, or one that asks nobody. */
    private static void noBreaking(final Scene s) {
        final ServerPlayer p = s.who.player();
        Scene.fill(s.level, s.at.offset(0, 0, -2), s.at.offset(0, 1, -2), Blocks.STONE);
        final Boat boat = put(s, EntityType.BOAT, 3, 0);
        final ArmorStand stand = put(s, EntityType.ARMOR_STAND, 0, 3);
        final EndCrystal crystal = put(s, EntityType.END_CRYSTAL, -5, -5);
        final ItemFrame frame = new ItemFrame(s.level, s.at.north(), Direction.SOUTH);
        s.level.addFreshEntity(frame);
        final Entity[] all = {boat, stand, crystal, frame};
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(3, () -> {
            for (final Entity e : all) for (int i = 0; i < 3; i++) p.attack(e);
            for (final Entity e : all) s.check(e.isAlive(), "a tiny one breaks " + e.getType());
            s.near(boat.getDamage(), 0, 0, "what the boat has taken");
            crystal.discard(); // its blast at full size is not wanted here
            s.types("dwindle grow @");
            s.later(3, () -> {
                p.attack(frame);
                p.attack(stand);
                p.attack(stand);
                p.attack(boat);
                s.check(!frame.isAlive() && !stand.isAlive() && boat.getDamage() > 0, "at full size the same blows count: frame " + frame.isAlive() + ", stand " + stand.isAlive() + ", boat " + boat.getDamage());
                boat.discard();
                s.ok();
            });
        });
    }

    /** Every hit of a tiny player's on a full-size one, whatever deals it: no damage, the sound of a hit, a small push. */
    private static void snowball(final Scene s) {
        final ServerPlayer p = s.who.player();
        final StandIn other = s.joinsToo("dw_struck");
        final ServerPlayer q = other.player();
        q.teleportTo(s.level, s.at.getX() + 1.5, s.at.getY(), s.at.getZ() + 0.5, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        // nobody is hurt in their first three seconds
        s.later(70, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
            other.damages();
            q.setDeltaMovement(Vec3.ZERO);
            p.attack(q);
            struck(s, other, "a sword");
            q.setDeltaMovement(Vec3.ZERO);
            p.attack(q);
            s.near(q.getDeltaMovement().length(), 0, 1e-6, "the push of a second hit in the same tick");
            s.later(12, () -> {
                q.setDeltaMovement(Vec3.ZERO);
                final Arrow arrow = new Arrow(s.level, p, new ItemStack(Items.ARROW), null);
                arrow.setPos(q.getX() - 0.5, q.getY(), q.getZ());
                q.hurt(s.level.damageSources().arrow(arrow, p), 6);
                struck(s, other, "an arrow");
                s.types("dwindle grow @");
                s.later(12, () -> {
                    p.attack(q);
                    s.check(q.getHealth() < q.getMaxHealth(), "at full size the sword hurts");
                    s.ok();
                });
            });
        });
    }

    private static void struck(final Scene s, final StandIn who, final String by) {
        final ServerPlayer q = who.player();
        s.check(q.getHealth() == q.getMaxHealth(), by + " hurt them: " + q.getHealth());
        s.check(who.damages() == 1, "they don't hear and see one hit by " + by);
        final Vec3 push = q.getDeltaMovement();
        s.check(push.x > 0.1 && push.horizontalDistance() < 0.45, "the push of " + by + " is " + push);
    }

    // ---- what they are too small for ----------------------------------------------------------------------------------

    private static void noDigging(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos log = s.at.east();
        Scene.fill(s.level, log, log, Blocks.OAK_LOG);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_AXE));
        s.check(p.getDigSpeed(s.level.getBlockState(log), log) > 1, "at full size they dig");
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            s.near(p.getDigSpeed(s.level.getBlockState(log), log), 0, 0, "how fast a tiny one digs");
            p.gameMode.destroyBlock(log);
            s.check(s.level.getBlockState(log).is(Blocks.OAK_LOG), "a mod breaks a block in a tiny one's name");
            use(s, new ItemStack(Items.NETHERITE_AXE), log, Direction.WEST);
            s.check(s.level.getBlockState(log).is(Blocks.OAK_LOG), "an axe strips bark for a tiny one");
            p.setGameMode(GameType.CREATIVE);
            s.check(CommonHooks.onLeftClickBlock(p, log, Direction.WEST, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK).isCanceled(), "a tiny one's click in creative is let through");
            digs(p, log);
            s.check(s.level.getBlockState(log).is(Blocks.OAK_LOG), "a tiny one breaks blocks in creative");
            // what a mod of the suite has asked for by name is its own work, once
            Refused.touches(new TouchQuery(new TouchActor.Player(p), s.level, log, TouchKind.BREAK, Dwindle.id("test"), TouchOrigin.SUITE));
            p.gameMode.destroyBlock(log);
            s.check(s.level.getBlockState(log).isAir(), "work that the suite asked for is refused");
            Scene.fill(s.level, log, log, Blocks.OAK_LOG);
            s.types("dwindle grow @");
            digs(p, log);
            s.check(s.level.getBlockState(log).isAir(), "at full size the same click breaks it");
            s.ok();
        });
    }

    private static void digs(final ServerPlayer p, final BlockPos at) {
        p.gameMode.handleBlockBreakAction(at, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.WEST, p.level().getMaxBuildHeight(), 0);
    }

    /** Uses this on a face of a block, and gives back what the game says of it. */
    private static InteractionResult use(final Scene s, final ItemStack stack, final BlockPos on, final Direction face) {
        final ServerPlayer p = s.who.player();
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        final Vec3 at = Vec3.atCenterOf(on).relative(face, 0.5);
        return p.gameMode.useItemOn(p, s.level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(at, face, on, false));
    }

    private static InteractionResult use(final Scene s, final ItemStack stack) {
        final ServerPlayer p = s.who.player();
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p.gameMode.useItem(p, s.level, stack, InteractionHand.MAIN_HAND);
    }

    private static void noPlacing(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos floor = s.at.offset(1, -1, 0);
        final BlockPos over = floor.above();
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            for (final Item item : new Item[] {Items.STONE, Items.TORCH, Items.WATER_BUCKET, Items.FLINT_AND_STEEL, Items.ARMOR_STAND}) {
                use(s, new ItemStack(item), floor, Direction.UP);
                s.check(s.level.getBlockState(over).isAir() && s.level.getEntities(p, new AABB(over)).isEmpty(), "a tiny one sets down " + item);
            }
            p.setXRot(90); // straight down, where the bucket would be emptied
            use(s, new ItemStack(Items.WATER_BUCKET));
            s.check(s.level.getFluidState(s.at).isEmpty(), "a tiny one empties a bucket");
            pad(s);
            s.check(s.level.getBlockState(s.at.south()).isAir(), "a tiny one lays a lily pad");
            // a lever is not theirs to place, and theirs to pull
            s.level.setBlock(over, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), 2);
            use(s, new ItemStack(Items.STONE), over, Direction.UP);
            s.check(s.level.getBlockState(over).getValue(LeverBlock.POWERED), "a tiny one can't pull a lever with something in the hand");
            Scene.fill(s.level, over, over, Blocks.AIR);
            // what is eaten and planted too is still eaten
            Scene.fill(s.level, floor, floor, Blocks.GRASS_BLOCK);
            final InteractionResult on = use(s, new ItemStack(Items.SWEET_BERRIES), floor, Direction.UP);
            s.check(on == InteractionResult.PASS && s.level.getBlockState(over).isAir(), "a tiny one plants berries: " + on);
            p.getFoodData().setFoodLevel(10);
            use(s, new ItemStack(Items.SWEET_BERRIES));
            s.check(p.isUsingItem(), "a tiny one can't eat berries");
            p.stopUsingItem();
            s.types("dwindle grow @");
            s.later(2, () -> {
                use(s, new ItemStack(Items.STONE), floor, Direction.UP);
                s.check(s.level.getBlockState(over).is(Blocks.STONE), "at full size the same stone is placed");
                pad(s);
                s.check(s.level.getBlockState(s.at.south()).is(Blocks.LILY_PAD), "at full size the same lily pad is laid");
                s.ok();
            });
        });
    }

    /** Lays a lily pad on water near by; a tiny player is given a long arm for it, so that only the rule stands in the way. */
    private static void pad(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos water = s.at.offset(0, -1, 1);
        Scene.fill(s.level, water, water, Blocks.WATER);
        final AttributeInstance arm = p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        arm.addOrUpdateTransientModifier(new AttributeModifier(Dwindle.id("test_arm"), 100, AttributeModifier.Operation.ADD_VALUE));
        p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(water).add(0, 0.38, 0.45)); // its far edge: from so low, the floor hides the rest
        use(s, new ItemStack(Items.LILY_PAD));
        arm.removeModifier(Dwindle.id("test_arm"));
    }

    private static void noShooting(final Scene s) {
        final ServerPlayer p = s.who.player();
        p.getInventory().setItem(9, new ItemStack(Items.ARROW, 8)); // add() would lay them in the hand
        use(s, new ItemStack(Items.BOW));
        s.check(p.isUsingItem(), "at full size they draw the bow");
        // drawn as they shrink: it is let down
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            s.check(!p.isUsingItem(), "the bow stays drawn");
            for (final Item item : new Item[] {Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.SNOWBALL, Items.EGG, Items.SPLASH_POTION, Items.ENDER_PEARL, Items.FISHING_ROD, Items.WIND_CHARGE}) {
                final ItemStack stack = new ItemStack(item);
                use(s, stack);
                s.check(!p.isUsingItem() && stack.getCount() == 1 && p.fishing == null, "a tiny one shoots or throws with " + item);
            }
            s.types("dwindle grow @");
            s.later(2, () -> {
                final ItemStack stack = new ItemStack(Items.SNOWBALL);
                use(s, stack);
                s.check(stack.isEmpty(), "at full size the same snowball flies");
                s.ok();
            });
        });
    }

    private static void noBed(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos foot = s.at.east();
        s.level.setBlock(foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT), 2);
        s.level.setBlock(foot.east(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.HEAD), 2);
        s.level.setDayTime(6000);
        s.later(2, () -> {
            final Either<Player.BedSleepingProblem, ?> big = p.startSleepInBed(foot.east());
            s.check(big.left().filter(w -> w != Player.BedSleepingProblem.OTHER_PROBLEM).isPresent(), "by day a full-size player hears of the day: " + big);
            s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
            s.later(2, () -> {
                final Either<Player.BedSleepingProblem, ?> small = p.startSleepInBed(foot.east());
                s.check(small.left().filter(w -> w == Player.BedSleepingProblem.OTHER_PROBLEM).isPresent() && !p.isSleeping(), "a tiny one sleeps: " + small);
                s.ok();
            });
        });
    }

    /** What goes off at a click, with nobody named for it: here an anchor, in the Nether a bed. */
    private static void noBlasts(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos there = s.at.offset(2, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            s.level.setBlock(there, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 1), 2);
            use(s, ItemStack.EMPTY, there, Direction.WEST);
            s.check(s.level.getBlockState(there).is(Blocks.RESPAWN_ANCHOR), "a tiny one sets off an anchor");
            Scene.fill(s.level, there, there, Blocks.TNT);
            use(s, new ItemStack(Items.FLINT_AND_STEEL), there, Direction.WEST);
            use(s, new ItemStack(Items.FIRE_CHARGE), there, Direction.WEST);
            s.check(s.level.getBlockState(there).is(Blocks.TNT), "a tiny one lights TNT");
            s.types("dwindle grow @");
            s.later(2, () -> {
                use(s, new ItemStack(Items.FLINT_AND_STEEL), there, Direction.WEST);
                s.check(s.level.getBlockState(there).isAir(), "at full size the same flint lights it");
                s.level.getEntitiesOfClass(PrimedTnt.class, new AABB(there).inflate(3)).forEach(Entity::discard);
                s.ok();
            });
        });
    }

    // ---- in and out ---------------------------------------------------------------------------------------------------

    private static void drink(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Boat boat = EntityType.BOAT.create(s.level);
        boat.setPos(Vec3.atBottomCenterOf(s.at.offset(3, 0, 0)));
        s.level.addFreshEntity(boat);
        p.startRiding(boat, true);
        use(s, new ItemStack(WayIn.DRAUGHT.get()));
        s.check(!p.isUsingItem(), "they drink it on a ride");
        p.stopRiding();
        s.stands(s.level, Vec3.atBottomCenterOf(s.at));
        // they sit down in the middle of it, with a second draught in the hand: both are kept, and no bottle comes of it
        use(s, new ItemStack(WayIn.DRAUGHT.get(), 2));
        s.check(p.isUsingItem(), "they drink it");
        s.later(5, () -> {
            p.startRiding(boat, true);
            s.later(40, () -> {
                s.check(!p.isUsingItem() && p.getMainHandItem().getCount() == 2 && p.getInventory().countItem(Items.GLASS_BOTTLE) == 0, "a draught is used up on a ride: " + p.getMainHandItem());
                s.near(p.getScale(), 1, 0, "the size on a ride");
                p.stopRiding();
                boat.discard();
                s.stands(s.level, Vec3.atBottomCenterOf(s.at));
                use(s, new ItemStack(WayIn.DRAUGHT.get()));
                s.until(60, () -> !p.isUsingItem(), "the draught to be drunk", () -> {
                    s.near(p.getScale(), TINY, 1e-6, "the size");
                    s.check(p.getMainHandItem().is(Items.GLASS_BOTTLE), "the bottle is left");
                    final ItemStack second = new ItemStack(WayIn.DRAUGHT.get());
                    use(s, second);
                    s.check(!p.isUsingItem() && second.getCount() == 1, "a tiny one drinks a second");
                    s.ok();
                });
            });
        });
    }

    /** By the key and by the command, for somebody who may give no commands, from a hole with no room. */
    private static void growAlone(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos hole = s.at.offset(0, 0, 20);
        s.check(!p.hasPermissions(2), "the stand-in is an operator, so this shows nothing");
        s.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "dwindle");
        s.near(p.getScale(), 1, 0, "the size of one who may not shrink themselves by command");
        s.hole(s.level, hole);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.stands(s.level, Vec3.atBottomCenterOf(hole));
        s.later(3, () -> {
            s.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "dwindle grow");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.5, "where they had room");
            s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
            s.stands(s.level, Vec3.atBottomCenterOf(hole));
            s.later(12, () -> {
                WayBack.pressed(p);
                s.bigAndFree();
                s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.5, "where they had room, by the key");
                s.check(Small.OF.get(p).equals(Small.BIG), "nothing is kept of it");
                s.ok();
            });
        });
    }

    /** A block is set down on a tiny player, and then solid stone about them. */
    private static void buried(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Vec3 at = Vec3.atBottomCenterOf(s.at);
        s.smallAt(s.level, at);
        s.later(3, () -> {
            Scene.fill(s.level, s.at, s.at, Blocks.SAND);
            s.later(8, () -> {
                out(s, p);
                s.isAt(s.level, at, 1.5, "beside the sand or on it");
                s.near(p.getScale(), TINY, 1e-6, "the size");
                final BlockPos now = p.blockPosition();
                Scene.fill(s.level, now.offset(-3, -1, -3), now.offset(3, 3, 3), Blocks.STONE);
                s.later(8, () -> {
                    out(s, p);
                    s.near(p.getScale(), TINY, 1e-6, "the size");
                    s.check(p.isAlive(), "they live");
                    s.ok();
                });
            });
        });
    }

    private static void out(final Scene s, final ServerPlayer p) {
        s.check(s.level.noBlockCollision(p, p.getBoundingBox().deflate(1e-6)), "they are in a block still");
    }

    // ---- lengths ------------------------------------------------------------------------------------------------------

    /** In water that covers them by less than twice their height they breathe; in a full block of it they don't. */
    private static void shallow(final Scene s) {
        final ServerPlayer p = s.who.player();
        for (final Direction d : Direction.Plane.HORIZONTAL) Scene.fill(s.level, s.at.relative(d), s.at.relative(d), Blocks.STONE);
        s.level.setBlock(s.at, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 6), 2); // two ninths of a block deep
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(3, () -> {
            s.check(p.getEyeInFluidType() == NeoForgeMod.WATER_TYPE.value(), "their eyes are not under water, so this shows nothing");
            s.near(p.getAirSupply(), p.getMaxAirSupply(), 0, "their air in shallow water");
            s.level.setBlock(s.at, Blocks.WATER.defaultBlockState(), 2);
            s.stands(s.level, Vec3.atBottomCenterOf(s.at));
            s.later(5, () -> {
                s.check(p.getAirSupply() < p.getMaxAirSupply(), "in deep water they breathe too");
                s.ok();
            });
        });
    }

    private static void letGo(final Scene s) {
        final ServerPlayer p = s.who.player();
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            final ItemEntity thrown = p.drop(new ItemStack(Items.STONE), false);
            s.check(thrown != null && thrown.getY() > p.getY(), "what they throw begins in the ground: " + (thrown == null ? "nothing" : "" + thrown.getY()));
            s.later(10, () -> {
                s.check(thrown.getY() > s.at.getY() - 0.01, "it fell through the floor, to " + thrown.getY());
                thrown.discard();
                s.ok();
            });
        });
    }
}
