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
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class EconomiaViva implements ModInitializer {
    @Override
    public void onInitialize() {
        Rede.registrar();
        Cidade.registrar();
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

        Item celular = Registry.register(Registries.ITEM, id("celular"), new CelularItem(new Item.Settings().maxCount(1)
                .registryKey(RegistryKey.of(RegistryKeys.ITEM, id("celular")))));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> g.add(celular));

        // Clicar num aldeão abre a nossa tela no lugar da troca comum
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (hand != Hand.MAIN_HAND || player.isSneaking() || player.getStackInHand(hand).isOf(Items.NAME_TAG)
                    || !(entity instanceof VillagerEntity v) || v.isBaby()) return ActionResult.PASS;
            boolean banco = Loja.banqueiro(v);
            boolean oficio = !Oficios.cargo(v).isEmpty();
            if (!banco && !oficio && Loja.bens(Producao.profissao(v)).isEmpty()) return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity p) {
                if (banco) Loja.abrirBanco(p, v);
                else if (oficio) Oficios.abrir(p, v);
                else {
                    Loja.abrirVillager(p, v, false);
                    Loja.cumprimentar(v);
                }
            }
            return ActionResult.SUCCESS;
        });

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
        ServerTickEvents.END_WORLD_TICK.register(Geracao::tick);
        ServerTickEvents.END_WORLD_TICK.register(Oficios::tick);

        // Cada jogador ganha o demarcador na primeira entrada
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (Mercado.get(server.getOverworld()).primeiroKit("cel" + handler.player.getUuidAsString())) {
                handler.player.giveItemStack(new ItemStack(celular));
            }
            if (Mercado.get(server.getOverworld()).primeiroKit(handler.player.getUuidAsString())) {
                handler.player.giveItemStack(new ItemStack(demarcador));
            }
        });
    }

    static Identifier id(String nome) {
        return Identifier.of("economiaviva", nome);
    }
}
