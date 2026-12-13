package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
import java.util.List;
import java.util.Map;
*///?}

/**
 * Draws baked {@link ModelPart} trees through a {@link SubmitSink}.
 *
 * <p>A part renders against a {@code PoseStack}, but a sink's geometry callback hands back only the
 * one {@code Pose} it was submitted under. Rebuilding a single-entry stack from that pose is the
 * bridge, and it is the same on every node. The part API itself has not moved since 1.17, apart from
 * the tint: 1.21 takes one ARGB int where 1.20.1 takes four floats, and 1.21.11 additionally exposes a
 * cube's polygons, below which the cube's quads can only be observed by rendering it.
 */
public final class ModelParts {

    private ModelParts() {}

    /** Bakes a layer definition straight into its root part, for models no layer registry needs to know. */
    public static ModelPart bake(LayerDefinition definition) {
        return definition.bakeRoot();
    }

    /** Renders {@code part} at {@code pose} into an already-acquired buffer. */
    public static void render(PoseStack.Pose pose, ModelPart part, VertexConsumer buffer, int light, int overlay) {
        part.render(Poses.copyOf(pose), buffer, light, overlay);
    }

    /** Submits {@code part} as custom geometry drawn with {@code type}. */
    public static void submit(SubmitSink sink, PoseStack poseStack, RenderType type, ModelPart part, int light,
                              int overlay) {
        sink.submitCustomGeometry(poseStack, type, (pose, buffer) -> render(pose, part, buffer, light, overlay));
    }

    /** Renders {@code part} at {@code pose} tinted by {@code argb}. */
    public static void render(PoseStack.Pose pose, ModelPart part, VertexConsumer buffer, int light, int overlay,
                              int argb) {
        PoseStack local = new PoseStack();
        local.last().pose().set(pose.pose());
        local.last().normal().set(pose.normal());
        //? if >=1.21 {
        part.render(local, buffer, light, overlay, argb);
        //?} else {
        /*part.render(local, buffer, light, overlay, (argb >> 16 & 0xFF) / 255F, (argb >> 8 & 0xFF) / 255F,
                (argb & 0xFF) / 255F, (argb >>> 24) / 255F);
        *///?}
    }

    /** Receives a cube's quads: one {@link #normal} per face, then its four {@link #vertex} calls. */
    public interface QuadSink {
        void normal(float x, float y, float z);

        /** A corner in block units (pixels / 16) with the cube's own UVs. */
        void vertex(float x, float y, float z, float u, float v);
    }

    /** Feeds {@code cube}'s faces, unposed, to {@code sink}. */
    public static void cubeQuads(ModelPart.Cube cube, QuadSink sink) {
        //? if >=1.21.11 {
        for (var polygon : cube.polygons) {
            sink.normal(polygon.normal().x(), polygon.normal().y(), polygon.normal().z());
            for (var vertex : polygon.vertices())
                sink.vertex(vertex.x() / 16, vertex.y() / 16, vertex.z() / 16, vertex.u(), vertex.v());
        }
        //?} else {
        /*var recorder = new QuadRecorder(sink);
        new ModelPart(List.of(cube), Map.of()).render(new PoseStack(), recorder, 0, 0);
        *///?}
    }

    //? if <1.21.11 {
    /*private static final class QuadRecorder extends CompatVertexConsumer {
        private final QuadSink sink;
        private int count;

        private QuadRecorder(QuadSink sink) {
            this.sink = sink;
        }

        @Override
        protected void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
            if (count++ % 4 == 0) sink.normal(nx, ny, nz);
            sink.vertex(x, y, z, u, v);
        }
    }
    *///?}
}
