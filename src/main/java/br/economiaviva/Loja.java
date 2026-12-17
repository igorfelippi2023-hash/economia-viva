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
        int qtd = quantidades.getOrDefault(p.getUuid(), 1);
        List<Rede.Prod> produtos = new ArrayList<>();
        for (Bem b : bens(Producao.profissao(v))) {
            String id = Registries.ITEM.getId(b.item()).toString();
            int bruto = m.bruto(pos, id);
            produtos.add(new Rede.Prod(id, m.estoque(pos, id),
                    unitario(b.preco(), bruto), unitario(b.preco(), bruto + 1),
                    total(b.preco(), bruto, qtd, false), total(b.preco(), bruto, qtd, true)));
        }
        ServerPlayNetworking.send(p, new Rede.Troca(
                nome(v) + " - " + emPortugues(Producao.profissao(v)),
                "Seu dinheiro: " + m.saldo(conta(p, vila), 0) + " " + moeda + "   |   Dele: "
                        + m.saldo("v|" + v.getUuidAsString(), 500),
                qtd, peloCelular ? "" : v.getUuidAsString(), produtos));
    }

    static void abrirBanco(ServerPlayerEntity p, VillagerEntity v) {
        Mercado m = Mercado.get((ServerWorld) p.getWorld());
        BlockPos pos = v.getBlockPos();
        int taxa = cambio(m, pos);
        String moeda = moeda(m.nome(pos)), id = v.getUuidAsString();
        List<Rede.Opcao> linhas = new ArrayList<>(List.of(
                new Rede.Opcao("minecraft:emerald", "1 = " + taxa + " " + moeda, "Depositar", "depositar|" + id, "", ""),
                new Rede.Opcao("minecraft:emerald", "custa " + (taxa + 1), "Sacar", "sacar|" + id, "", "")));
        m.vilas().forEach((nomeVila, centro) -> {
            String outra = m.vila(centro);
            int saldo = m.saldo(conta(p, outra), 0);
            if (outra.equals(m.vila(pos)) || saldo <= 0) return;
            linhas.add(new Rede.Opcao("", saldo + " " + moeda(nomeVila) + " = " + converter(m, saldo, centro, pos)
                    + " " + moeda, "Trocar", "cambio|" + id + "|" + outra, "", ""));
        });
        enviar(p, "Banco - " + m.nome(pos), "Saldo: " + m.saldo(conta(p, m.vila(pos)), 0) + " " + moeda, linhas);
    }

    /** Converte pelo valor em esmeraldas, com 5% de taxa. */
    private static int converter(Mercado m, int saldo, BlockPos de, BlockPos para) {
        return (int) (saldo * (double) cambio(m, para) / cambio(m, de) * 0.95);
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
            Rede.enviarCelular(p);
            return;
        }
        if (a.length < 2) return;
        if (a[0].equals("loja") && a.length == 3) {
            Cidade.acaoLoja(p, a[1], a[2]);
            return;
        }
        ServerWorld world = (ServerWorld) p.getWorld();
        if (!(world.getEntity(UUID.fromString(a[1])) instanceof VillagerEntity v) || !v.isAlive()) return;
        if (a[0].equals("ver")) {
            abrirVillager(p, v, true);
            return;
        }
        if (v.squaredDistanceTo(p) > 64) return;
        if (a[0].equals("med") || a[0].equals("contrato")) {
            Oficios.acao(p, v, a[0]);
            return;
        }
        if (a[0].equals("qtd") && a.length == 3) {
            List<Integer> passos = List.of(1, 5, 10, 16, 32, 64);
            int i = passos.indexOf(quantidades.getOrDefault(p.getUuid(), 1)) + (a[2].equals("+") ? 1 : -1);
            quantidades.put(p.getUuid(), passos.get(Math.max(0, Math.min(passos.size() - 1, i))));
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
        if (a[0].equals("cambio")) {
            if (!banqueiro(v)) return;
            m.vilas().values().stream().filter(c -> m.vila(c).equals(a[2])).findFirst().ifPresent(c -> {
                int saldo = m.saldo(conta(p, a[2]), 0);
                int recebe = converter(m, saldo, c, pos);
                if (a[2].equals(vila) || recebe < 1) return;
                m.pagar(conta(p, a[2]), 0, -saldo);
                m.pagar(conta, 0, recebe);
            });
            abrirBanco(p, v);
            return;
        }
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

    /** Aldeões próximos compram uns dos outros, pagando com o próprio dinheiro. */
    static void entreVillagers(ServerWorld w) {
        Mercado m = Mercado.get(w);
        List<VillagerEntity> todos = Producao.villagers(w);
        Collections.shuffle(todos);
        Set<VillagerEntity> ocupados = new HashSet<>();
        for (VillagerEntity comprador : todos) {
            if (ocupados.contains(comprador) || comprador.isSleeping()) continue;
            VillagerEntity vendedor = todos.stream()
                    .filter(o -> o != comprador && !ocupados.contains(o) && o.squaredDistanceTo(comprador) < 100
                            && !bens(Producao.profissao(o)).isEmpty())
                    .findFirst().orElse(null);
            if (vendedor == null) continue;
            List<Bem> lista = bens(Producao.profissao(vendedor));
            Bem bem = lista.get(w.getRandom().nextInt(lista.size()));
            BlockPos pos = vendedor.getBlockPos();
            String id = Registries.ITEM.getId(bem.item()).toString();
            int preco = unitario(bem.preco(), m.bruto(pos, id));
            String de = "v|" + comprador.getUuidAsString();
            ocupados.add(comprador);
            ocupados.add(vendedor);
            if (m.saldo(de, 500) < preco || m.bruto(pos, id) < 1) {
                Falas.dizer(comprador, Text.literal("Hoje não dá para comprar..."), Falas.Som.NAO);
                continue;
            }
            m.pagar(de, 500, -preco);
            m.pagar("v|" + vendedor.getUuidAsString(), 500, preco);
            m.mudarEstoque(pos, bem.item(), -1);
            Falas.dizer(comprador, Text.literal("Me vê um: ").append(bem.item().getName()), Falas.Som.CONVERSA);
            Falas.dizer(vendedor, Text.literal("São " + preco + " moedas!"), Falas.Som.TROCA);
        }
    }

    /** O aldeão comenta o produto que mais está faltando. */
    static void cumprimentar(VillagerEntity v) {
        Mercado m = Mercado.get((ServerWorld) v.getWorld());
        BlockPos pos = v.getBlockPos();
        bens(Producao.profissao(v)).stream()
                .min(Comparator.comparingInt(b -> m.estoque(pos, Registries.ITEM.getId(b.item()).toString())))
                .ifPresent(b -> {
                    boolean falta = m.estoque(pos, Registries.ITEM.getId(b.item()).toString()) < 80;
                    Falas.dizer(v, Text.literal(falta ? "Está faltando: " : "Olha só: ").append(b.item().getName()),
                            Falas.Som.CONVERSA);
                });
    }
}
