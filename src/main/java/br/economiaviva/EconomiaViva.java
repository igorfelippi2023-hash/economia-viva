package br.economiaviva;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class EconomiaViva implements ModInitializer {
    @Override
    public void onInitialize() {
        Block mercado = Registry.register(Registries.BLOCK, id("mercado"),
                new MercadoBlock(AbstractBlock.Settings.create().strength(2.0f)
                        .registryKey(RegistryKey.of(RegistryKeys.BLOCK, id("mercado")))));
        Item mercadoItem = Registry.register(Registries.ITEM, id("mercado"),
                new BlockItem(mercado, new Item.Settings()
                        .registryKey(RegistryKey.of(RegistryKeys.ITEM, id("mercado")))
                        .useBlockPrefixedTranslationKey()));
        Item demarcador = Registry.register(Registries.ITEM, id("demarcador"),
                new DemarcadorItem(new Item.Settings().maxCount(1)
                        .registryKey(RegistryKey.of(RegistryKeys.ITEM, id("demarcador")))));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> {
            g.add(mercadoItem);
            g.add(demarcador);
        });

        // A cada dia do jogo os preços voltam 10% ao normal
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getTime() % 24000 == 0) Mercado.get(world).esfriar();
        });
    }

    static Identifier id(String nome) {
        return Identifier.of("economiaviva", nome);
    }
}
