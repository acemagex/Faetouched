package net.faetouched.fixes.core;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every fix in the mod: the single list the mixin plugin, the log and the tests read.
 * Adding a fix: one entry here, one package under {@code fix/} and {@code mixin/}, and its
 * entry in {@code fixes/docs/}.
 */
public final class Fixes {

    /**
     * Read in its source on 2026-12-24: from 21.1.265 to 21.1.268 only the mod list's scrolling, one network error
     * text and translations change, and the libraries, Mixin included, are the same.
     */
    private static final List<String> NEOFORGE = List.of("21.1.265", "21.1.266", "21.1.267", "21.1.268");

    public static final Fix CAELUS_FLIGHT_GATE = new Fix(
            "caelus_flight_gate",
            Fix.Side.CLIENT,
            Map.of("caelus", List.of("7.0.1+1.21.1")),
            List.of("caelus.CheckFlightMixin", "caelus.PlayerFallFlyingProbeMixin"),
            "Caelus flight (Icarus wings) starts through Player.tryToStartFallFlying, so Do a Barrel Roll's "
                    + "activation modes and Fabric's elytra events apply to it");

    public static final Fix REGISTRATE_LISTENER_DEDUPE = new Fix(
            "registrate_listener_dedupe",
            Fix.Side.BOTH,
            Map.of("create", List.of("6.0.10"), "azimuth", List.of("1.4.10")),
            List.of("registrate.OneTimeEventReceiverMixin"),
            "Registrate (in Create) drops a mod listener it is asked to add twice, as Azimuth's per-registrate flush "
                    + "can do (the intermittent duplicate client extensions launch crash on create:cardboard_helmet)");

    /** Retire it once every addon in the pack that loads Create's classes early is constructed after Create. */
    public static final Fix REGISTRATE_TABLE_LOCK = new Fix(
            "registrate_table_lock",
            Fix.Side.BOTH,
            Map.of("create", List.of("6.0.10")),
            List.of("registrate.TableLockMixin", "registrate.WaitingListenersLockMixin"),
            "Registrate (in Create) fills its tables under a lock, so two mods constructed at once can't lose one of "
                    + "Create's items or blocks (Create Deco 2.1.3 does this: the rare unbound-item launch crash)");

    /** Watches over {@link #REGISTRATE_TABLE_LOCK}: with the lock in place it should never find anything. */
    public static final Fix CREATE_ITEM_RESCUE = new Fix(
            "create_item_rescue",
            Fix.Side.BOTH,
            Map.of("create", List.of("6.0.10"), "neoforge", NEOFORGE),
            List.of("registrate.WritesMixin", "create.CreateItemsMixin", "create.DeferredHolderMixin"),
            "Just before Create builds its advancements, every item and block its list was asked to take is looked up in "
                    + "the registries; a lost one is named with the mods that were writing then, and a lost item is "
                    + "registered after all. At setup every kind is looked up, and a loss stops the start before a "
                    + "world can be opened. A healthy start gets two lines");

    public static final Fix BOP_CHEST_BOAT_CONTENTS = new Fix(
            "bop_chest_boat_contents",
            Fix.Side.BOTH,
            Map.of("biomesoplenty", List.of("21.1.0.14")),
            List.of("biomesoplenty.ChestBoatContentsMixin"),
            "Biomes O' Plenty's chest boats save and load what is in them, as the game's own do (their contents were gone "
                    + "after a reload or a portal)");

    public static final Fix BOP_BOAT_LEASH = new Fix(
            "bop_boat_leash",
            Fix.Side.BOTH,
            Map.of("biomesoplenty", List.of("21.1.0.14")),
            List.of("biomesoplenty.BoatLeashMixin"),
            "Biomes O' Plenty's boats, with a chest or without, stay leashed after a reload, as the game's own do (they came "
                    + "loose and the lead was gone)");

    public static final Fix FERMENTER_PACKAGES = new Fix(
            "fermenter_packages",
            Fix.Side.BOTH,
            Map.of("createdieselgenerators", List.of("1.21.1-1.3.16"), "create", List.of("6.0.10")),
            List.of("dieselgenerators.FermenterPackagesMixin"),
            "A Bulk Fermenter takes every stack of a package, whichever of its blocks the packager faces (all but the "
                    + "first stack of an item were deleted), and none if a contraption took part of it away");

    public static final Fix EMI_SEARCH_ORDER = new Fix(
            "emi_search_order",
            Fix.Side.CLIENT,
            Map.of("emi", List.of("1.1.24+1.21.1+neoforge"), "emixx", List.of("2.1.0")),
            List.of("emi.SearchWorkerOrderMixin"),
            "EMI's search threads run one at a time in keystroke order, so EMI++'s regrouping of a stale search "
                    + "can't overwrite the newest result (fast typing left the index unfiltered)");

    public static final Fix ATTRIBUTESETTER_APOTHIC_ID = new Fix(
            "attributesetter_apothic_id",
            Fix.Side.BOTH,
            Map.of("attributesetter", List.of("2.3-neoforge")),
            List.of("attributesetter.AttributesetterApothicMixin"),
            "AttributeSetter's Apothic check also recognizes apothic_attributes (its 1.21.1 mod id), so its tooltip "
                    + "merger stands down beside Apothic Attributes");

    public static final Fix CITADEL_TICK_RATE = new Fix(
            "citadel_tick_rate",
            Fix.Side.BOTH,
            Map.of("citadel", List.of("2.7.1")),
            List.of("citadel.CitadelTickRateMixin"),
            "Citadel puts the server's tick rate back only when a global tick-rate modifier of its own ends, so the "
                    + "game's /tick rate holds (it was reset to 20 on every tick)");

    public static final Fix ZOMBIEAWARENESS_DATA_LOCK = new Fix(
            "zombieawareness_data_lock",
            Fix.Side.BOTH,
            Map.of("zombieawareness", List.of("1.21.0-1.13.2")),
            List.of("zombieawareness.PersistentDataLockMixin"),
            "Zombie Awareness reads and writes its mob data map under a lock, so a mob saved on a world-generation "
                    + "thread can't get null back and fail its chunk (a new world hung at Preparing spawn area)");

    public static final Fix RENDERER_REGISTRATION_LOCK = new Fix(
            "renderer_registration_lock",
            Fix.Side.CLIENT,
            Map.of("minecraft", List.of("1.21.1")),
            List.of("minecraft.EntityRendererLockMixin", "minecraft.BlockEntityRendererLockMixin"),
            "Mods that register creature or block renderers at the same moment go one after the other, so a start no longer "
                    + "stops now and then on a broken map (Gravestone, Zombie Awareness)");

    public static final Fix BETTERCAVES_WORLD_FLOOR = new Fix(
            "bettercaves_world_floor",
            Fix.Side.BOTH,
            Map.of("bettercaves", List.of("1.21.1-NeoForge-3.1.7")),
            List.of("bettercaves.CarverFloorMixin"),
            "Better Caves digs nothing below a dimension's floor; new Twilight Forest land failed on it and the world "
                    + "stood still");

    public static final Fix COMMONNETWORKING_PACKET_QUEUE = new Fix(
            "commonnetworking_packet_queue",
            Fix.Side.BOTH,
            Map.of("commonnetworking", List.of("1.0.21-1.21.1")),
            List.of("commonnetworking.PacketQueueMixin"),
            "Common Network queues early packet registrations in a concurrent map, so two mods constructed at once "
                    + "can't lose one (the player then could not enter the world: packet not registered on the server)");

    /** Both sides: a player is greeted by the server, and EMI's and JEI's lists are gone through on the client. */
    public static final Fix ASTAGES_STOPWATCH = new Fix(
            "astages_stopwatch",
            Fix.Side.BOTH,
            Map.of("astages", List.of("2.5.3-1.21.1")),
            List.of("astages.RestrictionSyncServiceMixin", "astages.EntryViewerManagerMixin"),
            "AStages times each piece of its work with a watch of its own; one left running by an error kept every player "
                    + "out of every world until the game was restarted (Invalid player data)");

    public static final Fix LITHO_PARAMETER_ORDER = new Fix(
            "litho_parameter_order",
            Fix.Side.BOTH,
            Map.of("lithostitched", List.of("1.8.1")),
            List.of("lithostitched.ParameterMapMixin", "lithostitched.ParameterMapVerifyMixin"),
            "Lithostitched's biome injectors test their climate parameters before any density function, in a fixed "
                    + "order instead of one drawn anew at every launch (chunk generation speed, B-111)");

    /** B-231. Armed only when C2ME's OpenCL add-on is loaded; does nothing without it. */
    public static final Fix C2ME_OPENCL_LITHOSTITCHED = new Fix(
            "c2me_opencl_lithostitched",
            Fix.Side.BOTH,
            Map.of("c2me", List.of("0.4.0-alpha.0.124+1.21.1"),
                    "c2me_opts_dfc", List.of("0.4.0-alpha.0.124+1.21.1"),
                    "c2me_opts_accel_opencl", List.of("0.4.0-alpha.0.124+1.21.1"),
                    "lithostitched", List.of("1.8.1")),
            List.of("c2me.OpenCLCGenDataMixin", "c2me.McToAstMixin", "c2me.ChunkMapOpenClCoverageMixin",
                    "c2me.NoiseFillInvokerVerifyMixin", "c2me.ChunkStatusTasksOpenClVerifyMixin"),
            "C2ME's OpenCL add-on gets translators for Lithostitched's shift and cellular functions, so the overworld can "
                    + "generate on the graphics card, and every node it still cannot translate is listed before a world is made");

    /**
     * Holds what was parked as {@code litho_density_memo} (B-111, 2026-12-16: exact, and no faster chunks on top of
     * {@link #LITHO_PARAMETER_ORDER}). What was not measured then is memory, which the recording of 2026-12-25 did.
     */
    public static final Fix LITHO_LEAN_LOOKUP = new Fix(
            "litho_lean_lookup",
            Fix.Side.BOTH,
            Map.of("lithostitched", List.of("1.8.1")),
            List.of("lithostitched.InjectorBiomeSourceMixin", "lithostitched.ParameterMapLeanMixin",
                    "lithostitched.InjectorMatchesMixin"),
            "Lithostitched's biome injectors test their conditions as plain numbers and find a noise's value by identity, "
                    + "so a biome lookup no longer asks for new memory over a hundred times (fewer stops for clearing it)");

    /** The class it changes is the same file in juxtui_core 1.4.3 and 1.4.6 (compared by checksum, 2026-12-25). */
    public static final Fix JUXTUI_FULL_UI_CHECK = new Fix(
            "juxtui_full_ui_check",
            Fix.Side.CLIENT,
            Map.of("juxtui_core", List.of("1.4.3+1.21.1", "1.4.6+1.21.1")),
            List.of("juxtui.WidgetSkinMixin"),
            "juxtui (inside Smooth Loading Screen) remembers whether its full version is installed instead of going "
                    + "through the whole list of mods for every picture of the interface");

    /** Shaders beside Distant Horizons, found with the pack update of 2026-12-25. */
    public static final Fix CHUNKSFADEIN_FAR_LAND_SHADERS = new Fix(
            "chunksfadein_far_land_shaders",
            Fix.Side.CLIENT,
            Map.of("chunksfadein", List.of("3.0.30-1.21"), "iris", List.of("1.8.14-beta.1+mc1.21.1"),
                    "distanthorizons", List.of("3.5.0")),
            List.of(),
            "Chunks Fade In adds nothing to the shader for far land while it is switched off; its empty pieces made Iris "
                    + "turn all shaders off beside Distant Horizons");

    /**
     * Parked (B-111, the author's call of 2026-12-16): exact, but no measurable gain on top of
     * {@link #LITHO_PARAMETER_ORDER}, so it stays out of {@link #ALL} and its mixin is never listed. It is a copy of
     * Lithostitched's own sampling, so compare it again at a new version before using it.
     */
    public static final Fix LITHO_CELLULAR_CELLS = new Fix(
            "litho_cellular_cells",
            Fix.Side.BOTH,
            Map.of("lithostitched", List.of("1.8.1")),
            List.of("lithostitched.CellularDensityFunctionMixin"),
            "Lithostitched's cellular density function remembers its cell points instead of drawing them again from a "
                    + "new random source for every sample (chunk generation speed, B-111)");

    /**
     * Parked (B-111): run once in verify mode on 2026-12-13 and not exact (14 mismatches in 144,097
     * lookups: the stored biome is not always what the biome source answers), so it stays out of
     * {@link #ALL} and its mixins are never listed or applied; the options are the author's.
     * {@code prototypes/unium-bench/B-111-RESUME.md} says where it stands.
     */
    public static final Fix SURFACE_STORED_BIOMES = new Fix(
            "surface_stored_biomes",
            Fix.Side.BOTH,
            Map.of("minecraft", List.of("1.21.1"), "lithostitched", List.of("1.8.1"), "biomeswevegone", List.of("2.6.3")),
            List.of("minecraft.ChunkStatusTasksMixin", "lithostitched.InjectorBiomeSourceStoredMixin"),
            "Biome lookups made straight on the biome source during a chunk's surface step (Oh The Biomes We've Gone's "
                    + "terrain extensions) are answered from the biomes the chunk and its neighbours already store "
                    + "(chunk generation speed, B-111)");

    public static final Fix UNIUM_DT_PREVIEW = new Fix(
            "unium_dt_preview",
            Fix.Side.BOTH, // previews are built by the server, which is inside the client in single player

            Map.of("unium", List.of("2.1", "2.0.1"), "dynamictrees", List.of("1.7.2")),
            List.of("unium.BiomePreviewCanopyMixin"),
            "Unium's distant previews show Dynamic Trees' own trees: on the discs Dynamic Trees will grow them on, "
                    + "with the biome's species and a stored shape of that size, instead of three stock crowns (B-230)");

    /**
     * B-233. No mixin classes: a Mixin extension ({@code fix/signature/SignatureRepairExtension}), registered by
     * {@link FixesMixinPlugin#onLoad}, which runs after Mixin has written each class's signature. NeoForge 21.1.265
     * names the Mixin it loads (Fabric's sponge-mixin 0.16.4, Mixin 0.8.7), whose signature parser loses the
     * formals it mends, so the gate is NeoForge's version alone: any mod's generic mixin can trigger it. In the
     * full pack two do (B-233's scan): Sparkweave 0.510.0 on NeoForge's DeferredHolder and Extended Wrenches 2.0.2 on
     * Registrate's ItemProviderEntry (Create's item entries). Scripts meet it on Java 25 (a damaged class's
     * interfaces throw); on Java 21 the damaged classes' subclasses already fail other reflection.
     */
    public static final Fix MIXIN_SIGNATURE_REPAIR = new Fix(
            "mixin_signature_repair",
            Fix.Side.BOTH,
            Map.of("neoforge", NEOFORGE),
            List.of(),
            "Classes keep the generic type parameters Mixin drops when it merges a mixin's signature into theirs, so "
                    + "scripts and other reflection can read NeoForge's holders and Create's item entries again "
                    + "(Sparkweave's mixin left DeferredHolder<R> using an undeclared T, Extended Wrenches' ItemProviderEntry)");

    /**
     * Armed only when Immersive Portals is loaded; does nothing without it. {@link FixesMixinPlugin#onLoad} first
     * takes {@link #IMMERSIVE_PORTALS_REPLACED} out of its mixin config: they are required and cannot apply to
     * Sodium 0.8, so the game would stop on them.
     */
    public static final Fix IMMERSIVE_PORTALS_SODIUM = new Fix(
            "immersive_portals_sodium",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7"), "sodium", List.of("0.8.15+mc1.21.1")),
            List.of("immersiveportals.OcclusionCullerMixin", "immersiveportals.ViewportMixin",
                    "immersiveportals.MultiDrawBatchMixin", "immersiveportals.DefaultChunkRendererMixin"),
            "Immersive Portals runs on Sodium 0.8: its two mixins that stop the game are replaced, a portal's view never "
                    + "draws another view's cached terrain, and cave culling stays on outside portals");

    /** Armed only when Immersive Portals is loaded. Its own bug, whatever renderer runs beside it. */
    public static final Fix IMMERSIVE_PORTALS_NESTED = new Fix(
            "immersive_portals_nested",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7")),
            List.of("immersiveportals.WorldRenderInfoMixin"),
            "A portal seen through another portal can show a dimension the client has not met yet (the game stopped on "
                    + "a missing section dispatcher)");

    /** Armed only when Immersive Portals is loaded: without it Flywheel is left exactly as it is. */
    public static final Fix IMMERSIVE_PORTALS_FLYWHEEL = new Fix(
            "immersive_portals_flywheel",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7"), "flywheel", List.of("1.0.6")),
            List.of("immersiveportals.VisualizationManagerMixin", "immersiveportals.VisualizationHelperMixin",
                    "immersiveportals.BlockEntityDispatcherMixin", "immersiveportals.BlockEntityVisualizedMixin"),
            "Create's moving parts show through portals: Flywheel keeps the player's own view, and views through "
                    + "portals use Create's ordinary renderers");

    /** Armed only when Immersive Portals is loaded: without it Entity Culling is left exactly as it is. */
    public static final Fix IMMERSIVE_PORTALS_CULLING = new Fix(
            "immersive_portals_culling",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7"), "entityculling", List.of("1.12.3")),
            List.of("immersiveportals.CulledEntityMixin", "immersiveportals.CulledBlockEntityMixin"),
            "entities, chests and machines a wall hides from the player still show through a portal: Entity Culling "
                    + "judges them from the player's own eyes only");

    /** Armed only when Immersive Portals is loaded: without it BadOptimizations is left exactly as it is. */
    public static final Fix IMMERSIVE_PORTALS_LIGHTMAP = new Fix(
            "immersive_portals_lightmap",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7"), "badoptimizations", List.of("3.0.1")),
            List.of("immersiveportals.SharedColorCacheMixin"),
            "each view through a portal gets its own light and sky colour: BadOptimizations' cache serves one view");

    /** Armed only when Immersive Portals is loaded: without it Unium is left exactly as it is. */
    public static final Fix IMMERSIVE_PORTALS_FAR_LAND = new Fix(
            "immersive_portals_far_land",
            Fix.Side.BOTH,
            Map.of("immersive_portals_core", List.of("6.0.7"), "unium", List.of("2.1")),
            List.of("immersiveportals.FarLandChunkStoreMixin", "immersiveportals.UniumPreviewChunksAccess",
                    "immersiveportals.UniumClientSideMixin", "immersiveportals.UniumClientSideAccess",
                    "immersiveportals.UniumPreviewChannelsMixin", "immersiveportals.UniumPreviewChannelsAccess",
                    "immersiveportals.UniumPreviewsMixin", "immersiveportals.UniumPreviewsSeenMixin"),
            "Unium's far land shows beside Immersive Portals, in the dimension the player stands in: Unium's hooks "
                    + "are given to the chunk store and the chunk packets Immersive Portals replaces");

    /**
     * Both sides: a single-player game has a server of its own. {@link FixesMixinPlugin#onLoad} also takes
     * {@link #IMMERSIVE_PORTALS_PEARL} out of Immersive Portals' mixin config.
     */
    public static final Fix IMMERSIVE_PORTALS_CROSSING_EVENTS = new Fix(
            "immersive_portals_crossing_events",
            Fix.Side.BOTH,
            Map.of("immersive_portals_core", List.of("6.0.7")),
            List.of("immersiveportals.CrossingEventsMixin"),
            "a crossing through a portal posts NeoForge's events for a change of dimension: the one mods can refuse "
                    + "before it, and the one they act on after it");

    /**
     * Armed only when both are loaded: without Immersive Portals Photon is left exactly as it is. LDLib2 is named because
     * Photon copies the screen's depth with a class of it.
     */
    public static final Fix IMMERSIVE_PORTALS_PHOTON = new Fix(
            "immersive_portals_photon",
            Fix.Side.CLIENT,
            Map.of("immersive_portals_core", List.of("6.0.7"), "photon", List.of("2.2.14"), "ldlib2", List.of("2.2.52")),
            List.of("immersiveportals.PhotonObjectMixin", "immersiveportals.PhotonPlaceMixin",
                    "immersiveportals.PhotonHeartbeatMixin", "immersiveportals.PhotonDepthCopyMixin",
                    "immersiveportals.PhotonLightCopyMixin", "immersiveportals.PhotonLateLayerMixin",
                    "immersiveportals.PhotonSnapshotMixin", "immersiveportals.PhotonAfterPortalsMixin",
                    "immersiveportals.PhotonWorldEndedMixin", "immersiveportals.ParticleEngineAccess"),
            "Photon's effects show beside Immersive Portals, in the player's world and through portals: it is told the "
                    + "world and the place Photon keeps for each effect, and Photon the depth the portals leave");

    /** Immersive Portals' config and its entries that {@link #IMMERSIVE_PORTALS_SODIUM} replaces. */
    public static final String IMMERSIVE_PORTALS_CONFIG = "imm_ptl_compat.mixins.json";
    public static final Set<String> IMMERSIVE_PORTALS_REPLACED =
            Set.of("sodium.MixinSodiumOcclusionCuller", "sodium.MixinSodiumViewport");

    /**
     * Immersive Portals' own teleport for a pearl that lands in another dimension than its thrower. Minecraft 1.21
     * does that itself, just before, so this one only ever acts when the game's was refused, and then overrules it.
     */
    public static final String IMMERSIVE_PORTALS_CORE_CONFIG = "imm_ptl.mixins.json";
    public static final Set<String> IMMERSIVE_PORTALS_PEARL = Set.of("common.collision.MixinThrownEnderPearl");

    /** Chunks Fade In's config and its entry that {@link #CHUNKSFADEIN_FAR_LAND_SHADERS} takes out while the mod is off. */
    public static final String CHUNKSFADEIN_CONFIG = "chunksfadein_dh.mixins.json";
    public static final Set<String> CHUNKSFADEIN_FAR_LAND = Set.of("iris.DHTerrainTransformerMixin");

    /** Applied in the mod's setup ({@code fix.patchouli.GuideBook}). Both sides: the server knows the books too. */
    public static final Fix PATCHOULI_GUIDE_BOOK = new Fix(
            "patchouli_guide_book",
            Fix.Side.BOTH,
            Map.of("patchouli", List.of("1.21.1-93-NEOFORGE")),
            List.of(),
            "The pack's guide book is given to Patchouli as a mod's own, whose pages may come from scripts; a book in the "
                    + "pack's folder reads only files that lie there");

    /** The fixes that work without mixin classes of their own (each says how it is applied). */
    public static final List<Fix> WITHOUT_MIXINS = List.of(MIXIN_SIGNATURE_REPAIR, CHUNKSFADEIN_FAR_LAND_SHADERS, PATCHOULI_GUIDE_BOOK);

    /** A trial from 2026-12-23, and from 2026-12-24 at work from every start (the author's decision). */
    public static final Fix FLYWHEEL_HELPERS = new Fix(
            "flywheel_helpers",
            Fix.Side.CLIENT,
            Map.of("flywheel", List.of("1.0.6")),
            List.of("flywheel.ParallelTaskExecutorMixin"),
            "Flywheel's helper threads run at a higher priority, so the drawing thread no longer waits long for one that "
                    + "lost its processor; /flywheel_helpers changes it while playing");

    public static final Fix STRUCTURIFY_HEIGHT_CACHE = new Fix(
            "structurify_height_cache",
            Fix.Side.BOTH,
            Map.of("structurify", List.of("2.0.43")),
            List.of("structurify.HeightCacheMixin"),
            "Structurify's cache of terrain heights holds chunks weakly, so finished chunks can leave memory (each world "
                    + "generation thread kept up to 16,384 entries' chunks); its answers, and so the land, are the same");

    /** NeoForge 21.1.268 leaves {@code LivingEntity.hurt} as 21.1.265 has it (their sources compared, 2026-12-24). */
    public static final Fix NEOFORGE_CANCELLED_HITS = new Fix(
            "neoforge_cancelled_hits",
            Fix.Side.BOTH,
            Map.of("neoforge", List.of("21.1.265", "21.1.268")),
            List.of("neoforge.CancelledHitMixin"),
            "A hit that a mod cancels no longer stays in the creature's memory until it unloads (NeoForge forgets to take "
                    + "its record off the stack), so creatures that cancel many hits don't fill the heap");

    /** Needed since the pack has players a sixteenth as large; it asks the picture and knows no mod that makes them so. */
    public static final Fix IRIS_NEAR_DISTANCE = new Fix(
            "iris_near_distance",
            Fix.Side.CLIENT,
            Map.of("iris", List.of("1.8.14-beta.1+mc1.21.1")),
            List.of("iris.CameraUniformsMixin", "iris.WorldViewMixin"),
            "Shaders are told each frame how near to the eyes the picture begins (Iris says 0.05 blocks once, for ever), so "
                    + "their depths are right for a small player, for whom it begins nearer");

    /** With a shader pack alone. What the large world's blocks get is the other one's. */
    public static final Fix IRIS_SMALL_TORCH = new Fix(
            "iris_small_torch",
            Fix.Side.CLIENT,
            Map.of("iris", List.of("1.8.14-beta.1+mc1.21.1")),
            List.of("iris.HeldItemSupplierMixin"),
            "Shaders are told of down to half the light in the hand of a player under half size, since all that is about them counts as very near");

    public static final Fix LAMBDYNLIGHTS_SMALL_TORCH = new Fix(
            "lambdynlights_small_torch",
            Fix.Side.CLIENT,
            Map.of("lambdynlights", List.of("4.8.12+1.21.1")),
            List.of("lambdynlights.SpatialLookupEntityEntryMixin"),
            "A torch carried by somebody under half size lights the ground close by, less far the smaller they are, but at least two blocks");

    /** Both sides: a swimmer's own computer moves them, and the server follows by the same rules. */
    public static final Fix AMENDMENTS_SMALL_SWIMMERS = new Fix(
            "amendments_small_swimmers",
            Fix.Side.BOTH,
            Map.of("amendments", List.of("1.21-2.3.7")),
            List.of("amendments.SurfaceSwimmingMixin"),
            "Amendments' rules for swimming measure a small player by their own size, so they float with their head out and "
                    + "can climb out of water (it asked for 0.3 blocks of water, more than they are tall)");

    /** The mod decides all of this on the computer of whoever jumps. */
    public static final Fix WALLJUMP_SMALL_PLAYERS = new Fix(
            "walljump_small_players",
            Fix.Side.CLIENT,
            Map.of("walljump", List.of("1.21.1-1.3.8-neoforge")),
            List.of("walljump.WallJumpLogicMixin", "walljump.DoubleJumpLogicMixin", "walljump.SpeedBoostLogicMixin"),
            "A small player clings, slides and jumps off a wall by their own measure (its fixed push throws them many times "
                    + "their height), and the boosts of a sprint and a glide are as slow as they fall");

    /** The mod pushes on the computer of whoever flies. */
    public static final Fix ICARUS_SMALL_PLAYERS = new Fix(
            "icarus_small_players",
            Fix.Side.CLIENT,
            Map.of("icarus", List.of("4.8.1")),
            List.of("icarus.IcarusClientMixin"),
            "The wings of Icarus pull a small player as much more slowly as they fall more slowly");

    /** As with Icarus. Its first mixin changes a method that Aileron's own mixin adds to the game's player. */
    public static final Fix AILERON_SMALL_PLAYERS = new Fix(
            "aileron_small_players",
            Fix.Side.CLIENT,
            Map.of("aileron", List.of("1.21.1-neoforge-1.1.4")),
            List.of("aileron.PlayerTickMixin", "aileron.AileronClientMixin"),
            "Aileron's dash, boost and lift over a campfire are as much slower for a small player as they fall more slowly");

    /** Both sides: the server says where the smoke is. */
    public static final Fix AILERON_SMALL_SMOKE = new Fix(
            "aileron_small_smoke",
            Fix.Side.BOTH,
            Map.of("aileron", List.of("1.21.1-neoforge-1.1.4")),
            List.of("aileron.SmokeMixin"),
            "The flames and smoke of Aileron's boost begin as near to a small player as they are small");

    /** Both sides: the glide is counted on the server and moved by the client. */
    public static final Fix HANGGLIDER_SMALL_PLAYERS = new Fix(
            "hangglider_small_players",
            Fix.Side.BOTH,
            Map.of("hangglider", List.of("21.1.0")),
            List.of("hangglider.PlayerGlidingHandlerMixin"),
            "A hang glider carries a small player forward as much more slowly as it lets them sink");

    /** Only the picture: a server has no class for it. */
    public static final Fix HANGGLIDER_SMALL_PICTURE = new Fix(
            "hangglider_small_picture",
            Fix.Side.CLIENT,
            Map.of("hangglider", List.of("21.1.0")),
            List.of("hangglider.GlidingCrouchHandlerMixin"),
            "A small player under a hang glider is drawn where they are, not nine of their lengths lower");

    /** Both sides: the server lets them fly, and the player's own computer pushes. */
    public static final Fix JETPACK_SMALL_PLAYERS = new Fix(
            "jetpack_small_players",
            Fix.Side.BOTH,
            Map.of("oilcanister", List.of("1.0.0")),
            List.of("oilcanister.JetpackFlightHandlerMixin"),
            "A jetpack lifts, hovers and drifts a small player as much more slowly as they fall more slowly");

    /** Only the picture: a server has no class for it. */
    public static final Fix JETPACK_SMALL_EXHAUST = new Fix(
            "jetpack_small_exhaust",
            Fix.Side.CLIENT,
            Map.of("oilcanister", List.of("1.0.0")),
            List.of("oilcanister.JetpackParticleHandlerMixin"),
            "A jetpack's flames begin at a small player's back, not at a full-size one's");

    /** Both sides, or the server would push whoever passes back. The fences are the plain game's, so no mod is needed. */
    public static final Fix FENCE_GAPS_SMALL_PLAYERS = new Fix(
            "fence_gaps_small_players",
            Fix.Side.BOTH,
            Map.of("neoforge", NEOFORGE),
            List.of("minecraft.ThinFenceMixin", "minecraft.ThinGateMixin"),
            "A player of a quarter or smaller walks under a fence's rails and between them, where one sees a gap");

    /** Both sides: the player's own game flies, the server's looks at what it is told. The gliding is the plain game's. */
    public static final Fix FLIGHT_SPEED_LIMIT = new Fix(
            "flight_speed_limit",
            Fix.Side.BOTH,
            Map.of("neoforge", NEOFORGE),
            List.of("minecraft.GlideMixin", "minecraft.RocketPullMixin", "minecraft.GlideCheckMixin"),
            "A glide goes at its own pace and never faster than the limits ahead, down and up in "
                    + "config/faetouched_fixes-server.toml; a server sets back whoever outflies them");

    /** The server alone builds; in a game for one it runs beside the client. */
    public static final Fix EFFORTLESS_BUILDING_SMALL_PLAYERS = new Fix(
            "effortless_building_small_players",
            Fix.Side.BOTH,
            Map.of("effortlessbuilding", List.of("4.2")),
            List.of("effortlessbuilding.PacketHandlerMixin"),
            "Effortless Building builds and takes nothing for a player of a quarter or smaller (it asks no event, so nothing else can refuse it)");

    /** As with Effortless Building, in the one place that every request passes. */
    public static final Fix BUILDING_EXPANDED_SMALL_PLAYERS = new Fix(
            "building_expanded_small_players",
            Fix.Side.BOTH,
            Map.of("effortlessbuildingexpanded", List.of("7.1.1")),
            List.of("effortlessbuildingexpanded.ServerBlockPlacerMixin"),
            "Effortless Building Expanded builds and takes nothing for a player of a quarter or smaller");

    /** The client alone: a server that asks for a setting it hasn't loaded has a fault that must be seen. */
    public static final Fix BUILDING_EXPANDED_UNLOADED_SETTINGS = new Fix(
            "building_expanded_unloaded_settings",
            Fix.Side.CLIENT,
            Map.of("effortlessbuildingexpanded", List.of("7.1.1")),
            List.of("effortlessbuildingexpanded.ConfigValueMixin"),
            "Effortless Building Expanded reads its server settings in every tick; if a join failed and the server had "
                    + "already stopped, that ended the game before the player saw the page that says so");

    /** The reactions and their chains are the plain game's, run through NeoForge's registry, so no mod is needed. */
    public static final Fix NEOFORGE_EDGE_REACTIONS = new Fix(
            "neoforge_edge_reactions",
            Fix.Side.BOTH,
            Map.of("neoforge", NEOFORGE),
            List.of("neoforge.FluidInteractionsAccessor", "neoforge.EdgeReactionMixin", "minecraft.EdgeReactionTickMixin"),
            "Lava that would react beside land not made yet does so once it is made, so a chain of reactions no longer "
                    + "holds the server while land is made for it (seconds in one tick in new land)");

    /** Both sides: a server that reloads its scripts keeps the old ones in the same way. */
    public static final Fix RHINO_CLOSED_WORLDS = new Fix(
            "rhino_closed_worlds",
            Fix.Side.BOTH,
            Map.of("rhino", List.of("2101.2.8-build.91")),
            List.of("rhino.ContextFramesMixin", "rhino.GeneratorFrameMixin", "rhino.ContextFactoryMixin"),
            "A script that pauses with yield no longer leaves its call noted as running, and the scripts of a closed world "
                    + "go with it; the two kept every closed server in memory");

    /** Both sides: on a server for many it is one player more with every visit. */
    public static final Fix FABRIC_LOCAL_RECEIVERS = new Fix(
            "fabric_local_receivers",
            Fix.Side.BOTH,
            Map.of("fabric_networking_api_v1", List.of("4.3.1+204211bf19")),
            List.of("fabricapi.LocalReceiversMixin", "fabricapi.ConnectionEndMixin", "fabricapi.ServerStoppedMixin"),
            "Forgified Fabric API forgets who listened on a connection once it is over, as Fabric's own does; it kept every "
                    + "player that ever left, and with them the server");

    /** The player's half; a server has no class for it. It empties the tables that the other one makes. */
    public static final Fix FABRIC_LOCAL_RECEIVERS_CLIENT = new Fix(
            "fabric_local_receivers_client",
            Fix.Side.CLIENT,
            Map.of("fabric_networking_api_v1", List.of("4.3.1+204211bf19")),
            List.of("fabricapi.ClientLeftMixin"),
            "Forgified Fabric API forgets the player's own connection when they leave a world; each kept that world's recipes");

    /** Both ways, for the game and a server have the same two places. */
    public static final Fix FABRIC_EARLY_PACKETS = new Fix(
            "fabric_early_packets",
            Fix.Side.BOTH,
            Map.of("fabric_networking_api_v1", List.of("4.3.1+204211bf19"), "neoforge", NEOFORGE),
            List.of("fabricapi.KnownToFabric", "fabricapi.EarlyPacketMixin"),
            "A packet of a Fabric mod that comes before anybody listens to its kind is dropped, as Forgified Fabric API means "
                    + "it; the first player on a server could be put out for it (No Handler for do_a_barrel_roll:roll_sync)");

    /** Only the server inside the game: another has one world until it stops. */
    public static final Fix CONNECTIVITY_CLOSED_WORLDS = new Fix(
            "connectivity_closed_worlds",
            Fix.Side.CLIENT,
            Map.of("connectivity", List.of("7.7")),
            List.of("connectivity.NetworkStatsAccess", "connectivity.ServerEndMixin"),
            "Connectivity's packet statistics start afresh when a world is closed; a packet in them kept the closed server "
                    + "for five more minutes of play");

    public static final Fix WATUT_CLOSED_WORLDS = new Fix(
            "watut_closed_worlds",
            Fix.Side.CLIENT,
            Map.of("watut", List.of("1.21.0-1.2.7")),
            List.of("watut.ParticleEngineMixin", "watut.WorldChangeMixin"),
            "What Are They Up To's particles move to the world the player is in; they kept the first one of the day in memory");

    public static final Fix ALEXSCAVES_CLOSED_WORLDS = new Fix(
            "alexscaves_closed_worlds",
            Fix.Side.CLIENT,
            Map.of("alexscaves", List.of("2.0.4")),
            List.of("alexscaves.SoundTablesAccess", "alexscaves.WorldLeftMixin"),
            "Alex's Caves drops the sounds of a world's creatures when the player leaves it; each kept its world in memory");

    /** For whoever still keeps a closed server: the game's own, so no mod is needed. */
    public static final Fix CLOSED_SERVER_TEMPLATES = new Fix(
            "closed_server_templates",
            Fix.Side.CLIENT,
            Map.of("minecraft", List.of("1.21.1")),
            List.of("minecraft.ClosedServerMixin"),
            "A singleplayer server that has stopped lets go of its structure templates, the largest thing it holds, as the game "
                    + "does at /reload; a mod that keeps the server keeps less with it");

    /** Both sides: World Preview loads on a server as well, where the fix is tested. */
    public static final Fix WORLD_PREVIEW_QUIET_SERVER = new Fix(
            "world_preview_quiet_server",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "terrablender", List.of("4.1.0.8"), "structurify", List.of("2.0.43")),
            List.of("worldpreview.AnnouncementMixin", "worldpreview.SettledMixin"),
            "World Preview's stand-in server is no longer announced to every mod at its start and its end, which took a running "
                    + "world's settings away; it gets TerraBlender's regions and Structurify's names and nothing more");

    public static final Fix WORLD_PREVIEW_OWN_LAND = new Fix(
            "world_preview_own_land",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "lithostitched", List.of("1.8.1")),
            List.of("worldpreview.LandMixin", "worldpreview.BiomeSourceMixin", "worldpreview.StandInSeedMixin",
                    "lithostitched.WorldSeedMixin", "lithostitched.CellularSeedMixin"),
            "World Preview's map has the land that Lithostitched gives a world, for each seed its own; it was never told of the "
                    + "stand-in, and keeps one seed for the whole game");

    public static final Fix WORLD_PREVIEW_RUNNING_WORLD = new Fix(
            "world_preview_running_world",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "wover", List.of("21.0.37"), "betterend", List.of("21.0.44")),
            List.of("worldpreview.AnyReadingMixin", "worldpreview.ReadingMixin", "worldpreview.RunningWorldMixin",
                    "worldpreview.PutAwayMixin"),
            "A map of World Preview leaves what KubeJS, Wover, BetterEnd, Structurify, Immersive Portals and others know of the "
                    + "world as it was; and a map put away while it is read makes no stand-in any more");

    /** Both sides: World Preview loads on a server as well, where the fix is tested. */
    public static final Fix WORLD_PREVIEW_PORTALS_SERVER = new Fix(
            "world_preview_portals_server",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "immersive_portals_core", List.of("6.0.7")),
            List.of("worldpreview.PortalsServerMixin"),
            "Immersive Portals no longer takes World Preview's stand-in server for the one that runs while it is made: each tick of a "
                    + "running world in those seconds ended that world with an error");

    public static final Fix WORLD_PREVIEW_ONE_READING = new Fix(
            "world_preview_one_reading",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1")),
            List.of("worldpreview.ReadBeforeMixin", "worldpreview.ReadOnceMixin"),
            "World Preview reads the game's data once for each map, in the background, and no second time while the game waits");

    /** Both sides: World Preview loads on a server as well. */
    public static final Fix WORLD_PREVIEW_PUT_AWAY = new Fix(
            "world_preview_put_away",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "c2me", List.of("0.4.0-alpha.0.124+1.21.1")),
            List.of("worldpreview.ChunkThreadAccess", "worldpreview.ClosingThreadMixin"),
            "A map of World Preview that was drawn can be closed beside C2ME; the error kept the page for a new world open, or "
                    + "ended the game. And the level that World Preview makes first and forgets is closed with it");

    /** Client: the page is the only one that waited. */
    public static final Fix WORLD_PREVIEW_NO_STANDSTILL = new Fix(
            "world_preview_no_standstill",
            Fix.Side.CLIENT,
            Map.of("world_preview", List.of("1.3.1")),
            List.of("worldpreview.NoStandstillMixin", "worldpreview.PutAwayInTurnMixin"),
            "The page for a new world goes on being drawn while World Preview makes the small server behind its map; it stood still "
                    + "for one to two seconds with each seed");

    /** Both sides, as the one before. */
    public static final Fix WORLD_PREVIEW_COOKED_TAGS = new Fix(
            "world_preview_cooked_tags",
            Fix.Side.BOTH,
            Map.of("world_preview", List.of("1.3.1"), "lmft", List.of("1.1.1+1.21.9")),
            List.of("worldpreview.CookedTagsAccess", "worldpreview.CookedTagsMixin"),
            "A map of World Preview no longer makes Load My F***ing Tags say in the chat of every later world that tags are cooked");

    /** Client: a server never makes these lists. */
    public static final Fix COPYCATS_IDLE_REFRESH = new Fix(
            "copycats_idle_refresh",
            Fix.Side.CLIENT,
            Map.of("copycats", List.of("3.0.11+mc.1.21.1-neoforge"), "emi", List.of("1.1.24+1.21.1+neoforge")),
            List.of("copycats.IdleRefreshMixin"),
            "Copycats+ makes the creative tabs and its entries in EMI anew only when one of its blocks is switched off or on; "
                    + "it took about half a second in every world, and its blocks were missing in EMI from the second one on");

    /** Client: a server never builds the tabs. The same {@code ModContainer.acceptEvent} in both versions. */
    public static final Fix NEOFORGE_QUIET_TAB_EVENT = new Fix(
            "neoforge_quiet_tab_event",
            Fix.Side.CLIENT,
            Map.of("neoforge", List.of("21.1.265", "21.1.268")),
            List.of("neoforge.QuietTabEventMixin"),
            "Building a creative tab no longer puts two log lines together for every mod and priority that no log takes; "
                    + "they took about two fifths of the time, in every world that is opened");

    public static final List<Fix> ALL = List.of(CAELUS_FLIGHT_GATE, REGISTRATE_LISTENER_DEDUPE,
            REGISTRATE_TABLE_LOCK, CREATE_ITEM_RESCUE, BOP_CHEST_BOAT_CONTENTS, BOP_BOAT_LEASH, FERMENTER_PACKAGES,
            EMI_SEARCH_ORDER, ATTRIBUTESETTER_APOTHIC_ID,
            CITADEL_TICK_RATE, ZOMBIEAWARENESS_DATA_LOCK, COMMONNETWORKING_PACKET_QUEUE, ASTAGES_STOPWATCH, BETTERCAVES_WORLD_FLOOR,
            RENDERER_REGISTRATION_LOCK,
            LITHO_PARAMETER_ORDER, LITHO_LEAN_LOOKUP, JUXTUI_FULL_UI_CHECK, CHUNKSFADEIN_FAR_LAND_SHADERS, UNIUM_DT_PREVIEW,
            C2ME_OPENCL_LITHOSTITCHED, MIXIN_SIGNATURE_REPAIR,
            RHINO_CLOSED_WORLDS, FABRIC_LOCAL_RECEIVERS, FABRIC_LOCAL_RECEIVERS_CLIENT, FABRIC_EARLY_PACKETS, CONNECTIVITY_CLOSED_WORLDS, WATUT_CLOSED_WORLDS, ALEXSCAVES_CLOSED_WORLDS,
            CLOSED_SERVER_TEMPLATES,
            WORLD_PREVIEW_QUIET_SERVER, WORLD_PREVIEW_OWN_LAND, WORLD_PREVIEW_RUNNING_WORLD, WORLD_PREVIEW_PORTALS_SERVER, WORLD_PREVIEW_ONE_READING,
            WORLD_PREVIEW_PUT_AWAY, WORLD_PREVIEW_NO_STANDSTILL, WORLD_PREVIEW_COOKED_TAGS, COPYCATS_IDLE_REFRESH, PATCHOULI_GUIDE_BOOK,
            STRUCTURIFY_HEIGHT_CACHE, NEOFORGE_CANCELLED_HITS, NEOFORGE_QUIET_TAB_EVENT, FLYWHEEL_HELPERS,
            IRIS_NEAR_DISTANCE, IRIS_SMALL_TORCH, LAMBDYNLIGHTS_SMALL_TORCH, AMENDMENTS_SMALL_SWIMMERS, NEOFORGE_EDGE_REACTIONS,
            WALLJUMP_SMALL_PLAYERS, ICARUS_SMALL_PLAYERS, AILERON_SMALL_PLAYERS, AILERON_SMALL_SMOKE, HANGGLIDER_SMALL_PLAYERS, HANGGLIDER_SMALL_PICTURE,
            JETPACK_SMALL_PLAYERS, JETPACK_SMALL_EXHAUST, FENCE_GAPS_SMALL_PLAYERS, FLIGHT_SPEED_LIMIT,
            EFFORTLESS_BUILDING_SMALL_PLAYERS, BUILDING_EXPANDED_SMALL_PLAYERS, BUILDING_EXPANDED_UNLOADED_SETTINGS,
            IMMERSIVE_PORTALS_SODIUM, IMMERSIVE_PORTALS_NESTED, IMMERSIVE_PORTALS_FLYWHEEL,
            IMMERSIVE_PORTALS_CULLING, IMMERSIVE_PORTALS_LIGHTMAP,
            IMMERSIVE_PORTALS_FAR_LAND, IMMERSIVE_PORTALS_CROSSING_EVENTS, IMMERSIVE_PORTALS_PHOTON);

    private Fixes() {
    }
}
