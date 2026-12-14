package dev.golem.core.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

final class GroupedModelJsonTest {

    private static final String SKINS = "\"model\": \"example:models/a.obj\", \"skins\": {\"all\": [\"FrameSide\"], "
            + "\"end\": [\"FrameEnd\", \"Cap\"]}";

    private static GroupedModelJson.Spec read(String json) {
        return GroupedModelJson.read(JsonParser.parseString("{" + json + "}").getAsJsonObject());
    }

    @Test
    void readsTheSingleFormAsOneGroupPerSkin() {
        var spec = read(SKINS + ", \"smooth\": false");
        assertEquals(2, spec.groups().size());
        var end = spec.groups().get(1);
        assertEquals("example:models/a.obj", end.model());
        assertEquals("end", end.slot());
        assertEquals(List.of("FrameEnd", "Cap"), end.parts());
        assertNull(end.matrix());
        assertFalse(end.smooth());
        assertEquals(GroupedModelJson.WHITE, end.color());
        assertNull(spec.overlay());
    }

    @Test
    void readsThePartOptions() {
        var options = read(SKINS + ", \"double_sided\": [\"FrameSide\", \"FrameEnd\"], \"tiled\": [\"Cap\"],"
                + " \"blackout\": [\"FrameEnd\"], \"emissive\": [\"Cap\"], \"translucent\": true, \"shade\": false").options();
        assertEquals(new GroupedModelJson.Options(Set.of("FrameSide", "FrameEnd"), Set.of("Cap"), Set.of("FrameEnd"),
                Set.of("Cap"), true, false), options);
    }

    @Test
    void drawsEveryPartOnceAndPlainWithoutTheKeys() {
        assertEquals(new GroupedModelJson.Options(Set.of(), Set.of(), Set.of(), Set.of(), false, true), read(SKINS).options());
    }

    @Test
    void rejectsAPartNoGroupDraws() {
        assertThrows(IllegalArgumentException.class, () -> read(SKINS + ", \"double_sided\": [\"Frameside\"]"));
        assertThrows(IllegalArgumentException.class, () -> read(SKINS + ", \"emissive\": [\"Base\"]"));
    }

    @Test
    void rejectsUnknownKeys() {
        assertThrows(IllegalArgumentException.class, () -> read(SKINS + ", \"emisive\": [\"Cap\"]"));
        assertThrows(IllegalArgumentException.class, () -> read(SKINS + ", \"hidden\": [\"Cap\"]"));
    }

    @Test
    void readsGroupsWithARowMajorMatrix() {
        // Half a turn about x.
        var spec = read("\"model\": \"example:models/wreck.obj\", \"groups\": [{\"parts\": [\"Cube\"], \"texture\": \"all\","
                + " \"smooth\": false, \"color\": \"#336699\", \"matrix\": [1, 0, 0, 0.5, 0, -1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1]}]");
        var group = spec.groups().get(0);
        assertEquals("example:models/wreck.obj", group.model());
        assertEquals(0xFF336699, group.color());
        assertFalse(group.smooth());
        var moved = group.matrix().transformPosition(new Vector3f(0.25F, 0.75F, 0.5F));
        assertEquals(0.75F, moved.x, 1.0E-6F, "the fourth number of the first row is the x translation");
        assertEquals(-0.75F, moved.y, 1.0E-6F);
        assertEquals(-0.5F, moved.z, 1.0E-6F);
    }

    @Test
    void refusesSingleFormKeysBesideGroups() {
        assertThrows(IllegalArgumentException.class, () -> read("\"model\": \"a:b\", \"skins\": {\"all\": [\"A\"]},"
                + " \"groups\": [{\"parts\": [\"A\"], \"texture\": \"all\"}]"));
    }

    @Test
    void readsBoxesWithFacesAndUvs() {
        var spec = read("\"boxes\": [{\"from\": [0, 0, 0], \"to\": [16, 8, 16], \"faces\": {\"up\": \"top\", "
                + "\"north\": \"side\"}, \"uvs\": {\"up\": [0, 0, 16, 16], \"north\": [0, 8, 16, 16]}}]");
        var box = spec.boxes().get(0);
        assertEquals(Set.of(Direction.UP, Direction.NORTH), box.faces().keySet());
        assertEquals("side", box.faces().get(Direction.NORTH));
        assertArrayEquals(new float[]{0, 8, 16, 16}, box.uvs().get(Direction.NORTH));
        assertTrue(spec.groups().isEmpty());
    }

    @Test
    void readsTheOverlayAndUvScale() {
        var spec = read("\"model\": \"a:b\", \"skins\": {\"all\": [\"A\"]}, \"overlay\": true, \"overlay_tint\": 2, "
                + "\"uv_scale\": {\"all\": [0.5, 0.25]}");
        assertEquals("overlay", spec.overlay());
        assertEquals(2, spec.overlayTint());
        assertArrayEquals(new float[]{0.5F, 0.25F}, spec.uvScales().get("all"));
        assertThrows(IllegalArgumentException.class, () -> read(SKINS + ", \"overlay\": true"));
    }
}
