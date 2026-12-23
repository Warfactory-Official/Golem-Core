package dev.golem.core.mixin;

// Before 1.21.11 vanilla gives a key to one mapping, picked by the iteration order of a name-keyed map, so a mod's bind
// could take right-click from Use or left Shift from Sneak depending on which other mods are installed. Forge, NeoForge
// and newer versions give it to every mapping on the key; this does the same for keys a Golem mapping shares. Neither
// vanilla nor fabric-api has a hook for it, and a widener cannot add one.
//? if fabric && <1.21.11 {

/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.golem.core.client.KeyMappings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyMapping.class)
public abstract class MixinLegacySharedKeys {

    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow private InputConstants.Key key;
    @Shadow private int clickCount;

    // The value vanilla dispatches to, after other mods chose theirs: JEI, which binds left Shift, passes the key on.
    @ModifyExpressionValue(method = "set", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object golem$setOthers(Object chosen, InputConstants.Key pressed, boolean down) {
        for (KeyMapping other : golem$others(chosen, pressed)) other.setDown(down);
        return chosen;
    }

    @ModifyExpressionValue(method = "click", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object golem$clickOthers(Object chosen, InputConstants.Key pressed) {
        for (KeyMapping other : golem$others(chosen, pressed)) ((MixinLegacySharedKeys) (Object) other).clickCount++;
        return chosen;
    }

    // Never the chosen one: a second press would undo the first on a toggled Sneak.
    @Unique
    private static List<KeyMapping> golem$others(Object chosen, InputConstants.Key pressed) {
        List<KeyMapping> others = new ArrayList<>();
        boolean shared = chosen instanceof KeyMappings.Mapping;
        for (KeyMapping mapping : ALL.values()) {
            if (mapping == chosen || !((MixinLegacySharedKeys) (Object) mapping).key.equals(pressed)) continue;
            others.add(mapping);
            shared |= mapping instanceof KeyMappings.Mapping;
        }
        return shared ? others : List.of();
    }
}
*///?}
