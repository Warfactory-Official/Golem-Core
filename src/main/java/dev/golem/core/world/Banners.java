package dev.golem.core.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The pattern layers and base colour of a shield stack. 1.20.5 moved them into data components
 * ({@code BANNER_PATTERNS}, {@code BASE_COLOR}); 1.20.1 keeps them in the {@code BlockEntityTag} compound.
 */
public final class Banners {

    private Banners() {}

    /** One pattern layer: the pattern's asset id (a texture path stem under {@code entity/shield}) and its dye. */
    public record Layer(
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier
            //?} else {
            /*net.minecraft.resources.ResourceLocation
            *///?}
            asset, DyeColor color) {}

    /** The pattern layers over the base, in draw order. */
    public static List<Layer> layers(ItemStack stack) {
        List<Layer> layers = new ArrayList<>();
        //? if >=1.20.5 {
        for (var pattern : stack.getOrDefault(net.minecraft.core.component.DataComponents.BANNER_PATTERNS,
                net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY).layers()) {
            layers.add(new Layer(pattern.pattern().value().assetId(), pattern.color()));
        }
        //?} else {
        /*var patterns = net.minecraft.world.level.block.entity.BannerBlockEntity.createPatterns(DyeColor.WHITE,
                net.minecraft.world.level.block.entity.BannerBlockEntity.getItemPatterns(stack));
        // the first entry is the base layer createPatterns prepends
        for (var pattern : patterns.subList(Math.min(1, patterns.size()), patterns.size())) {
            layers.add(new Layer(pattern.getFirst().unwrapKey().orElseThrow().location(), pattern.getSecond()));
        }
        *///?}
        return layers;
    }

    /** The base colour, or null when the stack has none. */
    public static @Nullable DyeColor baseColor(ItemStack stack) {
        //? if >=1.20.5 {
        return stack.get(net.minecraft.core.component.DataComponents.BASE_COLOR);
        //?} else {
        /*var tag = net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        return tag == null || !tag.contains("Base") ? null : DyeColor.byId(tag.getInt("Base"));
        *///?}
    }
}
