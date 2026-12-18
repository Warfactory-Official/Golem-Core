package dev.golem.core.render;

//? if <1.21.11 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;

/^*
 * An 8-bit stencil in a render target's depth attachment: Forge's and NeoForge's {@code RenderTarget} stencil, which
 * Golem Core adds on Fabric, where post chain targets take their screen target's stencil as on the other loaders.
 * Depth copies between targets whose depth formats differ are rejected, so a target sharing depth with another must
 * match its stencil.
 ^/
public final class Stencil {
    //? if fabric {
    private static boolean mainRequired;
    //?}

    private Stencil() {}

    /^* Gives the main target a stencil before the first frame. Call while the mod constructs. ^/
    public static void requireMain() {
        //? if fabric {
        mainRequired = true;
        //?} elif neoforge {
        /^dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(
                        () -> net.minecraft.client.Minecraft.getInstance().getMainRenderTarget().enableStencil()));
        ^///?} else {
        /^dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(
                        () -> net.minecraft.client.Minecraft.getInstance().getMainRenderTarget().enableStencil()));
        ^///?}
    }

    public static boolean enabled(RenderTarget target) {
        //? if fabric {
        return ((Target) target).golem$stencil();
        //?} else {
        /^return target.isStencilEnabled();
        ^///?}
    }

    /^* Gives {@code target} a stencil, recreating its buffers, unless it has one. ^/
    public static void enable(RenderTarget target) {
        //? if fabric {
        ((Target) target).golem$enableStencil();
        //?} else {
        /^target.enableStencil();
        ^///?}
    }

    //? if fabric {
    /^* Read as the main target is made: Fabric runs client entrypoints before it exists. ^/
    public static boolean mainRequired() {
        return mainRequired;
    }

    /^* Implemented on every {@link RenderTarget} by Golem Core's mixin. ^/
    public interface Target {
        boolean golem$stencil();

        void golem$enableStencil();
    }
    //?}
}
*///?}
