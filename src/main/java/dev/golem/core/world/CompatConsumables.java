package dev.golem.core.world;

import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;

/** Builds edible item properties across the component and pre-component food APIs. */
public final class CompatConsumables {

    private CompatConsumables() {}

    public static Item.Properties food(Item.Properties properties, int nutrition, float saturation,
                                        List<MobEffectInstance> effects) {
        return food(properties, nutrition, saturation, effects, false, -1.0F);
    }

    /** Builds food that can be consumed without a full hunger bar. */
    public static Item.Properties foodAlwaysEdible(Item.Properties properties, int nutrition, float saturation,
                                                    List<MobEffectInstance> effects) {
        return food(properties, nutrition, saturation, effects, true, -1.0F);
    }

    /**
     * As {@link #foodAlwaysEdible(Item.Properties, int, float, List)}, taking {@code consumeSeconds} to eat it
     * (vanilla's default is 1.6). 1.20.1 foods are fixed at 1.6 s, or 0.8 s when fast; an item there overrides
     * {@link CompatItem#compatUseDuration} instead.
     */
    public static Item.Properties foodAlwaysEdible(Item.Properties properties, int nutrition, float saturation,
                                                    List<MobEffectInstance> effects, float consumeSeconds) {
        return food(properties, nutrition, saturation, effects, true, consumeSeconds);
    }

    private static Item.Properties food(Item.Properties properties, int nutrition, float saturation,
                                        List<MobEffectInstance> effects, boolean alwaysEdible,
                                        float consumeSeconds) {
        //? if >=1.21.2 {
        net.minecraft.world.item.component.Consumable.Builder consumable =
                net.minecraft.world.item.component.Consumables.defaultFood();
        if (consumeSeconds >= 0.0F) consumable.consumeSeconds(consumeSeconds);
        if (!effects.isEmpty()) {
            consumable.onConsume(new net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect(effects));
        }
        return properties.food(ItemStacks.food(nutrition, saturation, alwaysEdible), consumable.build());
        //?} else if >=1.20.5 {
        /*net.minecraft.world.food.FoodProperties.Builder food =
                new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition);
        food.saturationModifier(saturation);
        //? if >=1.21.1 {
        if (alwaysEdible) food.alwaysEdible();
        //?} else {
        /^if (alwaysEdible) food.alwaysEat();
        ^///?}
        effects.forEach(effect -> food.effect(effect, 1.0F));
        net.minecraft.world.food.FoodProperties built = food.build();
        //? if >=1.21 {
        if (consumeSeconds >= 0.0F) {
            built = new net.minecraft.world.food.FoodProperties(built.nutrition(), built.saturation(),
                    built.canAlwaysEat(), consumeSeconds, built.usingConvertsTo(), built.effects());
        }
        //?}
        return properties.food(built);
        *///?} else {
        /*net.minecraft.world.food.FoodProperties.Builder food =
                new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition)
                        .saturationMod(saturation);
        if (alwaysEdible) food.alwaysEat();
        effects.forEach(effect -> food.effect(effect, 1.0F));
        return properties.food(food.build());
        *///?}
    }

    /** The 26.1 use-time remainder path; older targets use the item's finish hook instead. */
    public static Item.Properties usingConvertsTo(Item.Properties properties, Item remainder) {
        //? if >=1.21.11 {
        return properties.usingConvertsTo(remainder);
        //?} else {
        /*return properties;
        *///?}
    }

    /** A drinkable item: 26.1's default drink consumable. Older targets drink through the item's own use hook. */
    public static Item.Properties drink(Item.Properties properties) {
        //? if >=1.21.2 {
        return properties.component(net.minecraft.core.component.DataComponents.CONSUMABLE,
                net.minecraft.world.item.component.Consumables.DEFAULT_DRINK);
        //?} else {
        /*return properties;
        *///?}
    }
}
