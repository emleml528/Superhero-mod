package de.superhero;

import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item SERUM = Registry.register(Registries.ITEM,
        new Identifier("superhero", "superserum"),
        new SerumItem(new FabricItemSettings().maxCount(16).rarity(Rarity.EPIC)));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP,
        new Identifier("superhero", "main"),
        FabricItemGroup.builder()
            .icon(() -> new ItemStack(SERUM))
            .displayName(Text.literal("Superhelden"))
            .entries((ctx, entries) -> entries.add(SERUM))
            .build());

    public static void init() {
        // lädt die Klasse und registriert damit die Items
    }

    private ModItems() {}
}
