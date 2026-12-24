package dev.acemagex.handandhearth.compat.kubejs;

import dev.latvian.mods.kubejs.block.BlockBuilder;
import dev.latvian.mods.kubejs.block.BlockRenderType;
import dev.latvian.mods.kubejs.client.ModelGenerator;
import dev.latvian.mods.kubejs.client.VariantBlockStateGenerator;
import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.script.ConsoleJS;
import dev.latvian.mods.kubejs.util.ID;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * What every station made by a startup script has in common: everything KubeJS lets a script say of a block's strength, sound,
 * item and drops, and a plain box of the right size where the pack has no model.
 */
@ReturnsSelf
public abstract class HostBuilder extends BlockBuilder {

    protected HostBuilder(final ResourceLocation id) {
        super(id);
        // it does not fill its block, so nobody suffocates in it and what is behind it is seen
        notSolid();
        noValidSpawns(true);
        suffocating(false);
        viewBlocking(false);
        redstoneConductor(false);
    }

    /** The block as the script has it; an {@link IllegalArgumentException} says what of it cannot be. */
    protected abstract Block station(Block.Properties properties);

    /** The block with nothing said of its sizes. */
    protected abstract Block usual(Block.Properties properties);

    /** What a script may say of KubeJS's own blocks and what a station's block never asks for. */
    private List<String> idle() {
        final Map<String, Object> said = new LinkedHashMap<>();
        said.put("blockEntity", blockEntityInfo);
        said.put("rightClick", rightClick);
        said.put("randomTick", randomTickCallback);
        said.put("defaultState", defaultStateModification);
        said.put("placementState", placementStateModification);
        said.put("canBeReplaced", canBeReplacedFunction);
        said.put("entityInside", insideCallback);
        said.put("steppedOn", stepOnCallback);
        said.put("fallenOn", fallOnCallback);
        said.put("afterFallenOn", afterFallenOnCallback);
        said.put("exploded", explodedCallback);
        said.put("rotateState", rotateStateModification);
        said.put("mirrorState", mirrorStateModification);
        said.put("property", blockStateProperties.isEmpty() ? null : blockStateProperties);
        // KubeJS's defaultCutout sets it too, along with how the block is drawn
        said.put("transparent", transparent && renderType == BlockRenderType.SOLID ? true : null);
        said.put("box", customShape.isEmpty() ? null : customShape);
        return said.entrySet().stream().filter(e -> e.getValue() != null).map(Map.Entry::getKey).toList();
    }

    @Override
    public final Block createObject() {
        if (!idle().isEmpty()) ConsoleJS.STARTUP.warn(id + ": a station of Hand and Hearth makes no use of " + String.join(", ", idle()));
        try {
            return station(createProperties());
        } catch (final IllegalArgumentException e) {
            // thrown on, it would end the start of the game while blocks are registered, without a word of the script
            ConsoleJS.STARTUP.error(id + ": " + e.getMessage() + "; it is made in the usual size instead");
            return usual(createProperties());
        }
    }

    /** Without an item there is none to tag, and KubeJS would stop on it. */
    @Override
    public BlockBuilder tagItem(final ResourceLocation[] tags) {
        return itemBuilder == null ? this : super.tagItem(tags);
    }

    @Override
    protected void generateBlockState(final VariantBlockStateGenerator bs) {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            // a model's front is to the north
            bs.variant("facing=" + front.getSerializedName(), v -> v.model(id.withPath(ID.BLOCK)).y((int) (front.toYRot() + 180) % 360));
        }
    }

    @Override
    protected void generateBlockModels(final KubeAssetGenerator generator) {
        if (modelGenerator != null || parentModel != null) {
            super.generateBlockModels(generator);
            return;
        }
        final AABB box = get().defaultBlockState().getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
        generator.blockModel(id, m -> {
            painted(m);
            m.element(e -> {
                e.size(box);
                e.allFaces(face -> {
                    face.tex("#" + face.side.getSerializedName());
                    if (tint != null) face.tintindex(0);
                });
            });
        });
    }

    /** In the script's textures, or in one that is named after the block. */
    private void painted(final ModelGenerator m) {
        if (textures.isEmpty()) {
            m.parent(KubeAssetGenerator.CUBE_ALL_BLOCK_MODEL);
            m.texture("all", baseTexture);
        } else {
            m.parent(KubeAssetGenerator.CUBE_BLOCK_MODEL);
            final Map<String, String> all = new LinkedHashMap<>(textures);
            for (final Direction side : Direction.values()) all.putIfAbsent(side.getSerializedName(), face(side));
            all.putIfAbsent("particle", all.get(Direction.NORTH.getSerializedName()));
            m.textures(all);
        }
    }

    /** The texture of a side that the script has not named. */
    protected String face(final Direction side) {
        return baseTexture;
    }
}
