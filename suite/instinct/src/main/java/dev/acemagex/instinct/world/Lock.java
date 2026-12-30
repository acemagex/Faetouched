package dev.acemagex.instinct.world;

import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What nobody may do in the land of a guardian while it lives, and how they are told (docs/guardians.md). Breaking, placing and
 * explosions come from Heddle, which asks {@link #judge}; buckets, blocks used by hand, pistons and hits from outside are the game's
 * own events.
 */
public final class Lock {
    /** Blocks that may be used there, and those that may be broken too. */
    private static final TagKey<Block> OPEN = tag("guardian/open");
    private static final TagKey<Block> GIVES = tag("guardian/gives");
    /** Ticks between two looks at where a player is, between two sounds for one, and until one who goes on digging is told that it is no use. */
    private static final int SELDOM = 5;
    private static final int QUIET = 5;
    private static final int DIGS = 6;

    /** Whether a click on such a block does something, and whether an item of that kind does something to a block it is used on. */
    private static final ClassValue<Boolean> USED = new ClassValue<>() {
        @Override
        protected Boolean computeValue(final Class<?> block) {
            return overrides(block, BlockBehaviour.class, "useWithoutItem") || overrides(block, BlockBehaviour.class, "useItemOn");
        }
    };
    private static final ClassValue<Boolean> ACTS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(final Class<?> item) {
            return overrides(item, Item.class, "useOn") || overrides(item, Item.class, "onItemUseFirst");
        }
    };

    private record Dig(BlockPos at, int since) {
    }

    private final Minds minds;
    /** In whose land each player was when last looked for. */
    private final Map<UUID, Guarded> where = new HashMap<>();
    private final Map<UUID, Dig> digs = new HashMap<>();
    private final Map<UUID, Integer> heard = new HashMap<>();
    /** What their own games are told, to show its edge. */
    final GuardNet news = new GuardNet();
    final Keeper keeper;

    public Lock(final Minds minds) {
        this.minds = minds;
        keeper = new Keeper(minds);
    }

    private static TagKey<Block> tag(final String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("instinct", name));
    }

    /** Whether a class or one it is made from, down to a base, has a method of that name of its own. */
    private static boolean overrides(final Class<?> what, final Class<?> base, final String method) {
        try {
            for (Class<?> c = what; c != null && c != base; c = c.getSuperclass()) {
                for (final var m : c.getDeclaredMethods()) if (m.getName().equals(method)) return true;
            }
            return false;
        } catch (final LinkageError e) { // it names a class of a mod that is not there
            return true;
        }
    }

    public void register(final IEventBus mod, final IEventBus bus) {
        mod.addListener(RegisterPayloadHandlersEvent.class, GuardNet::register);
        mod.addListener(RegisterHeddleEvent.class, e -> e.touchGuard(ResourceLocation.fromNamespaceAndPath("instinct", "guardian"), Lock::judge));
        // Heddle has judged by now, and told them why
        bus.addListener(EventPriority.LOWEST, true, BlockEvent.BreakEvent.class, e -> {
            if (!e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer p) || Guardians.of(p.serverLevel()).at(e.getPos()) == null) return;
            digs.remove(p.getUUID()); // told already
            spark(p, beside(p, e.getPos()));
        });
        bus.addListener(EventPriority.LOWEST, true, BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.isCanceled() && e.getEntity() instanceof ServerPlayer p && Guardians.of(p.serverLevel()).at(e.getPos()) != null) {
                spark(p, beside(p, e.getPos()));
                p.containerMenu.sendAllDataToRemote(); // their own game took one off the stack already
            }
        });
        bus.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.LeftClickBlock.class, this::onDig);
        bus.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickBlock.class, this::onUse);
        bus.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.RightClickItem.class, this::onPour);
        bus.addListener(EventPriority.HIGHEST, false, BlockEvent.BlockToolModificationEvent.class, e -> {
            if (!(e.getPlayer() instanceof ServerPlayer p)) return;
            final Guarded g = Guardians.of(p.serverLevel()).at(e.getPos());
            if (g == null) return;
            e.setCanceled(true);
            if (!e.isSimulated()) refuse(p, g, beside(p, e.getPos()));
        });
        bus.addListener(PistonEvent.Pre.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && pushes(level, e)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, false, LivingIncomingDamageEvent.class, this::onHit);
        bus.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, e -> {
            final Guarded g = of(e.getEntity());
            if (g != null) ends((ServerLevel) e.getEntity().level(), g, "it was beaten", true);
        });
        // whatever takes it out of the world but its death, it comes back by its record
        bus.addListener(EntityLeaveLevelEvent.class, e -> {
            final Guarded g = of(e.getEntity());
            if (g != null && g.mob == e.getEntity()) Keeper.left(Guardians.of((ServerLevel) e.getLevel()), g);
        });
        bus.addListener(ServerStoppingEvent.class, e -> {
            for (final ServerLevel level : e.getServer().getAllLevels()) {
                final Guardians here = Guardians.of(level);
                if (!here.none()) here.setDirty();
            }
        });
        bus.addListener(EntityTravelToDimensionEvent.class, e -> {
            if (of(e.getEntity()) != null) e.setCanceled(true);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> forget(e.getEntity().getUUID()));
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> news.forget(e.getEntity().getUUID()));
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(ChunkEvent.Load.class, e -> {
            if (e.isNewChunk() && e.getLevel() instanceof ServerLevel level) Places.made(level, e.getChunk().getPos(), minds.trees);
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            where.clear();
            digs.clear();
            heard.clear();
            news.clear();
        });
    }

    /** The land that a creature guards, or null. */
    @Nullable
    private static Guarded of(final Entity e) {
        return e instanceof Mob mob && mob.level() instanceof ServerLevel level ? Guardians.of(level).by(mob.getUUID()) : null;
    }

    // ---- the lock ----

    /** Heddle's question. A guardian that fells a tree, and what grows or falls by itself, is let through. */
    private static Verdict judge(final TouchQuery q) {
        final boolean blast = q.asker().equals(GameCauses.EXPLOSION);
        final boolean hand = !blast && q.actor() instanceof TouchActor.Player;
        if (!hand && !blast && !q.asker().equals(GameCauses.FLUID)) return Verdict.yes();
        final Guarded g = Guardians.of(q.level()).at(q.pos());
        if (g == null) return Verdict.yes();
        if (hand && q.kind() != TouchKind.PLACE && q.level().getBlockState(q.pos()).is(q.kind() == TouchKind.BREAK ? GIVES : OPEN)) return Verdict.yes();
        return Verdict.no(no(g));
    }

    private void onDig(final PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        digs.remove(p.getUUID());
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        final Guarded g = Guardians.of(p.serverLevel()).at(e.getPos());
        if (g == null || p.serverLevel().getBlockState(e.getPos()).is(GIVES)) return;
        e.setUseBlock(TriState.FALSE); // some blocks answer to being struck
        digs.put(p.getUUID(), new Dig(e.getPos().immutable(), p.server.getTickCount()));
    }

    /**
     * A click on a block. The whole click is refused, so nothing is undone afterwards: what an item had dropped would stay. A tool is let
     * through to the game's own question about tools, for most of its clicks do nothing; and a block to Heddle's.
     */
    private void onUse(final PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        final Guardians here = Guardians.of(p.serverLevel());
        if (here.none()) return;
        final Guarded on = here.at(e.getPos());
        final Guarded before = e.getFace() == null ? null : here.at(e.getPos().relative(e.getFace()));
        if (on == null && before == null) return;
        final ItemStack with = e.getItemStack();
        final boolean aside = p.isSecondaryUseActive() && !(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty());
        final var state = p.serverLevel().getBlockState(e.getPos());
        final boolean used = on != null && !state.is(OPEN);
        if (used && aside) e.setUseBlock(TriState.FALSE);
        final boolean acts = !(with.getItem() instanceof BlockItem) && !with.has(DataComponents.TOOL) && ACTS.get(with.getItem().getClass());
        if (!acts && !(used && !aside && USED.get(state.getBlock().getClass()))) return;
        if (acts && !aside && on != null && !used) { // a door opens whatever they hold
            e.setUseItem(TriState.FALSE);
            return;
        }
        e.setCanceled(true);
        refuse(p, on != null ? on : before, e.getHitVec().getLocation());
        p.containerMenu.sendAllDataToRemote();
    }

    /** A bucket is used on what they look at, as is a lily pad and whatever else holds a liquid. */
    private void onPour(final PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || Guardians.of(p.serverLevel()).none()) return;
        final ItemStack with = e.getItemStack();
        if (with.getUseDuration(p) > 0) return; // milk is drunk
        if (!(with.getItem() instanceof BucketItem) && !(with.getItem() instanceof PlaceOnWaterBlockItem) && with.getCapability(Capabilities.FluidHandler.ITEM) == null) return;
        for (final ClipContext.Fluid fluids : new ClipContext.Fluid[] {ClipContext.Fluid.NONE, ClipContext.Fluid.SOURCE_ONLY}) {
            final Vec3 eye = p.getEyePosition();
            final BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1).scale(p.blockInteractionRange())), ClipContext.Block.OUTLINE, fluids, p));
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            final Guarded on = Guardians.of(p.serverLevel()).at(hit.getBlockPos());
            final Guarded g = on != null ? on : Guardians.of(p.serverLevel()).at(hit.getBlockPos().relative(hit.getDirection()));
            if (g == null) continue;
            e.setCanceled(true);
            refuse(p, g, hit.getLocation());
            p.containerMenu.sendAllDataToRemote();
            return;
        }
    }

    /** Whether a piston would move something in, out or about in a guarded land, or break it there. */
    private static boolean pushes(final ServerLevel level, final PistonEvent.Pre e) {
        final Guardians here = Guardians.of(level);
        if (!here.near(e.getPos())) return false;
        if (here.at(e.getPos()) != null || here.at(e.getFaceOffsetPos()) != null) return true;
        final PistonStructureResolver moved = e.getStructureHelper();
        if (!e.getPistonMoveType().isExtend && !level.getBlockState(e.getPos()).is(Blocks.STICKY_PISTON)) return false; // it pulls nothing
        if (moved == null || !moved.resolve()) return false;
        for (final BlockPos p : moved.getToPush()) if (here.at(p) != null || here.at(p.relative(moved.getPushDirection())) != null) return true;
        for (final BlockPos p : moved.getToDestroy()) if (here.at(p) != null) return true;
        return false;
    }

    /** Whoever stands outside can't hurt it, nor does what goes off there: it can't come out to them. */
    private void onHit(final LivingIncomingDamageEvent e) {
        final Guarded g = of(e.getEntity());
        if (g == null || !outside(g, e.getSource())) return;
        e.setCanceled(true);
        if (e.getSource().getEntity() instanceof ServerPlayer p) {
            final Vec3 at = e.getEntity().getBoundingBox().getCenter();
            tell(p, Component.translatable("instinct.guardian.no_hit", g.name()));
            spark(p, at.add(p.getEyePosition().subtract(at).normalize().scale(e.getEntity().getBbWidth() / 2)));
        }
    }

    private static boolean outside(final Guarded g, final DamageSource by) {
        if (by.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        final Vec3 from = by.getEntity() != null ? by.getEntity().position() : by.getSourcePosition();
        return from != null && !g.holds(from);
    }

    // ---- how it is told ----

    private static Component no(final Guarded g) {
        return Component.translatable("instinct.guardian.no", g.name());
    }

    private static void tell(final ServerPlayer p, final Component what) {
        if (!(p instanceof FakePlayer)) p.displayClientMessage(what, true);
    }

    private void refuse(final ServerPlayer p, final Guarded g, final Vec3 at) {
        tell(p, no(g));
        spark(p, at);
    }

    /** A short sound and a spark, for them alone. One who goes on is not deafened. */
    private void spark(final ServerPlayer p, final Vec3 at) {
        if (p instanceof FakePlayer) return;
        final int now = p.server.getTickCount();
        final Integer last = heard.get(p.getUUID());
        if (last != null && now - last < QUIET) return;
        heard.put(p.getUUID(), now);
        p.playNotifySound(SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.BLOCKS, 0.8F, 0.6F);
        p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.1);
    }

    /** Just before a block, on the side they look from. */
    private static Vec3 beside(final ServerPlayer p, final BlockPos at) {
        final Vec3 middle = Vec3.atCenterOf(at);
        return middle.add(p.getEyePosition().subtract(middle).normalize().scale(0.9));
    }

    private static void title(final ServerPlayer p, final Component what) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(what));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
    }

    // ---- who is where ----

    private void tick(final MinecraftServer server) {
        final int now = server.getTickCount();
        for (final ServerLevel level : server.getAllLevels()) {
            Places.of(level).tick(level, minds, now);
            final Guardians here = Guardians.of(level);
            if (here.none()) continue;
            here.tick(level);
            keeper.tick(level, here, now);
        }
        for (final ServerPlayer p : server.getPlayerList().getPlayers()) {
            final Dig dig = digs.get(p.getUUID());
            if (dig != null && now - dig.since >= DIGS) {
                digs.remove(p.getUUID());
                final Guarded g = Guardians.of(p.serverLevel()).at(dig.at);
                if (g != null) refuse(p, g, beside(p, dig.at));
            }
            if ((now + p.getId()) % SELDOM == 0) look(p);
        }
    }

    private void look(final ServerPlayer p) {
        final Guardians here = Guardians.of(p.serverLevel());
        news.look(p, here);
        final Guarded was = where.get(p.getUUID());
        if (was == null && here.none()) return;
        final boolean still = was != null && here.by(was.guardian) == was && was.keeps(p.position());
        final Guarded in = still ? was : here.at(p.position());
        if (in == was) return;
        if (in == null) {
            where.remove(p.getUUID());
            tell(p, Component.translatable("instinct.guardian.leave", was.name()));
        } else {
            where.put(p.getUUID(), in);
            title(p, Component.translatable("instinct.guardian.enter", in.name()));
            tell(p, Component.translatable("instinct.guardian.rule"));
        }
    }

    /** In whose land a player was last seen, or null. */
    @Nullable
    Guarded where(final Player p) {
        return where.get(p.getUUID());
    }

    private void forget(final UUID player) {
        where.remove(player);
        digs.remove(player);
        heard.remove(player);
        news.forget(player);
    }

    // ---- the beginning and the end ----

    /** Makes a creature the guardian of its area. Gives why it can't be, or null. */
    @Nullable
    String guards(final Life life) {
        final Guardians here = Guardians.of(life.level());
        if (here.by(life.mob.getUUID()) != null) return "it is one already";
        final Guarded g = life.landToGuard();
        if (g == null) return "its file gives it no area";
        for (final Guarded other : here.all()) if (g.touches(other)) return "its area would touch " + other.say();
        here.add(g);
        life.guards(g);
        life.mob.setPersistenceRequired();
        here.now(life.level());
        return null;
    }

    /** Its land is free for good, and the creature lives on as any other: false if there is none. */
    boolean free(final ServerLevel level, final Guarded g, final String why) {
        return ends(level, g, why, false);
    }

    /** Its land is free for good, and whoever is in it is told so. */
    private boolean ends(final ServerLevel level, final Guarded g, final String why, final boolean dead) {
        final Guardians here = Guardians.of(level);
        here.free(g, why, dead);
        final boolean there = g.mob != null;
        if (there) minds.guardsNothing(g.mob);
        here.now(level);
        tells(level, g, "instinct.guardian.free");
        return there || !dead && keeper.frees(level, g);
    }

    /** Whoever is in its land is told that it is locked no more. */
    void tells(final ServerLevel level, final Guarded g, final String what) {
        for (final ServerPlayer p : level.players()) if (where.remove(p.getUUID(), g)) title(p, Component.translatable(what));
    }
}
