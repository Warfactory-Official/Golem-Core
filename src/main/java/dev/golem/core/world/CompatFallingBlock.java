package dev.golem.core.world;

import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jspecify.annotations.Nullable;

/**
 * Falling block that owns the version-specific codec contract.
 *
 * <p>Same reasoning as {@link CompatFireBlock}: from 1.21.1 a block declares a {@code MapCodec} and
 * overrides {@code codec()}, and before that neither exists, so a subclass doing it itself needs a
 * guard on the import, the field and the override. Handing the constructor reference here moves all
 * three into this class.
 *
 * <p>Safe for leaf classes only; see {@link CompatFireBlock} for why.
 */
public abstract class CompatFallingBlock extends FallingBlock {

    //? if >=1.21.1 && <26.3 {
    private final com.mojang.serialization.MapCodec<? extends FallingBlock> blockCodec;
    //?}

    /** @param factory this block's own constructor reference, used to build the block codec. */
    protected <B extends CompatFallingBlock> CompatFallingBlock(BlockBehaviour.Properties properties,
                                                                Function<BlockBehaviour.Properties, B> factory) {
        super(properties);
        //? if >=1.21.1 && <26.3 {
        this.blockCodec = simpleCodec(factory);
        //?}
    }

    // 26.3 dropped block codecs; the factory parameter stays so subclasses read the same on every node.
    //? if >=1.21.1 && <26.3 {
    @Override
    public com.mojang.serialization.MapCodec<? extends FallingBlock> codec() {
        return blockCodec;
    }
    //?}

    /** The drop of a timed-out falling entity of this block; vanilla's one item by default. Null when nothing dropped. */
    public @Nullable ItemEntity onTimeoutDrop(FallingBlockEntity entity, ServerLevel level) {
        //? if >=1.21.11 {
        return entity.spawnAtLocation(level, this);
        //?} else {
        /*return entity.spawnAtLocation(this);
        *///?}
    }
}
