package dev.golem.core.mixin;

import dev.golem.core.world.Collisions;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.1 {
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import com.google.common.collect.ImmutableList;
import java.util.function.Predicate;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.Shapes;
*///?}

/**
 * Hands {@code EntityGetter.getEntityCollisions} results to {@link Collisions#extend}.
 *
 * <p>Why a mixin: (1) vanilla has no callback for the shapes a collision query sees; (2) neither loader raises an event
 * for it; (3) widening does not help, the result is only known at the return. From 26.1 one injection at the default
 * method's return. Before 26.1 Mixin cannot inject into an interface default, and nothing overrides it, so the default
 * is copied onto {@code Level}, with the extension applied; the mixin implements the interface so that remapping
 * pairs the copy with the interface method.
 */
//? if >=26.1 {
@Mixin(EntityGetter.class)
public interface MixinCollisions {

    @Inject(method = "getEntityCollisions", at = @At("RETURN"), cancellable = true)
    private void golem$extendCollisions(@Nullable Entity source, AABB area,
                                        CallbackInfoReturnable<List<VoxelShape>> cir) {
        cir.setReturnValue(Collisions.extend(cir.getReturnValue(), source, (EntityGetter) this, area));
    }
}
//?} else {
/*@Mixin(Level.class)
public abstract class MixinCollisions implements EntityGetter {

    @Override
    public List<VoxelShape> getEntityCollisions(@Nullable Entity source, AABB area) {
        List<VoxelShape> shapes = List.of();
        if (area.getSize() >= 1.0E-7) {
            Predicate<Entity> predicate = source == null ? EntitySelector.CAN_BE_COLLIDED_WITH
                    : EntitySelector.NO_SPECTATORS.and(source::canCollideWith);
            List<Entity> entities = this.getEntities(source, area.inflate(1.0E-7), predicate);
            if (!entities.isEmpty()) {
                var builder = ImmutableList.<VoxelShape>builderWithExpectedSize(entities.size());
                for (Entity entity : entities) builder.add(Shapes.create(entity.getBoundingBox()));
                shapes = builder.build();
            }
        }
        return Collisions.extend(shapes, source, this, area);
    }
}
*///?}
