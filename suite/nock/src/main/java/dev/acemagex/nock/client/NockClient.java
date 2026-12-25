package dev.acemagex.nock.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.arrow.ArrowPicks;
import dev.acemagex.nock.arrow.Arrows;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.command.Describe;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.item.RoughBowItem;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickPicks;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Nock's client half: the bow on a stick and the arrow on its rests as they are drawn, the words beside them, and where a hand can take them. */
@Mod(value = Nock.MOD_ID, dist = Dist.CLIENT)
public final class NockClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    public NockClient(final IEventBus modBus) {
        final StickWords words = new StickWords();
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(NockBlocks.STICK.get(), c -> new StickRenderer(words)));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(Nock.id("words"), (g, delta) -> guard("the bows' words", () -> words.screen(g))));
        final ArrowTable arrows = new ArrowTable(words);
        // before the words: an arrow says its own as it is drawn
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> guard("drawing the arrows", () -> arrows.draw(e)));
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, words::world);
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.scene(StickPicks.SCENE, new SceneListener() { });
            e.scene(ArrowPicks.SCENE, new SceneListener() { });
        });
        modBus.addListener(RegisterStintClientEvent.class, e -> e.stepClient(TrueStep.ID, arrows));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(Arrows.FLYING.get(), FlyingArrowRenderer::new));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> arrows.clear());
        // the game's bow has these two for its picture; ours fills over its own draw
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> {
            ItemProperties.register(NockItems.LONGBOW.get(), ResourceLocation.withDefaultNamespace("pulling"), (stack, level, who, seed) -> drawn(stack, who) > 0 ? 1 : 0);
            ItemProperties.register(NockItems.LONGBOW.get(), ResourceLocation.withDefaultNamespace("pull"), (stack, level, who, seed) -> drawn(stack, who));
            ItemProperties.register(NockItems.LONGBOW.get(), Nock.id("unstrung"), (stack, level, who, seed) -> LongbowItem.unstrung(stack) ? 1 : 0);
            // a rough bow and a tillered one are one item
            ItemProperties.register(NockItems.ROUGH_BOW.get(), Nock.id("tillered"), (stack, level, who, seed) -> RoughBowItem.tillered(stack) ? 1 : 0);
        }));
        NeoForge.EVENT_BUS.addListener(ComputeFovModifierEvent.class, NockClient::zoom);
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> e.registerItem(new LongbowHand(), NockItems.LONGBOW.get()));
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, LongbowHand::otherHand);
        StickEntity.clientTick = stick -> guard("a bow's picks", () -> StickScenes.tick(stick));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            guard("the bows' picks", StickScenes::tick);
            guard("the arrows' picks", arrows::tick);
            words.clear();
        });
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("nockc").then(Commands.literal("look").executes(c -> {
            final Component counts = Component.translatable("nock.command.client_counts", StickScenes.count(), StickRenderer.made());
            c.getSource().sendSuccess(() -> Describe.looked(Minecraft.getInstance().player, "client").append(". ").append(counts), false);
            return 1;
        })).then(Commands.literal("arrows").executes(c -> {
            c.getSource().sendSuccess(() -> Component.literal("client: " + arrows), false);
            return 1;
        }))));
    }

    /** How far a bow is drawn: 0 at rest, and from the first tick of a draw to 1 when it is full. */
    private static float drawn(final ItemStack stack, final LivingEntity who) {
        if (who == null || !who.isUsingItem() || who.getUseItem() != stack) return 0;
        final Shot shot = stack.get(NockItems.SHOT.get());
        final int ticks = who.getTicksUsingItem();
        return Math.clamp((shot == null ? ticks : shot.asTheGamesOwn(ticks)) / 20F, 0.01F, 1);
    }

    /** The view closes in as it does for the game's own bow, which it knows by its ID alone. */
    private static void zoom(final ComputeFovModifierEvent e) {
        if (!e.getPlayer().getUseItem().is(NockItems.LONGBOW)) return;
        final float drawn = drawn(e.getPlayer().getUseItem(), e.getPlayer());
        final float scale = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        e.setNewFovModifier(e.getNewFovModifier() * (1 - drawn * drawn * 0.15F * scale));
    }

    private static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what)) LOG.error("Nock: {} failed (logged the first time only); the game goes on without it", what, e);
        }
    }
}
