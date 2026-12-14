package dev.golem.core.client;

import dev.golem.core.world.CompatArmorItem;

/**
 * Keeps vanilla's armour layer off a {@link CompatArmorItem.WornAppearance#CUSTOM_MODEL} item, whose own humanoid layer
 * draws it. From 1.21.11 its equippable names an equipment asset with no file, which vanilla draws as nothing; below,
 * each loader's armour hook answers with a model that has no geometry. Client-only.
 */
public final class WornModels {

    private WornModels() {}

    /** On NeoForge, registers only items no other extension claims; a mod's own extension asks {@code armorModel}. */
    public static void install() {
        //? if fabric && <1.21.11 {
        /*if (CompatArmorItem.customModels().isEmpty()) return;
        net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer.register(
                (poses, buffers, stack, entity, slot, light, model) -> {},
                CompatArmorItem.customModels().toArray(new net.minecraft.world.level.ItemLike[0]));
        *///?} elif neoforge && <1.21.11 {
        /*dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                (net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) -> {
                    net.minecraft.world.item.Item[] items = CompatArmorItem.customModels().stream()
                            .filter(item -> !event.isItemRegistered(item)).toArray(net.minecraft.world.item.Item[]::new);
                    if (items.length == 0) return;
                    event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                        @Override
                        public net.minecraft.client.model.Model getGenericArmorModel(net.minecraft.world.entity.LivingEntity entity,
                                net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.EquipmentSlot slot,
                                net.minecraft.client.model.HumanoidModel<?> original) {
                            return armorModel(stack, original);
                        }
                    }, items);
                });
        *///?}
    }

    //? if forge {
    /*/^* Forge asks the item for its extensions while the item is still being built, so the appearance is read per stack. ^/
    public static net.minecraftforge.client.extensions.common.IClientItemExtensions forgeArmor() {
        return new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return dev.golem.core.render.ForgeItemRenderers.customRenderer();
            }

            @Override
            public net.minecraft.client.model.Model getGenericArmorModel(net.minecraft.world.entity.LivingEntity entity,
                    net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.EquipmentSlot slot,
                    net.minecraft.client.model.HumanoidModel<?> original) {
                return armorModel(stack, original);
            }
        };
    }
    *///?}

    //? if <1.21.11 {
    /*/^* What a loader's armour hook answers for {@code stack}: no geometry for a custom-model item, else {@code original}. ^/
    public static net.minecraft.client.model.Model armorModel(net.minecraft.world.item.ItemStack stack,
            net.minecraft.client.model.Model original) {
        return stack.getItem() instanceof CompatArmorItem armor
                && armor.wornAppearance() == CompatArmorItem.WornAppearance.CUSTOM_MODEL ? EmptyModel.INSTANCE : original;
    }

    private static final class EmptyModel extends net.minecraft.client.model.Model {
        static final EmptyModel INSTANCE = new EmptyModel();

        private EmptyModel() {
            super(net.minecraft.client.renderer.RenderType::entityCutoutNoCull);
        }

        @Override
        //? if >=1.21 {
        public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poses, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                int light, int overlay, int color) {}
        //?} else {
        /^public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poses, com.mojang.blaze3d.vertex.VertexConsumer buffer,
                int light, int overlay, float red, float green, float blue, float alpha) {}
        ^///?}
    }
    *///?}
}
