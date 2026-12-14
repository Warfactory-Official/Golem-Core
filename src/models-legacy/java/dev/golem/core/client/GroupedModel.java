package dev.golem.core.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import dev.golem.core.Ids;
import dev.golem.core.render.gem.Geometry;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;

final class GroupedModel implements UnbakedModel {
    private final BlockModel base;
    private final ResourceLocation loaderId;
    private final GroupedModelJson.Spec spec;
    private final float offsetX;
    private final float offsetY;
    private final float offsetZ;

    GroupedModel(ResourceLocation loaderId, JsonObject json, JsonDeserializationContext context) {
        spec = GroupedModelJson.read(json);
        var inherited = json.deepCopy();
        GroupedModelJson.OWN_KEYS.forEach(inherited::remove);
        base = context.deserialize(inherited, BlockModel.class);
        this.loaderId = loaderId;
        offsetX = 0.5F + number(json, "offset_x");
        offsetY = number(json, "offset_y");
        offsetZ = 0.5F + number(json, "offset_z");
    }

    private static float number(JsonObject json, String name) {
        return json.has(name) ? json.get(name).getAsFloat() : 0F;
    }

    private GroupedModel(GroupedModel model, BlockModel owner) {
        base = owner;
        loaderId = model.loaderId;
        spec = model.spec;
        offsetX = model.offsetX;
        offsetY = model.offsetY;
        offsetZ = model.offsetZ;
    }

    GroupedModel withBase(BlockModel owner) {
        return new GroupedModel(this, owner);
    }

    GroupedModelJson.Spec spec() { return spec; }
    float offsetX() { return offsetX; }
    float offsetY() { return offsetY; }
    float offsetZ() { return offsetZ; }

    Geometry parts(String model, List<String> parts) {
        return UnbakedModels.parts(loaderId, Ids.parse(model), parts);
    }

    BakedModel bakeWith(BlockModel owner, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                        ModelState state) {
        var overrides = owner.getOverrides().isEmpty() ? ItemOverrides.EMPTY
                : new ItemOverrides(baker, owner, owner.getOverrides());
        var builder = new SimpleBakedModel.Builder(owner, overrides, true)
                .particle(sprites.apply(owner.getMaterial("particle")));
        for (var quad : GroupedBaker.bake(this, owner.name, state, slot -> sprites.apply(owner.getMaterial(slot)))) {
            builder.addUnculledFace(quad);
        }
        //? if fabric {
        /*if (!spec.options().emissive().isEmpty()) return UnbakedModelBindings.emissive(builder.build());
        *///?}
        return builder.build();
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return base.getDependencies();
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
        base.resolveParents(resolver);
    }

    //? if >=1.21.1 {
    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        return bakeWith(base, baker, sprites, state);
    }
    //?} else {
    /*@Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state,
                           ResourceLocation location) {
        return bakeWith(base, baker, sprites, state);
    }
    *///?}
}
