package dev.golem.core.render;

import dev.golem.core.GolemCore;
import dev.golem.core.Ids;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;

/**
 * Sprites a mod computes instead of shipping, declared in code and built while the atlas is stitched.
 *
 * <p>The unit is a {@linkplain InterpolatedRemapSource remap}: one greyscale texture plus a table of
 * named colour pairs, producing one sprite per pair. Declaring
 *
 * <pre>{@code
 * Sprites.remap(Sprites.Atlas.ITEMS)
 *         .texture("hbm:items/plate_cast")
 *         .permutation("iron", 0xFFFFFF, 0x353535)
 *         .permutation("copper", 0xFDCA88, 0x601E0D)
 *         .declare();
 * }</pre>
 *
 * puts {@code hbm:items/plate_cast_iron} and {@code hbm:items/plate_cast_copper} in the atlas, from one
 * 16×16 file. A model references them by those ids like any other sprite, and {@link #sprite} hands one
 * to a screen that wants to draw it somewhere no model reaches.
 *
 * <p>A roster that carries one colour per variant rather than two declares
 * {@link Remap#tint(String, int) tint} instead, which multiplies the art the way an item tint would.
 *
 * <p>Declaration needs no atlas JSON or generated asset, only the greyscale source on disk. The same source type
 * is registered for resource packs under {@code golemcore:interpolated_remap}; a consumer that only ships JSON
 * calls {@link #install()} once so the type is known before the pack is read.
 *
 * <p>Declared sources run <em>before</em> the atlas's own, so a real PNG at a generated sprite's path wins.
 *
 * <p>Client only, called from client initialisation.
 */
public final class Sprites {

    private Sprites() {}

    /**
     * Which atlas a declaration lands in.
     *
     * <p>{@link #ITEMS} is its own atlas from 1.21.4 and part of the block atlas before it.
     */
    public enum Atlas {
        BLOCKS,
        ITEMS;

        /** The atlas definition id, what {@code atlases/<path>.json} is read for. */
        public String id() {
            //? if >=1.21.11 {
            return this == ITEMS ? "minecraft:items" : "minecraft:blocks";
            //?} else {
            /*return "minecraft:blocks";
            *///?}
        }
    }

    private static final Map<String, List<SpriteSource>> DECLARED = new ConcurrentHashMap<>();
    private static volatile SourceType remapType;

    /** Starts a remap declaration for the given atlas. */
    public static Remap remap(Atlas atlas) {
        return new Remap(atlas);
    }

    /**
     * Registers Core's sprite source types with the client, so an atlas JSON naming one parses. Called
     * for you by {@link Remap#declare()}; call it directly when the only user is a resource pack.
     *
     * <p>Idempotent, and cheap enough to call from every client initialiser.
     */
    public static synchronized void install() {
        remapSourceType();
    }

    /** The id a remap source is named by, in JSON and in the type registry. */
    private static String typeId() {
        return InterpolatedRemapSource.TYPE_NAMESPACE + ":" + InterpolatedRemapSource.TYPE_PATH;
    }

    /**
     * A registered sprite source type. NeoForge hands the native type out from an event that fires after
     * registration is requested, so the handle is created first and filled when the loader supplies it.
     */
    public static final class SourceType {

        private final MapCodec<? extends SpriteSource> codec;
        //? if <1.21.11 {
        /*private volatile net.minecraft.client.renderer.texture.atlas.SpriteSourceType type;
        *///?}

        private SourceType(MapCodec<? extends SpriteSource> codec) {
            this.codec = codec;
        }

        public MapCodec<? extends SpriteSource> codec() {
            return codec;
        }

        //? if <1.21.11 {
        /*/^* The native type a source instance names below 26.1, where the type object itself identifies the source. ^/
        public net.minecraft.client.renderer.texture.atlas.SpriteSourceType type() {
            return type;
        }
        *///?}
    }

    /**
     * Registers a sprite source type so an atlas JSON naming {@code id} parses to {@code codec}. Call from
     * client initialisation, before resources load; the NeoForge event that completes it fires on the mod bus.
     *
     * <p>NeoForge exposes an event; Fabric and Forge write the vanilla registry through an accessor. 26.4 keeps
     * codecs in a client registry, 26.1 in an id mapper, 1.21 wraps a {@code MapCodec} in a {@code SpriteSourceType},
     * and 1.20.1 wraps a plain {@code Codec}. Extend {@link CompatSpriteSource} with the returned handle to implement the source.
     */
    public static SourceType registerSourceType(String id, MapCodec<? extends SpriteSource> codec) {
        var handle = new SourceType(codec);
        register(id, handle);
        return handle;
    }

    //? if neoforge && >=26.4 {
    /*private static void register(String id, SourceType handle) {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.registries.RegisterEvent event) -> event.register(
                        net.minecraft.client.core.registries.ClientRegistries.SPRITE_SOURCE_TYPE,
                        Ids.parse(id), () -> handle.codec));
    }
    *///?} elif neoforge && >=1.21.11 {
    private static void register(String id, SourceType handle) {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent event) ->
                        event.register(Ids.parse(id), handle.codec));
    }
    //?}

    //? if neoforge && <1.21.11 {
    /*private static void register(String id, SourceType handle) {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent event) ->
                        handle.type = event.register(Ids.parse(id), handle.codec));
    }
    *///?}

    //? if fabric && >=26.4 {
    /*private static void register(String id, SourceType handle) {
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.SPRITE_SOURCE_TYPE,
                Ids.parse(id), handle.codec);
    }
    *///?} elif fabric && >=1.21.11 {
    /*private static void register(String id, SourceType handle) {
        dev.golem.core.mixin.SpriteSourceTypesAccess.golem$idMapper().put(Ids.parse(id), handle.codec);
    }
    *///?}

    //? if fabric && >=1.21 && <1.21.11 {
    /*private static void register(String id, SourceType handle) {
        handle.type = new net.minecraft.client.renderer.texture.atlas.SpriteSourceType(handle.codec);
        dev.golem.core.mixin.SpriteSourceTypesAccess.golem$types().put(Ids.parse(id), handle.type);
    }
    *///?}

    //? if <1.21 {
    /*private static void register(String id, SourceType handle) {
        handle.type = new net.minecraft.client.renderer.texture.atlas.SpriteSourceType(handle.codec.codec());
        dev.golem.core.mixin.SpriteSourceTypesAccess.golem$types().put(Ids.parse(id), handle.type);
    }
    *///?}

    /** Core's own remap type, registered on first use. */
    static synchronized SourceType remapSourceType() {
        if (remapType == null) {
            remapType = registerSourceType(typeId(), InterpolatedRemapSource.CODEC);
        }
        return remapType;
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    /**
     * Whether a sprite is animated: 1.21.11 answers directly; below it the ticker is only created for an
     * animated sprite.
     */
    public static boolean animated(net.minecraft.client.renderer.texture.SpriteContents contents) {
        //? if >=1.21.11 {
        return contents.isAnimated();
        //?} else {
        /*return contents.createTicker() != null;
        *///?}
    }

    /**
     * The sources declared for an atlas, in declaration order. Called by Core's own atlas hook; a
     * consumer has no reason to.
     */
    public static List<SpriteSource> declaredFor(String atlasId) {
        List<SpriteSource> sources = DECLARED.get(atlasId);
        return sources == null ? List.of() : sources;
    }

    /**
     * The sprite an atlas stitched for {@code id}, or its missing-texture sprite when it holds none.
     *
     * <p>26.1 reaches an atlas through a manager keyed by the definition id an {@code atlases/} file is read
     * for; older versions use a lookup keyed by the atlas <em>texture</em>, where the items atlas is the block
     * atlas, so both enum constants answer the same one.
     *
     * <p>Client only, and only after the first resource load.
     */
    public static net.minecraft.client.renderer.texture.TextureAtlasSprite sprite(
            Atlas atlas,
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier id) {
            //?} else {
            /*net.minecraft.resources.ResourceLocation id) {
            *///?}
        //? if >=1.21.11 {
        return net.minecraft.client.Minecraft.getInstance().getAtlasManager()
                .getAtlasOrThrow(Ids.parse(atlas.id())).getSprite(id);
        //?} else {
        /*return net.minecraft.client.Minecraft.getInstance()
                .getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(id);
        *///?}
    }

    /** A remap under construction. */
    public static final class Remap {

        private final Atlas atlas;
        private final List<String> textures = new ArrayList<>();
        private final Map<String, InterpolatedRemapSource.Band> permutations = new LinkedHashMap<>();
        private final Map<String, Integer> tints = new LinkedHashMap<>();
        private InterpolatedRemapSource.Band band = InterpolatedRemapSource.DEFAULT_BAND;
        private String separator = "_";

        private Remap(Atlas atlas) {
            this.atlas = atlas;
        }

        /** A greyscale source texture, by sprite id ({@code "hbm:items/plate_cast"}). */
        public Remap texture(String texture) {
            textures.add(texture);
            return this;
        }

        /** Several source textures, each recoloured into every declared permutation. */
        public Remap textures(Collection<String> textures) {
            this.textures.addAll(textures);
            return this;
        }

        /**
         * The band the source art is drawn in. Defaults to white down to {@code 0x505050}, the band
         * HBM's shape art uses; give another when the art is drawn to a different one.
         */
        public Remap band(int light, int dark) {
            this.band = new InterpolatedRemapSource.Band(light, dark);
            return this;
        }

        /** What goes between the source id and the permutation name. Defaults to {@code "_"}. */
        public Remap separator(String separator) {
            this.separator = separator;
            return this;
        }

        /** One output sprite: {@code <texture><separator><name>}, drawn in {@code light}..{@code dark}. */
        public Remap permutation(String name, int light, int dark) {
            permutations.put(name, new InterpolatedRemapSource.Band(light, dark));
            return this;
        }

        /**
         * One output sprite: the art multiplied by {@code colour}, the way an item tint multiplies it.
         *
         * <p>For a roster with one colour per variant (a fluid, a dye, a team). The band's two ends, each
         * multiplied by {@code colour}, are two points on the multiply's line, so the ramp through them
         * reproduces it for every pixel, extrapolated outside the band. A band of the art's full range,
         * {@code (0xFFFFFF, 0x000000)}, makes it exact.
         */
        public Remap tint(String name, int colour) {
            tints.put(name, colour & 0xFFFFFF);
            return this;
        }

        /** Whether anything would be generated; a shape no material declares produces nothing. */
        public boolean isEmpty() {
            return textures.isEmpty() || (permutations.isEmpty() && tints.isEmpty());
        }

        /**
         * Validates the declaration and hands it to the atlas.
         *
         * @throws IllegalArgumentException if the band cannot be interpolated, or nothing was declared
         */
        public void declare() {
            if (textures.isEmpty()) {
                throw new IllegalArgumentException("A remap needs at least one source texture");
            }
            tints.forEach((name, colour) -> permutations.put(name, new InterpolatedRemapSource.Band(
                    scale(band.light(), colour), scale(band.dark(), colour))));
            if (permutations.isEmpty()) {
                throw new IllegalArgumentException("A remap needs at least one permutation");
            }
            // Fail here rather than mid-stitch: the band is the one part a caller can get wrong.
            permutations.forEach((name, target) ->
                    new ColorRamp(band.light(), band.dark(), target.light(), target.dark()));

            install();
            DECLARED.computeIfAbsent(atlas.id(), key -> new CopyOnWriteArrayList<>())
                    .add(new InterpolatedRemapSource(textures, separator, band, permutations));
            GolemCore.LOG.debug("Declared {} remapped sprite(s) for {}",
                    textures.size() * permutations.size(), atlas.id());
        }

        /** {@code value} with each channel scaled by the matching channel of {@code colour}. */
        private static int scale(int value, int colour) {
            int scaled = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                scaled |= (((value >> shift) & 0xFF) * ((colour >> shift) & 0xFF) / 0xFF) << shift;
            }
            return scaled;
        }
    }
}
