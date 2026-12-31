package dev.acemagex.instinct;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.world.InstinctCommands;
import dev.acemagex.instinct.world.Kept;
import dev.acemagex.instinct.world.Look;
import dev.acemagex.instinct.world.Minds;
import dev.acemagex.instinct.world.Settings;
import dev.acemagex.instinct.world.TestPack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

/**
 * Instinct's entry (docs/engine.md). The mind itself, in {@code core} and {@code tool}, names no game class;
 * {@code world} gives it a creature's senses and body.
 */
@Mod(Instinct.MOD_ID)
public final class Instinct {
    public static final String MOD_ID = "instinct";
    private static final Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Kept>> KEPT = ATTACHMENTS.register("mind", Kept::type);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Look>> LOOK = ATTACHMENTS.register("look", Look::type);

    /** How creatures look, for whoever draws them or is held by one. */
    public static AttachmentType<Look> look() {
        return LOOK.get();
    }

    public Instinct(final IEventBus bus, final ModContainer container) {
        ATTACHMENTS.register(bus);
        Settings.register(container);
        final Minds minds = new Minds(KEPT, LOOK);
        InstinctApi.set(minds.hands());
        minds.register(NeoForge.EVENT_BUS);
        minds.shows.register(bus, NeoForge.EVENT_BUS);
        minds.tuner.register(bus, NeoForge.EVENT_BUS);
        minds.lock.register(bus, NeoForge.EVENT_BUS);
        TestPack.register(bus, NeoForge.EVENT_BUS, minds);
        final InstinctCommands commands = new InstinctCommands(minds);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, commands::register);
        LOG.info("Instinct {} loaded", container.getModInfo().getVersion());
    }
}
