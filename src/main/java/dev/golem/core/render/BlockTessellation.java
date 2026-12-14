package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
//? if >=26.1 {
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.world.level.CardinalLighting;
//?} else {
/*import net.minecraft.world.level.BlockAndTintGetter;
*///?}
//? if fabric && >=26.1 {
/*import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
*///?}

/**
 * One block model tessellated for baking geometry, not for a frame. On Fabric it goes through the renderer API: a
 * direct vanilla call would miss contextual meshes.
 */
public final class BlockTessellation {

    private BlockTessellation() {}

    /**
     * Tessellates {@code state}'s model as if placed at {@code pos} in {@code view}, in block-local units.
     * {@code emission} receives each quad's block-light emission (0..15) before its vertices, from 26.1 only.
     */
    public static void tessellate(View view, BlockPos pos, BlockState state, CompatVertexConsumer out,
                                  IntConsumer emission) {
        var minecraft = Minecraft.getInstance();
        boolean ambient = minecraft.options.ambientOcclusion().get();
        //? if fabric && >=26.1 {
        /*var model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        //? if >=26.4 {
        /^var identity = new PoseStack().last();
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
        /*var pose = new PoseStack();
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
            // TODO(render): quad light emission below 26.1 (BakedQuad carries none; Forge bakes it into the lighter)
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
