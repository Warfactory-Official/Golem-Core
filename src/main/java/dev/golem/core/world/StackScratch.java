package dev.golem.core.world;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Values held on an {@code ItemStack} object outside its components, for state that changes every tick: changing one
 * resyncs no slot and bumps no menu state id. A copy of the stack gets its own copy of each value; saves and container
 * templates store each key's projection into components, which the network never reads. Values are side-local: a
 * dedicated server's never reach its clients, while singleplayer slot packets carry copies of the server's.
 */
public final class StackScratch {

    private static final List<Key<?>> KEYS = new CopyOnWriteArrayList<>();

    private StackScratch() {}

    public static final class Key<T> {
        private final int index;
        private final UnaryOperator<T> copier;
        private final BiFunction<ItemStack, T, ItemStack> save;

        private Key(int index, UnaryOperator<T> copier, BiFunction<ItemStack, T, ItemStack> save) {
            this.index = index;
            this.copier = copier;
            this.save = save;
        }
    }

    /** Implemented on {@code ItemStack} by Core. */
    public interface Holder {
        Object @Nullable [] golem$scratch();

        void golem$setScratch(Object @Nullable [] values);
    }

    /** {@code save} returns a copy whose components (the stack tag on 1.20.1) carry {@code value}, never changing {@code stack}. */
    public static synchronized <T> Key<T> key(UnaryOperator<T> copier, BiFunction<ItemStack, T, ItemStack> save) {
        Key<T> key = new Key<>(KEYS.size(), copier, save);
        KEYS.add(key);
        return key;
    }

    @SuppressWarnings("unchecked")
    public static <T> @Nullable T get(ItemStack stack, Key<T> key) {
        Object[] values = ((Holder) (Object) stack).golem$scratch();
        return values == null || key.index >= values.length ? null : (T) values[key.index];
    }

    public static <T> void set(ItemStack stack, Key<T> key, @Nullable T value) {
        Holder holder = (Holder) (Object) stack;
        Object[] values = holder.golem$scratch();
        if (values == null || values.length <= key.index) {
            if (value == null) return;
            values = values == null ? new Object[key.index + 1] : Arrays.copyOf(values, key.index + 1);
            holder.golem$setScratch(values);
        }
        values[key.index] = value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void copy(ItemStack from, ItemStack to) {
        Object[] values = ((Holder) (Object) from).golem$scratch();
        if (values == null || to.isEmpty()) return;
        Object[] copied = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null) copied[i] = ((UnaryOperator) KEYS.get(i).copier).apply(values[i]);
        }
        ((Holder) (Object) to).golem$setScratch(copied);
    }

    /** {@code stack}, or a copy whose components carry every value's projection. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ItemStack forSave(ItemStack stack) {
        Object[] values = ((Holder) (Object) stack).golem$scratch();
        if (values == null) return stack;
        ItemStack stored = stack;
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null) stored = (ItemStack) ((BiFunction) KEYS.get(i).save).apply(stored, values[i]);
        }
        return stored;
    }
}
