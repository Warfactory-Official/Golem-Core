package dev.golem.core.fluid;

//? if fabric {
/*import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributeHandler;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

record FabricFluidAttributes(String descriptionId, String fallbackName, int temperature, int viscosity,
                            boolean gaseous) implements FluidVariantAttributeHandler {
    <F extends Fluid> F register(F fluid) {
        FluidVariantAttributes.register(fluid, this);
        return fluid;
    }

    @Override
    public Component getName(FluidVariant variant) {
        return Component.translatableWithFallback(descriptionId, fallbackName);
    }

    @Override
    public int getTemperature(FluidVariant variant) {
        return temperature;
    }

    @Override
    public int getViscosity(FluidVariant variant, @Nullable Level level) {
        return viscosity;
    }

    @Override
    public boolean isLighterThanAir(FluidVariant variant) {
        return gaseous;
    }
}
*///?}
