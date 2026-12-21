package dev.golem.core.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

//? if >=26.1 {
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.world.level.CardinalLighting;
//?} else {
/*import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import com.mojang.blaze3d.vertex.PoseStack;
*///?}

//? if fabric && >=26.1 {
/*import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
*///?}

/**
 * One block model tessellated into a vertex consumer, for baking geometry rather than drawing a frame.
 *
 * <p>26.1 moved the block renderer to a quad-output callback with its own level interface and lighting
 * object; Fabric additionally redirects tessellation through its renderer API, so a direct vanilla call
 * would miss contextual meshes. Below 26.1 the renderer writes into a {@code VertexConsumer} against a pose
 * stack and the level supplies per-face shade. Each call builds its renderer, which is cheap next to the bake
 * it serves.
 */
public final class BlockTessellation {

    private BlockTessellation() {}

    /**
     * Tessellates {@code state}'s model as if placed at {@code pos} in {@code view}, with vertices in
     * block-local units.
     *
     * @param emission receives the block-light emission (0..15) of each quad before its vertices; never
     *                 called below 26.1, where the renderer folds any emission into the vertex light
     */
    public static void tessellate(View view, BlockPos pos, BlockState state, CompatVertexConsumer out,
                                  IntConsumer emission) {
        var minecraft = Minecraft.getInstance();
        boolean ambient = minecraft.options.ambientOcclusion().get();
        //? if fabric && >=26.1 {
        /*var model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        //? if >=26.4 {
        /^var identity = new com.mojang.blaze3d.vertex.PoseStack().last();
        ^///?}
        BlockModelLighter.enableCaching();
        try {
            var renderer = Renderer.get().altModelBlockRenderer(ambient, true, minecraft.getBlockColors());
            var emitter = Renderer.get().quadEmitter(quad -> {
                emission.accept(quad.emissive() ? 15 : 0);
                //? if >=26.4 {
                /^quad.buffer(OverlayTexture.NO_OVERLAY, identity, out);
                ^///?} else {
                quad.buffer(OverlayTexture.NO_OVERLAY, out);
                //?}
            });
            renderer.tesselateBlock(emitter, 0, 0, 0, view, pos, state, model, state.getSeed(pos));
        } finally {
            BlockModelLighter.clearCache();
        }
        *///?} elif >=26.1 {
        var model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        //? if >=26.4 {
        /*var pose = new com.mojang.blaze3d.vertex.PoseStack();
        *///?}
        BlockModelLighter.enableCaching();
        try {
            var renderer = new ModelBlockRenderer(ambient, true, minecraft.getBlockColors());
            renderer.tesselateBlock((x, y, z, quad, instance) -> {
                emission.accept(quad.materialInfo().lightEmission());
                //? if >=26.4 {
                /*pose.pushPose();
                pose.translate(x, y, z);
                out.putBakedQuad(pose.last(), quad, instance);
                pose.popPose();
                *///?} else {
                out.putBlockBakedQuad(x, y, z, quad, instance);
                //?}
            }, 0, 0, 0, view, pos, state, model, state.getSeed(pos));
        } finally {
            BlockModelLighter.clearCache();
        }
        //?} elif fabric && >=1.21.11 {
        /*var model = minecraft.getBlockRenderer().getBlockModel(state);
        ModelBlockRenderer.enableCaching();
        try {
            minecraft.getBlockRenderer().getModelRenderer().render(view, model, state, pos, new PoseStack(),
                    layer -> out, true, state.getSeed(pos), OverlayTexture.NO_OVERLAY);
        } finally {
            ModelBlockRenderer.clearCache();
        }
        *///?} elif >=1.21.11 {
        /*var model = minecraft.getBlockRenderer().getBlockModel(state);
        var random = RandomSource.create(state.getSeed(pos));
        ModelBlockRenderer.enableCaching();
        try {
            minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(view, model.collectParts(view, pos, state,
                    random), state, pos, new PoseStack(), layer -> out, true, OverlayTexture.NO_OVERLAY);
        } finally {
            ModelBlockRenderer.clearCache();
        }
        *///?} else {
        /*var model = minecraft.getBlockRenderer().getBlockModel(state);
        ModelBlockRenderer.enableCaching();
        try {
            // TODO: per-quad light emission below 1.21.11 (BakedQuad carries none; Forge bakes it into the lighter)
            minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(view, model, state, pos, new PoseStack(),
                    out, true, RandomSource.create(), state.getSeed(pos), OverlayTexture.NO_OVERLAY);
        } finally {
            ModelBlockRenderer.clearCache();
        }
        *///?}
    }

    /**
     * A {@link ClientLevel} seen through the block renderer's level interface, reporting every position
     * whose state, entity, fluid or tint the tessellation reads so a bake can be invalidated by exactly those.
     */
    public static final class View implements BlockAndTintGetter {
        private final ClientLevel level;
        private final Consumer<BlockPos> reads;

        public View(ClientLevel level, Consumer<BlockPos> reads) {
            this.level = level;
            this.reads = reads;
        }

        //? if >=26.1 {
        @Override
        public CardinalLighting cardinalLighting() {
            return level.cardinalLighting();
        }
        //?} else {
        /*@Override
        public float getShade(Direction direction, boolean shade) {
            return level.getShade(direction, shade);
        }
        *///?}

        //? if >=1.21.11 {
        @Override
        public int getMinY() {
            return level.getMinY();
        }
        //?} else {
        /*@Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
        *///?}

        @Override
        public LevelLightEngine getLightEngine() {
            return level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            reads.accept(pos);
            return level.getBlockTint(pos, resolver);
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            reads.accept(pos);
            return level.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            reads.accept(pos);
            return level.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            reads.accept(pos);
            return level.getFluidState(pos);
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }
    }
}
