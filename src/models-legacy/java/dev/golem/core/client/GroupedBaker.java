package dev.golem.core.client;

import dev.golem.core.render.gem.Geometry;
import dev.golem.core.render.gem.GeometryFaces;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

final class GroupedBaker {
    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;
    private static final int WHITE = GroupedModelJson.WHITE;
    private static final int BLACK = 0xFF000000;
    /** The packed lightmap of full block and sky light, which the loaders keep over a darker world light. */
    private static final int FULL_BRIGHT = 0x00F000F0;
    private static final int[] FRONT = {0, 1, 2, 3};
    /** A double-sided part's reversed copy, wound the other way as ntm-next's {@code double_sided} baked it. */
    private static final int[] BACK = {2, 1, 0, 3};

    private GroupedBaker() {}

    /** How one face is drawn: sprite, tint index, vertex colour, light and the share of the sprite its art fills. */
    private record Look(TextureAtlasSprite sprite, int tintIndex, int color, boolean emissive, float uScale, float vScale) {}

    /**
     * The model's quads. Its layer is the model's own here, so {@code translucent} reaches the bindings as the render
     * type hint and blackout parts keep that layer.
     */
    static List<BakedQuad> bake(GroupedModel model, ModelState state, Function<String, TextureAtlasSprite> sprites) {
        var spec = model.spec();
        if (state.isUvLocked()) {
            throw new IllegalArgumentException("Grouped model UV locking requires an authored UV policy: "
                    + spec.groups().get(0).model());
        }
        var result = new ArrayList<BakedQuad>();
        var matrix = state.getRotation().getMatrix();
        var options = spec.options();
        boolean shade = options.shade();
        Look overlay = null;
        if (spec.overlay() != null) {
            float[] scale = scale(spec, spec.overlay());
            overlay = new Look(sprites.apply(spec.overlay()), spec.overlayTint(), WHITE, false, scale[0], scale[1]);
        }
        for (var group : spec.groups()) {
            var sprite = sprites.apply(group.slot());
            float[] scale = scale(spec, group.slot());
            for (var part : group.parts()) {
                var look = new Look(sprite, -1, options.blackout().contains(part) ? BLACK : group.color(),
                        options.emissive().contains(part), scale[0], scale[1]);
                var twoSided = options.doubleSided().contains(part);
                Look over = overlay;
                Consumer<float[]> bake = face -> {
                    result.add(quad(face, FRONT, model, matrix, look, shade, true));
                    if (twoSided) result.add(quad(face, BACK, model, matrix, look, shade, true));
                    if (over != null) result.add(quad(face, FRONT, model, matrix, over, shade, true));
                };
                var tiled = options.tiled().contains(part);
                for (var face : GeometryFaces.faces(model.parts(group.model(), List.of(part)))) {
                    if (group.matrix() != null) face = GroupedFaces.transformed(face, group.matrix());
                    if (!group.smooth()) face = GroupedFaces.flat(face);
                    if (tiled) GeometryFaces.tile(face, bake);
                    else bake.accept(face);
                }
            }
        }
        for (var box : spec.boxes()) {
            for (var entry : box.faces().entrySet()) {
                float[] scale = scale(spec, entry.getValue());
                var look = new Look(sprites.apply(entry.getValue()), -1, box.color(), false, scale[0], scale[1]);
                // Boxes are authored in block space, outside the mesh offset.
                float[] face = GroupedFaces.boxFace(box.from(), box.to(), entry.getKey(), box.uvs().get(entry.getKey()));
                result.add(quad(face, FRONT, model, matrix, look, shade, false));
            }
        }
        return result;
    }

    private static float[] scale(GroupedModelJson.Spec spec, String slot) {
        return spec.uvScales().getOrDefault(slot, new float[]{1F, 1F});
    }

    /** One face, four corners in a row, with its corners taken in {@code order}; {@code offset}: a mesh face. */
    private static BakedQuad quad(float[] face, int[] order, GroupedModel model, Matrix4fc matrix, Look look,
                                  boolean shade, boolean offset) {
        var normals = matrix.normal(new Matrix3f());
        var positions = new Vector3f[4];
        for (var i = 0; i < 4; i++) positions[i] = position(face, order[i], model, matrix, offset);
        var normal = new Vector3f(positions[1]).sub(positions[0])
                .cross(new Vector3f(positions[2]).sub(positions[0]));
        var direction = Direction.getNearest(normal.x, normal.y, normal.z);
        var packed = new int[32];
        for (var i = 0; i < 4; i++) vertex(packed, i * 8, positions[i], face, order[i], normals, look);
        return new BakedQuad(packed, look.tintIndex(), direction, look.sprite(), shade);
    }

    private static Vector3f position(float[] face, int corner, GroupedModel model, Matrix4fc matrix, boolean offset) {
        var at = corner * STRIDE;
        var target = offset ? new Vector3f(face[at] + model.offsetX() - 0.5F, face[at + 1] + model.offsetY() - 0.5F,
                face[at + 2] + model.offsetZ() - 0.5F)
                : new Vector3f(face[at] - 0.5F, face[at + 1] - 0.5F, face[at + 2] - 0.5F);
        matrix.transformPosition(target);
        return target.add(0.5F, 0.5F, 0.5F);
    }

    private static void vertex(int[] target, int out, Vector3f position, float[] face, int corner, Matrix3f normals,
                               Look look) {
        var at = corner * STRIDE;
        var sprite = look.sprite();
        var u = GeometryFaces.uv(face, corner, 0, sprite.contents().width(), look.uScale());
        var v = GeometryFaces.uv(face, corner, 1, sprite.contents().height(), look.vScale());
        var normal = normals.transform(new Vector3f(face[at + 5], face[at + 6], face[at + 7]));
        if (normal.lengthSquared() > 0F) normal.normalize();
        int color = look.color();
        target[out] = Float.floatToRawIntBits(position.x);
        target[out + 1] = Float.floatToRawIntBits(position.y);
        target[out + 2] = Float.floatToRawIntBits(position.z);
        // Vertex colour is ABGR in the baked format.
        target[out + 3] = color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16;
        target[out + 4] = Float.floatToRawIntBits(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u);
        target[out + 5] = Float.floatToRawIntBits(sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
        target[out + 6] = look.emissive() ? FULL_BRIGHT : 0;
        target[out + 7] = (Math.round(normal.x * 127) & 255) | (Math.round(normal.y * 127) & 255) << 8
                | (Math.round(normal.z * 127) & 255) << 16;
    }
}
