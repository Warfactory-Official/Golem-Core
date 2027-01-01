package dev.golem.core.render;

//? if >=1.21.11 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import org.jspecify.annotations.Nullable;

public interface CompatSpecialModelRenderer<T> extends SpecialModelRenderer<T> {
    void submit(@Nullable T argument, PoseStack pose, SubmitNodeCollector collector,
                int light, int overlay, boolean foil, int outline);

    //? if <26.1 {
    /*@Override
    default void submit(@Nullable T argument, ItemDisplayContext context, PoseStack pose,
                        SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        submit(argument, pose, collector, light, overlay, foil, outline);
    }
    *///?}

    interface NoData extends NoDataSpecialModelRenderer {
        void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline);

        //? if <26.1 {
        /*@Override
        default void submit(ItemDisplayContext context, PoseStack pose, SubmitNodeCollector collector,
                            int light, int overlay, boolean foil, int outline) {
            submit(pose, collector, light, overlay, foil, outline);
        }
        *///?}
    }
}
//?}
