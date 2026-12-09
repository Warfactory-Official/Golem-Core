package dev.golem.probe;

import dev.golem.core.Ids;
import dev.golem.core.fluid.FluidBlock;
import dev.golem.core.fluid.FluidForms;
import dev.golem.core.fluid.WorldFluids;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link WorldFluids} against vanilla: 1.7 classic flow, buckets, the {@code flowing_} id, entity physics beside vanilla
 * pools, explosion resistance and the authored fluid tags. Each test builds its scenery on a floor at y 1 and clears it.
 */
public final class ProbeFluidGameTests {

    private ProbeFluidGameTests() {}

    private static final Logger LOGGER = LoggerFactory.getLogger("Golem Probe");
    private static final BlockPos SOURCE = new BlockPos(0, 2, 0);
    /** Floor half-width: past the reach of an 8-quanta fluid plus its four-block hole search. */
    private static final int FLOOR = 12;
    private static final int AREA = 15;

    /**
     * A probe water source on obsidian settles into 1.7's diamond: {@code level d} at distance d, flowing states that
     * neither fall nor are sources, vanilla amounts of {@code round(8 * r / q)}, no vanilla fluid tick. Then it drains.
     */
    public static void classicFlow(GameTestHelper helper) {
        WorldFluids.Handle water = ProbeFluids.WATER;
        FluidBlock block = water.block();
        int quanta = water.spec().quanta();
        floor(helper, FLOOR, Blocks.OBSIDIAN);
        helper.setBlock(SOURCE, block.defaultBlockState());
        boolean[] drained = {false};
        poll(helper, 1, 380, () -> {
            if (drained[0]) return count(helper, block, quanta + 1) == 0;
            if (!flowWrong(helper, water, quanta).isEmpty()) return false;
            ServerLevel level = helper.getLevel();
            for (BlockPos rel : List.of(SOURCE, SOURCE.east())) {
                BlockPos at = helper.absolutePos(rel);
                if (level.getFluidTicks().hasScheduledTick(at, water.source())
                        || level.getFluidTicks().hasScheduledTick(at, water.flowing())) {
                    clear(helper, FLOOR);
                    helper.fail("a vanilla fluid tick was scheduled at " + rel + "; world fluids flow by block ticks only");
                }
            }
            level.setBlock(helper.absolutePos(SOURCE), Blocks.AIR.defaultBlockState(), 3);
            drained[0] = true;
            return false;
        }, () -> drained[0]
                ? "probe water must drain once its source is gone; " + count(helper, block, quanta + 1) + " block(s) left"
                : "probe water never settled into its 1.7 diamond: " + String.join(" | ", flowWrong(helper, water, quanta)),
                () -> {
                    clear(helper, FLOOR);
                    helper.succeed();
                });
    }

    private static List<String> flowWrong(GameTestHelper helper, WorldFluids.Handle fluid, int quanta) {
        List<String> wrong = new ArrayList<>();
        FluidBlock block = fluid.block();
        for (int dx = -quanta; dx <= quanta; dx++) {
            for (int dz = -quanta; dz <= quanta; dz++) {
                int d = Math.abs(dx) + Math.abs(dz);
                if (d > quanta) continue;
                BlockPos rel = SOURCE.offset(dx, 0, dz);
                BlockState state = helper.getLevel().getBlockState(helper.absolutePos(rel));
                FluidState fs = state.getFluidState();
                String at = rel.getX() + "," + rel.getZ() + " (" + state + ", " + fs + ")";
                if (d == quanta) {
                    if (!state.isAir()) wrong.add(at + " is past the reach");
                } else if (!state.is(block) || state.getValue(FluidBlock.LEVEL) != d || !fluid.is(fs)) {
                    wrong.add(at + " wants level " + d);
                } else if (d == 0 ? !fs.isSource() : fs.isSource() || FluidForms.isFalling(fs)) {
                    wrong.add(at + (d == 0 ? " must be the source" : " must be flowing and not falling"));
                } else if (d > 0 && fs.getAmount() != Math.max(1, Math.min(7, Math.round((quanta - d) * 8.0F / quanta)))) {
                    wrong.add(at + " has amount " + fs.getAmount());
                }
            }
        }
        return wrong;
    }

    /** A bucket places a source and picks it up again, never a flowing block; Fabric's transfer API sees one bucket. */
    public static void bucketRoundtrip(GameTestHelper helper) {
        floor(helper, 6, Blocks.STONE);
        List<String> wrong = new ArrayList<>();
        roundtrip(helper, ProbeFluids.WATER, SOURCE.west(2), wrong);
        roundtrip(helper, ProbeFluids.LAVA, SOURCE.east(2), wrong);
        //? if fabric {
        /*net.fabricmc.fabric.api.transfer.v1.storage.Storage<net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant> storage =
                net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext.withConstant(new ItemStack(ProbeFluids.WATER_BUCKET.get()))
                        .find(net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage.ITEM);
        long held = 0;
        if (storage != null) {
            for (var view : storage) {
                if (view.getResource().getFluid() == ProbeFluids.WATER.source()) held += view.getAmount();
            }
        }
        if (held != net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants.BUCKET) {
            wrong.add("FluidStorage.ITEM sees " + held + " droplets of probe_water in its bucket");
        }
        *///?}
        clear(helper, 6);
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    private static void roundtrip(GameTestHelper helper, WorldFluids.Handle fluid, BlockPos rel, List<String> wrong) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(rel);
        String name = fluid.spec().path();
        BucketItem bucket = (BucketItem) fluid.bucketItem();
        if (FluidForms.bucket(fluid.source()) != bucket) wrong.add(name + "'s bucket is " + FluidForms.bucket(fluid.source()));
        if (!bucket.emptyContents(null, level, at, null)) wrong.add(name + "'s bucket placed nothing");
        FluidState placed = level.getFluidState(at);
        if (!fluid.is(placed) || !placed.isSource()) wrong.add(name + "'s bucket placed " + placed);
        ItemStack picked = fluid.block().pickupBlock(null, level, at, level.getBlockState(at));
        if (!picked.is(bucket)) wrong.add("picking up " + name + " gave " + picked);
        if (!level.getBlockState(at).isAir()) wrong.add("picking up " + name + " left " + level.getBlockState(at));
        level.setBlock(at, fluid.block().withQuanta(fluid.spec().quanta() - 1), 3);
        ItemStack flowing = fluid.block().pickupBlock(null, level, at, level.getBlockState(at));
        if (!flowing.isEmpty()) wrong.add("flowing " + name + " was picked up into " + flowing);
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
    }

    /** {@code flowing_probe_water} resolves in the registry, codec and tags: the flowing fluid, from 26.4 the source. */
    public static void flowingAlias(GameTestHelper helper) {
        WorldFluids.Handle water = ProbeFluids.WATER;
        var id = Ids.of(ProbeEntry.MOD_ID, "flowing_probe_water");
        helper.assertTrue(BuiltInRegistries.FLUID.getOptional(id).isPresent(), id + " is not in the fluid registry");
        Fluid value = BuiltInRegistries.FLUID.getValue(id);
        helper.assertTrue(value != Fluids.EMPTY, id + " resolves to the empty fluid");
        helper.assertTrue(BuiltInRegistries.FLUID.byNameCodec().parse(NbtOps.INSTANCE, StringTag.valueOf(id.toString())).result().isPresent(),
                "the fluid name codec cannot read " + id);
        TagKey<Fluid> legacy = TagKey.create(Registries.FLUID, Ids.of(ProbeEntry.MOD_ID, "legacy_flowing"));
        boolean sourceTagged = water.source().defaultFluidState().is(legacy);
        //? if >=26.4 {
        /*helper.assertTrue(value == water.source(), id + " must be an alias of the source, is " + value);
        helper.assertTrue(BuiltInRegistries.FLUID.getKey(value).equals(Ids.of(ProbeEntry.MOD_ID, "probe_water")),
                "the alias must name the source id, names " + BuiltInRegistries.FLUID.getKey(value));
        helper.assertTrue(sourceTagged, "#golemprobe:legacy_flowing lists " + id + ", so it must hold the source");
        *///?} else {
        helper.assertTrue(value == water.flowing(), id + " must be the flowing fluid, is " + value);
        helper.assertTrue(water.flowing().defaultFluidState().is(legacy), "#golemprobe:legacy_flowing must hold " + id);
        helper.assertFalse(sourceTagged, "#golemprobe:legacy_flowing must not hold the source");
        //?}
        LOGGER.info("world_fluid_flowing_alias: FLUID.containsKey({}) = {}", id, BuiltInRegistries.FLUID.containsKey(id));
        helper.succeed();
    }

    // Entity physics: fall pools along z -6, currents in channels at z 2, 5, 8, lava travel at z 12
    private static final int FALL_Z = -6;
    private static final int[] FALL_X = {-10, -5, 0, 5, 10, 14};
    private static final int CURRENT_PROBE_WATER = 2;
    private static final int CURRENT_WATER = 5;
    private static final int CURRENT_PROBE_AIR = 8;
    private static final int TRAVEL_Z = 12;
    //? if >=26.2 {
    /*private static final EntityType<? extends Mob> ZOMBIE = net.minecraft.world.entity.EntityTypes.ZOMBIE;
    private static final EntityType<? extends Mob> PIG = net.minecraft.world.entity.EntityTypes.PIG;
    private static final EntityType<? extends Mob> ALLAY = net.minecraft.world.entity.EntityTypes.ALLAY;
    private static final EntityType<? extends Mob> HORSE = net.minecraft.world.entity.EntityTypes.HORSE;
    *///?} else {
    private static final EntityType<? extends Mob> ZOMBIE = EntityType.ZOMBIE;
    private static final EntityType<? extends Mob> PIG = EntityType.PIG;
    private static final EntityType<? extends Mob> ALLAY = EntityType.ALLAY;
    private static final EntityType<? extends Mob> HORSE = EntityType.HORSE;
    //?}

    /**
     * Zombies dropped ten blocks take the fall damage of the vanilla pool beside them (probe water as water, probe lava
     * as lava, probe air as the bare floor); probe water carries a zombie downstream and probe air does not; a pig given
     * one push in probe lava travels as far as in vanilla lava. Fire resistance keeps lava out of the damage.
     */
    public static void entityPhysics(GameTestHelper helper) {
        floor(helper, AREA, Blocks.STONE);
        BlockState[] fills = {Blocks.WATER.defaultBlockState(), ProbeFluids.WATER.block().defaultBlockState(),
                Blocks.LAVA.defaultBlockState(), ProbeFluids.LAVA.block().defaultBlockState(),
                ProbeFluids.AIR.block().defaultBlockState(), null};
        List<Mob> spawned = new ArrayList<>();
        Mob[] fallers = new Mob[fills.length];
        for (int i = 0; i < fills.length; i++) {
            if (fills[i] != null) pool(helper, FALL_X[i], FALL_Z, fills[i]);
            fallers[i] = mob(helper, ZOMBIE, new Vec3(FALL_X[i] + 0.5, 13, FALL_Z + 0.5), spawned);
        }
        channel(helper, CURRENT_PROBE_WATER, ProbeFluids.WATER.block().defaultBlockState());
        channel(helper, CURRENT_WATER, Blocks.WATER.defaultBlockState());
        channel(helper, CURRENT_PROBE_AIR, ProbeFluids.AIR.block().defaultBlockState());
        pool(helper, -5, TRAVEL_Z, Blocks.LAVA.defaultBlockState());
        pool(helper, 5, TRAVEL_Z, ProbeFluids.LAVA.block().defaultBlockState());
        Mob[] pigs = {mob(helper, PIG, new Vec3(-5.5, 2, TRAVEL_Z + 0.5), spawned),
                mob(helper, PIG, new Vec3(4.5, 2, TRAVEL_Z + 0.5), spawned)};
        double[] pigStart = new double[2];
        for (int i = 0; i < 2; i++) {
            pigStart[i] = pigs[i].getX();
            pigs[i].setDeltaMovement(0.3, 0.0, 0.0);
        }
        double[] travel = new double[2];
        helper.runAfterDelay(12, () -> {
            for (int i = 0; i < 2; i++) travel[i] = pigs[i].getX() - pigStart[i];
        });

        int[] channels = {CURRENT_PROBE_WATER, CURRENT_WATER, CURRENT_PROBE_AIR};
        Mob[] carried = new Mob[3];
        double[] carriedStart = new double[3];
        // the channels have settled by tick 50 (seven steps of 5 ticks)
        helper.runAfterDelay(50, () -> {
            for (int i = 0; i < 3; i++) {
                carried[i] = mob(helper, ZOMBIE, new Vec3(3.5, 2, channels[i] + 0.5), spawned);
                carriedStart[i] = carried[i].getX();
            }
        });

        helper.runAfterDelay(90, () -> {
            float[] damage = new float[fallers.length];
            for (int i = 0; i < fallers.length; i++) damage[i] = fallers[i].getMaxHealth() - fallers[i].getHealth();
            double[] current = new double[3];
            for (int i = 0; i < 3; i++) current[i] = carried[i].getX() - carriedStart[i];
            //? if >=26.4 {
            /*boolean swimmable = fallers[1].isInSwimmableLiquid();
            *///?}
            LOGGER.info("world_fluid_entity_physics: fall damage water {} probe {}, lava {} probe {}, floor {} probe air {};"
                            + " current probe water {} water {} probe air {}; lava push {} probe {}",
                    damage[0], damage[1], damage[2], damage[3], damage[5], damage[4], current[0], current[1], current[2],
                    travel[0], travel[1]);
            spawned.forEach(Mob::discard);
            clear(helper, AREA);

            // Fabric before 26.1 moves entities only by #minecraft:water, which the probe's authored tags leave out.
            boolean waterPhysics = !WorldFluids.VANILLA_WATER_TAG || ProbeFluids.WATER.source().defaultFluidState().is(FluidTags.WATER);
            if (waterPhysics) {
                helper.assertTrue(same(damage[1], damage[0]), "probe water fall damage " + damage[1] + ", vanilla water " + damage[0]);
                helper.assertTrue(current[0] > 0.2, "probe water carried a zombie only " + current[0] + " blocks (vanilla water " + current[1] + ")");
            }
            helper.assertTrue(same(damage[3], damage[2]), "probe lava fall damage " + damage[3] + ", vanilla lava " + damage[2]);
            helper.assertTrue(damage[5] > 0.0F && same(damage[4], damage[5]),
                    "probe air fall damage " + damage[4] + ", the bare floor " + damage[5]);
            helper.assertTrue(Math.abs(current[2]) < 0.05, "probe air has no current, yet moved a zombie " + current[2]);
            helper.assertTrue(Math.abs(travel[1] - travel[0]) < 1.0E-3, "a pig pushed in probe lava went " + travel[1]
                    + ", in vanilla lava " + travel[0]);
            //? if >=26.4 {
            /*helper.assertTrue(swimmable, "a zombie in probe water must be in a swimmable liquid");
            *///?}
            helper.succeed();
        });
    }

    //? if >=26.4 {
    /*private static final int[] CELL_X = {-12, -7, -2, 3, 8, 13};
    private static final int FLAG_Z = -12;
    private static final int JUMP_Z = -6;
    private static final int ALLAY_Z = 0;
    private static final int HORSE_Z = 6;
    private static final int BURN_Z = 12;

    /^*
     * Liquid checks against vanilla pools, one row per role and one cell per fill (vanilla water, probe water, vanilla
     * lava, probe lava, probe air, bare floor): probe water floats mobs and ridden mobs, probe air is air to entities,
     * probe lava counts as lava. Each probe value equals the vanilla cell beside it, which is 26.3 Fabric's value.
     ^/
    public static void entityLiquid(GameTestHelper helper) {
        floor(helper, AREA, Blocks.STONE);
        BlockState[] fills = {Blocks.WATER.defaultBlockState(), ProbeFluids.WATER.block().defaultBlockState(),
                Blocks.LAVA.defaultBlockState(), ProbeFluids.LAVA.block().defaultBlockState(),
                ProbeFluids.AIR.block().defaultBlockState(), null};
        int cells = fills.length;
        List<Mob> spawned = new ArrayList<>();
        Mob[] flag = new Mob[cells];
        Mob[] jumper = new Mob[cells];
        Mob[] allay = new Mob[cells];
        Mob[] horse = new Mob[cells];
        Mob[] burner = new Mob[cells];
        Mob[] diver = new Mob[cells];
        double[] jumpStart = new double[cells];
        double[] jumpMaxY = new double[cells];
        double[] allayVx = new double[cells];
        double[] horseY = new double[cells];
        for (int i = 0; i < cells; i++) {
            int x = CELL_X[i];
            boolean horseCell = i == 0 || i == 1 || i == 5;
            boolean burnCell = i == 3 || i == 5;
            boolean diveCell = i == 0 || i == 1;
            deepPool(helper, x, FLAG_Z, fills[i]);
            deepPool(helper, x, JUMP_Z, fills[i]);
            deepPool(helper, x, ALLAY_Z, fills[i]);
            if (horseCell) pool(helper, x, HORSE_Z, fills[i] == null ? Blocks.AIR.defaultBlockState() : fills[i]);
            if (burnCell || diveCell) deepPool(helper, x, BURN_Z, fills[i]);
            flag[i] = mob(helper, ZOMBIE, cell(x, FLAG_Z), spawned);
            flag[i].setSprinting(true);
            jumper[i] = mob(helper, ZOMBIE, cell(x, JUMP_Z), spawned);
            jumpStart[i] = jumper[i].getY();
            jumpMaxY[i] = jumpStart[i];
            allay[i] = mob(helper, ALLAY, cell(x, ALLAY_Z), spawned);
            allay[i].setDeltaMovement(0.3, 0.0, 0.0);
            if (horseCell) {
                horse[i] = mob(helper, HORSE, cell(x, HORSE_Z), spawned);
                Mob rider = mob(helper, ZOMBIE, cell(x, HORSE_Z), spawned);
                rider.startRiding(horse[i]);
                // Seated now: a rider's first tick checks its eyes against the water before the mount positions it.
                horse[i].positionRider(rider);
            }
            if (diveCell) {
                Mob mount = mob(helper, HORSE, cell(x, BURN_Z), spawned);
                diver[i] = mob(helper, ZOMBIE, cell(x, BURN_Z), spawned);
                diver[i].startRiding(mount);
                mount.positionRider(diver[i]);
            }
            if (burnCell) {
                // no fire resistance: only the on-fire damage tells lava from the floor
                burner[i] = helper.spawnWithNoFreeWill(ZOMBIE, cell(x, BURN_Z));
                burner[i].setRemainingFireTicks(200);
                spawned.add(burner[i]);
            }
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < cells; i++) {
                jumper[i].getJumpControl().jump();
                jumpMaxY[i] = Math.max(jumpMaxY[i], jumper[i].getY());
            }
        });
        helper.runAfterDelay(3, () -> {
            for (int i = 0; i < cells; i++) allayVx[i] = allay[i].getDeltaMovement().x;
        });
        helper.runAfterDelay(20, () -> {
            for (int i = 0; i < cells; i++) if (horse[i] != null) horseY[i] = horse[i].getY();
        });

        helper.runAfterDelay(40, () -> {
            boolean[] liquid = new boolean[cells];
            boolean[] water = new boolean[cells];
            boolean[] lava = new boolean[cells];
            boolean[] floatable = new boolean[cells];
            boolean[] sprintParticle = new boolean[cells];
            boolean[] floats = new boolean[cells];
            double[] jump = new double[cells];
            for (int i = 0; i < cells; i++) {
                liquid[i] = flag[i].isInLiquid();
                water[i] = flag[i].isInWater();
                lava[i] = flag[i].isInLava();
                floatable[i] = flag[i].isInFloatableFluid();
                sprintParticle[i] = flag[i].canSpawnSprintParticle();
                floats[i] = new FloatGoal(flag[i]).canUse();
                jump[i] = jumpMaxY[i] - jumpStart[i];
            }
            float burnLava = burner[3].getMaxHealth() - burner[3].getHealth();
            float burnFloor = burner[5].getMaxHealth() - burner[5].getHealth();
            LOGGER.info("world_fluid_entity_liquid: cells water, probe water, lava, probe lava, probe air, floor;"
                            + " liquid {} water {} lava {} floatable {} sprint particle {} float goal {}; jump {}; allay vx {};"
                            + " ridden horse y {}; on-fire damage probe lava {} floor {}",
                    Arrays.toString(liquid), Arrays.toString(water), Arrays.toString(lava), Arrays.toString(floatable),
                    Arrays.toString(sprintParticle), Arrays.toString(floats), Arrays.toString(jump),
                    Arrays.toString(allayVx), Arrays.toString(horseY), burnLava, burnFloor);
            boolean[] riding = {diver[0].isPassenger(), diver[1].isPassenger()};
            spawned.forEach(Mob::discard);
            clear(helper, AREA);

            helper.assertTrue(water[0] && lava[2] && !lava[0] && !water[2], "vanilla controls: water " + water[0]
                    + " lava " + lava[2] + ", water pool in lava " + lava[0] + ", lava pool in water " + water[2]);

            helper.assertTrue(floatable[1] && floatable[1] == floatable[0], "probe water floatable " + floatable[1] + ", vanilla " + floatable[0]);
            helper.assertTrue(floats[1] && floats[1] == floats[0], "FloatGoal in probe water " + floats[1] + ", vanilla " + floats[0]);
            helper.assertTrue(Math.abs(horseY[1] - horseY[0]) < 0.05 && horseY[1] > horseY[5] + 0.2,
                    "a ridden horse in probe water is at y " + horseY[1] + ", in vanilla water " + horseY[0] + ", on the floor " + horseY[5]);
            helper.assertTrue(!riding[0] && riding[1] == riding[0],
                    "a rider with its eyes under probe water still rides " + riding[1] + ", under vanilla water " + riding[0]);
            helper.assertTrue(Math.abs(allayVx[1] - allayVx[0]) < 1.0E-3, "allay drag in probe water " + allayVx[1] + ", vanilla " + allayVx[0]);

            helper.assertTrue(!liquid[4] && !water[4] && !lava[4] && !floatable[4]
                            && liquid[4] == liquid[5] && water[4] == water[5] && lava[4] == lava[5] && floatable[4] == floatable[5],
                    "probe air must be air: liquid " + liquid[4] + " water " + water[4] + " lava " + lava[4] + " floatable " + floatable[4]);
            helper.assertTrue(sprintParticle[4] && sprintParticle[4] == sprintParticle[5],
                    "sprint particles in probe air " + sprintParticle[4] + ", on the floor " + sprintParticle[5]);
            helper.assertFalse(floats[4], "FloatGoal must not float a mob in probe air");
            helper.assertTrue(Math.abs(jump[4] - jump[5]) < 1.0E-3 && jump[5] > 1.0,
                    "a jump in probe air reached " + jump[4] + ", on the floor " + jump[5]);
            helper.assertTrue(Math.abs(allayVx[4] - allayVx[5]) < 1.0E-3, "allay drag in probe air " + allayVx[4] + ", in air " + allayVx[5]);

            helper.assertTrue(lava[3] && lava[3] == lava[2], "probe lava isInLava " + lava[3] + ", vanilla " + lava[2]);
            helper.assertTrue(liquid[3], "probe lava must be a liquid");
            helper.assertTrue(floats[3], "FloatGoal must float a mob in probe lava");
            helper.assertTrue(Math.abs(allayVx[3] - allayVx[2]) < 1.0E-3, "allay drag in probe lava " + allayVx[3] + ", vanilla " + allayVx[2]);
            helper.assertTrue(burnLava == 0.0F && burnFloor > 0.0F,
                    "on-fire damage in probe lava " + burnLava + ", on the floor " + burnFloor);
            helper.succeed();
        });
    }

    private static Vec3 cell(int x, int z) {
        return new Vec3(x + 0.5, 2, z + 0.5);
    }
    *///?}

    /** 1.7's {@code BlockFluidBase} resistance, for every form of every probe fluid. */
    public static void explosionResistance(GameTestHelper helper) {
        for (WorldFluids.Handle fluid : ProbeFluids.ALL) {
            for (Fluid form : List.of(fluid.source(), fluid.flowing())) {
                float resistance = form.defaultFluidState().getExplosionResistance();
                helper.assertTrue(resistance == 100.0F, BuiltInRegistries.FLUID.getKey(form) + " resists explosions with " + resistance);
            }
        }
        helper.succeed();
    }

    /**
     * The authored physics tags. They list the {@code flowing_} ids as required entries, so from 26.4 a tag only loads
     * (and holds the source) if each alias resolved.
     */
    public static void tags(GameTestHelper helper) {
        TagKey<Fluid> waterLike = TagKey.create(Registries.FLUID, Ids.of("golemcore", "water_like"));
        for (Fluid form : List.of(ProbeFluids.LAVA.source(), ProbeFluids.LAVA.flowing())) {
            helper.assertTrue(form.defaultFluidState().is(FluidTags.LAVA), BuiltInRegistries.FLUID.getKey(form) + " must be in #minecraft:lava");
        }
        for (Fluid form : List.of(ProbeFluids.WATER.source(), ProbeFluids.WATER.flowing())) {
            helper.assertTrue(form.defaultFluidState().is(waterLike), BuiltInRegistries.FLUID.getKey(form) + " must be in #golemcore:water_like");
            helper.assertFalse(form.defaultFluidState().is(FluidTags.LAVA), BuiltInRegistries.FLUID.getKey(form) + " must not be in #minecraft:lava");
        }
        FluidState air = ProbeFluids.AIR.source().defaultFluidState();
        helper.assertFalse(air.is(waterLike) || air.is(FluidTags.LAVA), "probe air must be in no physics tag");
        //? if >=26.4 {
        /*helper.assertTrue(ProbeFluids.WATER.source().defaultFluidState().is(FluidTags.SWIMMABLE), "probe water must be in #minecraft:swimmable");
        helper.assertTrue(ProbeFluids.WATER.source().defaultFluidState().is(FluidTags.ENTITY_FLOATABLE), "probe water must be in #minecraft:entity_floatable");
        TagKey<Fluid> lavaLike = TagKey.create(Registries.FLUID, Ids.of("golemcore", "lava_like"));
        helper.assertTrue(ProbeFluids.LAVA.source().defaultFluidState().is(lavaLike), "probe lava must be in #golemcore:lava_like");
        helper.assertFalse(air.is(FluidTags.ENTITY_FLOATABLE) || air.is(lavaLike), "probe air must be in neither entity tag");
        helper.assertFalse(Fluids.WATER.defaultFluidState().is(lavaLike) || Fluids.LAVA.defaultFluidState().is(lavaLike),
                "vanilla water and lava must not be in #golemcore:lava_like");
        *///?}
        helper.succeed();
    }

    /** A floor of {@code block} at y 1 of half-width {@code radius}, with air above it up to y 4. */
    private static void floor(GameTestHelper helper, int radius, Block block) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                helper.setBlock(new BlockPos(dx, 1, dz), block.defaultBlockState());
                for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(dx, y, dz), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A 3 x 3 pool two deep at {@code (x, z)}, walled with stone. */
    private static void pool(GameTestHelper helper, int x, int z, BlockState fluid) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(x + dx, y, z + dz), wall ? Blocks.STONE.defaultBlockState() : fluid);
            }
        }
    }

    /** A 3 x 3 pool three deep at {@code (x, z)}, walled with stone; a null fill leaves it empty. */
    private static void deepPool(GameTestHelper helper, int x, int z, BlockState fluid) {
        BlockState inside = fluid == null ? Blocks.AIR.defaultBlockState() : fluid;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(x + dx, y, z + dz), wall ? Blocks.STONE.defaultBlockState() : inside);
            }
        }
    }

    /** A one-wide channel along +x at {@code z}, walled with stone, fed by a source at x 0. */
    private static void channel(GameTestHelper helper, int z, BlockState source) {
        for (int x = -1; x <= 9; x++) {
            helper.setBlock(new BlockPos(x, 2, z - 1), Blocks.STONE.defaultBlockState());
            helper.setBlock(new BlockPos(x, 2, z + 1), Blocks.STONE.defaultBlockState());
        }
        helper.setBlock(new BlockPos(-1, 2, z), Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(9, 2, z), Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(0, 2, z), source);
    }

    /** A goal-free mob with fire resistance, so only physics moves it and only falls hurt it. */
    private static <E extends Mob> E mob(GameTestHelper helper, EntityType<E> type, Vec3 pos, List<Mob> spawned) {
        E mob = helper.spawnWithNoFreeWill(type, pos);
        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200));
        spawned.add(mob);
        return mob;
    }

    private static boolean same(float a, float b) {
        return Math.abs(a - b) < 1.0E-3F;
    }

    private static int count(GameTestHelper helper, Block block, int radius) {
        int found = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (helper.getLevel().getBlockState(helper.absolutePos(SOURCE.offset(dx, 0, dz))).is(block)) found++;
            }
        }
        return found;
    }

    /** Removes the scenery, fluids first, so nothing flows into a neighbouring plot. */
    private static void clear(GameTestHelper helper, int radius) {
        ServerLevel level = helper.getLevel();
        for (int y = 4; y >= 1; y--) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    level.setBlock(helper.absolutePos(new BlockPos(dx, y, dz)), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static void poll(GameTestHelper helper, int from, int deadline, BooleanSupplier condition,
                             Supplier<String> stuck, Runnable then) {
        helper.runAfterDelay(from, () -> pollStep(helper, deadline - from, condition, stuck, then));
    }

    private static void pollStep(GameTestHelper helper, int ticksLeft, BooleanSupplier condition,
                                 Supplier<String> stuck, Runnable then) {
        if (condition.getAsBoolean()) {
            then.run();
            return;
        }
        if (ticksLeft <= 0) {
            String message = stuck.get();
            clear(helper, FLOOR);
            helper.fail(message);
            return;
        }
        helper.runAfterDelay(1, () -> pollStep(helper, ticksLeft - 1, condition, stuck, then));
    }
}
