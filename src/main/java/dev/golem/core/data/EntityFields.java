package dev.golem.core.data;

import com.mojang.serialization.Codec;
import dev.golem.core.Ids;
import dev.golem.core.net.GolemCodec;
import dev.golem.core.net.GolemNetwork;
import dev.golem.core.net.GolemPayload;
import dev.golem.core.platform.Lifecycle;
import dev.golem.core.platform.Platform;
import dev.golem.core.world.Tracking;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Fields declared once for a kind of entity and kept by Core on every entity of it, vanilla ones and players
 * included: saved with the entity, sent to every player tracking it (and to the player it is), or both. Declare keys
 * statically, {@code static final Key<Integer> MOOD = EntityFields.declare("mymod", "mood", Codec.INT, 0).synced();},
 * then {@code MOOD.get(entity)}. A key's id is a save format. Values never copy to a respawned player on their own;
 * copy them in {@link Lifecycle#onPlayerCopy}. Call {@link #install} and declare keys while the mod constructs, before
 * any entity loads.
 */
public final class EntityFields {

    private static final Map<String, Key<?>> KEYS = new LinkedHashMap<>();
    private static final Set<Values> DIRTY = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Entity, List<ServerPlayer>> NEW_TRACKERS = new WeakHashMap<>();
    /** The level each player's own values were last sent in; a new player object or level means a new client entity. */
    private static final Map<ServerPlayer, Level> SENT_TO_SELF = new WeakHashMap<>();
    private static EntityData<Values> data;

    private EntityFields() {}

    /** Declares the storage, payload and end-of-tick flush; once, on both sides, while the mod constructs. */
    public static synchronized void install() {
        if (data != null) return;
        data = EntityData.of("golemcore", "fields", Entity.class, Values::new, Values::save, Values::load);
        GolemNetwork.declarePlayToClient(Payload.CODEC);
        if (Platform.isClient()) {
            GolemNetwork.registerPlayToClient(Payload.CODEC, (payload, context) -> {
                if (context == null || context.level() == null) return;
                Entity entity = context.level().getEntity(payload.entityId());
                if (entity != null) data.get(entity).receive(payload.values(), context.level().registryAccess());
            });
        }
        Tracking.onStart((entity, player) -> {
            if (!data.has(entity)) return;
            synchronized (NEW_TRACKERS) {
                NEW_TRACKERS.computeIfAbsent(entity, e -> new ArrayList<>()).add(player);
            }
        });
        Lifecycle.onServerTick(EntityFields::flush);
    }

    /** A field every entity carries, set to {@code initial} until changed. */
    public static synchronized <T> Key<T> declare(String namespace, String name, Codec<T> codec, T initial) {
        Key<T> key = new Key<>(namespace + ":" + name, codec, initial);
        if (KEYS.putIfAbsent(key.id, key) != null) throw new IllegalArgumentException("Field " + key.id + " is declared twice");
        return key;
    }

    /** A declared field. Values live on each entity; {@link #of} views one as a {@link FieldValue}. */
    public static final class Key<T> {
        private final String id;
        private final Codec<T> codec;
        private final T initial;
        private boolean saved, synced;

        private Key(String id, Codec<T> codec, T initial) {
            this.id = id;
            this.codec = codec;
            this.initial = initial;
        }

        /** Saved with the entity. */
        public Key<T> saved() {
            saved = true;
            return this;
        }

        /** Sent to every player tracking the entity, and to the player it is. */
        public Key<T> synced() {
            synced = true;
            return this;
        }

        public String id() {
            return id;
        }

        public T get(Entity entity) {
            return values(entity).get(this);
        }

        public void set(Entity entity, T value) {
            values(entity).set(this, value);
        }

        public FieldValue<T> of(Entity entity) {
            Values values = values(entity);
            return new FieldValue<>() {
                @Override
                public String key() {
                    return id;
                }

                @Override
                public Codec<T> codec() {
                    return codec;
                }

                @Override
                public T get() {
                    return values.get(Key.this);
                }

                @Override
                public void set(T value) {
                    values.set(Key.this, value);
                }

                @Override
                public Runnable listen(Consumer<? super T> listener) {
                    return values.listen(Key.this, listener);
                }
            };
        }

        private Values values(Entity entity) {
            if (data == null) throw new IllegalStateException("EntityFields.install() was not called");
            Values values = data.get(entity);
            if (values.entity.get() != entity) values.entity = new WeakReference<>(entity);
            return values;
        }
    }

    /** One entity's set values; the entity is held weakly, as {@link EntityData} requires of a value. */
    private static final class Values {
        private final Map<Key<?>, Object> values = new ConcurrentHashMap<>();
        private final Map<Key<?>, List<Consumer<Object>>> listeners = new HashMap<>();
        private final Set<Key<?>> dirty = ConcurrentHashMap.newKeySet();
        private WeakReference<Entity> entity = new WeakReference<>(null);

        @SuppressWarnings("unchecked")
        <T> T get(Key<T> key) {
            Object value = values.get(key);
            return value != null ? (T) value : key.initial;
        }

        <T> void set(Key<T> key, T value) {
            if (!replace(key, value)) return;
            Entity owner = entity.get();
            if (key.synced && owner != null && owner.level() instanceof ServerLevel) {
                dirty.add(key);
                synchronized (DIRTY) {
                    DIRTY.add(this);
                }
            }
        }

        /** Stores a value and tells the listeners; false when it was already the value. */
        private <T> boolean replace(Key<T> key, T value) {
            Objects.requireNonNull(value);
            if (Objects.equals(get(key), value)) return false;
            values.put(key, value);
            for (Consumer<Object> listener : List.copyOf(listeners.getOrDefault(key, List.of()))) listener.accept(value);
            return true;
        }

        @SuppressWarnings("unchecked")
        <T> Runnable listen(Key<T> key, Consumer<? super T> listener) {
            Consumer<Object> wrapped = value -> listener.accept((T) value);
            listeners.computeIfAbsent(key, k -> new ArrayList<>()).add(wrapped);
            return () -> listeners.getOrDefault(key, new ArrayList<>()).remove(wrapped);
        }

        CompoundTag synced(Set<Key<?>> keys, HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            for (Key<?> key : keys) if (key.synced && values.containsKey(key)) put(tag, key, registries);
            return tag;
        }

        private <T> void put(CompoundTag tag, Key<T> key, HolderLookup.Provider registries) {
            FieldTags.put(tag, key.id, key.codec, get(key), registries);
        }

        void receive(CompoundTag tag, HolderLookup.Provider registries) {
            for (Key<?> key : KEYS.values()) if (key.synced) receive(tag, key, registries);
        }

        private <T> void receive(CompoundTag tag, Key<T> key, HolderLookup.Provider registries) {
            FieldTags.get(tag, key.id, key.codec, registries).ifPresent(value -> replace(key, value));
        }

        static void save(Values values, DataOut out) {
            for (Map.Entry<Key<?>, Object> entry : values.values.entrySet()) if (entry.getKey().saved) store(out, entry.getKey(), entry.getValue());
        }

        @SuppressWarnings("unchecked")
        private static <T> void store(DataOut out, Key<T> key, Object value) {
            out.store(key.id, key.codec, (T) value);
        }

        static void load(Values values, DataIn in) {
            for (Key<?> key : KEYS.values()) if (key.saved) load(values, in, key);
        }

        private static <T> void load(Values values, DataIn in, Key<T> key) {
            in.read(key.id, key.codec).ifPresent(value -> values.values.put(key, value));
        }
    }

    private static void flush(MinecraftServer server) {
        List<Values> due;
        synchronized (DIRTY) {
            due = new ArrayList<>(DIRTY);
            DIRTY.clear();
        }
        for (Values values : due) {
            Entity entity = values.entity.get();
            Set<Key<?>> keys = new LinkedHashSet<>();
            for (Key<?> key : values.dirty) if (values.dirty.remove(key)) keys.add(key);
            if (entity == null || entity.isRemoved() || !(entity.level() instanceof ServerLevel level)) continue;
            CompoundTag tag = values.synced(keys, level.registryAccess());
            if (tag.isEmpty()) continue;
            Payload payload = new Payload(entity.getId(), tag);
            GolemNetwork.sendToTracking(entity, Payload.CODEC, payload);
            if (entity instanceof ServerPlayer player) GolemNetwork.sendToPlayer(player, Payload.CODEC, payload);
        }
        Map<Entity, List<ServerPlayer>> trackers;
        synchronized (NEW_TRACKERS) {
            trackers = new HashMap<>(NEW_TRACKERS);
            NEW_TRACKERS.clear();
        }
        trackers.forEach((entity, players) -> {
            Payload payload = full(entity);
            if (entity.isRemoved() || payload.values().isEmpty()) return;
            for (ServerPlayer player : players) if (!player.hasDisconnected()) GolemNetwork.sendToPlayer(player, Payload.CODEC, payload);
        });
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (SENT_TO_SELF.get(player) == player.level()) continue;
            SENT_TO_SELF.put(player, player.level());
            if (!data.has(player)) continue;
            Payload payload = full(player);
            if (!payload.values().isEmpty()) GolemNetwork.sendToPlayer(player, Payload.CODEC, payload);
        }
    }

    private static Payload full(Entity entity) {
        Values values = data.get(entity);
        return new Payload(entity.getId(), values.synced(values.values.keySet(), entity.level().registryAccess()));
    }

    /** Server to client: synced field values of the entity with this network id. */
    record Payload(int entityId, CompoundTag values) implements GolemPayload {
        static final GolemCodec<Payload> CODEC = GolemCodec.of(Payload.class, Ids.of("golemcore", "entity_fields"),
                (payload, buffer) -> {
                    buffer.writeVarInt(payload.entityId);
                    buffer.writeNbt(payload.values);
                },
                buffer -> new Payload(buffer.readVarInt(), buffer.readNbt()));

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
