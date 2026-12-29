package dev.golem.core.fluid;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * What a transactional peer (26.1 NeoForge's transfer API, Fabric's Transfer API) has moved across one
 * machine and not yet committed, in mB.
 *
 * <p>Nothing reaches the machine before the outermost transaction commits. A transactional peer
 * <em>simulates</em> by opening a transaction and aborting it, so applying at stage time would fire every
 * machine-level side effect once per probe. {@link FluidMachine#receive}/{@link FluidMachine#give} therefore
 * run in {@link #commit}, and everything before it is arithmetic over the machine's own reads.
 *
 * <p>One staging per {@linkplain FluidMachine#owner owner}, shared by every face of it: two faces asked in one
 * transaction must not each be told the whole demand. Except for indexed machines the commit routes by fluid, so a
 * tank already holding a staged crossing of one fluid cannot take another in the same transaction, and no fluid
 * is staged where the machine could also route another fluid's staged insert.
 */
final class FluidStaging {

    private final long[] delta;
    private final @Nullable Fluid[] staged;
    private final List<Crossing> crossings = new ArrayList<>();

    private record Crossing(FluidMachine face, int tank, int slot, Fluid fluid, long amount) {}

    FluidStaging(int tanks) {
        this.delta = new long[tanks];
        this.staged = new Fluid[tanks];
    }

    /**
     * The per-owner record a transactional backend keeps ({@code J} wraps a staging in that loader's journal
     * type), rebuilt when the owner's tank count changed.
     */
    static <J> J perOwner(Map<Object, WeakReference<J>> all, FluidMachine face,
                          ToIntFunction<J> tanksOf, IntFunction<J> create) {
        synchronized (all) {
            Object owner = face.owner();
            WeakReference<J> ref = all.get(owner);
            J journal = ref == null ? null : ref.get();
            int tanks = storageTanks(face);
            if (journal == null || tanksOf.applyAsInt(journal) != tanks) {
                // weak: a strong value would pin the block entity, and with it its level
                all.put(owner, new WeakReference<>(journal = create.apply(tanks)));
            }
            return journal;
        }
    }

    int tanks() {
        return delta.length;
    }

    private static int storageTanks(FluidMachine face) {
        return face instanceof IndexedFluidMachine indexed ? indexed.storageTanks() : face.tanks();
    }

    private static int slot(FluidMachine face, int tank) {
        return face instanceof IndexedFluidMachine indexed ? indexed.storageIndex(tank) : tank;
    }

    private boolean inRange(FluidMachine face, int tank) {
        if (face instanceof IndexedFluidMachine indexed)
            return tank >= 0 && tank < face.tanks() && indexed.storageTanks() == delta.length;
        return tank >= 0 && tank < delta.length && face.tanks() == delta.length;
    }

    /** The fluid a peer reads at {@code tank}: the tank's own, or what is staged into an empty one. */
    Fluid fluid(FluidMachine face, int tank) {
        if (!inRange(face, tank)) return Fluids.EMPTY;
        if (amount(face, tank) <= 0L) return Fluids.EMPTY;
        Fluid content = face.fluid(tank);
        if (content != Fluids.EMPTY) return content;
        Fluid pending = staged[slot(face, tank)];
        return pending != null ? pending : Fluids.EMPTY;
    }

    long amount(FluidMachine face, int tank) {
        if (!inRange(face, tank)) return 0L;
        return Math.max(0L, face.amount(tank) + delta[slot(face, tank)]);
    }

    long capacity(FluidMachine face, int tank) {
        return inRange(face, tank) ? face.capacity(tank) : 0L;
    }

    private boolean addressable(FluidMachine face, int tank, Fluid fluid, boolean inserts) {
        if (!inRange(face, tank) || !face.valid() || fluid == Fluids.EMPTY) return false;
        if (!(inserts ? face.accepts(tank, fluid) : face.provides(tank, fluid))) return false;
        Fluid pending = staged[slot(face, tank)];
        return pending == null || pending == fluid;
    }

    /** A fluid-routed machine shares one budget for the fluid across all its tanks. */
    private long stagedFor(Fluid fluid, boolean inserts) {
        long total = 0L;
        for (int i = 0; i < delta.length; i++) {
            if (staged[i] != fluid) continue;
            if (inserts ? delta[i] > 0L : delta[i] < 0L) total += Math.abs(delta[i]);
        }
        return total;
    }

    /**
     * Whether a tank {@code fluid} reaches through {@code face} would also take another fluid's staged insert: the
     * commit routes each by fluid alone, so whichever lands first can fill the room the other was promised.
     */
    private boolean contended(FluidMachine face, Fluid fluid) {
        for (Crossing crossing : crossings) {
            if (crossing.amount() <= 0L || crossing.fluid() == fluid) continue;
            for (int i = 0; i < delta.length; i++) {
                if (face.accepts(i, fluid) && crossing.face().accepts(i, crossing.fluid())) return true;
            }
        }
        return false;
    }

    /** mB of {@code fluid} {@code tank} would take now, staged crossings already deducted. */
    long insertable(FluidMachine face, int tank, Fluid fluid) {
        if (!addressable(face, tank, fluid, true)) return 0L;
        if (face instanceof IndexedFluidMachine indexed)
            return Math.max(0L, indexed.demand(tank, fluid) - Math.max(0L, delta[indexed.storageIndex(tank)]));
        if (contended(face, fluid)) return 0L;
        long room = face.capacity(tank) - face.amount(tank) - delta[tank];
        long demand = face.demand(fluid) - stagedFor(fluid, true);
        return Math.max(0L, Math.min(room, demand));
    }

    /** mB of {@code fluid} {@code tank} would give now, staged crossings already deducted. */
    long extractable(FluidMachine face, int tank, Fluid fluid) {
        if (!addressable(face, tank, fluid, false)) return 0L;
        if (face instanceof IndexedFluidMachine indexed)
            return Math.max(0L, indexed.available(tank, fluid) - Math.max(0L, -delta[indexed.storageIndex(tank)]));
        long held = face.amount(tank) + delta[tank];
        long offered = face.available(fluid) - stagedFor(fluid, false);
        return Math.max(0L, Math.min(held, offered));
    }

    long stageInsert(FluidMachine face, int tank, Fluid fluid, long maxMb) {
        if (maxMb <= 0L) return 0L;
        long accepted = Math.min(maxMb, insertable(face, tank, fluid));
        if (accepted <= 0L) return 0L;
        recordCrossing(face, tank, fluid, accepted);
        return accepted;
    }

    long stageExtract(FluidMachine face, int tank, Fluid fluid, long maxMb) {
        if (maxMb <= 0L) return 0L;
        long given = Math.min(maxMb, extractable(face, tank, fluid));
        if (given <= 0L) return 0L;
        recordCrossing(face, tank, fluid, -given);
        return given;
    }

    private void recordCrossing(FluidMachine face, int tank, Fluid fluid, long amount) {
        int slot = slot(face, tank);
        delta[slot] += amount;
        staged[slot] = fluid;
        // Preserve the crossing order when faces share a tank, including when its direction reverses.
        int lastIndex = crossings.size() - 1;
        if (lastIndex >= 0) {
            Crossing last = crossings.get(lastIndex);
            if (last.face() == face && last.tank() == tank) {
                long combined = last.amount() + amount;
                if (combined == 0L) {
                    crossings.remove(lastIndex);
                    if (face instanceof IndexedFluidMachine && !stagedOn(slot)) staged[slot] = null;
                } else crossings.set(lastIndex, new Crossing(face, tank, slot, fluid, combined));
                return;
            }
        }
        crossings.add(new Crossing(face, tank, slot, fluid, amount));
    }

    /** Stages across every tank in order, as a sideless (non-indexed) insert does. */
    long stageInsertAny(FluidMachine face, Fluid fluid, long maxMb) {
        long moved = 0L;
        for (int i = 0, n = face.tanks(); i < n && moved < maxMb; i++) moved += stageInsert(face, i, fluid, maxMb - moved);
        return moved;
    }

    long stageExtractAny(FluidMachine face, Fluid fluid, long maxMb) {
        long moved = 0L;
        for (int i = 0, n = face.tanks(); i < n && moved < maxMb; i++) moved += stageExtract(face, i, fluid, maxMb - moved);
        return moved;
    }

    record Saved(long[] delta, @Nullable Fluid[] staged, List<Crossing> crossings) {}

    Saved save() {
        return new Saved(delta.clone(), staged.clone(), List.copyOf(crossings));
    }

    void restore(Saved saved) {
        System.arraycopy(saved.delta(), 0, delta, 0, delta.length);
        System.arraycopy(saved.staged(), 0, staged, 0, staged.length);
        crossings.clear();
        crossings.addAll(saved.crossings());
    }

    // Indexed faces promise an exact destination. Check the entire layout before the first write.
    private void validateIndexed() {
        long[] balance = new long[delta.length];
        for (Crossing crossing : crossings) {
            IndexedFluidMachine face = (IndexedFluidMachine) crossing.face();
            int tank = crossing.tank();
            if (!face.valid() || !inRange(face, tank) || face.storageIndex(tank) != crossing.slot())
                throw new IllegalStateException("Indexed fluid layout retired during transaction");
            balance[crossing.slot()] += crossing.amount();
            long next = balance[crossing.slot()];
            boolean insert = crossing.amount() > 0L;
            Fluid fluid = crossing.fluid();
            if (insert ? !face.accepts(tank, fluid) || next > face.demand(tank, fluid)
                    : !face.provides(tank, fluid) || -next > face.available(tank, fluid))
                throw new IllegalStateException("Indexed fluid storage changed during transaction at tank " + crossing.slot());
        }
    }

    /**
     * Applies the staged crossings in staging order, each through the machine's own entry or exit point on the face
     * that staged it, then clears. Each figure was clamped against the reads the machine answers now, so a short
     * commit means a gate moved mid-transaction, never an arithmetic slip. The peer's transaction is final here (no
     * loader lets a commit callback abort it), so an ordinary retired face is skipped. An indexed layout instead
     * rejects a retired or changed target before applying any of its crossings.
     * A crossing leaves the staging as it is applied: a transfer started from inside an entry point (NeoForge lets a
     * root commit open another root transaction) stages against what is still pending, and this loop applies it.
     */
    void commit() {
        FluidMachine applied = null;
        try {
            if (!crossings.isEmpty() && crossings.get(0).face() instanceof IndexedFluidMachine) validateIndexed();
            while (!crossings.isEmpty()) {
                Crossing crossing = crossings.remove(0);
                int slot = crossing.slot();
                delta[slot] -= crossing.amount();
                if (!stagedOn(slot)) staged[slot] = null;
                FluidMachine face = crossing.face();
                if (face instanceof IndexedFluidMachine indexed) {
                    long moved = crossing.amount() > 0L
                            ? indexed.receive(crossing.tank(), crossing.fluid(), crossing.amount())
                            : indexed.give(crossing.tank(), crossing.fluid(), -crossing.amount());
                    if (moved != Math.abs(crossing.amount()))
                        throw new IllegalStateException("Indexed fluid transfer refused at tank " + slot);
                } else {
                    if (!face.valid()) continue;
                    if (crossing.amount() > 0L) face.receive(crossing.fluid(), crossing.amount());
                    else face.give(crossing.fluid(), -crossing.amount());
                }
                applied = face;
            }
        } finally {
            clear();
        }
        if (applied != null) applied.changed();
    }

    private boolean stagedOn(int slot) {
        for (Crossing crossing : crossings) if (crossing.slot() == slot) return true;
        return false;
    }

    /** Drops every staged crossing without applying it. */
    void clear() {
        Arrays.fill(delta, 0L);
        Arrays.fill(staged, null);
        crossings.clear();
    }

    // --- the simulate-flag loaders (1.21.1 NeoForge, 1.20.1 Forge): no transaction, so nothing is staged ---

    /** mB of {@code fluid} the machine would take through {@code face}, over every accepting tank. */
    static long insertableNow(FluidMachine face, Fluid fluid) {
        if (!face.valid() || fluid == Fluids.EMPTY) return 0L;
        long room = 0L;
        for (int i = 0; i < face.tanks(); i++) {
            if (face.accepts(i, fluid)) room += Math.max(0L, face.capacity(i) - face.amount(i));
        }
        return Math.max(0L, Math.min(room, face.demand(fluid)));
    }

    /** mB of {@code fluid} the machine would give through {@code face}, over every providing tank. */
    static long extractableNow(FluidMachine face, Fluid fluid) {
        if (!face.valid() || fluid == Fluids.EMPTY) return 0L;
        long held = 0L;
        for (int i = 0; i < face.tanks(); i++) {
            if (face.provides(i, fluid)) held += Math.max(0L, face.amount(i));
        }
        return Math.max(0L, Math.min(held, face.available(fluid)));
    }

    /** Inserts at once, clamped to {@link #insertableNow}; returns what the machine took. */
    static long insertNow(FluidMachine face, Fluid fluid, long maxMb, boolean simulate) {
        long amount = Math.min(maxMb, insertableNow(face, fluid));
        if (amount <= 0L) return 0L;
        if (simulate) return amount;
        long taken = face.receive(fluid, amount);
        if (taken > 0L) face.changed();
        return taken;
    }

    /** Extracts at once, clamped to {@link #extractableNow}; returns what the machine gave. */
    static long extractNow(FluidMachine face, Fluid fluid, long maxMb, boolean simulate) {
        long amount = Math.min(maxMb, extractableNow(face, fluid));
        if (amount <= 0L) return 0L;
        if (simulate) return amount;
        long given = face.give(fluid, amount);
        if (given > 0L) face.changed();
        return given;
    }
}
