package dev.golem.core.fluid;

//? if forge {
/*import net.minecraftforge.common.ForgeMod;
*///?}
//? if neoforge {
import net.neoforged.neoforge.common.NeoForgeMod;
//?}

import dev.golem.core.dejson.Tags;
import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * Placeable world fluids: a mod's liquid that flows, has a bucket and renders like water. The behaviour is Forge
 * 1.7.10's {@code BlockFluidClassic} / {@code BlockFluidFinite}; the vanilla parts (a {@code FlowingFluid}, its
 * fluid states, heights, the renderer, buckets) are what every node draws and carries.
 *
 * <ul>
 *   <li>Before 26.4 {@link #declare} registers {@code <ns>:<name>} (source) and {@code <ns>:flowing_<name>}, and on
 *       NeoForge and Forge the loader {@code FluidType}. From 26.4 it registers one fluid and makes
 *       {@code flowing_<name>} an alias of it; the physics come from its {@code Fluid.Properties} and the loader's
 *       fluid hooks. The block is the mod's own {@link FluidBlock} subclass, the bucket a vanilla
 *       {@link BucketItem} from {@link #bucket}.</li>
 *   <li>Spreading, decay and displacement are the 1.7 algorithms, in {@link FluidBlock}: a classic fluid reaches
 *       {@code quanta - 1} blocks on flat ground, never creates sources, and a finite fluid conserves its
 *       volume. Ticks are block ticks every {@link Spec#tickDelay} game ticks, as 1.7 scheduled them.</li>
 *   <li>{@link Physics} says how entities move inside it (1.7's {@code Material.water} / {@code Material.lava}).
 *       NeoForge before 26.4 and Forge move entities by {@code FluidType}, so entities track the fluid as vanilla
 *       water's or lava's type there ({@code entityMedium}); Fabric 26.1 to 26.3 by a {@code FluidBehavior} on
 *       {@code golemcore:water_like}; 26.4 by the fluid's travel hook on both loaders; older Fabric only by the
 *       vanilla tags (see {@link #physicsTags}). Test for
 *       1.7's water with {@link #isWater}. {@code NONE} is 1.7's custom liquid material: no swimming, no current,
 *       the entity falls and walks through as through air.</li>
 * </ul>
 *
 * <p>Call {@link #declare} while the registration classes initialise (it is safe in Dejson's plain JVM: it
 * names no registry until the flush, and the fluid tag membership it states is emitted at build time), and
 * {@link #installClient} from client init.
 */
public final class WorldFluids {

    //? if neoforge && >=1.21.11 && <26.1 {
    /*/^*
     * Moves {@code entity} by the first world fluid it is in that moves entities itself, as 26.1 NeoForge does. A
     * lava-physics fluid is tracked as vanilla lava's type ({@link #entityMedium}), so it is found by the fluid at the
     * entity's feet: 21.11's own travel would run vanilla lava travel after the fluid's type had moved it.
     ^/
    public static boolean travel(LivingEntity entity, net.minecraft.world.phys.Vec3 input, double gravity) {
        if (entity.level().getFluidState(entity.blockPosition()).getType() instanceof WorldFluid fluid
                && fluid.handle.spec.physics() == Physics.LAVA) {
            return FluidMotion.move(Physics.LAVA, entity, input, gravity,
                    entity.getFluidTypeHeight(NeoForgeMod.LAVA_TYPE.value()));
        }
        return entity.isInFluidType((type, height) -> type instanceof WorldFluidType world
                && FluidMotion.move(world.handle.spec.physics(), entity, input, gravity, height));
    }
    *///?}

    /** Enables the loader's milk fluid and milk-bucket handler; call during construction before fluid registration. */
    public static void enableMilk() {
        //? if neoforge {
        NeoForgeMod.enableMilkFluid();
        //?} elif forge {
        /*ForgeMod.enableMilkFluid();
        *///?}
    }

    private WorldFluids() {}

    /** How an entity moves inside the fluid; see the class comment. */
    public enum Physics { WATER, LAVA, NONE }

    //? if neoforge && <26.4 {
    /**
     * The fluid type entities track {@code type} as: vanilla water's or lava's for a fluid with that {@link Physics},
     * so an entity swims, burns and drifts in it exactly as in the vanilla fluid; any other type as itself.
     */
    public static net.neoforged.neoforge.fluids.FluidType entityMedium(net.neoforged.neoforge.fluids.FluidType type) {
        if (!(type instanceof WorldFluidType world)) return type;
        return switch (world.handle.spec.physics()) {
            case WATER -> NeoForgeMod.WATER_TYPE.value();
            case LAVA -> NeoForgeMod.LAVA_TYPE.value();
            case NONE -> type;
        };
    }

    //? if >=26.3 {
    /*/^* {@link #entityMedium(net.neoforged.neoforge.fluids.FluidType)} for the fluid 26.3 files an entity's fluid contact under. ^/
    public static net.minecraft.core.Holder<Fluid> entityMedium(net.minecraft.core.Holder<Fluid> fluid) {
        if (!(fluid.value().getFluidType() instanceof WorldFluidType world)) return fluid;
        return switch (world.handle.spec.physics()) {
            case WATER -> net.minecraft.world.level.material.Fluids.WATER.builtInRegistryHolder();
            case LAVA -> net.minecraft.world.level.material.Fluids.LAVA.builtInRegistryHolder();
            case NONE -> fluid;
        };
    }
    *///?}
    //?} elif forge {
    /*/^*
     * The fluid type entities track {@code type} as: vanilla water's or lava's for a fluid with that {@link Physics},
     * so an entity swims, burns and drifts in it exactly as in the vanilla fluid; any other type as itself.
     ^/
    public static net.minecraftforge.fluids.FluidType entityMedium(net.minecraftforge.fluids.FluidType type) {
        if (!(type instanceof WorldFluidType world)) return type;
        return switch (world.handle.spec.physics()) {
            case WATER -> ForgeMod.WATER_TYPE.get();
            case LAVA -> ForgeMod.LAVA_TYPE.get();
            case NONE -> type;
        };
    }
    *///?}

    /**
     * One world fluid, with 1.7 Forge's defaults: density 1000, viscosity 1000, temperature 295 K, no light,
     * 8 quanta, a tick delay of viscosity / 200, translucent (render pass 1), classic (not finite), no physics.
     */
    public static final class Spec {
        final String name;
        String descriptionId;
        String fallbackName;
        String still;
        String flowing;
        int tint = 0xFFFFFFFF;
        boolean translucent = true;
        int quanta = 8;
        boolean finite;
        int tickDelay = -1;
        int density = 1000;
        int viscosity = 1000;
        int temperature = 295;
        int luminosity;
        Physics physics = Physics.NONE;

        private Spec(String name) {
            this.name = name;
        }

        /** The fluid's registry path (the source); the flowing fluid is {@code flowing_<name>}. */
        public static Spec of(String name) {
            return new Spec(name);
        }

        /** Translation key and the name shown without one. Defaults to {@code fluid.<ns>.<name>} / the path. */
        public Spec name(String descriptionId, String fallbackName) {
            this.descriptionId = descriptionId;
            this.fallbackName = fallbackName;
            return this;
        }

        /** Block-atlas sprite ids ({@code ns:path}) for the still and the flowing surface. */
        public Spec sprites(String still, String flowing) {
            this.still = still;
            this.flowing = flowing;
            return this;
        }

        /** ARGB multiplied into the sprites; {@code 0xFFFFFFFF} (the default) for sprites that carry their colour. */
        public Spec tint(int argb) {
            this.tint = argb;
            return this;
        }

        /** 1.7 render pass 1 (the default) draws on the translucent layer; pass 0 on the solid one. */
        public Spec translucent(boolean translucent) {
            this.translucent = translucent;
            return this;
        }

        /** 1.7 {@code setQuantaPerBlock}: a classic fluid flows {@code quanta - 1} blocks on flat ground. */
        public Spec quanta(int quanta) {
            if (quanta < 1 || quanta > 16) throw new IllegalArgumentException("quanta " + quanta + " outside 1..16");
            this.quanta = quanta;
            return this;
        }

        /** 1.7 {@code BlockFluidFinite}: volume-conserving, levels spread evenly, never a source. */
        public Spec finite() {
            this.finite = true;
            return this;
        }

        /** 1.7 {@code tickRate}, in game ticks; without it, viscosity / 200 as 1.7's {@code BlockFluidBase}. */
        public Spec tickDelay(int ticks) {
            this.tickDelay = ticks;
            return this;
        }

        /** 1.7 {@code Fluid.setDensity}: which of two fluids sinks; negative rises (a gas). */
        public Spec density(int density) {
            this.density = density;
            return this;
        }

        public Spec viscosity(int viscosity) {
            this.viscosity = viscosity;
            return this;
        }

        public Spec temperature(int kelvin) {
            this.temperature = kelvin;
            return this;
        }

        /**
         * 1.7 {@code Fluid.setLuminosity}: the light a full block gives, scaled down with its level the way 1.7's
         * {@code BlockFluidBase.getLightValue} scales it (see {@link FluidBlock#properties}).
         */
        public Spec luminosity(int light) {
            this.luminosity = light;
            return this;
        }

        public Spec physics(Physics physics) {
            this.physics = physics;
            return this;
        }

        public String path() { return name; }
        public String descriptionId() { return descriptionId; }
        public String fallbackName() { return fallbackName; }
        public String stillSprite() { return still; }
        public String flowingSprite() { return flowing; }
        public int tint() { return tint; }
        public boolean translucent() { return translucent; }
        public int quanta() { return quanta; }
        public boolean isFinite() { return finite; }
        public int tickDelay() { return tickDelay > 0 ? tickDelay : Math.max(1, viscosity / 200); }
        public int density() { return density; }
        public int viscosity() { return viscosity; }
        public int temperature() { return temperature; }
        public int luminosity() { return luminosity; }
        public Physics physics() { return physics; }
    }

    /** A declared fluid: its vanilla fluids, its block and bucket (as the mod registered them). */
    public static final class Handle {
        final String namespace;
        final Spec spec;
        final RegistryObject<WorldFluid> source;
        final RegistryObject<WorldFluid> flowing;
        final Supplier<? extends Block> block;
        final @Nullable Supplier<? extends Item> bucket;
        //? if neoforge && <26.4 {
        RegistryObject<net.neoforged.neoforge.fluids.FluidType> type;
        //?} elif forge {
        /*RegistryObject<net.minecraftforge.fluids.FluidType> type;
        *///?}

        private Handle(String namespace, Spec spec, Supplier<? extends Block> block,
                       @Nullable Supplier<? extends Item> bucket, RegistryObject<WorldFluid> source,
                       RegistryObject<WorldFluid> flowing) {
            this.namespace = namespace;
            this.spec = spec;
            this.block = block;
            this.bucket = bucket;
            this.source = source;
            this.flowing = flowing;
        }

        public String namespace() { return namespace; }
        public Spec spec() { return spec; }
        public WorldFluid source() { return source.get(); }
        /** The flowing fluid; the source itself from 26.4. */
        public WorldFluid flowing() { return flowing.get(); }
        public FluidBlock block() { return (FluidBlock) block.get(); }
        public @Nullable Item bucketItem() { return bucket == null ? null : bucket.get(); }

        /** Whether {@code state} is this fluid, still or flowing. */
        public boolean is(FluidState state) {
            return state.getType() instanceof WorldFluid fluid && fluid.handle == this;
        }

        /** The flowing state holding {@code amount} eighths of a block. */
        FluidState flowingState(int amount) {
            //? if >=26.4 {
            /*return source().getFlowing(amount);
            *///?} else {
            return flowing().getFlowing(amount, false);
            //?}
        }
    }

    private static final List<Handle> DECLARED = new ArrayList<>();
    private static final Map<String, DeferredRegister<Fluid>> FLUIDS = new HashMap<>();
    //? if neoforge && <26.4 {
    private static final Map<String, DeferredRegister<net.neoforged.neoforge.fluids.FluidType>> TYPES = new HashMap<>();
    //?} elif forge {
    /*private static final Map<String, DeferredRegister<net.minecraftforge.fluids.FluidType>> TYPES = new HashMap<>();
    *///?}

    /**
     * Declares {@code spec} under {@code namespace}. {@code block} is the mod's {@link FluidBlock} for it and
     * {@code bucket} its bucket ({@code null} for none); both are only read once registration has run.
     */
    public static synchronized Handle declare(String namespace, Spec spec, Supplier<? extends Block> block,
                                              @Nullable Supplier<? extends Item> bucket) {
        if (spec.still == null || spec.flowing == null) throw new IllegalArgumentException(spec.name + " has no sprites");
        if (spec.descriptionId == null) spec.name("fluid." + namespace + "." + spec.name, spec.name);
        DeferredRegister<Fluid> fluids = FLUIDS.computeIfAbsent(namespace,
                ns -> DeferredRegister.create(() -> Registries.FLUID, ns));
        Handle[] self = new Handle[1];
        //? if fabric {
        /*var attributes = new FabricFluidAttributes(spec.descriptionId(), spec.fallbackName(), spec.temperature(),
                spec.viscosity(), false);
        *///?}
        //? if fabric && >=26.4 {
        /*RegistryObject<WorldFluid> source = fluids.register(spec.name, () -> attributes.register(new WorldFluid.Source(self[0])));
        fluids.alias("flowing_" + spec.name, spec.name);
        Handle handle = new Handle(namespace, spec, block, bucket, source, source);
        *///?} elif >=26.4 {
        /*RegistryObject<WorldFluid> source = fluids.register(spec.name, () -> new WorldFluid.Source(self[0]));
        fluids.alias("flowing_" + spec.name, spec.name);
        Handle handle = new Handle(namespace, spec, block, bucket, source, source);
        *///?} elif fabric {
        /*RegistryObject<WorldFluid> source = fluids.register(spec.name, () -> attributes.register(new WorldFluid.Source(self[0])));
        RegistryObject<WorldFluid> flowing = fluids.register("flowing_" + spec.name,
                () -> attributes.register(new WorldFluid.Flowing(self[0])));
        Handle handle = new Handle(namespace, spec, block, bucket, source, flowing);
        *///?} else {
        RegistryObject<WorldFluid> source = fluids.register(spec.name, () -> new WorldFluid.Source(self[0]));
        RegistryObject<WorldFluid> flowing = fluids.register("flowing_" + spec.name, () -> new WorldFluid.Flowing(self[0]));
        Handle handle = new Handle(namespace, spec, block, bucket, source, flowing);
        //?}
        self[0] = handle;
        //? if neoforge && <26.4 {
        handle.type = TYPES.computeIfAbsent(namespace, ns -> DeferredRegister.create(
                () -> net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.FLUID_TYPES, ns))
                .register(spec.name, () -> new WorldFluidType(handle));
        //?} elif forge {
        /*handle.type = TYPES.computeIfAbsent(namespace, ns -> DeferredRegister.create(
                () -> net.minecraftforge.registries.ForgeRegistries.Keys.FLUID_TYPES, ns))
                .register(spec.name, () -> new WorldFluidType(handle));
        *///?}
        physicsTags(handle, spec.physics);
        DECLARED.add(handle);
        return handle;
    }

    /** Whether a water-physics fluid joins {@code minecraft:water}: only where nothing else moves entities in it. */
    public static final boolean VANILLA_WATER_TAG =
            //? if fabric && <26.1 {
            /*true;
            *///?} else {
            false;
            //?}

    /** Whether the tags 26.4 moves entities by are declared: {@code swimmable}, {@code entity_floatable}, {@code golemcore:lava_like}. */
    public static final boolean ENTITY_TAGS =
            //? if >=26.4 {
            /*true;
            *///?} else {
            false;
            //?}

    /** Whether a water-physics fluid joins {@code neoforge:dismounts_entities}, by which NeoForge 26.4 unseats riders. */
    public static final boolean DISMOUNT_TAG =
            //? if neoforge && >=26.4 {
            /*true;
            *///?} else {
            false;
            //?}

    /** The fluid tags of {@code physics}. Other mods take {@code minecraft:water} for real water, so it is only a fallback. */
    public static void physicsTags(Handle handle, Physics physics) {
        // From 26.4 flowing_<name> is an alias: naming it too would list the fluid twice.
        //? if >=26.4 {
        /*List<String> ids = List.of(handle.namespace + ":" + handle.spec.name);
        *///?} else {
        List<String> ids = List.of(handle.namespace + ":" + handle.spec.name, handle.namespace + ":flowing_" + handle.spec.name);
        //?}
        for (String fluid : ids) {
            if (physics == Physics.WATER) {
                Tags.member("fluid", "golemcore", "water_like", fluid);
                if (VANILLA_WATER_TAG) Tags.member("fluid", "minecraft", "water", fluid);
                if (ENTITY_TAGS) Tags.member("fluid", "minecraft", "swimmable", fluid);
                if (ENTITY_TAGS) Tags.member("fluid", "minecraft", "entity_floatable", fluid);
                if (DISMOUNT_TAG) Tags.member("fluid", "neoforge", "dismounts_entities", fluid);
            } else if (physics == Physics.LAVA) {
                Tags.member("fluid", "minecraft", "lava", fluid);
                if (ENTITY_TAGS) Tags.member("fluid", "golemcore", "lava_like", fluid);
            }
        }
    }

    /** 1.7's {@code Material.water}: vanilla water, or a world fluid with water physics. */
    public static boolean isWater(FluidState state) {
        return state.is(FluidTags.WATER) || state.getType() instanceof WorldFluid fluid && fluid.handle.spec.physics == Physics.WATER;
    }

    /** A no-physics world fluid, which entities treat as air. */
    public static boolean isAirToEntities(FluidState state) {
        return state.getType() instanceof WorldFluid fluid && fluid.handle.spec.physics == Physics.NONE;
    }

    /** Fabric 26.1 to 26.3: entities move through {@code golemcore:water_like} as through water. 26.4 asks the fluid. */
    public static void installEntityPhysics() {
        //? if fabric && >=26.1 && <26.4 {
        /*net.fabricmc.fabric.api.registry.fluid.EntityFluidInteractionRegistry.register(
                net.minecraft.tags.TagKey.create(Registries.FLUID, dev.golem.core.Ids.of("golemcore", "water_like")),
                net.fabricmc.fabric.api.registry.fluid.FluidBehavior.WATER_LIKE);
        *///?}
    }

    /** A vanilla bucket of {@code fluid}: places a source, and an empty bucket picks a source up again. */
    public static BucketItem bucket(Handle fluid, Item.Properties properties) {
        // Forge 1.20.1 registers items before fluids: there the bucket has to take its fluid lazily.
        //? if forge {
        /*return new BucketItem(fluid::source, properties);
        *///?} else {
        //? if >=26.4 {
        /*if (fluid.spec.physics == Physics.LAVA) return new LavaBucket(fluid.source(), properties);
        *///?}
        return new BucketItem(fluid.source(), properties);
        //?}
    }

    //? if >=26.4 {
    /*private static final class LavaBucket extends BucketItem {
        // 26.4 picks the lava empty sound by identity, not by #minecraft:lava.

        LavaBucket(Fluid fluid, Item.Properties properties) {
            super(fluid, properties);
        }

        @Override
        protected void playEmptySound(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos) {
            level.playSound(user, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(user, GameEvent.FLUID_PLACE, pos);
        }
    }
    *///?}

    static synchronized List<Handle> declared() {
        return List.copyOf(DECLARED);
    }

    /** Client init: how each loader draws every world fluid declared so far. */
    public static void installClient() {
        if (!dev.golem.core.platform.Platform.isClient()) return;
        WorldFluidsClient.install();
    }
}
