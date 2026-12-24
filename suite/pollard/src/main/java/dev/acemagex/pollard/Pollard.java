package dev.acemagex.pollard;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.pollard.command.PollardCommands;
import dev.acemagex.pollard.test.Rows;
import dev.acemagex.pollard.tree.FellOutcome;
import dev.acemagex.pollard.tree.TreeKind;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/**
 * Pollard's entry on both sides: a Dynamic Trees tree as a target, and an outcome that fells it one way
 * (docs/index.md). It listens to no tick: while nobody fells a tree it does nothing.
 */
@Mod(Pollard.MOD_ID)
public final class Pollard {

    public static final String MOD_ID = "pollard";
    private static final Logger LOG = LogUtils.getLogger();

    public Pollard(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.targetKind(TreeKind.ID, new TreeKind());
            e.outcome(FellOutcome.ID, FellOutcome::parse);
            if (TestSwitch.on()) e.touchGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test"), Rows::guard);
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> PollardCommands.register(e.getDispatcher()));
        LOG.info("Pollard {} loaded", container.getModInfo().getVersion());
    }
}
