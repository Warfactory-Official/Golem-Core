package dev.golem.core.mixin;

import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The generator a creative tab builds its own entries from, private in vanilla; see {@code Tabs.snapshot}. An accessor,
 * not an access widener, which Forge 1.20.1 would need as a second, SRG-named entry.
 */
@Mixin(CreativeModeTab.class)
public interface CreativeModeTabAccess {

    @Accessor("displayItemsGenerator")
    CreativeModeTab.DisplayItemsGenerator golem$displayItemsGenerator();
}
