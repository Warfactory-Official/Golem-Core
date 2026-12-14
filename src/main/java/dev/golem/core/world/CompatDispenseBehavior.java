package dev.golem.core.world;

// TODO(dispense): 26.4 dispenses through the DISPENSE_BEHAVIOR item component; no 26.4 form yet.
//? if <26.4 {
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if >=1.20.5 {
import net.minecraft.core.dispenser.BlockSource;
//?} else {
/*import net.minecraft.core.BlockSource;
*///?}
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;

/** A dispenser behaviour written against a level, a position and a facing instead of {@code BlockSource}. */
public abstract class CompatDispenseBehavior extends DefaultDispenseItemBehavior {

    private static final DefaultDispenseItemBehavior VANILLA = new DefaultDispenseItemBehavior();

    /** The dispenser a behaviour is running for. */
    public final class Dispenser {
        private final BlockSource source;

        private Dispenser(BlockSource source) {
            this.source = source;
        }

        public ServerLevel level() {
            //? if >=1.20.5 {
            return source.level();
            //?} else {
            /*return source.getLevel();
            *///?}
        }

        public BlockPos pos() {
            //? if >=1.20.5 {
            return source.pos();
            //?} else {
            /*return source.getPos();
            *///?}
        }

        public Direction facing() {
            //? if >=1.20.5 {
            return source.state().getValue(DispenserBlock.FACING);
            //?} else {
            /*return source.getBlockState().getValue(DispenserBlock.FACING);
            *///?}
        }

        /** The default dispense, for a stack the behaviour declines. */
        public ItemStack vanilla(ItemStack stack) {
            return VANILLA.dispense(source, stack);
        }

        /**
         * Takes one item and gives {@code remainder} back: in its place when the stack empties, otherwise into
         * the dispenser or, if full, out into the world.
         */
        public ItemStack consumeWithRemainder(ItemStack stack, ItemStack remainder) {
            //? if >=1.21 {
            return CompatDispenseBehavior.this.consumeWithRemainder(source, stack, remainder);
            //?} else {
            /*stack.shrink(1);
            if (stack.isEmpty()) return remainder;
            if (!(source.getEntity() instanceof net.minecraft.world.level.block.entity.DispenserBlockEntity dispenser)
                    || dispenser.addItem(remainder) < 0) VANILLA.dispense(source, remainder);
            return stack;
            *///?}
        }
    }

    /** Dispenses {@code stack} and returns what remains in the slot. */
    protected abstract ItemStack compatDispense(Dispenser dispenser, ItemStack stack);

    @Override
    protected final ItemStack execute(BlockSource source, ItemStack stack) {
        return compatDispense(new Dispenser(source), stack);
    }
}
//?}
