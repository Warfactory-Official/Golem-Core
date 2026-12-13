package dev.golem.core.world;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
//? if <1.21.11 {
/*import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
*///?}

/** A drink with a use-time container remainder. Subclasses may apply their effects before calling super at finish. */
public class CompatDrinkItem extends CompatItem {
    //? if <1.21.11 {
    /*private final Item remainder;
    *///?}

    public CompatDrinkItem(Properties properties, Item remainder) {
        super(CompatConsumables.usingConvertsTo(CompatConsumables.drink(properties), remainder));
        //? if <1.21.11 {
        /*this.remainder = remainder;
        *///?}
    }

    @Override
    protected UseAnimation compatUseAnimation(ItemStack stack) {
        return UseAnimation.DRINK;
    }

    //? if <1.21.11 {
    /*@Override
    protected InteractionResult compatUse(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand).getResult();
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player) {
            player.awardStat(Stats.ITEM_USED.get(this));
            CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
        }
        user.gameEvent(GameEvent.DRINK);
        int count = stack.getCount();
        ItemStacks.consume(stack, 1, user);
        if (stack.getCount() == count) return stack;
        var container = new ItemStack(remainder);
        if (stack.isEmpty()) return container;
        if (user instanceof ServerPlayer player && !player.getInventory().add(container)) player.drop(container, false);
        return stack;
    }
    *///?}
}
