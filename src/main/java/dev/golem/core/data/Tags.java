package dev.golem.core.data;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Defaulted reads straight off a {@code CompoundTag}.
 *
 * <p>26.1 added {@code getIntOr}/{@code getStringOr} to {@code CompoundTag} itself, matching the
 * explicit-default style of {@code ValueInput}. Older versions only have {@code getInt}, which returns
 * a silent {@code 0} for a missing <i>or</i> wrong-typed key, the trap {@link TagDataIn} avoids; these
 * helpers type-check the same way.
 *
 * <p>These are for the handful of places that legitimately hold a raw {@code CompoundTag} (packet
 * payloads, item component data). Block-entity persistence should use {@link DataIn} instead.
 */
public final class Tags {

    /**
     * 26.1's {@code getIntOr}/{@code getLongOr}/... read any numeric tag ({@code NumericTag.asInt()} etc.), so a
     * short or byte where an int is asked for still answers; legacy {@code contains(name, 99)} is that same test.
     * (1.7 structure files store item ids as shorts.)
     */
    private static final int TAG_ANY_NUMERIC = 99;
    private static final int TAG_STRING = 8;
    private static final int TAG_INT_ARRAY = 11;

    private Tags() {}

    public static int getIntOr(CompoundTag tag, String name, int defaultValue) {
        //? if >=1.21.11 {
        return tag.getIntOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getInt(name) : defaultValue;
        *///?}
    }

    public static long getLongOr(CompoundTag tag, String name, long defaultValue) {
        //? if >=1.21.11 {
        return tag.getLongOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getLong(name) : defaultValue;
        *///?}
    }

    public static float getFloatOr(CompoundTag tag, String name, float defaultValue) {
        //? if >=1.21.11 {
        return tag.getFloatOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getFloat(name) : defaultValue;
        *///?}
    }

    public static double getDoubleOr(CompoundTag tag, String name, double defaultValue) {
        //? if >=1.21.11 {
        return tag.getDoubleOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getDouble(name) : defaultValue;
        *///?}
    }

    /**
     * A boolean is stored as a byte, so this reads the byte tag rather than asking for a boolean type
     * that does not exist in the NBT format.
     */
    public static boolean getBooleanOr(CompoundTag tag, String name, boolean defaultValue) {
        //? if >=1.21.11 {
        return tag.getBooleanOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getBoolean(name) : defaultValue;
        *///?}
    }

    public static byte getByteOr(CompoundTag tag, String name, byte defaultValue) {
        //? if >=1.21.11 {
        return tag.getByteOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC) ? tag.getByte(name) : defaultValue;
        *///?}
    }

    public static String getStringOr(CompoundTag tag, String name, String defaultValue) {
        //? if >=1.21.11 {
        return tag.getStringOr(name, defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_STRING) ? tag.getString(name) : defaultValue;
        *///?}
    }

    public static boolean hasInt(CompoundTag tag, String name) {
        //? if >=1.21.11 {
        return tag.getInt(name).isPresent();
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC);
        *///?}
    }

    public static boolean hasDouble(CompoundTag tag, String name) {
        //? if >=1.21.11 {
        return tag.getDouble(name).isPresent();
        //?} else {
        /*return tag.contains(name, TAG_ANY_NUMERIC);
        *///?}
    }

    public static int[] getIntArrayOr(CompoundTag tag, String name, int[] defaultValue) {
        //? if >=1.21.11 {
        return tag.getIntArray(name).orElse(defaultValue);
        //?} else {
        /*return tag.contains(name, TAG_INT_ARRAY) ? tag.getIntArray(name) : defaultValue;
        *///?}
    }

    public static java.util.Set<String> keys(CompoundTag tag) {
        //? if >=1.21.11 {
        return tag.keySet();
        //?} else {
        /*return tag.getAllKeys();
        *///?}
    }

    /** A compound-element list across the 26.1 typed-getter change (missing or wrongly typed: empty). */
    public static net.minecraft.nbt.ListTag getListOrEmpty(CompoundTag tag, String name) {
        //? if >=1.21.11 {
        return tag.getListOrEmpty(name);
        //?} else {
        /*return tag.getList(name, net.minecraft.nbt.Tag.TAG_COMPOUND);
        *///?}
    }

    /** The compound at {@code index} of a list, across the 26.1 typed-getter change. */
    public static CompoundTag getCompoundOrEmpty(net.minecraft.nbt.ListTag list, int index) {
        //? if >=1.21.11 {
        return list.getCompoundOrEmpty(index);
        //?} else {
        /*return list.getCompound(index);
        *///?}
    }

    /**
     * One SNBT value (a number, string, list or compound), as the {@code /data} command reads it. Throws
     * {@link IllegalArgumentException} with the parser's message when the text is not one whole value.
     */
    public static Tag parse(String snbt) {
        try {
            //? if >=1.21.11 {
            return net.minecraft.nbt.TagParser.create(net.minecraft.nbt.NbtOps.INSTANCE).parseFully(snbt);
            //?} else {
            /*com.mojang.brigadier.StringReader reader = new com.mojang.brigadier.StringReader(snbt);
            Tag value = new net.minecraft.nbt.TagParser(reader).readValue();
            reader.skipWhitespace();
            if (reader.canRead()) throw net.minecraft.nbt.TagParser.ERROR_TRAILING_DATA.createWithContext(reader);
            return value;
            *///?}
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    /** Whether the tag holds {@code name} at all, across the key-lookup rename. */
    public static boolean contains(CompoundTag tag, String name) {
        return tag.contains(name);
    }

    /** Visits every entry of a compound (26.1 {@code CompoundTag.forEach}). */
    public static void forEach(CompoundTag tag, java.util.function.BiConsumer<String, net.minecraft.nbt.Tag> visitor) {
        for (String key : keys(tag)) {
            net.minecraft.nbt.Tag value = tag.get(key);
            if (value != null) visitor.accept(key, value);
        }
    }

    /** Every entry of a compound; 1.21.11 {@code entrySet()}, below it a copy of the key set's entries. */
    public static java.util.Set<java.util.Map.Entry<String, net.minecraft.nbt.Tag>> entries(CompoundTag tag) {
        //? if >=1.21.11 {
        return tag.entrySet();
        //?} else {
        /*var entries = new java.util.LinkedHashMap<String, net.minecraft.nbt.Tag>();
        for (var key : tag.getAllKeys()) entries.put(key, tag.get(key));
        return entries.entrySet();
        *///?}
    }

    // Strictly typed reads, 26.1's contract on every node: a missing or wrongly typed element is empty.
    // value(..) is the scalar's primitive: 1.21.11 value(), below it getAsX().

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<String> string(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.StringTag value ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<Integer> integer(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.IntTag value ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<Long> longValue(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.LongTag value ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<Float> floatValue(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.FloatTag value ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<Boolean> bool(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.ByteTag value ? java.util.Optional.of(value(value) != 0) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<byte[]> bytes(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.ByteArrayTag value ? java.util.Optional.of(value.getAsByteArray()) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<CompoundTag> compound(CompoundTag tag, String name) {
        return tag.get(name) instanceof CompoundTag value ? java.util.Optional.of(value) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<net.minecraft.nbt.ListTag> list(CompoundTag tag, String name) {
        return tag.get(name) instanceof net.minecraft.nbt.ListTag value ? java.util.Optional.of(value) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<String> string(net.minecraft.nbt.ListTag list, int index) {
        return index >= 0 && index < list.size() && list.get(index) instanceof net.minecraft.nbt.StringTag value
                ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<Float> floatValue(net.minecraft.nbt.ListTag list, int index) {
        return index >= 0 && index < list.size() && list.get(index) instanceof net.minecraft.nbt.FloatTag value
                ? java.util.Optional.of(value(value)) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static java.util.Optional<CompoundTag> compound(net.minecraft.nbt.ListTag list, int index) {
        return index >= 0 && index < list.size() && list.get(index) instanceof CompoundTag value
                ? java.util.Optional.of(value) : java.util.Optional.empty();
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static String value(net.minecraft.nbt.StringTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsString();
        *///?}
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static int value(net.minecraft.nbt.IntTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsInt();
        *///?}
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static long value(net.minecraft.nbt.LongTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsLong();
        *///?}
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static float value(net.minecraft.nbt.FloatTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsFloat();
        *///?}
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static double value(net.minecraft.nbt.DoubleTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsDouble();
        *///?}
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    public static byte value(net.minecraft.nbt.ByteTag tag) {
        //? if >=1.21.11 {
        return tag.value();
        //?} else {
        /*return tag.getAsByte();
        *///?}
    }
}
