package dev.golem.core.world;

import dev.golem.core.Ids;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
 *///?}
//? if >=1.20.5 {
import dev.golem.core.registry.ComponentPatches;
import net.minecraft.core.component.DataComponents;
//?}
//? if >=1.20.5 && <1.21.2 {
/*import net.minecraft.world.item.component.CustomData;
*///?}
//? if <1.21.2 {
/*import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
*///?}

/** Item-definition aliases retain lazy handles until the registry and client models are available. */
public final class ItemModels {
    private record Alias(Supplier<? extends ItemLike> item, String namespace, String path) {
    }

    private static final List<Alias> ALIASES = new CopyOnWriteArrayList<>();
    //? if >=1.21.11 {
    private static volatile Map<Item, Identifier> resolved;
    //?} else {
    /*private static volatile Map<Item, ResourceLocation> resolved;
     *///?}

    //? if <1.21.2 {
    /*private static final String OVERRIDE_KEY = "golem_item_model";
    private static final Map<String, ResourceLocation> PARSED = new ConcurrentHashMap<>();
    *///?}

    private ItemModels() {
    }

    /**
     * Points {@code stack} at the item model {@code model}. From 1.21.2 that is the item-model component. Below
     * it items have no such component: the stack carries a marker naming the id, and the item-model shaper answers
     * with the model of the item registered under it, else the model
     * {@link dev.golem.core.client.ClientRegistrations#standaloneItemModel} loaded for it, else the missing model.
     */
    public static void setModel(ItemStack stack,
        //? if >=1.21.11 {
    Identifier
    //?} else {
    /*ResourceLocation
     *///?}
    model) {
        //? if >=1.21.2 {
        stack.set(DataComponents.ITEM_MODEL, model);
        //?} elif >=1.20.5 {
        /*CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(OVERRIDE_KEY, model.toString()));
        *///?} else {
        /*stack.getOrCreateTag().putString(OVERRIDE_KEY, model.toString());
        *///?}
    }

    //? if >=1.20.5 && <1.21.2 {
    /*/^* The id {@link #setModel} pointed {@code stack} at, or null. ^/
    public static @Nullable ResourceLocation modelId(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(OVERRIDE_KEY)) return null;
        return PARSED.computeIfAbsent(data.getUnsafe().getString(OVERRIDE_KEY), Ids::parse);
    }
    *///?}
    //? if <1.20.5 {
    /*/^* The id {@link #setModel} pointed {@code stack} at, or null. ^/
    public static @Nullable ResourceLocation modelId(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains(OVERRIDE_KEY)) return null;
        return PARSED.computeIfAbsent(tag.getString(OVERRIDE_KEY), Ids::parse);
    }
    *///?}
    //? if <1.21.2 {
    /*/^* The registered item whose model {@link #setModel} redirected {@code stack} to, or null. ^/
    public static @Nullable Item modelOverride(ItemStack stack) {
        var id = modelId(stack);
        return id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }
    *///?}

    public static void alias(Supplier<? extends ItemLike> item, String namespace, String path) {
        ALIASES.add(new Alias(item, namespace, path));
        resolved = null;
        //? if >=1.21.2 {
        ComponentPatches.add(item, components -> components.set(DataComponents.ITEM_MODEL, Ids.of(namespace, path)));
        //?}
    }

    public static
        //? if >=1.21.11 {
    Identifier
    //?} else {
    /*ResourceLocation
     *///?}
    id(Item item) {
        var models = resolved;
        if (models == null) {
            //? if >=1.21.11 {
            var built = new IdentityHashMap<Item, Identifier>();
            //?} else {
            /*var built = new IdentityHashMap<Item, ResourceLocation>();
             *///?}
            for (var alias : ALIASES) built.put(alias.item().get().asItem(), Ids.of(alias.namespace(), alias.path()));
            models = built;
            resolved = models;
        }
        var model = models.get(item);
        return model == null ? BuiltInRegistries.ITEM.getKey(item) : model;
    }
}
