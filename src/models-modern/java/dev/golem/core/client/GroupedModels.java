package dev.golem.core.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
//? if >=26.1 {
import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.client.resources.model.sprite.Material;
//?}
import dev.golem.core.Ids;
import dev.golem.core.render.gem.Geometry;
import dev.golem.core.render.gem.GeometryFaces;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.UnbakedModel;
//? if >=26.1 {
import net.minecraft.client.resources.model.cuboid.CuboidModel;
//?}
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

final class GroupedModels {
    private static final int WHITE = GroupedModelJson.WHITE;
    private static final int BLACK = 0xFF000000;
    private static final int FULL_BRIGHT = 15;
    private static final int[] FRONT = {0, 1, 2, 3};
    /** A double-sided part's reversed copy, wound the other way as ntm-next's {@code double_sided} baked it. */
    private static final int[] BACK = {2, 1, 0, 3};

    /**
     * The meshes each bake has loaded, by the baker running it. The baker's own shared-operation cache cannot hold
     * them: a block state model bakes inside that cache's {@code computeIfAbsent}, so computing a mesh there from a
     * geometry bake re-enters the same {@code ConcurrentHashMap} on one thread, which throws "Recursive update" once
     * the mesh lands in the reserved bin or its insert resizes the table.
     */
    private static final Map<ModelBaker, Map<MeshKey, Geometry.Groups>> MESHES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private GroupedModels() {}

    static UnbakedModel read(Identifier registration, Function<Identifier, Geometry.Groups> loader,
                             JsonObject json, JsonDeserializationContext context) {
        var spec = GroupedModelJson.read(json);
        var inherited = json.deepCopy();
        GroupedModelJson.OWN_KEYS.forEach(inherited::remove);
        var base = context.<UnbakedModel>deserialize(inherited, UnbakedModel.class);
        var meshes = new LinkedHashMap<String, MeshKey>();
        for (var group : spec.groups()) {
            meshes.computeIfAbsent(group.model(), model -> new MeshKey(registration, Ids.parse(model), loader));
        }
        // Group positions are centered on X/Z; offset_y supplies the authored vertical origin.
        var offset = new Vector3f(0.5F + number(json, "offset_x"), number(json, "offset_y"),
                0.5F + number(json, "offset_z"));
        var geometry = new GroupsGeometry(Map.copyOf(meshes), spec, offset);
        //? if >=26.1 {
        return new CuboidModel(geometry, base.guiLight(), base.ambientOcclusion(), base.transforms(),
                base.textureSlots(), base.parent());
        //?} elif neoforge {
        /*var block = (net.minecraft.client.renderer.block.model.BlockModel) base;
        return new net.minecraft.client.renderer.block.model.BlockModel(geometry, base.guiLight(), base.ambientOcclusion(), base.transforms(),
                base.textureSlots(), base.parent(), block.rootTransform(), renderTypes(spec, block.renderTypeGroup()),
                block.partVisibility());
        *///?} else {
        /*return new net.minecraft.client.renderer.block.model.BlockModel(geometry, base.guiLight(), base.ambientOcclusion(), base.transforms(),
                base.textureSlots(), base.parent());
        *///?}
    }

    //? if neoforge && <26.1 {
    /*/^*
     * The model's render type: NeoForge before 26.1 has no per-face transparency, so a translucent model is translucent
     * throughout, and an overlay's transparent texels need cutout unless the model states its own render type.
     ^/
    private static net.neoforged.neoforge.client.RenderTypeGroup renderTypes(GroupedModelJson.Spec spec,
                                                                             net.neoforged.neoforge.client.RenderTypeGroup authored) {
        if (spec.options().translucent()) return net.neoforged.neoforge.client.NamedRenderTypeManager.get(Ids.minecraft("translucent"));
        if (!authored.isEmpty() || spec.overlay() == null) return authored;
        return net.neoforged.neoforge.client.NamedRenderTypeManager.get(Ids.minecraft("cutout"));
    }
    *///?}

    private static float number(JsonObject json, String field) {
        return json.has(field) ? json.get(field).getAsFloat() : 0F;
    }

    record MeshKey(Identifier registration, Identifier source, Function<Identifier, Geometry.Groups> loader) {}

    /** {@code key}'s mesh, loaded once per bake. */
    static Geometry.Groups mesh(ModelBaker baker, MeshKey key) {
        return MESHES.computeIfAbsent(baker, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(key, ignored -> key.loader().apply(key.source()));
    }

    /**
     * How one face is drawn: its sprite and material, vertex colour and the share of the sprite its art fills. Before
     * 26.1 Fabric states the face's transparency as the chunk layer of its mesh quad, null for the block's own.
     */
    private record Look(TextureAtlasSprite sprite,
                        //? if >=26.1 {
                        BakedQuad.MaterialInfo info,
                        //?} else {
                        /*int tint, boolean shade,
                        //? if fabric {
                        /^net.minecraft.client.renderer.chunk.@org.jspecify.annotations.Nullable ChunkSectionLayer layer,
                        ^///?}
                        *///?}
                        int color, boolean emissive,
                        float uScale, float vScale) {}

    /** A baked face with the vertex normals and look it was baked with, which Fabric's mesh carries apart from the quad. */
    private record Baked(BakedQuad quad, Vector3f[] normals, Look look) {}

    private record GroupsGeometry(Map<String, MeshKey> meshes, GroupedModelJson.Spec spec, Vector3f offset)
            implements UnbakedGeometry {
        @Override
        public QuadCollection bake(TextureSlots textures, ModelBaker baker, ModelState state, ModelDebugName name) {
            var options = spec.options();
            var output = new Output();
            Look overlay = null;
            if (spec.overlay() != null) {
                //? if >=26.1 {
                var material = baker.materials().resolveSlot(textures, spec.overlay(), name);
                //?} else {
                /*var material = baker.sprites().resolveSlot(textures, spec.overlay(), name);
                *///?}
                float[] scale = scale(spec.overlay());
                overlay = look(baker, material, true, false, false, spec.overlayTint(), WHITE, false, scale);
            }
            for (var group : spec.groups()) {
                var mesh = mesh(baker, meshes.get(group.model()));
                //? if >=26.1 {
                var material = baker.materials().resolveSlot(textures, group.slot(), name);
                //?} else {
                /*var material = baker.sprites().resolveSlot(textures, group.slot(), name);
                *///?}
                float[] scale = scale(group.slot());
                for (var part : group.parts()) {
                    var blackout = options.blackout().contains(part);
                    var emissive = options.emissive().contains(part);
                    var look = look(baker, material, false, blackout, options.translucent(), -1,
                            blackout ? BLACK : group.color(), emissive, scale);
                    var twoSided = options.doubleSided().contains(part);
                    Look over = overlay;
                    Consumer<float[]> bake = face -> {
                        output.add(quad(face, FRONT, look, baker, state, name, true));
                        if (twoSided) output.add(quad(face, BACK, look, baker, state, name, true));
                        if (over != null) output.add(quad(face, FRONT, over, baker, state, name, true));
                    };
                    var tiled = options.tiled().contains(part);
                    for (var face : GeometryFaces.faces(mesh.parts(part))) {
                        if (group.matrix() != null) face = GroupedFaces.transformed(face, group.matrix());
                        if (!group.smooth()) face = GroupedFaces.flat(face);
                        if (tiled) GeometryFaces.tile(face, bake);
                        else bake.accept(face);
                    }
                }
            }
            for (var box : spec.boxes()) {
                for (var entry : box.faces().entrySet()) {
                    //? if >=26.1 {
                    var material = baker.materials().resolveSlot(textures, entry.getValue(), name);
                    //?} else {
                    /*var material = baker.sprites().resolveSlot(textures, entry.getValue(), name);
                    *///?}
                    float[] scale = scale(entry.getValue());
                    var look = look(baker, material, false, false, false, -1, box.color(), false, scale);
                    // Boxes are authored in block space, outside the mesh offset.
                    float[] face = GroupedFaces.boxFace(box.from(), box.to(), entry.getKey(), box.uvs().get(entry.getKey()));
                    output.add(quad(face, FRONT, look, baker, state, name, false));
                }
            }
            return output.build();
        }

        private Look look(ModelBaker baker,
                          //? if >=26.1 {
                          Material.Baked material,
                          //?} else {
                          /*TextureAtlasSprite sprite,
                          *///?}
                          boolean overlay, boolean blackout, boolean translucent, int tint, int color,
                          boolean emissive, float[] scale) {
            boolean shade = spec.options().shade();
            //? if >=26.1 {
            var sprite = material.sprite();
            var transparency = overlay ? Transparency.TRANSPARENT : blackout ? Transparency.NONE
                    : translucent ? Transparency.TRANSLUCENT : sprite.transparency();
            var info = baker.interner().materialInfo(BakedQuad.MaterialInfo.of(material, transparency, tint,
                    //? if >=26.3 {
                    /*shade ? null : Direction.UP,
                    *///?} else {
                    shade,
                    //?}
                    emissive ? FULL_BRIGHT : 0));
            return new Look(sprite, info, color, emissive, scale[0], scale[1]);
            //?} else {
            /*//? if fabric {
            /^var layer = overlay ? net.minecraft.client.renderer.chunk.ChunkSectionLayer.CUTOUT
                    : blackout ? net.minecraft.client.renderer.chunk.ChunkSectionLayer.SOLID
                    : translucent ? net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT : null;
            return new Look(sprite, tint, shade, layer, color, emissive, scale[0], scale[1]);
            ^///?} else {
            return new Look(sprite, tint, shade, color, emissive, scale[0], scale[1]);
            //?}
            *///?}
        }

        private float[] scale(String slot) {
            return spec.uvScales().getOrDefault(slot, new float[]{1F, 1F});
        }

        /** One face, four corners in a row, with its corners taken in {@code order}; {@code offset}: a mesh face. */
        private Baked quad(float[] face, int[] order, Look look, ModelBaker baker, ModelState state,
                               ModelDebugName name, boolean offset) {
            var rotation = state.transformation().getMatrix();
            var normals = rotation.normal(new Matrix3f());
            var positions = new Vector3f[4];
            var vertexNormals = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                positions[i] = position(face, order[i], offset ? this.offset : BLOCK, rotation);
                vertexNormals[i] = normal(face, order[i], normals);
            }
            var normal = new Vector3f(positions[1]).sub(positions[0]).cross(new Vector3f(positions[2]).sub(positions[0]));
            var direction = Direction.getApproximateNearest(normal.x, normal.y, normal.z);
            if (!state.faceTransformation(direction).equals(ModelState.NO_TRANSFORM)) {
                throw new IllegalArgumentException("Group UV locking requires an explicit authored UV policy: " + name.debugName());
            }
            long[] uvs = new long[4];
            for (int i = 0; i < 4; i++) uvs[i] = uv(face, order[i], look);
            //? if <26.1 {
            /*var interner = baker.parts();
            //? if neoforge {
            var quad = new BakedQuad(interner.vector(positions[0]), interner.vector(positions[1]),
                    interner.vector(positions[2]), interner.vector(positions[3]), uvs[0], uvs[1], uvs[2], uvs[3],
                    look.tint(), direction, look.sprite(), look.shade(), look.emissive() ? FULL_BRIGHT : 0,
                    net.neoforged.neoforge.client.model.quad.BakedNormals.of(
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[0]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[1]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[2]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[3])),
                    net.neoforged.neoforge.client.model.quad.BakedColors.of(look.color()), true);
            //?} else {
            /^var quad = new BakedQuad(interner.vector(positions[0]), interner.vector(positions[1]),
                    interner.vector(positions[2]), interner.vector(positions[3]), uvs[0], uvs[1], uvs[2], uvs[3],
                    look.tint(), direction, look.sprite(), look.shade(), look.emissive() ? FULL_BRIGHT : 0);
            ^///?}
            *///?} else {
            var interner = baker.interner();
            //? if neoforge {
            var quad = new BakedQuad(interner.vector(positions[0]), interner.vector(positions[1]),
                    interner.vector(positions[2]), interner.vector(positions[3]), uvs[0], uvs[1], uvs[2], uvs[3],
                    direction, look.info(), net.neoforged.neoforge.client.model.quad.BakedNormals.of(
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[0]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[1]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[2]),
                            net.neoforged.neoforge.client.model.quad.BakedNormals.pack(vertexNormals[3])),
                    net.neoforged.neoforge.client.model.quad.BakedColors.of(look.color()));
            //?} else {
            /*var quad = new BakedQuad(interner.vector(positions[0]), interner.vector(positions[1]),
                    interner.vector(positions[2]), interner.vector(positions[3]), uvs[0], uvs[1], uvs[2], uvs[3],
                    direction, look.info());
            *///?}
            //?}
            return new Baked(quad, vertexNormals, look);
        }
    }

    private static final Vector3f BLOCK = new Vector3f(0F, 0F, 0F);

    private static Vector3f position(float[] face, int corner, Vector3f offset, Matrix4fc rotation) {
        var at = corner * Geometry.FLOATS_PER_VERTEX;
        var result = new Vector3f(face[at], face[at + 1], face[at + 2]).add(offset).sub(0.5F, 0.5F, 0.5F);
        rotation.transformPosition(result);
        return result.add(0.5F, 0.5F, 0.5F);
    }

    private static Vector3f normal(float[] face, int corner, Matrix3f normals) {
        var at = corner * Geometry.FLOATS_PER_VERTEX;
        var result = normals.transform(new Vector3f(face[at + 5], face[at + 6], face[at + 7]));
        return result.lengthSquared() > 0F ? result.normalize() : result;
    }

    private static long uv(float[] face, int corner, Look look) {
        float u = GeometryFaces.uv(face, corner, 0, look.sprite().contents().width(), look.uScale());
        float v = GeometryFaces.uv(face, corner, 1, look.sprite().contents().height(), look.vScale());
        var sprite = look.sprite();
        return UVPair.pack(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u,
                sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
    }

    /**
     * The baked faces. NeoForge carries a face's colour and normals on the quad; on Fabric only a renderer mesh carries
     * them, so the faces bake into one, as ntm-next's Fabric half did.
     */
    private static final class Output {
        private final List<Baked> faces = new ArrayList<>();

        void add(Baked face) {
            faces.add(face);
        }

        QuadCollection build() {
            //? if fabric {
            /*//? if >=26.1 {
            var mesh = net.fabricmc.fabric.api.client.renderer.v1.Renderer.get().mutableMesh();
            //?} else {
            /^var mesh = net.fabricmc.fabric.api.renderer.v1.Renderer.get().mutableMesh();
            ^///?}
            var emitter = mesh.emitter();
            for (var face : faces) {
                emitter.fromBakedQuad(face.quad());
                for (int i = 0; i < 4; i++) emitter.normal(i, face.normals()[i]);
                int color = face.look().color();
                if (color != WHITE) emitter.color(color, color, color, color);
                if (face.look().emissive()) emitter.emissive(true);
                //? if <26.1 {
                /^emitter.renderLayer(face.look().layer());
                ^///?}
                emitter.emit();
            }
            //? if >=26.1 {
            return new net.fabricmc.fabric.api.client.renderer.v1.model.MeshQuadCollection(mesh.immutableCopy());
            //?} else {
            /^return new net.fabricmc.fabric.api.renderer.v1.model.MeshBakedGeometry(mesh.immutableCopy());
            ^///?}
            *///?} else {
            var builder = new QuadCollection.Builder();
            for (var face : faces) builder.addUnculledFace(face.quad());
            return builder.build();
            //?}
        }
    }
}
