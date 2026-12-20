package dev.nullmod;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final RegistryKey<Item> TOTEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(NullMod.MOD_ID, "totem_of_null"));

    public static final Item TOTEM_OF_NULL = Registry.register(Registries.ITEM, TOTEM_KEY,
            new Item(new Item.Settings().registryKey(TOTEM_KEY).maxCount(1).rarity(Rarity.EPIC)));

    private ModItems() {}

    public static void init() {
        // touching the class registers the items
    }
}
