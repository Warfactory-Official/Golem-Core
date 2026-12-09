package dev.golem.core.fluid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.golem.core.dejson.Data;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The tags {@link WorldFluids#physicsTags} declares: 26.4 moves entities by tags no older node's Core fluid joins. */
class WorldFluidTagsTest {
    private static final boolean ENTITY_TAGS =
            //? if >=26.4 {
            /*true;
            *///?} else {
            false;
            //?}

    private static Map<String, JsonObject> files;

    @BeforeAll
    static void declare() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (WorldFluids.Physics physics : WorldFluids.Physics.values()) {
            String name = physics.name().toLowerCase(Locale.ROOT);
            WorldFluids.declare("golemtagtest", WorldFluids.Spec.of(name).sprites("golemtagtest:block/still", "golemtagtest:block/flow")
                    .physics(physics), () -> null, null);
        }
        files = Data.files();
    }

    private static List<String> members(String namespace, String path) {
        JsonObject tag = files.get("data/" + namespace + "/tags/fluid/" + path + ".json");
        List<String> ids = new ArrayList<>();
        if (tag == null) return ids;
        for (JsonElement value : tag.getAsJsonArray("values")) {
            String id = id(value);
            if (id.startsWith("golemtagtest:")) ids.add(id);
        }
        return ids;
    }

    private static String id(JsonElement value) {
        return value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString();
    }

    private static List<String> expected(boolean present, String id) {
        return present ? List.of(id) : List.of();
    }

    @Test
    void waterFloatsAndSwimsOnlyWhereTheTagsMoveEntities() {
        assertEquals(expected(ENTITY_TAGS, "golemtagtest:water"), members("minecraft", "entity_floatable"));
        assertEquals(expected(ENTITY_TAGS, "golemtagtest:water"), members("minecraft", "swimmable"));
    }

    @Test
    void lavaIsLavaLikeOnlyWhereIsInLavaReadsIt() {
        assertEquals(expected(ENTITY_TAGS, "golemtagtest:lava"), members("golemcore", "lava_like"));
    }

    @Test
    void noPhysicsJoinsNoTag() {
        for (Map.Entry<String, JsonObject> file : files.entrySet()) {
            if (!file.getKey().contains("/tags/fluid/")) continue;
            for (JsonElement value : file.getValue().getAsJsonArray("values")) {
                String id = id(value);
                assertFalse(id.equals("golemtagtest:none") || id.equals("golemtagtest:flowing_none"), file.getKey());
            }
        }
    }
}
