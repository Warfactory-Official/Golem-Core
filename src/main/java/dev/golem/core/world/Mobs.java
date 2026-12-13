package dev.golem.core.world;

import java.util.function.Consumer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.UseItemGoal;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.11 {
import net.minecraft.world.entity.animal.fox.Fox;
//?} else {
/*import net.minecraft.world.entity.animal.Fox;
*///?}

/**
 * Access to a mob's AI goals from outside its class.
 *
 * <p>{@code Mob.goalSelector} is protected in vanilla. NeoForge and Forge publicize it with their own
 * access transformers; Fabric does not, so Core widens it (golemcore*.accesswidener). No vanilla or
 * loader API adds a goal to an existing mob from outside, which is why a widener is used here.
 */
public final class Mobs {

    private Mobs() {}

    public static ItemStack usedItem(UseItemGoal<?> goal) {
        return goal.item;
    }

    public static void foxSleepCountdown(Goal goal, int countdown) {
        ((Fox.SleepGoal) goal).countdown = countdown;
    }

    public static boolean foxHasShelter(Goal goal) {
        return ((Fox.FoxBehaviorGoal) goal).hasShelter();
    }

    public static boolean foxAlertable(Goal goal) {
        return ((Fox.FoxBehaviorGoal) goal).alertable();
    }

    /**
     * Performs a single conversion with equipment and loot pickup disabled. The loader may veto the conversion.
     * Its post event and {@code after} observe the transferred state before the replacement enters the world.
     * Returns null on veto, for a removed source, or when the replacement cannot be created.
     */
    public static <T extends Mob> @org.jspecify.annotations.Nullable T convert(Mob original, EntityType<T> type,
                                                                            Consumer<T> after) {
        //? if neoforge {
        if (!net.neoforged.neoforge.event.EventHooks.canLivingConvert(original, type, ignored -> {})) return null;
        //?} elif forge {
        /*if (!net.minecraftforge.event.ForgeEventFactory.canLivingConvert(original, type, ignored -> {})) return null;
        *///?}
        //? if >=1.21.11 {
        return original.convertTo(type, net.minecraft.world.entity.ConversionParams.single(original, false, false),
                replacement -> {
                    //? if neoforge {
                    net.neoforged.neoforge.event.EventHooks.onLivingConvert(original, replacement);
                    //?}
                    after.accept(replacement);
                });
        //?} else {
        /*if (original.isRemoved()) return null;
        T replacement = type.create(original.level());
        if (replacement == null) return null;
        copySingleConversionState(original, replacement);
        //? if neoforge {
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(original, replacement);
        //?} elif forge {
        /^net.minecraftforge.event.ForgeEventFactory.onLivingConvert(original, replacement);
        ^///?}
        after.accept(replacement);
        if (original.level() instanceof net.minecraft.server.level.ServerLevel server) {
            //? if fabric {
            /^net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.MOB_CONVERSION.invoker()
                    .onConversion(original, replacement, false);
            ^///?}
            server.addFreshEntity(replacement);
        }
        original.discard();
        return replacement;
        *///?}
    }

    //? if <1.21.11 {
    /*private static void copySingleConversionState(Mob from, Mob to) {
        to.copyPosition(from);
        to.setDeltaMovement(from.getDeltaMovement());
        var passenger = from.getFirstPassenger();
        if (passenger != null) {
            passenger.stopRiding();
            passenger.boardingCooldown = 0;
            for (var previous : to.getPassengers()) {
                previous.stopRiding();
                previous.discard();
            }
            passenger.startRiding(to);
        }
        var vehicle = from.getVehicle();
        if (vehicle != null) {
            from.stopRiding();
            to.startRiding(vehicle);
        }
        to.fallDistance = from.fallDistance;
        to.setSharedFlag(7, from.isFallFlying());
        to.lastHurtByPlayerTime = from.lastHurtByPlayerTime;
        to.hurtTime = from.hurtTime;
        to.yBodyRot = from.yBodyRot;
        to.setOnGround(from.onGround());
        from.getSleepingPos().ifPresent(to::setSleepingPos);
        var leash = from.getLeashHolder();
        if (leash != null) to.setLeashedTo(leash, true);

        for (var effect : from.getActiveEffects()) to.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect));
        to.setAbsorptionAmount(from.getAbsorptionAmount());
        to.setBaby(from.isBaby());
        if (from instanceof net.minecraft.world.entity.AgeableMob old && to instanceof net.minecraft.world.entity.AgeableMob young) {
            young.setAge(old.getAge());
            young.forcedAge = old.forcedAge;
            young.forcedAgeTimer = old.forcedAgeTimer;
        }
        var angryAt = net.minecraft.world.entity.ai.memory.MemoryModuleType.ANGRY_AT;
        if (from.getBrain().hasMemoryValue(angryAt)) to.getBrain().setMemory(angryAt, from.getBrain().getMemory(angryAt));

        to.setLeftHanded(from.isLeftHanded());
        to.setNoAi(from.isNoAi());
        if (from.isPersistenceRequired()) to.setPersistenceRequired();
        to.setCustomName(from.getCustomName());
        to.setCustomNameVisible(from.isCustomNameVisible());
        to.setSharedFlagOnFire(from.isOnFire());
        to.setInvulnerable(from.isInvulnerable());
        to.setNoGravity(from.isNoGravity());
        to.setPortalCooldown(from.getPortalCooldown());
        to.setSilent(from.isSilent());
        from.getTags().forEach(to::addTag);
        var scoreboard = from.level().getScoreboard();
        var team = scoreboard.getPlayersTeam(from.getStringUUID());
        if (team != null) {
            scoreboard.addPlayerToTeam(to.getStringUUID(), team);
            scoreboard.removePlayerFromTeam(from.getStringUUID(), team);
        }
        if (from instanceof net.minecraft.world.entity.monster.Zombie old && old.canBreakDoors()
                && to instanceof net.minecraft.world.entity.monster.Zombie zombie) zombie.setCanBreakDoors(true);
    }
    *///?}

    /** The mob's goal selector, for adding or inspecting goals on mobs this mod did not create. */
    public static GoalSelector goals(Mob mob) {
        return mob.goalSelector;
    }
}
