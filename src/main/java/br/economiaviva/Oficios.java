package br.economiaviva;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;

/** Médico, Empresário, Construtor, Carroceiro e os níveis das vilas. */
public final class Oficios {
    private record Contrato(Item item, int qtd) {}

    private static final List<Contrato> CONTRATOS = List.of(new Contrato(Items.WHEAT, 64),
            new Contrato(Items.IRON_INGOT, 16), new Contrato(Items.PAPER, 48), new Contrato(Items.COAL, 32),
            new Contrato(Items.OAK_LOG, 32));

    static String cargo(VillagerEntity v) {
        if (v.getCustomName() == null) return "";
        String n = v.getCustomName().getString().split(" ")[0];
        return List.of("Médico", "Empresário", "Construtor", "Carroceiro").contains(n) ? n : "";
    }

    static int nivel(Mercado m, String vila) {
        int n = 1;
        while (n < 4 && m.temKit("nivel:" + vila + ":" + (n + 1))) n++;
        return n;
    }

    private static int comida(Mercado m, BlockPos p) {
        return m.estoque(p, "minecraft:bread") + m.estoque(p, "minecraft:wheat");
    }

    private static Contrato contrato(ServerWorld w, String vila) {
        return CONTRATOS.get(Math.floorMod((vila + w.getTimeOfDay() / 24000).hashCode(), CONTRATOS.size()));
    }

    private static int premio(Contrato c) {
        return (int) (Loja.precoBase(Registries.ITEM.getId(c.item()).toString()) * c.qtd() * 1.5);
    }

    static void abrir(ServerPlayerEntity p, VillagerEntity v) {
        ServerWorld w = (ServerWorld) p.getWorld();
        Mercado m = Mercado.get(w);
        BlockPos pos = v.getBlockPos();
        String vila = m.vila(pos), moeda = Loja.moeda(m.nome(pos)), id = v.getUuidAsString();
        String saldo = "Seu saldo: " + m.saldo("p|" + p.getUuidAsString() + "|" + vila, 0) + " " + moeda;
        List<Rede.Opcao> linhas = new ArrayList<>();
        switch (cargo(v)) {
            case "Médico" -> linhas.add(new Rede.Opcao("minecraft:golden_apple", "Cura completa: 15 " + moeda,
                    "Curar", "med|" + id, "", ""));
            case "Empresário" -> {
                Contrato c = contrato(w, vila);
                linhas.add(new Rede.Opcao(Registries.ITEM.getId(c.item()).toString(),
                        "Quero " + c.qtd() + ", pago " + premio(c), "Entregar", "contrato|" + id, "", ""));
            }
            case "Construtor" -> {
                linhas.add(new Rede.Opcao("", "Nível da vila: " + nivel(m, vila) + " de 4", "", "", "", ""));
                linhas.add(new Rede.Opcao("", "Comida: " + comida(m, pos) + " (precisa de 150)", "", "", "", ""));
            }
            default -> linhas.add(new Rede.Opcao("", "Levo sobras para as vilas que precisam.", "", "", "", ""));
        }
        ServerPlayNetworking.send(p, new Rede.Tela(v.getCustomName().getString(), saldo, linhas));
    }

    static void acao(ServerPlayerEntity p, VillagerEntity v, String acao) {
        ServerWorld w = (ServerWorld) p.getWorld();
        Mercado m = Mercado.get(w);
        String vila = m.vila(v.getBlockPos()), conta = "p|" + p.getUuidAsString() + "|" + vila;
        if (acao.equals("med") && cargo(v).equals("Médico")) {
            if (m.saldo(conta, 0) < 15) Falas.dizer(v, Text.literal("A consulta custa 15."), Falas.Som.NAO);
            else {
                m.pagar(conta, 0, -15);
                p.setHealth(p.getMaxHealth());
                p.clearStatusEffects();
                Falas.dizer(v, Text.literal("Novo em folha!"), Falas.Som.SIM);
            }
        } else if (acao.equals("contrato") && cargo(v).equals("Empresário")) {
            Contrato c = contrato(w, vila);
            String feito = "contrato:" + p.getUuidAsString() + ":" + vila + ":" + w.getTimeOfDay() / 24000;
            if (m.temKit(feito)) Falas.dizer(v, Text.literal("Volte amanhã!"), Falas.Som.NAO);
            else if (p.getInventory().count(c.item()) < c.qtd()) {
                Falas.dizer(v, Text.literal("Ainda falta material."), Falas.Som.NAO);
            } else {
                Inventories.remove(p.getInventory(), s -> s.isOf(c.item()), c.qtd(), false);
                m.primeiroKit(feito);
                m.pagar(conta, 0, premio(c));
                m.mudarEstoque(v.getBlockPos(), c.item(), c.qtd());
                Falas.dizer(v, Text.literal("Negócio fechado!"), Falas.Som.SIM);
            }
        }
        abrir(p, v);
    }

    /** Uma vez por dia: a vila pode subir de nível e o carroceiro distribui sobras. */
    static void tick(ServerWorld w) {
        if (w.getRegistryKey() != World.OVERWORLD || w.getTime() % 600 != 0) return;
        Mercado m = Mercado.get(w);
        long dia = w.getTimeOfDay() / 24000;
        m.vilas().forEach((nome, c) -> {
            if (!w.isChunkLoaded((c.getX() - 52) >> 4, (c.getZ() - 52) >> 4)
                    || !w.isChunkLoaded((c.getX() + 52) >> 4, (c.getZ() + 52) >> 4)) return;
            Vila.Tema tema = Arrays.stream(Vila.Tema.values()).filter(t -> nome.startsWith(t.nome)).findFirst().orElse(null);
            String vila = m.vila(c);
            if (tema == null || !m.primeiroKit("dia:" + vila + ":" + dia)) return;
            Vila.quadro(w, c);
            int n = nivel(m, vila);
            if (n >= 3) carroceiro(m, c);
            if (n == 4 || comida(m, c) < 150) return;
            BlockPos centro = c.withY(Vila.chao(w, c.getX(), c.getZ()));
            m.primeiroKit("nivel:" + vila + ":" + (n + 1));
            if (n == 1) {
                Vila.postes(w, centro);
                Vila.anexo(w, centro, tema, "Médico", Blocks.BREWING_STAND);
                Vila.anexo(w, centro, tema, "Construtor", Blocks.STONECUTTER);
            } else if (n == 2) {
                Vila.anexo(w, centro, tema, "Empresário", Blocks.LECTERN);
                Vila.anexo(w, centro, tema, "Carroceiro", Blocks.BARREL);
            } else {
                Vila.torre(w, centro);
            }
            w.getPlayers().forEach(p -> p.sendMessage(Text.literal(nome + " subiu para o nível " + (n + 1) + "!"), false));
        });
    }

    private static void carroceiro(Mercado m, BlockPos de) {
        for (BlockPos para : m.vilas().values()) {
            if (m.vila(para).equals(m.vila(de))) continue;
            for (Contrato c : CONTRATOS) {
                String id = Registries.ITEM.getId(c.item()).toString();
                if (m.estoque(de, id) > 150 && m.estoque(para, id) < 80) {
                    m.mudarEstoque(de, c.item(), -30);
                    m.mudarEstoque(para, c.item(), 30);
                }
            }
        }
    }
}
