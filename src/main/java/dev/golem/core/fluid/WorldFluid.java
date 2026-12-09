package dev.golem.core.fluid;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;

/**
 * The vanilla half of a {@link WorldFluids} fluid: what the renderer, buckets, entities and other mods see. A
 * {@code FlowingFluid}, so a vanilla bucket can place it and vanilla's heights, shapes and currents apply; the
 * flowing itself is not vanilla's but 1.7's, run by the {@link FluidBlock} on block ticks. A fluid tick that
 * anything else schedules on it is handed to that block as well.
 *
 * <p>The source is a full block; a flowing state's {@code level} (1..7) is the fraction of a block it holds,
 * {@code remaining quanta * 8 / quanta}, so a quanta-4 fluid steps 8, 6, 4, 2 and renders at those heights. From
 * 26.4 source and flowing are states of one fluid, {@code flowing_<name>} an alias of it, and the entity physics
 * come from its {@code Fluid.Properties} and the loader's fluid hooks.
 */
public abstract class WorldFluid extends FlowingFluid {

    final WorldFluids.Handle handle;

    WorldFluid(WorldFluids.Handle handle) {
        //? if >=26.4 {
        /*super(properties(handle.spec));
        *///?}
        this.handle = handle;
    }

    //? if >=26.4 {
    /*private static Fluid.Properties properties(WorldFluids.Spec spec) {
        Fluid.Properties p = switch (spec.physics()) {
            case WATER -> Fluid.Properties.of().drag(0.8F).fallDistanceMultiplier(0.0F).useCameraPositionForFogDetection();
            case LAVA -> Fluid.Properties.of().drag(0.5F).fallDistanceMultiplier(0.5F).fogType(FogType.LAVA);
            case NONE -> Fluid.Properties.of().drag(0.91F).fallDistanceMultiplier(1.0F).useCameraPositionForFogDetection();
        };
        //? if fabric {
        switch (spec.physics()) {
            case WATER -> p = p.canDrownIn().allowMovingDown().supportsBoats().allowSprintingIn();
            case LAVA -> p = p.itemEntityMovementMultiplier(0.95);
            case NONE -> {}
        }
        //?} elif neoforge {
        /^p = p.descriptionId(spec.descriptionId()).lightEmission(spec.luminosity());
        // NeoForge's defaults are water's (drown, push, water path type), so every flag is set.
        switch (spec.physics()) {
            case WATER -> p = p.canDrown(true).canExtinguish(true).canPushEntity(true).supportsBoating(true).canHydrate(true)
                    .sound(net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
            case LAVA -> p = p.canDrown(false).canExtinguish(false).canPushEntity(true)
                    .pathType(net.minecraft.world.level.pathfinder.PathType.LAVA).adjacentPathType(null).itemMovementMultiplier(0.95)
                    .sound(net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA);
            case NONE -> p = p.canDrown(false).canExtinguish(false).canPushEntity(false).pathType(null).adjacentPathType(null)
                    .sound(net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
        }
        ^///?}
        return p;
    }
    *///?}

    public WorldFluids.Handle handle() {
        return handle;
    }

    //? if <26.4 {
    @Override
    public Fluid getFlowing() {
        return handle.flowing();
    }

    @Override
    public Fluid getSource() {
        return handle.source();
    }

    @Override
    public boolean isSame(Fluid other) {
        return other == handle.source() || other == handle.flowing();
    }
    //?}

    //? if >=26.4 {
    /*@Override
    public ResourceKey<Item> getBucket() {
        Item bucket = handle.bucketItem();
        return bucket == null ? super.getBucket() : BuiltInRegistries.ITEM.getResourceKey(bucket).orElseThrow();
    }
    *///?} else {
    @Override
    public Item getBucket() {
        Item bucket = handle.bucketItem();
        return bucket == null ? Items.AIR : bucket;
    }
    //?}

    /** 1.7 {@code BlockFluidClassic} never makes sources. */
    //? if >=1.21.11 {
    @Override
    protected boolean canConvertToSource(net.minecraft.server.level.ServerLevel level) {
        return false;
    }
    //?} else {
    /*@Override
    protected boolean canConvertToSource(Level level) {
        return false;
    }
    *///?}

    // Before 26.4 vanilla's spreadTo leaves the replaced block's drops to this.
    //? if <26.4 {
    @Override
    protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        Block.dropResources(state, level, pos, state.hasBlockEntity() ? level.getBlockEntity(pos) : null);
    }
    //?}

    // Vanilla's spreading never runs (the tick below replaces it); these answer anyone who asks anyway.
    @Override
    protected int getSlopeFindDistance(LevelReader level) {
        return 4;
    }

    @Override
    protected int getDropOff(LevelReader level) {
        return Math.max(1, 8 / handle.spec.quanta());
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return handle.spec.tickDelay();
    }

    /** Nothing washes this fluid away: in 1.7 another liquid could not flow into a fluid block's space either. */
    //? if >=26.4 {
    /*@Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState other, Direction direction) {
        return false;
    }
    *///?} else {
    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction direction) {
        return false;
    }
    //?}

    //? if >=26.4 {
    /*@Override
    public double getFlowScale(Level level) {
        return switch (handle.spec.physics()) {
            case WATER -> 0.014;
            case LAVA -> level.environmentAttributes().getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.FAST_LAVA)
                    ? 0.007 : 0.0023333333333333335;
            case NONE -> 0.0;
        };
    }
    *///?}

    @Override
    protected float getExplosionResistance() {
        return 100.0F;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        FluidBlock block = handle.block();
        int quanta = handle.spec.quanta();
        int remaining = state.isSource() ? quanta
                : Math.max(1, Math.min(quanta - 1, Math.round(state.getAmount() * quanta / 8.0F)));
        return block.withQuanta(remaining);
    }

    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.of(handle.spec.physics() == WorldFluids.Physics.LAVA ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL);
    }

    //? if >=1.21.11 {
    @Override
    protected void entityInside(Level level, BlockPos pos, Entity entity,
                                net.minecraft.world.entity.InsideBlockEffectApplier effects) {
        if (handle.spec.physics() == WorldFluids.Physics.WATER) {
            effects.apply(net.minecraft.world.entity.InsideBlockEffectType.EXTINGUISH);
        } else {
            super.entityInside(level, pos, entity, effects);
        }
    }

    @Override
    public void tick(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState blockState, FluidState fluidState) {
        if (blockState.getBlock() instanceof FluidBlock block) block.flowTick(level, pos, blockState, level.getRandom());
    }
    //?} else {
    /*@Override
    public void tick(Level level, BlockPos pos, FluidState fluidState) {
        BlockState blockState = level.getBlockState(pos);
        if (level instanceof net.minecraft.server.level.ServerLevel server && blockState.getBlock() instanceof FluidBlock block) {
            block.flowTick(server, pos, blockState, level.getRandom());
        }
    }
    *///?}

    //? if fabric && >=26.4 {
    /*@Override
    public boolean handleEntityTravelInFluid(LivingEntity entity, Vec3 input, double gravity, boolean falling, double oldY) {
        switch (handle.spec.physics()) {
            case WATER -> entity.travelInWater(input, gravity, falling, oldY);
            case LAVA -> net.fabricmc.fabric.api.block.v1.fluid.FabricFluid.travelLikeInLava(entity, this, input, gravity, falling, oldY);
            case NONE -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onEntityFluidEnter(Entity entity) {
        if (handle.spec.physics() == WorldFluids.Physics.WATER) entity.doWaterSplashEffect();
    }
    *///?} elif neoforge && >=26.4 {
    /*@Override
    public boolean move(LivingEntity entity, Vec3 input, double gravity) {
        return FluidMotion.move(handle.spec.physics(), entity, input, gravity, entity.getFluidHeight(this));
    }

    @Override
    public Component getDescription() {
        return Component.translatableWithFallback(handle.spec.descriptionId(), handle.spec.fallbackName());
    }

    @Override
    public Component getDescription(net.neoforged.neoforge.fluids.FluidStack stack) {
        return getDescription();
    }
    *///?} elif neoforge {
    @Override
    public net.neoforged.neoforge.fluids.FluidType getFluidType() {
        return handle.type.get();
    }
    //?} elif forge {
    /*@Override
    public net.minecraftforge.fluids.FluidType getFluidType() {
        return handle.type.get();
    }
    *///?}

    /** The full block; from 26.4 the one fluid, whose flowing states are {@code SOURCE=false}. */
    static final class Source extends WorldFluid {

        Source(WorldFluids.Handle handle) {
            super(handle);
        }

        //? if <26.4 {
        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }
        //?}
    }

    //? if <26.4 {
    /** A partial block: {@code level} 1..7 is how much of a block it holds. */
    static final class Flowing extends WorldFluid {

        Flowing(WorldFluids.Handle handle) {
            super(handle);
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }
    }
    //?}
}
