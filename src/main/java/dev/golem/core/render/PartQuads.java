package dev.golem.core.render;

//? if >=1.21.11 {
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * The quads a block model part draws, as vanilla quads, whatever the part keeps them as. On Fabric a part may keep a
 * renderer mesh (a {@code MeshQuadCollection}, {@code MeshBakedGeometry} before 26.1, or its own {@code emitQuads})
 * whose {@code getQuads} lists are empty; such a part is emitted into a mesh and every quad converted, its sprite found
 * by the atlas's sprite finder. The converted quads keep position, UVs, sprite, tint index, shading and emission, but
 * not vertex colours or normals.
 */
final class PartQuads {

    private static final Direction[] CULL_FACES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST, null};

    private PartQuads() {}

    /** The quads {@code part} draws culled by {@code cull}, or never culled for null. */
    static List<BakedQuad> quads(
            //? if >=26.1 {
            net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
            //?} else {
            /*net.minecraft.client.renderer.block.model.BlockModelPart
            *///?}
            part, @Nullable Direction cull) {
        //? if fabric {
        /*if (!vanilla(part)) {
            List<BakedQuad> quads = new java.util.ArrayList<>();
            forEach(part, (face, quad) -> {
                if (face == cull) quads.add(quad);
            });
            return quads;
        }
        *///?}
        return part.getQuads(cull);
    }

    /** Every quad {@code part} draws, with the face that culls it, null for none. */
    static void forEach(
            //? if >=26.1 {
            net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
            //?} else {
            /*net.minecraft.client.renderer.block.model.BlockModelPart
            *///?}
            part, BiConsumer<@Nullable Direction, BakedQuad> out) {
        //? if fabric {
        /*if (!vanilla(part)) {
            //? if >=26.1 {
            var mesh = net.fabricmc.fabric.api.client.renderer.v1.Renderer.get().mutableMesh();
            //?} else {
            /^var mesh = net.fabricmc.fabric.api.renderer.v1.Renderer.get().mutableMesh();
            ^///?}
            part.emitQuads(mesh.emitter(), face -> false);
            var atlases = net.minecraft.client.Minecraft.getInstance().getAtlasManager();
            mesh.forEach(quad -> out.accept(quad.cullFace(), quad.toBakedQuad(
                    //? if >=26.1 {
                    atlases.getAtlasOrThrow(quad.atlas().getId()).spriteFinder().find(quad))));
                    //?} else {
                    /^atlases.getAtlasOrThrow(quad.atlas().getTextureId()).spriteFinder().find(quad))));
                    ^///?}
            return;
        }
        *///?}
        for (Direction cull : CULL_FACES) for (BakedQuad quad : part.getQuads(cull)) out.accept(cull, quad);
    }

    //? if fabric {
    /*// A part whose getQuads lists are all it draws: a plain model's, with no mesh behind it.
    //? if >=26.1 {
    private static boolean vanilla(net.minecraft.client.renderer.block.dispatch.BlockStateModelPart part) {
        return part instanceof net.minecraft.client.resources.model.SimpleModelWrapper simple
                && !(simple.quads() instanceof net.fabricmc.fabric.api.client.renderer.v1.model.MeshQuadCollection);
    }
    //?} else {
    /^private static boolean vanilla(net.minecraft.client.renderer.block.model.BlockModelPart part) {
        return part instanceof net.minecraft.client.renderer.block.model.SimpleModelWrapper simple
                && !(simple.quads() instanceof net.fabricmc.fabric.api.renderer.v1.model.MeshBakedGeometry);
    }
    ^///?}
    *///?}
}
//?}
