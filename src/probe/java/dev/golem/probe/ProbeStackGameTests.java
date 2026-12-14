package dev.golem.probe;

import dev.golem.core.world.StackScratch;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** {@link StackScratch}: copies take their own value, and a persistent save carries the value's projection. */
final class ProbeStackGameTests {

    private ProbeStackGameTests() {}

    private static final StackScratch.Key<int[]> WEAR = StackScratch.key(int[]::clone, (stack, value) -> {
        ItemStack copy = stack.copy();
        copy.setDamageValue(value[0]);
        return copy;
    });

    static void scratch(GameTestHelper helper) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        StackScratch.set(stack, WEAR, new int[] {7});

        ItemStack copy = stack.copy();
        int[] copied = StackScratch.get(copy, WEAR);
        helper.assertTrue(copied != null && copied[0] == 7, "a copy did not take the value");
        copied[0] = 9;
        helper.assertTrue(StackScratch.get(stack, WEAR)[0] == 7, "a copy shares the original's value");
        helper.assertTrue(stack.getDamageValue() == 0, "the value reached the stack's own components");

        //? if >=1.20.5 {
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        net.minecraft.nbt.Tag saved = dev.golem.core.data.Codecs.orThrow(ItemStack.CODEC.encodeStart(ops, stack));
        ItemStack loaded = dev.golem.core.data.Codecs.orThrow(ItemStack.CODEC.parse(ops, saved));
        //?} else {
        /*ItemStack loaded = ItemStack.of(stack.save(new net.minecraft.nbt.CompoundTag()));
        *///?}
        helper.assertTrue(loaded.getDamageValue() == 7, "the save did not carry the projection: " + loaded.getDamageValue());
        //? if >=26.1 {
        helper.assertTrue(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(stack).create().getDamageValue() == 7,
                "a container template did not carry the projection");
        //?}
        helper.succeed();
    }
}
