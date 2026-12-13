package dev.golem.core.world;

import java.util.function.Function;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Plant block that owns the version-specific parent and codec contract.
 *
 * <p>1.21.11 has {@code BushBlock} split into an abstract {@code VegetationBlock} base and a concrete bush; before
 * it {@code BushBlock} is the base. From 1.21.1 to 26.2 a block also declares a {@code MapCodec} and overrides
 * {@code codec()}, and outside that range neither exists. Handing the constructor reference here moves all of it
 * into this class, as {@link CompatFallingBlock} does.
 *
 * <p>Safe for leaf classes only; see {@link CompatFireBlock} for why.
 */
//? if >=1.21.11 {
public abstract class CompatVegetationBlock extends net.minecraft.world.level.block.VegetationBlock {
//?} else {
/*public abstract class CompatVegetationBlock extends net.minecraft.world.level.block.BushBlock {
*///?}

    //? if >=1.21.11 && <26.3 {
    private final com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.VegetationBlock> blockCodec;
    //?} elif >=1.21.1 && <1.21.11 {
    /*private final com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.BushBlock> blockCodec;
    *///?}

    /** @param factory this block's own constructor reference, used to build the block codec. */
    protected <B extends CompatVegetationBlock> CompatVegetationBlock(BlockBehaviour.Properties properties,
                                                                      Function<BlockBehaviour.Properties, B> factory) {
        super(properties);
        //? if >=1.21.1 && <26.3 {
        this.blockCodec = simpleCodec(factory);
        //?}
    }

    //? if forge {
    /*/^*
     * The survival rule of the other loaders: a {@link CompatBlock} soil's {@code onSustainPlant} verdict, else
     * {@code mayPlaceOn} the block below. Forge's {@code BushBlock} asks every soil's {@code canSustainPlant} once the
     * plant stands, and Forge's default sustains each plains plant on dirt whatever {@code mayPlaceOn} says.
     ^/
    @Override
    public boolean canSurvive(net.minecraft.world.level.block.state.BlockState state,
                              net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos) {
        net.minecraft.core.BlockPos below = pos.below();
        net.minecraft.world.level.block.state.BlockState soil = level.getBlockState(below);
        if (soil.getBlock() instanceof CompatBlock block) {
            dev.golem.core.hook.Verdict verdict = block.sustainsPlant(level, below, soil, state);
            if (verdict != dev.golem.core.hook.Verdict.PASS) return verdict == dev.golem.core.hook.Verdict.ALLOW;
        }
        return this.mayPlaceOn(soil, level, below);
    }
    *///?}

    //? if >=1.21.11 && <26.3 {
    @Override
    public com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.VegetationBlock> codec() {
        return blockCodec;
    }
    //?} elif >=1.21.1 && <1.21.11 {
    /*@Override
    public com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.BushBlock> codec() {
        return blockCodec;
    }
    *///?}
}
