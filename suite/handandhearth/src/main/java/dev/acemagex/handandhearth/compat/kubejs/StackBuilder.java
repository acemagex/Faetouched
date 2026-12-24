package dev.acemagex.handandhearth.compat.kubejs;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.stack.StackBlock;
import dev.latvian.mods.kubejs.client.VariantBlockStateGenerator;
import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.kubejs.util.ID;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** {@code event.create(id, 'handandhearth:stack')}: up to eight layers on one another. */
@ReturnsSelf
public final class StackBuilder extends SlotsBuilder {

    private transient boolean stays = true;

    public StackBuilder(final ResourceLocation id) {
        super(id);
    }

    @Info("It begins where its thing is laid on the ground, and is gone with its last layer. It has no item and drops nothing but what lies in it.")
    public StackBuilder heap() {
        stays = false;
        noItem();
        return this;
    }

    @Override
    protected Block station(final Block.Properties properties) {
        return new StackBlock(properties, with, stays);
    }

    @Override
    protected Block usual(final Block.Properties properties) {
        return station(properties);
    }

    @Override
    protected void generateBlockState(final VariantBlockStateGenerator bs) {
        bs.simpleVariant("layers=0", id.withPath(ID.BLOCK));
        for (int n = 1; n <= StackBlock.MOST; n++) bs.simpleVariant("layers=" + n, layers(n).withPath(ID.BLOCK));
    }

    /** A model for each number of layers, whatever they stand at, beside the one of an empty stack. */
    @Override
    protected void generateBlockModels(final KubeAssetGenerator generator) {
        super.generateBlockModels(generator);
        for (int n = 1; n <= StackBlock.MOST; n++) {
            final ResourceLocation template = ResourceLocation.fromNamespaceAndPath(HandAndHearth.MOD_ID, "block/template_stack_" + n);
            generator.blockModel(layers(n), m -> {
                m.parent(template);
                m.texture("top", textures.getOrDefault("top", textures.getOrDefault("up", baseTexture)));
                m.texture("side", textures.getOrDefault("side", textures.getOrDefault("north", baseTexture)));
            });
        }
    }

    @Override
    protected String face(final Direction side) {
        return textures.getOrDefault(side.getAxis().isVertical() ? "top" : "side", baseTexture);
    }

    private ResourceLocation layers(final int n) {
        return id.withSuffix("_" + n);
    }
}
