package dev.acemagex.pollard;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.pollard.command.PollardCommands;
import dev.acemagex.pollard.fell.NotchPath;
import dev.acemagex.pollard.fell.SawPicks;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.fell.WedgesPicks;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.item.PollardItems;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.log.Carriers;
import dev.acemagex.pollard.log.CutPicks;
import dev.acemagex.pollard.log.CutStep;
import dev.acemagex.pollard.log.Landing;
import dev.acemagex.pollard.log.LogKind;
import dev.acemagex.pollard.log.Logs;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.test.Rows;
import dev.acemagex.pollard.tree.Chopped;
import dev.acemagex.pollard.tree.FellOutcome;
import dev.acemagex.pollard.tree.TreeKind;
import dev.acemagex.stint.api.RegisterStintEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Pollard's entry on both sides: a Dynamic Trees tree as a target, the steps that fell it by hand, an outcome that lets it
 * fall one way, and the log it leaves lying, which can be carried off (docs/index.md). While nobody fells a tree or moves a log
 * it does nothing: a server's tick is one look at an empty list.
 */
@Mod(Pollard.MOD_ID)
public final class Pollard {

    public static final String MOD_ID = "pollard";
    private static final Logger LOG = LogUtils.getLogger();

    public Pollard(final IEventBus modBus, final ModContainer container) {
        PollardItems.register(modBus);
        PollardSounds.register(modBus);
        Logs.register(modBus);
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.targetKind(TreeKind.ID, new TreeKind());
            e.targetKind(LogKind.ID, new LogKind());
            e.outcome(FellOutcome.ID, FellOutcome::parse);
            e.pickHandler(SawPicks.SCENE, new SawPicks());
            e.pickHandler(WedgesPicks.SCENE, new WedgesPicks());
            e.pickHandler(CutPicks.SCENE, new CutPicks());
            e.touchGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "trunk"), Chopped::guard);
            if (TestSwitch.on()) e.touchGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test"), Rows::guard);
        });
        modBus.addListener(RegisterStintEvent.class, e -> {
            e.tracePath(NotchPath.ID, new NotchPath());
            e.stepType(SawStep.ID, new SawStep());
            e.stepType(WedgesStep.ID, new WedgesStep());
            e.stepType(CutStep.LIMB, new CutStep(Cuts.LIMBS));
            e.stepType(CutStep.BUCK, new CutStep(Cuts.LENGTHS));
        });
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, Chopped::falls);
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, Landing::down);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, Carriers::tick);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, Carriers::stopping);
        // before what the clicked block or the thing in the hand would do
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PlayerInteractEvent.RightClickBlock.class, Carriers::clicked);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> PollardCommands.register(e.getDispatcher()));
        LOG.info("Pollard {} loaded", container.getModInfo().getVersion());
    }
}
