package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;

/** Entity rendering decisions other mods take part in. */
public final class EntityRenderHooks {

    private EntityRenderHooks() {}

    /**
     * Entities the world frame skips as if they were out of view: any listener answering true hides the entity
     * (1.7's cancelled {@code RenderLivingEvent.Pre}, for any entity).
     */
    public static final Hook<Predicate<Entity>> HIDDEN = Hook.of(listeners -> entity -> {
        for (Predicate<Entity> listener : listeners) if (listener.test(entity)) return true;
        return false;
    });
}
