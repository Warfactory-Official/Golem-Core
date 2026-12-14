package dev.golem.core.mixin;

//? if >=1.21.11 {
import dev.golem.core.platform.Lifecycle;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Raises {@link Lifecycle#onClientLoaded} each time {@code hasClientLoaded()} turns true, by the client's
 * acknowledgement or by vanilla's 60-tick timeout. Why a mixin: vanilla has no callback for either, no loader raises an
 * event, and widening cannot add one. Empty and not listed before 1.21.11, which has no such handshake.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinClientLoaded {

    @Shadow
    public ServerPlayer player;

    @Shadow
    public abstract boolean hasClientLoaded();

    @Unique
    private boolean golem$wasLoaded;

    // Sampled at markClientLoaded, not HEAD: the handler first runs on the network thread and is rescheduled.
    @Inject(method = "handleAcceptPlayerLoad", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;markClientLoaded()V"))
    private void golem$beforeAcknowledge(ServerboundPlayerLoadedPacket packet, CallbackInfo ci) {
        golem$wasLoaded = hasClientLoaded();
    }

    @Inject(method = "handleAcceptPlayerLoad", at = @At("TAIL"))
    private void golem$afterAcknowledge(ServerboundPlayerLoadedPacket packet, CallbackInfo ci) {
        golem$loadedEdge();
    }

    @Inject(method = "tickClientLoadTimeout", at = @At("HEAD"))
    private void golem$beforeTimeout(CallbackInfo ci) {
        golem$wasLoaded = hasClientLoaded();
    }

    @Inject(method = "tickClientLoadTimeout", at = @At("TAIL"))
    private void golem$afterTimeout(CallbackInfo ci) {
        golem$loadedEdge();
    }

    @Unique
    private void golem$loadedEdge() {
        if (!golem$wasLoaded && hasClientLoaded()) Lifecycle.notifyClientLoaded(player);
    }
}
//?} else {
/*import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixinClientLoaded {}
*///?}
