package com.eldoria.rpg.item;

import com.eldoria.rpg.EldoriaRpg;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {
    public static final Item EMBER_BLADE = register("ember_blade",
            new SwordItem(ToolMaterials.DIAMOND, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND, 8, -2.3F))
                    .maxDamage(1800).fireproof()));

    public static final Item FROST_AXE = register("frost_axe",
            new AxeItem(ToolMaterials.DIAMOND, 9.0F, -3.1F,
                    new Item.Settings().maxDamage(1900)));

    public static final Item ARCANE_STAFF = register("arcane_staff",
            new SwordItem(ToolMaterials.IRON, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON, 6, -2.0F))
                    .maxDamage(900)));

    public static final Item SHADOW_DAGGER = register("shadow_dagger",
            new SwordItem(ToolMaterials.IRON, new Item.Settings()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON, 5, -1.4F))
                    .maxDamage(1100)));

    public static final Item ELDORIA_BOW = register("eldoria_bow",
            new BowItem(new Item.Settings().maxDamage(650)));

    public static final Item HEALING_POTION = register("healing_potion",
            new HealingPotionItem(new Item.Settings().maxCount(16)));

    public static final Item ELDORIA_COIN = register("eldoria_coin",
            new Item(new Item.Settings().maxCount(64)));

    private ModItems() {}

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(EldoriaRpg.MOD_ID, name), item);
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(EMBER_BLADE);
            entries.add(FROST_AXE);
            entries.add(ARCANE_STAFF);
            entries.add(SHADOW_DAGGER);
            entries.add(ELDORIA_BOW);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(entries -> entries.add(HEALING_POTION));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.add(ELDORIA_COIN));
    }
}
