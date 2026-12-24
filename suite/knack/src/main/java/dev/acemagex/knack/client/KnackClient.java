package dev.acemagex.knack.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.knack.act.Activation;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import dev.acemagex.knack.client.behaviour.ClientBuiltins;
import net.neoforged.fml.ModLoader;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import dev.acemagex.knack.Knack;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.SlotKind;
import dev.acemagex.knack.api.StoredKnack;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.DefinitionsValue;
import dev.acemagex.knack.data.KnackSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;

/**
 * Knack's client entry point: constructed only on a physical client, as Qualia's {@code QualiaClient} is, so no class
 * in {@code dev.acemagex.knack.client} is loaded on a dedicated server and common code never names one (rule 4). Reads
 * the definitions the server sent into the client's set, and adds the tooltip line naming a stack's knacks.
 */
@Mod(value = Knack.MOD_ID, dist = Dist.CLIENT)
public final class KnackClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static boolean newerLogged;
    private static final ClientBehaviours BEHAVIOURS = new ClientBehaviours();

    public KnackClient(final IEventBus modBus, final ModContainer container) {
        // the channel is made in RegisterHeddleEvent, during common setup, which comes before client setup
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(KnackClient::attach));
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(KnackClient::postRegistration));
        modBus.addListener(RegisterKnackClientEvent.class, ClientBuiltins::register);
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.hudPiece(Knack.id("held"), new HeldPiece(BEHAVIOURS));
            ClientBuiltins.registerHeddle(e);
        });
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, KnackClient::tooltip);
        // activation: the note naming the active slot and knack, sent with Heddle's report of an unused right-click
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.unusedUse(Activation.NOTE, click -> {
            if (!survival()) return java.util.OptionalLong.empty();
            final java.util.OptionalLong note = Activation.note(Knack.knacks(), Knack.behaviours()::spec, click.player());
            // B-138: a click that reaches no knack while one this tool could carry is running elsewhere says so
            return note.isPresent() ? note : runningElsewhere(click.player());
        }));
        // break speed for the local player, composed as the server composes it (the server's own listener does the server's)
        NeoForge.EVENT_BUS.addListener(PlayerEvent.BreakSpeed.class, e -> {
            final Minecraft mc = Minecraft.getInstance();
            if (e.getEntity() == mc.player && mc.player != null && survival()) Activation.compose(Knack.knacks(), Knack.running(), mc.player, e);
        });
    }

    /** RegisterKnackClientEvent, to each mod with its container active; then client behaviours are fixed. */
    private static void postRegistration() {
        ModLoader.postEventWrapContainerInModOrder(new RegisterKnackClientEvent(BEHAVIOURS));
        BEHAVIOURS.freeze();
        LOG.info("Knack: {} client behaviour(s) registered", BEHAVIOURS.size());
    }

    /**
     * B-138: an unused right-click with a tool whose active slot may carry a knack that is running for the player, while
     * the tool does not carry it (a fresh pickaxe while a mode runs on, its own pickaxe gone): the action bar says the
     * knack is still on and acts only on a tool that carries it, instead of nothing at all. Since 0.3.2 (B-157, the
     * author's answer: a right-click with a fresh tool ends the mode) a running <em>mode</em> is not named but ended: the
     * click carries that mode's note (the slot and the mode's knack), which the server checks and ends the mode by
     * (Activation.modeToEnd); a running burst, which a right-click never ends, is still only named.
     */
    private static java.util.OptionalLong runningElsewhere(final Player player) {
        final net.minecraft.world.item.ItemStack stack = player.getMainHandItem();
        final Optional<dev.acemagex.knack.api.ToolType> type = Knack.knacks().toolTypeOf(stack, player.level());
        if (type.isEmpty() || type.get().activeSlot().isEmpty()) return java.util.OptionalLong.empty();
        final dev.acemagex.knack.api.SlotSpec slot = type.get().activeSlot().get();
        final Optional<net.minecraft.resources.ResourceLocation> carried = Knack.knacks().active(stack, player.level()).map(k -> k.knack().id());
        // a running mode first (its note ends it on the server), so a burst running beside it never hides it
        final Optional<net.minecraft.resources.ResourceLocation> mode = Activation.modeElsewhere(slot.knacks(), carried,
                id -> Knack.running().view(player, id).running() && Knack.definitions().get(LogicalSide.CLIENT).knack(id)
                        .flatMap(d -> Knack.behaviours().spec(d.behaviourId()))
                        .map(s -> s.running() == dev.acemagex.knack.api.RunningKind.MODE).orElse(false));
        if (mode.isPresent()) return java.util.OptionalLong.of(Activation.noteFor(slot.id(), mode.get()));
        // else a running burst is named, as in 0.3.1
        final Optional<net.minecraft.resources.ResourceLocation> k = Activation.runningElsewhere(slot.knacks(), carried,
                id -> Knack.running().view(player, id).running() && Knack.definitions().get(LogicalSide.CLIENT).knack(id)
                        .flatMap(d -> Knack.behaviours().spec(d.behaviourId()))
                        .map(s -> s.activation() != dev.acemagex.knack.api.ActivationKind.NONE).orElse(false));
        k.flatMap(id -> Knack.definitions().get(LogicalSide.CLIENT).knack(id)).ifPresent(d ->
                player.displayClientMessage(Component.translatable("knack.running_elsewhere", d.name(), d.id().toString()), true));
        return java.util.OptionalLong.empty();
    }

    /** The local player is in survival (the server checks again). */
    private static boolean survival() {
        final Minecraft mc = Minecraft.getInstance();
        return mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL;
    }

    private static void attach() {
        final SyncChannel<DefinitionsValue> channel = Knack.channel();
        if (channel == null) {
            LOG.error("Knack: the definitions channel was never made: this client will hold no knack");
            return;
        }
        channel.onClientUpdate(KnackClient::read);
        channel.onClientCleared(() -> Knack.definitions().set(LogicalSide.CLIENT, KnackSet.EMPTY));
    }

    /** The server's definitions, re-read with the same readers on the client side: no amounts, no on_activate. */
    private static void read(final DefinitionsValue value) {
        if (!value.readable()) {
            if (!newerLogged) LOG.error("Knack: the server sent definitions in format {}, newer than this Knack reads ({}): this client holds no knack", value.format(), DefinitionsValue.FORMAT);
            newerLogged = true;
            Knack.definitions().set(LogicalSide.CLIENT, KnackSet.EMPTY);
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        final RegistryAccess registries = mc.getConnection() != null ? mc.getConnection().registryAccess() : mc.level != null ? mc.level.registryAccess() : null;
        if (registries == null) {
            LOG.error("Knack: definitions arrived with no connection to read them by: this client holds no knack");
            return;
        }
        final KnackSet set = Definitions.readAll(DefinitionsValue.parsed(value.knacks()), DefinitionsValue.parsed(value.toolTypes()), java.util.Map.of(),
                Knack.env(LogicalSide.CLIENT, registries), m -> LOG.warn("Knack (client copy): {}", m));
        Knack.definitions().set(LogicalSide.CLIENT, set);
        LOG.info("Knack: {} knack(s) and {} tool type(s) from the server", set.knacks().size(), set.toolTypes().size());
    }

    /** "Knack: Surge" (the name in gold) for the active knack, a passive knack's name in grey, "Surge (inactive)" in dark grey. */
    private static void tooltip(final ItemTooltipEvent e) {
        final Player player = e.getEntity();
        if (player == null || e.getItemStack().isEmpty()) return;
        final List<KnackOnStack> on = Knack.knacks().on(e.getItemStack(), player.level());
        final List<StoredKnack> stored = Knack.knacks().stored(e.getItemStack(), player.level());
        if (on.isEmpty() && stored.isEmpty()) return;
        // one line per slot with a knack, in slot order (a stored knack in its own slot's place; one whose slot is gone last)
        final List<String> order = Knack.knacks().toolTypeOf(e.getItemStack(), player.level())
                .map(t -> t.slots().stream().map(s -> s.id()).toList()).orElse(List.of());
        final java.util.TreeMap<Integer, List<Component>> bySlot = new java.util.TreeMap<>();
        for (final KnackOnStack k : on) {
            final Component name = k.knack().name().copy();
            final Component line = k.slot().kind() == SlotKind.ACTIVE
                    ? Component.translatable("knack.tooltip.active", name.copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY)
                    : name.copy().withStyle(ChatFormatting.GRAY);
            bySlot.computeIfAbsent(position(order, k.slot().id()), x -> new ArrayList<>()).add(line);
        }
        for (final StoredKnack s : stored) {
            final Optional<KnackDefinition<?>> d = Knack.definitions().get(LogicalSide.CLIENT).knack(s.knack());
            final Component name = d.map(x -> x.name().copy()).orElse(Component.literal(s.knack().toString()));
            bySlot.computeIfAbsent(position(order, s.slot()), x -> new ArrayList<>())
                    .add(Component.translatable("knack.tooltip.inactive", name.copy().withStyle(ChatFormatting.DARK_GRAY)).withStyle(ChatFormatting.DARK_GRAY));
        }
        // after the item's own lines
        for (final List<Component> lines : bySlot.values()) e.getToolTip().addAll(lines);
    }

    private static int position(final List<String> order, final String slot) {
        final int i = order.indexOf(slot);
        return i < 0 ? Integer.MAX_VALUE : i;
    }
}
