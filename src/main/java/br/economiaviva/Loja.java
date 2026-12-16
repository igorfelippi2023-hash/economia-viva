package br.economiaviva;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** Toda a economia de troca, banco e celular fica aqui. */
public final class Loja {
    /** preco = moedas por unidade com o estoque normal. */
    record Bem(Item item, int preco) {}

    static List<Bem> bens(String prof) {
        return switch (prof) {
            case "farmer" -> List.of(new Bem(Items.WHEAT, 4), new Bem(Items.CARROT, 4), new Bem(Items.POTATO, 4), new Bem(Items.BEETROOT, 5), new Bem(Items.BREAD, 10));
            case "librarian" -> List.of(new Bem(Items.PAPER, 4), new Bem(Items.BOOK, 16));
            case "cartographer" -> List.of(new Bem(Items.PAPER, 4), new Bem(Items.GLASS_PANE, 6));
            case "fletcher" -> List.of(new Bem(Items.OAK_LOG, 4), new Bem(Items.STICK, 3), new Bem(Items.ARROW, 5));
            case "toolsmith", "weaponsmith", "armorer" -> List.of(new Bem(Items.COAL, 6), new Bem(Items.IRON_INGOT, 20));
            case "butcher" -> List.of(new Bem(Items.CHICKEN, 8), new Bem(Items.PORKCHOP, 12));
            case "fisherman" -> List.of(new Bem(Items.COD, 8), new Bem(Items.STRING, 6));
            case "cleric" -> List.of(new Bem(Items.ROTTEN_FLESH, 3), new Bem(Items.REDSTONE, 10));
            case "leatherworker" -> List.of(new Bem(Items.LEATHER, 12), new Bem(Items.FLINT, 4));
            case "mason" -> List.of(new Bem(Items.CLAY_BALL, 6), new Bem(Items.STONE, 4), new Bem(Items.BRICK, 8));
            case "shepherd" -> List.of(new Bem(Items.WHITE_WOOL, 6), new Bem(Items.PAINTING, 24));
            default -> List.of();
        };
    }

    private static final String[] PROFISSOES = {"farmer", "librarian", "cartographer", "fletcher", "toolsmith",
            "butcher", "fisherman", "cleric", "leatherworker", "mason", "shepherd"};

    static int precoBase(String id) {
        for (String prof : PROFISSOES) {
            for (Bem b : bens(prof)) if (Registries.ITEM.getId(b.item()).toString().equals(id)) return b.preco();
        }
        return 4;
    }

    /** Preço de 1 unidade para um dado estoque. */
    static int unitario(int base, int estoque) {
        return (int) Math.max(1, Math.round(base * (double) Mercado.NORMAL / Math.max(5, Math.min(400, estoque))));
    }

    /** Soma unidade por unidade, pois cada uma muda o estoque. Assim comprar e revender não gera lucro. */
    static int total(int base, int estoque, int qtd, boolean vender) {
        int soma = 0;
        for (int i = 0; i < qtd; i++) soma += unitario(base, vender ? estoque + i + 1 : estoque - i);
        return soma;
    }

    private static final Map<UUID, Integer> quantidades = new HashMap<>();

    static String emPortugues(String prof) {
        return switch (prof) {
            case "farmer" -> "Agricultor";
            case "librarian" -> "Bibliotecário";
            case "cartographer" -> "Cartógrafo";
            case "fletcher" -> "Flecheiro";
            case "toolsmith" -> "Ferramenteiro";
            case "weaponsmith" -> "Armeiro";
            case "armorer" -> "Armadureiro";
            case "butcher" -> "Açougueiro";
            case "fisherman" -> "Pescador";
            case "cleric" -> "Clérigo";
            case "leatherworker" -> "Coureiro";
            case "mason" -> "Pedreiro";
            case "shepherd" -> "Pastor";
            default -> "Aldeão";
        };
    }

    static String moeda(String nomeVila) {
        for (Vila.Tema t : Vila.Tema.values()) if (nomeVila.startsWith(t.nome)) return t.moeda;
        return "Moeda";
    }

    static boolean banqueiro(VillagerEntity v) {
        return v.getCustomName() != null && v.getCustomName().getString().startsWith("Banqueiro");
    }

    private static String nome(VillagerEntity v) {
        return v.getCustomName() != null ? v.getCustomName().getString() : emPortugues(Producao.profissao(v));
    }

    private static String conta(ServerPlayerEntity p, String vila) {
        return "p|" + p.getUuidAsString() + "|" + vila;
    }

    /** Moedas por esmeralda: vila com pouco produto tem moeda fraca. */
    private static int cambio(Mercado m, BlockPos pos) {
        double media = List.of(Items.WHEAT, Items.PAPER, Items.COAL, Items.IRON_INGOT, Items.STICK).stream()
                .mapToInt(i -> m.estoque(pos, Registries.ITEM.getId(i).toString())).average().orElse(100);
        return (int) Math.max(4, Math.min(64, Math.round(1600 / media)));
    }

    private static void enviar(ServerPlayerEntity p, String titulo, String sub, List<Rede.Opcao> linhas) {
        ServerPlayNetworking.send(p, new Rede.Tela(titulo, sub, linhas));
    }

    static void abrirVillager(ServerPlayerEntity p, VillagerEntity v, boolean peloCelular) {
        Mercado m = Mercado.get((ServerWorld) p.getWorld());
        BlockPos pos = v.getBlockPos();
        String vila = m.vila(pos), moeda = moeda(m.nome(pos));
        List<Rede.Opcao> linhas = new ArrayList<>();
        int qtd = quantidades.getOrDefault(p.getUuid(), 1);
        if (!peloCelular) {
            linhas.add(new Rede.Opcao("", "Quantidade por clique: " + qtd, "Mudar",
                    "qtd|" + v.getUuidAsString(), "", ""));
        }
        for (Bem b : bens(Producao.profissao(v))) {
            String id = Registries.ITEM.getId(b.item()).toString();
            int bruto = m.bruto(pos, id);
            if (peloCelular) {
                linhas.add(new Rede.Opcao(id, unitario(b.preco(), bruto) + " " + moeda + " cada  (estoque "
                        + m.estoque(pos, id) + ")", "", "", "", ""));
            } else {
                String acao = "|" + v.getUuidAsString() + "|" + id;
                linhas.add(new Rede.Opcao(id, "Paga " + total(b.preco(), bruto, qtd, false) + " | Ganha "
                        + total(b.preco(), bruto, qtd, true) + " | Est. " + m.estoque(pos, id),
                        "Vender", "vender" + acao, "Comprar", "comprar" + acao));
            }
        }
        if (peloCelular) linhas.add(new Rede.Opcao("", "", "Voltar", "lista", "", ""));
        enviar(p, nome(v) + " - " + emPortugues(Producao.profissao(v)),
                "Você: " + m.saldo(conta(p, vila), 0) + " " + moeda + "   Ele: "
                        + m.saldo("v|" + v.getUuidAsString(), 500) + " " + moeda, linhas);
    }

    static void abrirBanco(ServerPlayerEntity p, VillagerEntity v) {
        Mercado m = Mercado.get((ServerWorld) p.getWorld());
        BlockPos pos = v.getBlockPos();
        int taxa = cambio(m, pos);
        String moeda = moeda(m.nome(pos)), id = v.getUuidAsString();
        enviar(p, "Banco - " + m.nome(pos), "Saldo: " + m.saldo(conta(p, m.vila(pos)), 0) + " " + moeda, List.of(
                new Rede.Opcao("minecraft:emerald", "1 = " + taxa + " " + moeda, "Depositar", "depositar|" + id, "", ""),
                new Rede.Opcao("minecraft:emerald", "custa " + (taxa + 1), "Sacar", "sacar|" + id, "", "")));
    }

    static void abrirLista(ServerPlayerEntity p) {
        List<Rede.Opcao> linhas = new ArrayList<>();
        for (VillagerEntity v : Producao.villagers((ServerWorld) p.getWorld())) {
            if (v.squaredDistanceTo(p) > 128 * 128 || bens(Producao.profissao(v)).isEmpty()) continue;
            linhas.add(new Rede.Opcao("", nome(v) + " (" + emPortugues(Producao.profissao(v)) + ")",
                    "Perguntar", "ver|" + v.getUuidAsString(), "", ""));
        }
        enviar(p, "Celular", linhas.isEmpty() ? "Nenhum aldeão por perto" : "Para quem você quer perguntar?", linhas);
    }

    static void acao(ServerPlayerEntity p, String texto) {
        String[] a = texto.split("\\|");
        if (a[0].equals("lista")) {
            abrirLista(p);
            return;
        }
        if (a.length < 2) return;
        ServerWorld world = (ServerWorld) p.getWorld();
        if (!(world.getEntity(UUID.fromString(a[1])) instanceof VillagerEntity v) || !v.isAlive()) return;
        if (a[0].equals("ver")) {
            abrirVillager(p, v, true);
            return;
        }
        if (v.squaredDistanceTo(p) > 64) return;
        if (a[0].equals("qtd")) {
            int atual = quantidades.getOrDefault(p.getUuid(), 1);
            quantidades.put(p.getUuid(), atual == 1 ? 10 : atual == 10 ? 64 : 1);
            abrirVillager(p, v, false);
            return;
        }
        Mercado m = Mercado.get(world);
        BlockPos pos = v.getBlockPos();
        String vila = m.vila(pos), conta = conta(p, vila);
        if (a[0].equals("depositar") || a[0].equals("sacar")) {
            if (!banqueiro(v)) return;
            int taxa = cambio(m, pos);
            if (a[0].equals("depositar")) {
                if (p.getInventory().count(Items.EMERALD) < 1) aviso(p, "Você não tem esmeraldas.");
                else {
                    Inventories.remove(p.getInventory(), s -> s.isOf(Items.EMERALD), 1, false);
                    m.pagar(conta, 0, taxa);
                }
            } else if (m.saldo(conta, 0) < taxa + 1) aviso(p, "Saldo insuficiente.");
            else {
                m.pagar(conta, 0, -(taxa + 1));
                p.getInventory().offerOrDrop(new ItemStack(Items.EMERALD));
            }
            abrirBanco(p, v);
            return;
        }
        if (a.length < 3) return;
        Bem bem = bens(Producao.profissao(v)).stream()
                .filter(b -> Registries.ITEM.getId(b.item()).toString().equals(a[2])).findFirst().orElse(null);
        if (bem == null) return;
        boolean vender = a[0].equals("vender");
        String chave = a[1] + "|" + a[2] + "|";
        int q = quantidades.getOrDefault(p.getUuid(), 1);
        int bruto = m.bruto(pos, a[2]);
        int valor = total(bem.preco(), bruto, q, vender);
        String carteira = "v|" + a[1];
        if (m.travado(chave + vender, world.getTime())) {
            aviso(p, "Bloqueado: você já fez a troca contrária com ele hoje.");
        } else if (vender && p.getInventory().count(bem.item()) < q) {
            aviso(p, "Você precisa de " + q + ".");
        } else if (vender && m.saldo(carteira, 500) < valor) {
            aviso(p, "Ele não tem " + valor + " moedas.");
        } else if (!vender && bruto < q) {
            aviso(p, "A vila não tem estoque para isso.");
        } else if (!vender && m.saldo(conta, 0) < valor) {
            aviso(p, "Faltam moedas: custa " + valor + ".");
        } else {
            if (vender) Inventories.remove(p.getInventory(), st -> st.isOf(bem.item()), q, false);
            else p.getInventory().offerOrDrop(new ItemStack(bem.item(), q));
            m.pagar(conta, 0, vender ? valor : -valor);
            m.pagar(carteira, 500, vender ? -valor : valor);
            m.mudarEstoque(pos, bem.item(), vender ? q : -q);
            m.travar(chave + !vender, world.getTime() + 24000);
        }
        abrirVillager(p, v, false);
    }

    private static void aviso(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), false);
    }

    /** A cada minuto os aldeões negociam entre si: quem tem mais paga quem tem menos. */
    static void entreVillagers(Mercado m, List<VillagerEntity> todos) {
        Map<String, List<VillagerEntity>> vilas = new HashMap<>();
        for (VillagerEntity v : todos) vilas.computeIfAbsent(m.vila(v.getBlockPos()), k -> new ArrayList<>()).add(v);
        for (List<VillagerEntity> lista : vilas.values()) {
            lista.sort(Comparator.comparingInt(v -> m.saldo("v|" + v.getUuidAsString(), 500)));
            for (int i = 0, j = lista.size() - 1; i < j; i++, j--) {
                String rico = "v|" + lista.get(j).getUuidAsString();
                if (m.saldo(rico, 500) < 1) continue;
                m.pagar(rico, 500, -1);
                m.pagar("v|" + lista.get(i).getUuidAsString(), 500, 1);
            }
        }
    }
}
