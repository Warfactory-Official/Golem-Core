package dev.golem.core.data;

import com.mojang.serialization.Codec;
import dev.golem.core.Ids;
import dev.golem.core.net.GolemCodec;
import dev.golem.core.net.GolemNetwork;
import dev.golem.core.net.GolemPayload;
import dev.golem.core.platform.Lifecycle;
import dev.golem.core.platform.Platform;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Fields a block entity declares once and Core keeps: saved with the block entity, sent to every player tracking it
 * when they change (in one payload per block entity at the end of the server tick, and whole in the chunk's update
 * tag), or both. Declare them in the constructor through {@link CompatBlockEntity#fields()}:
 * {@code Field<Integer> energy = fields().add("energy", Codec.INT, 0).saved().synced();}. Values travel and save
 * through their codec, so a key is a save format: never rename one. Call {@link #install} while the mod constructs.
 */
public final class BlockFields {

    /** The synced fields' values in the update tag. */
    static final String SYNCED = "golem_synced";
    private static final Set<BlockFields> DIRTY = Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean installed;

    private final CompatBlockEntity owner;
    private final Map<String, Field<?>> fields = new LinkedHashMap<>();

    BlockFields(CompatBlockEntity owner) {
        this.owner = owner;
    }

    /** Declares the payload and the end-of-tick flush; once, on both sides, while the mod constructs. */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        GolemNetwork.declarePlayToClient(Payload.CODEC);
        if (Platform.isClient()) {
            GolemNetwork.registerPlayToClient(Payload.CODEC, (payload, context) -> {
                if (context == null || context.level() == null) return;
                if (context.level().getBlockEntity(payload.pos()) instanceof CompatBlockEntity entity && entity.hasFields()) {
                    entity.fields().receive(payload.values(), context.level().registryAccess());
                }
            });
        }
        Lifecycle.onServerTick(server -> flush());
    }

    public <T> Field<T> add(String key, Codec<T> codec, T initial) {
        if (fields.containsKey(key)) throw new IllegalArgumentException("Field " + key + " is declared twice");
        Field<T> field = new Field<>(this, key, codec, initial);
        fields.put(key, field);
        return field;
    }

    public List<Field<?>> all() {
        return List.copyOf(fields.values());
    }

    void save(DataOut out) {
        for (Field<?> field : fields.values()) if (field.saved) field.store(out);
    }

    void load(DataIn in) {
        for (Field<?> field : fields.values()) if (field.saved) field.read(in);
        in.read(SYNCED, CompoundTag.CODEC).ifPresent(tag ->
                receive(tag, owner.getLevel() != null ? owner.getLevel().registryAccess() : null));
    }

    /** Every synced field, for the chunk's update tag. */
    CompoundTag syncedTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        for (Field<?> field : fields.values()) if (field.synced) field.encode(tag, registries);
        return tag;
    }

    private void receive(CompoundTag values, HolderLookup.Provider registries) {
        for (Field<?> field : fields.values()) {
            if (field.synced && values.contains(field.key)) field.decode(values, registries);
        }
    }

    private void changed(Field<?> field) {
        if (field.saved) owner.setChanged();
        if (field.synced && owner.getLevel() instanceof ServerLevel) {
            field.dirty = true;
            synchronized (DIRTY) {
                DIRTY.add(this);
            }
        }
    }

    private static void flush() {
        List<BlockFields> due;
        synchronized (DIRTY) {
            if (DIRTY.isEmpty()) return;
            due = new ArrayList<>(DIRTY);
            DIRTY.clear();
        }
        for (BlockFields block : due) {
            if (!(block.owner.getLevel() instanceof ServerLevel level) || block.owner.isRemoved()) continue;
            CompoundTag values = new CompoundTag();
            for (Field<?> field : block.fields.values()) {
                if (!field.dirty) continue;
                field.dirty = false;
                field.encode(values, level.registryAccess());
            }
            if (!values.isEmpty()) GolemNetwork.sendToTracking(level, block.owner.getBlockPos(), Payload.CODEC,
                    new Payload(block.owner.getBlockPos(), values));
        }
    }

    /** One declared value. Listeners run on the side that changed it, the client's when a sync arrives. */
    public static final class Field<T> implements FieldValue<T> {
        private final BlockFields owner;
        private final String key;
        private final Codec<T> codec;
        private final List<Consumer<? super T>> listeners = new ArrayList<>();
        private volatile T value;
        private boolean saved, synced;
        private volatile boolean dirty;

        private Field(BlockFields owner, String key, Codec<T> codec, T initial) {
            this.owner = owner;
            this.key = key;
            this.codec = codec;
            this.value = initial;
        }

        /** Saved with the block entity. */
        public Field<T> saved() {
            saved = true;
            return this;
        }

        /** Sent to every player tracking the block entity. */
        public Field<T> synced() {
            synced = true;
            return this;
        }

        @Override
        public String key() {
            return key;
        }

        @Override
        public Codec<T> codec() {
            return codec;
        }

        @Override
        public T get() {
            return value;
        }

        @Override
        public void set(T next) {
            if (Objects.equals(value, next)) return;
            value = next;
            owner.changed(this);
            notifyListeners();
        }

        @Override
        public Runnable listen(Consumer<? super T> listener) {
            listeners.add(listener);
            return () -> listeners.remove(listener);
        }

        private void notifyListeners() {
            for (Consumer<? super T> listener : List.copyOf(listeners)) listener.accept(value);
        }

        private void store(DataOut out) {
            out.store(key, codec, value);
        }

        private void read(DataIn in) {
            in.read(key, codec).ifPresent(this::replace);
        }

        private void encode(CompoundTag tag, HolderLookup.Provider registries) {
            FieldTags.put(tag, key, codec, value, registries);
        }

        private void decode(CompoundTag tag, HolderLookup.Provider registries) {
            FieldTags.get(tag, key, codec, registries).ifPresent(this::replace);
        }

        /** A value from a save or the server: listeners hear it, nothing is sent back. */
        private void replace(T next) {
            if (Objects.equals(value, next)) return;
            value = next;
            notifyListeners();
        }
    }

    /** Server to client: the changed synced fields of the block entity at {@code pos}. */
    record Payload(BlockPos pos, CompoundTag values) implements GolemPayload {
        static final GolemCodec<Payload> CODEC = GolemCodec.of(Payload.class, Ids.of("golemcore", "block_fields"),
                (payload, buffer) -> {
                    buffer.writeBlockPos(payload.pos);
                    buffer.writeNbt(payload.values);
                },
                buffer -> new Payload(buffer.readBlockPos(), buffer.readNbt()));

        @Override
        public
        //? if >=1.21.11 {
        Identifier
        //?} else {
        /*ResourceLocation
        *///?}
        id() {
            return CODEC.id();
        }
    }
}
