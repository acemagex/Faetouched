package dev.acemagex.heddle.claim;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.ClaimSource;
import dev.acemagex.heddle.api.ClaimedInput;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.KindClaim;
import dev.acemagex.heddle.api.PickButton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * Claims on places for a player's input, both sides (api-sketch-0.11.md, section 2). The server's table holds the claims
 * made and sends them: a dimension's changes at the end of the tick they were made in, to the players in it; the whole
 * set on login, on a change of dimension and on every respawn; kinds whole to every player on a change and on login. A
 * client's table holds what it was sent, its own dimension only. The side is chosen by the level, never the dist, so in
 * single-player the two tables stay apart. Internal.
 */
public final class InputClaimsImpl implements InputClaims {

    private static final Logger LOG = LogUtils.getLogger();
    /** A level holding more placed claims than this logs a warning once. */
    static final int WARN_CLAIMS = 2000;
    /** A kind claim on more blocks than this logs a warning once per owner. */
    static final int WARN_KIND_BLOCKS = 64;

    private final ClaimTable server = new ClaimTable();
    private final ClaimTable client = new ClaimTable();
    private final AtomicLong counter = new AtomicLong();
    private final Map<ResourceKey<Level>, ServerLevel> levels = new HashMap<>();
    /** Per dimension, the claims changed and removed since the last flush, in order. */
    private final Map<ResourceKey<Level>, LinkedHashMap<Long, Boolean>> dirty = new HashMap<>();
    private boolean kindsDirty;
    private final Set<ResourceKey<Level>> warnedCount = new HashSet<>();
    private final Set<ResourceLocation> warnedKinds = new HashSet<>();

    // ---------- the server's claims ----------

    @Override
    public InputClaim claim(final InputClaimRequest request) {
        Objects.requireNonNull(request, "request");
        final ServerLevel level = request.level();
        serverThread(level);
        checkPlace(level, request.place());
        final long id = counter.incrementAndGet();
        final ResourceKey<Level> dim = level.dimension();
        levels.put(dim, level);
        server.put(dim, new ClaimTable.Entry(id, request.owner(), request.band(), ClaimTable.mask(request.buttons()), request.place()));
        changed(dim, id, true);
        if (server.count(dim) > WARN_CLAIMS && warnedCount.add(dim)) {
            LOG.warn("Heddle: {} holds more than {} input claims; each is sent to every player there", dim.location(), WARN_CLAIMS);
        }
        return new Handle(request, dim, id);
    }

    private static void checkPlace(final ServerLevel level, final ClaimPlace place) {
        if (place instanceof ClaimPlace.Box b && (b.box().minY() < level.getMinBuildHeight() || b.box().maxY() >= level.getMaxBuildHeight())) {
            throw new IllegalArgumentException("a claimed box must lie within the build height");
        }
    }

    private void changed(final ResourceKey<Level> dim, final long id, final boolean present) {
        final LinkedHashMap<Long, Boolean> d = dirty.computeIfAbsent(dim, k -> new LinkedHashMap<>());
        d.remove(id);
        d.put(id, present);
    }

    private final class Handle implements InputClaim {
        private final ResourceKey<Level> dim;
        private final long id;
        private InputClaimRequest request;

        Handle(final InputClaimRequest request, final ResourceKey<Level> dim, final long id) {
            this.request = request;
            this.dim = dim;
            this.id = id;
        }

        @Override
        public InputClaimRequest request() {
            return request;
        }

        @Override
        public boolean live() {
            return server.get(dim, id) != null;
        }

        @Override
        public void move(final ClaimPlace place) {
            Objects.requireNonNull(place, "place");
            serverThread(request.level());
            if (!live()) return;
            checkPlace(request.level(), place);
            request = new InputClaimRequest(request.owner(), request.level(), place, request.band(), request.buttons());
            server.put(dim, new ClaimTable.Entry(id, request.owner(), request.band(), ClaimTable.mask(request.buttons()), place));
            changed(dim, id, true);
        }

        @Override
        public void stop() {
            serverThread(request.level());
            if (server.remove(dim, id)) changed(dim, id, false);
        }
    }

    @Override
    public void claimKinds(final KindClaim kinds) {
        Objects.requireNonNull(kinds, "kinds");
        final net.minecraft.server.MinecraftServer running = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (running == null || !running.isSameThread()) throw new IllegalStateException("Heddle: a kind claim is made on a running server's thread only");
        server.setKinds(new ClaimTable.Kinds(counter.incrementAndGet(), kinds.owner(), kinds.band(), ClaimTable.mask(kinds.buttons()), kinds.blocks(), kinds.entities()));
        kindsDirty = true;
        if (warnedKinds.add(kinds.owner())) {
            final boolean living = kinds.entities().stream().anyMatch(t -> t.getCategory() != MobCategory.MISC);
            if (kinds.blocks().size() > WARN_KIND_BLOCKS || living) {
                LOG.warn("Heddle: {} claims input by kind on {} blocks and {} entity types{}: spells and other input give way at all of them within reach",
                        kinds.owner(), kinds.blocks().size(), kinds.entities().size(), living ? " (living creatures among them)" : "");
            } else {
                warnedKinds.remove(kinds.owner());
            }
        }
    }

    // ---------- the answers ----------

    private ClaimTable table(final Level level) {
        return level.isClientSide() ? client : server;
    }

    @Override
    public Optional<ClaimedInput> under(final Player player, final PickButton button) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(button, "button");
        if (player.level().isClientSide()) {
            if (ClaimClientBridge.hovering(player, button)) return Optional.of(new ClaimedInput(ResourceLocation.fromNamespaceAndPath("heddle", "scene"), Integer.MAX_VALUE, ClaimSource.SCENE));
            return ClaimClientBridge.crosshair(player).flatMap(hit -> atHit(player, hit, button));
        }
        return atHit(player, pick(player), button);
    }

    /** The game's own pick for a player, on the server: blocks by outline to the block range, entities nearer within theirs. */
    static HitResult pick(final Player p) {
        final double blockReach = p.blockInteractionRange();
        final double entityReach = p.entityInteractionRange();
        final double reach = Math.max(blockReach, entityReach);
        final Vec3 eye = p.getEyePosition(1F);
        final HitResult block = p.pick(reach, 1F, false);
        double limit = reach * reach;
        if (block.getType() != HitResult.Type.MISS) limit = block.getLocation().distanceToSqr(eye);
        final Vec3 look = p.getViewVector(1F);
        final Vec3 end = eye.add(look.scale(reach));
        final AABB around = p.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        final EntityHitResult entity = ProjectileUtil.getEntityHitResult(p, eye, end, around, e -> !e.isSpectator() && e.isPickable(), limit);
        if (entity != null && entity.getLocation().distanceToSqr(eye) < limit) return entity;
        return block;
    }

    @Override
    public Optional<ClaimedInput> atHit(final Player asker, final HitResult hit, final PickButton button) {
        Objects.requireNonNull(asker, "asker");
        Objects.requireNonNull(button, "button");
        if (hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
            return asker.canInteractWithBlock(b.getBlockPos(), 0) ? at(asker.level(), b.getBlockPos(), button) : Optional.empty();
        }
        if (hit instanceof EntityHitResult e && e.getType() == HitResult.Type.ENTITY) {
            return asker.canInteractWithEntity(e.getEntity(), 0) ? at(e.getEntity(), button) : Optional.empty();
        }
        return Optional.empty();
    }

    @Override
    public Optional<ClaimedInput> at(final Level level, final BlockPos pos, final PickButton button) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(button, "button");
        final Block block = level.isLoaded(pos) ? level.getBlockState(pos).getBlock() : null;
        return table(level).atBlock(level.dimension(), pos, block, button);
    }

    @Override
    public Optional<ClaimedInput> at(final Entity entity, final PickButton button) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(button, "button");
        return table(entity.level()).atEntity(entity.level().dimension(), entity.getUUID(), entity.getType(), button);
    }

    // ---------- sending (server) ----------

    /** At the end of every server tick: each dimension's changes to the players in it, and the kinds to every player. */
    public void onServerTick() {
        if (!dirty.isEmpty()) {
            final Map<ResourceKey<Level>, LinkedHashMap<Long, Boolean>> now = new HashMap<>(dirty);
            dirty.clear();
            for (final Map.Entry<ResourceKey<Level>, LinkedHashMap<Long, Boolean>> d : now.entrySet()) {
                final ServerLevel level = levels.get(d.getKey());
                if (level == null) continue;
                final List<ClaimTable.Entry> up = new ArrayList<>();
                final List<Long> gone = new ArrayList<>();
                for (final Map.Entry<Long, Boolean> c : d.getValue().entrySet()) {
                    final ClaimTable.Entry e = c.getValue() ? server.get(d.getKey(), c.getKey()) : null;
                    if (e != null) up.add(e);
                    else gone.add(c.getKey());
                }
                PacketDistributor.sendToPlayersInDimension(level, new ClaimPayloads.Changes(d.getKey().location(), false, up, gone));
            }
        }
        if (kindsDirty) {
            kindsDirty = false;
            PacketDistributor.sendToAllPlayers(kindsPayload());
        }
    }

    private ClaimPayloads.Kinds kindsPayload() {
        final List<ClaimPayloads.KindWire> out = new ArrayList<>();
        for (final ClaimTable.Kinds k : server.kinds()) {
            final List<ResourceLocation> blocks = new ArrayList<>();
            for (final Object b : k.blocks()) blocks.add(BuiltInRegistries.BLOCK.getKey((Block) b));
            final List<ResourceLocation> types = new ArrayList<>();
            for (final Object t : k.entities()) types.add(BuiltInRegistries.ENTITY_TYPE.getKey((EntityType<?>) t));
            out.add(new ClaimPayloads.KindWire(k.seq(), k.owner(), k.band(), k.buttons(), blocks, types));
        }
        return new ClaimPayloads.Kinds(out);
    }

    /** On login: the kinds, and the whole set of the player's dimension. */
    public void onLogin(final ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, kindsPayload());
        sendDimension(p);
    }

    /** On a change of dimension or a respawn: the whole set of the player's dimension, in place of the old one's. */
    public void sendDimension(final ServerPlayer p) {
        final ResourceKey<Level> dim = p.level().dimension();
        PacketDistributor.sendToPlayer(p, new ClaimPayloads.Changes(dim.location(), true, server.entries(dim), List.of()));
    }

    /** A level unloads: its claims go (claims are never saved). */
    public void onLevelUnload(final ServerLevel level) {
        server.clearDimension(level.dimension());
        dirty.remove(level.dimension());
        levels.remove(level.dimension());
    }

    /** The server stopped: both of its tables empty, so a second single-player world starts clean. */
    public void onServerStopped() {
        server.clear();
        dirty.clear();
        levels.clear();
        kindsDirty = false;
        warnedCount.clear();
        warnedKinds.clear();
    }

    private static void serverThread(final ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Heddle: an input claim is made on the server thread only");
    }

    // ---------- receiving (client) ----------

    /** A client's copy: its own dimension's claims only (a replace for another dimension drops the rest). */
    public void receive(final ClaimPayloads.Changes c) {
        final ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, c.dimension());
        if (c.replace()) {
            final List<ClaimTable.Kinds> keep = List.copyOf(client.kinds());
            client.clear();
            for (final ClaimTable.Kinds k : keep) client.setKinds(k);
        }
        for (final Long id : c.removed()) client.remove(dim, id);
        for (final ClaimTable.Entry e : c.upserts()) client.put(dim, e);
    }

    public void receive(final ClaimPayloads.Kinds k) {
        client.clearKinds();
        for (final ClaimPayloads.KindWire w : k.owners()) {
            final Set<Block> blocks = new HashSet<>();
            for (final ResourceLocation id : w.blocks()) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(blocks::add);
            final Set<EntityType<?>> types = new HashSet<>();
            for (final ResourceLocation id : w.entities()) BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(types::add);
            client.setKinds(new ClaimTable.Kinds(w.seq(), w.owner(), w.band(), w.buttons(), blocks, types));
        }
    }

    /** The client logged out: its copy empties. */
    public void clearClient() {
        client.clear();
    }
}
