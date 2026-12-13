package dev.golem.core.render.living;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;

/**
 * Vanilla's zombie renderer (baby model, freeze and conversion shake, armour) with its own skin. The texture lookup
 * takes the render state from 1.21.2 and the entity before it.
 */
public class CompatZombieRenderer extends ZombieRenderer {
    //? if >=1.21.11 {
    private final net.minecraft.resources.Identifier texture;
    //?} else {
    /*private final net.minecraft.resources.ResourceLocation texture;
    *///?}

    public CompatZombieRenderer(EntityRendererProvider.Context context,
                                //? if >=1.21.11 {
                                net.minecraft.resources.Identifier texture
                                //?} else {
                                /*net.minecraft.resources.ResourceLocation texture
                                *///?}
    ) {
        super(context);
        this.texture = texture;
    }

    //? if >=1.21.11 {
    @Override
    public net.minecraft.resources.Identifier getTextureLocation(
            net.minecraft.client.renderer.entity.state.ZombieRenderState state) {
        return texture;
    }
    //?} else {
    /*@Override
    public net.minecraft.resources.ResourceLocation getTextureLocation(net.minecraft.world.entity.monster.Zombie zombie) {
        return texture;
    }
    *///?}
}
