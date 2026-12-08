package dev.golem.core.data;

import com.mojang.serialization.Codec;
import java.util.function.Consumer;

/** One declared field's value on one holder, from {@link BlockFields} or {@link EntityFields#of}. */
public interface FieldValue<T> {

    String key();

    Codec<T> codec();

    T get();

    /** Sets the value; a change saves and syncs it as declared and tells the listeners. */
    void set(T value);

    /** Calls {@code listener} on every change, on the side that sees it; the returned runnable stops it. */
    Runnable listen(Consumer<? super T> listener);
}
