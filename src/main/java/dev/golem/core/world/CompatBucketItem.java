package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A bucket whose emptying hook takes the user as a {@link LivingEntity} on every version. 1.21.11 widened the user
 * of {@code emptyContents}, {@code playEmptySound} and {@code LiquidBlockContainer.canPlaceLiquid} from
 * {@code Player}; 1.20.1's {@code canPlaceLiquid} has no user at all. A user that is not a player reads as none
 * below 1.21.11.
 */
public class CompatBucketItem extends BucketItem {

    public CompatBucketItem(Fluid fluid, Properties properties) {
        super(fluid, properties);
    }

    /** Empties the bucket at {@code pos}; vanilla's own by default. */
    protected boolean onEmptyContents(@Nullable LivingEntity user, Level level, BlockPos pos,
                                      @Nullable BlockHitResult hit) {
        //? if forgelike && >=1.21.11 {
        return super.emptyContents(user, level, pos, hit, null);
        //?} elif forgelike {
        /*return super.emptyContents(user instanceof Player player ? player : null, level, pos, hit, null);
        *///?} elif >=1.21.11 {
        /*return super.emptyContents(user, level, pos, hit);
        *///?} else {
        /*return super.emptyContents(user instanceof Player player ? player : null, level, pos, hit);
        *///?}
    }

    // Forge and NeoForge empty a bucket through their stack-aware overload, which does not call the one below.
    //? if forgelike && >=1.21.11 {
    @Override
    public final boolean emptyContents(@Nullable LivingEntity user, Level level, BlockPos pos,
                                       @Nullable BlockHitResult hit, @Nullable ItemStack container) {
        return onEmptyContents(user, level, pos, hit);
    }
    //?} elif forgelike {
    /*@Override
    public final boolean emptyContents(@Nullable Player user, Level level, BlockPos pos,
                                       @Nullable BlockHitResult hit, @Nullable ItemStack container) {
        return onEmptyContents(user, level, pos, hit);
    }
    *///?}

    @Override
    //? if >=1.21.11 {
    public final boolean emptyContents(@Nullable LivingEntity user, Level level, BlockPos pos,
                                       @Nullable BlockHitResult hit) {
    //?} else {
    /*public final boolean emptyContents(@Nullable Player user, Level level, BlockPos pos,
                                       @Nullable BlockHitResult hit) {
    *///?}
        return onEmptyContents(user, level, pos, hit);
    }

    /** Plays the fluid's empty sound at {@code pos}. */
    protected final void compatPlayEmptySound(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos) {
        //? if >=1.21.11 {
        playEmptySound(user, level, pos);
        //?} else {
        /*playEmptySound(user instanceof Player player ? player : null, level, pos);
        *///?}
    }

    /** {@code container.canPlaceLiquid} across the user argument's appearance (1.20.5) and widening (1.21.11). */
    public static boolean canPlaceLiquid(LiquidBlockContainer container, @Nullable LivingEntity user, Level level,
                                         BlockPos pos, BlockState state, Fluid fluid) {
        //? if >=26.4 {
        /*return container.canPlaceLiquid(user, level, pos, state, fluid.defaultFluidState());
        *///?} elif >=1.21.11 {
        return container.canPlaceLiquid(user, level, pos, state, fluid);
        //?} elif >=1.20.5 {
        /*return container.canPlaceLiquid(user instanceof Player player ? player : null, level, pos, state, fluid);
        *///?} else {
        /*return container.canPlaceLiquid(level, pos, state, fluid);
        *///?}
    }
}
