package dev.golem.core.world;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;

/**
 * A shield with one tooltip override and one repair declaration for every supported Minecraft version.
 *
 * <p>From 1.21.11 a shield is described by components ({@code repairable}, an off-hand {@code equippable},
 * {@code blocks_attacks}, {@code break_sound}); {@link #properties} sets them. Below it {@link ShieldItem}
 * already blocks, equips and breaks like vanilla's, and repair is the {@code isValidRepairItem} override this
 * class answers from the same tag.
 */
public class CompatShieldItem extends ShieldItem {

    //? if <1.21.11 {
    /*private final TagKey<Item> repair;
    *///?}

    /** {@code properties} must come from {@link #properties}; {@code repair} is the tag of valid repair items. */
    public CompatShieldItem(Properties properties, TagKey<Item> repair) {
        super(properties);
        //? if <1.21.11 {
        /*this.repair = repair;
        *///?}
    }

    /**
     * Vanilla shield behaviour as components from 1.21.11 (blocks 90% of damage from the front after a 5-tick delay,
     * off-hand only, shield sounds); a stack of one on older versions, where {@link ShieldItem} supplies it.
     */
    public static Item.Properties properties(Item.Properties base, TagKey<Item> repair) {
        //? if >=26.1 {
        return base.stacksTo(1).repairable(repair)
                .equippableUnswappable(net.minecraft.world.entity.EquipmentSlot.OFFHAND)
                .delayedComponent(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS,
                        context -> new net.minecraft.world.item.component.BlocksAttacks(.25F, 1,
                                List.of(new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(90,
                                        java.util.Optional.empty(), 0, 1)),
                                new net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction(3, 1, 1),
                                java.util.Optional.of(context.getOrThrow(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)),
                                java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK),
                                java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BREAK)))
                .component(net.minecraft.core.component.DataComponents.BREAK_SOUND,
                        net.minecraft.sounds.SoundEvents.SHIELD_BREAK);
        //?} elif >=1.21.11 {
        /*// The bypass tag is a plain tag key here, not a holder set needing the registries.
        return base.stacksTo(1).repairable(repair)
                .equippableUnswappable(net.minecraft.world.entity.EquipmentSlot.OFFHAND)
                .component(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS,
                        new net.minecraft.world.item.component.BlocksAttacks(.25F, 1,
                                List.of(new net.minecraft.world.item.component.BlocksAttacks.DamageReduction(90,
                                        java.util.Optional.empty(), 0, 1)),
                                new net.minecraft.world.item.component.BlocksAttacks.ItemDamageFunction(3, 1, 1),
                                java.util.Optional.of(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD),
                                java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK),
                                java.util.Optional.of(net.minecraft.sounds.SoundEvents.SHIELD_BREAK)))
                .component(net.minecraft.core.component.DataComponents.BREAK_SOUND,
                        net.minecraft.sounds.SoundEvents.SHIELD_BREAK);
        *///?} else {
        /*return base.stacksTo(1);
        *///?}
    }

    /** Adds this shield's tooltip lines after vanilla's (the banner pattern lines). */
    protected void appendCompatHoverText(ItemStack stack, CompatTooltipContext context,
                                         List<Component> tooltip, TooltipFlag flag) {
    }

    //? if <1.21.11 {
    /*@Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairItem) {
        return repairItem.is(repair);
    }
    *///?}

    //? if >=1.21.11 {
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        appendCompatHoverText(stack, CompatTooltipContext.INSTANCE, new java.util.AbstractList<>() {
            @Override public Component get(int index) { throw new UnsupportedOperationException(); }
            @Override public int size() { return 0; }
            @Override public void add(int index, Component component) { tooltip.accept(component); }
        }, flag);
    }
    //?} else if >=1.21.1 {
    /*@Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        appendCompatHoverText(stack, CompatTooltipContext.INSTANCE, tooltip, flag);
    }
    *///?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        appendCompatHoverText(stack, CompatTooltipContext.INSTANCE, tooltip, flag);
    }
    *///?}
}
