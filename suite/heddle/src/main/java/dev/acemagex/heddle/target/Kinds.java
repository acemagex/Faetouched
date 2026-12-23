package dev.acemagex.heddle.target;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BlobFill;
import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.BreakResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.Harvest;
import dev.acemagex.heddle.api.HarvestContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSettings;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Touched;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Heddle's kinds of target (api-sketch-0.9.md, section 3): {@code heddle:block_blob}, {@code heddle:zone} and
 * {@code heddle:entity}; and {@code heddle:block}, one block whatever stands beside it (0.21.0). Internal.
 */
public final class Kinds {

    public static final ResourceLocation BLOCK_BLOB = ResourceLocation.fromNamespaceAndPath("heddle", "block_blob");
    public static final ResourceLocation BLOCK = ResourceLocation.fromNamespaceAndPath("heddle", "block");
    public static final ResourceLocation ZONE = ResourceLocation.fromNamespaceAndPath("heddle", "zone");
    public static final ResourceLocation ENTITY = ResourceLocation.fromNamespaceAndPath("heddle", "entity");

    private Kinds() {
    }

    public static void register(final TargetsImpl targets) {
        targets.register(BLOCK_BLOB, Kinds::blob);
        targets.register(BLOCK, Kinds::block);
        targets.register(ZONE, Kinds::zone);
        targets.register(ENTITY, Kinds::entity);
    }

    // ---------- settings ----------

    /** Refuses a key the kind does not know. */
    static DataResult<JsonObject> only(final JsonObject json, final Set<String> known) {
        for (final String k : json.keySet()) {
            if (!known.contains(k)) return DataResult.error(() -> "unknown key \"" + k + "\" (this kind reads " + new java.util.TreeSet<>(known) + ")");
        }
        return DataResult.success(json);
    }

    /**
     * A set of a registry's entries given as an ID, a {@code #tag} or a list of them: IDs are checked against the registry
     * now; tags are read when asked, so a tag may be filled by a later data load.
     */
    static <T> DataResult<Predicate<T>> entries(final JsonElement e, final String key, final Registry<T> registry, final ResourceKey<? extends Registry<T>> type,
            final Function<T, ? extends net.minecraft.core.Holder<T>> holder) {
        if (e == null) return DataResult.error(() -> key + ": required");
        final List<JsonElement> items = new ArrayList<>();
        if (e.isJsonArray()) e.getAsJsonArray().forEach(items::add);
        else items.add(e);
        if (items.isEmpty()) return DataResult.error(() -> key + ": at least one ID or #tag");
        final Set<T> direct = new HashSet<>();
        final List<TagKey<T>> tags = new ArrayList<>();
        for (final JsonElement it : items) {
            if (!it.isJsonPrimitive() || !it.getAsJsonPrimitive().isString()) return DataResult.error(() -> key + ": expected an ID or #tag, not " + it);
            final String s = it.getAsString();
            if (s.startsWith("#")) {
                final ResourceLocation id = ResourceLocation.tryParse(s.substring(1));
                if (id == null) return DataResult.error(() -> key + ": not a tag: " + s);
                tags.add(TagKey.create(type, id));
            } else {
                final ResourceLocation id = ResourceLocation.tryParse(s);
                if (id == null || !registry.containsKey(id)) return DataResult.error(() -> key + ": no such entry " + s);
                direct.add(registry.get(id));
            }
        }
        return DataResult.success(t -> {
            if (direct.contains(t)) return true;
            if (tags.isEmpty()) return false;
            final net.minecraft.core.Holder<T> h = holder.apply(t);
            for (final TagKey<T> tag : tags) if (h.is(tag)) return true;
            return false;
        });
    }

    static DataResult<Integer> intIn(final JsonObject json, final String key, final int def, final int min, final int max) {
        final JsonElement e = json.get(key);
        if (e == null) return DataResult.success(def);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return DataResult.error(() -> key + ": expected a whole number, not " + e);
        final double d = e.getAsDouble();
        if (d != Math.rint(d) || d < min || d > max) return DataResult.error(() -> key + ": a whole number from " + min + " to " + max + ", not " + e);
        return DataResult.success((int) d);
    }

    // ---------- heddle:block_blob ----------

    static final Set<String> BLOB_KEYS = Set.of("blocks", "max_size", "reach", "unbreakable");

    static DataResult<TargetSpec> blob(final TargetSettings s) {
        return only(s.json(), BLOB_KEYS).flatMap(j -> entries(j.get("blocks"), "blocks", BuiltInRegistries.BLOCK, Registries.BLOCK, Block::builtInRegistryHolder)
                .flatMap(blocks -> intIn(j, "max_size", 64, 1, Target.MAX_MEMBERS).flatMap(max -> {
                    final JsonElement r = j.get("reach");
                    BlobFill.Reach reach = BlobFill.Reach.FACES;
                    if (r != null) {
                        if (!r.isJsonPrimitive() || !r.getAsJsonPrimitive().isString()) return DataResult.error(() -> "reach: faces, edges or corners, not " + r);
                        switch (r.getAsString()) {
                            case "faces" -> reach = BlobFill.Reach.FACES;
                            case "edges" -> reach = BlobFill.Reach.EDGES;
                            case "corners" -> reach = BlobFill.Reach.CORNERS;
                            default -> {
                                return DataResult.error(() -> "reach: faces, edges or corners, not " + r);
                            }
                        }
                    }
                    final BlobFill.Reach by = reach;
                    final Predicate<BlockState> member = st -> blocks.test(st.getBlock());
                    return unbreakable(j).map(u -> (TargetSpec) new Blob(s.kind(), member, (probe, at) -> BlobFill.fill(at, probe, st -> member.test(st), max, by), u));
                })));
    }

    private static DataResult<Boolean> unbreakable(final JsonObject json) {
        final JsonElement u = json.get("unbreakable");
        if (u != null && !(u.isJsonPrimitive() && u.getAsJsonPrimitive().isBoolean())) return DataResult.error(() -> "unbreakable: true or false, not " + u);
        return DataResult.success(u != null && u.getAsBoolean());
    }

    // ---------- heddle:block ----------

    static final Set<String> BLOCK_KEYS = Set.of("blocks", "unbreakable");

    /** One block, whatever stands beside it (0.21.0): two of a station side by side are two targets, where a blob of at most one refuses both. */
    static DataResult<TargetSpec> block(final TargetSettings s) {
        return only(s.json(), BLOCK_KEYS).flatMap(j -> entries(j.get("blocks"), "blocks", BuiltInRegistries.BLOCK, Registries.BLOCK, Block::builtInRegistryHolder)
                .flatMap(blocks -> {
                    final Predicate<BlockState> member = st -> blocks.test(st.getBlock());
                    return unbreakable(j).map(u -> (TargetSpec) new Blob(s.kind(), member, (probe, at) -> alone(probe.at(at), at, member), u));
                }));
    }

    /** The touched block alone, as a fill's answer; {@code found} is null where nothing is loaded. */
    static <S> BlobFill.Result alone(final S found, final BlockPos at, final Predicate<S> member) {
        if (found == null) return new BlobFill.Result.Unloaded(at);
        return member.test(found) ? new BlobFill.Result.Complete(List.of(at.immutable())) : new BlobFill.Result.NotAMember();
    }

    /** What belongs to the target a touched block is in. */
    @FunctionalInterface
    interface Members {
        BlobFill.Result from(BlobFill.Probe probe, BlockPos touched);
    }

    /** One or more blocks. Members lowest first; the identity is the lowest. */
    record Blob(ResourceLocation kind, Predicate<BlockState> member, Members members, boolean unbreakable) implements TargetSpec {

        /** 0.11.0: every block whose default state is a member (membership is by block). */
        @Override
        public Set<Block> claimBlocks() {
            final Set<Block> out = new java.util.HashSet<>();
            for (final Block b : BuiltInRegistries.BLOCK) if (member.test(b.defaultBlockState())) out.add(b);
            return Set.copyOf(out);
        }

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.Block b)) return new TargetFound.NotThis();
            return answer(kind, ctx.level().dimension(), b.pos(), members.from(BlobFill.probe(ctx.level()), b.pos()));
        }

        /**
         * What a fill from the touched block answers. Since 0.11.1 the touched block itself unloaded is {@code NotThis}: its
         * state cannot be read, so it is no known member (a player's own touch is always in a loaded chunk); an unloaded
         * neighbour of a member still refuses ("move closer"), since the press is on a member whose vein cannot be known whole.
         */
        static TargetFound answer(final ResourceLocation kind, final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                final BlockPos touched, final BlobFill.Result r) {
            return switch (r) {
                case BlobFill.Result.Complete c -> new TargetFound.Found(new Target(
                        TargetIdentity.of(kind, dimension, new TargetId.AtBlock(c.members().get(0))), c.members()));
                case BlobFill.Result.TooLarge t -> new TargetFound.Refused(Component.translatable("heddle.target.too_large", t.limit()));
                case BlobFill.Result.Unloaded u -> u.at().equals(touched) ? new TargetFound.NotThis()
                        : new TargetFound.Refused(Component.translatable("heddle.target.unloaded"));
                case BlobFill.Result.NotAMember n -> new TargetFound.NotThis();
            };
        }

        @Override
        public StillThere stillThere(final TargetQuery q) {
            final Optional<ServerLevel> level = q.level();
            if (level.isEmpty()) return StillThere.UNKNOWN;
            final BlobFill.Probe probe = BlobFill.probe(level.get());
            boolean unknown = false;
            for (final BlockPos p : q.target().members()) {
                final BlockState st = probe.at(p);
                if (st == null) unknown = true;
                else if (!member.test(st)) return StillThere.GONE;
            }
            return unknown ? StillThere.UNKNOWN : StillThere.THERE;
        }

        @Override
        public Map<String, Double> numbers(final TargetQuery q) {
            return Map.of("size", (double) q.target().members().size());
        }

        @Override
        public List<Anchor> anchors(final TargetQuery q) {
            final Optional<ServerLevel> level = q.level();
            if (level.isEmpty()) return List.of();
            final Set<BlockPos> members = new HashSet<>(q.target().members());
            final List<Anchor> out = new ArrayList<>();
            for (final BlockPos m : q.target().members()) {
                for (final Direction d : Direction.values()) {
                    final BlockPos n = m.relative(d);
                    if (members.contains(n)) continue;
                    // a face is exposed unless its neighbour covers it with a full solid face (beyond the build height nothing does;
                    // a neighbour whose chunk is not loaded is not looked at, and its face is not listed)
                    if (!level.get().isOutsideBuildHeight(n)) {
                        if (!level.get().isLoaded(n)) continue;
                        if (level.get().getBlockState(n).isFaceSturdy(level.get(), n, d.getOpposite())) continue;
                    }
                    out.add(new Anchor.Face(m, d, 0.5F, 0.5F));
                }
            }
            return out;
        }

        @Override
        public Harvest harvest(final HarvestContext ctx) {
            final List<BlockPos> members = ctx.target().members();
            if (!ctx.target().identity().dimension().map(ctx.player().level().dimension()::equals).orElse(false)) {
                return new Harvest(List.of(), 0, List.of(), members.size());
            }
            BreakRequest req = BreakRequest.of(ctx.cause()).anyDistance().noTool().collectDrops();
            if (unbreakable) req = req.allowUnbreakable(member);
            final List<ItemStack> drops = new ArrayList<>();
            int xp = 0;
            int refused = 0;
            final BlobFill.Probe probe = BlobFill.probe(ctx.player().serverLevel());
            for (final BlockPos p : members) {
                // only what is still a member now: a stale record (a member replaced, a world edit) breaks nothing else
                final BlockState now = probe.at(p);
                if (now == null || !member.test(now)) {
                    refused++;
                    continue;
                }
                final BreakResult r = HeddleApi.actions().breakBlock(ctx.player(), p, req);
                if (r instanceof BreakResult.Broken broken) {
                    drops.addAll(broken.drops());
                    xp += broken.experience();
                } else {
                    refused++;
                }
            }
            return new Harvest(drops, xp, List.of(), refused);
        }
    }

    // ---------- heddle:zone ----------

    static final Set<String> ZONE_KEYS = Set.of("max_size", "ground");

    static DataResult<TargetSpec> zone(final TargetSettings s) {
        return only(s.json(), ZONE_KEYS).flatMap(j -> {
            final JsonElement m = j.get("max_size");
            Vec3i max = new Vec3i(16, 8, 16);
            if (m != null) {
                if (!m.isJsonArray() || m.getAsJsonArray().size() != 3) return DataResult.error(() -> "max_size: [x, y, z], not " + m);
                final JsonArray a = m.getAsJsonArray();
                final int[] v = new int[3];
                for (int i = 0; i < 3; i++) {
                    final JsonElement e = a.get(i);
                    if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber() || e.getAsDouble() != Math.rint(e.getAsDouble()) || e.getAsInt() < 1 || e.getAsInt() > 64) {
                        return DataResult.error(() -> "max_size: each a whole number from 1 to 64, not " + m);
                    }
                    v[i] = e.getAsInt();
                }
                max = new Vec3i(v[0], v[1], v[2]);
            }
            final Vec3i fmax = max;
            final JsonElement g = j.get("ground");
            if (g == null) return DataResult.success((TargetSpec) new Zone(s.kind(), fmax, Optional.empty()));
            return s.reader().condition(g).map(c -> (TargetSpec) new Zone(s.kind(), fmax, Optional.of(c)));
        });
    }

    /** A staked box, at most max_size, whose ground (bottom layer) holds the optional condition. */
    record Zone(ResourceLocation kind, Vec3i maxSize, Optional<Condition> ground) implements TargetSpec {

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.Box b)) return new TargetFound.NotThis();
            final BoundingBox box = b.box();
            if (box.getXSpan() > maxSize.getX() || box.getYSpan() > maxSize.getY() || box.getZSpan() > maxSize.getZ()) {
                return new TargetFound.Refused(Component.translatable("heddle.target.zone_too_large", maxSize.getX(), maxSize.getY(), maxSize.getZ()));
            }
            final Optional<Component> why = groundRefuses(ctx.level(), box);
            if (why.isPresent()) return new TargetFound.Refused(why.get());
            final BlockPos corner = new BlockPos(box.minX(), box.minY(), box.minZ());
            return new TargetFound.Found(new Target(TargetIdentity.of(kind, ctx.level().dimension(),
                    new TargetId.Zone(corner, new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan()))), List.of()));
        }

        /** The first ground position that is not loaded, or whose condition says no; empty when all hold. */
        private Optional<Component> groundRefuses(final ServerLevel level, final BoundingBox box) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    final BlockPos p = new BlockPos(x, box.minY(), z);
                    if (!level.isLoaded(p)) return Optional.of(Component.translatable("heddle.target.unloaded"));
                    if (ground.isPresent()) {
                        final var v = ground.get().test(RuleContext.of(level).position(p).block(level.getBlockState(p)).build());
                        if (!v.passed()) return v.reason();
                    }
                }
            }
            return Optional.empty();
        }

        @Override
        public StillThere stillThere(final TargetQuery q) {
            if (!(q.target().identity().id() instanceof TargetId.Zone z)) return StillThere.GONE;
            final Optional<ServerLevel> level = q.level();
            if (level.isEmpty()) return StillThere.UNKNOWN;
            final BoundingBox box = box(z);
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int zz = box.minZ(); zz <= box.maxZ(); zz++) {
                    final BlockPos p = new BlockPos(x, box.minY(), zz);
                    if (!level.get().isLoaded(p)) return StillThere.UNKNOWN;
                    if (ground.isPresent() && !ground.get().test(RuleContext.of(level.get()).position(p).block(level.get().getBlockState(p)).build()).passed()) {
                        return StillThere.GONE;
                    }
                }
            }
            return StillThere.THERE;
        }

        @Override
        public Map<String, Double> numbers(final TargetQuery q) {
            if (!(q.target().identity().id() instanceof TargetId.Zone z)) return Map.of();
            return Map.of("area", (double) z.size().getX() * z.size().getZ(), "volume", (double) z.size().getX() * z.size().getY() * z.size().getZ());
        }
    }

    /** A zone id's box, both corners included. */
    public static BoundingBox box(final TargetId.Zone z) {
        return BoundingBox.fromCorners(z.corner(), z.corner().offset(z.size().getX() - 1, z.size().getY() - 1, z.size().getZ() - 1));
    }

    // ---------- heddle:entity ----------

    static final Set<String> ENTITY_KEYS = Set.of("entities");

    static DataResult<TargetSpec> entity(final TargetSettings s) {
        return only(s.json(), ENTITY_KEYS).flatMap(j -> entries(j.get("entities"), "entities", BuiltInRegistries.ENTITY_TYPE, Registries.ENTITY_TYPE,
                EntityType::builtInRegistryHolder).map(types -> (TargetSpec) new OneEntity(s.kind(), types)));
    }

    /** One entity, by UUID. */
    record OneEntity(ResourceLocation kind, Predicate<EntityType<?>> types) implements TargetSpec {

        /** 0.11.0: every entity type the spec names (players are never found, so never claimed). */
        @Override
        public Set<EntityType<?>> claimEntities() {
            final Set<EntityType<?>> out = new java.util.HashSet<>();
            for (final EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) if (t != EntityType.PLAYER && types.test(t)) out.add(t);
            return Set.copyOf(out);
        }

        @Override
        public TargetFound find(final FindContext ctx) {
            if (!(ctx.touched() instanceof Touched.OfEntity t) || t.entity() instanceof Player || !types.test(t.entity().getType())) return new TargetFound.NotThis();
            return new TargetFound.Found(new Target(TargetIdentity.ofEntity(kind, t.entity().getUUID()), List.of()));
        }

        @Override
        public StillThere stillThere(final TargetQuery q) {
            if (!(q.target().identity().id() instanceof TargetId.OfEntity e)) return StillThere.GONE;
            final Optional<Entity> found = HeddleApi.targets().entity(q.server(), e.uuid());
            return found.isPresent() ? StillThere.THERE : StillThere.UNKNOWN;
        }
    }

}
