package dev.acemagex.haftandhelm.wear;

import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.api.item.ItemHooks;
import dev.acemagex.haftandhelm.api.item.PartedItem;
import dev.acemagex.haftandhelm.api.item.WearingArmor;
import dev.acemagex.haftandhelm.api.item.WearingItem;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.data.Cause;
import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Symptoms;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.data.Trait;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.mend.HandWork;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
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
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/** What happens to a tool of parts: asks the causes how much each event wears it, writes that to the stack, and lets the symptoms show. */
public final class Wearing implements ItemHooks, HaftRules.Host {

    private final Catalogs catalogs;
    private final Supplier<DataComponentType<Wear>> component;
    private final Supplier<DataComponentType<MadeOf>> madeOf;
    private final Effects effects;
    private final HandWork hands = new HandWork(this);
    private volatile Supplier<Level> clientLevel = () -> null;

    public Wearing(final Catalogs catalogs, final Supplier<DataComponentType<Wear>> component, final Supplier<DataComponentType<MadeOf>> madeOf,
            final Supplier<EntityType<FlyingHead>> head) {
        this.catalogs = catalogs;
        this.component = component;
        this.madeOf = madeOf;
        this.effects = new Effects(head, this::refit, this::flying);
    }

    // ---- what a stack is ----

    @Override
    public Optional<Tool> toolOf(final ItemStack stack, final Level level) {
        return toolOf(stack, catalog(level));
    }

    /** The tool a stack is: as its item's tool file says, with what the pieces it was put together from bring over it. */
    public Optional<Tool> toolOf(final ItemStack stack, final Catalog catalog) {
        return file(stack, catalog).map(file -> madeOf(stack).on(file, catalog));
    }

    private static Optional<Tool> file(final ItemStack stack, final Catalog catalog) {
        return catalog.toolOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** The files of the pieces it was put together from; none for a tool that never was. */
    List<Piece> pieces(final ItemStack stack, final Catalog catalog) {
        final MadeOf made = madeOf(stack);
        return made.isEmpty() ? List.of() : file(stack, catalog).map(file -> made.files(file, catalog)).orElse(List.of());
    }

    /** One trait that a piece has, the place it goes, and what the trait's rules are asked: that piece's stack, and nothing else. */
    public record Has(String place, ItemStack stack, Trait trait, RuleContext piece) { }

    /** What the pieces it was put together from have about them. Asked anew each time: on a client, what the rules read may come later than our files. */
    public List<Has> traits(final ItemStack stack, final Catalog catalog, @Nullable final Level level) {
        return traits(stack, catalog, level, t -> true);
    }

    /** Only those of these traits: the rest are asked nothing, since how fast a tool digs is asked every tick. */
    private List<Has> traits(final ItemStack stack, final Catalog catalog, @Nullable final Level level, final Predicate<Trait> which) {
        if (catalog.traits().values().stream().noneMatch(which) || file(stack, catalog).isEmpty()) return List.of();
        final List<Has> out = new ArrayList<>();
        for (final MadeOf.In in : madeOf(stack).pieces()) {
            // a piece that no file names any more does nothing, whatever is on it
            if (catalog.pieceOf(in.stack()).isPresent()) out.addAll(has(in.place(), in.stack(), catalog, level, which));
        }
        return out;
    }

    /** What these traits of its pieces multiply by, together. */
    private double times(final ItemStack stack, final Function<Trait, Optional<Quantity>> what) {
        double all = 1;
        for (final Has has : traits(stack, here(), anywhere(), t -> what.apply(t).isPresent())) all *= what.apply(has.trait()).orElseThrow().value(has.piece());
        return all;
    }

    /** How many times as long as plain ones its parts last, for what its pieces have about them, by place. A part that nothing is said of is not in it. */
    public Map<String, Double> lasts(final ItemStack stack) {
        final Map<String, Double> all = new TreeMap<>();
        for (final Has has : traits(stack, here(), anywhere(), t -> !t.lasts().isEmpty())) {
            has.trait().lasts().forEach((place, times) -> all.merge(place, times.value(has.piece()), (a, b) -> a * b));
        }
        return all;
    }

    private static List<Has> has(final String place, final ItemStack piece, final Catalog catalog, @Nullable final Level level, final Predicate<Trait> which) {
        if (level == null || catalog.traits().isEmpty()) return List.of();
        final RuleContext about = RuleContext.of(level).item(piece).build();
        return catalog.traits().values().stream().filter(t -> which.test(t) && t.on(place, about)).map(t -> new Has(place, piece, t, about)).toList();
    }

    public Catalog catalog(final Level level) {
        return level.isClientSide() ? catalogs.client() : catalogs.server();
    }

    /** For the calls that bring no level: a client asks what the server sent it. */
    public Catalog here() {
        return onServer() ? catalogs.server() : catalogs.client();
    }

    private static boolean onServer() {
        return FMLEnvironment.dist.isDedicatedServer() || EffectiveSide.get().isServer();
    }

    /** Where a rule about a stack alone is asked, which no level changes: Heddle wants one. None while there is no world: then no piece has a trait. */
    @Nullable
    private Level anywhere() {
        if (!onServer()) return clientLevel.get();
        final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld();
    }

    /** @param level the level a client is in, if any */
    public void clientLevel(final Supplier<Level> level) {
        clientLevel = level;
    }

    @Override
    public Wear wearOf(final ItemStack stack) {
        return stack.getOrDefault(component.get(), Wear.NONE);
    }

    public void setWear(final ItemStack stack, final Wear wear) {
        stack.set(component.get(), wear.equals(Wear.NONE) ? null : wear);
    }

    public MadeOf madeOf(final ItemStack stack) {
        return stack.getOrDefault(madeOf.get(), MadeOf.NONE);
    }

    public void setMadeOf(final ItemStack stack, final MadeOf made) {
        stack.set(madeOf.get(), made.isEmpty() ? null : made);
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

    private void wear(final ItemStack stack, final Cause.On on, final double times, @Nullable final LivingEntity who, final RuleContext.Builder about) {
        wear(stack, on, times, who, about, cause -> true);
    }

    /** Whether anything wears a garment for being worn. */
    boolean wornWears() {
        return !catalogs.server().causes(Cause.On.WORN).isEmpty();
    }

    /** Asks every cause of this event that fits it, wears the stack by the sum, and lets what that brings be heard and seen. */
    void wear(final ItemStack stack, final Cause.On on, final double times, @Nullable final LivingEntity who, final RuleContext.Builder about, final Predicate<Cause> fits) {
        if (stack.has(DataComponents.UNBREAKABLE) || who != null && who.hasInfiniteMaterials()) return;
        final Tool tool = toolOf(stack, catalogs.server()).orElse(null);
        if (tool == null) return;
        final Wear before = wearOf(stack);
        if (!Symptoms.of(tool, before).works()) return;                                  // without its head it is no tool, and nothing wears it
        about.item(stack);
        if (who instanceof Player player) about.actor(player);
        for (final MadeOf.In in : madeOf(stack).pieces()) about.itemSubject(in.place(), in.stack());
        final Map<String, Double> amounts = Cause.amounts(catalogs.server().causes(on).stream().filter(fits).toList(), tool, times, about.build());
        Wear after = before.plus(tool, Cause.lasting(amounts, lasts(stack)));
        if (who != null && on.isUse()) {
            effects.rattle(tool, before, who);
            after = Effects.slipped(tool, before, after, who.getRandom());
        }
        if (after.equals(before)) return;
        setWear(stack, after);
        final Wear now = after;
        // of the four garments on a body, or while something else is in the hand, a part's name alone would not say whose it is
        final Component whose = stack.getItem() instanceof WearingArmor ? stack.getHoverName() : null;
        effects.begun(tool, stack, before, now, who, whose, place -> state(tool.parts().get(place), now.part(place)));
    }

    public void ticked(final ServerTickEvent.Post e) {
        effects.ticked();
    }

    // ---- what its wear does ----

    private ItemStack flying(final ItemStack stack, final Symptoms.Flight flight) {
        return madeOf(stack).pieces().stream().filter(in -> flight.piece().filter(in.place()::equals).isPresent()).findFirst().map(in -> in.stack().copy())
                .orElseGet(() -> new ItemStack(BuiltInRegistries.ITEM.get(flight.shows())));
    }

    /** The place's part back on: on the tool it flew off, or where that has changed since, on another such tool that is without one. */
    private boolean refit(final Player owner, final ItemStack lost, final String place) {
        ItemStack found = ItemStack.EMPTY;
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            final ItemStack stack = owner.getInventory().getItem(i);
            if (!stack.is(lost.getItem()) || flown(stack, place).isEmpty()) continue;
            final boolean same = ItemStack.isSameItemSameComponents(stack, lost);
            if (same || found.isEmpty()) found = stack;
            if (same) break;
        }
        if (found.isEmpty()) return false;
        final Tool tool = toolOf(found, catalogs.server()).orElseThrow();
        final Wear wear = wearOf(found);
        final PartWear own = wear.part(place);
        final Wear now = wear.with(place, own.wornTo(own.of(tool.parts().get(place).from(flown(found, place).orElseThrow().backTo()))));
        setWear(found, now);
        owner.displayClientMessage(line(tool, now, place), true);
        return true;
    }

    /** How that part came off, while it is off. */
    private Optional<Symptoms.Flight> flown(final ItemStack stack, final String place) {
        return toolOf(stack, catalogs.server()).filter(t -> t.parts().containsKey(place)).flatMap(t -> wearOf(stack).state(t, place).symptoms().flies());
    }

    Symptoms.Whole symptoms(final ItemStack stack) {
        return toolOf(stack, here()).map(t -> Symptoms.of(t, wearOf(stack))).orElse(Symptoms.Whole.SOUND);
    }

    // ---- what it digs and how it hits, by its pieces and its wear ----

    @Override
    public float digSpeed(final ItemStack stack, final float own) {
        if (!symptoms(stack).works()) return 1;
        if (own <= 1) return own;                                                        // a block it is no tool for
        double speed = own;
        for (final Piece piece : pieces(stack, here())) speed *= piece.miningSpeed();
        speed *= times(stack, Trait::miningSpeed);
        return (float) Math.max(1, speed);
    }

    @Override
    public boolean takes(final ItemStack stack, final BlockState state) {
        return symptoms(stack).works() && pieces(stack, here()).stream().noneMatch(p -> p.tooHard().isPresent() && state.is(p.tooHard().get()));
    }

    /**
     * How fast it digs: as the last word on the whole dig, since an enchantment's share is added after the tool's own. Never
     * slower than an empty hand, and nothing is said of a block it is no tool for.
     */
    public void digs(final PlayerEvent.BreakSpeed e) {
        final ItemStack stack = e.getEntity().getMainHandItem();
        if (!(stack.getItem() instanceof WearingItem)) return;
        final float sound = stack.getDestroySpeed(e.getState());
        if (sound > 1) e.setNewSpeed(e.getNewSpeed() * (float) Math.max(1 / sound, symptoms(stack).miningSpeed()));
    }

    /**
     * How hard it hits or how well it protects, as modifiers of the game's own, so the tooltip, other mods and the hit itself
     * agree. A tool's own is always there, if only by 0: the game takes a stack's modifiers off again by asking for them once more.
     */
    public void attributes(final ItemAttributeModifierEvent e) {
        if (!(e.getItemStack().getItem() instanceof PartedItem)) return;
        given(e);
        final Symptoms.Whole now = symptoms(e.getItemStack());
        if (e.getItemStack().getItem() instanceof WearingArmor) {
            if (now.guards() != 1) weakened(e, now.guards());
            return;
        }
        if (!now.works()) e.removeAllModifiersFor(Attributes.ATTACK_DAMAGE);
        final double hits = now.damage() * times(e.getItemStack(), Trait::damage);
        e.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(HaftAndHelm.id("wear"), now.works() ? hits - 1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                EquipmentSlotGroup.MAINHAND);
    }

    /** What its pieces, their traits and its parts' states add: to the item's own number where it has one, so that it reads as one, else as a modifier of ours. */
    private void given(final ItemAttributeModifierEvent e) {
        final ItemStack stack = e.getItemStack();
        final Map<ResourceLocation, Double> sums = new TreeMap<>();
        for (final Piece piece : pieces(stack, here())) piece.attributes().forEach((attribute, amount) -> sums.merge(attribute, amount, Double::sum));
        for (final Has has : traits(stack, here(), anywhere())) has.trait().attributes().forEach((attribute, amount) -> sums.merge(attribute, amount.value(has.piece()), Double::sum));
        toolOf(stack, here()).ifPresent(tool -> tool.parts().keySet().forEach(place ->
                wearOf(stack).state(tool, place).symptoms().attributes().forEach((attribute, amount) -> sums.merge(attribute, amount, Double::sum))));
        if (sums.isEmpty()) return;
        // the game keeps one modifier of a name on a body, so each slot's has a name of its own, as the game's own armour does
        final ArmorItem.Type worn = stack.getItem() instanceof WearingArmor armour ? armour.getType() : null;
        final Set<ResourceLocation> its = worn == null ? OWN : Set.of(ResourceLocation.withDefaultNamespace("armor." + worn.getName()));
        final ResourceLocation ours = ours(worn);
        final EquipmentSlotGroup slot = worn == null ? EquipmentSlotGroup.MAINHAND : EquipmentSlotGroup.bySlot(worn.getSlot());
        sums.forEach((id, sum) -> BuiltInRegistries.ATTRIBUTE.getHolder(id).ifPresent(attribute -> {
            final AttributeModifier own = e.getModifiers().stream().filter(m -> m.attribute().equals(attribute)).map(ItemAttributeModifiers.Entry::modifier)
                    .filter(m -> its.contains(m.id()) && m.operation() == AttributeModifier.Operation.ADD_VALUE).findFirst()
                    .orElse(new AttributeModifier(ours, 0, AttributeModifier.Operation.ADD_VALUE));
            e.replaceModifier(attribute, new AttributeModifier(own.id(), own.amount() + sum, own.operation()), slot);
        }));
    }

    private static ResourceLocation ours(@Nullable final ArmorItem.Type worn) {
        return HaftAndHelm.id(worn == null ? "pieces" : "pieces/" + worn.getName());
    }

    /** The names of all the modifiers that are ours alone, whatever stack gave them and whatever the files said of it then. */
    static final Set<ResourceLocation> GIVEN = Stream.concat(Stream.of(HaftAndHelm.id("wear"), ours(null)), Stream.of(ArmorItem.Type.values()).map(Wearing::ours))
            .collect(Collectors.toUnmodifiableSet());

    /** A stack's own modifiers, before we add to them. Ours to an attribute that has one is told by that one's name. */
    static ItemAttributeModifiers own(final ItemStack stack) {
        final ItemAttributeModifiers own = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return own.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers(stack) : own;
    }

    /** The modifiers that a tooltip shows as a tool's own numbers. */
    private static final Set<ResourceLocation> OWN = Set.of(Item.BASE_ATTACK_DAMAGE_ID, Item.BASE_ATTACK_SPEED_ID);

    /** This garment's own armour and toughness, times that: never the whole body's, which its other garments share. */
    private static void weakened(final ItemAttributeModifierEvent e, final double times) {
        for (final ItemAttributeModifiers.Entry entry : List.copyOf(e.getModifiers())) {
            final AttributeModifier m = entry.modifier();
            if (m.operation() != AttributeModifier.Operation.ADD_VALUE || !entry.attribute().is(Attributes.ARMOR) && !entry.attribute().is(Attributes.ARMOR_TOUGHNESS)) continue;
            e.replaceModifier(entry.attribute(), new AttributeModifier(m.id(), m.amount() * times, m.operation()), entry.slot());
        }
    }

    // ---- mending it in the hand ----

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        return hands.use(level, player, hand);
    }

    @Override
    public int mendTicks(final ItemStack stack, final LivingEntity who) {
        return hands.ticks(stack, who);
    }

    @Override
    public void mendTick(final ItemStack stack, final LivingEntity who, final int left) {
        hands.tick(stack, who, left);
    }

    @Override
    public void mended(final ItemStack stack, final LivingEntity who) {
        hands.done(stack, who);
    }

    // ---- what it can do ----

    @Override
    public boolean can(final ItemStack stack, final ItemAbility ability) {
        return toolOf(stack, here()).filter(t -> t.abilities().contains(ability.name()) && Symptoms.of(t, wearOf(stack)).works()).isPresent();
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

    /** One line for each part, in words: {@code Edge: dull}. Before them, what it was put together from, and what those pieces have about them. */
    @Override
    public List<Component> lines(final ItemStack stack) {
        final Catalog catalog = here();
        final List<Component> out = new ArrayList<>();
        final List<Component> names = madeOf(stack).pieces().stream().map(in -> in.stack().getHoverName()).toList();
        if (!names.isEmpty()) out.add(listed(names).withStyle(ChatFormatting.GRAY));
        for (final Has has : traits(stack, catalog, anywhere())) {
            out.add(Component.translatable("haftandhelm.trait_line", has.stack().getHoverName(), Component.translatable(has.trait().name())).withStyle(ChatFormatting.GRAY));
        }
        toolOf(stack, catalog).ifPresent(t -> t.parts().forEach((place, part) -> out.add(line(catalog, part, wearOf(stack).part(place)).withStyle(ChatFormatting.DARK_GRAY))));
        return out;
    }

    /** Which state the part at that place is in, from 0, on a tool or on a loose piece that brings it; -1 where there is none. */
    public int stateAt(final ItemStack stack, final Catalog catalog, final String place) {
        final Part part = toolOf(stack, catalog).map(Tool::parts).or(() -> catalog.pieceOf(stack).map(Piece::parts)).map(p -> p.get(place)).orElse(null);
        return part == null ? -1 : wearOf(stack).part(place).index(part);
    }

    /** The lines of a loose piece: what it has about it, and each part it brings, as worn as it came out of its last tool. */
    public List<Component> pieceLines(final ItemStack stack) {
        final Catalog catalog = here();
        final List<Component> out = new ArrayList<>();
        catalog.pieceOf(stack).ifPresent(p -> {
            for (final Has has : has(p.place(), stack, catalog, anywhere(), t -> true)) out.add(Component.translatable(has.trait().name()).withStyle(ChatFormatting.GRAY));
            p.parts().forEach((place, part) -> out.add(line(catalog, part, wearOf(stack).part(place)).withStyle(ChatFormatting.DARK_GRAY)));
        });
        return out;
    }

    /** The same line of one part, on the server, to be read over the hotbar: with no frame behind it, a tooltip's dark grey is lost there. */
    public Component line(final Tool tool, final Wear wear, final String place) {
        return line(catalogs.server(), tool.parts().get(place), wear.part(place));
    }

    private static MutableComponent line(final Catalog catalog, final Part part, final PartWear own) {
        final MutableComponent out = state(part, own);
        final long ground = Math.round(own.lost() * 100);
        if (ground > 0) out.append(Component.translatable("haftandhelm.part_ground", ground));
        own.marks().forEach((mark, n) -> out.append(Component.translatable(n == 1 ? "haftandhelm.part_mark" : "haftandhelm.part_marks", words(catalog.markName(mark)), n)));
        return out;
    }

    /** {@code Edge: dull}. */
    private static MutableComponent state(final Part part, final PartWear own) {
        final Part.State state = part.states().get(own.index(part));
        return Component.translatable("haftandhelm.part_line", words(part.name()), words(state.name()).withStyle(state.fault() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }

    public static SoundEvent sound(final ResourceLocation id) {
        return SoundEvent.createVariableRangeEvent(id);
    }

    /** A name from a data file: a translation where there is one, else the words themselves. */
    public static MutableComponent words(final String name) {
        return Component.translatableWithFallback(name, name);
    }

    /** {@code one, two, three}. */
    public static MutableComponent listed(final List<Component> all) {
        return listed(all, ", ");
    }

    static MutableComponent listed(final List<Component> all, final String between) {
        return ComponentUtils.formatList(all, Component.literal(between), c -> c);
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
