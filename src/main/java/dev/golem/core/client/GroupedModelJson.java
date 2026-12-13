package dev.golem.core.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * A grouped mesh model's JSON, read the same way by both model eras: the schema of ntm-next's {@code hbm:obj} models.
 *
 * <p>A model states either one mesh worn by texture slots ({@code model} and {@code skins}) or a list of
 * {@code groups}, each a set of parts of a mesh under one slot and an optional matrix, beside optional {@code boxes}.
 * The single form is read as the group form it stands for, so the bakers know one shape.
 */
final class GroupedModelJson {
    static final int WHITE = 0xFFFFFFFF;

    private static final Set<String> KNOWN_KEYS = Set.of("golem:loader", "loader", "fabric:type", "model", "skins",
            "hidden", "offset_x", "offset_y", "offset_z", "overlay", "overlay_tint", "translucent", "emissive", "tiled",
            "blackout", "double_sided", "groups", "boxes", "parent", "textures", "display", "ambientocclusion",
            "gui_light", "render_type", "smooth", "uv_scale", "shade");
    /** Keys only the grouped loader reads, kept out of the vanilla model the rest of the JSON is read as. */
    static final List<String> OWN_KEYS = List.of("fabric:type", "loader", "golem:loader", "model", "skins", "hidden",
            "offset_x", "offset_y", "offset_z", "overlay", "overlay_tint", "translucent", "emissive", "tiled", "blackout",
            "double_sided", "groups", "boxes", "smooth", "uv_scale", "shade");
    /** Keys of the single form, which each group of the group form states for itself. */
    private static final Set<String> SINGLE_KEYS = Set.of("skins", "overlay", "overlay_tint", "translucent", "smooth");
    private static final Set<String> GROUP_KEYS = Set.of("model", "parts", "texture", "matrix", "smooth", "color");
    private static final Set<String> BOX_KEYS = Set.of("from", "to", "texture", "faces", "uvs", "color");

    private GroupedModelJson() {}

    /**
     * Parts of one mesh baked under one texture slot.
     *
     * @param model  the mesh
     * @param matrix applied to the mesh's own coordinates, before the model's offset; null for none
     * @param smooth the mesh's own vertex normals, or each face's last normal throughout (1.7's flat shading)
     * @param color  the ARGB the vertices are multiplied by
     */
    record Group(String model, List<String> parts, String slot, @Nullable Matrix4f matrix, boolean smooth, int color) {}

    /**
     * An axis-aligned box in model pixels ({@code 0..16}), each drawn face under its own slot.
     *
     * @param uvs a face's {@code u0, v0, u1, v1} in pixels; a face absent here takes vanilla's default for its box
     */
    record Box(float[] from, float[] to, Map<Direction, String> faces, Map<Direction, float[]> uvs, int color) {}

    /**
     * What a model asks of its parts beyond their groups, each part named one a group draws.
     *
     * @param doubleSided {@code double_sided}: parts baked a second time, wound the other way
     * @param tiled       {@code tiled}: parts whose faces repeat their sprite, cut along its grid
     * @param blackout    {@code blackout}: parts drawn opaque black whatever their sprite
     * @param emissive    {@code emissive}: parts drawn at full brightness
     * @param translucent {@code translucent}: the other parts blend on the translucent layer
     * @param shade       {@code shade}: whether faces are shaded by their direction
     */
    record Options(Set<String> doubleSided, Set<String> tiled, Set<String> blackout, Set<String> emissive,
                   boolean translucent, boolean shade) {}

    /**
     * @param overlay     the slot of a second, coincident pass over every face (the single form's {@code overlay}),
     *                    or null
     * @param overlayTint the tint index that pass draws with
     * @param uvScales    a slot's {@code u, v} scale: the share of its sprite the art occupies
     */
    record Spec(List<Group> groups, List<Box> boxes, Options options, @Nullable String overlay, int overlayTint,
                Map<String, float[]> uvScales) {}

    static Spec read(JsonObject json) {
        List<String> unknown = json.keySet().stream().filter(key -> !KNOWN_KEYS.contains(key)).sorted().toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Grouped model has unknown key(s) " + unknown + "; known keys are "
                    + new TreeSet<>(KNOWN_KEYS));
        }
        List<Group> groups;
        String overlay = null;
        int overlayTint = -1;
        if (json.has("groups") || json.has("boxes")) {
            List<String> conflicting = SINGLE_KEYS.stream().filter(json::has).sorted().toList();
            if (!conflicting.isEmpty()) {
                throw new IllegalArgumentException("Grouped model states groups beside " + conflicting
                        + ", which each group states for itself");
            }
            groups = groups(json);
        } else {
            if (!json.has("model")) throw new IllegalArgumentException("Grouped model states no 'model'");
            if (!json.has("skins") || json.getAsJsonObject("skins").size() == 0) {
                throw new IllegalArgumentException("Grouped model states no 'skins', so it would draw nothing");
            }
            String model = json.get("model").getAsString();
            boolean smooth = !json.has("smooth") || json.get("smooth").getAsBoolean();
            groups = new ArrayList<>();
            for (var skin : json.getAsJsonObject("skins").entrySet()) {
                groups.add(new Group(model, strings(skin.getValue().getAsJsonArray()), skin.getKey(), null, smooth, WHITE));
            }
            if (json.has("overlay") && json.get("overlay").getAsBoolean()) {
                if (groups.size() != 1) {
                    throw new IllegalArgumentException("Grouped model combines 'overlay' with " + groups.size()
                            + " skins, so which sheet the overlay covers is unstated");
                }
                if (json.has("double_sided")) {
                    throw new IllegalArgumentException("Grouped model combines 'overlay' with 'double_sided'; the "
                            + "overlay covers front faces alone");
                }
                overlay = "overlay";
                overlayTint = json.has("overlay_tint") ? json.get("overlay_tint").getAsInt() : 1;
            }
        }
        var drawn = new LinkedHashSet<String>();
        for (Group group : groups) drawn.addAll(group.parts());
        var options = new Options(parts(json, "double_sided", drawn), parts(json, "tiled", drawn),
                parts(json, "blackout", drawn), parts(json, "emissive", drawn),
                json.has("translucent") && json.get("translucent").getAsBoolean(),
                !json.has("shade") || json.get("shade").getAsBoolean());
        return new Spec(List.copyOf(groups), boxes(json), options, overlay, overlayTint, uvScales(json));
    }

    private static List<Group> groups(JsonObject json) {
        String fallback = json.has("model") ? json.get("model").getAsString() : null;
        var groups = new ArrayList<Group>();
        if (!json.has("groups")) return groups;
        for (JsonElement element : json.getAsJsonArray("groups")) {
            JsonObject group = element.getAsJsonObject();
            List<String> unknown = group.keySet().stream().filter(key -> !GROUP_KEYS.contains(key)).sorted().toList();
            if (!unknown.isEmpty()) {
                throw new IllegalArgumentException("Grouped model group has unknown key(s) " + unknown);
            }
            String model = group.has("model") ? group.get("model").getAsString() : fallback;
            if (model == null) throw new IllegalArgumentException("Grouped model group states no 'model' and the model none");
            if (!group.has("parts") || group.getAsJsonArray("parts").isEmpty()) {
                throw new IllegalArgumentException("Grouped model group in " + model + " states no 'parts'");
            }
            if (!group.has("texture")) {
                throw new IllegalArgumentException("Grouped model group in " + model + " states no 'texture'");
            }
            groups.add(new Group(model, strings(group.getAsJsonArray("parts")), group.get("texture").getAsString(),
                    group.has("matrix") ? matrix(group.getAsJsonArray("matrix")) : null,
                    !group.has("smooth") || group.get("smooth").getAsBoolean(), color(group)));
        }
        if (groups.isEmpty()) throw new IllegalArgumentException("Grouped model states an empty 'groups'");
        return groups;
    }

    private static List<Box> boxes(JsonObject json) {
        if (!json.has("boxes")) return List.of();
        var boxes = new ArrayList<Box>();
        for (JsonElement element : json.getAsJsonArray("boxes")) {
            JsonObject box = element.getAsJsonObject();
            List<String> unknown = box.keySet().stream().filter(key -> !BOX_KEYS.contains(key)).sorted().toList();
            if (!unknown.isEmpty()) throw new IllegalArgumentException("Grouped model box has unknown key(s) " + unknown);
            if (box.has("texture") == box.has("faces")) {
                throw new IllegalArgumentException("Grouped model box states " + (box.has("faces")
                        ? "both 'texture' and 'faces'" : "neither 'texture' nor 'faces'"));
            }
            Map<Direction, String> faces = new LinkedHashMap<>();
            if (box.has("texture")) {
                for (Direction direction : Direction.values()) faces.put(direction, box.get("texture").getAsString());
            } else {
                for (var face : box.getAsJsonObject("faces").entrySet()) faces.put(direction(face.getKey()), face.getValue().getAsString());
                if (faces.isEmpty()) throw new IllegalArgumentException("Grouped model box states an empty 'faces'");
            }
            Map<Direction, float[]> uvs = new LinkedHashMap<>();
            if (box.has("uvs")) {
                for (var uv : box.getAsJsonObject("uvs").entrySet()) {
                    Direction direction = direction(uv.getKey());
                    if (!faces.containsKey(direction)) {
                        throw new IllegalArgumentException("Grouped model box UV names an undrawn face " + uv.getKey());
                    }
                    uvs.put(direction, floats(uv.getValue().getAsJsonArray(), 4, "box UV"));
                }
                if (!uvs.keySet().equals(faces.keySet())) {
                    throw new IllegalArgumentException("Grouped model box UV faces " + uvs.keySet()
                            + " do not cover its faces " + faces.keySet());
                }
            }
            boxes.add(new Box(floats(box.getAsJsonArray("from"), 3, "box 'from'"), floats(box.getAsJsonArray("to"), 3,
                    "box 'to'"), faces, uvs, color(box)));
        }
        if (boxes.isEmpty()) throw new IllegalArgumentException("Grouped model states an empty 'boxes'");
        return boxes;
    }

    private static Map<String, float[]> uvScales(JsonObject json) {
        if (!json.has("uv_scale")) return Map.of();
        var scales = new LinkedHashMap<String, float[]>();
        for (var scale : json.getAsJsonObject("uv_scale").entrySet()) {
            scales.put(scale.getKey(), floats(scale.getValue().getAsJsonArray(), 2, "uv_scale"));
        }
        return Map.copyOf(scales);
    }

    private static Set<String> parts(JsonObject json, String key, Set<String> drawn) {
        if (!json.has(key)) return Set.of();
        var parts = new LinkedHashSet<String>();
        for (var element : json.getAsJsonArray(key)) {
            var part = element.getAsString();
            if (!drawn.contains(part)) throw new IllegalArgumentException(key + " names " + part + ", which no group draws");
            parts.add(part);
        }
        return Set.copyOf(parts);
    }

    /** A matrix as the model states it: sixteen numbers, row by row. */
    private static Matrix4f matrix(JsonArray values) {
        return new Matrix4f().set(floats(values, 16, "group 'matrix'")).transpose();
    }

    /** {@code color}: six hex digits (opaque RGB) or eight (ARGB), with or without {@code 0x} or {@code #}. */
    private static int color(JsonObject json) {
        if (!json.has("color")) return WHITE;
        String hex = json.get("color").getAsString().replaceFirst("^(0x|#)", "");
        if (hex.length() != 6 && hex.length() != 8) {
            throw new IllegalArgumentException("Grouped model 'color' " + json.get("color").getAsString()
                    + " takes 6 hex digits (RGB) or 8 (ARGB)");
        }
        long argb = Long.parseUnsignedLong(hex, 16);
        return hex.length() == 6 ? (int) (argb | 0xFF000000L) : (int) argb;
    }

    private static Direction direction(String name) {
        Direction direction = Direction.byName(name);
        if (direction == null) throw new IllegalArgumentException("Grouped model box face " + name + " is not a direction");
        return direction;
    }

    private static float[] floats(JsonArray values, int count, String what) {
        if (values.size() != count) {
            throw new IllegalArgumentException("Grouped model " + what + " states " + values.size() + " numbers, not " + count);
        }
        float[] result = new float[count];
        for (int i = 0; i < count; i++) result[i] = values.get(i).getAsFloat();
        return result;
    }

    private static List<String> strings(JsonArray values) {
        return values.asList().stream().map(JsonElement::getAsString).toList();
    }
}
