package dev.golem.core.client;

import dev.golem.core.fluid.FluidForms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * How a fluid looks in a GUI with no world around it: still sprite, ARGB tint and name, from vanilla's fluid models
 * from 26.1, client fluid extensions or Fabric's render handlers before. Water is {@link #WATER} everywhere; Fabric
 * 26.x has no biome-free water tint. Client only, after the first resource load.
 */
public final class FluidSprites {

    public static final int WATER = 0xFF3F76E4;
    private static final int WHITE = 0xFFFFFFFF;

    private FluidSprites() {}

    public static TextureAtlasSprite still(Fluid fluid) {
        //? if >=26.1 {
        return model(fluid).stillMaterial().sprite();
        //?} else {
        /*//? if fabric {
        /^net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler handler =
                net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.get(fluid);
        if (handler == null) handler = net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.get(Fluids.WATER);
        return handler.getFluidSprites(null, null, fluid.defaultFluidState())[0];
        ^///?} elif neoforge {
        return dev.golem.core.render.Sprites.sprite(dev.golem.core.render.Sprites.Atlas.BLOCKS,
                net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getStillTexture());
        //?} else {
        /^return dev.golem.core.render.Sprites.sprite(dev.golem.core.render.Sprites.Atlas.BLOCKS,
                net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getStillTexture());
        ^///?}
        *///?}
    }

    /** ARGB, opaque unless the fluid's own tint says otherwise. */
    public static int tint(Fluid fluid) {
        if (FluidForms.isVanillaWater(fluid)) return WATER;
        int color;
        //? if >=26.1 {
        //? if neoforge {
        net.neoforged.neoforge.client.fluid.FluidTintSource source = model(fluid).fluidTintSource();
        color = source == null ? WHITE : source.color(fluid.defaultFluidState());
        //?} else {
        /*net.minecraft.client.color.block.BlockTintSource source = model(fluid).tintSource();
        color = source == null ? WHITE : source.color(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        *///?}
        //?} else {
        /*//? if fabric {
        /^net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler handler =
                net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry.INSTANCE.get(fluid);
        color = handler == null ? WHITE : handler.getFluidColor(null, null, fluid.defaultFluidState());
        ^///?} elif neoforge {
        color = net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getTintColor();
        //?} else {
        /^color = net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getTintColor();
        ^///?}
        *///?}
        return (color >>> 24) == 0 ? color | 0xFF000000 : color;
    }

    public static Component name(Fluid fluid) {
        //? if fabric {
        /*return net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes.getName(
                net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant.of(fluid));
        *///?} elif neoforge && >=26.4 {
        /*return fluid.getDescription();
        *///?} else {
        return fluid.getFluidType().getDescription();
        //?}
    }

    //? if >=26.1 {
    private static net.minecraft.client.renderer.block.FluidModel model(Fluid fluid) {
        return net.minecraft.client.Minecraft.getInstance().getModelManager().getFluidStateModelSet()
                .get(fluid.defaultFluidState());
    }
    //?}
}
