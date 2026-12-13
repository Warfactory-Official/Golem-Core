package dev.golem.core.world;

import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;

/**
 * A container told when a viewer opens and closes it. 1.21.11 passes a {@code ContainerUser} to
 * {@code startOpen}/{@code stopOpen}, which may be any living entity; below it they take a {@code Player}. The
 * hooks here take the entity either way.
 */
public interface OpenableContainer extends Container {

    /** A viewer opened the container. */
    default void onOpened(LivingEntity viewer) {}

    /** A viewer closed the container. */
    default void onClosed(LivingEntity viewer) {}

    //? if >=1.21.11 {
    @Override
    default void startOpen(net.minecraft.world.entity.ContainerUser user) {
        onOpened(user.getLivingEntity());
    }

    @Override
    default void stopOpen(net.minecraft.world.entity.ContainerUser user) {
        onClosed(user.getLivingEntity());
    }
    //?} else {
    /*@Override
    default void startOpen(net.minecraft.world.entity.player.Player player) {
        onOpened(player);
    }

    @Override
    default void stopOpen(net.minecraft.world.entity.player.Player player) {
        onClosed(player);
    }
    *///?}
}
