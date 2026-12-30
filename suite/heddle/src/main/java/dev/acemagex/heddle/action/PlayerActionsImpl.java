package dev.acemagex.heddle.action;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.BreakResult;
import dev.acemagex.heddle.api.Charge;
import dev.acemagex.heddle.api.PlayerActions;
import dev.acemagex.heddle.api.ToolRules;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchGuard;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's {@link PlayerActions} (suite/heddle/docs/actions-and-guards.md): the touch point with its guards, a player's break
 * through the game's own {@code ServerPlayerGameMode.destroyBlock}, and a cost that never breaks the tool. Internal.
 */
public final class PlayerActionsImpl implements PlayerActions {

    private static final Logger LOG = LogUtils.getLogger();
    /** Level event 2001: a block's break sound and particles ({@code Block.spawnDestroyParticles}). */
    static final int BREAK_EFFECT = 2001;

    private final ToolRules tools;
    private final Map<ResourceLocation, TouchGuard> guards = new LinkedHashMap<>();
    private volatile List<Map.Entry<ResourceLocation, TouchGuard>> fixedGuards;
    private final Set<ResourceLocation> failedGuards = ConcurrentHashMap.newKeySet();
    /** Item classes by whether they override Item.mineBlock (read once per class). */
    private final Map<Class<?>, Boolean> overridesMineBlock = new ConcurrentHashMap<>();
    /** The collecting break under way on the server thread, if any. */
    @Nullable
    private Collecting collecting;
    /** The position of Heddle's own break under way on the server thread, if any (0.9.0, H2). */
    @Nullable
    private BlockPos ownBreak;
    @Nullable
    private ServerLevel ownBreakLevel;

    public PlayerActionsImpl(final ToolRules tools) {
        this.tools = Objects.requireNonNull(tools, "tools");
    }

    /** RegisterHeddleEvent.touchGuard. A second guard under one ID throws. */
    public synchronized void registerGuard(final ResourceLocation id, final TouchGuard guard) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(guard, "guard");
        if (fixedGuards != null) throw new IllegalStateException("Heddle: touch guards are fixed after RegisterHeddleEvent (" + id + ")");
        if (guards.putIfAbsent(id, guard) != null) throw new IllegalStateException("Heddle: a second touch guard " + id);
    }

    /** After RegisterHeddleEvent: the guards are fixed, in registration order. */
    public synchronized void fix() {
        fixedGuards = List.copyOf(guards.entrySet());
    }

    public int guardCount() {
        final List<Map.Entry<ResourceLocation, TouchGuard>> g = fixedGuards;
        return g == null ? guards.size() : g.size();
    }

    // ---------- the touch point ----------

    @Override
    public Verdict mayTouch(final TouchActor actor, final ServerLevel level, final BlockPos pos, final TouchKind kind, final ResourceLocation asker) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(asker, "asker");
        serverThread(level.getServer());
        if (!level.isLoaded(pos)) return Verdict.no(Component.translatable("heddle.action.not_loaded"));
        if (kind == TouchKind.BREAK || kind == TouchKind.PLACE) {
            if (actor instanceof TouchActor.Player p) {
                if (!level.mayInteract(p.player(), pos)) return Verdict.no(Component.translatable("heddle.action.protected"));
                if (p.player().blockActionRestricted(level, pos, p.player().gameMode.getGameModeForPlayer())) {
                    return Verdict.no(Component.translatable("heddle.action.restricted"));
                }
            } else if (!level.getWorldBorder().isWithinBounds(pos)) {
                return Verdict.no(Component.translatable("heddle.action.protected"));
            }
        }
        return askGuards(new TouchQuery(actor, level, pos, kind, asker, TouchOrigin.SUITE));
    }

    /**
     * Every guard in registration order, the first refusal winning; a guard that throws refuses (logged once). The game's
     * own checks are the caller's: mayTouch for a suite question, the game itself for a GAME one (H2, GameGuards).
     */
    public Verdict askGuards(final TouchQuery query) {
        for (final Map.Entry<ResourceLocation, TouchGuard> g : guards()) {
            final Verdict v;
            try {
                v = Objects.requireNonNull(g.getValue().mayTouch(query), "a guard's verdict");
            } catch (final RuntimeException e) {
                if (failedGuards.add(g.getKey())) LOG.error("Heddle: the touch guard {} failed; it refuses until it stops failing", g.getKey(), e);
                return Verdict.no(Component.translatable("heddle.action.guard_failed", g.getKey().toString()));
            }
            if (!v.passed()) return v;
        }
        return Verdict.yes();
    }

    private List<Map.Entry<ResourceLocation, TouchGuard>> guards() {
        final List<Map.Entry<ResourceLocation, TouchGuard>> g = fixedGuards;
        if (g != null) return g;
        synchronized (this) {
            return List.copyOf(guards.entrySet());
        }
    }

    // ---------- a break ----------

    @Override
    public BreakResult breakBlock(final ServerPlayer player, final BlockPos pos, final BreakRequest request) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(request, "request");
        final BlockPos at = Objects.requireNonNull(pos, "pos").immutable();
        final ServerLevel level = player.serverLevel();
        serverThread(level.getServer());
        if (!level.isLoaded(at)) return refused("heddle.action.not_loaded");
        final BlockState state = level.getBlockState(at);
        if (state.isAir()) return refused("heddle.action.nothing");
        final float hardness = state.getDestroySpeed(level, at);
        final boolean protectedUnbreakable = hardness < 0 && request.unbreakableAllowed().map(t -> t.test(state)).orElse(false);
        if (hardness < 0 && !protectedUnbreakable) return refused("heddle.action.unbreakable");
        if (!protectedUnbreakable && request.hardnessLimit().isPresent() && hardness > request.hardnessLimit().getAsDouble()) return refused("heddle.action.too_hard");
        if (request.reachChecked() && !player.canInteractWithBlock(at, 1.0)) return refused("heddle.action.out_of_reach");
        if (request.toolUsed() && request.correctToolOnly() && !tools.correctFor(player.getMainHandItem(), state)) return refused("heddle.action.wrong_tool");
        final Verdict may = mayTouch(new TouchActor.Player(player), level, at, TouchKind.BREAK, request.cause());
        if (!may.passed()) return new BreakResult.Refused(may.reason().orElseGet(() -> Component.translatable("heddle.action.refused")));
        final Collecting c = request.dropsCollected() ? new Collecting(level, at, player) : null;
        final Collecting outer = collecting;
        final BlockPos outerOwn = ownBreak;
        final ServerLevel outerOwnLevel = ownBreakLevel;
        collecting = c;
        ownBreak = at;
        ownBreakLevel = level;
        final boolean broken;
        // a no-tool break (0.9.0, H3): the main hand is empty for the call, and its stack goes back after it
        final int slot = player.getInventory().selected;
        final ItemStack held = request.toolUsed() ? ItemStack.EMPTY : player.getInventory().items.get(slot);
        if (!request.toolUsed()) player.getInventory().items.set(slot, ItemStack.EMPTY);
        try {
            broken = player.gameMode.destroyBlock(at);
        } finally {
            collecting = outer;
            ownBreak = outerOwn;
            ownBreakLevel = outerOwnLevel;
            if (!request.toolUsed()) putBack(player, slot, held);
        }
        if (!broken) return refused("heddle.action.refused");
        // The game sends the break's sound and particles to every player but the breaker (ServerLevel.levelEvent leaves
        // the player out: the client predicted its own break), and this break the client did not predict.
        player.connection.send(new ClientboundLevelEventPacket(BREAK_EFFECT, at, Block.getId(state), false));
        return new BreakResult.Broken(state, c == null ? List.of() : c.drops, c == null ? 0 : c.experience);
    }

    /**
     * Puts a no-tool break's held stack back: into its slot if still empty, else into the inventory, else at the player's
     * feet; at the feet if the player died inside the call and keepInventory is off (a dead player's inventory is not
     * carried to the respawned one). Dropped stacks fall around the player's feet ({@code drop(stack, true, false)}).
     */
    static void putBack(final ServerPlayer player, final int slot, final ItemStack held) {
        if (held.isEmpty()) return;
        final boolean keep = player.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        if (!player.isAlive() && !keep) {
            player.drop(held, true, false);
            return;
        }
        if (player.getInventory().items.get(slot).isEmpty()) {
            player.getInventory().items.set(slot, held);
        } else if (!player.getInventory().add(held)) {
            player.drop(held, true, false);
        }
    }

    /** Whether a break at this position is Heddle's own breakBlock under way (H2 asks its guards then as SUITE, not GAME). */
    public boolean isOwnBreak(final net.minecraft.world.level.LevelAccessor level, final BlockPos pos) {
        return ownBreak != null && ownBreakLevel == level && ownBreak.equals(pos);
    }

    /** BlockDropsEvent, at the lowest priority (loot-changing mods have spoken): a collecting break takes its drops. */
    public void onDrops(final BlockDropsEvent event) {
        final Collecting c = collecting;
        if (c == null || event.getLevel() != c.level || !event.getPos().equals(c.pos) || event.getBreaker() != c.player || event.isCanceled()) return;
        for (final ItemEntity e : event.getDrops()) {
            final ItemStack s = e.getItem();
            if (!s.isEmpty()) c.drops.add(s.copy());
        }
        event.getDrops().clear();
        c.experience += event.getDroppedExperience();
        event.setDroppedExperience(0);
    }

    private static BreakResult refused(final String key) {
        return new BreakResult.Refused(Component.translatable(key));
    }

    private static final class Collecting {
        final ServerLevel level;
        final BlockPos pos;
        final ServerPlayer player;
        final List<ItemStack> drops = new ArrayList<>();
        int experience;

        Collecting(final ServerLevel level, final BlockPos pos, final ServerPlayer player) {
            this.level = level;
            this.pos = pos;
            this.player = player;
        }
    }

    // ---------- a cost ----------

    @Override
    public Charge charge(final ServerPlayer player, final InteractionHand hand, final int amount, @Nullable final BlockPos breakingNext, final boolean simulate) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(hand, "hand");
        if (amount < 0) throw new IllegalArgumentException("a cost is 0 or more, not " + amount);
        serverThread(player.serverLevel().getServer());
        final ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !stack.isDamageableItem() || player.hasInfiniteMaterials()) return new Charge.Free();
        // the game's break wears the main hand only (destroyBlock, mineBlock), so only a main-hand cost counts its wear
        final int wear = breakingNext == null || hand != InteractionHand.MAIN_HAND ? 0 : wear(stack, player.serverLevel(), breakingNext);
        final int remaining = stack.getMaxDamage() - stack.getDamageValue();
        if (wouldBreak(amount, wear, remaining)) return new Charge.WouldBreak(amount, wear, remaining);
        if (!simulate && amount > 0) {
            stack.hurtAndBreak(amount, player.serverLevel(), player, item -> player.onEquippedItemBroken(item, LivingEntity.getSlotForHand(hand)));
        }
        return new Charge.Taken(amount);
    }

    /** Whether a cost would take the last of the durability: the tool is safe only while amount + wear stays below remaining. */
    static boolean wouldBreak(final int amount, final int wear, final int remaining) {
        return (long) amount + wear >= remaining;
    }

    /** What the game's mineBlock will take from this stack for breaking the block at pos (G7). */
    private int wear(final ItemStack stack, final Level level, final BlockPos pos) {
        final Tool tool = stack.get(DataComponents.TOOL);
        final int perBlock = tool == null ? 0 : Math.max(0, tool.damagePerBlock());
        if (overridesMineBlock.computeIfAbsent(stack.getItem().getClass(), PlayerActionsImpl::overridesMineBlock)) return Math.max(1, perBlock);
        if (tool == null) return 0;
        final BlockState state = level.getBlockState(pos);
        return state.getDestroySpeed(level, pos) == 0.0F ? 0 : perBlock;
    }

    /** Whether an item class, or a class between it and Item, declares its own mineBlock. */
    static boolean overridesMineBlock(final Class<?> itemClass) {
        return declaresBelow(itemClass, Item.class, "mineBlock", ItemStack.class, Level.class, BlockState.class, BlockPos.class, LivingEntity.class);
    }

    /**
     * Whether a class, or a class between it and base (not base itself), declares the method. {@code getDeclaredMethod}
     * resolves every method the class declares, so a class with any method naming a class absent at run time (an
     * optional mod's type, a client class on a dedicated server) throws a LinkageError: such a class counts as declaring
     * it (the safe side: more wear counted), logged once.
     */
    static boolean declaresBelow(final Class<?> type, final Class<?> base, final String name, final Class<?>... params) {
        final Set<Class<?>> seen = new HashSet<>();
        for (Class<?> c = type; c != null && c != base && seen.add(c); c = c.getSuperclass()) {
            try {
                c.getDeclaredMethod(name, params);
                return true;
            } catch (final NoSuchMethodException none) {
                // keep walking up
            } catch (final LinkageError unreadable) {
                LOG.warn("Heddle: cannot read the methods of {} ({}); its own {} is assumed", c.getName(), unreadable.toString(), name);
                return true;
            }
        }
        return false;
    }

    private static void serverThread(@Nullable final MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Heddle: PlayerActions is called on the server thread only");
    }
}
