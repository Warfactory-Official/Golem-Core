package dev.golem.core.mixin;

//? if >=1.21.11 {
import dev.golem.core.platform.Lifecycle;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Raises {@link Lifecycle#onClientLoaded} once vanilla has marked the client loaded.
 *
 * <p>Why a mixin: (1) vanilla has no callback for the acknowledgement; (2) neither loader raises an event for it;
 * (3) widening does not help, the handler is the only place the packet is seen. One call at its tail. Empty and not
 * listed before 1.21.11, where the packet does not exist and {@link Lifecycle} reports the entity load instead.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinClientLoaded {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleAcceptPlayerLoad", at = @At("TAIL"))
    private void golem$clientLoaded(ServerboundPlayerLoadedPacket packet, CallbackInfo ci) {
        Lifecycle.notifyClientLoaded(player);
    }
}
//?} else {
/*import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinClientLoaded {}
*///?}
