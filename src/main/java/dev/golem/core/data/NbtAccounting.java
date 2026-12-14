package dev.golem.core.data;

import dev.golem.core.GolemCore;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Allocation charges and framing of a non-null compound sent through FriendlyByteBuf. */
public final class NbtAccounting {
    private static final boolean FORGE_LIKE = GolemCore.loader().isForgeLike();
    public static final long EMPTY_COMPOUND_HEAP = FORGE_LIKE ? 50 : 48;

    //? if >=1.20.2 {
    public static final int ROOT_WIRE_BYTES = 1;
    public static final int ROOT_HEAP_BYTES = 0;
    //?} else {
    /*public static final int ROOT_WIRE_BYTES = 3;
    public static final int ROOT_HEAP_BYTES = FORGE_LIKE ? 7 : 0;
    *///?}

    private NbtAccounting() {}

    /** Allocation for the entry in its parent, excluding the value itself. */
    public static long entryHeapBytes(String key, long modifiedUtfBytes) {
        // Forge before 1.20.2 keeps vanilla's decoded key charge as well as its modified UTF charge.
        //? if forge && <1.20.2 {
        /*return 72L + 2L * key.length() + modifiedUtfBytes;
        *///?} else {
        return FORGE_LIKE ? 44L + modifiedUtfBytes : 64L + 2L * key.length();
        //?}
    }

    public static long stringHeapBytes(String text, long modifiedUtfBytes) {
        return FORGE_LIKE ? 38L + modifiedUtfBytes : 36L + 2L * text.length();
    }

    /** Whether the list writer escapes elements using single-entry, empty-name compounds. */
    public static boolean wrapsListElements(ListTag list) {
        //? if >=1.21.5 {
        byte type = Tag.TAG_END;
        for (var child : list) {
            if (type == Tag.TAG_END) type = child.getId();
            else if (child.getId() != type) return true;
        }
        return type == Tag.TAG_COMPOUND;
        //?} else {
        /*return false;
        *///?}
    }
}
