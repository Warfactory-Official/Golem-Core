package dev.golem.core.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block-atlas sprites a state's model shows. From 1.21.11 they are read from the state's model parts; below it
 * from the baked model's quads. Client only, after the first model load.
 */
public final class BlockSprites {

    private BlockSprites() {}

    /** The sprite the state's model uses for particles. */
    public static TextureAtlasSprite particle(BlockState state) {
        //? if >=26.1 {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).particleMaterial().sprite();
        //?} else {
        /*return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
        *///?}
    }

    /**
     * The sprite of the first quad facing {@code face}, culled quads first, else the particle sprite.
     */
    public static TextureAtlasSprite face(BlockState state, Direction face) {
        var random = RandomSource.create(0);
        //? if >=26.1 {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
        model.collectParts(random, parts);
        for (var part : parts) {
            var quads = PartQuads.quads(part, face);
            if (!quads.isEmpty()) {
                return quads.get(0).materialInfo().sprite();
            }
        }
        for (var part : parts) {
            for (var quad : PartQuads.quads(part, null)) {
                if (quad.direction() == face) {
                    return quad.materialInfo().sprite();
                }
            }
        }
        return model.particleMaterial().sprite();
        //?} elif >=1.21.11 {
        /*var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.model.BlockModelPart>();
        model.collectParts(random, parts);
        for (var part : parts) {
            var quads = PartQuads.quads(part, face);
            if (!quads.isEmpty()) {
                return quads.get(0).sprite();
            }
        }
        for (var part : parts) {
            for (var quad : PartQuads.quads(part, null)) {
                if (quad.direction() == face) {
                    return quad.sprite();
                }
            }
        }
        return model.particleIcon();
        *///?} else {
        /*var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        var culled = model.getQuads(state, face, random);
        if (!culled.isEmpty()) {
            return culled.get(0).getSprite();
        }
        for (var quad : model.getQuads(state, null, random)) {
            if (quad.getDirection() == face) {
                return quad.getSprite();
            }
        }
        return model.getParticleIcon();
        *///?}
    }
}
