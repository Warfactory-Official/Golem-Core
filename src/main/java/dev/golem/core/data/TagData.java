package dev.golem.core.data;

import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/**
 * A {@link DataOut}/{@link DataIn} pair detached from any owner, for payloads that travel as a compound. 1.21.11 backs
 * them with {@code TagValueOutput}/{@code TagValueInput}; older versions with {@link TagDataOut}/{@link TagDataIn}.
 */
public final class TagData {

    private TagData() {}

    /** Runs {@code writer} against a fresh output with registry context and returns the compound it built. */
    public static CompoundTag write(HolderLookup.Provider registries, Consumer<DataOut> writer) {
        //? if >=1.21.11 {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, registries);
        writer.accept(new ValueDataOut(out));
        return out.buildResult();
        //?} else {
        /*var tag = new CompoundTag();
        writer.accept(new TagDataOut(tag, registries));
        return tag;
        *///?}
    }

    /** A reader over {@code tag} with registry context. */
    public static DataIn read(CompoundTag tag, HolderLookup.Provider registries) {
        //? if >=1.21.11 {
        return new ValueDataIn(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        //?} else {
        /*return new TagDataIn(tag, registries);
        *///?}
    }
}
