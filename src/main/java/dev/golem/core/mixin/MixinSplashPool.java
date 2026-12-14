package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.golem.core.client.Splashes;
import java.util.List;
import net.minecraft.client.resources.SplashManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=1.21.11 {
import net.minecraft.network.chat.Component;
//?}

/**
 * {@link Splashes}: every read of the splash list in {@code getSplash} sees one rewritten pool, asked for once per pick.
 * Why a mixin: a resource pack can only replace {@code texts/splashes.txt} whole, no loader has a splash event, and
 * widening the field would let one mod overwrite the list but not let rewriters stack.
 */
@Mixin(SplashManager.class)
public abstract class MixinSplashPool {

    //? if >=1.21.11 {
    @ModifyExpressionValue(method = "getSplash", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/resources/SplashManager;splashes:Ljava/util/List;"))
    private List<Component> golem$pool(List<Component> vanilla, @Share("golem$pool") LocalRef<List<Component>> pool) {
        if (pool.get() == null) pool.set(Splashes.pool(vanilla));
        return pool.get();
    }
    //?} else {
    /*@ModifyExpressionValue(method = "getSplash", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/resources/SplashManager;splashes:Ljava/util/List;"))
    private List<String> golem$pool(List<String> vanilla, @Share("golem$pool") LocalRef<List<String>> pool) {
        if (pool.get() == null) pool.set(Splashes.pool(vanilla));
        return pool.get();
    }
    *///?}
}
