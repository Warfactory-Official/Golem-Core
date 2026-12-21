package dev.golem.core.world;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A tooltip-compatible armour item base.
 *
 * <p>Pass a {@link GolemArmorMaterial} and an {@link ArmorSlot}; native material construction stays
 * inside Golem Core even though Minecraft moved the material API repeatedly.
 *
 * <p>Durability differs per era and the odd one out fails silently. 26.1's {@code ArmorMaterial} carries
 * durability and {@code humanoidArmor} applies it; 1.20.1's {@code ArmorMaterial} answers
 * {@code getDurabilityForType} and {@code ArmorItem}'s constructor applies it. 1.21.x does neither: its
 * {@code ArmorMaterial} record has no durability field, its {@code ArmorItem} constructor only builds
 * attribute modifiers, and vanilla's registrations pass {@code Properties.durability(type.getDurability(n))}
 * at every call site. Omit that and the armour registers, equips and gives its full armour points, with
 * {@code getMaxDamage() == 0}: it never wears out.
 */
public class CompatArmorItem extends
    //? if >=1.21.11 {
    Item
    //?} else {
    /*net.minecraft.world.item.ArmorItem
    *///?}
{

    public enum WornAppearance { MATERIAL, CUSTOM_MODEL }

    private static final List<CompatArmorItem> CUSTOM_MODELS = new CopyOnWriteArrayList<>();

    private final ArmorSlot armorSlot;
    private final WornAppearance wornAppearance;

    public CompatArmorItem(GolemArmorMaterial material, ArmorSlot slot, Item.Properties properties) {
        this(material, slot, properties, WornAppearance.MATERIAL);
    }

    /** A custom worn model is submitted by the consumer's humanoid layer using the equipped stack. */
    @SuppressWarnings("unchecked")
    protected CompatArmorItem(GolemArmorMaterial material, ArmorSlot slot, Item.Properties properties,
                              WornAppearance appearance) {
        //? if >=1.21.11 {
        super(configure((net.minecraft.world.item.equipment.ArmorMaterial) material.nativeMaterial(), slot,
                properties, material.enchantmentValue(), appearance));
        //?} else if >=1.21.1 {
        /*super((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) material.nativeMaterial(), type(slot),
                properties.durability(type(slot).getDurability(material.durability())));
        *///?} else {
        /*super((net.minecraft.world.item.ArmorMaterial) material.nativeMaterial(), type(slot), properties);
        *///?}
        this.armorSlot = slot;
        this.wornAppearance = appearance;
        if (appearance == WornAppearance.CUSTOM_MODEL) CUSTOM_MODELS.add(this);
    }

    /** Every item drawn by its own worn model, for the loaders' armour hooks below 1.21.11. */
    public static List<CompatArmorItem> customModels() {
        return CUSTOM_MODELS;
    }

    public final WornAppearance wornAppearance() {
        return wornAppearance;
    }

    /**
     * Marks the armour as never wearing out - the legacy {@code setMaxDamage(0)} / no-op {@code setDamage}
     * idiom. From 1.21 that is the hidden {@code UNBREAKABLE} component. 1.20.1 has no component, and its
     * {@code ArmorItem} constructor applies the material durability through {@code defaultDurability}, which
     * only fills a max damage of exactly 0. So there the properties carry a max damage of -1: {@code
     * defaultDurability} leaves it alone, and vanilla's own {@code ItemStack.isDamageableItem} ({@code
     * getMaxDamage() > 0}) and {@code Item.canBeDepleted} both answer false on every loader.
     *
     * <p>Overriding {@code canBeDepleted} is not enough: only Forge routes {@code isDamageableItem} through it,
     * and Fabric 1.20.1 reads the final {@code getMaxDamage()} directly. Pass the result straight to this
     * class's constructor.
     */
    public static Item.Properties unbreakable(Item.Properties properties) {
        //? if >=1.21.11 {
        return properties.component(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE)
                .component(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY,
                        net.minecraft.world.item.component.TooltipDisplay.DEFAULT
                                .withHidden(net.minecraft.core.component.DataComponents.UNBREAKABLE, true));
        //?} else if >=1.21 {
        /*return properties.component(net.minecraft.core.component.DataComponents.UNBREAKABLE,
                new net.minecraft.world.item.component.Unbreakable(false));
        *///?} else {
        /*return properties.durability(-1);
        *///?}
    }

    /** The equipment slot represented by this item, including on versions without an item-side accessor. */
    public final ArmorSlot armorSlot() {
        return armorSlot;
    }

    //? if forge {
    /*/^*
     * Forge 1.20.1 asks the ITEM for its custom renderer, so every item base Golem offers has to carry
     * this or the item silently loses its icon.
     *
     * <p>Only on this loader is the hook a virtual method rather than a registration: Fabric registers a
     * {@code DynamicItemRenderer} per item and NeoForge 1.21.1 a client extension per item, so there the
     * item's class is irrelevant. Here an item that does not inherit this override is never offered to the
     * renderer, its {@code builtin/entity} model has no geometry of its own, and it draws nothing.
     * Keep this in lockstep with {@link CompatItem} and {@link CompatBlockItem}.
     ^/
    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(dev.golem.core.client.WornModels.forgeArmor());
    }
    *///?}

    /** Adds this armour item's custom tooltip lines after vanilla's lines. */
    protected void appendCompatHoverText(ItemStack stack, CompatTooltipContext context,
                                         List<Component> tooltip, TooltipFlag flag) {
    }

    /** Handles use with a stable return type across the supported vanilla APIs. */
    protected InteractionResult compatUse(Level level, Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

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

    //? if >=1.21.11 {
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return compatUse(level, player, hand);
    }
    //?} else {
    /*@Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                                        InteractionHand hand) {
        InteractionResult result = compatUse(level, player, hand);
        ItemStack held = player.getItemInHand(hand);
        return result == InteractionResult.SUCCESS ? net.minecraft.world.InteractionResultHolder.success(held)
                : result == InteractionResult.CONSUME ? net.minecraft.world.InteractionResultHolder.consume(held)
                : net.minecraft.world.InteractionResultHolder.pass(held);
    }
    *///?}

    //? if >=1.21.11 {
    /**
     * Applies the material, working around {@code Properties.humanoidArmor}: it calls
     * {@code enchantable(material.enchantmentValue())} unconditionally, and that throws on a value of 0
     * ({@code IllegalArgumentException: Enchantment value must be positive}). Power armour declares 0,
     * meaning "never enchantable", so for those materials the rest of {@code humanoidArmor} is applied by
     * hand with the enchantable component left off.
     *
     * <p>The failure shows at registry init, not at compile time.
     */
    private static Item.Properties configure(net.minecraft.world.item.equipment.ArmorMaterial material,
                                             ArmorSlot slot, Item.Properties properties,
                                             int enchantmentValue, WornAppearance appearance) {
        net.minecraft.world.item.equipment.ArmorType type = switch (slot) {
            case HELMET -> net.minecraft.world.item.equipment.ArmorType.HELMET;
            case CHESTPLATE -> net.minecraft.world.item.equipment.ArmorType.CHESTPLATE;
            case LEGGINGS -> net.minecraft.world.item.equipment.ArmorType.LEGGINGS;
            case BOOTS -> net.minecraft.world.item.equipment.ArmorType.BOOTS;
        };

        if (enchantmentValue > 0) {
            properties.humanoidArmor(material, type);
            if (appearance == WornAppearance.MATERIAL) return properties;
        } else {
            properties.durability(type.getDurability(material.durability()))
                    .attributes(material.createAttributes(type))
                    .repairable(material.repairIngredient());
        }
        var equippable = net.minecraft.world.item.equipment.Equippable.builder(type.getSlot())
                .setEquipSound(material.equipSound());
        // An asset id with no file: vanilla keeps the stack as worn armour and draws nothing for it.
        equippable.setAsset(appearance == WornAppearance.MATERIAL ? material.assetId()
                : net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                        dev.golem.core.Ids.of("golemcore", "none")));
        return properties.component(net.minecraft.core.component.DataComponents.EQUIPPABLE, equippable.build());
    }
    //?} else {
    /*private static net.minecraft.world.item.ArmorItem.Type type(ArmorSlot slot) {
        return switch (slot) {
            case HELMET -> net.minecraft.world.item.ArmorItem.Type.HELMET;
            case CHESTPLATE -> net.minecraft.world.item.ArmorItem.Type.CHESTPLATE;
            case LEGGINGS -> net.minecraft.world.item.ArmorItem.Type.LEGGINGS;
            case BOOTS -> net.minecraft.world.item.ArmorItem.Type.BOOTS;
        };
    }
    *///?}
}
