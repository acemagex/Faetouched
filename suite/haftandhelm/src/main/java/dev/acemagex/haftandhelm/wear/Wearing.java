package dev.acemagex.haftandhelm.wear;

import dev.acemagex.haftandhelm.api.item.ItemHooks;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/** What happens to a tool of parts: asks the causes how much each event wears it, and writes that to the stack. */
public final class Wearing implements ItemHooks, HaftRules.Host {

    private final Catalogs catalogs;
    private final Supplier<DataComponentType<Wear>> component;

    public Wearing(final Catalogs catalogs, final Supplier<DataComponentType<Wear>> component) {
        this.catalogs = catalogs;
        this.component = component;
    }

    // ---- what a stack is ----

    @Override
    public Optional<Tool> toolOf(final ItemStack stack, final Level level) {
        return toolOf(stack, level.isClientSide() ? catalogs.client() : catalogs.server());
    }

    private static Optional<Tool> toolOf(final ItemStack stack, final Catalog catalog) {
        return catalog.toolOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** For the calls that bring no level: a client asks what the server sent it. */
    private Catalog here() {
        return FMLEnvironment.dist.isDedicatedServer() || EffectiveSide.get().isServer() ? catalogs.server() : catalogs.client();
    }

    @Override
    public Wear wearOf(final ItemStack stack) {
        return stack.getOrDefault(component.get(), Wear.NONE);
    }

    public void setWear(final ItemStack stack, final Wear wear) {
        stack.set(component.get(), wear);
    }

    // ---- what wears it ----

    @Override
    public void broke(final ItemStack stack, final Level level, final BlockState state, final BlockPos pos, final LivingEntity who) {
        // as the game's own tools: what breaks at a touch (grass, a torch) wears nothing
        if (state.getDestroySpeed(level, pos) != 0) {
            wear(stack, Cause.On.BREAK_BLOCK, 1, who, RuleContext.of(level).position(pos).block(state).entity(who));
        }
    }

    @Override
    public void hit(final ItemStack stack, final LivingEntity target, final LivingEntity who) {
        // the target may be dead by now, and a rule may still ask what it was
        wear(stack, Cause.On.HIT, 1, who, RuleContext.of(who.level()).position(target.blockPosition()).entityUntilRemoved(target));
    }

    @Override
    public void damaged(final ItemStack stack, final int amount, @Nullable final LivingEntity who) {
        if (amount <= 0) return;
        if (who != null) {
            if (!who.level().isClientSide()) wear(stack, Cause.On.DAMAGE, amount, who, RuleContext.of(who.level()).position(who.blockPosition()).entity(who));
            return;
        }
        // a machine, or a mod that sets the damage itself, names nobody: the overworld stands in, and only on the server's thread
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) wear(stack, Cause.On.DAMAGE, amount, null, RuleContext.of(server.overworld()));
    }

    /** Asks every cause of this event, and wears the stack by the sum. */
    private void wear(final ItemStack stack, final Cause.On on, final double times, @Nullable final LivingEntity who, final RuleContext.Builder about) {
        if (stack.has(DataComponents.UNBREAKABLE) || who != null && who.hasInfiniteMaterials()) return;
        final Tool tool = toolOf(stack, catalogs.server()).orElse(null);
        final List<Cause> causes = catalogs.server().causes(on);
        if (tool == null || causes.isEmpty()) return;
        about.item(stack);
        if (who instanceof Player player) about.actor(player);
        final Wear before = wearOf(stack);
        final Wear after = before.plus(tool, Cause.amounts(causes, tool, times, about.build()));
        if (!after.equals(before)) setWear(stack, after);
    }

    // ---- what it can do ----

    @Override
    public boolean can(final ItemStack stack, final ItemAbility ability) {
        return toolOf(stack, here()).filter(t -> t.abilities().contains(ability.name())).isPresent();
    }

    /** What an axe does to a block it is used on: the ability asked, its sound, and its puff of particles or 0. */
    private record AxeUse(ItemAbility ability, SoundEvent sound, int particles) { }

    private static final List<AxeUse> AXE_USES = List.of(
            new AxeUse(ItemAbilities.AXE_STRIP, SoundEvents.AXE_STRIP, 0),
            new AxeUse(ItemAbilities.AXE_SCRAPE, SoundEvents.AXE_SCRAPE, LevelEvent.PARTICLES_SCRAPE),
            new AxeUse(ItemAbilities.AXE_WAX_OFF, SoundEvents.AXE_WAX_OFF, LevelEvent.PARTICLES_WAX_OFF));

    /** The game's own axe, step for step, for a tool file that lists those abilities: the block itself asks {@link #can}. */
    @Override
    public InteractionResult useOn(final UseOnContext use) {
        final Player player = use.getPlayer();
        final boolean raisesShield = player != null && use.getHand() == InteractionHand.MAIN_HAND && player.getOffhandItem().is(Items.SHIELD) && !player.isSecondaryUseActive();
        if (raisesShield) return InteractionResult.PASS;
        final Level level = use.getLevel();
        final BlockPos pos = use.getClickedPos();
        final BlockState before = level.getBlockState(pos);
        for (final AxeUse way : AXE_USES) {
            // asked first: a mod may answer for a block without looking at what is held
            final BlockState after = can(use.getItemInHand(), way.ability()) ? before.getToolModifiedState(use, way.ability(), false) : null;
            if (after == null) continue;
            level.playSound(player, pos, way.sound(), SoundSource.BLOCKS, 1, 1);
            if (way.particles() != 0) level.levelEvent(player, way.particles(), pos, 0);
            final ItemStack stack = use.getItemInHand();
            if (player instanceof ServerPlayer p) CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(p, pos, stack);
            level.setBlock(pos, after, Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, after));
            if (!level.isClientSide()) {
                final RuleContext.Builder about = RuleContext.of(level).position(pos).block(before);
                if (player != null) about.entity(player);
                wear(stack, Cause.On.USE_ON_BLOCK, 1, player, about);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    // ---- how it reads ----

    /** One line for each part, in words: {@code Edge: dull}. */
    @Override
    public List<Component> lines(final ItemStack stack) {
        final Tool tool = toolOf(stack, here()).orElse(null);
        if (tool == null) return List.of();
        final Wear wear = wearOf(stack);
        final List<Component> out = new ArrayList<>();
        for (final Map.Entry<String, Part> e : tool.parts().entrySet()) {
            final Part.State state = wear.state(tool, e.getKey());
            out.add(Component.translatable("haftandhelm.part_line", words(e.getValue().name()),
                    words(state.name()).withStyle(state.fault() ? ChatFormatting.GOLD : ChatFormatting.GRAY)).withStyle(ChatFormatting.DARK_GRAY));
        }
        return out;
    }

    /** A name from a data file: a translation where there is one, else the words themselves. */
    public static MutableComponent words(final String name) {
        return Component.translatableWithFallback(name, name);
    }

    @Override
    public boolean sameButForWear(final ItemStack before, final ItemStack now) {
        if (before == now || ItemStack.isSameItemSameComponents(before, now)) return true;
        if (!before.is(now.getItem())) return false;
        final ItemStack a = before.copy();
        final ItemStack b = now.copy();
        a.remove(component.get());
        b.remove(component.get());
        return ItemStack.isSameItemSameComponents(a, b);
    }
}
