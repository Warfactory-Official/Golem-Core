package dev.golem.probe;

import dev.golem.core.fluid.FluidBlock;
import dev.golem.core.fluid.WorldFluids;
import dev.golem.core.fluid.WorldFluids.Physics;
import dev.golem.core.fluid.WorldFluids.Spec;
import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;
import java.util.List;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;

/**
 * One {@link WorldFluids} fluid per {@link Physics}, drawn with vanilla's water sprites, for the fluid GameTests. Their
 * fluid tags are authored under {@code src/probe/resources}, since the probe has no Dejson step.
 */
public final class ProbeFluids {

    private ProbeFluids() {}

    private static final String NS = ProbeEntry.MOD_ID;
    private static final String STILL = "minecraft:block/water_still";
    private static final String FLOW = "minecraft:block/water_flow";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NS);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NS);

    public static final WorldFluids.Handle WATER = WorldFluids.declare(NS, Spec.of("probe_water")
                    .name("fluid.golemprobe.probe_water", "Probe Water").sprites(STILL, FLOW).tint(0xFF3F76E4)
                    .physics(Physics.WATER),
            () -> ProbeFluids.WATER_BLOCK.get(), () -> ProbeFluids.WATER_BUCKET.get());

    public static final WorldFluids.Handle LAVA = WorldFluids.declare(NS, Spec.of("probe_lava")
                    .name("fluid.golemprobe.probe_lava", "Probe Lava").sprites(STILL, FLOW).tint(0xFFE0601A)
                    .quanta(4).physics(Physics.LAVA),
            () -> ProbeFluids.LAVA_BLOCK.get(), () -> ProbeFluids.LAVA_BUCKET.get());

    public static final WorldFluids.Handle AIR = WorldFluids.declare(NS, Spec.of("probe_air")
                    .name("fluid.golemprobe.probe_air", "Probe Air").sprites(STILL, FLOW).tint(0xFFC0E0FF)
                    .physics(Physics.NONE),
            () -> ProbeFluids.AIR_BLOCK.get(), null);

    public static final List<WorldFluids.Handle> ALL = List.of(WATER, LAVA, AIR);

    public static final RegistryObject<FluidBlock> WATER_BLOCK = block(WATER);
    public static final RegistryObject<FluidBlock> LAVA_BLOCK = block(LAVA);
    public static final RegistryObject<FluidBlock> AIR_BLOCK = block(AIR);

    public static final RegistryObject<BucketItem> WATER_BUCKET = bucket(WATER);
    public static final RegistryObject<BucketItem> LAVA_BUCKET = bucket(LAVA);

    public static void init() {}

    private static RegistryObject<FluidBlock> block(WorldFluids.Handle fluid) {
        return BLOCKS.registerBlock(fluid.spec().path(), p -> new FluidBlock(p, fluid),
                p -> FluidBlock.properties(p, fluid).replaceable());
    }

    private static RegistryObject<BucketItem> bucket(WorldFluids.Handle fluid) {
        return ITEMS.registerItem(fluid.spec().path() + "_bucket", p -> WorldFluids.bucket(fluid, p),
                p -> p.stacksTo(1).craftRemainder(Items.BUCKET));
    }
}
