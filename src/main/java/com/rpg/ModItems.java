package com.rpg;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.*;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;
import java.util.*;

public final class ModItems {
    static final List<Item> ALL = new ArrayList<>();

    static Item add(String name, Item item) {
        Registry.register(Registries.ITEM, RpgMod.id(name), item);
        ALL.add(item);
        return item;
    }
    static Item weapon(String name, ToolMaterial mat, int damage, float speed, Element element, Rarity rarity) {
        return add(name, new ElementWeapon(mat, element, new Item.Settings().rarity(rarity)
            .attributeModifiers(SwordItem.createAttributeModifiers(mat, damage, speed))));
    }

    static final Item ADAGA = weapon("adaga_venenosa", ToolMaterials.IRON, 1, -1.6f, Element.VENENO, Rarity.UNCOMMON);
    static final Item GELIDA = weapon("lamina_gelida", ToolMaterials.DIAMOND, 4, -2.6f, Element.GELO, Rarity.RARE);
    static final Item FLAMEJANTE = weapon("espada_flamejante", ToolMaterials.DIAMOND, 4, -2.4f, Element.FOGO, Rarity.RARE);
    static final Item MARTELO = weapon("martelo_trovao", ToolMaterials.NETHERITE, 7, -3.2f, Element.RAIO, Rarity.EPIC);
    static final Item SOMBRIA = weapon("espadao_sombrio", ToolMaterials.NETHERITE, 8, -3.0f, Element.TREVAS, Rarity.EPIC);
    static final Item CAJADO = add("cajado_igneo", new MagicItem(true, new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
    static final Item POCAO = add("pocao_mana", new MagicItem(false, new Item.Settings().maxCount(16)));

    static final RegistryEntry<ArmorMaterial> MITHRIL = Registry.registerReference(Registries.ARMOR_MATERIAL, RpgMod.id("mithril"),
        new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8,
            ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8),
            18, SoundEvents.ITEM_ARMOR_EQUIP_IRON, () -> Ingredient.ofItems(Items.IRON_INGOT),
            List.of(new ArmorMaterial.Layer(RpgMod.id("mithril"))), 2f, 0f));

    static Item armor(String name, ArmorItem.Type type) {
        return add(name, new ArmorItem(MITHRIL, type, new Item.Settings().maxDamage(type.getMaxDamage(30))));
    }
    static final Item ELMO = armor("elmo_mithril", ArmorItem.Type.HELMET);
    static final Item PEITORAL = armor("peitoral_mithril", ArmorItem.Type.CHESTPLATE);
    static final Item CALCAS = armor("calcas_mithril", ArmorItem.Type.LEGGINGS);
    static final Item BOTAS = armor("botas_mithril", ArmorItem.Type.BOOTS);

    static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(g -> ALL.forEach(g::add));
    }
}
