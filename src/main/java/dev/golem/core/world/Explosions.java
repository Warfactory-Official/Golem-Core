package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Vanilla's explosion with the entity-damage factor of 1.7.10 (8, where later versions use 7). Block breaking,
 * particles, sounds and knockback are vanilla's own.
 */
public final class Explosions {

    private static final double LEGACY_FACTOR = 8.0D;

    private Explosions() {}

    /** One native callback context whose identity survives allocation and block processing. */
    public abstract static class Context
            //? if >=1.21.11 {
            implements Explosion
            //?} else {
            /*extends Explosion
            *///?}
    {
        protected Context(Level level, @Nullable Entity source, double x, double y, double z, float radius) {
            //? if >=1.21 && <1.21.11 {
            /*super(level, source, level.damageSources().explosion(source, sourceOwner(source)), null,
                    x, y, z, radius, false, BlockInteraction.DESTROY_WITH_DECAY,
                    ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
            *///?} elif <1.21 {
            /*super(level, source, level.damageSources().explosion(source, sourceOwner(source)), null,
                    x, y, z, radius, false, BlockInteraction.DESTROY_WITH_DECAY);
            *///?}
        }

        public abstract ServerLevel level();
        public abstract BlockInteraction getBlockInteraction();
        public abstract @Nullable Entity getDirectSourceEntity();
        public abstract float radius();
        public abstract Vec3 center();
        public abstract boolean canTriggerBlocks();
        public abstract boolean shouldAffectBlocklikeEntities();

        @Override
        public final @Nullable LivingEntity getIndirectSourceEntity() {
            return sourceOwner(getDirectSourceEntity());
        }

        private static @Nullable LivingEntity sourceOwner(@Nullable Entity source) {
            if (source instanceof PrimedTnt tnt) return tnt.getOwner();
            if (source instanceof LivingEntity living) return living;
            return source instanceof Projectile projectile && projectile.getOwner() instanceof LivingEntity owner ? owner : null;
        }

        public final float blockResistance(Level level, BlockPos pos, BlockState state) {
            var resistance = Math.max(state.getBlock().getExplosionResistance(), level.getFluidState(pos).getExplosionResistance());
            var source = getDirectSourceEntity();
            return source == null ? resistance
                    : source.getBlockExplosionResistance(this, level, pos, state, state.getFluidState(), resistance);
        }

        public final boolean blockExplodes(Level level, BlockPos pos, BlockState state, float power) {
            var source = getDirectSourceEntity();
            return source == null || source.shouldBlockExplode(this, level, pos, state, power);
        }

        //? if <1.21.11 {
        /*@Override
        public final boolean interactsWithBlocks() {
            return getBlockInteraction() != BlockInteraction.KEEP;
        }
        *///?}

        //? if <1.21 {
        /*@Override
        public final DamageSource getDamageSource() {
            return level().damageSources().explosion(getDirectSourceEntity(), getIndirectSourceEntity());
        }
        *///?}
    }

    /**
     * Vanilla's step for one block an explosion reaches, with the drops handed to {@code drops}: 1.21's
     * {@code onExplosionHit}, spelled out as 1.20.1's {@code finalizeExplosion} before it. Before 1.21 a
     * {@link CompatBlock} drops into the world instead.
     */
    public static void hitBlock(ServerLevel level, BlockPos pos, BlockState state, Explosion explosion,
                                BiConsumer<ItemStack, BlockPos> drops) {
        //? if >=1.21 {
        state.onExplosionHit(level, pos, explosion, drops);
        //?} else {
        /*if (state.getBlock() instanceof CompatBlock compat) {
            compat.forwardExplosionHit(state, level, pos, explosion, drops);
            return;
        }
        if (state.isAir()) return;
        //? if forge {
        /^boolean dropping = state.canDropFromExplosion(level, pos, explosion);
        ^///?} else {
        boolean dropping = state.getBlock().dropFromExplosion(explosion);
        //?}
        if (dropping) {
            net.minecraft.world.level.storage.loot.LootParams.Builder loot =
                    new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, ItemStack.EMPTY)
                            .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY,
                                    state.hasBlockEntity() ? level.getBlockEntity(pos) : null)
                            .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,
                                    explosion.getDirectSourceEntity());
            // The radius is what makes survives_explosion keep 1 in r of the drops. A Context answers its own values.
            Context context = explosion instanceof Context own ? own : null;
            Explosion.BlockInteraction interaction = context != null ? context.getBlockInteraction() : explosion.blockInteraction;
            if (interaction == Explosion.BlockInteraction.DESTROY_WITH_DECAY) {
                loot.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.EXPLOSION_RADIUS,
                        context != null ? context.radius() : explosion.radius);
            }
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY,
                    explosion.getIndirectSourceEntity() instanceof net.minecraft.world.entity.player.Player);
            state.getDrops(loot).forEach(stack -> drops.accept(stack, pos));
        }
        //? if forge {
        /^state.onBlockExploded(level, pos, explosion);
        ^///?} else {
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        state.getBlock().wasExploded(level, pos, explosion);
        //?}
        *///?}
    }

    /** {@link Level#explode} without fire, with 1.7 damage. */
    public static void explode(Level level, @Nullable Entity source, double x, double y, double z, float radius,
                               Level.ExplosionInteraction interaction) {
        explode(level, source, null, x, y, z, radius, false, interaction);
    }

    public static void explode(Level level, @Nullable Entity source, double x, double y, double z, float radius,
                               boolean fire, Level.ExplosionInteraction interaction) {
        explode(level, source, null, x, y, z, radius, fire, interaction);
    }

    /**
     * {@code owner} is the entity credited for the damage; it defaults to the source when that is living, or to
     * the shooter when the source is a projectile.
     */
    public static void explode(Level level, @Nullable Entity source, @Nullable LivingEntity owner, double x, double y,
                               double z, float radius, boolean fire, Level.ExplosionInteraction interaction) {
        explode(level, source, owner, null, x, y, z, radius, fire, interaction);
    }

    /** {@code responsible} overrides the {@link Protection.Source} otherwise derived from {@code source}. */
    public static void explode(Level level, @Nullable Entity source, @Nullable LivingEntity owner,
                               Protection.@Nullable Source responsible, double x, double y, double z, float radius,
                               boolean fire, Level.ExplosionInteraction interaction) {
        if (!(level instanceof ServerLevel server)) {
            level.explode(source, x, y, z, radius, fire, interaction);
            return;
        }
        //? if >=1.21.1 {
        DamageSource damage = owner == null ? null : level.damageSources().explosion(source, owner);
        level.explode(source, damage, new LegacyDamage(server, source, responsible), x, y, z, radius, fire, interaction);
        //?} else {
        /*Guarded guard = Protection.active() ? new Guarded(server, source, responsible) : null;
        java.util.List<Hit> hits = new java.util.ArrayList<>();
        // No damage hook here: vanilla hurts with the 7 factor and opens the invulnerability window, and a second
        // hurt with the 8 factor deals the difference.
        float reach = radius * 2.0F;
        net.minecraft.world.phys.Vec3 centre = new net.minecraft.world.phys.Vec3(x, y, z);
        for (Entity entity : level.getEntities(source, new net.minecraft.world.phys.AABB(x - reach - 1.0D,
                y - reach - 1.0D, z - reach - 1.0D, x + reach + 1.0D, y + reach + 1.0D, z + reach + 1.0D))) {
            if (!(entity instanceof LivingEntity living)) continue;
            double scaled = Math.sqrt(entity.distanceToSqr(centre)) / reach;
            if (scaled > 1.0D) continue;
            if (guard != null && !guard.mayHarm(living)) continue;
            double exposed = (1.0D - scaled) * seenPercent(level, centre, entity);
            hits.add(new Hit(living, (float) (int) ((exposed * exposed + exposed) / 2.0D * LEGACY_FACTOR * reach + 1.0D)));
        }

        if (guard == null) {
            level.explode(source, x, y, z, radius, fire, interaction);
        } else {
            DamageEvents.install();
            Guarded outer = BLASTING.get();
            BLASTING.set(guard);
            try {
                level.explode(source, null, guard, x, y, z, radius, fire, interaction);
            } finally {
                if (outer == null) BLASTING.remove();
                else BLASTING.set(outer);
            }
        }

        LivingEntity credited = owner != null ? owner : source instanceof LivingEntity living ? living
                : source instanceof net.minecraft.world.entity.projectile.Projectile projectile
                        && projectile.getOwner() instanceof LivingEntity shooter ? shooter : null;
        DamageSource damage = level.damageSources().explosion(source, credited);
        for (Hit hit : hits) {
            if (hit.entity.isAlive() && hit.entity.invulnerableTime > 10) Compat.hurt(hit.entity, server, damage, hit.damage);
        }
        *///?}
    }

    /** Vetoes block destruction and entity damage that {@link Protection} providers deny. */
    private static class Guarded extends ExplosionDamageCalculator {
        private final Level level;
        private final Protection.Source source;
        private final Protection.Gate gate;

        Guarded(Level level, @Nullable Entity source, Protection.@Nullable Source responsible) {
            this.level = level;
            this.source = responsible != null ? responsible : Protection.Source.of(source);
            this.gate = Protection.gate(level, this.source, Protection.Cause.EXPLOSION);
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter getter, BlockPos pos, BlockState state,
                                          float power) {
            return gate.mayAlter(pos);
        }

        boolean mayHarm(Entity entity) {
            return Protection.mayHarm(level, entity, source, Protection.Hazard.BLAST);
        }

        //? if >=1.21 {
        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
            return mayHarm(entity);
        }
        //?}
    }

    // 1.20.1's calculator cannot refuse entity damage, so a guarded blast cancels the attack instead.
    //? if <1.21 {
    /*private static final ThreadLocal<Guarded> BLASTING = new ThreadLocal<>();

    static {
        DamageEvents.onAttack(event -> {
            Guarded guard = BLASTING.get();
            if (guard != null && event.source().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                    && !guard.mayHarm(event.entity())) event.cancel();
        });
    }
    *///?}

    //? if >=1.21.1 {
    private static final class LegacyDamage extends Guarded {
        LegacyDamage(Level level, @Nullable Entity source, Protection.@Nullable Source responsible) {
            super(level, source, responsible);
        }

        // One hurt carries the final 1.7 damage.
        //? if >=1.21.11 {
        @Override
        public float getEntityDamageAmount(Explosion explosion, Entity entity, float seen) {
            return legacyAmount(explosion, entity, seen);
        }
        //?} else {
        /*@Override
        public float getEntityDamageAmount(Explosion explosion, Entity entity) {
            return legacyAmount(explosion, entity, Explosion.getSeenPercent(explosion.center(), entity));
        }
        *///?}

        private static float legacyAmount(Explosion explosion, Entity entity, float seen) {
            float reach = explosion.radius() * 2.0F;
            double scaled = Math.sqrt(entity.distanceToSqr(explosion.center())) / reach;
            double exposed = (1.0D - scaled) * seen;
            return (int) ((exposed * exposed + exposed) / 2.0D * LEGACY_FACTOR * reach + 1.0D);
        }
    }
    //?} else {
    /*
    private static double seenPercent(Level level, net.minecraft.world.phys.Vec3 centre, Entity entity) {
        // The share of the entity box that the blast centre can see, sampled like vanilla.
        net.minecraft.world.phys.AABB box = entity.getBoundingBox();
        double xs = 1.0D / ((box.maxX - box.minX) * 2.0D + 1.0D);
        double ys = 1.0D / ((box.maxY - box.minY) * 2.0D + 1.0D);
        double zs = 1.0D / ((box.maxZ - box.minZ) * 2.0D + 1.0D);
        double xOffset = (1.0D - Math.floor(1.0D / xs) * xs) / 2.0D;
        double zOffset = (1.0D - Math.floor(1.0D / zs) * zs) / 2.0D;
        int seen = 0;
        int total = 0;
        for (double xx = 0.0D; xx <= 1.0D; xx += xs) {
            for (double yy = 0.0D; yy <= 1.0D; yy += ys) {
                for (double zz = 0.0D; zz <= 1.0D; zz += zs) {
                    net.minecraft.world.phys.Vec3 sample = new net.minecraft.world.phys.Vec3(
                            net.minecraft.util.Mth.lerp(xx, box.minX, box.maxX) + xOffset,
                            net.minecraft.util.Mth.lerp(yy, box.minY, box.maxY),
                            net.minecraft.util.Mth.lerp(zz, box.minZ, box.maxZ) + zOffset);
                    if (!Raycasts.isObstructed(level, sample, centre, entity)) seen++;
                    total++;
                }
            }
        }
        return total == 0 ? 0.0D : (double) seen / total;
    }

    private record Hit(LivingEntity entity, float damage) {}
    *///?}
}
