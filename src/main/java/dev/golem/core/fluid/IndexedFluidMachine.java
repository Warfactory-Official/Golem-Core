package dev.golem.core.fluid;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** A face backed by distinct tanks from one layout. Transactional transfers validate all targets before the first write. */
public interface IndexedFluidMachine extends FluidMachine {

    /** All faces sharing a key must be indexed. Replace the key and invalidate those faces when the layout changes. */
    @Override Object owner();

    /** Number of tanks in the owner's layout, including those hidden from this face. */
    int storageTanks();

    /** Maps a face-local tank to its stable, zero-based index in the owner's layout. All other methods take local indices. */
    int storageIndex(int tank);

    /** How much this tank accepts through this face, including room and any rate limit shared by its aliases. */
    default long demand(int tank, Fluid fluid) {
        return accepts(tank, fluid) ? capacity(tank) - amount(tank) : 0L;
    }

    /** How much this tank offers through this face, including contents and any rate limit shared by its aliases. */
    default long available(int tank, Fluid fluid) {
        return provides(tank, fluid) ? amount(tank) : 0L;
    }

    /** Inserts into this tank alone and returns the amount accepted. */
    long receive(int tank, Fluid fluid, long mb);

    /** Extracts from this tank alone and returns the amount given. */
    long give(int tank, Fluid fluid, long mb);

    @Override default long demand(Fluid fluid) { return move(fluid, Long.MAX_VALUE, true, true); }
    @Override default long available(Fluid fluid) { return move(fluid, Long.MAX_VALUE, false, true); }
    @Override default long receive(Fluid fluid, long mb) { return move(fluid, mb, true, false); }
    @Override default long give(Fluid fluid, long mb) { return move(fluid, mb, false, false); }

    private long move(Fluid fluid, long mb, boolean insert, boolean simulate) {
        if (!valid() || fluid == Fluids.EMPTY) return 0L;
        long moved = 0L;
        for (int tank = 0; tank < tanks() && moved < mb; tank++) {
            long amount = Math.min(mb - moved, insert ? demand(tank, fluid) : available(tank, fluid));
            if (amount <= 0L) continue;
            if (simulate) moved += amount;
            else moved += insert ? receive(tank, fluid, amount) : give(tank, fluid, amount);
        }
        return moved;
    }
}
