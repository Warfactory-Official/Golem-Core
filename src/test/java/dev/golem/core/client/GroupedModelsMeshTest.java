package dev.golem.core.client;

//? if >=26.1 {
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.golem.core.Ids;
import dev.golem.core.render.gem.Geometry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/**
 * Grouped meshes load while a block state model bakes, which runs inside the baker's shared-operation
 * {@code computeIfAbsent}; a nested compute on that map throws "Recursive update".
 */
class GroupedModelsMeshTest {

    private static final int MESHES = 32;

    /** Shared operations in one {@link ConcurrentHashMap}, as vanilla's baker keeps them. */
    private static final class Baker implements ModelBaker {
        private final Map<SharedOperationKey<Object>, Object> operations = new ConcurrentHashMap<>();

        @Override
        @SuppressWarnings("unchecked")
        public <T> T compute(SharedOperationKey<T> key) {
            return (T) operations.computeIfAbsent((SharedOperationKey<Object>) key, k -> k.compute(this));
        }

        @Override public ResolvedModel getModel(Identifier location) { throw new UnsupportedOperationException(); }
        @Override public BlockStateModelPart missingBlockModelPart() { throw new UnsupportedOperationException(); }
        @Override public MaterialBaker materials() { throw new UnsupportedOperationException(); }
        @Override public Interner interner() { throw new UnsupportedOperationException(); }
    }

    private static GroupedModels.MeshKey key(int index, Function<Identifier, Geometry.Groups> loader) {
        return new GroupedModels.MeshKey(Ids.of("golemcore", "obj"), Ids.of("golemcore", "mesh_" + index), loader);
    }

    @Test
    void aNestedSharedOperationThrowsRecursiveUpdate() {
        var baker = new Baker();
        var failure = assertThrows(IllegalStateException.class, () -> baker.compute(outer -> {
            for (int i = 0; i < MESHES; i++) {
                int index = i;
                outer.compute(inner -> index);
            }
            return 0;
        }));
        assertEquals("Recursive update", failure.getMessage());
    }

    @Test
    void meshesLoadOnceInsideABlockStateBake() {
        var baker = new Baker();
        var loads = new AtomicInteger();
        Geometry.Groups groups = names -> { throw new UnsupportedOperationException(); };
        Function<Identifier, Geometry.Groups> loader = source -> {
            loads.incrementAndGet();
            return groups;
        };
        int found = baker.compute(outer -> {
            int count = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < MESHES; i++) if (GroupedModels.mesh(outer, key(i, loader)) == groups) count++;
            }
            return count;
        });
        assertEquals(2 * MESHES, found);
        assertEquals(MESHES, loads.get(), "each mesh loads once per bake");
        GroupedModels.mesh(new Baker(), key(0, loader));
        assertEquals(MESHES + 1, loads.get(), "another bake loads its own");
    }
}
//?}
