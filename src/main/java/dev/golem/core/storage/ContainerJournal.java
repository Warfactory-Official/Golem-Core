package dev.golem.core.storage;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Rollback state for a slot container that loader item transfers move items through. NeoForge passes the transaction
 * to {@link Host}; Fabric's wrapper calls the plain setter ({@link #deferSetter}). Inert without loader transactions.
 */
public final class ContainerJournal<S> {

    private final Participant<S> participant;

    public ContainerJournal(Supplier<S> snapshot, Consumer<S> restore, Runnable commit) {
        this.participant = new Participant<>(snapshot, restore, commit);
    }

    /** Whether a loader transaction is in progress; a container should not advance its own state meanwhile. */
    public static boolean open() {
        //? if neoforge && >=1.21.11 {
        return net.neoforged.neoforge.transfer.transaction.Transaction.getLifecycle()
                != net.neoforged.neoforge.transfer.transaction.Transaction.Lifecycle.NONE;
        //?} elif fabric {
        /*return net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.isOpen();
        *///?} else {
        /*return false;
        *///?}
    }

    /** Takes a snapshot in the innermost open transaction; the restore runs if it aborts, the commit if it ends. */
    public void join() {
        //? if neoforge && >=1.21.11 {
        participant.updateSnapshots(net.neoforged.neoforge.transfer.transaction.Transaction.getCurrentOpenedTransaction());
        //?} elif fabric {
        /*participant.updateSnapshots(net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.getCurrentUnsafe());
        *///?}
    }

    /**
     * Fabric's setter: false outside a transaction, else joins it (if {@code joins}) and runs {@code write}, which must
     * have no side effects because Fabric replays setters on rollback and commit. Always false on NeoForge.
     */
    public boolean deferSetter(boolean joins, Runnable write) {
        //? if fabric {
        /*var lifecycle = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.getLifecycle();
        if (lifecycle == net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.Lifecycle.NONE) return false;
        if (lifecycle == net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.Lifecycle.OPEN && joins) join();
        write.run();
        return true;
        *///?} else {
        return false;
        //?}
    }

    /** Wraps NeoForge's {@code TransactionContext} for {@link Host#transferred}. */
    public record Scope(Object context) {}

    /** Joins the transaction a NeoForge container reports a transfer in. */
    public void join(Scope scope) {
        //? if neoforge && >=1.21.11 {
        participant.updateSnapshots((net.neoforged.neoforge.transfer.transaction.TransactionContext) scope.context());
        //?}
    }

    /** A container whose slots change inside NeoForge transactions; elsewhere nothing calls its two hooks. */
    public interface Host extends Container {

        /** The slot is set inside a transaction: store the stack without side effects, the journal rolls it back. */
        default void setItemInTransaction(int slot, ItemStack stack) {
            setItem(slot, stack);
        }

        /** {@code delta} items entered (positive) or left the slot inside {@code scope}. */
        default void transferred(int slot, int delta, Scope scope) {}

        //? if neoforge && >=1.21.11 {
        @Override
        default void setItem(int slot, ItemStack stack, boolean insideTransaction) {
            if (insideTransaction) setItemInTransaction(slot, stack);
            else setItem(slot, stack);
        }

        @Override
        default void onTransfer(int slot, int delta, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            transferred(slot, delta, new Scope(transaction));
        }
        //?}
    }

    //? if neoforge && >=1.21.11 {
    private static final class Participant<S> extends net.neoforged.neoforge.transfer.transaction.SnapshotJournal<S> {

        private final Supplier<S> snapshot;
        private final Consumer<S> restore;
        private final Runnable commit;

        Participant(Supplier<S> snapshot, Consumer<S> restore, Runnable commit) {
            this.snapshot = snapshot;
            this.restore = restore;
            this.commit = commit;
        }

        @Override protected S createSnapshot() { return snapshot.get(); }
        @Override protected void revertToSnapshot(S state) { restore.accept(state); }
        @Override protected void onRootCommit(S original) { commit.run(); }
    }
    //?} elif fabric {
    /*private static final class Participant<S> extends net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant<S> {

        private final Supplier<S> snapshot;
        private final Consumer<S> restore;
        private final Runnable commit;

        Participant(Supplier<S> snapshot, Consumer<S> restore, Runnable commit) {
            this.snapshot = snapshot;
            this.restore = restore;
            this.commit = commit;
        }

        @Override protected S createSnapshot() { return snapshot.get(); }
        @Override protected void readSnapshot(S state) { restore.accept(state); }
        @Override protected void onFinalCommit() { commit.run(); }
    }
    *///?} else {
    /*private static final class Participant<S> {

        Participant(Supplier<S> snapshot, Consumer<S> restore, Runnable commit) {}
    }
    *///?}
}
