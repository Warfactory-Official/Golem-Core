package dev.golem.core.platform;

//? if forge {
/*import dev.golem.core.Ids;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/^*
 * Each Forge capability registration attaches under its own key ({@code base}, {@code base_1}, ...): Forge refuses two
 * capabilities under one key, and the dispatcher asks providers in registration order, as NeoForge and Fabric do.
 ^/
public final class ForgeCapabilityKeys {

    private static final Map<String, Integer> REGISTERED = new HashMap<>();

    private ForgeCapabilityKeys() {}

    /^* The key for the next registration of {@code base}; call once per registration, not per attach. ^/
    public static synchronized ResourceLocation next(String base) {
        int index = REGISTERED.merge(base, 1, Integer::sum) - 1;
        return Ids.of("golemcore", index == 0 ? base : base + "_" + index);
    }
}
*///?}
