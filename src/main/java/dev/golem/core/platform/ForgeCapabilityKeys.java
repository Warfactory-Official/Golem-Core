package dev.golem.core.platform;

//? if forge {
/*import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/^*
 * Keys for the capabilities Golem attaches on Forge. Forge refuses a second capability under one key on a block entity
 * or stack, yet two registrations of one exposure may match the same object (a mod's generic machine exposure and one
 * block's own provider), so each registration attaches under its own key: the first under {@code base}, later ones
 * under {@code base_1}, {@code base_2} and so on. The object's capability dispatcher then asks them in registration
 * order and takes the first answer, as NeoForge's and Fabric's lookups do.
 ^/
public final class ForgeCapabilityKeys {

    private static final Map<String, Integer> REGISTERED = new HashMap<>();

    private ForgeCapabilityKeys() {}

    /^* The key for the next registration of {@code base}; call once per registration, not per attach. ^/
    public static synchronized ResourceLocation next(String base) {
        int index = REGISTERED.merge(base, 1, Integer::sum) - 1;
        return dev.golem.core.Ids.of("golemcore", index == 0 ? base : base + "_" + index);
    }
}
*///?}
