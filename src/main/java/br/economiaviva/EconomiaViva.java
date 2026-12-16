package br.economiaviva;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class EconomiaViva implements ModInitializer {
    @Override
    public void onInitialize() {
        Rede.registrar();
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

        for (Vila.Tema tema : Vila.Tema.values()) {
            Identifier nome = id("vila_" + tema.name().toLowerCase(java.util.Locale.ROOT));
            Block bloco = Registry.register(Registries.BLOCK, nome, new VilaBlock(AbstractBlock.Settings.create()
                    .strength(2.0f).registryKey(RegistryKey.of(RegistryKeys.BLOCK, nome)), tema));
            Item item = Registry.register(Registries.ITEM, nome, new BlockItem(bloco, new Item.Settings()
                    .registryKey(RegistryKey.of(RegistryKeys.ITEM, nome)).useBlockPrefixedTranslationKey()));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> g.add(item));
        }

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> {
            g.add(mercadoItem);
            g.add(demarcador);
        });

        ServerTickEvents.END_WORLD_TICK.register(Producao::tick);

        // Cada jogador ganha o demarcador na primeira entrada
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (Mercado.get(server.getOverworld()).primeiroKit(handler.player.getUuid())) {
                handler.player.giveItemStack(new ItemStack(demarcador));
            }
        });
    }

    static Identifier id(String nome) {
        return Identifier.of("economiaviva", nome);
    }
}
