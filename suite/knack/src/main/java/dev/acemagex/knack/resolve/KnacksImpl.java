package dev.acemagex.knack.resolve;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.knack.api.Carried;
import dev.acemagex.knack.api.CarrierKind;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackSlots;
import dev.acemagex.knack.api.KnackSound;
import dev.acemagex.knack.api.Knacks;
import dev.acemagex.knack.api.StoredKnack;
import dev.acemagex.knack.api.ToolType;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.KnackSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.LogicalSide;

/**
 * Knack's {@link Knacks}: the two sets by side, and what a stack carries. A stack's resolution is cached per side, keyed
 * by its item and what the stack adds to the item's own components (confirmed with
 * {@code ItemStack.isSameItemSameComponents}), the set's generation and Heddle's rule types' generation, since its
 * conditions are asked of the stack alone (suite/knack/docs/knack-files.md).
 */
public final class KnacksImpl implements Knacks {

    private static final int CACHE_SIZE = 512;
    /** Set while a stack is being resolved on this thread: a condition that asks what a stack carries (knack:has) from
     *  inside a resolution gets nothing instead of recursing forever. */
    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final Definitions definitions;
    private final Supplier<DataComponentType<KnackSlots>> component;
    private final IntSupplier typesGeneration;
    private final Map<LogicalSide, ResolutionCache<ItemStack>> caches = Map.of(LogicalSide.SERVER, new ResolutionCache<>(CACHE_SIZE, ItemStack::isSameItemSameComponents),
            LogicalSide.CLIENT, new ResolutionCache<>(CACHE_SIZE, ItemStack::isSameItemSameComponents));

    public KnacksImpl(final Definitions definitions, final Supplier<DataComponentType<KnackSlots>> component) {
        this(definitions, component, () -> HeddleApi.types().generation());
    }

    KnacksImpl(final Definitions definitions, final Supplier<DataComponentType<KnackSlots>> component, final IntSupplier typesGeneration) {
        this.definitions = definitions;
        this.component = component;
        this.typesGeneration = typesGeneration;
    }

    /**
     * New tags are bound: every stack is asked again, on both sides (a single-player client shares the server's tags). A
     * reload brings the new files first and the tags after them, and a stack asked in between was answered by the old tags.
     */
    public void tagsChanged() {
        caches.values().forEach(ResolutionCache::clear);
    }

    public static LogicalSide sideOf(final Level level) {
        return level.isClientSide() ? LogicalSide.CLIENT : LogicalSide.SERVER;
    }

    @Override
    public Optional<KnackDefinition<?>> knack(final LogicalSide side, final ResourceLocation id) {
        return definitions.get(side).knack(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> Optional<KnackDefinition<S>> knack(final LogicalSide side, final ResourceLocation id, final KnackBehaviour<S> behaviour) {
        return knack(side, id).filter(d -> d.behaviour() == behaviour).map(d -> (KnackDefinition<S>) d);
    }

    @Override
    public Collection<KnackDefinition<?>> all(final LogicalSide side) {
        return definitions.get(side).knacks().values();
    }

    @Override
    public Optional<ToolType> toolType(final LogicalSide side, final ResourceLocation id) {
        return definitions.get(side).toolType(id);
    }

    /** The cached resolution of a stack by its level's set. */
    public Resolution resolve(final ItemStack stack, final Level level) {
        if (stack.isEmpty()) return Resolution.NONE;
        final LogicalSide side = sideOf(level);
        final KnackSet set = definitions.get(side);
        // no set yet (a client before the server's definitions arrive): nothing to resolve by. A set with no tool type
        // still resolves, so a stack's conferred knacks show as stored (their slot is gone).
        if (set == KnackSet.EMPTY) return Resolution.NONE;
        final int types = typesGeneration.getAsInt();
        final ResolutionCache<ItemStack> cache = caches.get(side);
        // not ItemStack.hashItemAndComponents: it hashes the item's own components too, the same for every stack of it, and
        // this is asked every tick for every player. A weaker hash can only miss: a hit is confirmed.
        final int hash = 31 * stack.getItem().hashCode() + stack.getComponentsPatch().hashCode();
        final java.util.Optional<Resolution> hit = cache.get(hash, stack, set.generation(), types);
        if (hit.isPresent()) return hit.get();
        if (RESOLVING.get()) return Resolution.NONE;
        final ItemStack copy = stack.copyWithCount(1);
        final RuleContext ctx = RuleContext.of(level).item(copy).build();
        final Resolution r;
        RESOLVING.set(Boolean.TRUE);
        try {
            r = Resolution.of(set, slots(stack), c -> c.test(ctx).passed());
        } finally {
            RESOLVING.set(Boolean.FALSE);
        }
        cache.put(hash, copy, set.generation(), types, r);
        return r;
    }

    @Override
    public Optional<ToolType> toolTypeOf(final ItemStack stack, final Level level) {
        return resolve(stack, level).toolType();
    }

    @Override
    public List<KnackOnStack> on(final ItemStack stack, final Level level) {
        return resolve(stack, level).on();
    }

    @Override
    public Optional<KnackOnStack> active(final ItemStack stack, final Level level) {
        return resolve(stack, level).active();
    }

    @Override
    public List<StoredKnack> stored(final ItemStack stack, final Level level) {
        return resolve(stack, level).stored();
    }

    @Override
    public boolean carries(final ItemStack stack, final Level level, final ResourceLocation knack) {
        for (final KnackOnStack k : on(stack, level)) if (k.knack().id().equals(knack)) return true;
        return false;
    }

    @Override
    public List<KnackContext<?>> held(final Player player) {
        final ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        final List<KnackOnStack> on = on(stack, player.level());
        if (on.isEmpty()) return List.of();
        final LogicalSide side = sideOf(player.level());
        final List<KnackContext<?>> out = new ArrayList<>();
        for (final KnackOnStack k : on) out.add(context(player, side, stack, k, k.knack()));
        return out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> List<KnackContext<S>> held(final Player player, final KnackBehaviour<S> behaviour) {
        final ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        final List<KnackOnStack> on = on(stack, player.level());
        if (on.isEmpty()) return List.of();
        final LogicalSide side = sideOf(player.level());
        final List<KnackContext<S>> out = new ArrayList<>();
        for (final KnackOnStack k : on) {
            if (k.knack().behaviour() == behaviour) out.add(context(player, side, stack, k, (KnackDefinition<S>) k.knack()));
        }
        return out;
    }

    @Override
    public Optional<KnackContext<?>> held(final Player player, final ResourceLocation knack) {
        for (final KnackContext<?> c : held(player)) if (c.id().equals(knack)) return Optional.of(c);
        return Optional.empty();
    }

    private static <S> KnackContext<S> context(final Player player, final LogicalSide side, final ItemStack stack, final KnackOnStack k, final KnackDefinition<S> d) {
        return new KnackContext<>(player, side, d, Optional.of(new Carried(CarrierKind.HELD, stack, k.toolType(), k.slot(), k.source())));
    }

    @Override
    public KnackSlots slots(final ItemStack stack) {
        return stack.getOrDefault(component.get(), KnackSlots.EMPTY);
    }

    /** Player.playNotifySound: a ServerPlayer sends it on its own connection, a client's local player plays it. */
    @Override
    public void playSound(final Player player, final KnackDefinition<?> knack, final String key) {
        final KnackSound s = knack.sounds().get(key);
        if (s == null) return;
        final SoundEvent event = BuiltInRegistries.SOUND_EVENT.getOptional(s.sound()).orElseGet(() -> SoundEvent.createVariableRangeEvent(s.sound()));
        player.playNotifySound(event, SoundSource.PLAYERS, s.volume(), s.pitch());
    }

}
